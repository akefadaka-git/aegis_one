package org.akefadaka.aegis.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView

/** AEGIS visual language: deep navy surfaces, restrained cyan energy, readable contrast. */
object AegisDesign {
    val background = Color.rgb(5, 12, 23)
    val surface = Color.rgb(12, 23, 38)
    val surfaceRaised = Color.rgb(17, 33, 52)
    val surfaceHighlight = Color.rgb(23, 45, 67)
    val primary = Color.rgb(87, 222, 235)
    val primaryText = Color.rgb(4, 19, 31)
    val text = Color.rgb(239, 247, 255)
    val secondaryText = Color.rgb(155, 178, 201)
    val mutedText = Color.rgb(111, 137, 163)
    val outline = Color.rgb(39, 67, 91)
    val success = Color.rgb(83, 220, 164)
    val warning = Color.rgb(255, 197, 92)
    val critical = Color.rgb(255, 119, 119)
    val info = Color.rgb(111, 207, 244)

    fun dp(c: Context, value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), c.resources.displayMetrics).toInt()

    fun panel(c: Context, raised: Boolean = false) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (raised) intArrayOf(surfaceHighlight, surfaceRaised) else intArrayOf(surfaceRaised, surface)
    ).apply {
        cornerRadius = dp(c, 20).toFloat()
        setStroke(dp(c, 1), outline)
    }

    fun accentPanel(c: Context) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.rgb(18, 62, 82), Color.rgb(12, 30, 49), surface)
    ).apply {
        cornerRadius = dp(c, 24).toFloat()
        setStroke(dp(c, 1), Color.rgb(44, 123, 145))
    }

    fun label(c: Context, value: String, size: Float = 14f, color: Int = text, bold: Boolean = false) =
        TextView(c).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp(c, 4), 0, dp(c, 5))
            setLineSpacing(dp(c, 2).toFloat(), 1.04f)
            includeFontPadding = true
        }

    fun pill(c: Context, value: String, color: Int = primary) = TextView(c).apply {
        text = value
        textSize = 10f
        letterSpacing = 0.08f
        setTextColor(color)
        gravity = Gravity.CENTER
        setPadding(dp(c, 11), dp(c, 7), dp(c, 11), dp(c, 7))
        background = GradientDrawable().apply {
            setColor(Color.argb(28, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(c, 30).toFloat()
            setStroke(dp(c, 1), Color.argb(100, Color.red(color), Color.green(color), Color.blue(color)))
        }
    }
}
