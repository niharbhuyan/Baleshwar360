package com.example.data.model

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.HotspotEntity
import com.squareup.moshi.JsonClass
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Canonical category taxonomy for Balasore Tourism Hotspots aligned across
 * Room SQLite (`tourism_hotspots`), Cloud Firestore (`tourism_hotspots`),
 * and backend PostgreSQL/SQLite (`backend/schema.sql`).
 */
enum class TourismCategoryType(
    val labelEn: String,
    val labelOd: String,
    val pinHexColor: Long
) {
    BEACH("Beaches", "ବେଳାଭୂମି", 0xFF0284C7),
    TEMPLE("Temples", "ମନ୍ଦିର", 0xFFD97706),
    WILDLIFE("Wildlife", "ବନ୍ୟପ୍ରାଣୀ", 0xFF059669),
    HERITAGE("Heritage", "ଐତିହ୍ୟ", 0xFF7C3AED),
    PICNIC_SPOT("Picnic Spots", "ପିକନିକ୍", 0xFF0D9488);

    companion object {
        fun fromRawCategory(raw: String): TourismCategoryType {
            val normalized = raw.trim().lowercase(Locale.US)
            return when {
                normalized.contains("beach") || normalized.contains("coast") || normalized.contains("estuary") || normalized.contains("port") -> BEACH
                normalized.contains("temple") || normalized.contains("shrine") || normalized.contains("spiritual") -> TEMPLE
                normalized.contains("wildlife") || normalized.contains("sanctuary") || normalized.contains("eco") || normalized.contains("forest") -> WILDLIFE
                normalized.contains("picnic") || normalized.contains("waterfall") || normalized.contains("hill") -> PICNIC_SPOT
                else -> HERITAGE
            }
        }
    }
}

/**
 * Structured geographic pin coordinate with formatted display helpers and mapping deep links.
 */
@JsonClass(generateAdapter = true)
data class TourismPinCoordinate(
    val latitude: Double,
    val longitude: Double,
    val regionCode: String = "BLS_SADAR",
    val addressLabel: String = "Balasore, Odisha"
) {
    fun formattedLatLng(): String = String.format(Locale.US, "%.4f°N, %.4f°E", latitude, longitude)
}

/**
 * Visitor planning metadata for a Balasore tourism destination.
 */
@JsonClass(generateAdapter = true)
data class TourismVisitLogistics(
    val operatingHours: String,
    val entryFee: String,
    val bestSeason: String,
    val localTip: String = ""
)

/**
 * Unified, serialization-ready data schema for a Balasore Tourism Hotspot.
 * Directly bridges backend GeoJSON/SQL rows, Firestore documents, Room entities, and Compose UI.
 */
@JsonClass(generateAdapter = true)
data class TourismHotspotSchema(
    val spotId: String,
    val nameEn: String,
    val nameOd: String,
    val category: TourismCategoryType,
    val shortSummary: String,
    val fullDescription: String,
    val historicalSignificance: String = "",
    val rating: Double = 4.6,
    val reviewCount: Int = 0,
    val pin: TourismPinCoordinate,
    val logistics: TourismVisitLogistics,
    val distanceFromBlsCenterKm: Double,
    val estimatedDriveMinutes: Int,
    val heroImageUrl: String = "",
    val galleryImageUrls: List<String> = emptyList(),
    val isFeatured: Boolean = false
)

/**
 * Structured Directions request payload targeting Google Maps Directions API / native navigation intents.
 */
@JsonClass(generateAdapter = true)
data class TourismDirectionsPayload(
    val destinationName: String,
    val destinationLat: Double,
    val destinationLng: Double,
    val originLat: Double = BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
    val originLng: Double = BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG,
    val travelMode: String = "driving",
    val googleMapsDirectionsUrl: String,
    val nativeNavigationUri: String,
    val geoFallbackUri: String
)

/**
 * Mapping Service & Directions API helper for Balasore Tourism Hotspots.
 * Computes Haversine distances/ETAs from Balasore center and constructs resilient
 * Google Maps Directions API URLs with native Maps + universal `geo:` fallbacks.
 */
