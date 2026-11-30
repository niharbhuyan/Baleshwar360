package com.example

import com.example.data.repository.BalasoreRepository
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.features.map.TourismPinCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM JUnit 4 verification ensuring all Balasore District Temples, Beaches,
 * Picnic Spots, Wildlife, and Heritage entries are complete, unique, geocoded
 * within Balasore district bounds, and properly classified for map pins & filters.
 */
class BalasoreCatalogCompletenessTest {

    @Test
    fun repositoryHotspotsContainAllTemplesBeachesAndPicnicSpotsWithCompleteDetails() {
        val hotspots = BalasoreRepository.hotspots

        assertEquals("Expected 35 curated Balasore hotspots", 35, hotspots.size)

        val uniqueIds = hotspots.map { it.id }.toSet()
        assertEquals("All hotspot IDs must be unique", hotspots.size, uniqueIds.size)

        val temples = hotspots.filter { it.category.equals("Temples", ignoreCase = true) }
        val beaches = hotspots.filter { it.category.equals("Beaches", ignoreCase = true) }
        val picnics = hotspots.filter { it.category.equals("Picnic Spots", ignoreCase = true) }
        val wildlife = hotspots.filter { it.category.equals("Eco-Tourism", ignoreCase = true) }
        val heritage = hotspots.filter { it.category.equals("Heritage", ignoreCase = true) }

        assertEquals("Expected 14 Balasore temples", 14, temples.size)
        assertEquals("Expected 9 Balasore beaches", 9, beaches.size)
        assertEquals("Expected 8 Balasore picnic spots", 8, picnics.size)
        assertEquals("Expected 1 wildlife sanctuary", 1, wildlife.size)
        assertEquals("Expected 3 heritage sites", 3, heritage.size)

        hotspots.forEach { spot ->
            assertTrue("Blank name for ${spot.id}", spot.name.isNotBlank())
            assertTrue("Blank Odia name for ${spot.id}", spot.odiaName.isNotBlank())
            assertTrue("Blank description for ${spot.id}", spot.description.isNotBlank())
            assertTrue("Blank detailed description for ${spot.id}", spot.effectiveDetailedDescription.length >= 40)
            assertTrue("Blank operating hours for ${spot.id}", spot.effectiveOperatingHours.isNotBlank())
            assertTrue("Blank location for ${spot.id}", spot.location.isNotBlank())
            assertTrue("Invalid distance for ${spot.id}", spot.distanceKm >= 0.0)
            assertTrue(
                "Latitude out of Balasore district range for ${spot.id}: ${spot.latitude}",
                spot.latitude in 21.15..22.10
            )
            assertTrue(
                "Longitude out of Balasore district range for ${spot.id}: ${spot.longitude}",
                spot.longitude in 86.45..87.60
            )
        }
    }

    @Test
    fun mapTouristLocationsMatchAllCategoriesAndPreserveLegacyGalleryIds() {
        val locations = BALASORE_TOURIST_LOCATIONS

        assertEquals("Expected 35 map tourist locations", 35, locations.size)
        assertEquals(
            "All tourist location IDs must be unique",
            locations.size,
            locations.map { it.id }.toSet().size
        )

        assertEquals(14, locations.count { it.categoryGroup == "TEMPLE" })
        assertEquals(9, locations.count { it.categoryGroup == "BEACH" })
        assertEquals(8, locations.count { it.categoryGroup == "PICNIC" })
        assertEquals(1, locations.count { it.categoryGroup == "NATURE" })
        assertEquals(3, locations.count { it.categoryGroup == "LANDMARK" })

        val requiredGalleryIds = listOf(
            "chandipur_beach",
            "khirachora_gopinath",
            "emami_jagannath",
            "panchalingeswar_temple",
            "talasari_beach",
            "kuldiha_wildlife",
            "fakir_mohan_smruti",
            "bhusandeshwar_temple"
        )
        val presentIds = locations.map { it.id }.toSet()
        requiredGalleryIds.forEach { requiredId ->
            assertTrue("Missing required gallery ID: $requiredId", requiredId in presentIds)
        }

        locations.forEach { loc ->
            assertTrue("Blank English name for ${loc.id}", loc.nameEn.isNotBlank())
            assertTrue("Blank Odia name for ${loc.id}", loc.nameOr.isNotBlank())
            assertTrue("Blank transit stop for ${loc.id}", loc.nearestTransitStop.isNotBlank())
            assertTrue("Empty transit routes for ${loc.id}", loc.transitRoutes.isNotEmpty())
            assertTrue("Blank transit fare for ${loc.id}", loc.estimatedTransitFare.isNotBlank())
            assertTrue("Blank timings for ${loc.id}", loc.timings.isNotBlank())
            assertTrue(
                "Latitude out of Balasore bounds for ${loc.id}: ${loc.latitude}",
                loc.latitude in 21.15..22.10
            )
            assertTrue(
                "Longitude out of Balasore bounds for ${loc.id}: ${loc.longitude}",
                loc.longitude in 86.45..87.60
            )
        }
    }

    @Test
    fun tourismPinCategoryResolvesAllTemplesBeachesAndPicnicSpotsCorrectly() {
        val hotspots = BalasoreRepository.hotspots

        hotspots.filter { it.category == "Temples" }.forEach { temple ->
            assertEquals(
                "Temple ${temple.id} should resolve to TEMPLE pin",
                TourismPinCategory.TEMPLE,
                TourismPinCategory.resolve(temple.category, temple.name)
            )
        }
        hotspots.filter { it.category == "Beaches" }.forEach { beach ->
            assertEquals(
                "Beach ${beach.id} should resolve to BEACH pin",
                TourismPinCategory.BEACH,
                TourismPinCategory.resolve(beach.category, beach.name)
            )
        }
        hotspots.filter { it.category == "Picnic Spots" }.forEach { picnic ->
            assertEquals(
                "Picnic spot ${picnic.id} should resolve to PICNIC pin",
                TourismPinCategory.PICNIC,
                TourismPinCategory.resolve(picnic.category, picnic.name)
            )
        }
    }
}
