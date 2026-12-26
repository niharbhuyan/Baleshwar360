package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for reactive SQLite persistence and synchronization of scheduled
 * Chandipur Beach High & Low Tide local push notifications.
 */
@Dao
interface ScheduledTideAlertDao {

    @Query(
        "SELECT * FROM scheduled_tide_alerts " +
            "WHERE status = 'SCHEDULED' AND peakEpochMs > :nowMillis " +
            "ORDER BY triggerEpochMs ASC"
    )
    fun observeUpcomingScheduledAlerts(nowMillis: Long): Flow<List<ScheduledTideAlertEntity>>

    @Query("SELECT * FROM scheduled_tide_alerts ORDER BY triggerEpochMs ASC")
    fun observeAllAlerts(): Flow<List<ScheduledTideAlertEntity>>

    @Query(
        "SELECT * FROM scheduled_tide_alerts " +
            "WHERE status = 'SCHEDULED' AND tideType = :tideType AND peakEpochMs > :nowMillis " +
            "ORDER BY triggerEpochMs ASC"
    )
    fun observeUpcomingByType(tideType: String, nowMillis: Long): Flow<List<ScheduledTideAlertEntity>>

    @Query(
        "SELECT * FROM scheduled_tide_alerts " +
            "WHERE status = 'SCHEDULED' AND peakEpochMs > :nowMillis " +
            "ORDER BY triggerEpochMs ASC"
    )
    suspend fun getUpcomingScheduledAlertsSync(nowMillis: Long): List<ScheduledTideAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(entity: ScheduledTideAlertEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ScheduledTideAlertEntity>)

    @Query(
        "UPDATE scheduled_tide_alerts " +
            "SET status = :status, lastSyncedEpochMs = :syncedAt " +
            "WHERE eventId = :eventId"
    )
    suspend fun updateStatus(eventId: String, status: String, syncedAt: Long)

    @Query("DELETE FROM scheduled_tide_alerts WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)

    @Query("DELETE FROM scheduled_tide_alerts WHERE status = 'SCHEDULED'")
    suspend fun clearAllScheduled()

    @Query(
        "DELETE FROM scheduled_tide_alerts " +
            "WHERE status = 'SCHEDULED' AND peakEpochMs <= :nowMillis"
    )
    suspend fun pruneExpiredScheduled(nowMillis: Long)
}
