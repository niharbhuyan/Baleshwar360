package com.example

import com.example.data.sync.EnglishHindiCalendarAutoUpdateEngine
import com.example.data.sync.EnglishHolidayKind
import com.example.data.sync.HindiEventKind
import com.example.data.sync.HindiPanchangEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnglishHindiCalendarEngineTest {

    @Test
    fun devanagariNumerals_convertsDigitsAccurately() {
        assertEquals("२०८३", EnglishHindiCalendarAutoUpdateEngine.toHindiDigits(2083))
        assertEquals("०९", EnglishHindiCalendarAutoUpdateEngine.toHindiDigits("09"))
    }

    @Test
    fun englishCalendar_computesHolidaysIsoWeeksAndLeapYear() {
        val jan26 = EnglishHindiCalendarAutoUpdateEngine.computeEnglishDayForDate(2026, 1, 26)
        assertEquals("2026-01-26", jan26.isoDate)
        assertEquals("January", jan26.monthName)
        assertEquals(26, jan26.dayOfYear)
        assertEquals(339, jan26.daysRemainingInYear)
        assertFalse(jan26.isLeapYear)
        assertTrue(jan26.isPublicHoliday)
        assertTrue(jan26.events.any { it.title.contains("Republic Day") && it.kind == EnglishHolidayKind.NATIONAL_PUBLIC })

        val feb2024 = EnglishHindiCalendarAutoUpdateEngine.buildEnglishMonthCalendar(2024, 2)
        assertEquals(29, feb2024.days.size)
        assertTrue(feb2024.days.first().isLeapYear)

        val aug15 = EnglishHindiCalendarAutoUpdateEngine.computeEnglishDayForDate(2026, 8, 15)
        assertTrue(aug15.events.any { it.title.contains("Independence Day") })
    }

    @Test
    fun englishCalendar_parsesLiveNagerDateHolidayJson() {
        val sampleJson = """
            [
              {"date": "2026-01-26", "localName": "गणतंत्र दिवस", "name": "Republic Day", "global": true},
              {"date": "2026-04-01", "localName": "Utkala Dibasa", "name": "Odisha Day", "global": false}
            ]
        """.trimIndent()
        val parsed = EnglishHindiCalendarAutoUpdateEngine.parseNagerPublicHolidaysJson(sampleJson)
        assertEquals(2, parsed.size)
        assertEquals(EnglishHolidayKind.NATIONAL_PUBLIC, parsed["2026-01-26"]?.first()?.kind)
        assertEquals(EnglishHolidayKind.BANK_STATE, parsed["2026-04-01"]?.first()?.kind)
    }

    @Test
    fun hindiPanchang_computesVikramSamvatAndBothEditionsCleanly() {
        val purnimanta = EnglishHindiCalendarAutoUpdateEngine.computeHindiPanchangForDate(
            year = 2026,
            month = 10,
            day = 20,
            edition = HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
        )
        val amanta = EnglishHindiCalendarAutoUpdateEngine.computeHindiPanchangForDate(
            year = 2026,
            month = 10,
            day = 20,
            edition = HindiPanchangEdition.DRIK_HINDI_AMANTA
        )

        assertEquals(2083, purnimanta.vikramSamvat)
        assertEquals(2083, amanta.vikramSamvat)
        assertTrue(purnimanta.hindiMaasHi.isNotBlank())
        assertTrue(purnimanta.tithiHi.isNotBlank())
        assertTrue(purnimanta.nakshatraHi.isNotBlank())
        assertTrue(purnimanta.brahmaMuhurta.contains("AM"))
        assertTrue(purnimanta.rahuKaal.contains("–"))

        // Verify monthly Hindi calendar detects major Hindu festivals & Ekadashi/Pradosh vrats
        val janMonth = EnglishHindiCalendarAutoUpdateEngine.buildHindiMonthCalendar(2026, 1)
        assertEquals(31, janMonth.days.size)
        assertTrue(janMonth.days.any { d -> d.events.any { it.titleEn.contains("Makar Sankranti") } })
        assertTrue(janMonth.days.any { d -> d.events.any { it.kind == HindiEventKind.VRAT_EKADASHI } })
    }
}
