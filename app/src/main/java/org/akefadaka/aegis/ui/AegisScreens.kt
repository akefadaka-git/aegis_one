package org.akefadaka.aegis.ui

import android.app.Activity
import android.app.role.RoleManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import org.akefadaka.aegis.SpamProtectionEngine

data class AegisScreen(
    val view: View,
    val posture: TextView? = null,
    val systemResults: TextView? = null,
    val fileResults: TextView? = null,
    val scanProgress: ProgressBar? = null,
    val scanStatus: TextView? = null,
    val appResults: TextView? = null,
    val appProgress: ProgressBar? = null,
    val appStatus: TextView? = null,
    val callRoleStatus: TextView? = null,
    val deviceAdminStatus: TextView? = null
)

object AegisScreens {
    fun create(
        c: Context,
        d: AegisDestination,
        onSystem: () -> Unit,
        onChoose: () -> Unit,
        onApps: () -> Unit,
        onAlarm: () -> Unit,
        onStop: () -> Unit,
        onSettings: () -> Unit,
        onNavigate: (AegisDestination) -> Unit,
        onEnableDeviceAdmin: () -> Unit,
        onLockDevice: () -> Unit,
        onExportVault: () -> Unit,
        onImportVault: () -> Unit,
        deviceAdminActive: Boolean
    ): AegisScreen {
        val page = AegisComponents.page(c)
        var posture: TextView? = null
        var system: TextView? = null
        var file: TextView? = null
        var scan: ProgressBar? = null
        var scanLabel: TextView? = null
        var apps: TextView? = null
        var appProgress: ProgressBar? = null
        var appLabel: TextView? = null
        var callRoleLabel: TextView? = null
        var deviceAdminLabel: TextView? = null

        page.addView(AegisDesign.label(c, "AEGIS SECURITY / " + d.shortLabel.uppercase(), 9f, AegisDesign.primary, true))
        page.addView(AegisDesign.label(c, d.title, 26f, AegisDesign.text, true))
        page.addView(AegisDesign.label(c, "Private by design  •  Local-first  •  User controlled", 11f, AegisDesign.secondaryText))

        when (d) {
            AegisDestination.DASHBOARD -> {
                val hero = LinearLayout(c).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(AegisDesign.dp(c, 20), AegisDesign.dp(c, 21),
                        AegisDesign.dp(c, 20), AegisDesign.dp(c, 20))
                    background = AegisDesign.accentPanel(c)
                }
                hero.addView(AegisDesign.pill(c, "DEVICE SECURITY OVERVIEW", AegisDesign.info))
                hero.addView(AegisDesign.label(c, "Your device.\\nYour control.", 29f, AegisDesign.text, true).apply {
                    setPadding(0, AegisDesign.dp(c, 13), 0, AegisDesign.dp(c, 7))
                })
                hero.addView(AegisDesign.label(c,
                    "A clear view of Android security signals and local inspection tools.",
                    13f, AegisDesign.secondaryText))
                posture = AegisComponents.status(c, "CHECKING DEVICE SIGNALS…")
                hero.addView(posture)
                AegisComponents.addButton(hero, "Run security assessment", onSystem)
                AegisComponents.addCard(page, hero)

                page.addView(AegisComponents.sectionLabel(c, "Protection workspace"))
                val overview = AegisComponents.card(c, "AVAILABLE SECURITY TOOLS",
                    "Choose a module to inspect the signals Android makes available.")
                val modules = listOf(
                    AegisDestination.SYSTEM to "Device posture and security settings",
                    AegisDestination.NETWORK_SECURITY to "Live connection and VPN status",
                    AegisDestination.FILE_SCAN to "User-selected file inspection",
                    AegisDestination.APP_SECURITY to "Launcher-visible app declarations",
                    AegisDestination.SPAM_PROTECTION to "Offline message and phishing analysis",
                    AegisDestination.ANTI_THEFT to "User-approved device lock and local alarm"
                )
                modules.forEach { (destination, description) ->
                    val tile = LinearLayout(c).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(AegisDesign.dp(c, 12), AegisDesign.dp(c, 10),
                            AegisDesign.dp(c, 12), AegisDesign.dp(c, 10))
                        background = AegisDesign.panel(c)
                    }
                    tile.addView(AegisDesign.label(c, destination.shortLabel.uppercase(), 10f, AegisDesign.primary, true))
                    tile.addView(AegisDesign.label(c, description, 11f, AegisDesign.secondaryText))
                    AegisComponents.addButton(tile, destination.title) { onNavigate(destination) }
                    overview.addView(tile, LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = AegisDesign.dp(c, 8)
                    })
                }
                AegisComponents.addCard(page, overview)

