package com.example.flipsignal

import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class ShippingQuote(
    val cost: Double,
    val actualWeightLb: Double,
    val dimensionalWeightLb: Double,
    val shippingWeightLb: Double,
    val service: String,
    val note: String
)

object ShippingEstimator {
    private data class Rate(val lb: Double, val best: Double, val standard: Double)

    // Mercari US prepaid-label planning rates effective October 19, 2026.
    private val ground = listOf(
        Rate(.25, 5.39, 6.49), Rate(.5, 5.99, 7.49), Rate(.75, 7.39, 8.49),
        Rate(1.0, 7.99, 8.99), Rate(2.0, 13.09, 14.99), Rate(3.0, 13.99, 16.99),
        Rate(4.0, 14.99, 17.99), Rate(5.0, 15.99, 18.99), Rate(6.0, 17.09, 19.99),
        Rate(7.0, 17.99, 20.99), Rate(8.0, 19.09, 21.99), Rate(9.0, 20.99, 22.99),
        Rate(10.0, 21.99, 23.99), Rate(11.0, 25.99, 27.99), Rate(12.0, 26.99, 28.99),
        Rate(13.0, 27.99, 29.99), Rate(14.0, 28.99, 30.99), Rate(15.0, 29.99, 31.99),
        Rate(16.0, 30.99, 32.99), Rate(17.0, 31.99, 34.99), Rate(18.0, 32.99, 35.99),
        Rate(19.0, 34.99, 37.99), Rate(20.0, 35.99, 38.99)
    )
    private val fedex = listOf(
        Rate(.25, 7.94, 9.19), Rate(.5, 7.99, 9.29), Rate(.75, 8.04, 9.39),
        Rate(1.0, 8.09, 9.79), Rate(2.0, 8.49, 9.99), Rate(3.0, 8.69, 10.49),
        Rate(4.0, 8.99, 10.99), Rate(5.0, 9.39, 12.99), Rate(6.0, 10.49, 16.99),
        Rate(7.0, 10.99, 17.99), Rate(8.0, 11.49, 18.99), Rate(9.0, 11.99, 19.99),
        Rate(10.0, 12.49, 20.99), Rate(11.0, 25.99, 29.99), Rate(12.0, 26.49, 30.99),
        Rate(13.0, 26.99, 31.99), Rate(14.0, 27.49, 33.49), Rate(15.0, 27.99, 34.49),
        Rate(16.0, 28.19, 34.49), Rate(17.0, 28.49, 35.49), Rate(18.0, 28.99, 36.49),
        Rate(19.0, 30.99, 37.49), Rate(20.0, 35.99, 42.99), Rate(30.0, 40.99, 70.99),
        Rate(40.0, 45.99, 95.99), Rate(50.0, 50.99, 160.99), Rate(60.0, 85.0, 190.99),
        Rate(70.0, 90.0, 200.99), Rate(80.0, 110.0, 250.99), Rate(90.0, 115.0, 275.99),
        Rate(100.0, 120.0, 375.99)
    )

    fun quote(input: ScanInput): ShippingQuote {
        val volume = input.lengthIn * input.widthIn * input.heightIn
        val dimensional = volume / 139.0
        val shippingWeight = max(input.weightLb, dimensional)
        val bestRateEligible = volume <= 1728.0 && max(input.lengthIn, max(input.widthIn, input.heightIn)) <= 22.0
        val candidates = mutableListOf<Pair<Double, String>>()
        val groundRate = ground.firstOrNull { shippingWeight <= it.lb }
        if (groundRate != null) candidates += (if (bestRateEligible) groundRate.best else groundRate.standard) to "USPS Ground Advantage benchmark"
        val fedexRate = fedex.firstOrNull { shippingWeight <= it.lb }
        if (fedexRate != null) candidates += (if (bestRateEligible) fedexRate.best else fedexRate.standard) to "FedEx Economy benchmark"
        val selected = candidates.minByOrNull { it.first }
            ?: throw ApiException("The package exceeds the built-in 100 lb planning table. Enter a shipping override.")
        return ShippingQuote(
            cost = selected.first,
            actualWeightLb = input.weightLb,
            dimensionalWeightLb = dimensional,
            shippingWeightLb = shippingWeight,
            service = selected.second,
            note = (if (bestRateEligible) "Best-rate size" else "Standard-rate size") +
                "; final carrier charges can differ by marketplace, zone, surcharges, and measured package."
        )
    }
}

