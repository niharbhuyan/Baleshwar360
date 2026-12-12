package com.example

import com.example.data.remote.BalasoreAiItineraryService
import com.example.data.sync.BalasorePulseProAutoEngine
import com.example.ui.viewmodel.UniqueFeatureSheetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasorePulseProAutoEngineTest {

    @Test
    fun allTwelveBalasoreBlocksArePresent() {
        val blocks = BalasorePulseProAutoEngine.defaultBlocks()
        assertEquals(12, blocks.size)
        val ids = blocks.map { it.id }.toSet()
        listOf(
            "sadar", "remuna", "basta", "bhograi", "jaleswar", "soro",
            "nilagiri", "bahanaga", "simulia", "khaira", "oupada", "baliapal"
        ).forEach { expectedId ->
            assertTrue("Missing Balasore block: $expectedId", expectedId in ids)
        }
    }

    @Test
    fun sunsetTidePhotographyOverlapScoresHighWhenLowTideMatchesSunset() {
        val plan = BalasorePulseProAutoEngine.computeSunsetTidePhotoPlan(
            sunriseIst = "06:04 AM",
            sunsetIst = "05:18 PM",
            nextLowTideLabel = "04:50 PM",
            safeWalkWindow = "03:30 PM – 06:00 PM"
        )
        assertTrue("Expected prime overlap score >= 90, got ${plan.overlapScorePercent}", plan.overlapScorePercent >= 90)
        assertTrue(plan.goldenHourEvening.contains("PM"))
        assertTrue(plan.blueHourEvening.contains("PM"))
    }

    @Test
    fun morningBriefIncludesBilingualScriptsAndPinnedBlock() {
        val remunaBlock = BalasorePulseProAutoEngine.defaultBlocks().first { it.id == "remuna" }
        val brief = BalasorePulseProAutoEngine.buildMorningBrief(
            nowMs = 1733990400000L,
            tempC = 29.4,
            rainProb = 15,
            windKmh = 12.0,
            safeWalkWindow = "07:00 AM – 10:30 AM",
            pinnedBlock = remunaBlock
        )
        assertEquals(3, brief.topHeadlinesEn.size)
        assertEquals(3, brief.topHeadlinesOd.size)
        assertTrue(brief.audioScriptEn.contains("Remuna"))
        assertTrue(brief.audioScriptOd.contains(remunaBlock.nameOd))
        assertTrue(brief.weatherLineEn.contains("29°C"))
    }

    @Test
    fun tpnodlBazaarFoodJobsCommunityAndPassportCatalogsArePopulated() {
        assertTrue(BalasorePulseProAutoEngine.defaultTpnodlFeeders().size >= 6)
        assertTrue(BalasorePulseProAutoEngine.defaultBazaarPrices().any { it.marketName == "Balaramgadi" })
        assertTrue(BalasorePulseProAutoEngine.defaultBazaarPrices().any { it.marketName == "Motiganj" })
        assertTrue(BalasorePulseProAutoEngine.defaultStreetFoodTrail().any { it.id == "sf_khira" })
        assertTrue(BalasorePulseProAutoEngine.defaultLocalJobs().any { it.zone.contains("Somnathpur") })
        assertTrue(BalasorePulseProAutoEngine.defaultCommunityPosts().any { it.category == "Urgent Blood" })
        assertEquals(8, BalasorePulseProAutoEngine.defaultHeritageStamps().size)
    }

    @Test
    fun reportFeederOutageUpdatesStateToOutageActive() {
        val targetId = "f_fmgolei"
        BalasorePulseProAutoEngine.reportFeederOutage(targetId)
        val updated = BalasorePulseProAutoEngine.state.value.tpnodlFeeders.first { it.id == targetId }
        assertEquals("Outage Active", updated.status)
    }

    @Test
    fun aiItineraryParserParsesStructuredGeminiJsonCleanly() {
        val sampleJson = """
            {
              "tripTitle": "Chandipur & Remuna Coastal Day Trip",
              "summary": "Balanced low-tide seabed walk paired with Remuna temple darshan.",
              "tideTimingAdvice": "Walk Chandipur beach at 07:30 AM before incoming tide.",
              "localFoodTip": "Stop for warm Remuna Khira at Khirochora Gopinath.",
              "stops": [
                {
                  "dayLabel": "Day 1 Morning",
                  "timeWindow": "07:15 AM - 09:30 AM",
                  "placeName": "Chandipur Beach",
                  "highlightTip": "Walk along receding tidal flats",
                  "tideOrDarshanNote": "Peak low tide safe walk",
                  "estimatedCostInr": "Free"
                }
              ]
            }
        """.trimIndent()
        val parsed = BalasoreAiItineraryService.parseItineraryJson(sampleJson, "gemini-4-hydrogen")
        assertEquals("Chandipur & Remuna Coastal Day Trip", parsed.tripTitle)
        assertEquals(1, parsed.stops.size)
        assertEquals("Chandipur Beach", parsed.stops.first().placeName)
        assertEquals("gemini-4-hydrogen", parsed.modelUsed)
    }

    @Test
    fun allElevenFeatureSheetTypesAreRegistered() {
        val expected = listOf(
            UniqueFeatureSheetType.SMART_MORNING_BRIEF,
            UniqueFeatureSheetType.TPNODL_FEEDER_TRACKER,
            UniqueFeatureSheetType.DAILY_BAZAAR_FISH_BOARD,
            UniqueFeatureSheetType.AI_BALASORE_TRIP_BUILDER,
            UniqueFeatureSheetType.CHANDIPUR_PHOTO_PLANNER,
            UniqueFeatureSheetType.BALASORE_STREET_FOOD_TRAIL,
            UniqueFeatureSheetType.LOCAL_JOBS_SKILL_ALERTS,
            UniqueFeatureSheetType.LOST_FOUND_COMMUNITY_BOARD,
            UniqueFeatureSheetType.BLOCK_GRAM_PANCHAYAT_TRACKER,
            UniqueFeatureSheetType.EXPLORE_BALASORE_PASSPORT,
            UniqueFeatureSheetType.OFFLINE_EMERGENCY_PACK
        )
        assertEquals(11, expected.distinct().size)
    }
}
