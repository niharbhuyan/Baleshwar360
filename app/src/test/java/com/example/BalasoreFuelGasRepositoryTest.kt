package com.example

import com.example.data.repository.BalasoreFuelGasRepository
import com.example.data.repository.FuelGasCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreFuelGasRepositoryTest {

    @Test
    fun allEntries_coverGasAgenciesPetrolPumpsCngEvAndEmergencyUtilities() {
        val counts = BalasoreFuelGasRepository.categoryCounts()
        assertTrue((counts[FuelGasCategory.GAS_AGENCY] ?: 0) >= 18)
        assertTrue((counts[FuelGasCategory.PETROL_PUMP] ?: 0) >= 22)
        assertTrue((counts[FuelGasCategory.CNG_STATION] ?: 0) >= 4)
        assertTrue((counts[FuelGasCategory.EV_CHARGING] ?: 0) >= 4)
        assertTrue((counts[FuelGasCategory.OXYGEN_ROADSIDE] ?: 0) >= 2)
        assertEquals(3, BalasoreFuelGasRepository.officialLpgHotlines.size)
        assertEquals("1906", BalasoreFuelGasRepository.LPG_LEAK_EMERGENCY_NUMBER)
    }

    @Test
    fun filterEntries_filtersByCategoryBlockQueryAnd24x7Flag() {
        val indaneAgencies = BalasoreFuelGasRepository.filterEntries(
            query = "Indane",
            category = FuelGasCategory.GAS_AGENCY
        )
        assertTrue(indaneAgencies.size >= 8)

        val soroEntries = BalasoreFuelGasRepository.filterEntries(
            blockOrZone = "Soro"
        )
        assertTrue(soroEntries.size >= 3)
        assertTrue(soroEntries.all { it.blockOrZone == "Soro" })

        val open24x7Pumps = BalasoreFuelGasRepository.filterEntries(
            category = FuelGasCategory.PETROL_PUMP,
            only24x7 = true
        )
        assertTrue(open24x7Pumps.size >= 8)
        assertTrue(open24x7Pumps.all { it.is24x7 })
    }
}
