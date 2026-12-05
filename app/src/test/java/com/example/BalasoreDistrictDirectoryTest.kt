package com.example

import com.example.data.repository.BalasoreDistrictDirectoryRepository
import com.example.data.repository.DirectoryEntityCategory
import com.example.data.repository.HealthcareRepository
import com.example.ui.features.civic.BALASORE_CAMPUSES
import com.example.ui.viewmodel.BalasoreViewModel
import com.example.ui.viewmodel.UniqueFeatureSheetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreDistrictDirectoryTest {

    @Test
    fun directoryContainsAllRequestedCategoriesWithCompleteVerifiedDetails() {
        val all = BalasoreDistrictDirectoryRepository.getAllEntries()
        val counts = BalasoreDistrictDirectoryRepository.getCategoryCounts()

        assertEquals("All entry IDs must be unique", all.size, all.map { it.id }.toSet().size)
        assertTrue("Expected at least 80 verified district entries, got ${all.size}", all.size >= 80)

        DirectoryEntityCategory.entries.forEach { category ->
            val catCount = counts[category] ?: 0
            assertTrue("Expected at least 5 entries for $category, got $catCount", catCount >= 5)
        }

        all.forEach { entry ->
            assertTrue("Blank name for ${entry.id}", entry.name.isNotBlank())
            assertTrue("Blank Odia name for ${entry.id}", entry.odiaName.isNotBlank())
            assertTrue("Blank subType for ${entry.id}", entry.subType.isNotBlank())
            assertTrue("Blank block/area for ${entry.id}", entry.blockOrArea.isNotBlank())
            assertTrue("Blank address for ${entry.id}", entry.address.isNotBlank())
            assertTrue("Blank pinCode for ${entry.id}", entry.pinCode.isNotBlank())
            assertTrue("Blank timings for ${entry.id}", entry.timingsOrHours.isNotBlank())
            assertTrue("Blank affiliation for ${entry.id}", entry.affiliationOrAuthority.isNotBlank())
            assertTrue("Blank highlights for ${entry.id}", entry.highlights.isNotBlank())
            assertTrue("Missing services/programs for ${entry.id}", entry.programsOrServices.isNotEmpty())
            assertTrue(
                "Latitude out of Balasore bounds for ${entry.id}: ${entry.latitude}",
                entry.latitude in 21.15..22.10
            )
            assertTrue(
                "Longitude out of Balasore bounds for ${entry.id}: ${entry.longitude}",
                entry.longitude in 86.45..87.60
            )
        }
    }

    @Test
    fun directorySearchAndFilterFindsExpectedInstitutionsAcrossAllDomains() {
        val schools = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.SCHOOLS, "Zilla")
        assertTrue(schools.any { it.id == "sch_zilla_school" })

        val univ = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.COLLEGES_UNIVERSITIES, "Fakir Mohan")
        assertTrue(univ.any { it.id == "univ_fm_university" })

        val eng = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.ENGINEERING, "Polytechnic")
        assertTrue(eng.any { it.id == "eng_govt_polytechnic" })

        val med = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.MEDICAL_COLLEGES, "Pharmacy")
        assertTrue(med.size >= 2)

        val awc = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.ANGANWADI, "Bhograi")
        assertTrue(awc.any { it.id == "awc_bhograi" })

        val temples = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.TEMPLES, "Khirachora")
        assertTrue(temples.isNotEmpty())

        val allopathic = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.PHARMACY_MEDICINES, "Jan Aushadhi")
        assertTrue("Expected Jan Aushadhi pharmacies", allopathic.size >= 2)
        val homeo = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.PHARMACY_MEDICINES, "Homeo")
        assertTrue("Expected Homeopathy stores", homeo.size >= 3)
        val ayurvedic = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.PHARMACY_MEDICINES, "Ayurvedic")
        assertTrue("Expected Ayurvedic & Patanjali stores", ayurvedic.size >= 3)

        val kirana = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.SHOPPING_GROCERIES_ELECTRONICS, "Kirana")
        assertTrue("Expected Kirana & daily markets", kirana.size >= 2)
        val electronics = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.SHOPPING_GROCERIES_ELECTRONICS, "Reliance Digital")
        assertTrue("Expected Reliance Digital electronics showroom", electronics.isNotEmpty())
        val malls = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.SHOPPING_GROCERIES_ELECTRONICS, "Vishal")
        assertTrue("Expected Vishal Mega Mart", malls.isNotEmpty())

        val collectorate = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.GOVT_OFFICES, "Suryawanshi")
        assertTrue("Expected Collector & DM entry", collectorate.isNotEmpty())
        val rtoTpnodl = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.GOVT_OFFICES, "TPNODL")
        assertTrue("Expected TPNODL office", rtoTpnodl.isNotEmpty())

        val streetFood = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.RESTAURANTS_STREET_FOOD, "Street Food")
        assertTrue("Expected street food plazas", streetFood.isNotEmpty())
        val sweets = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.RESTAURANTS_STREET_FOOD, "Chhena Gaja")
        assertTrue("Expected famous Chhena Gaja sweet counters", sweets.isNotEmpty())

        val hotelsTown = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.HOTELS_LODGES_RESORTS, "NOCCi")
        assertTrue("Expected NOCCi Residency business hotel", hotelsTown.isNotEmpty())
        val resortsChandipur = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.HOTELS_LODGES_RESORTS, "Panthanivas")
        assertTrue("Expected OTDC Panthanivas resorts", resortsChandipur.size >= 2)
        val natureCamp = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.HOTELS_LODGES_RESORTS, "Kuldiha")
        assertTrue("Expected Kuldiha Forest Nature Camp", natureCamp.isNotEmpty())
        val lodges = BalasoreDistrictDirectoryRepository.filterEntries(DirectoryEntityCategory.HOTELS_LODGES_RESORTS, "Guest House")
        assertTrue("Expected district guest houses and lodges", lodges.size >= 3)
    }

    @Test
    fun healthcareRepositoryAndHigherEducationHubReflectExpandedData() {
        assertTrue("Expected >= 7 hospitals", HealthcareRepository.privateHospitalsList.size >= 7)
        assertTrue("Expected >= 6 polyclinics", HealthcareRepository.polyclinicsList.size >= 6)
        assertTrue("Expected >= 7 pathology labs", HealthcareRepository.pathologyLabsList.size >= 7)
        assertTrue("Expected expanded higher education campuses (>= 25)", BALASORE_CAMPUSES.size >= 25)
    }

    @Test
    fun viewModel_openDistrictDirectorySetsAndClearsCategory() {
        val viewModel = BalasoreViewModel()
        viewModel.openDistrictDirectory(DirectoryEntityCategory.ANGANWADI)

        assertEquals(UniqueFeatureSheetType.BALASORE_INSTITUTION_DIRECTORY, viewModel.uiState.value.activeFeatureSheet)
        assertEquals(DirectoryEntityCategory.ANGANWADI, viewModel.uiState.value.initialDirectoryCategory)

        viewModel.closeFeatureSheet()
        assertNull(viewModel.uiState.value.activeFeatureSheet)
        assertNull(viewModel.uiState.value.initialDirectoryCategory)

        viewModel.openDistrictDirectory(null)
        assertNotNull(viewModel.uiState.value.activeFeatureSheet)
        assertNull(viewModel.uiState.value.initialDirectoryCategory)
    }
}
