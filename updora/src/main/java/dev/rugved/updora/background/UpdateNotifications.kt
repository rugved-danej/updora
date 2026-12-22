package dev.rugved.updora.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.UpdateConfig

/** Posts a notification when a background check discovers a newer release. */
class UpdateNotifications(
    private val context: Context,
    private val config: UpdateConfig
) {
    private val manager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    fun showUpdateAvailable(release: ReleaseAsset) {
        ensureChannel()
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply {
                putExtra(EXTRA_TRIGGER_UPDATE_CHECK, true)
                putExtra(EXTRA_UPDATE_VERSION, release.version)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            ?: return

        val pendingIntent = PendingIntent.getActivity(
            context,
            config.notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIcon = if (config.notificationIconRes != 0) {
            config.notificationIconRes
        } else {
            context.applicationInfo.icon
        }

        val notification = NotificationCompat.Builder(context, config.notificationChannelId)
            .setSmallIcon(smallIcon)
            .setContentTitle("${config.appName}: ${config.strings.notificationTitle}")
            .setContentText("${config.strings.notificationBodyPrefix} ${release.version}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append("${config.strings.notificationBodyPrefix} ${release.version}")
                        if (release.notes.isNotBlank()) {
                            append("\n")
                            append(release.notes.take(180))
                        }
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching { manager.notify(config.notificationId, notification) }
    }

    fun cancel() {
        runCatching { manager.cancel(config.notificationId) }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            config.notificationChannelId,
            config.strings.notificationChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = config.strings.notificationChannelDescription
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val EXTRA_TRIGGER_UPDATE_CHECK = "dev.rugved.updora.EXTRA_TRIGGER_UPDATE_CHECK"
        const val EXTRA_UPDATE_VERSION = "dev.rugved.updora.EXTRA_UPDATE_VERSION"
    }
}
