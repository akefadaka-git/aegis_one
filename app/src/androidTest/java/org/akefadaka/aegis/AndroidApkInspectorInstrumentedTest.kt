package org.akefadaka.aegis

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class AndroidApkInspectorInstrumentedTest {
    @Test
    fun inspectsTheSameCopiedApkBytesAndReturnsStableSha256() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val installedApk = File(context.applicationInfo.sourceDir)
        val result = AndroidApkInspector.inspect(context, Uri.fromFile(installedApk))

        assertEquals(context.packageName, result.packageName)
        assertEquals(installedApk.length(), result.fileSizeBytes)
        assertEquals(sha256(installedApk), result.apkSha256)
        assertTrue(result.signerSha256.isNotEmpty())
        assertEquals(
            (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            result.debuggable
        )
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val single = input.read()
                    if (single < 0) break
                    digest.update(single.toByte())
                } else {
                    digest.update(buffer, 0, count)
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
