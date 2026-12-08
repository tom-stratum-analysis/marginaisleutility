package com.example.flipsignal

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : AppCompatActivity() {
    private lateinit var store: SettingsStore
    private lateinit var identifier: android.widget.EditText
    private lateinit var keywords: android.widget.EditText
    private lateinit var price: android.widget.EditText
    private lateinit var weight: android.widget.EditText
    private lateinit var length: android.widget.EditText
    private lateinit var width: android.widget.EditText
    private lateinit var height: android.widget.EditText
    private lateinit var shipping: android.widget.EditText
    private lateinit var condition: android.widget.Spinner
    private lateinit var category: android.widget.Spinner
    private lateinit var providerStatus: TextView
    private lateinit var analyzeButton: MaterialButton
    private lateinit var progress: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var reopenButton: MaterialButton

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            identifier.setText(result.contents)
            identifier.setSelection(identifier.text.length)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        val page = Ui.page(this)

        val header = Ui.row(page)
        val brand = TextView(this).apply {
            text = "FlipSignal"
            textSize = 24f
            setTextColor(Ui.primary)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val settingsButton = MaterialButton(this).apply {
            text = "Settings"
            isAllCaps = false
            setTextColor(Ui.primary)
            backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        header.addView(settingsButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        Ui.title(page, "Know before\nyou buy.")
        Ui.text(page, "Scan a store find, retrieve live marketplace evidence, and see whether the margin survives fees, shipping, and uncertainty.", 16f, Ui.muted)

        val (setupCard, setupContent) = Ui.card(page)
        setupCard.setCardBackgroundColor(android.graphics.Color.rgb(231, 243, 238))
        setupCard.strokeWidth = 0
        providerStatus = Ui.text(setupContent, "", 14f, Ui.ink, true)
        Ui.caption(setupContent, "Credentials and endpoints are entered here on the phone, encrypted with Android Keystore, and never bundled with the app.")

        Ui.section(page, "Store find")
        identifier = Ui.input(page, "SKU, UPC/EAN, barcode, QR content, or ASIN")
        Ui.button(page, "Scan barcode or QR code", false) {
            scanner.launch(ScanOptions().apply {
                setPrompt("Center the barcode or QR code")
                setBeepEnabled(false)
                setOrientationLocked(true)
                setCameraId(0)
            })
        }
        keywords = Ui.input(page, "Product name / search keywords (recommended for SKUs)")
        price = Ui.input(page, "Store price (USD)", inputType = decimal)
        condition = Ui.spinner(page, "Item condition", Condition.values().map { it.name.lowercase().replaceFirstChar(Char::uppercase) })
        category = Ui.spinner(page, "Fee category", ProductCategory.values().map { it.label })

        Ui.section(page, "Final packaged size")
        Ui.caption(page, "Measure after packing. Dimensional weight is length × width × height ÷ 139; the calculator compares it with scale weight.")
        weight = Ui.input(page, "Scale weight (lb)", inputType = decimal)
        val dimensions = Ui.row(page, 3f)
        length = dimensionInput(dimensions, "Length (in)")
        width = dimensionInput(dimensions, "Width (in)")
        height = dimensionInput(dimensions, "Height (in)")
        shipping = Ui.input(page, "Shipping override, optional (USD)", inputType = decimal)
        Ui.caption(page, "Leave blank to use the package estimator. Per-marketplace shipping and FBA overrides are in Settings.")

        analyzeButton = Ui.button(page, "Check live prices") { startAnalysis() }
        progress = ProgressBar(this).apply { visibility = View.GONE }
        page.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = android.view.Gravity.CENTER })
        progressText = Ui.caption(page, "")
        progressText.gravity = android.view.Gravity.CENTER

        reopenButton = Ui.button(page, "Reopen last live analysis", false) {
            if (ReportStore(this).load() != null) {
                startActivity(Intent(this, ResultsActivity::class.java))
            }
        }
        reopenButton.visibility = if (ReportStore(this).load() == null) View.GONE else View.VISIBLE
        Ui.caption(page, "Estimates support sourcing decisions; they are not guarantees of a sale. Verify exact item, model, variant, condition, restrictions, and current seller costs before buying.")
    }

    private val decimal = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL

    private fun dimensionInput(parent: LinearLayout, label: String): android.widget.EditText {
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        parent.addView(column, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = Ui.dp(column, 4)
        })
        return Ui.input(column, label, inputType = decimal)
    }

    override fun onResume() {
        super.onResume()
        if (::reopenButton.isInitialized) {
            reopenButton.visibility = if (ReportStore(this).load() == null) View.GONE else View.VISIBLE
        }
        if (::providerStatus.isInitialized) {
            providerStatus.text = listOf(
                "eBay " + if (store.ebayActiveReady()) "active ready" else "active setup needed",
                "Amazon " + if (store.amazonReady()) "ready" else "setup needed",
                "Sold data " + if (store.compsReady()) "ready" else "setup needed"
            ).joinToString("  •  ")
        }
    }

    private fun startAnalysis() {
        try {
            if (identifier.text.isBlank()) {
                identifier.error = "Enter or scan an identifier"
                identifier.requestFocus()
                return
            }
            if (!store.ebayActiveReady() && !store.amazonReady() && !store.compsReady()) {
                AlertDialog.Builder(this)
                    .setTitle("Connect a live data source")
                    .setMessage("No marketplace access is configured. Add your provider credentials and HTTPS endpoints in Settings first. No credentials are included in this public demo.")
                    .setPositiveButton("Open Settings") { _, _ -> startActivity(Intent(this, SettingsActivity::class.java)) }
                    .setNegativeButton("Cancel", null)
                    .show()
                return
            }
            val input = ScanInput(
                identifier = identifier.text.toString().trim(),
                keywords = keywords.text.toString().trim(),
                storePrice = Ui.requiredDouble(price),
                condition = Condition.values()[condition.selectedItemPosition],
                category = ProductCategory.values()[category.selectedItemPosition],
                weightLb = Ui.requiredDouble(weight),
                lengthIn = Ui.requiredDouble(length),
                widthIn = Ui.requiredDouble(width),
                heightIn = Ui.requiredDouble(height),
                shippingOverride = Ui.double(shipping)?.also {
                    if (it < 0) {
                        shipping.error = "Shipping cannot be negative; leave blank to estimate it"
                        shipping.requestFocus()
                        throw IllegalArgumentException("Invalid shipping override")
                    }
                }
            )
            analyzeButton.isEnabled = false
            progress.visibility = View.VISIBLE
            progressText.text = "Contacting configured providers and calculating scenarios…"
            Thread {
                try {
                    val report = AnalysisService(store).analyze(input)
                    ReportStore(this).save(report)
                    runOnUiThread {
                        analyzeButton.isEnabled = true
                        progress.visibility = View.GONE
                        progressText.text = ""
                        startActivity(Intent(this, ResultsActivity::class.java))
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        analyzeButton.isEnabled = true
                        progress.visibility = View.GONE
                        progressText.text = ""
                        AlertDialog.Builder(this)
                            .setTitle("Lookup could not finish")
                            .setMessage(e.message ?: "An unexpected provider or storage error occurred.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                }
            }.start()
        } catch (_: IllegalArgumentException) {
            // The invalid field already displays a focused validation message.
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Check the item details").setMessage(e.message).setPositiveButton("OK", null).show()
        }
    }
}
