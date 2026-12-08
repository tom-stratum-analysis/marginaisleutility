package com.example.flipsignal

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private data class CostResult(
    val costs: List<CostLine>,
    val net: Double,
    val revenue: Double,
    val fbaNote: String = ""
)

object ProfitCalculator {
    fun analyze(input: ScanInput, settings: AppSettings, marketplace: Marketplace, data: MarketData): MarketAnalysis {
        val soldPrices = robustPrices(data.sold.map { it.itemPrice })
        val activePrices = robustPrices(data.active.map { it.itemPrice })
        if (soldPrices.isEmpty() && activePrices.isEmpty()) throw ApiException("No usable prices were returned.")
        val soldMedian = median(soldPrices)
        val activeMedian = median(activePrices)
        val salePrice = when {
            soldMedian > 0 && activeMedian > 0 -> soldMedian * .75 + activeMedian * .25
            soldMedian > 0 -> soldMedian
            else -> activeMedian
        }

        val baseError = when (marketplace) {
            Marketplace.EBAY -> settings.ebayBaseErrorPercent
            Marketplace.AMAZON -> settings.amazonBaseErrorPercent
            Marketplace.MERCARI -> settings.mercariBaseErrorPercent
        }
        val sampleError = when (soldPrices.size) {
            0 -> 15.0
            1, 2 -> 10.0
            in 3..5 -> 6.0
            in 6..10 -> 3.0
            else -> 0.0
        }
        val referencePrices = if (soldPrices.isNotEmpty()) soldPrices else activePrices
        val dispersion = if (referencePrices.size >= 3 && salePrice > 0) {
            min(20.0, ((percentile(referencePrices, .75) - percentile(referencePrices, .25)) / salePrice) * 50.0)
        } else 0.0
        val ageError = soldAgeError(data.sold)
        val errorPercent = min(60.0, baseError + sampleError + dispersion + ageError)
        val errorAmount = salePrice * errorPercent / 100.0

        val packageQuote = ShippingEstimator.quote(input)
        val marketplaceOverride = when (marketplace) {
            Marketplace.EBAY -> settings.ebayShippingOverride
            Marketplace.AMAZON -> settings.amazonShippingOverride
            Marketplace.MERCARI -> settings.mercariShippingOverride
        }
        val isFba = marketplace == Marketplace.AMAZON && settings.amazonFulfillment == Fulfillment.FBA
        val shipping = when {
            isFba -> 0.0
            input.shippingOverride != null -> input.shippingOverride
            marketplaceOverride != null -> marketplaceOverride
            else -> packageQuote.cost
        }
        val shippingNote = when {
            isFba -> "Outbound customer shipping is represented by the FBA fulfillment estimate."
            input.shippingOverride != null || marketplaceOverride != null -> "Manual shipping override."
            marketplace == Marketplace.MERCARI -> "${packageQuote.service}; Mercari published prepaid-label planning table effective October 19, 2026. ${packageQuote.note}"
            else -> "${packageQuote.service}; cross-marketplace planning benchmark, not a live carrier quote. ${packageQuote.note}"
        }

        val expected = scenario("Expected", input, settings, marketplace, salePrice, shipping)
        val conservative = scenario("Conservative", input, settings, marketplace, max(0.0, salePrice - errorAmount), shipping * 1.20)
        val optimistic = scenario("Optimistic", input, settings, marketplace, salePrice + errorAmount * .65, shipping * .90)
        val expectedResult = costResult(input, settings, marketplace, salePrice, shipping)
        val acquisition = input.storePrice * (1 + settings.purchaseTaxPercent / 100.0)
        val roi = if (acquisition > 0) expectedResult.net / acquisition * 100 else 0.0
        val margin = if (expectedResult.revenue > 0) expectedResult.net / expectedResult.revenue * 100 else 0.0
        var rating = rating(expectedResult.net, roi, settings)
        val warnings = data.warnings.toMutableList()
        if (data.sold.isEmpty()) {
            warnings += "No completed sales: a serious demand and pricing red flag. Rating is capped at Low."
            if (rating == Rating.HIGH || rating == Rating.MEDIUM) rating = Rating.LOW
        } else if (data.sold.size < 3) {
            warnings += "Only ${data.sold.size} sold comparable${if (data.sold.size == 1) "" else "s"}; treat the estimate as weak evidence."
        }
        if (expectedResult.net > 0 && conservative.netProfit <= 0 && (rating == Rating.HIGH || rating == Rating.MEDIUM)) {
            rating = Rating.LOW
            warnings += "The conservative scenario loses money, so the rating was downgraded."
        }
        if (errorPercent >= 25) warnings += "High pricing uncertainty (±${round(errorPercent)}%). Verify model, variant, condition, and included accessories manually."
        if (data.active.isNotEmpty() && data.sold.isNotEmpty()) {
            warnings += "Expected price blends 75% trimmed sold median with 25% active median; sold evidence has priority."
        } else if (data.sold.isNotEmpty()) {
            warnings += "Expected price uses the trimmed sold median."
        } else {
            warnings += "Expected price uses the active-listing median; asking prices may not clear."
        }
        if (isFba && settings.amazonFbaFeeOverride == null) warnings += expectedResult.fbaNote
        warnings += shippingNote

        return MarketAnalysis(
            marketplace = marketplace,
            available = true,
            statusMessage = "${data.active.size} active / ${data.sold.size} sold",
            activeListings = data.active,
            soldListings = data.sold,
            expectedSalePrice = round(salePrice),
            priceErrorPercent = round(errorPercent),
            priceErrorAmount = round(errorAmount),
            shippingEstimate = round(shipping),
            shippingNote = shippingNote,
            shippingWeightLb = round(if (isFba) max(input.weightLb, packageQuote.dimensionalWeightLb) else packageQuote.shippingWeightLb),
            dimensionalWeightLb = round(packageQuote.dimensionalWeightLb),
            costs = expectedResult.costs,
            grossRevenue = round(expectedResult.revenue),
            buyerPaidShipping = round(expectedResult.revenue - salePrice),
            expectedNet = round(expectedResult.net),
            expectedRoi = round(roi),
            expectedMargin = round(margin),
            breakEvenPrice = round(breakEven(input, settings, marketplace, shipping, salePrice)),
            conservative = conservative,
            expected = expected,
            optimistic = optimistic,
            rating = rating,
            warnings = warnings.distinct(),
            productTitle = data.title,
            sourceLabel = data.source
        )
    }

