package com.example

import com.example.data.sync.BalasoreAllFeaturesAutoUpdateEngine
import com.example.data.sync.TripDuration
import com.example.data.sync.TripVibe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreAllFeaturesSuiteTest {

    @Test
    fun classifyRiverStatus_respectsWarningAndDangerThresholds() {
        assertEquals("SAFE", BalasoreAllFeaturesAutoUpdateEngine.classifyRiverStatus(5.5, 7.21, 8.13))
        assertEquals("WATCH", BalasoreAllFeaturesAutoUpdateEngine.classifyRiverStatus(6.6, 7.21, 8.13))
        assertEquals("WARNING", BalasoreAllFeaturesAutoUpdateEngine.classifyRiverStatus(7.5, 7.21, 8.13))
        assertEquals("DANGER", BalasoreAllFeaturesAutoUpdateEngine.classifyRiverStatus(8.4, 7.21, 8.13))
    }

    @Test
    fun computeRiverReadings_returnsAllThreeBalasoreRiversAndEscalatesWithRain() {
        val dry = BalasoreAllFeaturesAutoUpdateEngine.computeRiverReadings(rainMm = 0.0, windKmh = 12.0)
        val storm = BalasoreAllFeaturesAutoUpdateEngine.computeRiverReadings(rainMm = 30.0, windKmh = 52.0)

        assertEquals(3, dry.size)
        assertTrue(storm[0].currentLevelM > dry[0].currentLevelM)
        assertTrue(storm[0].damReleaseCusecs > dry[0].damReleaseCusecs)
    }

    @Test
    fun computeSeabedWalkScore_penalizesHighWindAndRain() {
        val ideal = BalasoreAllFeaturesAutoUpdateEngine.computeSeabedWalkScore(
            windowLabel = "07:00 AM – 10:30 AM",
            sunsetLabel = "05:38 PM",
            windKmh = 10.0,
            rainMm = 0.0,
            recessionKm = 4.5
        )
        val rough = BalasoreAllFeaturesAutoUpdateEngine.computeSeabedWalkScore(
            windowLabel = "07:00 AM – 10:30 AM",
            sunsetLabel = "05:38 PM",
            windKmh = 42.0,
            rainMm = 14.0,
            recessionKm = 2.5
        )
        assertTrue(ideal.score >= 80)
        assertTrue(rough.score < ideal.score)
        assertTrue(ideal.shareText.contains("Chandipur"))
    }

    @Test
    fun buildMorningAudioBriefing_includesLiveHeadlinesAndStatuses() {
        val brief = BalasoreAllFeaturesAutoUpdateEngine.buildMorningAudioBriefing(
            tempC = 28.4,
            weatherSummary = "Clear Coastal Sky",
            alertLevel = "ADVISORY",
            worstRiverStatus = "WATCH",
            bestWalkWindow = "07:15 AM – 10:45 AM",
            headlines = listOf("Balasore port expansion cleared", "New coastal bus route added")
        )
        assertTrue(brief.scriptEn.contains("28 degrees"))
        assertTrue(brief.scriptEn.contains("WATCH"))
        assertTrue(brief.scriptEn.contains("Balasore port expansion cleared"))
        assertTrue(brief.scriptOd.contains("ବାଲେଶ୍ୱର"))
    }

    @Test
    fun buildDayTripPlan_matchesRequestedDurationAndComputesRoute() {
        val halfDayBeach = BalasoreAllFeaturesAutoUpdateEngine.buildDayTripPlan(TripDuration.HALF_DAY, TripVibe.BEACH)
        val weekendHeritage = BalasoreAllFeaturesAutoUpdateEngine.buildDayTripPlan(TripDuration.WEEKEND, TripVibe.HERITAGE)

        assertEquals(3, halfDayBeach.stops.size)
        assertEquals(7, weekendHeritage.stops.size)
        assertTrue(halfDayBeach.totalDistanceKm > 0.0)
        assertTrue(weekendHeritage.shareSummary.contains("Weekend"))
    }

    @Test
    fun computeMandiPrices_returnsSeafoodVegetablesAndPaddyEntries() {
        val rates = BalasoreAllFeaturesAutoUpdateEngine.computeMandiPrices(daySeed = 120)
        assertTrue(rates.size >= 10)
        assertTrue(rates.any { it.itemEn.contains("Hilsa") })
        assertTrue(rates.any { it.itemEn.contains("Paddy") })
    }

    @Test
    fun heritageStopsAndChecklist_areNonEmptyAndLocalized() {
        assertTrue(BalasoreAllFeaturesAutoUpdateEngine.HERITAGE_AUDIO_STOPS.size >= 6)
        assertTrue(BalasoreAllFeaturesAutoUpdateEngine.HERITAGE_AUDIO_STOPS.all { it.storyOd.isNotBlank() && it.storyEn.isNotBlank() })
        assertTrue(BalasoreAllFeaturesAutoUpdateEngine.DEFAULT_CYCLONE_CHECKLIST.size >= 10)
        assertTrue(BalasoreAllFeaturesAutoUpdateEngine.DEFAULT_COMMUNITY_POSTS.isNotEmpty())
    }
}
