package com.example.data.maps

import com.example.data.local.HotspotEntity
import com.example.data.model.Hotspot
import com.example.ui.components.TouristLocationItem
import com.squareup.moshi.JsonClass

/**
 * Geographic coordinate schema for a Balasore tourism hotspot.
 * Supports direct (latitude, longitude) lookup as well as standard GeoJSON [lon, lat] ordering.
 */
@JsonClass(generateAdapter = true)
data class TourismCoordinates(
    val latitude: Double,
    val longitude: Double,
    val geoJsonType: String = "Point",
    val geoJsonCoordinates: List<Double> = listOf(longitude, latitude)
) {
    fun isValid(): Boolean =
        latitude in -90.0..90.0 &&
            longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
}

/**
 * Canonical data schema for local Balasore tourism hotspots.
 * Standardizes coordinates, short/full descriptions, category metadata, visiting timings,
 * ratings, and media assets across Room, Firestore, Backend Node API, and Interactive Map layers.
 */
@JsonClass(generateAdapter = true)
data class TourismHotspotSchema(
    val id: String,
    val name: String,
    val odiaName: String = "",
    val category: String,
    val shortDescription: String,
    val fullDescription: String = shortDescription,
    val coordinates: TourismCoordinates,
    val locationAddress: String = "Balasore, Odisha",
    val timings: String = "06:00 AM - 06:00 PM",
    val entryFee: String = "Free Entry",
    val distanceKmFromBalasore: Double = 0.0,
    val rating: Double = 4.6,
    val reviewCount: Int = 100,
    val tags: List<String> = emptyList(),
    val imageUrl: String = "",
    val isFavorite: Boolean = false
) {
    val latitude: Double get() = coordinates.latitude
    val longitude: Double get() = coordinates.longitude
    val effectiveDescription: String get() = shortDescription.ifBlank { fullDescription }

    fun toHotspotEntity(): HotspotEntity = HotspotEntity(
        id = id,
        name = name,
        odiaName = odiaName,
        category = category,
        shortDescription = shortDescription,
        fullDescription = fullDescription.ifBlank { shortDescription },
        highlights = if (tags.isNotEmpty()) tags.joinToString(", ") else category,
        distanceKmFromBls = distanceKmFromBalasore.toInt(),
        bestTimeToVisit = timings.ifBlank { "Morning & Evening" },
        timings = timings,
        entryFee = entryFee,
        specialty = category,
        localTip = locationAddress,
        latitude = coordinates.latitude,
        longitude = coordinates.longitude,
        imageUrl = imageUrl,
        isFavorite = isFavorite
    )
}

fun HotspotEntity.toTourismHotspotSchema(): TourismHotspotSchema = TourismHotspotSchema(
    id = id,
    name = name,
    odiaName = odiaName,
    category = category,
    shortDescription = shortDescription.ifBlank { fullDescription },
    fullDescription = fullDescription.ifBlank { shortDescription },
    coordinates = TourismCoordinates(
        latitude = latitude,
        longitude = longitude
    ),
    locationAddress = localTip.ifBlank { "Balasore, Odisha" },
    timings = timings.ifBlank { "06:00 AM - 06:00 PM" },
    entryFee = entryFee.ifBlank { "Free Entry" },
    distanceKmFromBalasore = distanceKmFromBls.toDouble(),
    rating = 4.6,
    tags = highlights.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.ifEmpty {
        listOf(category.lowercase(), "balasore")
    },
    imageUrl = imageUrl,
    isFavorite = isFavorite
)

fun Hotspot.toTourismHotspotSchema(): TourismHotspotSchema = TourismHotspotSchema(
    id = id,
    name = name,
    odiaName = odiaName,
    category = category,
    shortDescription = description,
    fullDescription = effectiveDetailedDescription,
    coordinates = TourismCoordinates(
        latitude = latitude,
        longitude = longitude
    ),
    locationAddress = location,
    timings = effectiveOperatingHours,
    distanceKmFromBalasore = distanceKm,
    rating = rating,
    reviewCount = reviewCount,
    tags = listOf(category.lowercase(), "balasore"),
    imageUrl = imageUrl
)

fun TouristLocationItem.toTourismHotspotSchema(): TourismHotspotSchema = TourismHotspotSchema(
    id = id,
    name = nameEn,
    odiaName = nameOr,
    category = categoryGroup,
    shortDescription = shortDescEn,
    fullDescription = detailedDescEn,
    coordinates = TourismCoordinates(
        latitude = latitude,
        longitude = longitude
    ),
    locationAddress = nearestTransitStop,
    timings = timings,
    entryFee = entryFee,
    distanceKmFromBalasore = baseDistanceKm,
    rating = rating,
    reviewCount = reviewCount,
    tags = listOf(categoryGroup.lowercase(), categoryEn.lowercase(), "balasore").distinct()
)
