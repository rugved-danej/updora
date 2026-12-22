package dev.rugved.updora.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.engine.UpdateRepository
import java.util.concurrent.TimeUnit

/** Connects your app's single [UpdateRepository] instance to [UpdateCheckWorker]. */
object UpdateWorkerBridge {
    @Volatile
    var repositoryProvider: ((Context) -> UpdateRepository)? = null

    @Volatile
    var notificationsProvider: ((Context) -> UpdateNotifications)? = null

    @Volatile
    var enabledProvider: ((Context) -> Boolean)? = null
}

/** WorkManager job that checks for updates periodically while connected to a network. */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val enabled = UpdateWorkerBridge.enabledProvider?.invoke(applicationContext) ?: true
        if (!enabled) return Result.success()

        val repository = UpdateWorkerBridge.repositoryProvider?.invoke(applicationContext)
            ?: return Result.success()
        val notifications = UpdateWorkerBridge.notificationsProvider?.invoke(applicationContext)

        return try {
            val update = repository.refresh()
            if (update != null) {
                notifications?.showUpdateAvailable(update)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "updora_periodic_check"

        fun schedule(context: Context, interval: UpdateCheckInterval = UpdateCheckInterval.DAILY) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                interval.minutes,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setInitialDelay(interval.minutes, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
