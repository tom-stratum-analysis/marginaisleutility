package com.example.flipsignal

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputLayout
import java.text.NumberFormat
import java.util.Locale

object Ui {
    val ink = Color.rgb(20, 35, 31)
    val muted = Color.rgb(77, 96, 90)
    val primary = Color.rgb(11, 107, 85)
    val background = Color.rgb(244, 247, 246)
    val line = Color.rgb(218, 227, 223)
    val high = Color.rgb(14, 124, 97)
    val medium = Color.rgb(145, 85, 0)
    val low = Color.rgb(52, 92, 140)
    val bad = Color.rgb(179, 38, 30)

    fun dp(view: View, value: Int) = (value * view.resources.displayMetrics.density).toInt()

    fun page(activity: Activity): LinearLayout {
        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            setBackgroundColor(Ui.background)
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this, 20), dp(this, 20), dp(this, 20), dp(this, 36))
        }
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        activity.setContentView(scroll)
        return content
    }

    fun text(parent: LinearLayout, value: String, size: Float = 16f, color: Int = ink, bold: Boolean = false): TextView {
        val view = TextView(parent.context).apply {
            text = value
            textSize = size
            setTextColor(color)
            setLineSpacing(0f, 1.18f)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
        parent.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(parent, 10)
        })
        return view
    }

    fun title(parent: LinearLayout, value: String) = text(parent, value, 30f, ink, true)
    fun section(parent: LinearLayout, value: String) = text(parent, value, 20f, ink, true).apply {
        (layoutParams as LinearLayout.LayoutParams).topMargin = dp(parent, 18)
    }
    fun caption(parent: LinearLayout, value: String) = text(parent, value, 13f, muted)

    fun row(parent: LinearLayout, weightSum: Float = 0f): LinearLayout {
        val row = LinearLayout(parent.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            if (weightSum > 0) this.weightSum = weightSum
        }
        parent.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return row
    }

    fun input(parent: LinearLayout, label: String, value: String = "", inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val layout = TextInputLayout(parent.context).apply {
            hint = label
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            boxStrokeColor = primary
            hintTextColor = ColorStateList.valueOf(muted)
        }
        val edit = EditText(parent.context).apply {
            this.inputType = inputType
            setText(value)
            setTextColor(ink)
            setTextSize(16f)
            minHeight = dp(this, 54)
            setSingleLine(true)
        }
        layout.addView(edit, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        parent.addView(layout, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(parent, 10)
        })
        return edit
    }

    fun spinner(parent: LinearLayout, label: String, values: List<String>): Spinner {
        text(parent, label, 13f, muted, true)
        val spinner = Spinner(parent.context)
        spinner.adapter = android.widget.ArrayAdapter(parent.context, android.R.layout.simple_spinner_dropdown_item, values)
        spinner.minimumHeight = dp(parent, 52)
        parent.addView(spinner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(parent, 12)
        })
        return spinner
    }

    fun button(parent: LinearLayout, label: String, primaryButton: Boolean = true, action: () -> Unit): MaterialButton {
        val button = MaterialButton(parent.context).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            minHeight = dp(this, 52)
            cornerRadius = dp(this, 14)
            setOnClickListener { action() }
            if (primaryButton) {
                backgroundTintList = ColorStateList.valueOf(primary)
                setTextColor(Color.WHITE)
            } else {
                backgroundTintList = ColorStateList.valueOf(Color.rgb(229, 239, 235))
                setTextColor(primary)
            }
        }
        parent.addView(button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(parent, 8)
            bottomMargin = dp(parent, 8)
        })
        return button
    }

    fun card(parent: LinearLayout): Pair<MaterialCardView, LinearLayout> {
        val card = MaterialCardView(parent.context).apply {
            radius = dp(this, 18).toFloat()
            cardElevation = 0f
            strokeWidth = dp(this, 1)
            strokeColor = line
            setCardBackgroundColor(Color.WHITE)
            isClickable = false
        }
        val content = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this, 16), dp(this, 16), dp(this, 16), dp(this, 16))
        }
        card.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        parent.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(parent, 6)
            bottomMargin = dp(parent, 10)
        })
        return card to content
    }

    fun badge(parent: LinearLayout, label: String, color: Int): TextView {
        val view = TextView(parent.context).apply {
            text = label.uppercase(Locale.US)
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dp(this, 32)
            setPadding(dp(this, 12), dp(this, 5), dp(this, 12), dp(this, 5))
            background = GradientDrawable().apply {
                cornerRadius = 16 * parent.resources.displayMetrics.density
                setColor(color)
            }
        }
        parent.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(parent, 8)
        })
        return view
    }

    fun ratingColor(rating: Rating) = when (rating) {
        Rating.HIGH -> high
        Rating.MEDIUM -> medium
        Rating.LOW -> low
        Rating.UNPROFITABLE -> bad
        Rating.UNAVAILABLE -> muted
    }

    fun money(value: Double): String = NumberFormat.getCurrencyInstance(Locale.US).format(value)
    fun percent(value: Double): String = String.format(Locale.US, "%.1f%%", value)
    fun number(value: Double): String = String.format(Locale.US, "%.2f", value)
    fun double(edit: EditText): Double? {
        val raw = edit.text.toString().trim()
        if (raw.isBlank()) return null
        val value = raw.toDoubleOrNull()
        if (value == null || !value.isFinite()) {
            edit.error = "Enter a valid number"
            edit.requestFocus()
            throw IllegalArgumentException(edit.hint?.toString() ?: "Invalid number")
        }
        return value
    }

    fun requiredDouble(edit: EditText): Double {
        val value = double(edit)
        if (value == null || value <= 0) {
            edit.error = "Enter a value greater than zero"
            edit.requestFocus()
            throw IllegalArgumentException(edit.hint?.toString() ?: "Invalid number")
        }
        return value
    }
}
