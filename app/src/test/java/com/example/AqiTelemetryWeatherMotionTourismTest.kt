package com.example

import com.example.data.remote.AirPollutionComponents
import com.example.data.remote.AirPollutionItem
import com.example.data.remote.AirQualityIndexMain
import com.example.data.remote.OpenWeatherAirPollutionResponse
import com.example.ui.components.AqiTier
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.components.BalasoreAqiTelemetryHelper
import com.example.ui.components.BalasoreWeatherMotionHelper
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AqiTelemetryWeatherMotionTourismTest {

    @Test
    fun `mapEuropeanAqiAndParticulatesToOwmLevel chooses conservative highest risk tier`() {
        assertEquals(1, BalasoreAqiTelemetryHelper.mapEuropeanAqiAndParticulatesToOwmLevel(15, 8.0, 20.0))
        assertEquals(2, BalasoreAqiTelemetryHelper.mapEuropeanAqiAndParticulatesToOwmLevel(35, 18.0, 36.0))
        assertEquals(4, BalasoreAqiTelemetryHelper.mapEuropeanAqiAndParticulatesToOwmLevel(25, 68.0, 40.0))
        assertEquals(5, BalasoreAqiTelemetryHelper.mapEuropeanAqiAndParticulatesToOwmLevel(90, 95.0, 210.0))
    }

    @Test
    fun `evaluatePm25 and evaluatePm10 enforce WHO limits and progress clamping`() {
        val pm25Safe = BalasoreAqiTelemetryHelper.evaluatePm25(12.0)
        assertFalse(pm25Safe.isElevated)
        assertEquals("Optimal (WHO Safe)", pm25Safe.statusEn)
        assertTrue(pm25Safe.progressRatio in 0.04f..1f)

        val pm25Elevated = BalasoreAqiTelemetryHelper.evaluatePm25(82.0)
        assertTrue(pm25Elevated.isElevated)
        assertEquals("High PM2.5", pm25Elevated.statusEn)

        val pm10Safe = BalasoreAqiTelemetryHelper.evaluatePm10(34.0)
        assertFalse(pm10Safe.isElevated)
        assertEquals("Optimal (WHO Safe)", pm10Safe.statusEn)

        val pm10Extreme = BalasoreAqiTelemetryHelper.evaluatePm10(500.0)
        assertTrue(pm10Extreme.isElevated)
        assertEquals(1f, pm10Extreme.progressRatio, 0.0001f)
    }

    @Test
    fun `buildTelemetrySnapshot produces bilingual advisories for every AQI tier`() {
        AqiTier.entries.forEach { tier ->
            val response = OpenWeatherAirPollutionResponse(
                list = listOf(
                    AirPollutionItem(
                        main = AirQualityIndexMain(aqi = tier.level),
                        components = AirPollutionComponents(
                            pm2_5 = when (tier) {
                                AqiTier.GOOD -> 8.0
                                AqiTier.FAIR -> 18.0
                                AqiTier.MODERATE -> 42.0
                                AqiTier.POOR -> 68.0
                                AqiTier.VERY_POOR -> 110.0
                            },
                            pm10 = when (tier) {
                                AqiTier.GOOD -> 18.0
                                AqiTier.FAIR -> 36.0
                                AqiTier.MODERATE -> 78.0
                                AqiTier.POOR -> 140.0
                                AqiTier.VERY_POOR -> 210.0
                            },
                            o3 = 52.0,
                            no2 = 12.0,
                            so2 = 4.5,
                            co = 240.0
                        )
                    )
                )
            )
            val snap = BalasoreAqiTelemetryHelper.buildTelemetrySnapshot(response)
            assertEquals(tier, snap.tier)
            assertTrue(snap.advisory.headlineEn.isNotBlank())
            assertTrue(snap.advisory.headlineOr.isNotBlank())
            assertTrue(snap.advisory.generalAdviceEn.isNotBlank())
            assertTrue(snap.advisory.sensitiveGroupsEn.isNotBlank())
            assertTrue(snap.advisory.outdoorMaskTipEn.isNotBlank())
        }
    }

    @Test
    fun `weather motion helper computes temperature transition direction cleanly`() {
        assertEquals(1, BalasoreWeatherMotionHelper.computeTemperatureTransitionDirection(28.0, 29.4))
        assertEquals(-1, BalasoreWeatherMotionHelper.computeTemperatureTransitionDirection(31.2, 29.5))
        assertEquals(0, BalasoreWeatherMotionHelper.computeTemperatureTransitionDirection(30.0, 30.02))
        assertEquals(0, BalasoreWeatherMotionHelper.computeTemperatureTransitionDirection(null, 30.0))
        assertEquals("clouds", BalasoreWeatherMotionHelper.normalizeConditionKey("  Clouds "))
    }

    @Test
    fun `balasore tourism hotspots catalog has complete descriptions images and district coordinates`() {
        assertTrue(BALASORE_TOURIST_LOCATIONS.size >= 8)
        BALASORE_TOURIST_LOCATIONS.forEach { spot ->
            assertTrue("Missing nameEn for ${spot.id}", spot.nameEn.isNotBlank())
            assertTrue("Missing nameOr for ${spot.id}", spot.nameOr.isNotBlank())
            assertTrue("Missing shortDescEn for ${spot.id}", spot.shortDescEn.isNotBlank())
            assertTrue("Missing detailedDescEn for ${spot.id}", spot.detailedDescEn.isNotBlank())
            assertTrue("Missing timings for ${spot.id}", spot.timings.isNotBlank())
            assertTrue("Latitude out of bounds for ${spot.id}", spot.latitude in 20.5..22.5)
            assertTrue("Longitude out of bounds for ${spot.id}", spot.longitude in 86.0..88.0)
            val drawableRes = BalasoreHotspotMediaResolver.primaryDrawableFor(
                spotId = spot.id,
                category = spot.categoryGroup,
                name = spot.nameEn
            )
            assertTrue("Missing drawable mapping for ${spot.id}", drawableRes != 0)
        }
    }
}
