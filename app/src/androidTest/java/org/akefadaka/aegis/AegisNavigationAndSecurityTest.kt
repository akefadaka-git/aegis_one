package org.akefadaka.aegis

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.app.role.RoleManager
import android.provider.Settings
import android.widget.EditText
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream

/**
 * End-to-end smoke/regression coverage for the current native-Views UI.
 * Uses only synthetic bytes and observable app UI; no device settings are changed.
 */
@RunWith(AndroidJUnit4::class)
class AegisNavigationAndSecurityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var activity: MainActivity? = null

    private fun launch(): MainActivity {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = instrumentation.startActivitySync(intent) as MainActivity
        activity = launched
        instrumentation.waitForIdleSync()
        return launched
    }

    @After
    fun closeActivity() {
        activity?.let { current ->
            instrumentation.runOnMainSync { current.finish() }
            instrumentation.waitForIdleSync()
        }
        activity = null
    }

    @Test
    fun dashboardNavigatesToIndependentSecurityScreensAndBack() {
        val current = launch()
        assertTrue("Dashboard title missing", findText(current, "Security dashboard") != null)

        clickText(current, "Malware inspection")
        assertTrue("File inspection screen did not open", findText(current, "LOCAL FILE INSPECTION") != null)

        instrumentation.runOnMainSync { current.onBackPressed() }
        instrumentation.waitForIdleSync()
        assertTrue("Back navigation did not restore dashboard", findText(current, "Security dashboard") != null)

        clickText(current, "App security")
        assertTrue("App security screen did not open", findText(current, "INSTALLED APP REVIEW") != null)

        instrumentation.runOnMainSync { current.onBackPressed() }
        instrumentation.waitForIdleSync()
        clickText(current, "System security")
        assertTrue("System security screen did not open", findText(current, "ANDROID SECURITY SIGNALS") != null)
    }

    @Test
    fun brandMarkReturnsHomeAndBackRestoresPreviousScreen() {
        val current = launch()
        clickText(current, "System security")
        assertTrue(findText(current, "ANDROID SECURITY SIGNALS") != null)
        val home = findView(current.window.decorView) {
            it.contentDescription?.toString() == "AEGIS ONE home"
        } ?: throw AssertionError("Brand home action was not exposed")
        instrumentation.runOnMainSync { home.performClick() }
        instrumentation.waitForIdleSync()
        assertTrue("Brand mark did not return to dashboard", findText(current, "Security dashboard") != null)
        instrumentation.runOnMainSync { current.onBackPressed() }
        instrumentation.waitForIdleSync()
        assertTrue("Back did not restore the prior screen", findText(current, "ANDROID SECURITY SIGNALS") != null)
    }

    @Test
    fun everyNavigationDestinationInflatesWithoutCrashing() {
        val context = instrumentation.targetContext
        org.akefadaka.aegis.ui.AegisDestination.values().forEach { destination ->
            val screen = org.akefadaka.aegis.ui.AegisScreens.create(
                c = context,
                d = destination,
                onSystem = {},
                onChoose = {},
                onApps = {},
                onAlarm = {},
                onStop = {},
                onSettings = {},
                onNavigate = {},
            )
            assertNotNull("Screen root missing for ${destination.name}", screen.view)
            assertNotNull(
                "Page title missing for ${destination.name}",
                findView(screen.view) { it is TextView && it.text?.toString() == destination.title }
            )
        }
    }

    @Test
    fun systemSecurityCheckProducesObservableDeviceSignals() {
        val current = launch()
        clickText(current, "System security")
        clickText(current, "Refresh system check")
        instrumentation.waitForIdleSync()

        val report = findText(current, "Android API")
        assertNotNull("System check did not render Android API/security patch information", report)
        assertTrue(report!!.text.toString().contains("security patch"))
        assertNotNull("Play Protect status limitation must be explicit",
            findText(current, "STATUS NOT EXPOSED TO THIRD-PARTY APPS"))
    }

    @Test
    fun installedAppReviewCompletesAndLabelsItsEvidenceCorrectly() {
        val current = launch()
        clickText(current, "App security")
        val reviewButton = findText(current, "Review installed apps")
            ?: throw AssertionError("Review installed apps button was not present")
        val startedAt = SystemClock.elapsedRealtime()
        instrumentation.runOnMainSync { reviewButton.performClick() }

        // Poll the UI on its main thread without waitForIdleSync(). Every main-thread
        // scheduling delay is included in this elapsed-time measurement.
        var completed = false
        while (!completed && SystemClock.elapsedRealtime() - startedAt < 60_000) {
            instrumentation.runOnMainSync {
                completed = findText(current, "APP REVIEW COMPLETE") != null ||
                    findText(current, "REVIEW UNAVAILABLE") != null
            }
            if (!completed) SystemClock.sleep(100)
        }
        val elapsedMs = SystemClock.elapsedRealtime() - startedAt
        android.util.Log.i("AegisAppReviewTest", "terminalState=$completed elapsedMs=$elapsedMs")
        assertTrue(
            "App review did not reach a terminal UI state within 60000ms (elapsed=${elapsedMs}ms)",
            completed && elapsedMs <= 60_000
        )

        val report = findText(current, "Launcher-visible apps reviewed")
        if (findText(current, "APP REVIEW COMPLETE") != null) {
            assertNotNull("Completed review did not show reviewed-package count", report)
            assertTrue(report!!.text.toString().contains("not malware detections"))
        }
    }

    @Test
    fun fileInspectionLaunchesAndroidDocumentPicker() {
        val current = launch()
        clickText(current, "Malware inspection")
        val filter = IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType("*/*")
        }
        val monitor = instrumentation.addMonitor(filter, null, true)
        try {
            clickText(current, "Choose file to inspect")
            assertTrue(
                "File inspection did not issue a matching ACTION_OPEN_DOCUMENT intent",
                monitor.hits > 0
            )
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun vpnSettingsActionLaunchesAndroidVpnSettings() {
        val current = launch()
        clickText(current, "Network security")
        val monitor = instrumentation.addMonitor(IntentFilter(Settings.ACTION_VPN_SETTINGS), null, true)
        try {
            clickText(current, "Open Android VPN settings")
            assertTrue(
                "VPN settings action did not delegate to Android settings",
                monitor.hits > 0
            )
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun callScreeningRoleRequestIsDelegatedToAndroid() {
        val current = launch()
        clickText(current, "Spam & phishing protection")
        val manager = current.getSystemService(RoleManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
            manager != null && manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            val monitor = instrumentation.addMonitor(
                IntentFilter("android.app.role.action.REQUEST_ROLE"), null, true
            )
            try {
                clickText(current, "Enable / check Android call-screening role")
                assertTrue(
                    "Call-screening role request was not delegated to Android",
                    monitor.hits > 0
                )
            } finally {
                instrumentation.removeMonitor(monitor)
            }
        } else {
            clickText(current, "Enable / check Android call-screening role")
            assertNotNull(
                "Unavailable role must be reported explicitly",
                findText(current, "does not expose the call-screening role")
            )
        }
    }

    @Test
    fun localCallBlockListValidatesNormalizesPersistsAndClearsNumbers() {
        val current = launch()
        clickText(current, "Spam & phishing protection")
        val input = findView(current.window.decorView) {
            it is EditText && it.hint?.toString()?.contains("international format") == true
        } as? EditText ?: throw AssertionError("Blocked-number input was not present")

        instrumentation.runOnMainSync { input.setText("+251 911-223-344") }
        clickText(current, "Add number to local block list")
        val preferences = current.getSharedPreferences(
            AegisCallScreeningService.PREFERENCES, android.content.Context.MODE_PRIVATE
        )
        assertTrue(
            "Valid phone number was not persisted in normalized form",
            preferences.getStringSet(AegisCallScreeningService.BLOCKED_NUMBERS, emptySet())
                .orEmpty().contains("+251911223344")
        )
        assertTrue(
            "Call-screening policy did not match the stored normalized number",
            AegisCallScreeningService.shouldBlockNumber(
                "+251 911 223 344",
                preferences.getStringSet(AegisCallScreeningService.BLOCKED_NUMBERS, emptySet()).orEmpty()
            )
        )

        instrumentation.runOnMainSync { input.setText("12++3") }
        clickText(current, "Add number to local block list")
        assertTrue(
            "Malformed number changed the persisted block list",
            preferences.getStringSet(AegisCallScreeningService.BLOCKED_NUMBERS, emptySet())
                .orEmpty().size == 1
        )
        assertNotNull(findText(current, "Enter a valid phone number"))

        clickText(current, "Clear blocked-number list")
        assertTrue(
            "Clear action did not remove local blocked numbers",
            preferences.getStringSet(AegisCallScreeningService.BLOCKED_NUMBERS, emptySet()).orEmpty().isEmpty()
        )
    }

    @Test
    fun localFileInspectionChecksSyntheticEicarMarkerAndSha256() {
        val marker = (
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}" + 36.toChar() +
                "EICAR-STANDARD-ANTIVIRUS-TEST-FILE!" + 36.toChar() + "H+H*"
            ).toByteArray(Charsets.US_ASCII)
        val result = LocalFileScanEngine.scan("synthetic-test.txt", ByteArrayInputStream(marker))
        assertTrue("Harmless EICAR test marker was not identified", result.eicarTestMarkerFound)
        assertTrue("SHA-256 was not calculated", result.sha256.matches(Regex("[0-9a-f]{64}")))
        assertTrue("Test marker finding was not explained", result.findings.any { it.contains("harmless test pattern") })
    }

    @Test
    fun alarmStartAndStopActionsRemainCallableWithoutCrashingActivity() {
        val current = launch()
        clickText(current, "Anti-theft")
        clickText(current, "Sound alarm for 10 seconds")
        instrumentation.waitForIdleSync()
        assertTrue("Activity unexpectedly closed after alarm start", !current.isFinishing)

        clickText(current, "Stop alarm")
        instrumentation.waitForIdleSync()
        assertTrue("Activity unexpectedly closed after alarm stop", !current.isFinishing)
    }

    @Test
    fun networkAndFeatureGatedVaultScreensExposeApprovedControls() {
        val context = instrumentation.targetContext
        fun screen(destination: org.akefadaka.aegis.ui.AegisDestination) =
            org.akefadaka.aegis.ui.AegisScreens.create(
                c = context,
                d = destination,
                onSystem = {},
                onChoose = {},
                onApps = {},
                onAlarm = {},
                onStop = {},
                onSettings = {},
                onNavigate = {},
                ).view

        val network = screen(org.akefadaka.aegis.ui.AegisDestination.NETWORK_SECURITY)
        assertNotNull(findView(network) { it is TextView && it.text?.toString()?.contains("LIVE NETWORK POSTURE") == true })
        assertNotNull(findView(network) { it is TextView && it.text?.toString() == "Open Android VPN settings" })
        assertNotNull(findView(network) { it is TextView && it.text?.toString() == "Refresh network status" })

        val vault = screen(org.akefadaka.aegis.ui.AegisDestination.ENCRYPTION)
        assertNotNull(findView(vault) { it is TextView && it.text?.toString()?.contains("Personal vault cryptography and recovery remain feature-gated") == true })
        assertTrue(findView(vault) { it is TextView && it.text?.toString() == "Create encrypted vault" } == null)

        val antiTheft = screen(org.akefadaka.aegis.ui.AegisDestination.ANTI_THEFT)
        assertNotNull(findView(antiTheft) { it is TextView && it.text?.toString() == "Sound alarm for 10 seconds" })
        assertNotNull(findView(antiTheft) { it is TextView && it.text?.toString() == "Stop alarm" })
    }

    @Test
    fun privacyScreenShowsSpecialAccessAndLeastPrivilegeControls() {
        val screen = org.akefadaka.aegis.ui.AegisScreens.create(
            c = instrumentation.targetContext,
            d = org.akefadaka.aegis.ui.AegisDestination.PRIVACY,
            onSystem = {},
            onChoose = {},
            onApps = {},
            onAlarm = {},
            onStop = {},
            onSettings = {},
            onNavigate = {}
        ).view
        assertNotNull(findView(screen) { it is TextView && it.text?.toString()?.contains("AEGIS ONE PRIVACY ACCESS") == true })
        assertNotNull(findView(screen) { it is TextView && it.text?.toString() == "Manage usage access" })
    }

    private fun clickText(root: Activity, exactText: String) {
        val target = findView(root.window.decorView) {
            it is TextView && it.text?.toString() == exactText && it.isShown && it.isEnabled && it.isClickable
        } ?: throw AssertionError("Could not find visible, enabled action button: $exactText")
        instrumentation.runOnMainSync { target.performClick() }
        instrumentation.waitForIdleSync()
    }

    private fun findText(root: Activity, exactOrPrefix: String): TextView? =
        findView(root.window.decorView) {
            it is TextView && it.isShown && it.text?.toString()?.contains(exactOrPrefix) == true
        } as? TextView

    private fun findView(root: View, predicate: (View) -> Boolean): View? {
        if (predicate(root)) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findView(root.getChildAt(index), predicate)?.let { return it }
            }
        }
        return null
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            if (condition()) return true
            SystemClock.sleep(100)
        }
        return condition()
    }
}
