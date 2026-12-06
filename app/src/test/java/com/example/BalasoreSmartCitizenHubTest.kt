package com.example

import com.example.data.local.AppDatabase
import com.example.data.local.SmartHubSnapshotEntity
import com.example.data.model.SmartCitizenHubTab
import com.example.data.sync.BalasoreSmartHubAutoUpdateEngine
import com.example.ui.features.smarthub.buildOfflineEmergencySmsBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreSmartCitizenHubTest {

    @Test
    fun allSevenSmartCitizenHubTabsAreDefined() {
        assertEquals(7, SmartCitizenHubTab.entries.size)
        val keys = SmartCitizenHubTab.entries.map { it.key }.toSet()
        assertTrue(keys.contains("trains"))
        assertTrue(keys.contains("mandi"))
        assertTrue(keys.contains("blood_med"))
        assertTrue(keys.contains("utilities"))
        assertTrue(keys.contains("jobs"))
        assertTrue(keys.contains("food_craft"))
        assertTrue(keys.contains("coastal"))
    }

    @Test
    fun liveIstTrainBoardReturnsTenBlsJunctionTrainsWithStatusAndPlatforms() {
        val sampleNowMs = 1_760_000_000_000L
        val trains = BalasoreSmartHubAutoUpdateEngine.buildLiveIstTrainBoard(sampleNowMs)
        assertEquals(10, trains.size)
        assertTrue(trains.any { it.trainNumber == "22895" && it.trainName.contains("Vande Bharat") })
        assertTrue(trains.all { it.platform.startsWith("PF ") })
        assertTrue(trains.all { it.statusLabel.isNotBlank() })
    }

    @Test
    fun dailyAutoMandiPricesCoverAllCoreBalasoreMarketCategories() {
        val prices = BalasoreSmartHubAutoUpdateEngine.buildDailyAutoMandiPrices(1_760_000_000_000L)
        assertTrue(prices.size >= 8)
        val categories = prices.map { it.category }.toSet()
        assertTrue(categories.contains("Fish & Prawns"))
        assertTrue(categories.contains("Betel Leaf (Paan)"))
        assertTrue(categories.contains("Rice"))
        assertTrue(categories.contains("Vegetables"))
        assertTrue(prices.all { it.minPriceInr > 0 && it.maxPriceInr >= it.minPriceInr })
    }

    @Test
    fun marineAdvisoryClassifiesSafeCautionAndNoFishingThresholdsAccurately() {
        val now = 1_760_000_000_000L
        val safe = BalasoreSmartHubAutoUpdateEngine.buildMarineAdvisoryFromWind(
            windKmh = 14.0,
            gustKmh = 20.0,
            seaTempC = 29.0,
            sourceLabel = "Test",
            nowMs = now
        )
        assertEquals("SAFE_TO_VENTURE", safe.safetyVerdict)

        val caution = BalasoreSmartHubAutoUpdateEngine.buildMarineAdvisoryFromWind(
            windKmh = 31.0,
            gustKmh = 41.0,
            seaTempC = 28.5,
            sourceLabel = "Test",
            nowMs = now
        )
        assertEquals("CAUTION_NEARSHORE", caution.safetyVerdict)

        val danger = BalasoreSmartHubAutoUpdateEngine.buildMarineAdvisoryFromWind(
            windKmh = 52.0,
            gustKmh = 68.0,
            seaTempC = 27.0,
            sourceLabel = "Test",
            nowMs = now
        )
        assertEquals("NO_FISHING_WARNING", danger.safetyVerdict)
    }

    @Test
    fun roomDatabaseExposesSmartHubSnapshotDaoAndEntity() {
        val snapshot = SmartHubSnapshotEntity(
            moduleKey = "trains",
            statusBadge = "10 Trains Live",
            summaryText = "BLS Live Board",
            payloadJson = "{\"count\":10}",
            sourceLabel = "IST Corridor Schedule",
            updatedAtMs = 1_760_000_000_000L
        )
        assertEquals("trains", snapshot.moduleKey)
        assertTrue(AppDatabase::class.java.methods.any { it.name == "smartHubSnapshotDao" })
    }

    @Test
    fun offlineEmergencySmsBodyContainsBalasoreCoordinatesAndHelplines() {
        val body = buildOfflineEmergencySmsBody(lat = 21.4942, lng = 86.9336)
        assertTrue(body.contains("BALESHWAR 360 SOS"))
        assertTrue(body.contains("21.4942,86.9336"))
        assertTrue(body.contains("1077"))
        assertTrue(body.contains("112"))
    }
}
