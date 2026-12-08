package com.example.flipsignal

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class DetailsActivity : AppCompatActivity() {
    private var viewedAt = 0L

    override fun onResume() {
        super.onResume()
        val latest = ReportStore(this).load()
        if (viewedAt != 0L && latest != null && latest.createdAtEpochMs != viewedAt) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = ReportStore(this).load()
        val marketplace = intent.getStringExtra("marketplace")?.let {
            try { Marketplace.valueOf(it) } catch (_: Exception) { null }
        }
        val market = report?.markets?.firstOrNull { it.marketplace == marketplace && it.available }
        if (report == null || market == null) {
            finish()
            return
        }
        viewedAt = report.createdAtEpochMs
        val page = Ui.page(this)
        Ui.text(page, market.marketplace.displayName + " breakdown", 18f, Ui.primary, true)
        Ui.title(page, market.productTitle.ifBlank { report.input.keywords.ifBlank { report.input.identifier } })
        Ui.badge(page, market.rating.name, Ui.ratingColor(market.rating))
        Ui.text(page, "${Ui.money(market.expectedNet)} expected net", 30f, Ui.ratingColor(market.rating), true)
        Ui.text(page, "${Ui.percent(market.expectedRoi)} ROI  •  ${Ui.percent(market.expectedMargin)} net margin  •  Break-even item price ${Ui.money(market.breakEvenPrice)}", 15f, Ui.ink)

        val (priceCard, priceContent) = Ui.card(page)
        priceCard.strokeColor = Ui.primary
        Ui.text(priceContent, "Potential item sale price", 14f, Ui.muted, true)
        Ui.text(priceContent, "${Ui.money(market.expectedSalePrice)}  ±  ${Ui.money(market.priceErrorAmount)}", 28f, Ui.ink, true)
        Ui.caption(priceContent, "${Ui.percent(market.priceErrorPercent)} marketplace-specific uncertainty; ${market.activeListings.size} active and ${market.soldListings.size} sold comparable listings")
        if (market.buyerPaidShipping > 0) {
            Ui.caption(priceContent, "Gross revenue ${Ui.money(market.grossRevenue)}, including ${Ui.money(market.buyerPaidShipping)} buyer-paid shipping. Buyer sales tax is excluded from revenue.")
        }

        Ui.section(page, "Three outcomes")
        listOfNotNull(market.conservative, market.expected, market.optimistic).forEach { scenario ->
            val (_, content) = Ui.card(page)
            Ui.text(content, scenario.label, 14f, Ui.muted, true)
            Ui.text(content, "${Ui.money(scenario.netProfit)} net  •  ${Ui.percent(scenario.roi)} ROI", 20f,
                if (scenario.netProfit > 0) Ui.primary else Ui.bad, true)
            Ui.caption(content, "Item sale ${Ui.money(scenario.salePrice)}  •  Shipping cost ${Ui.money(scenario.shippingCost)}")
        }

        Ui.section(page, "Expected cost of sale")
        Ui.caption(page, "Amounts below are deducted from item revenue and any buyer-paid shipping. Values are live estimates, not marketplace invoices.")
        market.costs.forEach { line ->
            val (_, content) = Ui.card(page)
            val row = Ui.row(content)
            Ui.text(row, line.label, 15f, Ui.ink, true).layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            Ui.text(row, "− ${Ui.money(line.amount)}", 16f, Ui.bad, true)
            if (line.note.isNotBlank()) Ui.caption(content, line.note)
        }
        val (totalCard, total) = Ui.card(page)
        totalCard.setCardBackgroundColor(android.graphics.Color.rgb(229, 242, 237))
        Ui.text(total, "Expected net profit", 15f, Ui.ink, true)
        Ui.text(total, Ui.money(market.expectedNet), 26f, Ui.ratingColor(market.rating), true)

        Ui.section(page, "Shipping & uncertainty")
        Ui.text(page, "Shipping weight ${Ui.number(market.shippingWeightLb)} lb  •  Dimensional weight ${Ui.number(market.dimensionalWeightLb)} lb", 15f, Ui.ink, true)
        market.warnings.forEach { warning ->
            val (_, content) = Ui.card(page)
            Ui.text(content, warning, 14f, if (warning.contains("red flag", true) || warning.contains("No completed", true)) Ui.bad else Ui.muted)
        }

        Ui.section(page, "Comparable listings")
        Ui.caption(page, market.sourceLabel + ". Review the actual listings before relying on the estimate; provider matching can include wrong models or variants.")
        val listings = (market.soldListings.sortedByDescending { it.endedAt } + market.activeListings).take(40)
        listings.forEach { listing ->
            val (card, content) = Ui.card(page)
            Ui.badge(content, if (listing.sold) "Sold" else "Active", if (listing.sold) Ui.primary else Ui.low)
            Ui.text(content, listing.title, 15f, Ui.ink, true)
            Ui.text(content, "${Ui.money(listing.itemPrice)} + ${Ui.money(listing.shippingPrice)} shipping", 16f, Ui.ink)
            val details = listOf(listing.condition, listing.endedAt).filter { it.isNotBlank() }.joinToString("  •  ")
            if (details.isNotBlank()) Ui.caption(content, details)
            if (listing.url.startsWith("https://")) {
                Ui.caption(content, "Tap to inspect source listing")
                card.isClickable = true
                card.isFocusable = true
                card.setOnClickListener {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(listing.url))) } catch (_: Exception) { }
                }
            }
        }

        Ui.button(page, "Adjust costs & thresholds") {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        Ui.button(page, "Back to comparison", false) { finish() }
    }
}
