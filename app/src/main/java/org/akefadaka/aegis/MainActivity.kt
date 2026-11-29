package org.akefadaka.aegis

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ImageView
import android.content.res.ColorStateList
import android.widget.ScrollView
import android.widget.TextView

/**
 * Local-first consumer UI. Findings are tied to observable Android signals
 * or bounded local file rules; this Activity does not claim OS-level powers.
 */
class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private lateinit var postureText: TextView
    private lateinit var systemResults: TextView
    private lateinit var fileResults: TextView
    private lateinit var appResults: TextView
    private lateinit var scanProgress: ProgressBar
    private lateinit var scanStatus: TextView
    private lateinit var appProgress: ProgressBar
    private lateinit var appStatus: TextView
    private var alarm: ToneGenerator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        runSystemCheck()
    }

    private fun buildInterface() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(7, 15, 28))
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(18))
        }
        brand.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_aegis_mark)
            contentDescription = "AEGIS ONE shield logo"
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(62), dp(62)))
        val brandCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        brandCopy.addView(text("AEGIS ONE", 27f, Color.rgb(235, 245, 255), true))
        brandCopy.addView(text("SMART DEVICE SECURITY", 11f, Color.rgb(83, 211, 232), true))
        brand.addView(brandCopy)
        content.addView(brand)
        val welcome = card("WELCOME TO YOUR SECURITY CENTER", "A calmer, clearer view of your device protection.")
        welcome.addView(text("Your device. Your control.", 22f, Color.rgb(245, 249, 255), true))
        welcome.addView(text("Good to have you here. Start with a system check, inspect a file, or review app permissions. Your inspection data stays on this device.", 13f, Color.rgb(178, 196, 216), false))
        welcome.addView(text("LOCAL-FIRST  •  PRIVATE BY DESIGN  •  USER CONTROLLED", 10f, Color.rgb(83, 211, 232), true).apply { setPadding(0, dp(9), 0, 0) })

        val hero = card("SECURITY POSTURE", "Live checks from this device. Unknown means not verified.")
        postureText = text("CHECKING DEVICE…", 21f, Color.rgb(235, 245, 255), true)
        hero.addView(postureText)
        hero.addView(text("No fabricated safety score. A limited check cannot certify a device as malware-free.", 12f, Color.rgb(165, 183, 204), false))
        addButton(hero, "Run system security check", ::runSystemCheck)

        val system = card("SYSTEM SECURITY", "Android settings and device signals")
        systemResults = text("Collecting available signals…", 13f, Color.rgb(222, 232, 244), false)
        system.addView(systemResults)
        addButton(system, "Refresh system check", ::runSystemCheck)

        val scan = card("FILE VIRUS INSPECTION", "Choose a file. Inspection stays on this device.")
        scan.addView(text("Checks SHA-256, the harmless EICAR test marker, selected file signatures and executable/script file types. This is not a complete antivirus engine.", 12f, Color.rgb(165, 183, 204), false))
        addButton(scan, "Choose file to inspect", ::chooseFile)
        scanProgress = ProgressBar(this).apply { isIndeterminate = true; visibility = android.view.View.GONE }
        scanStatus = text("Ready when you are — choose a file to begin.", 12f, Color.rgb(145, 190, 210), true)
        scan.addView(scanProgress)
        scan.addView(scanStatus)
        fileResults = text("No file inspected yet.", 13f, Color.rgb(222, 232, 244), false)
        scan.addView(fileResults)

        val apps = card("APP & MALICIOUS-ACTIVITY INDICATORS", "Review launcher-visible apps for sensitive declared capabilities")
        apps.addView(text("Permission declarations and special service declarations are review indicators only. They do not prove an app is malicious or that a permission is currently granted.", 12f, Color.rgb(165, 183, 204), false))
        addButton(apps, "Review installed apps", ::reviewApps)
        appProgress = ProgressBar(this).apply { isIndeterminate = true; visibility = android.view.View.GONE }
        appStatus = text("App review is ready.", 12f, Color.rgb(145, 190, 210), true)
        apps.addView(appProgress)
        apps.addView(appStatus)
        appResults = text("App review has not been run.", 13f, Color.rgb(222, 232, 244), false)
        apps.addView(appResults)

        val theft = card("ANTI-THEFT & EMERGENCY ALARM", "User-controlled assistance; no hidden tracking")
        theft.addView(text("The alarm works only while this app is open. Use Android's own security settings to configure supported device-finding and lock-screen features.", 12f, Color.rgb(165, 183, 204), false))
        addButton(theft, "Sound device-finding alarm (10 seconds)", ::startAlarm)
        addButton(theft, "Stop alarm", ::stopAlarm)
        addButton(theft, "Open Android security settings", ::openSecuritySettings)

        val limits = card("PROTECTION LIMITS", "What this build can and cannot see")
        limits.addView(text(
            "• No root or OEM access.\n" +
                "• Cannot inspect another app's private data.\n" +
                "• Cannot observe every running process or network flow.\n" +
                "• No background location, remote lock/wipe, or silent monitoring.\n" +
                "• No cloud upload or file retention.\n" +
                "• 'No local rule matched' is not a clean bill of health.",
            12f, Color.rgb(165, 183, 204), false
        ))

        val quickNavRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun addQuickNav(label: String, target: LinearLayout) {
            quickNavRow.addView(TextView(this).apply {
                text = label
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(176, 229, 240))
                setPadding(dp(9), dp(11), dp(9), dp(11))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(22, 48, 67))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), Color.rgb(48, 104, 126))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { scroll.post { scroll.smoothScrollTo(0, target.top) } }
            }, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                marginEnd = dp(5)
            })
        }
        addQuickNav("HOME", hero)
        addQuickNav("SCAN", scan)
        addQuickNav("APPS", apps)
        addQuickNav("ALARM", theft)
        addQuickNav("INFO", limits)
        val quickNav = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(quickNavRow)
        }
        content.addView(quickNav, 2)

        content.addView(text("AEGIS ONE • Local protection foundation", 11f, Color.rgb(145, 166, 190), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
    }

    private fun card(title: String, subtitle: String): LinearLayout {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(23, 40, 61), Color.rgb(14, 27, 44))
            ).apply {
                cornerRadius = dp(19).toFloat()
                setStroke(dp(1), Color.rgb(45, 72, 96))
            }
            elevation = dp(3).toFloat()
        }
        outer.addView(text(title, 14f, Color.rgb(113, 205, 239), true))
        outer.addView(text(subtitle, 11f, Color.rgb(145, 166, 190), false).apply {
            setPadding(0, dp(4), 0, dp(12))
        })
        content.addView(outer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(13) })
        return outer
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(5))
        }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.rgb(5, 23, 39))
            textSize = 14f
            minHeight = dp(48)
            background = GradientDrawable().apply {
                setColor(Color.rgb(91, 216, 231))
                cornerRadius = dp(13).toFloat()
            }
            elevation = dp(2).toFloat()
            setOnClickListener { isEnabled = false; alpha = 0.72f; postDelayed({ isEnabled = true; alpha = 1f }, 450); action() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(5) })
    }

    private fun runSystemCheck() {
        val lines = mutableListOf<String>()
        var critical = 0
        var warnings = 0
        var unknown = 0

        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val secureLock = runCatching { keyguard.isDeviceSecure }.getOrNull()
        when (secureLock) {
            true -> lines += "PASS • Secure screen lock is configured."
            false -> {
                critical++
                lines += "ACTION REQUIRED • No secure screen lock was detected."
            }
            null -> {
                unknown++
                lines += "UNKNOWN • Secure screen-lock state could not be read."
            }
        }

        lines += "INFO • Android API ${Build.VERSION.SDK_INT}; security patch: ${Build.VERSION.SECURITY_PATCH.ifBlank { "UNKNOWN" }}."

        val adb = runCatching {
            Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrNull()
        when (adb) {
            true -> {
                warnings++
                lines += "REVIEW • USB debugging (ADB) is enabled."
            }
            false -> lines += "PASS • USB debugging (ADB) is not enabled."
            null -> {
                unknown++
                lines += "UNKNOWN • USB debugging state could not be read."
            }
        }

        val developer = runCatching {
            Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrNull()
        when (developer) {
            true -> {
                warnings++
                lines += "REVIEW • Developer options are enabled."
            }
            false -> lines += "PASS • Developer options are not enabled."
            null -> {
                unknown++
                lines += "UNKNOWN • Developer-options state could not be read."
            }
        }

        val encryption = runCatching {
            val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            manager.storageEncryptionStatus
        }.getOrNull()
        when (encryption) {
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE,
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER ->
                lines += "PASS • Android reports storage encryption active."
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> {
                critical++
                lines += "ACTION REQUIRED • Android reports storage encryption inactive."
            }
            DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED -> {
                unknown++
                lines += "UNAVAILABLE • Android does not expose a supported storage-encryption status."
            }
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING -> {
                unknown++
                lines += "PENDING • Android reports storage encryption is activating."
            }
            else -> {
                unknown++
                lines += "UNKNOWN • Storage-encryption status could not be verified."
            }
        }

        val posture = when {
            critical > 0 -> "ACTION REQUIRED"
            warnings > 0 -> "REVIEW RECOMMENDED"
            unknown > 0 -> "PARTIAL CHECK — SIGNALS UNKNOWN"
            else -> "NO CRITICAL SIGNALS FOUND"
        }
        postureText.text = posture
        postureText.setTextColor(
            if (critical > 0) Color.rgb(177, 45, 45)
            else if (warnings > 0 || unknown > 0) Color.rgb(166, 105, 19)
            else Color.rgb(24, 112, 77)
        )
        lines += "Checked at: " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        systemResults.text = lines.joinToString("\n")
    }

    private fun chooseFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, REQUEST_FILE)
    }

    @Deprecated("Legacy activity result is retained to avoid adding a new dependency.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_FILE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        fileResults.text = ""
        scanProgress.visibility = android.view.View.VISIBLE
        scanStatus.text = "SCANNING SELECTED FILE • LOCAL INSPECTION IN PROGRESS"
        scanStatus.setTextColor(Color.rgb(83, 211, 232))
        Thread {
            val resultText = runCatching {
                val name = displayName(uri)
                val result = contentResolver.openInputStream(uri)?.use { stream ->
                    LocalFileScanEngine.scan(name, stream)
                } ?: error("Android could not open the selected file.")
                buildString {
                    appendLine(if (result.hasIndicators) "REVIEW INDICATORS FOUND" else "NO LOCAL RULE MATCHED")
                    appendLine("File: ${result.fileName}")
                    appendLine("Bytes inspected: ${result.bytesScanned}")
                    appendLine("SHA-256: ${result.sha256}")
                    if (result.findings.isEmpty()) appendLine("No configured local rule matched. This does not prove the file is safe.")
                    else result.findings.forEach { appendLine("• " + it) }
                    append("Inspection is local-only; no cloud reputation or full malware signature database is configured.")
                }
            }.getOrElse { error ->
                "INSPECTION NOT COMPLETED\n${error.message ?: error.javaClass.simpleName}"
            }
            runOnUiThread {
                scanProgress.visibility = android.view.View.GONE
                scanStatus.text = if (resultText.startsWith("INSPECTION NOT COMPLETED")) "SCAN INTERRUPTED — CHECK DETAILS" else "INSPECTION COMPLETE • REVIEW THE FINDINGS BELOW"
                scanStatus.setTextColor(if (resultText.startsWith("INSPECTION NOT COMPLETED")) Color.rgb(255, 154, 126) else Color.rgb(83, 211, 232))
                fileResults.text = resultText
            }
        }.start()
    }

    private fun displayName(uri: Uri): String {
        var name = "selected-file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index) ?: name
            }
        }
        return name
    }

    private fun reviewApps() {
        appResults.text = ""
        appProgress.visibility = android.view.View.VISIBLE
        appStatus.text = "REVIEWING VISIBLE APP METADATA…"
        appStatus.setTextColor(Color.rgb(83, 211, 232))
        Thread {
            val report = runCatching {
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(launcher, 0)
                }
                val packages = resolved.mapNotNull { it.activityInfo?.packageName }
                    .distinct().filter { it != packageName }.sorted()
                val findings = mutableListOf<String>()
                var reviewed = 0

                for (pkg in packages) {
                    val info = getPackageInfoForReview(pkg) ?: continue
                    reviewed++
                    val requested = info.requestedPermissions?.toSet().orEmpty()
                    val indicators = mutableListOf<String>()
                    if ("android.permission.REQUEST_INSTALL_PACKAGES" in requested) indicators += "package-install request"
                    if ("android.permission.SYSTEM_ALERT_WINDOW" in requested) indicators += "overlay"
                    if ("android.permission.READ_SMS" in requested || "android.permission.RECEIVE_SMS" in requested) indicators += "SMS access"
                    if ("android.permission.RECORD_AUDIO" in requested) indicators += "microphone"
                    if ("android.permission.CAMERA" in requested) indicators += "camera"
                    if ("android.permission.ACCESS_FINE_LOCATION" in requested) indicators += "precise location"
                    if ("android.permission.READ_CONTACTS" in requested) indicators += "contacts"
                    if (info.services.orEmpty().any { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" }) indicators += "accessibility service"
                    if (info.receivers.orEmpty().any { it.permission == "android.permission.BIND_DEVICE_ADMIN" }) indicators += "device-admin receiver"
                    if (indicators.isNotEmpty()) {
                        val label = runCatching {
                            info.applicationInfo?.let { packageManager.getApplicationLabel(it).toString() } ?: pkg
                        }.getOrDefault(pkg)
                        findings += "• ${label}: ${indicators.joinToString(", ")}"
                    }
                }

                buildString {
                    appendLine("Launcher-visible apps reviewed: ${reviewed}")
                    appendLine("Apps with review indicators: ${findings.size}")
                    if (findings.isEmpty()) appendLine("No configured indicators were found in the visible app metadata.")
                    else findings.take(20).forEach { appendLine(it) }
                    if (findings.size > 20) appendLine("…and ${findings.size - 20} more.")
                    append("These are permission/service declarations, not malware detections. Android may hide other installed packages from this app.")
                }
            }.getOrElse { "APP REVIEW UNAVAILABLE\n${it.message ?: it.javaClass.simpleName}" }
            runOnUiThread {
                appProgress.visibility = android.view.View.GONE
                appStatus.text = if (report.startsWith("APP REVIEW UNAVAILABLE")) "REVIEW UNAVAILABLE" else "APP REVIEW COMPLETE • DECLARATION INDICATORS ONLY"
                appStatus.setTextColor(if (report.startsWith("APP REVIEW UNAVAILABLE")) Color.rgb(255, 154, 126) else Color.rgb(83, 211, 232))
                appResults.text = report
            }
        }.start()
    }

    private fun getPackageInfoForReview(packageName: String): PackageInfo? = runCatching {
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, flags)
        }
    }.getOrNull()

    private fun startAlarm() {
        stopAlarm()
        alarm = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100) }.getOrNull()
        val started = runCatching {
            alarm?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 10_000) == true
        }.getOrDefault(false)
        if (!started) {
            runCatching { alarm?.release() }
            alarm = null
            fileResults.text = "The device did not allow the local alarm tone to start."
        }
    }

    private fun stopAlarm() {
        runCatching { alarm?.stopTone() }
        runCatching { alarm?.release() }
        alarm = null
    }

    private fun openSecuritySettings() {
        val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    override fun onDestroy() {
        stopAlarm()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val REQUEST_FILE = 4107
    }
}
