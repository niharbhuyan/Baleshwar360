package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.notification.ChandipurTideType
import com.example.data.notification.ScheduledTideNotification
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Room SQLite entity storing scheduled Chandipur Beach High & Low Tide local push notifications
 * so users can inspect, filter, and manage their upcoming tide alerts in a reactive list view.
 */
@Entity(tableName = "scheduled_tide_alerts")
data class ScheduledTideAlertEntity(
    @PrimaryKey
    val eventId: String,
    val tideType: String, // "HIGH_TIDE" or "LOW_TIDE"
    val peakEpochMs: Long,
    val triggerEpochMs: Long,
    val leadMinutes: Int,
    val predictedHeightMeters: Double,
    val estimatedRecessionKm: Double,
    val dayLabelEn: String,
    val dayLabelOr: String,
    val peakTimeLabel: String,
    val triggerTimeLabel: String,
    val status: String = STATUS_SCHEDULED,
    val requestCode: Int = 0,
    val telemetrySource: String = "Chandipur Harmonic Telemetry",
    val lastSyncedEpochMs: Long = System.currentTimeMillis()
) {
    fun toTideType(): ChandipurTideType = ChandipurTideType.fromWireKey(tideType)

    fun toScheduledNotification(): ScheduledTideNotification {
        return ScheduledTideNotification(
            eventId = eventId,
            tideType = toTideType(),
            peakEpochMs = peakEpochMs,
            triggerEpochMs = triggerEpochMs,
            leadMinutes = leadMinutes,
            predictedHeightMeters = predictedHeightMeters,
            estimatedRecessionKm = estimatedRecessionKm,
            requestCode = requestCode
        )
    }

    companion object {
        const val STATUS_SCHEDULED = "SCHEDULED"
        const val STATUS_TRIGGERED = "TRIGGERED"
        const val STATUS_CANCELLED = "CANCELLED"

        fun fromScheduledNotification(
            record: ScheduledTideNotification,
            telemetrySource: String = "Chandipur Harmonic Telemetry",
            nowMillis: Long = System.currentTimeMillis(),
            status: String = STATUS_SCHEDULED
        ): ScheduledTideAlertEntity {
            val clockFmt = SimpleDateFormat("hh:mm a", Locale.US)
            val shortDateFmt = SimpleDateFormat("EEE, MMM d", Locale.US)
            val todayStart = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val tomorrowStart = todayStart + 24L * 3600_000L
            val dayAfterStart = tomorrowStart + 24L * 3600_000L

            val (dayEn, dayOr) = when {
                record.peakEpochMs < tomorrowStart -> "Today" to "ଆଜି"
                record.peakEpochMs < dayAfterStart -> "Tomorrow" to "ଆସନ୍ତାକାଲି"
                else -> shortDateFmt.format(Date(record.peakEpochMs)) to shortDateFmt.format(Date(record.peakEpochMs))
            }

            return ScheduledTideAlertEntity(
                eventId = record.eventId,
                tideType = record.tideType.wireKey,
                peakEpochMs = record.peakEpochMs,
                triggerEpochMs = record.triggerEpochMs,
                leadMinutes = record.leadMinutes,
                predictedHeightMeters = record.predictedHeightMeters,
                estimatedRecessionKm = record.estimatedRecessionKm,
                dayLabelEn = dayEn,
                dayLabelOr = dayOr,
                peakTimeLabel = clockFmt.format(Date(record.peakEpochMs)),
                triggerTimeLabel = clockFmt.format(Date(record.triggerEpochMs)),
                status = status,
                requestCode = record.requestCode,
                telemetrySource = telemetrySource,
                lastSyncedEpochMs = nowMillis
            )
        }
    }
}
