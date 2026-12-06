package com.example

import com.example.data.model.CitizenPlusTab
import com.example.data.sync.BalasoreCitizenPlusAutoUpdateEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreCitizenPlusHubTest {

    @Test
    fun allSevenCitizenPlusTabsAreDefined() {
        assertEquals(7, CitizenPlusTab.entries.size)
        val keys = CitizenPlusTab.entries.map { it.key }.toSet()
        assertEquals(setOf("rivers", "opd", "buses", "schemes", "krishi", "edu", "community"), keys)
    }

    @Test
    fun riverFloodGaugesEscalateFromSafeToDangerUnderHeavyBasinRain() {
        val dry = BalasoreCitizenPlusAutoUpdateEngine.buildLiveRiverFloodGauges(2.0, "Test")
        assertEquals(3, dry.size)
        assertTrue(dry.all { it.alertStatus == "SAFE" })
        assertTrue(dry.any { it.riverNameEn.contains("Budhabalanga") })
        assertTrue(dry.any { it.riverNameEn.contains("Subarnarekha") })
        assertTrue(dry.any { it.riverNameEn.contains("Jalaka") })

        val extremeRain = BalasoreCitizenPlusAutoUpdateEngine.buildLiveRiverFloodGauges(140.0, "Test")
        assertTrue(extremeRain.all { it.trend == "RISING" })
        assertTrue(extremeRain.any { it.alertStatus == "DANGER" })
    }

    @Test
    fun opdRosterIncludesAlwaysOpenEmergencyCasualty() {
        val clinics = BalasoreCitizenPlusAutoUpdateEngine.buildLiveOpdRoster(1_760_000_000_000L)
        assertTrue(clinics.size >= 6)
        assertTrue(clinics.any { it.id == "opd_casualty" && it.isOpenNow })
    }

    @Test
    fun interCityBusTimetableCoversCoreBalasoreCorridorsWithLiveStatus() {
        val trips = BalasoreCitizenPlusAutoUpdateEngine.buildLiveBusTimetable(1_760_000_000_000L)
        assertTrue(trips.size >= 8)
        val cities = trips.map { it.destinationCity }.toSet()
        assertTrue(cities.contains("Bhubaneswar"))
        assertTrue(cities.contains("Kolkata"))
        assertTrue(cities.contains("Baripada"))
        assertTrue(cities.contains("Bhadrak"))
        assertTrue(cities.contains("Jaleswar"))
        assertTrue(trips.all { it.liveStatusLabel.isNotBlank() && it.fareInr > 0 })
    }

    @Test
    fun krishiAdvisoriesAdaptToHeavyBasinRainfall() {
        val rainy = BalasoreCitizenPlusAutoUpdateEngine.buildSeasonalKrishiAdvisories(32.0, 1_760_000_000_000L)
        assertEquals(3, rainy.size)
        assertTrue(rainy.any { it.advisoryText.contains("drainage", ignoreCase = true) })
        assertTrue(rainy.any { it.cropNameEn.contains("Betel Vine") })
    }
}