    private fun scenario(label: String, input: ScanInput, settings: AppSettings, marketplace: Marketplace, price: Double, shipping: Double): Scenario {
        val result = costResult(input, settings, marketplace, price, shipping)
        val acquisition = input.storePrice * (1 + settings.purchaseTaxPercent / 100.0)
        return Scenario(label, round(price), round(shipping), round(result.net), round(if (acquisition > 0) result.net / acquisition * 100 else 0.0))
    }

    private fun costResult(input: ScanInput, settings: AppSettings, marketplace: Marketplace, salePrice: Double, shipping: Double): CostResult {
        val buyerShipping = if (settings.buyerPaysShipping && !(marketplace == Marketplace.AMAZON && settings.amazonFulfillment == Fulfillment.FBA)) shipping else 0.0
        val revenue = salePrice + buyerShipping
        val acquisitionCost = input.storePrice
        val purchaseTax = acquisitionCost * settings.purchaseTaxPercent / 100.0
        val costs = mutableListOf<CostLine>()
        var marketplaceFee: Double
        var fbaNote = ""

        when (marketplace) {
            Marketplace.EBAY -> {
                val percent = settings.ebayCustomPercent ?: when (input.category) {
                    ProductCategory.MEDIA -> 15.3
                    ProductCategory.ELECTRONICS -> 9.0
                    else -> 13.6
                }
                val buyerTax = if (settings.buyerSalesTaxPercent > 0) revenue * settings.buyerSalesTaxPercent / 100.0 else 0.0
                val feeBase = revenue + buyerTax
                marketplaceFee = tieredFee(feeBase, percent, 7500.0, 2.35)
                costs += CostLine("eBay final value fee", marketplaceFee, "${round(percent)}% of item, buyer-paid shipping, and applicable buyer sales tax; tiered portion included")
                val orderFee = if (revenue <= 10.0) .30 else .40
                costs += CostLine("Per-order fee", orderFee, "$0.30 at $10 or less; otherwise $0.40")
                costs += CostLine("Shipping label", shipping, "Seller cost even when the buyer pays shipping")
            }
            Marketplace.AMAZON -> {
                val percent = settings.amazonCustomPercent ?: when (input.category) {
                    ProductCategory.CLOTHING -> when {
                        salePrice <= 15.0 -> 5.0
                        salePrice <= 20.0 -> 10.0
                        else -> 17.0
                    }
                    ProductCategory.ELECTRONICS -> 8.0
                    else -> 15.0
                }
                marketplaceFee = revenue * percent / 100.0
                if (input.category != ProductCategory.MEDIA) marketplaceFee = max(.30, marketplaceFee)
                costs += CostLine("Amazon referral fee", marketplaceFee, "${round(percent)}% of item and buyer-paid shipping; sales tax excluded")
                if (input.category == ProductCategory.MEDIA) costs += CostLine("Media closing fee", 1.80, "Books, music, video, DVD, software, and video-game planning allowance")
                if (settings.amazonIndividualPlan) costs += CostLine("Individual selling-plan fee", .99, "Professional plan users can disable this per-item charge in Settings")
                if (settings.amazonFulfillment == Fulfillment.FBA) {
                    val quote = AmazonFbaEstimator.quote(input, salePrice, settings.amazonStorageMonths)
                    val fee = settings.amazonFbaFeeOverride ?: quote.fee
                    costs += CostLine("FBA fulfillment", fee, if (settings.amazonFbaFeeOverride != null) "Manual override" else quote.tier)
                    costs += CostLine("FBA storage allowance", quote.storage, "${round(settings.amazonStorageMonths)} month(s), using packaged cubic volume and seasonal rate")
                    costs += CostLine("FBA inbound/prep allowance", settings.amazonInboundCost, "Editable allowance; placement and prep choices can change actual cost")
                    fbaNote = quote.note
                } else {
                    costs += CostLine("FBM shipping label", shipping, "Seller-fulfilled shipping cost")
                }
            }
            Marketplace.MERCARI -> {
                val percent = settings.mercariCustomPercent ?: 10.0
                marketplaceFee = revenue * percent / 100.0
                costs += CostLine("Mercari selling fee", marketplaceFee, "${round(percent)}% of item price plus buyer-paid shipping; no separate seller processing fee")
                costs += CostLine("Shipping label", shipping, "Seller cost even when buyer-paid shipping is selected")
            }
        }
        costs += CostLine("Packaging", settings.packagingCost)
        costs += CostLine("Store purchase", acquisitionCost)
        if (purchaseTax > 0) costs += CostLine("Purchase sales tax", purchaseTax)
        costs += CostLine("Returns / loss allowance", salePrice * settings.returnsAllowancePercent / 100.0, "${round(settings.returnsAllowancePercent)}% of item sale price")
        if (settings.advertisingPercent > 0) costs += CostLine("Advertising allowance", salePrice * settings.advertisingPercent / 100.0, "${round(settings.advertisingPercent)}% of item sale price")
        if (settings.otherCost > 0) costs += CostLine("Other costs", settings.otherCost)
        val net = revenue - costs.sumOf { it.amount }
        return CostResult(costs, net, revenue, fbaNote)
    }

