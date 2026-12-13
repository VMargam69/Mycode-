package com.example.patchforge.install

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

sealed interface ApkInstallLaunchResult {
    data object InstallerOpened : ApkInstallLaunchResult
    data object NeedsUnknownSourcesPermission : ApkInstallLaunchResult
    data class Error(val message: String) : ApkInstallLaunchResult
}

/**
 * 1-Tap APK Installer using Android's scoped `FileProvider` URI and `ACTION_VIEW`.
 * Checks `canRequestPackageInstalls()` on Android 8+ and guides the user gracefully to
 * "Install unknown apps" settings if permission has not been granted yet.
 */
object ApkInstallerHelper {

    fun isApkPath(path: String?): Boolean {
        return !path.isNullOrBlank() && path.lowercase().endsWith(".apk")
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownSourcesSettings(context: Context): ApkInstallLaunchResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return ApkInstallLaunchResult.InstallerOpened
        }
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(settingsIntent)
            ApkInstallLaunchResult.NeedsUnknownSourcesPermission
        }.getOrElse { err ->
            ApkInstallLaunchResult.Error("Enable 'Install unknown apps' in Android Settings (${err.message})")
        }
    }

    fun installApk(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists() || !apkFile.isFile) {
            return ApkInstallLaunchResult.Error("APK file not found on disk: ${apkFile.name}")
        }
        if (!apkFile.name.lowercase().endsWith(".apk")) {
            return ApkInstallLaunchResult.Error("Only .apk artifacts can be installed directly (.aab must be uploaded to Play Console).")
        }

        if (!canInstallPackages(context)) {
            return openUnknownSourcesSettings(context)
        }

        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.InstallerOpened
        }.getOrElse { err ->
            ApkInstallLaunchResult.Error("Could not launch Android APK installer: ${err.message ?: "Unknown error"}")
        }
    }
}
