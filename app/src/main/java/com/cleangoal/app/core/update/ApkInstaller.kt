package com.cleangoal.app.core.update

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Bridges downloaded APKs on internal storage to the system package installer through
 * `FileProvider`, handling Android 8+ per-app "install unknown apps" permission checks.
 * minSdk is 26 (Android 8.0), so `canRequestPackageInstalls` always exists.
 */
object ApkInstaller {
    private const val APK_MIME = "application/vnd.android.package-archive"
    // Value of Intent.ACTION_INSTALL_PACKAGE (deprecated constant string kept literal to avoid lint deprecation).
    private const val ACTION_INSTALL_PACKAGE_VALUE = "android.intent.action.INSTALL_PACKAGE"

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context): Boolean {
        val specific = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(specific); true }.getOrDefault(false)) return true
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(fallback); true }.getOrDefault(false)
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("安装包文件不存在或为空"))
        }
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, apkFile)
            val clip = ClipData.newRawUri("CleanGoalUpdate", uri)
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                clipData = clip
                addFlags(flags)
            }
            try {
                // startActivity is not subject to Android 11 package-visibility filtering, unlike resolveActivity.
                context.startActivity(viewIntent)
            } catch (_: ActivityNotFoundException) {
                val installIntent = Intent(ACTION_INSTALL_PACKAGE_VALUE, uri).apply {
                    clipData = clip
                    addFlags(flags)
                }
                context.startActivity(installIntent)
            }
        }
    }
}