    private fun breakEven(input: ScanInput, settings: AppSettings, marketplace: Marketplace, shipping: Double, expectedPrice: Double): Double {
        var low = 0.0
        var high = max(100.0, expectedPrice * 2 + input.storePrice * 2)
        while (costResult(input, settings, marketplace, high, shipping).net < 0 && high < 100000) high *= 2
        repeat(60) {
            val middle = (low + high) / 2
            if (costResult(input, settings, marketplace, middle, shipping).net >= 0) high = middle else low = middle
        }
        return high
    }

    private fun rating(net: Double, roi: Double, settings: AppSettings): Rating = when {
        net <= 0 -> Rating.UNPROFITABLE
        net >= settings.highProfit && roi >= settings.highRoi -> Rating.HIGH
        net >= settings.mediumProfit && roi >= settings.mediumRoi -> Rating.MEDIUM
        else -> Rating.LOW
    }

    private fun tieredFee(base: Double, initialPercent: Double, threshold: Double, abovePercent: Double): Double {
        val first = min(base, threshold) * initialPercent / 100.0
        val rest = max(0.0, base - threshold) * abovePercent / 100.0
        return first + rest
    }

    internal fun robustPrices(prices: List<Double>): List<Double> {
        val clean = prices.filter { it > 0 && it.isFinite() }.sorted()
        if (clean.size < 10) return clean
        val trim = (clean.size * .05).toInt()
        return clean.subList(trim, clean.size - trim)
    }

    internal fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[middle - 1] + sorted[middle]) / 2 else sorted[middle]
    }

    private fun percentile(sorted: List<Double>, fraction: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val index = ((sorted.size - 1) * fraction).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    private fun soldAgeError(sold: List<Listing>): Double {
        if (sold.isEmpty()) return 0.0
        val ages = sold.mapNotNull {
            try {
                val text = it.endedAt.take(10)
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(text) ?: return@mapNotNull null
                ((Date().time - date.time) / 86400000.0).coerceAtLeast(0.0)
            } catch (_: Exception) { null }
        }
        if (ages.isEmpty()) return 2.0
        return when (median(ages)) {
            in 60.0..Double.MAX_VALUE -> 6.0
            in 30.0..60.0 -> 3.0
            else -> 0.0
        }
    }

    private fun round(value: Double) = Math.round(value * 100.0) / 100.0
}
