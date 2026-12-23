package dev.rugved.updora.engine

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import dev.rugved.updora.core.InstallOutcome
import dev.rugved.updora.core.InstallStrategy
import java.io.File

/** Hands off a staged APK (or browser link) according to [InstallStrategy]. */
class UpdateInstaller(
    private val context: Context,
    private val fileProviderAuthority: String,
    private val strategy: InstallStrategy = InstallStrategy.SYSTEM_INSTALLER
) {
    fun install(apkFile: File, fallbackUrl: String? = null): InstallOutcome = when (strategy) {
        InstallStrategy.BROWSER_HANDOFF -> openBrowser(fallbackUrl)
        InstallStrategy.PACKAGE_INSTALLER_SESSION -> installViaSession(apkFile)
        InstallStrategy.SYSTEM_INSTALLER -> launchSystemInstaller(apkFile)
    }

    private fun openBrowser(url: String?): InstallOutcome {
        if (url.isNullOrBlank()) return InstallOutcome.Failure("No release download URL available")
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallOutcome.Launched
        }.getOrElse { error ->
            InstallOutcome.Failure(error.message ?: "Unable to open release link")
        }
    }

    private fun launchSystemInstaller(apkFile: File): InstallOutcome {
        if (!apkFile.exists()) return InstallOutcome.Failure("Update APK not found")
        return runCatching {
            val uri = FileProvider.getUriForFile(context, fileProviderAuthority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallOutcome.Launched
        }.getOrElse { error ->
            val hint = if (error is IllegalArgumentException && error.message?.contains("configured root") == true) {
                "Add <cache-path name=\"updora_cache\" path=\"updater/\" /> to res/xml/file_paths.xml"
            } else {
                error.message ?: "Unable to launch installer"
            }
            InstallOutcome.Failure(hint)
        }
    }

    private fun installViaSession(apkFile: File): InstallOutcome {
        if (!apkFile.exists()) return InstallOutcome.Failure("Update APK not found")
        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("update.apk", 0, apkFile.length()).use { out ->
                    apkFile.inputStream().use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
                val callbackIntent = Intent("${context.packageName}.UPDATE_INSTALL_STATUS")
                    .setPackage(context.packageName)
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pending = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pending.intentSender)
            }
            InstallOutcome.Launched
        }.getOrElse {
            launchSystemInstaller(apkFile)
        }
    }
}
