package dev.rugved.updora.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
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

    fun hasNotificationPermission(): Boolean = hasNotificationPermission(context)

    fun showUpdateAvailable(release: ReleaseAsset) {
        if (!hasNotificationPermission()) return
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
                        val cleanPreview = stripMarkdownForPreview(release.notes)
                        if (cleanPreview.isNotBlank()) {
                            append("\n")
                            append(cleanPreview)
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

        /** Returns `true` when the app can post update notifications on the current Android version. */
        fun hasNotificationPermission(context: Context): Boolean {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }
            return true
        }

        private val HEADING_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s+")
        private val BULLET_REGEX = Regex("(?m)^\\s*[-*+]\\s+")
        private val LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val DECORATION_REGEX = Regex("(\\*\\*|__|~~|`)")
        private val MULTI_NEWLINE_REGEX = Regex("\\n{2,}")

        internal fun stripMarkdownForPreview(raw: String, maxChars: Int = 180): String {
            if (raw.isBlank()) return ""
            val cleaned = raw
                .replace("\r\n", "\n")
                .replace(LINK_REGEX, "$1")
                .replace(HEADING_REGEX, "")
                .replace(BULLET_REGEX, "• ")
                .replace(DECORATION_REGEX, "")
                .replace(MULTI_NEWLINE_REGEX, "\n")
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .trim()
            if (cleaned.length <= maxChars) return cleaned
            return cleaned.take((maxChars - 3).coerceAtLeast(1)).trimEnd() + "..."
        }
    }
}
