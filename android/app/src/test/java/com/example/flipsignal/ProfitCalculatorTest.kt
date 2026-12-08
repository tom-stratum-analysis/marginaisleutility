package com.example.flipsignal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitCalculatorTest {
    private fun input(price: Double = 20.0) = ScanInput(
        identifier = "012345678905",
        keywords = "Example product",
        storePrice = price,
        condition = Condition.NEW,
        category = ProductCategory.GENERAL,
        weightLb = 1.0,
        lengthIn = 8.0,
        widthIn = 6.0,
        heightIn = 2.0,
        shippingOverride = null
    )

    private fun listings(count: Int, price: Double, sold: Boolean): List<Listing> = (1..count).map {
        Listing("Example product", price, 0.0, sold = sold)
    }

    @Test
    fun strongSoldEvidenceCanRateHigh() {
        val result = ProfitCalculator.analyze(
            input(), AppSettings(), Marketplace.EBAY,
            MarketData(sold = listings(12, 80.0, true))
        )
        assertEquals(Rating.HIGH, result.rating)
        assertEquals(80.0, result.expectedSalePrice, 0.001)
        assertTrue(result.expectedNet > 25)
    }

    @Test
    fun missingSoldCompsCapsPositiveResultAtLow() {
        val result = ProfitCalculator.analyze(
            input(), AppSettings(), Marketplace.EBAY,
            MarketData(active = listings(12, 80.0, false))
        )
        assertEquals(Rating.LOW, result.rating)
        assertTrue(result.warnings.any { it.contains("serious") })
    }

    @Test
    fun expectedLossIsUnprofitable() {
        val result = ProfitCalculator.analyze(
            input(70.0), AppSettings(), Marketplace.MERCARI,
            MarketData(sold = listings(12, 60.0, true))
        )
        assertEquals(Rating.UNPROFITABLE, result.rating)
        assertTrue(result.expectedNet < 0)
    }

    @Test
    fun ebayFeeIncludesBuyerTaxAndUsesCorrectOrderFee() {
        val result = ProfitCalculator.analyze(
            input(), AppSettings(), Marketplace.EBAY,
            MarketData(sold = listings(12, 60.0, true))
        )
        val fee = result.costs.first { it.label == "eBay final value fee" }
        assertEquals(64.95 * .136, fee.amount, 0.0001)
        assertEquals(.40, result.costs.first { it.label == "Per-order fee" }.amount, 0.0)
        assertEquals(7.99, result.shippingEstimate, 0.001)
    }

    @Test
    fun mercariFeeIncludesBuyerPaidShipping() {
        val result = ProfitCalculator.analyze(
            input(), AppSettings(buyerPaysShipping = true), Marketplace.MERCARI,
            MarketData(sold = listings(12, 60.0, true))
        )
        assertEquals(7.99, result.buyerPaidShipping, 0.001)
        val fee = result.costs.first { it.label == "Mercari selling fee" }
        assertEquals(67.99 * .10, fee.amount, 0.0001)
    }

    @Test
    fun dimensionalWeightRaisesShippingTier() {
        val quote = ShippingEstimator.quote(input().copy(lengthIn = 20.0, widthIn = 12.0, heightIn = 10.0))
        assertEquals(17.2658, quote.dimensionalWeightLb, 0.001)
        assertEquals(35.99, quote.cost, 0.001)
    }

    @Test
    fun amazonSmallStandardUsesPriceBandAndFuelSurcharge() {
        val quote = AmazonFbaEstimator.quote(
            input().copy(weightLb = .1, lengthIn = 5.0, widthIn = 3.0, heightIn = .4),
            20.0, 1.0,
            java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.JUNE, 1) }
        )
        assertEquals("Small standard", quote.tier)
        assertEquals(3.4362, quote.fee, 0.001)
    }

    @Test
    fun robustPricesTrimFivePercentTails() {
        val values = (1..20).map { it.toDouble() }
        assertEquals(18, ProfitCalculator.robustPrices(values).size)
        assertEquals(10.5, ProfitCalculator.median(ProfitCalculator.robustPrices(values)), 0.0)
    }

    @Test
    fun soldParserPrefersAcceptedBestOfferPrice() {
        val rows = JSONArray().put(JSONObject()
            .put("title", "Accepted offer")
            .put("soldPrice", 50.0)
            .put("acceptedOfferPrice", 42.0)
            .put("soldCurrency", "USD"))
        val parsed = CompListingParser.parse(rows, true)
        assertEquals(1, parsed.size)
        assertEquals(42.0, parsed.single().itemPrice, 0.0)
        assertTrue(parsed.single().sold)
    }

    @Test
    fun activeParserReadsCurrentPrice() {
        val rows = JSONArray().put(JSONObject()
            .put("title", "Active listing")
            .put("currentPrice", 36.5)
            .put("currentCurrency", "USD"))
        val parsed = CompListingParser.parse(rows, false)
        assertEquals(36.5, parsed.single().itemPrice, 0.0)
        assertTrue(!parsed.single().sold)
    }

    @Test
    fun parserRejectsNonUsdAndInvalidPrices() {
        val rows = JSONArray()
            .put(JSONObject().put("currentPrice", 30.0).put("currentCurrency", "CAD"))
            .put(JSONObject().put("currentPrice", "NaN").put("currentCurrency", "USD"))
            .put(JSONObject().put("currentPrice", 31.0).put("currentCurrency", "usd"))
        val parsed = CompListingParser.parse(rows, false)
        assertEquals(1, parsed.size)
        assertEquals(31.0, parsed.single().itemPrice, 0.0)
    }
}
