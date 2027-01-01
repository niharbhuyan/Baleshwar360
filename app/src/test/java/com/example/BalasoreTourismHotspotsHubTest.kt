package com.example

import com.example.data.maps.BalasoreTourismCategory
import com.example.data.maps.BalasoreTourismHotspotsDataSource
import com.example.data.maps.BalasoreTourismHotspotsHelper
import com.example.data.maps.BalasoreTourismSortOrder
import com.example.data.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreTourismHotspotsHubTest {

    @Test
    fun loadAllUnifiedSpots_containsAttractionsHistoricalSitesAndRestaurantsWithValidCoords() {
        val spots = BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots()
        val stats = BalasoreTourismHotspotsHelper.computeStats(spots)

        assertTrue("Expected rich catalog of >= 45 spots", spots.size >= 45)
        assertEquals(spots.size, stats.totalSpots)
        assertEquals(
            stats.totalSpots,
            stats.attractionsCount + stats.historicalCount + stats.restaurantsCount
        )
        assertTrue("Expected >= 20 local attractions", stats.attractionsCount >= 20)
        assertTrue("Expected >= 10 historical sites", stats.historicalCount >= 10)
        assertTrue("Expected >= 10 restaurants", stats.restaurantsCount >= 10)

        spots.forEach { spot ->
            assertTrue("Spot ${spot.id} must have English name", spot.nameEn.isNotBlank())
            assertTrue("Spot ${spot.id} must have Odia label", spot.localizedName(AppLanguage.ODIA).isNotBlank())
            assertTrue("Spot ${spot.id} latitude out of Odisha bounds", spot.latitude in 20.5..22.5)
            assertTrue("Spot ${spot.id} longitude out of Odisha bounds", spot.longitude in 86.0..88.0)
            assertTrue("Spot ${spot.id} rating out of range", spot.rating in 1.0..5.0)
        }
    }

    @Test
    fun filterAndSort_filtersByCategoryAndBilingualQuery() {
        val all = BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots()

        val historical = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.HISTORICAL
        )
        assertTrue(historical.any { it.id == "hist_bagha_jatin_chaskhand" })
        assertTrue(historical.any { it.id == "hist_inchudi_salt_satyagraha" })
        assertTrue(historical.any { it.id == "raibania_historic_fort" })

        val restaurants = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.RESTAURANT,
            query = "Dalchini"
        )
        assertEquals(1, restaurants.size)
        assertEquals("food_dalchini_finedine", restaurants.first().id)

        val odiaMatches = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.ALL,
            query = "ଚାନ୍ଦିପୁର"
        )
        assertTrue(odiaMatches.any { it.id == "chandipur_beach" })
    }

    @Test
    fun filterAndSort_respectsSavedFavoritesAndSortOrders() {
        val all = BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots()
        val savedIds = setOf("chandipur_beach", "hist_bagha_jatin_chaskhand", "food_nana_restaurant")

        val saved = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.SAVED,
            favoriteIds = savedIds
        )
        assertEquals(3, saved.size)

        val byDistance = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.ALL,
            sortOrder = BalasoreTourismSortOrder.DISTANCE
        )
        assertTrue(byDistance.first().distanceKmFromTown <= byDistance.last().distanceKmFromTown)

        val byRating = BalasoreTourismHotspotsHelper.filterAndSort(
            spots = all,
            category = BalasoreTourismCategory.ALL,
            sortOrder = BalasoreTourismSortOrder.RATING
        )
        assertTrue(byRating.first().rating >= byRating.last().rating)
    }

    @Test
    fun haversineKm_townToChandipurIsRealistic() {
        val km = BalasoreTourismHotspotsDataSource.haversineKm(21.4934, 86.9325, 21.4442, 87.0147)
        assertTrue("Expected ~10 km straight-line distance from town to Chandipur", km in 8.0..13.0)
    }
}
