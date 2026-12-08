package com.example.flipsignal

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** A dependency-light diagnostic screen that can still open after normal activity startup fails. */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = intent.getStringExtra(EXTRA_REPORT)
            ?: getSharedPreferences("startup_diagnostics", MODE_PRIVATE).getString("last_crash", null)
            ?: "No technical details were saved."
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(22), dp(28), dp(22), dp(28))
            setBackgroundColor(Color.rgb(244, 247, 246))
        }
        fun text(value: String, size: Float, bold: Boolean = false) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.rgb(20, 35, 31))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            content.addView(this, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) })
        }
        text("FlipSignal closed unexpectedly", 24f, true)
        text("Copy the technical details below and send them with a bug report. Review the report before sharing it. It stays on the phone unless you copy it or clear app data.", 15f)
        text(report, 12f).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        content.addView(Button(this).apply {
            this.text = "Copy technical details"
            setOnClickListener {
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("FlipSignal crash report", report))
                Toast.makeText(this@CrashActivity, "Crash report copied", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(Button(this).apply {
            this.text = "Close"
            setOnClickListener { finishAffinity() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(ScrollView(this).apply { addView(content) })
    }

    companion object {
        const val EXTRA_REPORT = "report"
    }
}
