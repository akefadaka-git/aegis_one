package org.akefadaka.aegis

import android.content.Context
import android.content.ContentResolver
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.io.File
import java.security.MessageDigest

data class ApkInspection(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val requestedPermissions: List<String>,
    val signerSha256: List<String>,
    val apkSha256: String,
    val fileSizeBytes: Long,
    val debuggable: Boolean,
    val minSdk: Int?,
    val targetSdk: Int?
)

object AndroidApkInspector {
    private const val MAX_APK_BYTES = 100L * 1024L * 1024L

    fun inspect(context: Context, uri: Uri): ApkInspection {
        val temporary = File.createTempFile("aegis-apk-", ".apk", context.cacheDir)
        return try {
            var copied = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    val singleByte = ByteArray(1)
                    try {
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) {
                            val single = input.read()
                            if (single < 0) break
                            copied += 1L
                            require(copied <= MAX_APK_BYTES) { "APK exceeds the 100 MiB inspection limit." }
                            singleByte[0] = single.toByte()
                            output.write(singleByte)
                            digest.update(singleByte)
                            continue
                        }
                        copied += count.toLong()
                        require(copied <= MAX_APK_BYTES) { "APK exceeds the 100 MiB inspection limit." }
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                    }
                    } finally {
                        buffer.fill(0)
                        singleByte.fill(0)
                    }
                }
            } ?: error("Android could not open the selected APK.")

            require(copied > 0L) { "The selected APK is empty." }
            val signingFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val flags = PackageManager.GET_PERMISSIONS or signingFlag
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    temporary.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(temporary.absolutePath, flags)
            } ?: error("Android could not parse this APK archive.")

            val appInfo = info.applicationInfo
            val debuggable = appInfo != null &&
                (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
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

            @Suppress("DEPRECATION")
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            ApkInspection(
                packageName = info.packageName,
                versionName = info.versionName ?: "Unavailable",
                versionCode = versionCode,
                requestedPermissions = info.requestedPermissions.orEmpty().distinct().sorted(),
                signerSha256 = fingerprints,
                apkSha256 = digest.digest().joinToString("") { "%02x".format(it) },
                fileSizeBytes = copied,
                debuggable = debuggable,
                minSdk = appInfo?.minSdkVersion,
                targetSdk = appInfo?.targetSdkVersion
            )
        } finally {
            temporary.delete()
        }
    }
}
