package com.example

import com.example.data.maps.BaleshwarDistrictMapDataSource
import com.example.data.maps.BaleshwarGeoBounds
import com.example.data.maps.BaleshwarMapLayerFilter
import com.example.data.repository.DirectoryEntityCategory
import com.example.ui.viewmodel.BalasoreViewModel
import com.example.ui.viewmodel.UniqueFeatureSheetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaleshwarDistrictMapTest {

    @Test
    fun allBlocksAndMapLayersArePopulatedWithValidBaleshwarCoordinates() {
        val blocks = BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS
        assertTrue("Expected Full District + 12+ Baleshwar blocks", blocks.size >= 13)

        val expectedBlockNames = listOf(
            "Balasore Town", "Chandipur", "Remuna", "Nilagiri", "Soro",
            "Jaleswar", "Bhograi", "Basta", "Baliapal", "Bahanaga",
            "Khaira", "Simulia", "Oupada"
        )
        expectedBlockNames.forEach { blockKey ->
            assertTrue(
                "Missing block region for $blockKey",
                blocks.any { it.nameEn.contains(blockKey, ignoreCase = true) }
            )
        }

        val allPins = BaleshwarDistrictMapDataSource.allPins
        assertTrue("Expected at least 160 unified Baleshwar map pins, got ${allPins.size}", allPins.size >= 160)

        val uniqueIds = allPins.map { it.id }.toSet()
        assertEquals("Map pin IDs must be unique", allPins.size, uniqueIds.size)

        BaleshwarMapLayerFilter.entries
            .filter { it != BaleshwarMapLayerFilter.ALL }
            .forEach { layer ->
                val count = allPins.count { it.layer == layer }
                assertTrue("Expected at least 3 pins in layer ${layer.name}, got $count", count >= 3)
            }

        allPins.forEach { pin ->
            assertTrue("Blank pin nameEn for ${pin.id}", pin.nameEn.isNotBlank())
            assertTrue("Blank pin address for ${pin.id}", pin.address.isNotBlank())
            assertTrue(
                "Latitude out of Baleshwar district bounds for ${pin.id}: ${pin.latitude}",
                pin.latitude in 21.00..21.95
            )
            assertTrue(
                "Longitude out of Baleshwar district bounds for ${pin.id}: ${pin.longitude}",
                pin.longitude in 86.40..87.55
            )
        }
    }

    @Test
    fun filteringByLayerBlockAndQueryFindsExpectedInstitutionsAndHotspots() {
        val schoolsInTown = BaleshwarDistrictMapDataSource.filterPins(
            layer = BaleshwarMapLayerFilter.SCHOOLS,
            query = "Zilla"
        )
        assertTrue(schoolsInTown.any { it.nameEn.contains("Balasore Zilla School", ignoreCase = true) })

        val soroBlock = BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS.first { it.id == "blk_soro" }
        val soroPlaces = BaleshwarDistrictMapDataSource.filterPins(blockRegion = soroBlock)
        assertTrue("Expected Soro institutions/places", soroPlaces.isNotEmpty())
        assertTrue(soroPlaces.any { it.blockOrArea.contains("Soro", ignoreCase = true) })

        val nilagiriBlock = BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS.first { it.id == "blk_nilagiri" }
        val nilagiriTemples = BaleshwarDistrictMapDataSource.filterPins(
            layer = BaleshwarMapLayerFilter.TEMPLES,
            blockRegion = nilagiriBlock
        )
        assertTrue(nilagiriTemples.any { it.nameEn.contains("Panchalingeswar", ignoreCase = true) })

        val icdsPins = BaleshwarDistrictMapDataSource.filterPins(
            layer = BaleshwarMapLayerFilter.ANGANWADI,
            query = "ICDS"
        )
        assertTrue("Expected Anganwadi ICDS centers across blocks", icdsPins.size >= 8)

        val pharmPins = BaleshwarDistrictMapDataSource.filterPins(layer = BaleshwarMapLayerFilter.PHARMACY_MEDICINES)
        assertTrue("Expected pharmacy/homeo/ayurvedic map pins", pharmPins.size >= 12)

        val shopPins = BaleshwarDistrictMapDataSource.filterPins(layer = BaleshwarMapLayerFilter.SHOPPING_ELECTRONICS)
        assertTrue("Expected kirana/mall/electronics map pins", shopPins.size >= 12)

        val govtPins = BaleshwarDistrictMapDataSource.filterPins(layer = BaleshwarMapLayerFilter.GOVT_OFFICES)
        assertTrue("Expected govt office map pins", govtPins.size >= 12)

        val foodPins = BaleshwarDistrictMapDataSource.filterPins(layer = BaleshwarMapLayerFilter.RESTAURANTS_FOOD)
        assertTrue("Expected restaurant & street food map pins", foodPins.size >= 12)

        val hotelPins = BaleshwarDistrictMapDataSource.filterPins(layer = BaleshwarMapLayerFilter.HOTELS_RESORTS)
        assertTrue("Expected >= 20 hotel, lodge & resort map pins, got ${hotelPins.size}", hotelPins.size >= 20)
        assertTrue("Expected at least 180 total map pins", BaleshwarDistrictMapDataSource.allPins.size >= 180)
    }

    @Test
    fun resolveNearestPinsOrdersAscendingFromBalasoreStation() {
        val nearest = BaleshwarDistrictMapDataSource.resolveNearestPins(
            originLat = BaleshwarGeoBounds.CENTER_LAT,
            originLng = BaleshwarGeoBounds.CENTER_LNG,
            limit = 10
        )
        assertEquals(10, nearest.size)
        for (i in 0 until nearest.size - 1) {
            assertTrue(
                "Nearest pins should be sorted ascending by distance",
                nearest[i].second <= nearest[i + 1].second
            )
        }
    }

    @Test
    fun viewModelOpenBaleshwarMapSetsLayerAndPinStateAndClosesCleanly() {
        val vm = BalasoreViewModel()
        val engFilter = BaleshwarMapLayerFilter.fromDirectoryCategory(DirectoryEntityCategory.ENGINEERING)
        assertEquals(BaleshwarMapLayerFilter.ENGINEERING, engFilter)

        vm.openBaleshwarMap(layer = engFilter, pinId = "eng_bcet")
        val openState = vm.uiState.value
        assertEquals(UniqueFeatureSheetType.BALASORE_MAP_EXPLORER, openState.activeFeatureSheet)
        assertEquals(BaleshwarMapLayerFilter.ENGINEERING, openState.initialBaleshwarMapLayer)
        assertEquals("eng_bcet", openState.initialBaleshwarMapPinId)

        vm.closeFeatureSheet()
        val closedState = vm.uiState.value
        assertNull(closedState.activeFeatureSheet)
        assertEquals(BaleshwarMapLayerFilter.ALL, closedState.initialBaleshwarMapLayer)
        assertNull(closedState.initialBaleshwarMapPinId)
        assertNotNull(BaleshwarDistrictMapDataSource.getLayerCounts()[BaleshwarMapLayerFilter.ALL])
    }
}
