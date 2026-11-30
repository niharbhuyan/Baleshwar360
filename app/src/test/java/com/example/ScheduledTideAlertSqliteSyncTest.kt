package com.example

import com.example.data.local.ScheduledTideAlertEntity
import com.example.data.notification.ChandipurTideType
import com.example.data.notification.ScheduledTideNotification
import com.example.data.repository.ScheduledTideAlertRepository
import com.example.ui.viewmodel.TideAlertListFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduledTideAlertSqliteSyncTest {

    private fun middayEpoch(year: Int = 2026, month: Int = Calendar.NOVEMBER, day: Int = 28): Long {
        return Calendar.getInstance().apply {
            set(year, month, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun entityRoundTripPreservesHighAndLowTideTelemetryFields() {
        val now = middayEpoch()
        val highPeak = now + 3L * 3600_000L
        val highTrigger = highPeak - 30L * 60_000L

        val highRecord = ScheduledTideNotification(
            eventId = "HIGH_TIDE_20261128_1500",
            tideType = ChandipurTideType.HIGH_TIDE,
            peakEpochMs = highPeak,
            triggerEpochMs = highTrigger,
            leadMinutes = 30,
            predictedHeightMeters = 3.65,
            estimatedRecessionKm = 0.4,
            requestCode = 71021
        )

        val entity = ScheduledTideAlertEntity.fromScheduledNotification(
            record = highRecord,
            telemetrySource = "Chandipur Hydrographic Live",
            nowMillis = now
        )

        assertEquals(highRecord.eventId, entity.eventId)
        assertEquals(ChandipurTideType.HIGH_TIDE.wireKey, entity.tideType)
        assertEquals(ChandipurTideType.HIGH_TIDE, entity.toTideType())
        assertEquals("Today", entity.dayLabelEn)
        assertEquals("ଆଜି", entity.dayLabelOr)
        assertEquals(ScheduledTideAlertEntity.STATUS_SCHEDULED, entity.status)
        assertEquals("Chandipur Hydrographic Live", entity.telemetrySource)
        assertEquals(highRecord, entity.toScheduledNotification())
    }

    @Test
    fun entityMapsTomorrowLabelForNextDayLowTide() {
        val now = middayEpoch()
        val tomorrowPeak = now + 24L * 3600_000L + 2L * 3600_000L
        val tomorrowTrigger = tomorrowPeak - 45L * 60_000L

        val lowRecord = ScheduledTideNotification(
            eventId = "LOW_TIDE_20261129_1400",
            tideType = ChandipurTideType.LOW_TIDE,
            peakEpochMs = tomorrowPeak,
            triggerEpochMs = tomorrowTrigger,
            leadMinutes = 45,
            predictedHeightMeters = 0.55,
            estimatedRecessionKm = 3.9,
            requestCode = 88412
        )

        val entity = ScheduledTideAlertEntity.fromScheduledNotification(
            record = lowRecord,
            nowMillis = now
        )

        assertEquals(ChandipurTideType.LOW_TIDE, entity.toTideType())
        assertEquals("Tomorrow", entity.dayLabelEn)
        assertEquals("ଆସନ୍ତାକାଲି", entity.dayLabelOr)
        assertEquals(45, entity.leadMinutes)
        assertEquals(lowRecord, entity.toScheduledNotification())
    }

    @Test
    fun syncPlanDeletesStaleCancelledRowsAndSortsUpsertsChronologically() {
        val now = middayEpoch()

        val laterHigh = ScheduledTideNotification(
            eventId = "HIGH_TIDE_LATER",
            tideType = ChandipurTideType.HIGH_TIDE,
            peakEpochMs = now + 8L * 3600_000L,
            triggerEpochMs = now + 7L * 3600_000L + 30L * 60_000L,
            leadMinutes = 30,
            predictedHeightMeters = 3.55,
            estimatedRecessionKm = 0.5,
            requestCode = 1002
        )
        val earlierLow = ScheduledTideNotification(
            eventId = "LOW_TIDE_EARLIER",
            tideType = ChandipurTideType.LOW_TIDE,
            peakEpochMs = now + 2L * 3600_000L,
            triggerEpochMs = now + 1L * 3600_000L + 30L * 60_000L,
            leadMinutes = 30,
            predictedHeightMeters = 0.62,
            estimatedRecessionKm = 3.7,
            requestCode = 1001
        )
        val expiredHigh = ScheduledTideNotification(
            eventId = "HIGH_TIDE_EXPIRED",
            tideType = ChandipurTideType.HIGH_TIDE,
            peakEpochMs = now - 60_000L,
            triggerEpochMs = now - 31L * 60_000L,
            leadMinutes = 30,
            predictedHeightMeters = 3.40,
            estimatedRecessionKm = 0.6,
            requestCode = 1000
        )

        val existingDbRows = listOf(
            ScheduledTideAlertEntity.fromScheduledNotification(earlierLow, nowMillis = now - 10_000L),
            ScheduledTideAlertEntity.fromScheduledNotification(
                ScheduledTideNotification(
                    eventId = "CANCELLED_BY_USER",
                    tideType = ChandipurTideType.HIGH_TIDE,
                    peakEpochMs = now + 5L * 3600_000L,
                    triggerEpochMs = now + 4L * 3600_000L + 30L * 60_000L,
                    leadMinutes = 30,
                    predictedHeightMeters = 3.5,
                    estimatedRecessionKm = 0.5,
                    requestCode = 1009
                ),
                nowMillis = now - 10_000L
            )
        )

        val plan = ScheduledTideAlertRepository.computeSyncPlan(
            schedulerRecords = listOf(laterHigh, expiredHigh, earlierLow),
            existingDbRows = existingDbRows,
            telemetrySource = "Chandipur Harmonic Telemetry",
            nowMillis = now
        )

        assertEquals(listOf("CANCELLED_BY_USER"), plan.staleEventIdsToDelete)
        assertEquals(2, plan.entitiesToUpsert.size)
        assertEquals("LOW_TIDE_EARLIER", plan.entitiesToUpsert[0].eventId)
        assertEquals("HIGH_TIDE_LATER", plan.entitiesToUpsert[1].eventId)
    }

    @Test
    fun syncPlanDeletesAllRowsWhenSchedulerCleared() {
        val now = middayEpoch()
        val existing = ScheduledTideAlertEntity.fromScheduledNotification(
            ScheduledTideNotification(
                eventId = "LAST_REMAINING_ALERT",
                tideType = ChandipurTideType.LOW_TIDE,
                peakEpochMs = now + 3L * 3600_000L,
                triggerEpochMs = now + 2L * 3600_000L + 30L * 60_000L,
                leadMinutes = 30,
                predictedHeightMeters = 0.70,
                estimatedRecessionKm = 3.5,
                requestCode = 2001
            ),
            nowMillis = now
        )

        val plan = ScheduledTideAlertRepository.computeSyncPlan(
            schedulerRecords = emptyList(),
            existingDbRows = listOf(existing),
            nowMillis = now
        )

        assertEquals(listOf("LAST_REMAINING_ALERT"), plan.staleEventIdsToDelete)
        assertTrue(plan.entitiesToUpsert.isEmpty())
    }

    @Test
    fun filteringAndStatusPartitioningMatchesListViewRules() {
        val now = middayEpoch()
        val rows = listOf(
            ScheduledTideAlertEntity.fromScheduledNotification(
                ScheduledTideNotification(
                    eventId = "H1",
                    tideType = ChandipurTideType.HIGH_TIDE,
                    peakEpochMs = now + 4L * 3600_000L,
                    triggerEpochMs = now + 3L * 3600_000L + 30L * 60_000L,
                    leadMinutes = 30,
                    predictedHeightMeters = 3.6,
                    estimatedRecessionKm = 0.5,
                    requestCode = 301
                ),
                nowMillis = now,
                status = ScheduledTideAlertEntity.STATUS_SCHEDULED
            ),
            ScheduledTideAlertEntity.fromScheduledNotification(
                ScheduledTideNotification(
                    eventId = "L1",
                    tideType = ChandipurTideType.LOW_TIDE,
                    peakEpochMs = now + 2L * 3600_000L,
                    triggerEpochMs = now + 1L * 3600_000L + 30L * 60_000L,
                    leadMinutes = 30,
                    predictedHeightMeters = 0.6,
                    estimatedRecessionKm = 3.8,
                    requestCode = 302
                ),
                nowMillis = now,
                status = ScheduledTideAlertEntity.STATUS_SCHEDULED
            ),
            ScheduledTideAlertEntity.fromScheduledNotification(
                ScheduledTideNotification(
                    eventId = "H_TRIGGERED",
                    tideType = ChandipurTideType.HIGH_TIDE,
                    peakEpochMs = now + 6L * 3600_000L,
                    triggerEpochMs = now + 5L * 3600_000L + 30L * 60_000L,
                    leadMinutes = 30,
                    predictedHeightMeters = 3.5,
                    estimatedRecessionKm = 0.5,
                    requestCode = 303
                ),
                nowMillis = now,
                status = ScheduledTideAlertEntity.STATUS_TRIGGERED
            )
        )

        val upcoming = rows
            .filter { it.status == ScheduledTideAlertEntity.STATUS_SCHEDULED && it.peakEpochMs > now }
            .sortedBy { it.triggerEpochMs }

        assertEquals(listOf("L1", "H1"), upcoming.map { it.eventId })

        val highOnly = upcoming.filter { it.tideType == ChandipurTideType.HIGH_TIDE.wireKey }
        val lowOnly = upcoming.filter { it.tideType == ChandipurTideType.LOW_TIDE.wireKey }

        assertEquals(1, highOnly.size)
        assertEquals("H1", highOnly.first().eventId)
        assertEquals(1, lowOnly.size)
        assertEquals("L1", lowOnly.first().eventId)
        assertEquals(3, TideAlertListFilter.values().size)
    }
}
