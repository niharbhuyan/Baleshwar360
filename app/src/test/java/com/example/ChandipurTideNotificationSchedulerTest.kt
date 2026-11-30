package com.example

import com.example.data.notification.ChandipurTideNotificationScheduler
import com.example.data.notification.ChandipurTideType
import com.example.data.notification.ScheduledTideNotification
import com.example.data.notification.UpcomingTideEvent
import com.example.data.service.ChandipurTideAlarmReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Chandipur Beach harmonic tidal telemetry extrema detection,
 * trigger-time computation, lead-time clamping, and scheduled tide alarm contract.
 */
class ChandipurTideNotificationSchedulerTest {

    @Test
    fun computeUpcomingTideEvents_detectsAlternatingHighAndLowTidesFromHarmonicTelemetry() {
        val baseEpoch = 1795850000000L // Deterministic timestamp
        val events = ChandipurTideNotificationScheduler.computeUpcomingTideEvents(
            nowMillis = baseEpoch,
            horizonHours = 48,
            maxEvents = 8
        )

        assertTrue("Expected at least 6 upcoming high/low tide extrema in 48h", events.size >= 6)
        assertTrue(events.any { it.tideType == ChandipurTideType.HIGH_TIDE })
        assertTrue(events.any { it.tideType == ChandipurTideType.LOW_TIDE })

        for (i in events.indices) {
            val ev = events[i]
            assertTrue("Event must be strictly in the future", ev.peakEpochMs > baseEpoch)
            assertTrue("Height within Chandipur harmonic bounds", ev.predictedHeightMeters in 0.25..3.95)
            assertTrue("Recession within Chandipur bounds", ev.estimatedRecessionKm in 0.2..4.2)
            assertTrue(ev.peakTimeLabel.isNotBlank())
            assertTrue(ev.dayLabelEn.isNotBlank())
            assertTrue(ev.dayLabelOr.isNotBlank())
            assertTrue(ev.safetyGuidanceEn.isNotBlank())
            assertTrue(ev.safetyGuidanceOr.isNotBlank())

            if (i > 0) {
                assertNotEquals(
                    "Consecutive tidal extrema must alternate High/Low",
                    events[i - 1].tideType,
                    ev.tideType
                )
                assertTrue(
                    "Consecutive tides must be at least 3 hours apart",
                    ev.peakEpochMs - events[i - 1].peakEpochMs >= 3L * 3600_000L
                )
            }
        }
    }

    @Test
    fun computeTriggerEpochMs_appliesAndClampsLeadTimeMinutesAccurately() {
        val peakEpochMs = 1795900000000L
        val event = UpcomingTideEvent(
            eventId = "HIGH_TIDE_20261128_1800",
            tideType = ChandipurTideType.HIGH_TIDE,
            peakEpochMs = peakEpochMs,
            predictedHeightMeters = 3.62,
            estimatedRecessionKm = 0.5,
            dayLabelEn = "Today",
            dayLabelOr = "ଆଜି",
            peakTimeLabel = "06:00 PM",
            safetyGuidanceEn = "Return to shore before surge",
            safetyGuidanceOr = "ତଟକୁ ଫେରିଆସନ୍ତୁ"
        )

        assertEquals(peakEpochMs - 15 * 60_000L, event.computeTriggerEpochMs(15))
        assertEquals(peakEpochMs - 30 * 60_000L, event.computeTriggerEpochMs(30))
        assertEquals(peakEpochMs - 60 * 60_000L, event.computeTriggerEpochMs(60))
        // Clamping bounds (min 5m, max 120m)
        assertEquals(peakEpochMs - 5 * 60_000L, event.computeTriggerEpochMs(1))
        assertEquals(peakEpochMs - 120 * 60_000L, event.computeTriggerEpochMs(240))
    }

    @Test
    fun tideTypeWireKeyAndAlarmReceiverConstantsMatchContract() {
        assertEquals(ChandipurTideType.HIGH_TIDE, ChandipurTideType.fromWireKey("HIGH_TIDE"))
        assertEquals(ChandipurTideType.LOW_TIDE, ChandipurTideType.fromWireKey("low_tide"))
        assertEquals(ChandipurTideType.HIGH_TIDE, ChandipurTideType.fromWireKey("unknown"))

        assertEquals(
            "com.example.action.TRIGGER_SCHEDULED_TIDE_EVENT",
            ChandipurTideAlarmReceiver.ACTION_TRIGGER_SCHEDULED_TIDE_EVENT
        )
        assertEquals("extra_tide_event_id", ChandipurTideAlarmReceiver.EXTRA_TIDE_EVENT_ID)
        assertEquals("extra_tide_type", ChandipurTideAlarmReceiver.EXTRA_TIDE_TYPE)
        assertEquals("extra_tide_peak_epoch_ms", ChandipurTideAlarmReceiver.EXTRA_TIDE_PEAK_EPOCH_MS)
        assertEquals("extra_tide_lead_minutes", ChandipurTideAlarmReceiver.EXTRA_TIDE_LEAD_MINUTES)
        assertEquals(listOf(15, 30, 45, 60), ChandipurTideNotificationScheduler.AVAILABLE_LEAD_MINUTES)
    }

    @Test
    fun scheduledTideNotificationModelRetainsTelemetryFields() {
        val peak = 1795920000000L
        val record = ScheduledTideNotification(
            eventId = "LOW_TIDE_20261129_0000",
            tideType = ChandipurTideType.LOW_TIDE,
            peakEpochMs = peak,
            triggerEpochMs = peak - 30 * 60_000L,
            leadMinutes = 30,
            predictedHeightMeters = 0.62,
            estimatedRecessionKm = 3.9,
            requestCode = 9242
        )

        assertEquals(ChandipurTideType.LOW_TIDE, record.tideType)
        assertEquals(30 * 60_000L, record.peakEpochMs - record.triggerEpochMs)
        assertEquals(3.9, record.estimatedRecessionKm, 0.001)
        assertEquals(0.62, record.predictedHeightMeters, 0.001)
    }
}
