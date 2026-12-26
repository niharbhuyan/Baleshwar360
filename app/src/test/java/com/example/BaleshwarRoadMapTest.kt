package com.example

import com.example.data.maps.BaleshwarRoadCategory
import com.example.data.maps.BaleshwarRoadMapDataSource
import com.example.data.maps.BaleshwarRoadMapHelper
import com.example.data.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BaleshwarRoadMapTest {

    @Test
    fun roadMapDataSource_hasValidCorridorsAndJunctions() {
        val corridors = BaleshwarRoadMapDataSource.ROAD_CORRIDORS
        val junctions = BaleshwarRoadMapDataSource.ROAD_JUNCTIONS

        assertEquals(12, corridors.size)
        assertEquals(14, junctions.size)

        corridors.forEach { road ->
            assertTrue("Corridor ${road.id} must have at least 2 points", road.polylinePoints.size >= 2)
            assertTrue("Corridor ${road.id} must have positive length", road.lengthKm > 0.0)
            assertTrue("Corridor ${road.id} must have Odia & English names", road.nameEn.isNotBlank() && road.nameOd.isNotBlank())
        }

        junctions.forEach { jnc ->
            assertTrue("Junction ${jnc.id} must have non-empty corridors", jnc.corridors.isNotEmpty())
            assertTrue("Junction ${jnc.id} latitude out of Odisha range", jnc.latitude in 20.5..22.5)
            assertTrue("Junction ${jnc.id} longitude out of Odisha range", jnc.longitude in 86.0..88.0)
        }
    }

    @Test
    fun filterCorridors_byCategoryAndQuery_worksCorrectly() {
        val nationalHighways = BaleshwarRoadMapHelper.filterCorridors(BaleshwarRoadCategory.NATIONAL_HIGHWAY)
        assertEquals(2, nationalHighways.size)
        assertTrue(nationalHighways.any { it.code == "NH-16" })
        assertTrue(nationalHighways.any { it.code == "NH-18" })

        val chandipurMatches = BaleshwarRoadMapHelper.filterCorridors(BaleshwarRoadCategory.ALL, "Chandipur")
        assertTrue(chandipurMatches.isNotEmpty())
        assertTrue(chandipurMatches.any { it.code == "MDR-CHD" })

        val odiaQueryMatches = BaleshwarRoadMapHelper.filterCorridors(BaleshwarRoadCategory.ALL, "ଜଳେଶ୍ୱର")
        assertTrue(odiaQueryMatches.isNotEmpty())
    }

    @Test
    fun filterJunctions_byCategoryAndQuery_worksCorrectly() {
        val remunaMatches = BaleshwarRoadMapHelper.filterJunctions(BaleshwarRoadCategory.ALL, "Remuna")
        assertTrue(remunaMatches.any { it.id == "jnc_remuna_golei" })

        val shJunctions = BaleshwarRoadMapHelper.filterJunctions(BaleshwarRoadCategory.STATE_HIGHWAY, "")
        assertTrue(shJunctions.isNotEmpty())
        assertTrue(shJunctions.any { it.id == "jnc_nilagiri_golei" || it.id == "jnc_chandaneswar" })
    }

    @Test
    fun computeNetworkStats_totalsMatchCorridorSumAndStatusCounts() {
        val stats = BaleshwarRoadMapHelper.computeNetworkStats()
        assertEquals(BaleshwarRoadMapDataSource.ROAD_CORRIDORS.size, stats.corridorCount)
        assertEquals(BaleshwarRoadMapDataSource.ROAD_JUNCTIONS.size, stats.junctionCount)
        assertEquals(stats.corridorCount, stats.clearCount + stats.cautionCount)
        assertTrue("Expected >300 km mapped roads", stats.totalMappedKm > 300.0)
    }

    @Test
    fun estimateRouteBetweenJunctions_calculatesDistanceTollAndMultiModeEta() {
        val soro = BaleshwarRoadMapDataSource.ROAD_JUNCTIONS.first { it.id == "jnc_soro_nh" }
        val remuna = BaleshwarRoadMapDataSource.ROAD_JUNCTIONS.first { it.id == "jnc_remuna_golei" }

        val estimate = BaleshwarRoadMapHelper.estimateRouteBetweenJunctions(soro, remuna)
        assertEquals("NH-16", estimate.recommendedCorridor)
        assertTrue(estimate.straightLineKm > 25.0)
        assertTrue(estimate.roadDistanceKm > estimate.straightLineKm)
        assertTrue(estimate.carMins in 15..90)
        assertTrue(estimate.bikeMins >= estimate.carMins)
        assertTrue(estimate.busMins >= estimate.bikeMins)
        assertTrue(estimate.bridgeOrTollNote.contains("Sergarh", ignoreCase = true))
    }

    @Test
    fun estimateRouteBetweenJunctions_sameOriginAndDestination_returnsZeroEstimate() {
        val stationSq = BaleshwarRoadMapDataSource.ROAD_JUNCTIONS.first { it.id == "jnc_station_sq" }
        val estimate = BaleshwarRoadMapHelper.estimateRouteBetweenJunctions(stationSq, stationSq)

        assertEquals(0.0, estimate.straightLineKm, 0.0001)
        assertEquals(0.0, estimate.roadDistanceKm, 0.0001)
        assertEquals(0, estimate.carMins)
        assertEquals(0, estimate.bikeMins)
        assertEquals(0, estimate.busMins)
        assertTrue(stationSq.localizedName(AppLanguage.ODIA).isNotBlank())
    }

    @Test
    fun haversineKm_identicalCoordinatesIsZero_andDistinctPointsPositive() {
        val zero = BaleshwarRoadMapHelper.haversineKm(21.4934, 86.9325, 21.4934, 86.9325)
        assertEquals(0.0, zero, 0.0001)

        val dist = BaleshwarRoadMapHelper.haversineKm(21.4934, 86.9325, 21.4712, 87.0480)
        assertTrue("Station Sq to Balaramgadi should be ~12 km straight line", dist in 10.0..15.0)
    }
}
