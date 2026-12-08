package com.example.flipsignal

import java.util.UUID

enum class Marketplace(val displayName: String) {
    EBAY("eBay"), AMAZON("Amazon"), MERCARI("Mercari")
}

enum class Rating { HIGH, MEDIUM, LOW, UNPROFITABLE, UNAVAILABLE }
enum class Condition(val apiValue: String) { NEW("new"), USED("used") }
enum class Fulfillment { FBM, FBA }

enum class ProductCategory(val label: String) {
    GENERAL("Most categories"),
    MEDIA("Books, movies, music & games"),
    ELECTRONICS("Consumer electronics"),
    CLOTHING("Clothing & accessories"),
    CUSTOM("Custom fee rates")
}

data class ScanInput(
    val identifier: String,
    val keywords: String,
    val storePrice: Double,
    val condition: Condition,
    val category: ProductCategory,
    val weightLb: Double,
    val lengthIn: Double,
    val widthIn: Double,
    val heightIn: Double,
    val shippingOverride: Double?
)

data class Listing(
    val title: String,
    val itemPrice: Double,
    val shippingPrice: Double,
    val url: String = "",
    val condition: String = "",
    val endedAt: String = "",
    val sold: Boolean = false
) {
    val totalPrice: Double get() = itemPrice + shippingPrice
}

data class CostLine(val label: String, val amount: Double, val note: String = "")
data class Scenario(val label: String, val salePrice: Double, val shippingCost: Double, val netProfit: Double, val roi: Double)

data class MarketAnalysis(
    val marketplace: Marketplace,
    val available: Boolean,
    val statusMessage: String,
    val activeListings: List<Listing> = emptyList(),
    val soldListings: List<Listing> = emptyList(),
    val expectedSalePrice: Double = 0.0,
    val priceErrorPercent: Double = 0.0,
    val priceErrorAmount: Double = 0.0,
    val shippingEstimate: Double = 0.0,
    val shippingNote: String = "",
    val shippingWeightLb: Double = 0.0,
    val dimensionalWeightLb: Double = 0.0,
    val costs: List<CostLine> = emptyList(),
    val grossRevenue: Double = 0.0,
    val buyerPaidShipping: Double = 0.0,
    val expectedNet: Double = 0.0,
    val expectedRoi: Double = 0.0,
    val expectedMargin: Double = 0.0,
    val breakEvenPrice: Double = 0.0,
    val conservative: Scenario? = null,
    val expected: Scenario? = null,
    val optimistic: Scenario? = null,
    val rating: Rating = Rating.UNAVAILABLE,
    val warnings: List<String> = emptyList(),
    val productTitle: String = "",
    val sourceLabel: String = ""
)

data class AnalysisReport(
    val id: String = UUID.randomUUID().toString(),
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val input: ScanInput,
    val markets: List<MarketAnalysis>
) {
    val successful: List<MarketAnalysis> get() = markets.filter { it.available }
    val best: MarketAnalysis? get() = successful.maxByOrNull { it.expectedNet }
}

data class AppSettings(
    val highProfit: Double = 25.0,
    val highRoi: Double = 30.0,
    val mediumProfit: Double = 10.0,
    val mediumRoi: Double = 15.0,
    val packagingCost: Double = 1.0,
    val purchaseTaxPercent: Double = 0.0,
    val buyerSalesTaxPercent: Double = 8.25,
    val returnsAllowancePercent: Double = 3.0,
    val advertisingPercent: Double = 0.0,
    val otherCost: Double = 0.0,
    val buyerPaysShipping: Boolean = false,
    val amazonIndividualPlan: Boolean = true,
    val amazonFulfillment: Fulfillment = Fulfillment.FBM,
    val amazonStorageMonths: Double = 1.0,
    val amazonInboundCost: Double = 0.50,
    val ebayCustomPercent: Double? = null,
    val amazonCustomPercent: Double? = null,
    val mercariCustomPercent: Double? = null,
    val ebayShippingOverride: Double? = null,
    val amazonShippingOverride: Double? = null,
    val mercariShippingOverride: Double? = null,
    val amazonFbaFeeOverride: Double? = null,
    val ebayBaseErrorPercent: Double = 8.0,
    val amazonBaseErrorPercent: Double = 12.0,
    val mercariBaseErrorPercent: Double = 10.0
)
