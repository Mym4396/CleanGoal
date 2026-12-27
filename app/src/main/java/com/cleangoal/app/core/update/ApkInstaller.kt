package com.cleangoal.app.core.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Bridges downloaded APKs on internal storage to the system package installer through
 * `FileProvider`, handling Android 8+ per-app "install unknown apps" permission checks.
 */
object ApkInstaller {
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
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

    @Suppress("DEPRECATION")
    fun launchInstaller(context: Context, apkFile: File): Result<Unit> {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("安装包文件不存在或为空"))
        }
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, apkFile)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                clipData = ClipData.newRawUri("CleanGoalUpdate", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(viewIntent)
            } else {
                val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE, uri).apply {
                    clipData = ClipData.newRawUri("CleanGoalUpdate", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }
        }
    }
}
