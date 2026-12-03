package com.example.ui.features.tourism

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.Hotspot
import com.example.data.remote.BalasoreWeatherAndPlacesCacheModule
import com.example.data.repository.BalasoreRepository
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * MVVM ViewModel driving the Balasore Tourism Dashboard frontend architecture.
 * Merges Room/curated landmarks (spotlighting Chandipur Beach, Remuna Khirachora Gopinath,
 * Talasari, Panchalingeswar, Kuldiha, and Emami Jagannath) with [BalasoreWeatherAndPlacesCacheModule]
 * so descriptions, multi-photo galleries, and turn-by-turn directions stay fast and offline-resilient.
 */
class TourismDashboardViewModel(
    private val appContext: Context,
    private val placesCacheModule: BalasoreWeatherAndPlacesCacheModule = BalasoreWeatherAndPlacesCacheModule(appContext)
) : ViewModel() {

    private val _uiState = MutableStateFlow(TourismDashboardUiState())
    val uiState: StateFlow<TourismDashboardUiState> = _uiState.asStateFlow()

    init {
        loadInitialSpots()
        observeRoomHotspots()
    }

    private fun loadInitialSpots() {
        val curated = BalasoreRepository.hotspots
        updateSpots(curated, sourceLabel = "Curated Balasore Landmarks")
    }

    private fun observeRoomHotspots() {
        viewModelScope.launch {
            AppDatabase.getInstance(appContext).hotspotDao().getAllHotspots().collect { entities ->
                if (entities.isEmpty()) return@collect
                val roomModels = entities.map { entity ->
                    Hotspot(
                        id = entity.id,
                        name = entity.name,
                        odiaName = entity.odiaName.ifBlank { entity.name },
                        category = entity.category,
                        description = entity.shortDescription,
                        location = entity.highlights.ifBlank { "Baleshwar (${entity.distanceKmFromBls} km)" },
                        rating = 4.8,
                        isFeatured = entity.isFavorite || entity.distanceKmFromBls <= 18,
                        timing = entity.timings.ifBlank { "06:00 AM - 06:00 PM" },
                        distanceKm = entity.distanceKmFromBls.toDouble(),
                        detailedDescription = entity.fullDescription.ifBlank { entity.shortDescription },
                        historicalSignificance = entity.specialty,
                        operatingHours = entity.timings,
                        latitude = entity.latitude,
                        longitude = entity.longitude,
                        imageUrl = entity.imageUrl,
                        galleryImageUrls = entity.galleryImageUrls
                            .split("|")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                    )
                }
                val merged = (BalasoreRepository.hotspots + roomModels)
                    .distinctBy { it.id.ifBlank { it.name.lowercase(Locale.US) } }
                updateSpots(merged, sourceLabel = "Room Local Cache + Google Places Ready")
            }
        }
    }

    fun onIntent(intent: TourismDashboardIntent) {
        when (intent) {
            is TourismDashboardIntent.SelectCategory -> {
                _uiState.update { state ->
                    val filtered = applyFilter(state.allSpots, intent.category, state.searchQuery)
                    state.copy(selectedCategory = intent.category, filteredSpots = filtered)
                }
            }

            is TourismDashboardIntent.UpdateSearchQuery -> {
                _uiState.update { state ->
                    val filtered = applyFilter(state.allSpots, state.selectedCategory, intent.query)
                    state.copy(searchQuery = intent.query, filteredSpots = filtered)
                }
            }

            is TourismDashboardIntent.OpenSpotDetails -> {
                _uiState.update { it.copy(activeDetailSpot = intent.spot) }
            }

            TourismDashboardIntent.DismissSpotDetails -> {
                _uiState.update { it.copy(activeDetailSpot = null) }
            }

            is TourismDashboardIntent.OpenPhotoLightbox -> {
                _uiState.update {
                    it.copy(
                        lightboxSpot = intent.spot,
                        lightboxInitialPage = intent.initialPage
                    )
                }
            }

            TourismDashboardIntent.DismissPhotoLightbox -> {
                _uiState.update { it.copy(lightboxSpot = null, lightboxInitialPage = 0) }
            }

            is TourismDashboardIntent.SyncFavorites -> {
                _uiState.update { it.copy(favoriteIds = intent.favoriteIds) }
            }

            is TourismDashboardIntent.RefreshPlaces -> {
                refreshCachedPlaces(forceRefresh = intent.forceRefresh)
            }
        }
    }

    private fun refreshCachedPlaces(forceRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val cachedPlaces = runCatching {
                placesCacheModule.getLocalTouristAttractions(forceRefresh = forceRefresh)
            }.getOrNull()

            if (!cachedPlaces.isNullOrEmpty()) {
                val mapped = cachedPlaces.map { place ->
                    Hotspot(
                        id = place.id,
                        name = place.name,
                        odiaName = place.odiaName.ifBlank { place.name },
                        category = place.category,
                        description = place.summary,
                        location = place.address,
                        rating = place.rating,
                        isFeatured = place.rating >= 4.7,
                        timing = place.operatingHours,
                        distanceKm = 12.0,
                        detailedDescription = place.detailedDescription,
                        operatingHours = place.operatingHours,
                        reviewCount = place.userRatingsTotal,
                        latitude = place.latitude,
                        longitude = place.longitude,
                        imageUrl = place.primaryImageUrl,
                        galleryImageUrls = place.imageUrls
                    )
                }
                val merged = (BalasoreRepository.hotspots + mapped)
                    .distinctBy { it.id.ifBlank { it.name.lowercase(Locale.US) } }
                val source = cachedPlaces.firstOrNull()?.source ?: "Cached Places"
                updateSpots(merged, sourceLabel = source)
            }
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private fun updateSpots(spots: List<Hotspot>, sourceLabel: String) {
        _uiState.update { state ->
            val featured = buildFeaturedSpotlights(spots)
            val filtered = applyFilter(spots, state.selectedCategory, state.searchQuery)
            state.copy(
                allSpots = spots,
                featuredSpotlights = featured,
                filteredSpots = filtered,
                cacheSourceLabel = sourceLabel
            )
        }
    }

    private fun buildFeaturedSpotlights(spots: List<Hotspot>): List<Hotspot> {
        val priorityOrder = listOf(
            "chandipur_beach",
            "panchalingeswar",
            "khirachora_gopinatha",
            "talasari_beach",
            "emami_jagannath",
            "kuldiha_sanctuary"
        )
        val byPriority = priorityOrder.mapNotNull { id ->
            spots.firstOrNull {
                it.id.equals(id, ignoreCase = true) ||
                    (id == "panchalingeswar" && (it.id.equals("panchalingeswar_temple", ignoreCase = true) || it.name.contains("Panchalingeswar", ignoreCase = true))) ||
                    (id == "khirachora_gopinatha" && it.name.contains("Remuna", ignoreCase = true)) ||
                    (id == "kuldiha_sanctuary" && it.id.equals("kuldiha_wildlife_sanctuary", ignoreCase = true))
            }
        }
        val remainingFeatured = spots.filter { spot ->
            byPriority.none { it.id == spot.id } && spot.isFeatured
        }
        return (byPriority + remainingFeatured).distinctBy { it.id }.take(8)
    }

    private fun applyFilter(spots: List<Hotspot>, category: String, query: String): List<Hotspot> {
        val cleanQuery = query.trim()
        return spots.filter { spot ->
            val matchesCat = category.equals("All", ignoreCase = true) ||
                category.isBlank() ||
                spot.category.contains(category, ignoreCase = true) ||
                (category.equals("Temples", ignoreCase = true) && spot.category.contains("Temple", ignoreCase = true)) ||
                (category.equals("Beaches", ignoreCase = true) && spot.category.contains("Beach", ignoreCase = true))
            val matchesQuery = cleanQuery.isBlank() ||
                spot.name.contains(cleanQuery, ignoreCase = true) ||
                spot.odiaName.contains(cleanQuery, ignoreCase = true) ||
                spot.location.contains(cleanQuery, ignoreCase = true) ||
                spot.description.contains(cleanQuery, ignoreCase = true) ||
                spot.category.contains(cleanQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    companion object {
        fun resolveSpotPhotos(spot: Hotspot): List<TourismSpotPhoto> {
            val offlinePhotos = BalasoreHotspotMediaResolver.galleryFor(spot.id, spot.category, spot.name)
            val remoteUrls = (listOf(spot.imageUrl) + spot.galleryImageUrls)
                .map { it.trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .distinct()

            return if (remoteUrls.isNotEmpty()) {
                val remoteMapped = remoteUrls.mapIndexed { index, url ->
                    val fallback = offlinePhotos[index % offlinePhotos.size]
                    TourismSpotPhoto(
                        url = url,
                        fallbackDrawableRes = fallback.drawableRes,
                        caption = if (index == 0) "${spot.name} — Live Place Photo" else fallback.caption
                    )
                }
                val offlineTail = offlinePhotos.map {
                    TourismSpotPhoto(
                        url = null,
                        fallbackDrawableRes = it.drawableRes,
                        caption = it.caption
                    )
                }
                (remoteMapped + offlineTail).take(5)
            } else {
                offlinePhotos.map {
                    TourismSpotPhoto(
                        url = null,
                        fallbackDrawableRes = it.drawableRes,
                        caption = it.caption
                    )
                }
            }
        }

        fun launchDirectionsToSpot(context: Context, spot: Hotspot) {
            val navUri = Uri.parse("google.navigation:q=${spot.latitude},${spot.longitude}&mode=d")
            val googleMapsIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(googleMapsIntent)
            } catch (_: Exception) {
                try {
                    val geoUri = Uri.parse(
                        "geo:${spot.latitude},${spot.longitude}?q=${spot.latitude},${spot.longitude}(${Uri.encode(spot.name)})"
                    )
                    context.startActivity(
                        Intent.createChooser(Intent(Intent.ACTION_VIEW, geoUri), "Directions to ${spot.name}")
                    )
                } catch (_: Exception) {
                    try {
                        val webUri = Uri.parse(
                            "https://www.google.com/maps/dir/?api=1&destination=${spot.latitude},${spot.longitude}"
                        )
                        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                    } catch (_: Exception) {
                        Toast.makeText(context, "No maps app available to open directions", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TourismDashboardViewModel(context.applicationContext) as T
        }
    }
}
