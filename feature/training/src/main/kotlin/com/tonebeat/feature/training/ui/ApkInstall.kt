package com.tonebeat.feature.training.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

enum class ApkInstallOutcome {
    STARTED,
    NEED_PERMISSION,
    UNAVAILABLE,
}

fun installApk(context: Context, apkFile: File?): ApkInstallOutcome {
    if (apkFile == null || !apkFile.exists() || apkFile.length() == 0L) {
        return ApkInstallOutcome.UNAVAILABLE
    }
    if (!context.packageManager.canRequestPackageInstalls()) {
        return ApkInstallOutcome.NEED_PERMISSION
    }
    return try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ApkInstallOutcome.STARTED
    } catch (_: Exception) {
        ApkInstallOutcome.UNAVAILABLE
    }
}

fun openUnknownSourcesSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
