package com.example.flipsignal

import android.util.Base64
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class MarketData(
    val active: List<Listing> = emptyList(),
    val sold: List<Listing> = emptyList(),
    val title: String = "",
    val source: String = "",
    val warnings: List<String> = emptyList()
)

class EbayProvider(private val store: SettingsStore) {
    fun lookup(input: ScanInput): MarketData {
        val warnings = mutableListOf<String>()
        var active = emptyList<Listing>()
        var sold = emptyList<Listing>()
        var title = ""

        if (store.ebayActiveReady()) {
            try {
                active = activeListings(input)
                title = active.firstOrNull()?.title.orEmpty()
            } catch (e: Exception) {
                warnings += "Active eBay lookup failed: ${e.message ?: "unknown error"}"
            }
        } else {
            warnings += "eBay active listings require your eBay developer credentials."
        }

        if (store.compsReady()) {
            try {
                sold = CompSniperProvider(store).ebaySold(input)
                if (title.isBlank()) title = sold.firstOrNull()?.title.orEmpty()
            } catch (e: Exception) {
                warnings += "eBay sold lookup failed: ${e.message ?: "unknown error"}"
            }
        } else {
            warnings += "Sold listings require the compatible data-provider key in Settings."
        }

        if (active.isEmpty() && sold.isEmpty()) {
            throw ApiException(warnings.joinToString(" ").trim().ifBlank {
                "No matching eBay listings were returned. Add product keywords or verify the identifier."
            })
        }
        return MarketData(active, sold, title, "eBay Browse API + configured sold-data provider", warnings)
    }

    private fun activeListings(input: ScanInput): List<Listing> {
        val base = store.secure.get(CredentialKeys.EBAY_API_BASE)
        val tokenUrl = Network.secureUrl(base, "/identity/v1/oauth2/token")
        val credentials = store.secure.get(CredentialKeys.EBAY_CLIENT_ID) + ":" +
            store.secure.get(CredentialKeys.EBAY_CLIENT_SECRET)
        val basic = Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
        val token = Network.form(
            tokenUrl,
            mapOf(
                "grant_type" to "client_credentials",
                "scope" to Network.secureUrl(base, "/oauth/api_scope")
            ),
            mapOf("Authorization" to "Basic $basic")
        ).getString("access_token")

        val code = input.identifier.trim()
        val query = if (code.matches(Regex("\\d{8,14}"))) {
            mapOf("gtin" to code, "limit" to "50")
        } else {
            mapOf("q" to input.keywords.ifBlank { code }, "limit" to "50")
        }
        val url = Network.secureUrl(base, "/buy/browse/v1/item_summary/search", query)
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("X-EBAY-C-MARKETPLACE-ID", "EBAY-US")
            .header("Accept", "application/json")
            .build()
        val items = Network.jsonObject(request).optJSONArray("itemSummaries") ?: JSONArray()
        return buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                if (item.currency("price").let { it.isNotBlank() && it != "USD" }) continue
                val shipping = item.optJSONArray("shippingOptions")?.optJSONObject(0)?.money("shippingCost") ?: 0.0
                add(
                    Listing(
                        title = item.text("title"),
                        itemPrice = item.money("price"),
                        shippingPrice = shipping,
                        url = item.text("itemWebUrl"),
                        condition = item.text("condition"),
                        sold = false
                    )
                )
            }
        }.filter { it.itemPrice > 0 }
    }
}

class CompSniperProvider(private val store: SettingsStore) {
    fun ebaySold(input: ScanInput): List<Listing> = request("/v1/scrape", input, true)
    fun mercari(input: ScanInput, sold: Boolean): List<Listing> = request("/v1/mercari", input, sold)

    private fun request(path: String, input: ScanInput, sold: Boolean): List<Listing> {
        val query = mutableMapOf(
            "keyword" to input.keywords.ifBlank { input.identifier },
            "count" to "100",
            "sold" to sold.toString()
        )
        if (path == "/v1/scrape") {
            query["itemCondition"] = input.condition.apiValue
            if (sold) query["bestOfferPrice"] = "true"
        }
        val url = Network.secureUrl(store.secure.get(CredentialKeys.COMPS_API_BASE), path, query)
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer ${store.secure.get(CredentialKeys.COMPS_API_KEY)}")
            .header("Accept", "application/json")
            .build()
        val json = Network.jsonObject(request)
        val items = json.firstArray("items", "results", "listings") ?: JSONArray()
        return CompListingParser.parse(items, sold)
    }
}

