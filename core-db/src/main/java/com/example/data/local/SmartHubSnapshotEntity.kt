package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local SQLite (Room) snapshot table storing auto-updated payloads and metadata for the
 * 7 Baleshwar Smart Citizen Hub modules (Train Tracker, Mandi Prices, Blood/Medicine,
 * TPNODL/Water Ward Alerts, Jobs/Rentals, Food/GI Craft Trail, Coastal Cyclone Readiness).
 */
@Entity(tableName = "smart_hub_snapshots")
data class SmartHubSnapshotEntity(
    @PrimaryKey val moduleKey: String,
    val statusBadge: String,
    val summaryText: String,
    val payloadJson: String,
    val sourceLabel: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface SmartHubSnapshotDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(snapshot: SmartHubSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(snapshots: List<SmartHubSnapshotEntity>)

    @Query("SELECT * FROM smart_hub_snapshots ORDER BY updatedAtMs DESC")
    fun observeAllSnapshots(): Flow<List<SmartHubSnapshotEntity>>

    @Query("SELECT * FROM smart_hub_snapshots WHERE moduleKey = :moduleKey LIMIT 1")
    suspend fun getSnapshot(moduleKey: String): SmartHubSnapshotEntity?

    @Query("SELECT MAX(updatedAtMs) FROM smart_hub_snapshots")
    fun observeLastUpdatedAt(): Flow<Long?>
}
