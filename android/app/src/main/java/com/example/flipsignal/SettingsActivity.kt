package com.example.flipsignal

import android.os.Bundle
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    private lateinit var store: SettingsStore
    private val fields = mutableMapOf<String, EditText>()
    private lateinit var buyerPays: CheckBox
    private lateinit var individualPlan: CheckBox
    private lateinit var fulfillment: Spinner
    private val decimal = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    private val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        val settings = store.settings()
        val page = Ui.page(this)
        Ui.text(page, "FlipSignal", 18f, Ui.primary, true)
        Ui.title(page, "Setup & assumptions")
        Ui.text(page, "Every provider value below stays in this app’s encrypted on-device vault. The source repository and APK contain no credentials or provider hostnames.", 15f, Ui.muted)

        Ui.section(page, "eBay active listings")
        Ui.caption(page, "Create an eBay Developers Program application, then paste its client ID, client secret, and production API base URL. The app derives the required OAuth token path and scope from that base URL.")
        secret(CredentialKeys.EBAY_CLIENT_ID, "eBay client ID")
        secret(CredentialKeys.EBAY_CLIENT_SECRET, "eBay client secret", password)
        secret(CredentialKeys.EBAY_API_BASE, "eBay production API base URL")

        Ui.section(page, "Sold comps + Mercari data")
        Ui.caption(page, "Use a CompSniper-compatible key and HTTPS API base URL. The same provider adapter retrieves eBay sold listings and Mercari active/sold listings. Provider fees and terms are separate from this app.")
        secret(CredentialKeys.COMPS_API_KEY, "Data-provider API key", password)
        secret(CredentialKeys.COMPS_API_BASE, "Data-provider API base URL")

        Ui.section(page, "Amazon catalog & current offers")
        Ui.caption(page, "Requires an authorized Selling Partner API application and seller refresh token. Current SP-API requests use LWA; AWS access keys and request signing are not requested. Amazon completed-sale history is not available through these operations.")
        secret(CredentialKeys.AMAZON_CLIENT_ID, "LWA client ID")
        secret(CredentialKeys.AMAZON_CLIENT_SECRET, "LWA client secret", password)
        secret(CredentialKeys.AMAZON_REFRESH_TOKEN, "Seller refresh token", password)
        secret(CredentialKeys.AMAZON_SELLER_ID, "Seller ID (optional)")
        secret(CredentialKeys.AMAZON_LWA_BASE, "Login with Amazon API base URL")
        secret(CredentialKeys.AMAZON_API_BASE, "SP-API North America base URL")

        Ui.button(page, "Clear all saved provider values", false) {
            AlertDialog.Builder(this)
                .setTitle("Clear on-device provider values?")
                .setMessage("This removes credentials, tokens, seller ID, and provider endpoints from this app. It does not revoke them with the provider.")
                .setPositiveButton("Clear") { _, _ ->
                    store.secure.clear()
                    fields.values.forEach { it.setText("") }
                    Toast.makeText(this, "Provider values cleared", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        Ui.section(page, "Profitability thresholds")
        number("highProfit", "High: minimum net profit (USD)", settings.highProfit)
        number("highRoi", "High: minimum ROI (%)", settings.highRoi)
        number("mediumProfit", "Medium: minimum net profit (USD)", settings.mediumProfit)
        number("mediumRoi", "Medium: minimum ROI (%)", settings.mediumRoi)

        Ui.section(page, "Shared costs")
        number("packagingCost", "Packaging cost per sale (USD)", settings.packagingCost)
        number("purchaseTaxPercent", "Store purchase sales tax (%)", settings.purchaseTaxPercent)
        number("buyerSalesTaxPercent", "Buyer sales-tax assumption for eBay fee base (%)", settings.buyerSalesTaxPercent)
        number("returnsAllowancePercent", "Returns / loss allowance (%)", settings.returnsAllowancePercent)
        number("advertisingPercent", "Advertising allowance (%)", settings.advertisingPercent)
        number("otherCost", "Other cost per sale (USD)", settings.otherCost)
        buyerPays = CheckBox(this).apply {
            text = "Buyer pays shipping (label cost is still deducted)"
            textSize = 16f
            isChecked = settings.buyerPaysShipping
            setTextColor(Ui.ink)
            minHeight = Ui.dp(this, 52)
        }
        page.addView(buyerPays)

        Ui.section(page, "Amazon fulfillment")
        individualPlan = CheckBox(this).apply {
            text = "Individual plan: deduct $0.99 per item"
            textSize = 16f
            isChecked = settings.amazonIndividualPlan
            setTextColor(Ui.ink)
            minHeight = Ui.dp(this, 52)
        }
        page.addView(individualPlan)
        fulfillment = Ui.spinner(page, "Fulfillment method", listOf("FBM — ship it myself", "FBA — Amazon fulfills"))
        fulfillment.setSelection(if (settings.amazonFulfillment == Fulfillment.FBA) 1 else 0)
        number("amazonStorageMonths", "FBA storage allowance (months)", settings.amazonStorageMonths)
        number("amazonInboundCost", "FBA inbound / prep allowance (USD)", settings.amazonInboundCost)
        optionalNumber("amazonFbaFeeOverride", "FBA fulfillment fee override, optional (USD)", settings.amazonFbaFeeOverride)

        Ui.section(page, "Fee & shipping overrides")
        Ui.caption(page, "Blank fee fields use the selected category preset. Blank marketplace shipping fields use the main-screen override or package estimator.")
        optionalNumber("ebayCustomPercent", "eBay fee override (%)", settings.ebayCustomPercent)
        optionalNumber("amazonCustomPercent", "Amazon referral fee override (%)", settings.amazonCustomPercent)
        optionalNumber("mercariCustomPercent", "Mercari fee override (%)", settings.mercariCustomPercent)
        optionalNumber("ebayShippingOverride", "eBay shipping override (USD)", settings.ebayShippingOverride)
        optionalNumber("amazonShippingOverride", "Amazon FBM shipping override (USD)", settings.amazonShippingOverride)
        optionalNumber("mercariShippingOverride", "Mercari shipping override (USD)", settings.mercariShippingOverride)

        Ui.section(page, "Marketplace uncertainty")
        Ui.caption(page, "Base error is combined with sold-sample scarcity, price dispersion, and sale-age evidence. Total price uncertainty is capped at 60%; conservative shipping adds another 20%.")
        number("ebayBaseErrorPercent", "eBay base price error (%)", settings.ebayBaseErrorPercent)
        number("amazonBaseErrorPercent", "Amazon base price error (%)", settings.amazonBaseErrorPercent)
        number("mercariBaseErrorPercent", "Mercari base price error (%)", settings.mercariBaseErrorPercent)

        Ui.section(page, "Research notes")
        Ui.text(page, "eBay", 16f, Ui.ink, true)
        Ui.caption(page, "The built-in individual-seller presets use 13.6% for most categories, 15.3% for books/movies/music, and 9% for consumer electronics, with tiered portions where modeled. The per-order fee is $0.30 through $10 and $0.40 above $10. Final value fees include shipping and applicable buyer sales tax. Source: eBay Seller Center, “Seller fees,” checked December 2026.")
        Ui.text(page, "Amazon", 16f, Ui.ink, true)
        Ui.caption(page, "Referral fees vary by category and price band; common presets include 15%, 8% for consumer electronics, and tiered clothing rates. Individual-plan and media closing fees are modeled. FBA uses packaged size/weight, price-band planning rates, storage, inbound/prep allowance, and the 2026 fuel/logistics surcharge. Sources: Amazon “Selling on Amazon fee schedule (United States)” and 2026 US referral/FBA fee notices. Confirm ASIN-specific charges in Revenue Calculator.")
        Ui.text(page, "Mercari", 16f, Ui.ink, true)
        Ui.caption(page, "The preset is a 10% seller fee on item price plus buyer-paid shipping, with no separate seller payment-processing fee. Buyer Protection is not deducted from seller proceeds. Package estimates use the published prepaid-label table effective October 19, 2026 and dimensional-weight eligibility. Source: Mercari Help, “Fees on Mercari,” updated October 23, 2026.")
        Ui.caption(page, "Marketplace policies, seller tiers, promotions, category restrictions, and carrier charges change. Overrides are provided so you can use the rates shown by your own account.")

        Ui.button(page, "Save settings & recalculate last result") { save() }
        Ui.button(page, "Cancel", false) { finish() }
    }

    private fun secret(key: String, label: String, type: Int = InputType.TYPE_CLASS_TEXT) {
        fields[key] = Ui.input(page(), label, store.secure.get(key), type)
    }

    private fun number(key: String, label: String, value: Double) {
        fields[key] = Ui.input(page(), label, value.toString(), decimal)
    }

    private fun optionalNumber(key: String, label: String, value: Double?) {
        fields[key] = Ui.input(page(), label, value?.toString().orEmpty(), decimal)
    }

    private fun page(): android.widget.LinearLayout = findViewById<android.view.ViewGroup>(android.R.id.content).let {
        val scroll = it.getChildAt(0) as android.widget.ScrollView
        scroll.getChildAt(0) as android.widget.LinearLayout
    }

    private fun value(key: String): Double = fields[key]?.text.toString().trim().toDoubleOrNull()
        ?.takeIf { it.isFinite() }
        ?: throw IllegalArgumentException("Enter a valid number for ${fields[key]?.hint ?: key}")

    private fun optional(key: String): Double? {
        val raw = fields[key]?.text.toString().trim()
        if (raw.isBlank()) return null
        return raw.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: throw IllegalArgumentException("Enter a valid number or leave blank for ${fields[key]?.hint ?: key}")
    }

    private fun save() {
        try {
            val updated = AppSettings(
                highProfit = value("highProfit"), highRoi = value("highRoi"),
                mediumProfit = value("mediumProfit"), mediumRoi = value("mediumRoi"),
                packagingCost = value("packagingCost"), purchaseTaxPercent = value("purchaseTaxPercent"),
                buyerSalesTaxPercent = value("buyerSalesTaxPercent"), returnsAllowancePercent = value("returnsAllowancePercent"),
                advertisingPercent = value("advertisingPercent"), otherCost = value("otherCost"),
                buyerPaysShipping = buyerPays.isChecked, amazonIndividualPlan = individualPlan.isChecked,
                amazonFulfillment = if (fulfillment.selectedItemPosition == 1) Fulfillment.FBA else Fulfillment.FBM,
                amazonStorageMonths = value("amazonStorageMonths"), amazonInboundCost = value("amazonInboundCost"),
                amazonFbaFeeOverride = optional("amazonFbaFeeOverride"),
                ebayCustomPercent = optional("ebayCustomPercent"), amazonCustomPercent = optional("amazonCustomPercent"),
                mercariCustomPercent = optional("mercariCustomPercent"), ebayShippingOverride = optional("ebayShippingOverride"),
                amazonShippingOverride = optional("amazonShippingOverride"), mercariShippingOverride = optional("mercariShippingOverride"),
                ebayBaseErrorPercent = value("ebayBaseErrorPercent"), amazonBaseErrorPercent = value("amazonBaseErrorPercent"),
                mercariBaseErrorPercent = value("mercariBaseErrorPercent")
            )
            if (listOf(updated.highProfit, updated.highRoi, updated.mediumProfit, updated.mediumRoi, updated.packagingCost,
                    updated.purchaseTaxPercent, updated.buyerSalesTaxPercent, updated.returnsAllowancePercent,
                    updated.advertisingPercent, updated.otherCost, updated.amazonStorageMonths, updated.amazonInboundCost,
                    updated.ebayBaseErrorPercent, updated.amazonBaseErrorPercent, updated.mercariBaseErrorPercent).any { it < 0 }) {
                throw IllegalArgumentException("Numeric settings cannot be negative.")
            }
            val optionalValues = listOfNotNull(
                updated.amazonFbaFeeOverride, updated.ebayCustomPercent, updated.amazonCustomPercent,
                updated.mercariCustomPercent, updated.ebayShippingOverride, updated.amazonShippingOverride,
                updated.mercariShippingOverride
            )
            if (optionalValues.any { it < 0 }) throw IllegalArgumentException("Optional fee and shipping overrides cannot be negative.")
            if (updated.highProfit < updated.mediumProfit || updated.highRoi < updated.mediumRoi) {
                throw IllegalArgumentException("High thresholds must be at least the Medium thresholds.")
            }
            fields.filterKeys { key -> key.startsWith("ebay_") && !key.endsWith("percent") && !key.endsWith("override") ||
                    key.startsWith("amazon_") && !key.endsWith("percent") && !key.endsWith("override") && key != "amazon_storage_months" && key != "amazon_inbound_cost" ||
                    key.startsWith("comps_") }.forEach { (key, field) -> store.secure.put(key, field.text.toString().trim()) }
            store.save(updated)
            recalculate(updated)
            Toast.makeText(this, "Saved on this device", Toast.LENGTH_SHORT).show()
            setResult(RESULT_OK)
            finish()
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Check settings").setMessage(e.message).setPositiveButton("OK", null).show()
        }
    }

    private fun recalculate(settings: AppSettings) {
        val reportStore = ReportStore(this)
        val previous = reportStore.load() ?: return
        val recalculated = previous.markets.map { old ->
            if (!old.available) old else try {
                ProfitCalculator.analyze(
                    previous.input, settings, old.marketplace,
                    MarketData(old.activeListings, old.soldListings, old.productTitle, old.sourceLabel)
                )
            } catch (e: Exception) {
                MarketAnalysis(old.marketplace, false, e.message ?: "Recalculation failed")
            }
        }
        reportStore.save(previous.copy(createdAtEpochMs = System.currentTimeMillis(), markets = recalculated))
    }
}
