package com.example.flipsignal

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import java.text.DateFormat
import java.util.Date

class ResultsActivity : AppCompatActivity() {
    private var viewedAt = 0L

    override fun onResume() {
        super.onResume()
        val latest = ReportStore(this).load()
        if (viewedAt != 0L && latest != null && latest.createdAtEpochMs != viewedAt) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = ReportStore(this).load()
        if (report == null) {
            finish()
            return
        }
        viewedAt = report.createdAtEpochMs
        val page = Ui.page(this)
        Ui.text(page, "FlipSignal", 18f, Ui.primary, true)
        Ui.title(page, "Live flip analysis")
        Ui.caption(page, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(report.createdAtEpochMs)) +
            "  •  ${report.input.identifier}  •  Store ${Ui.money(report.input.storePrice)}")

        val best = report.best
        if (best != null) {
            val (summaryCard, summary) = Ui.card(page)
            summaryCard.setCardBackgroundColor(android.graphics.Color.rgb(229, 242, 237))
            summaryCard.strokeColor = Ui.ratingColor(best.rating)
            Ui.badge(summary, best.rating.name, Ui.ratingColor(best.rating))
            Ui.text(summary, "${best.marketplace.displayName} has the strongest expected net", 18f, Ui.ink, true)
            Ui.text(summary, "${Ui.money(best.expectedNet)} expected net  •  ${Ui.percent(best.expectedRoi)} ROI", 24f, Ui.ratingColor(best.rating), true)
            Ui.caption(summary, "Conservative scenario: ${best.conservative?.let { Ui.money(it.netProfit) }}. Rating includes evidence quality, not just expected dollars.")
        } else {
            val (_, summary) = Ui.card(page)
            Ui.text(summary, "No marketplace returned a usable estimate", 20f, Ui.bad, true)
            Ui.text(summary, "Open each status below, then configure provider access or refine the product keywords. The app never substitutes sample data for a failed live lookup.", 15f, Ui.muted)
        }

        Ui.section(page, "Marketplace comparison")
        Ui.caption(page, "Tap a successful result for the complete price, fee, shipping, scenario, and comparable-listing breakdown.")
        report.markets.forEach { market ->
            val (card, content) = Ui.card(page)
            val top = Ui.row(content)
            Ui.text(top, market.marketplace.displayName, 20f, Ui.ink, true).layoutParams =
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            Ui.badge(top, market.rating.name, Ui.ratingColor(market.rating))
            if (market.available) {
                Ui.text(content, "${Ui.money(market.expectedNet)} expected net", 25f, Ui.ratingColor(market.rating), true)
                Ui.text(content, "Sale ${Ui.money(market.expectedSalePrice)} ± ${Ui.money(market.priceErrorAmount)}  •  ROI ${Ui.percent(market.expectedRoi)}", 14f, Ui.ink)
                Ui.caption(content, "${market.activeListings.size} active  •  ${market.soldListings.size} sold  •  ${Ui.percent(market.priceErrorPercent)} price uncertainty")
                if (market.soldListings.isEmpty()) Ui.text(content, "Red flag: no completed-sale evidence", 14f, Ui.bad, true)
                card.isClickable = true
                card.isFocusable = true
                card.setOnClickListener {
                    startActivity(Intent(this, DetailsActivity::class.java).putExtra("marketplace", market.marketplace.name))
                }
            } else {
                Ui.text(content, market.statusMessage, 14f, Ui.muted)
                card.isClickable = true
                card.isFocusable = true
                card.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
            }
        }

        Ui.button(page, "New store lookup") { finish() }
        Ui.button(page, "Costs, thresholds & provider setup", false) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        Ui.caption(page, "Low, Medium, and High describe expected net profit and ROI after the configured costs. Missing sold comps cap a positive result at Low; an expected loss is Unprofitable.")
    }
}
