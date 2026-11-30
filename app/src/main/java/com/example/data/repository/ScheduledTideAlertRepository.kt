package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ScheduledTideAlertDao
import com.example.data.local.ScheduledTideAlertEntity
import com.example.data.notification.ChandipurTideNotificationScheduler
import com.example.data.notification.ScheduledTideNotification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository abstracting Room SQLite (`ScheduledTideAlertDao`) and synchronizing
 * scheduled Chandipur High & Low Tide local push notifications between the platform
 * alarm scheduler and the local SQLite database.
 */
class ScheduledTideAlertRepository(
    private val dao: ScheduledTideAlertDao
) {

    fun observeUpcomingAlerts(nowMillis: Long = System.currentTimeMillis()): Flow<List<ScheduledTideAlertEntity>> {
        return dao.observeUpcomingScheduledAlerts(nowMillis)
    }

    fun observeAllAlerts(): Flow<List<ScheduledTideAlertEntity>> {
        return dao.observeAllAlerts()
    }

    /**
     * Upserts a single scheduled tide push notification into local SQLite.
     */
    suspend fun syncScheduledAlert(
        record: ScheduledTideNotification,
        telemetrySource: String = "Chandipur Harmonic Telemetry",
        nowMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val entity = ScheduledTideAlertEntity.fromScheduledNotification(
            record = record,
            telemetrySource = telemetrySource,
            nowMillis = nowMillis,
            status = ScheduledTideAlertEntity.STATUS_SCHEDULED
        )
        dao.upsertAlert(entity)
    }

    /**
     * Performs full synchronization between [ChandipurTideNotificationScheduler] and local SQLite:
     * 1. Prunes expired scheduled alerts from SQLite.
     * 2. Optionally restores future alerts from SQLite when [restoreIfSchedulerEmpty] is true
     *    (e.g., after a cold app-state reset where scheduler prefs are empty).
     * 3. Removes stale SQLite scheduled entries that were cancelled from the scheduler.
     * 4. Reconciles active scheduled alarms into SQLite so every scheduled High/Low tide appears in the list view.
     */
    suspend fun synchronizeWithScheduler(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        restoreIfSchedulerEmpty: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        dao.pruneExpiredScheduled(nowMillis)

        val schedulerRecords = ChandipurTideNotificationScheduler
            .loadScheduledNotifications(appContext)
            .filter { it.peakEpochMs > nowMillis }

        val existingDbRows = dao.getUpcomingScheduledAlertsSync(nowMillis)
        val telemetrySource = ChandipurTideNotificationScheduler.scheduleState.value.telemetrySource

        if (restoreIfSchedulerEmpty && schedulerRecords.isEmpty() && existingDbRows.isNotEmpty()) {
            // Restore persisted SQLite rows back into the platform alarm scheduler
            val restored = existingDbRows.map { it.toScheduledNotification() }
            ChandipurTideNotificationScheduler.restoreFromDatabaseRecords(appContext, restored, nowMillis)
            return@withContext restored.size
        }

        val plan = computeSyncPlan(
            schedulerRecords = schedulerRecords,
            existingDbRows = existingDbRows,
            telemetrySource = telemetrySource,
            nowMillis = nowMillis
        )

        // Remove any DB rows that were cancelled in the scheduler
        plan.staleEventIdsToDelete.forEach { staleId ->
            dao.deleteByEventId(staleId)
        }

        // Upsert all active scheduled alerts into SQLite
        if (plan.entitiesToUpsert.isNotEmpty()) {
            dao.upsertAll(plan.entitiesToUpsert)
        }
        plan.entitiesToUpsert.size
    }

    /**
     * Marks a scheduled tide alert as triggered in SQLite after the local push notification fires.
     */
    suspend fun markTriggered(eventId: String, nowMillis: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            dao.updateStatus(
                eventId = eventId,
                status = ScheduledTideAlertEntity.STATUS_TRIGGERED,
                syncedAt = nowMillis
            )
        }

    /**
     * Deletes a scheduled alert from SQLite and cancels its AlarmManager/WorkManager jobs.
     */
    suspend fun cancelAndDeleteAlert(context: Context, eventId: String) = withContext(Dispatchers.IO) {
        ChandipurTideNotificationScheduler.cancelNotificationForEvent(context, eventId)
        dao.deleteByEventId(eventId)
    }

    /**
     * Cancels all scheduled alerts in the scheduler and clears them from SQLite.
     */
    suspend fun clearAllScheduledAlerts(context: Context) = withContext(Dispatchers.IO) {
        ChandipurTideNotificationScheduler.cancelAllScheduledTides(context)
        dao.clearAllScheduled()
    }

    data class TideAlertSyncPlan(
        val staleEventIdsToDelete: List<String>,
        val entitiesToUpsert: List<ScheduledTideAlertEntity>
    )

    companion object {
        private const val TAG = "ScheduledTideRepo"

        fun computeSyncPlan(
            schedulerRecords: List<ScheduledTideNotification>,
            existingDbRows: List<ScheduledTideAlertEntity>,
            telemetrySource: String = "Chandipur Harmonic Telemetry",
            nowMillis: Long = System.currentTimeMillis()
        ): TideAlertSyncPlan {
            val activeRecords = schedulerRecords
                .filter { it.peakEpochMs > nowMillis }
                .sortedBy { it.triggerEpochMs }
            val activeIds = activeRecords.map { it.eventId }.toSet()
            val staleIds = existingDbRows
                .filter { it.eventId !in activeIds || it.peakEpochMs <= nowMillis }
                .map { it.eventId }
            val entities = activeRecords.map { record ->
                ScheduledTideAlertEntity.fromScheduledNotification(
                    record = record,
                    telemetrySource = telemetrySource,
                    nowMillis = nowMillis,
                    status = ScheduledTideAlertEntity.STATUS_SCHEDULED
                )
            }
            return TideAlertSyncPlan(
                staleEventIdsToDelete = staleIds,
                entitiesToUpsert = entities
            )
        }

        fun create(context: Context): ScheduledTideAlertRepository {
            val db = AppDatabase.getInstance(context.applicationContext)
            return ScheduledTideAlertRepository(db.scheduledTideAlertDao())
        }

        suspend fun safeSync(context: Context): Int {
            return runCatching {
                create(context).synchronizeWithScheduler(context)
            }.onFailure { err ->
                Log.w(TAG, "SQLite tide alert sync notice: ${err.message}")
            }.getOrDefault(0)
        }
    }
}
