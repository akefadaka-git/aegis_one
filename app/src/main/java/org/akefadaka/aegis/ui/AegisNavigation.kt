package org.akefadaka.aegis.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView

enum class AegisDestination(val title: String, val shortLabel: String) {
    DASHBOARD("Security dashboard", "Home"),
    ANTIVIRUS("Antivirus", "Protect"),
    FILE_SCAN("Malware inspection", "Scan"),
    APP_SECURITY("App security", "Apps"),
    SPAM_PROTECTION("Spam & phishing protection", "Spam"),
    SYSTEM("System security", "System"),
    NETWORK_SECURITY("Network security", "Network"),
    ANTI_THEFT("Anti-theft", "Alarm"),
    HISTORY("Security history", "History"),
    PRIVACY("Privacy review", "Privacy"),
    ENCRYPTION("Encryption & vault", "Vault"),
    SETTINGS("Settings", "Settings"),
    ABOUT("About & help", "About")
}

class AegisAppShell(context: Context, private val navigate: (AegisDestination) -> Unit) : LinearLayout(context) {
    val destinationContainer = FrameLayout(context)
    private val tablet = resources.configuration.screenWidthDp >= 600

    init {
        orientation = if (tablet) HORIZONTAL else VERTICAL
        setBackgroundColor(AegisDesign.background)
        val main = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(AegisDesign.background)
        }
        main.addView(header(), LinearLayout.LayoutParams(-1, AegisDesign.dp(context, 72)))
        main.addView(destinationContainer, LinearLayout.LayoutParams(-1, 0, 1f))
        if (!tablet) main.addView(bottomBar(), LinearLayout.LayoutParams(-1, AegisDesign.dp(context, 70)))
        if (tablet) {
            addView(sidebar(), LinearLayout.LayoutParams(AegisDesign.dp(context, 204), -1))
            addView(main, LinearLayout.LayoutParams(0, -1, 1f))
        } else addView(main, LinearLayout.LayoutParams(-1, -1))
    }

    private fun header(): View = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(AegisDesign.dp(context, 18), 0, AegisDesign.dp(context, 16), 0)
        setBackgroundColor(AegisDesign.surface)
        val mark = TextView(context).apply {
            text = "A"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(AegisDesign.primaryText)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(AegisDesign.primary, 0xFF4D9FCE.toInt())).apply {
                cornerRadius = AegisDesign.dp(context, 13).toFloat()
            }
        }
        mark.contentDescription = "AEGIS ONE home"
        mark.isClickable = true
        mark.isFocusable = true
        mark.setOnClickListener { navigate(AegisDestination.DASHBOARD) }
        addView(mark, LinearLayout.LayoutParams(AegisDesign.dp(context, 42), AegisDesign.dp(context, 42)).apply {
            marginEnd = AegisDesign.dp(context, 12)
        })
        val brand = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            addView(AegisDesign.label(context, "AEGIS ONE", 16f, AegisDesign.text, true))
            addView(AegisDesign.label(context, "INTELLIGENT ANDROID SECURITY", 8f, AegisDesign.mutedText, true))
        }
        brand.isClickable = true
        brand.isFocusable = true
        brand.contentDescription = "AEGIS ONE home"
        brand.setOnClickListener { navigate(AegisDestination.DASHBOARD) }
        addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        if (tablet) addView(AegisDesign.pill(context, "LOCAL-FIRST", AegisDesign.success))
        else addView(TextView(context).apply {
            text = "⋮"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(AegisDesign.primary)
            contentDescription = "Open navigation menu"
            setOnClickListener { showMenu(this) }
        }, LinearLayout.LayoutParams(AegisDesign.dp(context, 40), -1))
    }

    private fun bottomBar(): View = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setBackgroundColor(AegisDesign.surface)
        elevation = AegisDesign.dp(context, 12).toFloat()
        listOf(AegisDestination.DASHBOARD, AegisDestination.FILE_SCAN,
            AegisDestination.APP_SECURITY, AegisDestination.SYSTEM).forEach {
            addView(navItem(it), LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun sidebar(): View = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(AegisDesign.dp(context, 12), AegisDesign.dp(context, 20),
            AegisDesign.dp(context, 12), AegisDesign.dp(context, 14))
        setBackgroundColor(AegisDesign.surface)
        addView(AegisDesign.label(context, "CONTROL CENTER", 10f, AegisDesign.mutedText, true))
        AegisDestination.values().forEach {
            addView(navItem(it), LinearLayout.LayoutParams(-1, AegisDesign.dp(context, 48)))
        }
        addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        addView(AegisDesign.label(context, "LOCAL • USER CONTROLLED", 9f, AegisDesign.secondaryText))
        addView(AegisDesign.pill(context, "PROTECTION FOUNDATION", AegisDesign.info))
    }

    private fun navItem(destination: AegisDestination): View {
        val glyph = when (destination) {
            AegisDestination.DASHBOARD -> "⌂"
            AegisDestination.ANTIVIRUS -> "◇"
            AegisDestination.FILE_SCAN -> "⌕"
            AegisDestination.APP_SECURITY -> "▦"
            AegisDestination.SPAM_PROTECTION -> "✉"
            AegisDestination.SYSTEM -> "◉"
            AegisDestination.NETWORK_SECURITY -> "⌁"
            AegisDestination.ANTI_THEFT -> "◈"
            AegisDestination.HISTORY -> "◷"
            AegisDestination.PRIVACY -> "◌"
            AegisDestination.ENCRYPTION -> "▣"
            AegisDestination.SETTINGS -> "⚙"
            AegisDestination.ABOUT -> "ⓘ"
        }
        return TextView(context).apply {
            text = if (tablet) glyph + "   " + destination.shortLabel else glyph + " " + destination.shortLabel
            textSize = if (tablet) 12f else 10f
            gravity = Gravity.CENTER
            setTextColor(AegisDesign.secondaryText)
            setPadding(AegisDesign.dp(context, 5), AegisDesign.dp(context, 7),
                AegisDesign.dp(context, 5), AegisDesign.dp(context, 7))
            isFocusable = true
            contentDescription = "Open " + destination.title
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.TRANSPARENT)
                cornerRadius = AegisDesign.dp(context, 12).toFloat()
            }
            setOnClickListener {
                setTextColor(AegisDesign.primary)
                navigate(destination)
            }
        }
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(context, anchor)
        AegisDestination.values().forEachIndexed { index, destination ->
            popup.menu.add(0, index, index, destination.title)
        }
        popup.setOnMenuItemClickListener { item ->
            AegisDestination.values().getOrNull(item.itemId)?.let(navigate)
            true
        }
        popup.show()
    }
}
