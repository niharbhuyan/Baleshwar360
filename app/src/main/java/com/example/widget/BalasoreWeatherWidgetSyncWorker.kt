package com.example.widget

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that keeps all Balasore home screen weather widgets
 * ([BalasoreQuickRainTempWidgetProvider], [BalasoreMiniTempRainWidgetProvider], and
 * [BalasoreWeatherWidgetProvider]) synchronized with fresh temperature & rain forecasts
 * even when the app is closed.
 */
class BalasoreWeatherWidgetSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            BalasoreQuickRainTempWidgetProvider.refreshTelemetrySuspend(applicationContext)
            BalasoreWeatherWidgetProvider.triggerUpdate(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Periodic weather widget sync notice: ${e.message}")
            BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(applicationContext)
            BalasoreWeatherWidgetProvider.updateAllWidgets(applicationContext)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "BalasoreWidgetSync"
        const val WORK_NAME_PERIODIC = "balasore_weather_widgets_periodic_sync"

        fun schedulePeriodicSync(context: Context, repeatIntervalMinutes: Long = 30L) {
            try {
                val safeInterval = repeatIntervalMinutes.coerceAtLeast(15L)
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<BalasoreWeatherWidgetSyncWorker>(
                    safeInterval,
                    TimeUnit.MINUTES
                )
                    .setConstraints(constraints)
                    .addTag(TAG)
                    .build()

                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        WORK_NAME_PERIODIC,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request
                    )
            } catch (e: Exception) {
                Log.w(TAG, "Unable to schedule periodic widget sync: ${e.message}")
            }
        }
    }
}
