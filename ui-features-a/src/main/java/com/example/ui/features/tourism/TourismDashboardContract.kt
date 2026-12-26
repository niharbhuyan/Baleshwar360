package com.example.ui.features.tourism

import androidx.annotation.DrawableRes
import com.example.data.model.Hotspot

/**
 * Unified photo item supporting both cached remote Google Places / backend image URLs
 * and bundled offline drawables for zero-latency coastal viewing.
 */
data class TourismSpotPhoto(
    val url: String? = null,
    @param:DrawableRes val fallbackDrawableRes: Int,
    val caption: String
)

/**
 * Immutable UI state for the Balasore Tourism Dashboard following Unidirectional Data Flow (UDF).
 */
data class TourismDashboardUiState(
    val allSpots: List<Hotspot> = emptyList(),
    val featuredSpotlights: List<Hotspot> = emptyList(),
    val filteredSpots: List<Hotspot> = emptyList(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val activeDetailSpot: Hotspot? = null,
    val lightboxSpot: Hotspot? = null,
    val lightboxInitialPage: Int = 0,
    val favoriteIds: Set<String> = emptySet(),
    val cacheSourceLabel: String = "Room Offline Cache + Google Places Ready",
    val isRefreshing: Boolean = false
)

/**
 * User interaction intents dispatched from the Tourism Dashboard UI to [TourismDashboardViewModel].
 */
sealed interface TourismDashboardIntent {
    data class SelectCategory(val category: String) : TourismDashboardIntent
    data class UpdateSearchQuery(val query: String) : TourismDashboardIntent
    data class OpenSpotDetails(val spot: Hotspot) : TourismDashboardIntent
    data object DismissSpotDetails : TourismDashboardIntent
    data class OpenPhotoLightbox(val spot: Hotspot, val initialPage: Int = 0) : TourismDashboardIntent
    data object DismissPhotoLightbox : TourismDashboardIntent
    data class SyncFavorites(val favoriteIds: Set<String>) : TourismDashboardIntent
    data class RefreshPlaces(val forceRefresh: Boolean = true) : TourismDashboardIntent
}
