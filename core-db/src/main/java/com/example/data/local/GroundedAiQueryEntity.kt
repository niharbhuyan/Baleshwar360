package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local SQLite (Room) persistence for Gemini Google Search & Google Maps Grounding queries,
 * enabling instant offline recall of recent grounded Balasore answers, citations, and map places.
 */
@Entity(tableName = "grounded_ai_queries")
data class GroundedAiQueryEntity(
    @PrimaryKey val id: String,
    val query: String,
    val groundingMode: String, // "SEARCH_ONLY", "MAPS_ONLY", "COMBINED"
    val modelUsed: String,
    val responseSummary: String,
    val searchQueriesJoined: String = "",
    val citationsCount: Int = 0,
    val mapPlacesCount: Int = 0,
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface GroundedAiQueryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuery(entity: GroundedAiQueryEntity)

    @Query("SELECT * FROM grounded_ai_queries ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecentQueries(limit: Int = 25): Flow<List<GroundedAiQueryEntity>>

    @Query("SELECT * FROM grounded_ai_queries ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentQueries(limit: Int = 25): List<GroundedAiQueryEntity>

    @Query("DELETE FROM grounded_ai_queries")
    suspend fun clearAll()
}