object BalasoreMappingDirectionsHelper {
    const val BALASORE_STATION_LAT = 21.4934
    const val BALASORE_STATION_LNG = 86.9335

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return ((earthRadiusKm * c) * 10.0).roundToInt() / 10.0
    }

    fun estimateRoadMinutes(distanceKm: Double): Int {
        // Road factor (~1.25x straight line) at average Balasore district speed (~38 km/h)
        val roadKm = (distanceKm * 1.25).coerceAtLeast(1.0)
        return ((roadKm / 38.0) * 60.0).roundToInt().coerceAtLeast(5)
    }

    fun buildDirectionsPayload(
        name: String,
        destinationLat: Double,
        destinationLng: Double,
        originLat: Double = BALASORE_STATION_LAT,
        originLng: Double = BALASORE_STATION_LNG,
        travelMode: String = "driving"
    ): TourismDirectionsPayload {
        val encodedName = URLEncoder.encode(name, "UTF-8")
        val directionsApiUrl =
            "https://www.google.com/maps/dir/?api=1" +
                "&origin=$originLat,$originLng" +
                "&destination=$destinationLat,$destinationLng" +
                "&travelmode=$travelMode"
        val navUri = "google.navigation:q=$destinationLat,$destinationLng&mode=d"
        val geoUri = "geo:$destinationLat,$destinationLng?q=$destinationLat,$destinationLng($encodedName)"
        return TourismDirectionsPayload(
            destinationName = name,
            destinationLat = destinationLat,
            destinationLng = destinationLng,
            originLat = originLat,
            originLng = originLng,
            travelMode = travelMode,
            googleMapsDirectionsUrl = directionsApiUrl,
            nativeNavigationUri = navUri,
            geoFallbackUri = geoUri
        )
    }

    fun launchGetDirections(
        context: Context,
        name: String,
        latitude: Double,
        longitude: Double
    ): Boolean {
        val payload = buildDirectionsPayload(name, latitude, longitude)
        val googleMapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse(payload.nativeNavigationUri)).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(googleMapsIntent)
            true
        }.recoverCatching {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse(payload.geoFallbackUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(geoIntent)
            true
        }.recoverCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(payload.googleMapsDirectionsUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    fun fromHotspot(spot: Hotspot, fallbackLat: Double? = null, fallbackLng: Double? = null): TourismHotspotSchema {
        val lat = if (spot.latitude != 21.4934 || spot.id == "fakir_mohan_smruti") {
            spot.latitude
        } else {
            fallbackLat ?: spot.latitude
        }
        val lng = if (spot.longitude != 86.9135 || spot.id == "fakir_mohan_smruti") {
            spot.longitude
        } else {
            fallbackLng ?: spot.longitude
        }
        val computedDist = if (spot.distanceKm > 0.0) {
            spot.distanceKm
        } else {
            haversineKm(BALASORE_STATION_LAT, BALASORE_STATION_LNG, lat, lng)
        }
        return TourismHotspotSchema(
            spotId = spot.id,
            nameEn = spot.name,
            nameOd = spot.odiaName.ifBlank { spot.name },
            category = TourismCategoryType.fromRawCategory(spot.category),
            shortSummary = spot.description,
            fullDescription = spot.effectiveDetailedDescription,
            historicalSignificance = spot.historicalSignificance,
            rating = spot.rating,
            reviewCount = spot.reviewCount,
            pin = TourismPinCoordinate(
                latitude = lat,
                longitude = lng,
                addressLabel = spot.location.ifBlank { "Balasore, Odisha" }
            ),
            logistics = TourismVisitLogistics(
                operatingHours = spot.effectiveOperatingHours,
                entryFee = if (spot.category.contains("Wildlife", ignoreCase = true)) "₹50 (Forest Permit)" else "Free / Nominal",
                bestSeason = "October – March"
            ),
            distanceFromBlsCenterKm = computedDist,
            estimatedDriveMinutes = estimateRoadMinutes(computedDist),
            heroImageUrl = spot.imageUrl,
            galleryImageUrls = spot.galleryImageUrls,
            isFeatured = spot.rating >= 4.7
        )
    }

    fun fromEntity(entity: HotspotEntity): TourismHotspotSchema {
        val dist = entity.distanceKmFromBls.toDouble().takeIf { it > 0.0 }
            ?: haversineKm(BALASORE_STATION_LAT, BALASORE_STATION_LNG, entity.latitude, entity.longitude)
        return TourismHotspotSchema(
            spotId = entity.id,
            nameEn = entity.name,
            nameOd = entity.odiaName.ifBlank { entity.name },
            category = TourismCategoryType.fromRawCategory(entity.category),
            shortSummary = entity.shortDescription,
            fullDescription = entity.fullDescription.ifBlank { entity.shortDescription },
            historicalSignificance = entity.specialty,
            pin = TourismPinCoordinate(
                latitude = entity.latitude,
                longitude = entity.longitude,
                addressLabel = "Balasore (${entity.distanceKmFromBls} km)"
            ),
            logistics = TourismVisitLogistics(
                operatingHours = entity.timings.ifBlank { "6:00 AM – 6:00 PM" },
                entryFee = entity.entryFee.ifBlank { "Free" },
                bestSeason = entity.bestTimeToVisit.ifBlank { "Oct – Mar" },
                localTip = entity.localTip
            ),
            distanceFromBlsCenterKm = dist,
            estimatedDriveMinutes = estimateRoadMinutes(dist),
            heroImageUrl = entity.imageUrl,
            galleryImageUrls = entity.galleryImageUrls.split("|").map { it.trim() }.filter { it.isNotEmpty() },
            isFeatured = entity.isFavorite
        )
    }
}
