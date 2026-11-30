package org.akefadaka.aegis.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

object AegisComponents {
    fun page(c: Context) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(AegisDesign.dp(c, 20), AegisDesign.dp(c, 20), AegisDesign.dp(c, 20), AegisDesign.dp(c, 30))
        setBackgroundColor(AegisDesign.background)
    }

    fun card(c: Context, title: String, subtitle: String? = null) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(AegisDesign.dp(c, 18), AegisDesign.dp(c, 17), AegisDesign.dp(c, 18), AegisDesign.dp(c, 18))
        background = AegisDesign.panel(c, true)
        elevation = AegisDesign.dp(c, 2).toFloat()
        addView(View(c).apply {
            background = GradientDrawable().apply {
                setColor(AegisDesign.primary)
                cornerRadius = AegisDesign.dp(c, 3).toFloat()
            }
        }, LinearLayout.LayoutParams(AegisDesign.dp(c, 34), AegisDesign.dp(c, 3)).apply {
            bottomMargin = AegisDesign.dp(c, 12)
        })
        addView(AegisDesign.label(c, title.uppercase(), 12f, AegisDesign.info, true))
        if (!subtitle.isNullOrBlank()) addView(AegisDesign.label(c, subtitle, 12f, AegisDesign.secondaryText))
    }

    fun addCard(parent: LinearLayout, card: View) {
        parent.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = AegisDesign.dp(parent.context, 15)
        })
    }

    fun button(c: Context, label: String, action: () -> Unit) = Button(c).apply {
        text = label
        contentDescription = label
        isFocusable = true
        isAllCaps = false
        textSize = 14f
        minHeight = AegisDesign.dp(c, 48)
        setPadding(AegisDesign.dp(c, 16), AegisDesign.dp(c, 8), AegisDesign.dp(c, 16), AegisDesign.dp(c, 8))
        setTextColor(AegisDesign.primaryText)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(AegisDesign.primary, 0xFF8AEAF0.toInt())).apply {
            cornerRadius = AegisDesign.dp(c, 14).toFloat()
        }
        setOnClickListener { action() }
    }

    fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(button(parent.context, label, action), LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = AegisDesign.dp(parent.context, 8)
        })
    }

    fun status(c: Context, label: String, color: Int = AegisDesign.info) = TextView(c).apply {
        text = label
        textSize = 11f
        letterSpacing = 0.04f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(AegisDesign.dp(c, 12), AegisDesign.dp(c, 9), AegisDesign.dp(c, 12), AegisDesign.dp(c, 9))
        background = GradientDrawable().apply {
            setColor(0x223FAFC4)
            cornerRadius = AegisDesign.dp(c, 12).toFloat()
            setStroke(AegisDesign.dp(c, 1), 0x554FAFC4)
        }
    }

    fun progress(c: Context) = ProgressBar(c).apply {
        isIndeterminate = true
        visibility = View.GONE
        indeterminateTintList = android.content.res.ColorStateList.valueOf(AegisDesign.primary)
        minimumHeight = AegisDesign.dp(c, 28)
    }

    fun sectionLabel(c: Context, text: String) =
        AegisDesign.label(c, text.uppercase(), 10f, AegisDesign.mutedText, true).apply {
            letterSpacing = 0.12f
            setPadding(2, AegisDesign.dp(c, 6), 2, AegisDesign.dp(c, 10))
        }
}
