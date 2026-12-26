package com.example

import com.example.data.notification.AqiAlertThreshold
import com.example.data.notification.AqiThresholdStatus
import com.example.data.notification.BalasoreAqiAlertEvaluator
import com.example.data.remote.AqiHourlyTrendPoint
import com.example.ui.components.BalasoreParticulateBreakdownHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardAqiBreakdownAndAlertTest {

    @Test
    fun summarizeParticulate_computesSharesAvgPeakAndRatioAccurately() {
        val points = listOf(
            AqiHourlyTrendPoint("1a", "t1", aqiCpcb = 55, pm25 = 10.0, pm10 = 40.0, isLive = true),
            AqiHourlyTrendPoint("2a", "t2", aqiCpcb = 72, pm25 = 30.0, pm10 = 60.0, isLive = true),
            AqiHourlyTrendPoint("3a", "t3", aqiCpcb = 64, pm25 = 20.0, pm10 = 50.0, isLive = true)
        )
        val summary = BalasoreParticulateBreakdownHelper.summarize(points)

        assertEquals(20.0, summary.pm25Current, 0.01)
        assertEquals(50.0, summary.pm10Current, 0.01)
        assertEquals(20.0, summary.pm25Avg24h, 0.01)
        assertEquals(50.0, summary.pm10Avg24h, 0.01)
        assertEquals(30.0, summary.pm25Peak24h, 0.01)
        assertEquals(60.0, summary.pm10Peak24h, 0.01)
        assertEquals(29, summary.pm25SharePercent)
        assertEquals(71, summary.pm10SharePercent)
        assertEquals(0.40, summary.fineToCoarseRatio, 0.01)
        assertEquals("PM2.5", summary.dominantLabel)
    }

    @Test
    fun summarizeParticulate_handlesEmptyListAndCoarseDominance() {
        val emptySummary = BalasoreParticulateBreakdownHelper.summarize(
            points = emptyList(),
            overridePm25 = 10.0,
            overridePm10 = 90.0
        )
        assertEquals(10.0, emptySummary.pm25Current, 0.01)
        assertEquals(90.0, emptySummary.pm10Current, 0.01)
        assertEquals(10, emptySummary.pm25SharePercent)
        assertEquals(90, emptySummary.pm10SharePercent)
        assertEquals("PM10", emptySummary.dominantLabel)
    }

    @Test
    fun alertEvaluator_classifiesSafeApproachingAndBreached() {
        assertEquals(AqiThresholdStatus.SAFE, BalasoreAqiAlertEvaluator.evaluateStatus(120, 201))
        assertEquals(AqiThresholdStatus.APPROACHING, BalasoreAqiAlertEvaluator.evaluateStatus(180, 201))
        assertEquals(AqiThresholdStatus.BREACHED, BalasoreAqiAlertEvaluator.evaluateStatus(201, 201))
        assertEquals(AqiThresholdStatus.BREACHED, BalasoreAqiAlertEvaluator.evaluateStatus(255, 201))
        assertEquals(54, BalasoreAqiAlertEvaluator.computeDeltaFromThreshold(255, 201))
        assertEquals(-81, BalasoreAqiAlertEvaluator.computeDeltaFromThreshold(120, 201))
    }

    @Test
    fun alertEvaluator_respectsEnabledCooldownAndSpikeOverride() {
        val baseTime = 1_700_000_000_000L
        val oneHour = 60L * 60L * 1000L

        // Disabled -> never fires
        assertFalse(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = false,
                currentAqi = 280,
                thresholdAqi = 201,
                lastNotifiedMs = 0L,
                nowMs = baseTime,
                lastNotifiedAqi = 0
            )
        )

        // Below threshold -> never fires
        assertFalse(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = true,
                currentAqi = 199,
                thresholdAqi = 201,
                lastNotifiedMs = 0L,
                nowMs = baseTime,
                lastNotifiedAqi = 0
            )
        )

        // First breach -> fires immediately
        assertTrue(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = true,
                currentAqi = 210,
                thresholdAqi = 201,
                lastNotifiedMs = 0L,
                nowMs = baseTime,
                lastNotifiedAqi = 0
            )
        )

        // Same level inside 3h cooldown -> suppressed
        assertFalse(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = true,
                currentAqi = 225,
                thresholdAqi = 201,
                lastNotifiedMs = baseTime,
                nowMs = baseTime + oneHour,
                lastNotifiedAqi = 210
            )
        )

        // Sharp spike >= 40 pts inside cooldown -> overrides cooldown and fires
        assertTrue(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = true,
                currentAqi = 255,
                thresholdAqi = 201,
                lastNotifiedMs = baseTime,
                nowMs = baseTime + oneHour,
                lastNotifiedAqi = 210
            )
        )

        // After 3h cooldown -> fires again
        assertTrue(
            BalasoreAqiAlertEvaluator.shouldTriggerAlert(
                enabled = true,
                currentAqi = 215,
                thresholdAqi = 201,
                lastNotifiedMs = baseTime,
                nowMs = baseTime + (4L * oneHour),
                lastNotifiedAqi = 210
            )
        )
    }

    @Test
    fun thresholdPresets_lookupMatchesConfiguredValues() {
        assertEquals(AqiAlertThreshold.MODERATE_101, AqiAlertThreshold.fromValue(101))
        assertEquals(AqiAlertThreshold.ELEVATED_151, AqiAlertThreshold.fromValue(151))
        assertEquals(AqiAlertThreshold.POOR_201, AqiAlertThreshold.fromValue(201))
        assertEquals(AqiAlertThreshold.VERY_POOR_301, AqiAlertThreshold.fromValue(301))
        assertEquals(AqiAlertThreshold.POOR_201, AqiAlertThreshold.fromValue(999))
    }
}