data class FbaQuote(val fee: Double, val tier: String, val shippingWeight: Double, val storage: Double, val note: String)

object AmazonFbaEstimator {
    private val smallUnder10 = listOf(2.43, 2.49, 2.56, 2.66, 2.77, 2.82, 2.92, 2.95)
    private val small10To50 = listOf(3.32, 3.42, 3.45, 3.54, 3.68, 3.78, 3.91, 3.96)
    private val smallOver50 = listOf(3.58, 3.68, 3.71, 3.80, 3.94, 4.04, 4.17, 4.22)

    fun quote(
        input: ScanInput,
        salePrice: Double,
        storageMonths: Double,
        calendar: Calendar = Calendar.getInstance()
    ): FbaQuote {
        val dimensions = listOf(input.lengthIn, input.widthIn, input.heightIn).sortedDescending()
        val dimWeight = dimensions[0] * dimensions[1] * dimensions[2] / 139.0
        val small = dimensions[0] <= 15 && dimensions[1] <= 12 && dimensions[2] <= .75 && input.weightLb <= 1.0
        val largeStandard = dimensions[0] <= 18 && dimensions[1] <= 14 && dimensions[2] <= 8 && max(input.weightLb, dimWeight) <= 20
        val largeBulky = dimensions[0] <= 59 && dimensions[1] <= 33 && dimensions[2] <= 33 && max(input.weightLb, dimWeight) <= 50
        val shippingWeight = if (small) input.weightLb else max(input.weightLb, dimWeight)
        var base: Double
        val tier: String
        when {
            small -> {
                tier = "Small standard"
                val index = min(7, max(0, ceil(max(.001, shippingWeight) * 16 / 2).toInt() - 1))
                val table = if (salePrice < 10) smallUnder10 else if (salePrice <= 50) small10To50 else smallOver50
                base = table[index]
            }
            largeStandard -> {
                tier = "Large standard"
                base = when {
                    shippingWeight <= .25 -> 3.73
                    shippingWeight <= .5 -> 3.95
                    shippingWeight <= .75 -> 4.20
                    shippingWeight <= 1.0 -> 4.60
                    shippingWeight <= 1.5 -> 5.42
                    shippingWeight <= 2.0 -> 5.82
                    shippingWeight <= 2.5 -> 6.27
                    shippingWeight <= 3.0 -> 6.97
                    else -> 6.97 + ceil((shippingWeight - 3.0) * 4) * .08
                }
                if (salePrice < 10) base *= .88
                if (salePrice > 50) base += .30
            }
            largeBulky -> {
                tier = "Large bulky"
                base = 9.66 + max(0.0, shippingWeight - 1.0) * .38
            }
            else -> {
                tier = "Extra-large planning tier"
                base = when {
                    shippingWeight <= 50 -> 26.38 + max(0.0, shippingWeight - 1.0) * .38
                    shippingWeight <= 70 -> 40.17 + max(0.0, shippingWeight - 51.0) * .75
                    shippingWeight <= 150 -> 54.86 + max(0.0, shippingWeight - 71.0) * .75
                    else -> 195.0 + max(0.0, shippingWeight - 151.0) * .19
                }
            }
        }
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val peak = month >= Calendar.OCTOBER && (month > Calendar.OCTOBER || day >= 15) || month == Calendar.JANUARY && day <= 14
        if (peak) base += .29
        val fuel = base * .035
        val cubicFeet = dimensions[0] * dimensions[1] * dimensions[2] / 1728.0
        val standardStorage = small || largeStandard
        val q4Storage = month >= Calendar.OCTOBER
        val monthlyRate = if (standardStorage) (if (q4Storage) 2.40 else .78) else (if (q4Storage) 1.40 else .56)
        val storage = cubicFeet * monthlyRate * storageMonths
        return FbaQuote(
            fee = base + fuel,
            tier = tier,
            shippingWeight = shippingWeight,
            storage = storage,
            note = "2026 non-apparel planning estimate including 3.5% fuel/logistics surcharge" +
                (if (peak) " and a Q4 fulfillment buffer" else "") +
                ". Confirm the ASIN-specific charge in Amazon Revenue Calculator; apparel, dangerous goods, low-inventory, placement, returns, and aged-stock charges can differ."
        )
    }
}