                val boundary = AegisComponents.card(c, "TRANSPARENT BY DESIGN",
                    "Protection claims are limited to verified Android capabilities.")
                boundary.addView(AegisDesign.label(c,
                    "This build provides local inspection foundations. It is not a complete antivirus engine and does not activate VPN, remote lock/wipe, continuous monitoring, or a secure vault.",
                    12f, AegisDesign.secondaryText))
                boundary.addView(AegisDesign.pill(c, "FOUNDATION BUILD • NOT A SECURITY CERTIFICATION",
                    AegisDesign.warning))
                AegisComponents.addCard(page, boundary)
            }

            AegisDestination.ANTIVIRUS -> {
                val card = AegisComponents.card(c, "PROTECTION STATUS",
                    "Local inspection foundation; not a complete antivirus engine.")
                card.addView(AegisDesign.label(c,
                    "No cloud reputation service, continuously updated malware database, or full-device scan is configured. Android sandbox boundaries remain in force.",
                    12f, AegisDesign.secondaryText))
                card.addView(AegisDesign.pill(c, "LIMITED LOCAL INSPECTION", AegisDesign.warning))
                AegisComponents.addButton(card, "Open malware inspection") { onNavigate(AegisDestination.FILE_SCAN) }
                AegisComponents.addButton(card, "Review installed apps") { onNavigate(AegisDestination.APP_SECURITY) }
                AegisComponents.addCard(page, card)
            }

            AegisDestination.FILE_SCAN -> {
                val card = AegisComponents.card(c, "LOCAL FILE INSPECTION",
                    "Choose a file using Android's secure document picker.")
                card.addView(AegisDesign.label(c,
                    "Checks SHA-256, the harmless EICAR test marker, selected file signatures, and executable/script indicators. This is not a complete malware engine.",
                    12f, AegisDesign.secondaryText))
                AegisComponents.addButton(card, "Choose file to inspect", onChoose)
                scan = AegisComponents.progress(c)
                scanLabel = AegisComponents.status(c, "READY • CHOOSE A FILE TO BEGIN")
                file = AegisDesign.label(c, "No file inspected yet.", 12f, AegisDesign.text)
                card.addView(scan)
                card.addView(scanLabel)
                card.addView(file)
                AegisComponents.addCard(page, card)
            }

            AegisDestination.APP_SECURITY -> {
                val card = AegisComponents.card(c, "INSTALLED APP INVENTORY",
                    "Load visible apps, view their icons, and inspect declared permissions.")
                card.addView(AegisDesign.label(c,
                    "Open any app to review its package name, version, requested permissions, grant status, and capability indicators. Android may limit package visibility; these checks do not detect malware.",
                    12f, AegisDesign.secondaryText))
                AegisComponents.addButton(card, "Load installed apps", onApps)
                appProgress = AegisComponents.progress(c)
                appLabel = AegisComponents.status(c, "READY • APP INVENTORY NOT LOADED")
                apps = AegisDesign.label(c, "Select Load installed apps to retrieve the app inventory from Android.", 12f, AegisDesign.text)
                card.addView(appProgress)
                card.addView(appLabel)
                card.addView(apps)
                AegisComponents.addCard(page, card)
            }

            AegisDestination.SPAM_PROTECTION -> {
                val card = AegisComponents.card(c, "MESSAGE & LINK SAFETY",
                    "Analyze text you choose to paste. Nothing is read from SMS, notifications, or other apps.")
                card.addView(AegisDesign.label(c,
                    "Checks urgency, credential requests, payment pressure, impersonation language, and suspicious URL structure. Analysis is offline and heuristic; it cannot confirm whether a sender or website is genuine.",
                    12f, AegisDesign.secondaryText))
                val messageInput = EditText(c).apply {
                    hint = "Paste a suspicious message or link here"
                    textSize = 14f
                    minLines = 5
                    maxLines = 10
                    gravity = android.view.Gravity.TOP or android.view.Gravity.START
                    setTextColor(AegisDesign.text)
                    setHintTextColor(AegisDesign.mutedText)
                    setPadding(AegisDesign.dp(c, 12), AegisDesign.dp(c, 12),
                        AegisDesign.dp(c, 12), AegisDesign.dp(c, 12))
                    background = AegisDesign.panel(c)
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or
                        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                }
                val result = AegisDesign.label(c, "No message analyzed yet.", 12f, AegisDesign.text)
                card.addView(messageInput, LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = AegisDesign.dp(c, 10)
                    bottomMargin = AegisDesign.dp(c, 8)
                })
                AegisComponents.addButton(card, "Analyze message locally") {
                    val value = messageInput.text?.toString().orEmpty().trim()
                    if (value.isBlank()) {
                        result.text = "Enter or paste message text before analysis."
                    } else {
                        val analysis = SpamProtectionEngine.analyze(value)
                        val color = when (analysis.risk) {
                            org.akefadaka.aegis.MessageRisk.HIGH -> AegisDesign.critical
                            org.akefadaka.aegis.MessageRisk.REVIEW -> AegisDesign.warning
                            org.akefadaka.aegis.MessageRisk.LOW -> AegisDesign.success
                        }
                        result.setTextColor(color)
                        result.text = buildString {
                            appendLine("RISK: " + analysis.risk.name + " • SCORE: " + analysis.score + "/100")
                            appendLine()
                            appendLine("WHY THIS WAS FLAGGED")
                            analysis.reasons.forEach { appendLine("• " + it) }
                            if (analysis.urls.isNotEmpty()) {
                                appendLine()
                                appendLine("LINKS FOUND")
                                analysis.urls.forEach { appendLine("• " + it) }
                            }
                            appendLine()
                            append("Do not share passwords, PINs, OTPs, or recovery codes. Verify requests through a known official channel.")
                        }
                        val prefs = c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                        val oldHistory = prefs.getString("entries", "").orEmpty()
                        val entry = System.currentTimeMillis().toString() + "|" +
                            analysis.risk.name + "|Message analyzed; " + analysis.urls.size + " link(s). Content not retained."
                        prefs.edit().putString("entries", (entry + "\n" + oldHistory)
                            .lines().take(30).joinToString("\n")).apply()
                    }
                }
                card.addView(result)
                val history = c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                    .getString("entries", "").orEmpty()
                if (history.isNotBlank()) {
                    card.addView(AegisDesign.label(c, "RECENT LOCAL ANALYSES", 10f, AegisDesign.info, true))
                    history.lines().take(10).forEach { line ->
                        val parts = line.split("|", limit = 3)
                        if (parts.size == 3) card.addView(AegisDesign.label(c,
                            parts[1] + " • " + parts[2], 11f, AegisDesign.secondaryText))
                    }
                }
                AegisComponents.addCard(page, card)

                val callCard = AegisComponents.card(c, "OPTIONAL CALL SCREENING",
                    "Blocks only phone numbers you explicitly add. Android controls the screening role.")
                val callStatus = AegisComponents.status(c, "CALL SCREENING ROLE NOT CHECKED")
                callRoleLabel = callStatus
                callCard.addView(callStatus)
                AegisComponents.addButton(callCard, "Enable / check Android call-screening role") {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        callStatus.text = "Call screening role requires Android 10 or later."
                    } else {
                        val manager = c.getSystemService(RoleManager::class.java)
                        when {
                            manager == null || !manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) ->
                                callStatus.text = "This Android device does not expose the call-screening role."
                            manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) ->
                                callStatus.text = "ACTIVE • Only your local blocked-number list is enforced."
                            else -> {
                                callStatus.text = "Approve the Android role request to activate screening."
                                (c as? Activity)?.startActivityForResult(
                                    manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                                    4208
                                )
                            }
                        }
                    }
                }
                val blockedInput = EditText(c).apply {
                    hint = "Phone number in international format (+251...)"
                    textSize = 14f
                    setSingleLine(true)
                    setTextColor(AegisDesign.text)
                    setHintTextColor(AegisDesign.mutedText)
                    setPadding(AegisDesign.dp(c, 12), AegisDesign.dp(c, 12),
                        AegisDesign.dp(c, 12), AegisDesign.dp(c, 12))
                    background = AegisDesign.panel(c)
                    inputType = android.text.InputType.TYPE_CLASS_PHONE
                }
                callCard.addView(blockedInput)
                val blockedList = AegisDesign.label(c, "", 11f, AegisDesign.secondaryText)
                fun refreshBlockedList() {
                    val numbers = c.getSharedPreferences(
                        org.akefadaka.aegis.AegisCallScreeningService.PREFERENCES, Context.MODE_PRIVATE
                    ).getStringSet(
                        org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS, emptySet()
                    ).orEmpty().sorted()
                    blockedList.text = if (numbers.isEmpty()) "No blocked numbers configured." else
                        "BLOCKED NUMBERS\n" + numbers.joinToString("\n")
                }
                AegisComponents.addButton(callCard, "Add number to local block list") {
                    val normalized = blockedInput.text?.toString().orEmpty().trim().replace(Regex("[^0-9+]"), "")
                    val digits = normalized.count { it.isDigit() }
                    if (digits !in 7..15 || normalized.count { it == '+' } > 1 ||
                        (normalized.contains('+') && !normalized.startsWith('+'))) {
                        blockedList.text = "Enter a valid phone number with 7–15 digits."
                    } else {
                        val prefs = c.getSharedPreferences(
                            org.akefadaka.aegis.AegisCallScreeningService.PREFERENCES, Context.MODE_PRIVATE
                        )
                        val updated = prefs.getStringSet(
                            org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS, emptySet()
                        ).orEmpty().toMutableSet()
                        updated.add(normalized)
                        prefs.edit().putStringSet(
                            org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS, updated
                        ).apply()
                        blockedInput.text?.clear()
                        refreshBlockedList()
                    }
                }
                AegisComponents.addButton(callCard, "Clear blocked-number list") {
                    c.getSharedPreferences(
                        org.akefadaka.aegis.AegisCallScreeningService.PREFERENCES, Context.MODE_PRIVATE
                    ).edit().remove(org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS).apply()
                    refreshBlockedList()
                }
                callCard.addView(blockedList)
                callCard.addView(AegisDesign.label(c,
                    "Calls are not inspected until you grant the Android role. Only exact normalized number matches are rejected. SMS is never read or filtered.",
                    11f, AegisDesign.secondaryText))
                refreshBlockedList()
                AegisComponents.addCard(page, callCard)
            }


            AegisDestination.NETWORK_SECURITY -> {
                val card = AegisComponents.card(c, "LIVE NETWORK POSTURE",
                    "Read-only status from Android ConnectivityManager. No traffic is captured or inspected.")
                val summary = AegisDesign.label(c, "Checking the active Android network…", 12f, AegisDesign.text)
                card.addView(summary)
                fun refreshNetwork() {
                    val connectivity = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    val active = runCatching { connectivity.activeNetwork }.getOrNull()
                    val caps = active?.let { runCatching { connectivity.getNetworkCapabilities(it) }.getOrNull() }
                    if (caps == null) {
                        summary.text = "DISCONNECTED / UNKNOWN\nAndroid did not expose an active network with readable capabilities."
                        summary.setTextColor(AegisDesign.warning)
                        return
                    }
                    val transports = buildList {
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Mobile data")
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("Ethernet")
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("Bluetooth")
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
                    }
                    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    val vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    summary.text = buildString {
                        appendLine(if (validated) "INTERNET VALIDATED BY ANDROID" else if (hasInternet) "INTERNET NOT VALIDATED" else "NO INTERNET CAPABILITY")
                        appendLine("Active transport: " + (transports.ifEmpty { listOf("Unknown transport") }.joinToString(", ")))
                        appendLine("VPN transport: " + if (vpn) "ACTIVE" else "NOT DETECTED")
                        appendLine("Internet capability: " + if (hasInternet) "PRESENT" else "ABSENT")
                        append("Validation signal: " + if (validated) "YES" else "NO")
                    }
                    summary.setTextColor(if (validated) AegisDesign.success else AegisDesign.warning)
                }
                refreshNetwork()
                AegisComponents.addButton(card, "Refresh network status") { refreshNetwork() }
                AegisComponents.addButton(card, "Open Android VPN settings") {
                    runCatching { c.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { runCatching { c.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                }
                AegisComponents.addButton(card, "Open Wi-Fi settings") {
                    runCatching { c.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { runCatching { c.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                }
                card.addView(AegisDesign.label(c,
                    "Scope: current default network only. This module does not inspect DNS, certificates, packets, app connections, captive portals, or public-IP exposure. VPN transport does not verify provider trust or leak resistance.",
                    11f, AegisDesign.secondaryText))
                AegisComponents.addCard(page, card)
            }

            AegisDestination.SYSTEM -> {
                val card = AegisComponents.card(c, "ANDROID SECURITY SIGNALS",
                    "Read-only device posture and configuration checks.")
                card.addView(AegisDesign.label(c,
                    "GOOGLE PLAY PROTECT: STATUS NOT EXPOSED TO THIRD-PARTY APPS BY A RELIABLE PUBLIC ANDROID API. Check the authoritative status in Google Play Store → profile → Play Protect.",
                    11f, AegisDesign.warning))
                AegisComponents.addButton(card, "Open Google Play Store") {
                    val launch = c.packageManager.getLaunchIntentForPackage("com.android.vending")
                    if (launch != null) runCatching { c.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    else runCatching { c.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                AegisComponents.addButton(card, "Refresh system check", onSystem)
                system = AegisDesign.label(c, "Collecting available signals…", 12f, AegisDesign.text)
                card.addView(system)
                AegisComponents.addButton(card, "Open Android security settings", onSettings)
                AegisComponents.addCard(page, card)
            }

            AegisDestination.ANTI_THEFT -> {
                val card = AegisComponents.card(c, "DEVICE RECOVERY & LOCK",
                    "Local, user-triggered anti-theft actions. No covert location tracking, remote wipe, or background surveillance.")
                val adminStatus = AegisDesign.pill(c,
                    if (deviceAdminActive) "DEVICE LOCK AUTHORIZED" else "DEVICE LOCK NOT AUTHORIZED",
                    if (deviceAdminActive) AegisDesign.success else AegisDesign.warning)
                deviceAdminLabel = adminStatus
                card.addView(adminStatus)
                card.addView(AegisDesign.label(c,
                    "AEGIS requests only Android's force-lock policy. Android displays the authorization prompt. Device wipe, password reset and policy changes are not requested.",
                    12f, AegisDesign.secondaryText))
                AegisComponents.addButton(card, "Enable user-approved device lock", onEnableDeviceAdmin)
                AegisComponents.addButton(card, "Lock device now", onLockDevice)
                AegisComponents.addButton(card, "Sound alarm for 10 seconds", onAlarm)
                AegisComponents.addButton(card, "Stop alarm", onStop)
                AegisComponents.addButton(card, "Open Android security settings", onSettings)
                AegisComponents.addCard(page, card)
            }

            AegisDestination.HISTORY -> {
                val card = AegisComponents.card(c, "LOCAL SECURITY ACTIVITY",
                    "On-device analysis history. Message contents and URLs are not stored.")
                val history = c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                    .getString("entries", "").orEmpty()
                val entries = history.lines().filter { it.isNotBlank() }.take(30)
                if (entries.isEmpty()) {
                    card.addView(AegisDesign.label(c,
                        "No local analysis events yet. Run a message or link analysis to create a privacy-safe entry.",
                        12f, AegisDesign.secondaryText))
                } else {
                    entries.forEach { entry ->
                        val parts = entry.split("|", limit = 3)
                        if (parts.size == 3) {
                            val time = parts[0].toLongOrNull()?.let {
                                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                                    .format(java.util.Date(it))
                            } ?: "Time unavailable"
                            val color = when (parts[1]) {
                                "HIGH" -> AegisDesign.critical
                                "REVIEW" -> AegisDesign.warning
                                else -> AegisDesign.success
                            }
                            card.addView(AegisDesign.label(c, parts[1] + " • " + time, 12f, color, true))
                            card.addView(AegisDesign.label(c, parts[2], 11f, AegisDesign.secondaryText))
                        }
                    }
                }
                AegisComponents.addButton(card, "Clear local analysis history") {
                    android.app.AlertDialog.Builder(c)
                        .setTitle("Clear local history?")
                        .setMessage("This removes saved analysis timestamps and risk labels from this device. It does not change call-blocking rules.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear") { _, _ ->
                            c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                                .edit().clear().apply()
                            card.removeAllViews()
                            card.addView(AegisDesign.label(c, "Local analysis history cleared.", 12f, AegisDesign.success))
                        }.show()
                }
                AegisComponents.addCard(page, card)
            }
            AegisDestination.PRIVACY -> {
                val card = AegisComponents.card(c, "AEGIS ONE PRIVACY ACCESS",
                    "Read-only review of special access granted to this app. These checks do not inspect other apps.")
                val appOps = c.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                val usageAllowed = runCatching {
                    appOps?.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName
                    ) == AppOpsManager.MODE_ALLOWED
                }.getOrDefault(false)
                val overlayAllowed = runCatching { Settings.canDrawOverlays(c) }.getOrDefault(false)
                val installAllowed = runCatching {
                    c.packageManager.canRequestPackageInstalls()
                }.getOrDefault(false)
                val notificationPolicyAllowed = runCatching {
                    (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                        .isNotificationPolicyAccessGranted
                }.getOrDefault(false)

                fun accessLine(label: String, granted: Boolean, explanation: String) {
                    card.addView(AegisDesign.label(
                        c, (if (granted) "GRANTED" else "NOT GRANTED") + " • " + label,
                        12f, if (granted) AegisDesign.warning else AegisDesign.success, true
                    ))
                    card.addView(AegisDesign.label(c, explanation, 11f, AegisDesign.secondaryText))
                }
                accessLine("Usage access", usageAllowed,
                    "Allows this app to read app-usage statistics. AEGIS does not need this access for current features.")
                accessLine("Display over other apps", overlayAllowed,
                    "Allows floating windows over other apps. Not required by current protection modules.")
                accessLine("Install unknown apps", installAllowed,
                    "Allows this app to request APK installation. APK inspection does not require installation access.")
                accessLine("Do Not Disturb policy access", notificationPolicyAllowed,
                    "Allows changing notification interruption policy. Not required by current protection modules.")

                fun openPrivacySetting(action: String, packageScoped: Boolean = false) {
                    val intent = Intent(action).apply {
                        if (packageScoped) data = Uri.parse("package:" + c.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { c.startActivity(intent) }.onFailure {
                        runCatching { c.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
                AegisComponents.addButton(card, "Manage usage access") {
                    openPrivacySetting(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                }
                AegisComponents.addButton(card, "Manage display-over-apps access") {
                    openPrivacySetting(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true)
                }
                AegisComponents.addButton(card, "Manage unknown-app installation access") {
                    openPrivacySetting(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, true)
                }
                AegisComponents.addButton(card, "Manage Do Not Disturb access") {
                    openPrivacySetting(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                }
                card.addView(AegisDesign.label(c,
                    "Least-privilege status: current AEGIS features do not require these four special accesses. Keep each disabled unless a future feature clearly needs it. Android remains the authority for permission decisions.",
                    11f, AegisDesign.secondaryText))
                AegisComponents.addCard(page, card)
            }
            AegisDestination.ENCRYPTION -> {
                val store = org.akefadaka.aegis.AndroidPersonalVaultStore(c)
                val card = AegisComponents.card(c, "PERSONAL ENCRYPTED VAULT",
                    "AES-256-GCM encrypted note storage. The device key is held by Android Keystore; a separate random recovery code remains under your control.")
                val noteInput = EditText(c).apply {
                    hint = "Write a private note to encrypt"
                    minLines = 4
                    maxLines = 8
                    setTextColor(AegisDesign.text)
                    setHintTextColor(AegisDesign.mutedText)
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or
                        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    setPadding(AegisDesign.dp(c, 12), AegisDesign.dp(c, 12),
                        AegisDesign.dp(c, 12), AegisDesign.dp(c, 12))
                    background = AegisDesign.panel(c, raised = true)
                }
                val status = AegisDesign.label(c,
                    if (store.exists()) "ENCRYPTED VAULT FILE FOUND • LOCKED" else "NO VAULT CREATED",
                    12f, AegisDesign.secondaryText, true)
                card.addView(noteInput)
                card.addView(status)

                AegisComponents.addButton(card, "Create encrypted vault") {
                    runCatching { store.create(noteInput.text?.toString().orEmpty()) }
                        .onSuccess { recoveryCode ->
                            noteInput.text?.clear()
                            val codeView = TextView(c).apply {
                                text = recoveryCode
                                textSize = 16f
                                setTextColor(AegisDesign.text)
                                setTextIsSelectable(true)
                                setPadding(AegisDesign.dp(c, 16), AegisDesign.dp(c, 12),
                                    AegisDesign.dp(c, 16), AegisDesign.dp(c, 12))
                            }
                            android.app.AlertDialog.Builder(c)
                                .setTitle("SAVE YOUR RECOVERY CODE")
                                .setMessage("This random 256-bit code is shown once. Write it down and keep it somewhere safe outside this device. AEGIS has no operator recovery or cloud escrow. Losing both this device key and the code means the vault cannot be recovered.")
                                .setView(codeView)
                                .setCancelable(false)
                                .setPositiveButton("I saved my recovery code", null)
                                .show()
                            status.text = "VAULT CREATED • ENCRYPTED • LOCKED"
                            status.setTextColor(AegisDesign.success)
                        }
                        .onFailure { error ->
                            status.text = error.message ?: "Vault creation failed."
                            status.setTextColor(AegisDesign.critical)
                        }
                }
                AegisComponents.addButton(card, "Unlock encrypted vault") {
                    runCatching { store.unlock() }
                        .onSuccess { noteInput.setText(it); status.text = "UNLOCKED • DECRYPTED LOCALLY" }
                        .onFailure { error ->
                            status.text = error.message ?: "Vault unlock failed."
                            status.setTextColor(AegisDesign.critical)
                        }
                }
                AegisComponents.addButton(card, "Save encrypted changes") {
                    runCatching { store.replace(noteInput.text?.toString().orEmpty()) }
                        .onSuccess {
                            noteInput.text?.clear()
                            status.text = "SAVED • CIPHERTEXT UPDATED • LOCKED"
                            status.setTextColor(AegisDesign.success)
                        }
                        .onFailure { error ->
                            status.text = error.message ?: "Vault save failed."
                            status.setTextColor(AegisDesign.critical)
                        }
                }
                AegisComponents.addButton(card, "Export encrypted vault file") {
                    onExportVault()
                }
                AegisComponents.addButton(card, "Import encrypted vault file") {
                    onImportVault()
                }
                AegisComponents.addButton(card, "Delete this encrypted vault") {
                    android.app.AlertDialog.Builder(c)
                        .setTitle("Permanently delete this vault?")
                        .setMessage("This deletes the encrypted vault file and this device's Keystore wrapping key. Exported copies remain. Continue only if you understand that an unexported vault cannot be restored.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete vault") { _, _ ->
                            runCatching { store.delete() }
                                .onSuccess {
                                    noteInput.text?.clear()
                                    status.text = "VAULT DELETED"
                                    status.setTextColor(AegisDesign.warning)
                                }
                                .onFailure { error ->
                                    status.text = error.message ?: "Vault deletion failed."
                                    status.setTextColor(AegisDesign.critical)
                                }
                        }.show()
                }
                AegisComponents.addButton(card, "Recover with my recovery code") {
                    val codeInput = EditText(c).apply {
                        hint = "64-character recovery code"
                        inputType = android.text.InputType.TYPE_CLASS_TEXT or
                            android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                        setTextColor(AegisDesign.text)
                    }
                    android.app.AlertDialog.Builder(c)
                        .setTitle("USER-CONTROLLED RECOVERY")
                        .setMessage("Enter the recovery code you saved when creating this vault. AEGIS does not receive or transmit it.")
                        .setView(codeInput)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Recover") { _, _ ->
                            runCatching { store.recover(codeInput.text?.toString().orEmpty()) }
                                .onSuccess {
                                    noteInput.setText(it)
                                    status.text = "RECOVERED • DEVICE KEY RE-WRAPPED"
                                    status.setTextColor(AegisDesign.success)
                                }
                                .onFailure { error ->
                                    status.text = error.message ?: "Recovery failed."
                                    status.setTextColor(AegisDesign.critical)
                                }
                        }.show()
                }
                card.addView(AegisDesign.label(c,
                    "Security limits: this first vault release stores one encrypted text note up to 10 MiB. It does not yet encrypt arbitrary attachments, sync across devices, provide biometric gating, or claim hardware-backed custody on every phone. Android Keystore security level must be independently verified on the target device.",
                    11f, AegisDesign.secondaryText))
                AegisComponents.addCard(page, card)
            }
            AegisDestination.SETTINGS -> {
                val card = AegisComponents.card(c, "LOCAL DATA & APP SETTINGS",
                    "Manage AEGIS data stored on this device and open Android's authoritative app controls.")
                val spamHistoryCount = c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                    .getString("entries", "").orEmpty().lines().count { it.isNotBlank() }
                val blockedCount = c.getSharedPreferences(
                    org.akefadaka.aegis.AegisCallScreeningService.PREFERENCES, Context.MODE_PRIVATE
                ).getStringSet(
                    org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS, emptySet()
                ).orEmpty().size
                card.addView(AegisDesign.label(c,
                    "Saved message-analysis summaries: $spamHistoryCount (maximum 30)\nBlocked phone numbers: $blockedCount\nMessage content is not retained.",
                    12f, AegisDesign.secondaryText))
                AegisComponents.addButton(card, "Open AEGIS ONE Android app settings") {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { c.startActivity(intent) }
                }
                AegisComponents.addButton(card, "Open Android notification settings") {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { c.startActivity(intent) }
                }
                AegisComponents.addButton(card, "Clear local analysis history") {
                    android.app.AlertDialog.Builder(c)
                        .setTitle("Clear local analysis history?")
                        .setMessage("Only saved timestamps and risk labels are removed. Your blocked-number list remains unchanged.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear") { _, _ ->
                            c.getSharedPreferences("aegis_spam_history", Context.MODE_PRIVATE)
                                .edit().clear().apply()
                            card.addView(AegisDesign.label(c, "Analysis history cleared. Reopen Settings to refresh counts.", 11f, AegisDesign.success))
                        }.show()
                }
                AegisComponents.addButton(card, "Remove all blocked numbers") {
                    android.app.AlertDialog.Builder(c)
                        .setTitle("Remove all blocked numbers?")
                        .setMessage("This disables every locally configured call-block rule. Call screening remains subject to Android's role.")
                        .setNegativeButton("Keep numbers", null)
                        .setPositiveButton("Remove all") { _, _ ->
                            c.getSharedPreferences(
                                org.akefadaka.aegis.AegisCallScreeningService.PREFERENCES, Context.MODE_PRIVATE
                            ).edit().remove(
                                org.akefadaka.aegis.AegisCallScreeningService.BLOCKED_NUMBERS
                            ).apply()
                            card.addView(AegisDesign.label(c, "Blocked-number rules removed.", 11f, AegisDesign.warning))
                        }.show()
                }
                AegisComponents.addCard(page, card)
            }
            AegisDestination.ABOUT ->
                placeholder(c, page, "AEGIS ONE local protection foundation. This build does not replace Android platform security or Google Play Protect.")
        }

        return AegisScreen(page, posture, system, file, scan, scanLabel, apps, appProgress, appLabel, callRoleLabel, deviceAdminLabel)
    }

    private fun placeholder(c: Context, page: LinearLayout, message: String) {
        val card = AegisComponents.card(c, "MODULE STATUS")
        card.addView(AegisDesign.label(c, message, 13f, AegisDesign.secondaryText))
        AegisComponents.addCard(page, card)
    }
}
