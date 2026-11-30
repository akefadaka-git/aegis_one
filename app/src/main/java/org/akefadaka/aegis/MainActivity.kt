package org.akefadaka.aegis

import org.akefadaka.aegis.ui.AegisAppShell
import org.akefadaka.aegis.ui.AegisDestination
import org.akefadaka.aegis.ui.AegisScreens

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.app.KeyguardManager
import android.content.Context
import android.content.ComponentName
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
import java.security.MessageDigest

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
    private var callRoleStatus: TextView? = null
    private var deviceAdminStatus: TextView? = null
    private var alarm: ToneGenerator? = null
    private lateinit var appShell: AegisAppShell
    private val screenViews = mutableMapOf<AegisDestination, android.view.View>()
    private val navigationBackStack = mutableListOf<AegisDestination>()
    private var currentDestination: AegisDestination? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        runSystemCheck()
    }

    override fun onResume() {
        super.onResume()
        callRoleStatus?.let { status ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                status.text = "Call screening role requires Android 10 or later."
            } else {
                val manager = getSystemService(android.app.role.RoleManager::class.java)
                status.text = when {
                    manager == null || !manager.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING) ->
                        "This Android device does not expose the call-screening role."
                    manager.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING) ->
                        "ACTIVE • Only your local blocked-number list is enforced."
                    else -> "NOT ACTIVE • Grant the Android role to enable call screening."
                }
            }
        }
        deviceAdminStatus?.let { status ->
            val active = isDeviceLockAuthorized()
            status.text = if (active) "DEVICE LOCK AUTHORIZED" else "DEVICE LOCK NOT AUTHORIZED"
            status.setTextColor(if (active) org.akefadaka.aegis.ui.AegisDesign.success else org.akefadaka.aegis.ui.AegisDesign.warning)
        }
    }

    private fun buildInterface() {
        appShell = AegisAppShell(this) { destination -> navigateTo(destination) }
        setContentView(appShell)

        // Cache independent screen roots so feature state and in-progress output survive navigation.
        AegisDestination.values().forEach { destination ->
            val screen = AegisScreens.create(
                this, destination,
                ::runSystemCheck, ::chooseFile, ::reviewApps,
                ::startAlarm, ::stopAlarm, ::openSecuritySettings,
                { next -> navigateTo(next) },
                ::enableDeviceLock, ::lockDeviceNow,
                ::chooseVaultExport, ::chooseVaultImport, isDeviceLockAuthorized()
            )

            when (destination) {
                AegisDestination.DASHBOARD -> postureText = screen.posture!!
                AegisDestination.SYSTEM -> systemResults = screen.systemResults!!
                AegisDestination.FILE_SCAN -> {
                    fileResults = screen.fileResults!!
                    scanProgress = screen.scanProgress!!
                    scanStatus = screen.scanStatus!!
                }
                AegisDestination.APP_SECURITY -> {
                    appResults = screen.appResults!!
                    appProgress = screen.appProgress!!
                    appStatus = screen.appStatus!!
                }
                AegisDestination.SPAM_PROTECTION -> callRoleStatus = screen.callRoleStatus
                AegisDestination.ANTI_THEFT -> deviceAdminStatus = screen.deviceAdminStatus
                else -> Unit
            }

            screenViews[destination] = android.widget.ScrollView(this).apply {
                isFillViewport = true
                addView(screen.view)
            }
        }
        navigateTo(AegisDestination.DASHBOARD)
    }

    private fun navigateTo(destination: AegisDestination) {
        val previous = currentDestination
        if (previous != null && previous != destination) navigationBackStack.add(previous)
        showDestination(destination)
    }

    private fun showDestination(destination: AegisDestination) {
        val view = screenViews[destination] ?: return
        appShell.destinationContainer.removeAllViews()
        appShell.destinationContainer.addView(view, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ))
        currentDestination = destination
        view.requestFocus()
    }

    @Deprecated("Use the system back dispatcher.")
    override fun onBackPressed() {
        if (navigationBackStack.isNotEmpty()) {
            showDestination(navigationBackStack.removeAt(navigationBackStack.lastIndex))
        } else if (currentDestination != AegisDestination.DASHBOARD) {
            showDestination(AegisDestination.DASHBOARD)
        } else {
            super.onBackPressed()
        }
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
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_VAULT_EXPORT -> {
                exportVault(uri)
                return
            }
            REQUEST_VAULT_IMPORT -> {
                importVault(uri)
                return
            }
            REQUEST_FILE -> Unit
            else -> return
        }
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
                    appendLine("Signature matches: ${result.signatureMatches.size}")
                    result.signatureMatches.forEach { appendLine("• ${it.ruleId}: ${it.label}") }
                    if (result.findings.isEmpty()) appendLine("No configured local rule matched. This does not prove the file is safe.")
                    else result.findings.forEach { appendLine("• " + it) }
                    append("Inspection is local-only; no cloud reputation or full malware signature database is configured.")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        appendLine()
                        appendLine()
                        appendLine("APK ARCHIVE INSPECTION")
                        runCatching { AndroidApkInspector.inspect(this@MainActivity, uri) }
                            .onSuccess { apk ->
                                appendLine("Package: " + apk.packageName)
                                appendLine("Version: " + apk.versionName + " (" + apk.versionCode + ")")
                                appendLine("Target SDK: " + (apk.targetSdk ?: "UNKNOWN"))
                                appendLine("Minimum SDK: " + (apk.minSdk ?: "UNKNOWN"))
                                appendLine("Debuggable build: " + if (apk.debuggable) "YES — review before installation" else "No debug flag reported")
                                appendLine("Requested permissions: " + apk.requestedPermissions.size)
                                apk.requestedPermissions.take(40).forEach { appendLine("• " + it) }
                                if (apk.requestedPermissions.size > 40) appendLine("… additional permissions omitted")
                                appendLine("APK signer SHA-256:")
                                if (apk.signerSha256.isEmpty()) appendLine("UNKNOWN — no signer certificate was returned")
                                else apk.signerSha256.forEach { appendLine("• " + it) }
                                append("A signer fingerprint identifies the certificate in this file; it does not establish that the publisher is trustworthy.")
                            }
                            .onFailure { error ->
                                append("APK metadata could not be parsed: " + (error.message ?: error.javaClass.simpleName))
                            }
                    }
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

    private fun chooseVaultExport() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "aegis-personal-vault.agv")
        }
        runCatching { startActivityForResult(intent, REQUEST_VAULT_EXPORT) }
            .onFailure { android.widget.Toast.makeText(this, "Could not open encrypted export destination.", android.widget.Toast.LENGTH_LONG).show() }
    }

    private fun chooseVaultImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
        }
        runCatching { startActivityForResult(intent, REQUEST_VAULT_IMPORT) }
            .onFailure { android.widget.Toast.makeText(this, "Could not open encrypted vault picker.", android.widget.Toast.LENGTH_LONG).show() }
    }

    private fun exportVault(uri: Uri) {
        val store = AndroidPersonalVaultStore(this)
        val bytes = runCatching { store.exportEncrypted() }.getOrElse {
            android.widget.Toast.makeText(this, it.message ?: "Vault export failed.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        try {
            contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                ?: error("Android could not open the selected export destination.")
            android.widget.Toast.makeText(this, "Encrypted vault exported. Keep the recovery code separate.", android.widget.Toast.LENGTH_LONG).show()
        } catch (error: Throwable) {
            android.widget.Toast.makeText(this, error.message ?: "Vault export failed.", android.widget.Toast.LENGTH_LONG).show()
        } finally {
            bytes.fill(0)
        }
    }

    private fun importVault(uri: Uri) {
        val encrypted = runCatching {
            val output = java.io.ByteArrayOutputStream()
            contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 10 * 1024 * 1024 + 64 * 1024) { "Encrypted vault file exceeds the import limit." }
                    output.write(buffer, 0, count)
                }
            } ?: error("Android could not open the selected encrypted vault.")
            output.toByteArray()
        }.getOrElse {
            android.widget.Toast.makeText(this, it.message ?: "Vault import failed.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val codeInput = android.widget.EditText(this).apply {
            hint = "64-character recovery code"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("RECOVER ENCRYPTED VAULT")
            .setMessage("Enter the recovery code you saved when creating this vault. The encrypted file stays on this device; no upload occurs.")
            .setView(codeInput)
            .setNegativeButton("Cancel") { _, _ -> encrypted.fill(0) }
            .setPositiveButton("Import and recover") { _, _ ->
                try {
                    AndroidPersonalVaultStore(this).importEncrypted(
                        encrypted, codeInput.text?.toString().orEmpty()
                    )
                    android.widget.Toast.makeText(this, "Vault imported and recovered. Open Encryption & Vault, then unlock it.", android.widget.Toast.LENGTH_LONG).show()
                } catch (error: Throwable) {
                    android.widget.Toast.makeText(this, error.message ?: "Vault recovery failed.", android.widget.Toast.LENGTH_LONG).show()
                } finally {
                    encrypted.fill(0)
                    codeInput.text?.clear()
                }
            }
            .setOnCancelListener { encrypted.fill(0) }
            .show()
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
        appStatus.text = "READING VISIBLE APP INVENTORY…"
        appStatus.setTextColor(Color.rgb(83, 211, 232))

        data class ReviewedApp(
            val info: PackageInfo,
            val label: String,
            val packageName: String,
            val version: String,
            val permissionLines: List<String>,
            val grantedSensitivePermissions: List<String>,
            val indicators: List<String>,
            val installer: String,
            val signerSha256: List<String>
        )

        Thread {
            val result = runCatching {
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(launcher, 0)
                }
                val visiblePackages = resolved.mapNotNull { it.activityInfo?.packageName }
                    .distinct().filter { it != packageName }.toSet()
                var flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) flags = flags or PackageManager.GET_SIGNING_CERTIFICATES
                val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getInstalledPackages(flags)
                }

                installed.filter { it.packageName in visiblePackages }.mapNotNull { info ->
                    val appInfo = info.applicationInfo ?: return@mapNotNull null
                    val pkg = info.packageName
                    val label = runCatching { packageManager.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    val requested = info.requestedPermissions.orEmpty()
                    val permissionFlags = info.requestedPermissionsFlags ?: IntArray(0)
                    val permissionLines = requested.mapIndexed { index, permission ->
                        val granted = (permissionFlags.getOrNull(index) ?: 0)
                            .and(PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                        val shortName = permission.substringAfterLast('.').replace('_', ' ').lowercase()
                        shortName + " — " + if (granted) "granted" else "not granted"
                    }.sorted()
                    val requestedSet = requested.toSet()
                    val sensitivePermissions = setOf(
                        "android.permission.READ_SMS", "android.permission.RECEIVE_SMS",
                        "android.permission.SEND_SMS", "android.permission.READ_CALL_LOG",
                        "android.permission.WRITE_CALL_LOG", "android.permission.READ_CONTACTS",
                        "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION",
                        "android.permission.CAMERA", "android.permission.RECORD_AUDIO",
                        "android.permission.READ_PHONE_STATE", "android.permission.READ_EXTERNAL_STORAGE",
                        "android.permission.WRITE_EXTERNAL_STORAGE"
                    )
                    val grantedSensitive = requested.mapIndexedNotNull { index, permission ->
                        val granted = (permissionFlags.getOrNull(index) ?: 0)
                            .and(PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                        if (granted && permission in sensitivePermissions) permission else null
                    }.sorted()
                    val signers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.signingInfo?.apkContentsSigners?.toList().orEmpty()
                    } else {
                        @Suppress("DEPRECATION")
                        info.signatures?.toList().orEmpty()
                    }
                    val fingerprints = signers.map { signature ->
                        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                            .joinToString("") { "%02X".format(it) }
                    }.distinct()
                    val installer = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            packageManager.getInstallSourceInfo(pkg).installingPackageName ?: "UNKNOWN"
                        } else {
                            @Suppress("DEPRECATION")
                            packageManager.getInstallerPackageName(pkg) ?: "UNKNOWN"
                        }
                    }.getOrDefault("UNKNOWN")
                    val indicators = mutableListOf<String>()
                    if ("android.permission.REQUEST_INSTALL_PACKAGES" in requestedSet) indicators += "Can request package installation"
                    if ("android.permission.SYSTEM_ALERT_WINDOW" in requestedSet) indicators += "Requests overlay capability"
                    if ("android.permission.READ_SMS" in requestedSet || "android.permission.RECEIVE_SMS" in requestedSet) indicators += "Requests SMS access"
                    if ("android.permission.RECORD_AUDIO" in requestedSet) indicators += "Requests microphone access"
                    if ("android.permission.CAMERA" in requestedSet) indicators += "Requests camera access"
                    if ("android.permission.ACCESS_FINE_LOCATION" in requestedSet || "android.permission.ACCESS_COARSE_LOCATION" in requestedSet) indicators += "Requests location access"
                    if ("android.permission.READ_CONTACTS" in requestedSet) indicators += "Requests contacts access"
                    if (info.services.orEmpty().any { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" }) indicators += "Declares an accessibility service"
                    if (info.receivers.orEmpty().any { it.permission == "android.permission.BIND_DEVICE_ADMIN" }) indicators += "Declares a device-admin receiver"
                    ReviewedApp(
                        info, label, pkg, info.versionName ?: "Version unavailable",
                        permissionLines, grantedSensitive, indicators, installer, fingerprints
                    )
                }.sortedBy { it.label.lowercase() }
            }

            runOnUiThread {
                appProgress.visibility = android.view.View.GONE
                val parent = appResults.parent as? LinearLayout
                if (parent != null) {
                    for (index in parent.childCount - 1 downTo 0) {
                        if (parent.getChildAt(index).tag == "aegis_app_row") parent.removeViewAt(index)
                    }
                }
                result.onSuccess { apps ->
                    appStatus.text = "INVENTORY READY • " + apps.size + " VISIBLE APPS"
                    appStatus.setTextColor(Color.rgb(83, 211, 232))
                    appResults.text = if (apps.isEmpty()) {
                        "No launcher-visible third-party apps were returned by Android."
                    } else {
                        "Showing " + apps.size + " launcher-visible apps. Select an app to inspect declared permissions and review indicators."
                    }
                    apps.forEach { app ->
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            background = GradientDrawable().apply {
                                setColor(Color.rgb(20, 37, 56))
                                cornerRadius = dp(13).toFloat()
                                setStroke(dp(1), Color.rgb(45, 72, 96))
                            }
                            tag = "aegis_app_row"
                            isClickable = true
                            isFocusable = true
                        }
                        val icon = ImageView(this).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageDrawable(runCatching { packageManager.getApplicationIcon(app.info.applicationInfo!!) }.getOrNull())
                            contentDescription = app.label + " app icon"
                        }
                        val details = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(text(app.label, 14f, Color.WHITE, true))
                            addView(text(app.packageName, 10f, Color.rgb(145, 166, 190), false))
                            addView(text(app.version, 10f, Color.rgb(113, 205, 239), false))
                        }
                        row.addView(icon)
                        row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
                        row.setOnClickListener {
                            val permissions = if (app.permissionLines.isEmpty()) "No requested permissions were returned."
                                else app.permissionLines.joinToString("\n")
                            val indicators = if (app.indicators.isEmpty()) "No configured review indicators found."
                                else app.indicators.joinToString("\n")
                            val message = buildString {
                                appendLine("Package: " + app.packageName)
                                appendLine("Version: " + app.version)
                                appendLine("Installer source: " + app.installer)
                                appendLine("Signer certificate SHA-256:")
                                if (app.signerSha256.isEmpty()) appendLine("UNKNOWN")
                                else app.signerSha256.forEach { appendLine(it) }
                                appendLine()
                                appendLine("GRANTED SENSITIVE PERMISSIONS")
                                appendLine(if (app.grantedSensitivePermissions.isEmpty()) "None reported" else app.grantedSensitivePermissions.joinToString("\\n"))
                                appendLine()
                                appendLine("DECLARED PERMISSIONS")
                                appendLine(permissions)
                                appendLine()
                                appendLine("REVIEW INDICATORS")
                                appendLine(indicators)
                                appendLine()
                                append("Declarations are not proof of misuse or malware. Android may restrict which installed packages this app can see.")
                            }
                            android.app.AlertDialog.Builder(this@MainActivity)
                                .setTitle(app.label)
                                .setMessage(message)
                                .setNeutralButton("Open Android app settings") { _, _ ->
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + app.packageName)
                                    )
                                    runCatching { startActivity(settingsIntent) }
                                }
                                .setPositiveButton("Close", null)
                                .show()
                        }
                        parent?.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    }
                }.onFailure { error ->
                    appStatus.text = "APP INVENTORY UNAVAILABLE"
                    appStatus.setTextColor(Color.rgb(255, 154, 126))
                    appResults.text = "Android could not provide the visible app inventory: " +
                        (error.message ?: error.javaClass.simpleName)
                }
            }
        }.start()
    }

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

    private fun deviceAdminComponent(): ComponentName =
        ComponentName(this, AegisDeviceAdminReceiver::class.java)

    private fun isDeviceLockAuthorized(): Boolean = runCatching {
        val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        manager.isAdminActive(deviceAdminComponent())
    }.getOrDefault(false)

    private fun enableDeviceLock() {
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent())
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "AEGIS ONE can lock this device only when you explicitly choose Lock device now. It does not request remote wipe or password reset."
            )
        }
        runCatching { startActivity(intent) }.onFailure {
            android.app.AlertDialog.Builder(this)
                .setTitle("Device lock authorization unavailable")
                .setMessage(it.message ?: "Android could not open the device administrator approval screen.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun lockDeviceNow() {
        val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!isDeviceLockAuthorized()) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Authorization required")
                .setMessage("Enable the user-approved device-lock policy first. Android will ask you to authorize it.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Review authorization") { _, _ -> enableDeviceLock() }
                .show()
            return
        }
        runCatching { manager.lockNow() }.onFailure {
            android.app.AlertDialog.Builder(this)
                .setTitle("Device lock failed")
                .setMessage(it.message ?: "Android did not allow the device to be locked.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override fun onDestroy() {
        stopAlarm()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val REQUEST_FILE = 4107
        const val REQUEST_VAULT_EXPORT = 4108
        const val REQUEST_VAULT_IMPORT = 4109
    }
}
