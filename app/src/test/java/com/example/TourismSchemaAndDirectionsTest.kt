package com.example

import com.example.data.model.BalasoreMappingDirectionsHelper
import com.example.data.model.Hotspot
import com.example.data.model.TourismCategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TourismSchemaAndDirectionsTest {

    @Test
    fun testCategoryTaxonomyResolution() {
        assertEquals(TourismCategoryType.BEACH, TourismCategoryType.fromRawCategory("Beaches"))
        assertEquals(TourismCategoryType.TEMPLE, TourismCategoryType.fromRawCategory("Temple"))
        assertEquals(TourismCategoryType.WILDLIFE, TourismCategoryType.fromRawCategory("Eco-Tourism Sanctuary"))
        assertEquals(TourismCategoryType.PICNIC_SPOT, TourismCategoryType.fromRawCategory("Picnic Spot"))
        assertEquals(TourismCategoryType.HERITAGE, TourismCategoryType.fromRawCategory("Historical Fort"))
    }

    @Test
    fun testHaversineDistanceAndDirectionsPayload() {
        val distanceKm = BalasoreMappingDirectionsHelper.haversineKm(
            lat1 = BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
            lon1 = BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG,
            lat2 = 21.4416,
            lon2 = 87.0149
        )
        assertTrue("Chandipur distance from Balasore station should be between 8 and 18 km", distanceKm in 8.0..18.0)

        val etaMinutes = BalasoreMappingDirectionsHelper.estimateRoadMinutes(distanceKm)
        assertTrue("Estimated road ETA should be realistic (>= 10 min)", etaMinutes >= 10)

        val payload = BalasoreMappingDirectionsHelper.buildDirectionsPayload(
            name = "Chandipur Beach",
            destinationLat = 21.4416,
            destinationLng = 87.0149
        )
        assertTrue(payload.googleMapsDirectionsUrl.contains("https://www.google.com/maps/dir/?api=1"))
        assertTrue(payload.googleMapsDirectionsUrl.contains("destination=21.4416,87.0149"))
        assertEquals("google.navigation:q=21.4416,87.0149&mode=d", payload.nativeNavigationUri)
        assertTrue(payload.geoFallbackUri.startsWith("geo:21.4416,87.0149"))
    }

    @Test
    fun testHotspotToUnifiedTourismSchemaMapping() {
        val sample = Hotspot(
            id = "chandipur_beach",
            name = "Chandipur Beach",
            odiaName = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି",
            category = "Beach",
            description = "Unique vanishing sea receding up to 5 km during low tide.",
            location = "Chandipur, Balasore",
            rating = 4.8,
            timing = "24 Hours",
            distanceKm = 16.0,
            latitude = 21.4416,
            longitude = 87.0149
        )
        val schema = BalasoreMappingDirectionsHelper.fromHotspot(sample)
        assertEquals("chandipur_beach", schema.spotId)
        assertEquals(TourismCategoryType.BEACH, schema.category)
        assertEquals("21.4416°N, 87.0149°E", schema.pin.formattedLatLng())
        assertEquals(16.0, schema.distanceFromBlsCenterKm, 0.01)
        assertTrue(schema.isFeatured)
    }
}