internal object CompListingParser {
    fun parse(items: JSONArray, sold: Boolean): List<Listing> = buildList {
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val currency = item.currency(
                "soldCurrency", "currentCurrency", "currency", "priceCurrency",
                "soldPrice", "currentPrice", "price", "listingPrice", "totalPrice"
            )
            if (currency.isNotBlank() && currency != "USD") continue

            val acceptedOffer = item.money("acceptedOfferPrice").takeIf { it > 0 }
            val price = acceptedOffer ?: if (sold) {
                item.money("soldPrice", "currentPrice", "price", "listingPrice", "totalPrice")
            } else {
                item.money("currentPrice", "price", "listingPrice", "totalPrice", "soldPrice")
            }
            if (price <= 0 || !price.isFinite()) continue
            val shipping = item.money("shippingPrice", "shipping", "shippingCost")
            add(
                Listing(
                    title = item.text("title", "name"),
                    itemPrice = price,
                    shippingPrice = if (shipping.isFinite()) shipping else 0.0,
                    url = item.text("url", "itemUrl", "webUrl"),
                    condition = item.text("condition"),
                    endedAt = item.text("endedAt", "soldAt", "updatedAt"),
                    sold = sold
                )
            )
        }
    }
}

class MercariProvider(private val store: SettingsStore) {
    fun lookup(input: ScanInput): MarketData {
        if (!store.compsReady()) throw ApiException("Add the compatible data-provider key and endpoint in Settings. Mercari has no general public developer API.")
        val provider = CompSniperProvider(store)
        val warnings = mutableListOf<String>()
        var active = emptyList<Listing>()
        var sold = emptyList<Listing>()
        try { active = provider.mercari(input, false) } catch (e: Exception) { warnings += "Active lookup failed: ${e.message}" }
        try { sold = provider.mercari(input, true) } catch (e: Exception) { warnings += "Sold lookup failed: ${e.message}" }
        if (active.isEmpty() && sold.isEmpty()) throw ApiException(warnings.joinToString(" ").ifBlank { "No matching Mercari listings were returned." })
        return MarketData(
            active,
            sold,
            (active + sold).firstOrNull()?.title.orEmpty(),
            "Configured third-party Mercari data provider",
            warnings
        )
    }
}

class AmazonProvider(private val store: SettingsStore) {
    fun lookup(input: ScanInput): MarketData {
        if (!store.amazonReady()) throw ApiException("Add your Amazon SP-API application credentials, seller refresh token, and endpoints in Settings.")
        val token = accessToken()
        val base = store.secure.get(CredentialKeys.AMAZON_API_BASE)
        val headers = mapOf(
            "x-amz-access-token" to token,
            "user-agent" to "FlipSignal/1.0 (Language=Kotlin)",
            "Accept" to "application/json"
        )
        val catalog = catalogRequest(base, input, headers)
        val items = catalog.optJSONArray("items") ?: JSONArray()
        if (items.length() == 0) throw ApiException("No matching Amazon catalog item was found. Try a UPC, EAN, ASIN, or more specific product keywords.")
        val first = items.getJSONObject(0)
        val asin = first.getString("asin")
        val summary = first.optJSONArray("summaries")?.optJSONObject(0)
        val title = summary?.text("itemName").orEmpty().ifBlank { input.keywords }
        val offers = offersRequest(base, asin, input.condition, headers)
        if (offers.isEmpty()) throw ApiException("The Amazon catalog matched, but no current ${input.condition.apiValue} offers were returned.")
        return MarketData(
            active = offers,
            sold = emptyList(),
            title = title,
            source = "Amazon Selling Partner API: Catalog Items + Product Pricing",
            warnings = listOf("SP-API does not provide completed-sale history. Demand confidence is capped and the lack of sold comps is treated as a red flag.")
        )
    }

