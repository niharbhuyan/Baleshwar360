package com.example.ui.components

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.CacheSyncMetadataEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RoomNewsPreferencesRepository {
    const val ROOM_CACHE_KEY = "NEWS_PREFERENCES_ROOM"
    private const val PREFS_NAME = "balasore_room_news_prefs"
    private const val KEY_SELECTED_CATEGORIES = "selected_news_categories"

    val ALL_SELECTABLE_CATEGORIES = listOf(
        "Politics",
        "Education",
        "Tourism",
        "Defense",
        "Sports",
        "Civic",
        "Weather"
    )

    private val _selectedCategoriesFlow = MutableStateFlow<Set<String>>(ALL_SELECTABLE_CATEGORIES.toSet())
    val selectedCategoriesFlow: StateFlow<Set<String>> = _selectedCategoriesFlow.asStateFlow()

    private val _enforceRoomFilterFlow = MutableStateFlow(false)
    val enforceRoomFilterFlow: StateFlow<Boolean> = _enforceRoomFilterFlow.asStateFlow()

    fun initializeFromContext(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getStringSet(KEY_SELECTED_CATEGORIES, null)
        if (!saved.isNullOrEmpty()) {
            _selectedCategoriesFlow.value = saved
        }
        _enforceRoomFilterFlow.value = prefs.getBoolean("enforce_room_filter", false)
    }

    suspend fun loadFromRoomDatabase(context: Context): Set<String> {
        initializeFromContext(context)
        val db = AppDatabase.getInstance(context)
        val metadata = db.cacheMetadataDao().getMetadataSync(ROOM_CACHE_KEY)
        if (metadata != null && metadata.details.isNotBlank()) {
            val parsed = metadata.details.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (parsed.isNotEmpty()) {
                _selectedCategoriesFlow.value = parsed
                return parsed
            }
        } else {
            saveCategoriesToRoom(context, _selectedCategoriesFlow.value, _enforceRoomFilterFlow.value)
        }
        return _selectedCategoriesFlow.value
    }

    suspend fun saveCategoriesToRoom(
        context: Context,
        categories: Set<String>,
        enforceFilterInFeed: Boolean = _enforceRoomFilterFlow.value
    ) {
        val safeSet = if (categories.isEmpty()) setOf("Politics") else categories
        _selectedCategoriesFlow.value = safeSet
        _enforceRoomFilterFlow.value = enforceFilterInFeed

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SELECTED_CATEGORIES, safeSet)
            .putBoolean("enforce_room_filter", enforceFilterInFeed)
            .apply()

        val db = AppDatabase.getInstance(context)
        db.cacheMetadataDao().insertOrUpdate(
            CacheSyncMetadataEntity(
                cacheKey = ROOM_CACHE_KEY,
                cacheLabel = "User News Category Preferences (Room DB)",
                lastSyncedAt = System.currentTimeMillis(),
                itemCount = safeSet.size,
                status = if (enforceFilterInFeed) "FILTER_ACTIVE" else "SYNCED_OFFLINE",
                details = safeSet.joinToString(",")
            )
        )
    }
}
