package com.example.data.notification

/**
 * Type of upcoming tidal extremum detected from Chandipur Beach harmonic telemetry.
 */
enum class ChandipurTideType(
    val wireKey: String,
    val labelEn: String,
    val labelOr: String
) {
    HIGH_TIDE(
        wireKey = "HIGH_TIDE",
        labelEn = "High Tide",
        labelOr = "ଉଚ୍ଚ ଜୁଆର"
    ),
    LOW_TIDE(
        wireKey = "LOW_TIDE",
        labelEn = "Low Tide",
        labelOr = "ଭଟ୍ଟା (ନିମ୍ନ ଜୁଆର)"
    );

    companion object {
        fun fromWireKey(key: String?): ChandipurTideType {
            return entries.firstOrNull { it.wireKey.equals(key, ignoreCase = true) } ?: HIGH_TIDE
        }
    }
}

/**
 * Persisted record of a user-scheduled local push notification for a specific Chandipur tide event.
 */
data class ScheduledTideNotification(
    val eventId: String,
    val tideType: ChandipurTideType,
    val peakEpochMs: Long,
    val triggerEpochMs: Long,
    val leadMinutes: Int,
    val predictedHeightMeters: Double,
    val estimatedRecessionKm: Double,
    val requestCode: Int
)