    private fun accessToken(): String {
        val url = Network.secureUrl(store.secure.get(CredentialKeys.AMAZON_LWA_BASE), "/auth/o2/token")
        return Network.form(
            url,
            mapOf(
                "grant_type" to "refresh_token",
                "refresh_token" to store.secure.get(CredentialKeys.AMAZON_REFRESH_TOKEN),
                "client_id" to store.secure.get(CredentialKeys.AMAZON_CLIENT_ID),
                "client_secret" to store.secure.get(CredentialKeys.AMAZON_CLIENT_SECRET)
            )
        ).getString("access_token")
    }

    private fun catalogRequest(base: String, input: ScanInput, headers: Map<String, String>): JSONObject {
        val code = input.identifier.trim()
        val query = mutableMapOf(
            "marketplaceIds" to "ATVPDKIKX0DER",
            "includedData" to "summaries",
            "pageSize" to "10"
        )
        when {
            code.matches(Regex("\\d{12}")) -> {
                query["identifiers"] = code
                query["identifiersType"] = "UPC"
            }
            code.matches(Regex("\\d{13}")) -> {
                query["identifiers"] = code
                query["identifiersType"] = "EAN"
            }
            code.matches(Regex("[A-Z0-9]{10}")) && input.keywords.isBlank() -> {
                query["identifiers"] = code
                query["identifiersType"] = "ASIN"
            }
            store.secure.get(CredentialKeys.AMAZON_SELLER_ID).isNotBlank() && input.keywords.isBlank() -> {
                query["identifiers"] = code
                query["identifiersType"] = "SKU"
                query["sellerId"] = store.secure.get(CredentialKeys.AMAZON_SELLER_ID)
            }
            else -> {
                query["keywords"] = input.keywords.ifBlank { code }
                query["keywordsLocale"] = "en_US"
            }
        }
        val request = Request.Builder().url(Network.secureUrl(base, "/catalog/2022-04-01/items", query)).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        return Network.jsonObject(request)
    }

    private fun offersRequest(base: String, asin: String, condition: Condition, headers: Map<String, String>): List<Listing> {
        val query = mapOf(
            "MarketplaceId" to "ATVPDKIKX0DER",
            "ItemCondition" to if (condition == Condition.NEW) "New" else "Used",
            "CustomerType" to "Consumer"
        )
        val request = Request.Builder()
            .url(Network.secureUrl(base, "/products/pricing/v0/items/$asin/offers", query))
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        val json = Network.jsonObject(request)
        val offers = json.firstArray("Offers", "offers") ?: JSONArray()
        val parsed = parseOffers(offers, asin, condition)
        if (parsed.isNotEmpty()) return parsed

        val payload = json.optJSONObject("payload") ?: json
        val summary = payload.optJSONObject("Summary") ?: payload.optJSONObject("summary")
        val lowestPrices = summary?.optJSONArray("LowestPrices")
            ?: summary?.optJSONArray("lowestPrices")
            ?: JSONArray()
        return parseOffers(lowestPrices, asin, condition)
    }

    private fun parseOffers(offers: JSONArray, asin: String, requestedCondition: Condition): List<Listing> = buildList {
        for (index in 0 until offers.length()) {
            val offer = offers.optJSONObject(index) ?: continue
            if (offer.currency("ListingPrice", "listingPrice").let { it.isNotBlank() && it != "USD" }) continue
            val offerCondition = offer.text("ItemCondition", "itemCondition", "Condition", "condition", "SubCondition", "subCondition")
            if (offerCondition.isNotBlank()) {
                val isNew = offerCondition.equals("new", ignoreCase = true) || offerCondition.startsWith("New", ignoreCase = true)
                if (requestedCondition == Condition.NEW && !isNew) continue
                if (requestedCondition == Condition.USED && isNew) continue
            }
            val price = offer.money("ListingPrice", "listingPrice")
            if (price <= 0 || !price.isFinite()) continue
            val shipping = offer.money("Shipping", "shipping")
            add(Listing(
                title = "Amazon offer for $asin",
                itemPrice = price,
                shippingPrice = if (shipping.isFinite()) shipping else 0.0,
                url = "",
                condition = offerCondition,
                sold = false
            ))
        }
    }
}
