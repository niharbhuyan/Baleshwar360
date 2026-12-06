package com.example

import com.example.data.sync.OdiaCalendarPanjikaAutoUpdateEngine
import com.example.data.sync.OdiaEventKind
import com.example.data.sync.OdiaPanjikaEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OdiaCalendarPanjikaEngineTest {

    @Test
    fun toOdiaDigits_convertsAllArabicNumeralsAccurately() {
        assertEquals("୧୪୩୩", OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(1433))
        assertEquals("୨୦୨୬-୧୨-୦୬", OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits("2026-12-06"))
    }

    @Test
    fun computePanjikaForDate_computesCompleteFiveLimbPanchangaAcrossAllFourEditions() {
        val editions = OdiaPanjikaEdition.entries
        assertEquals(4, editions.size)

        val kohinoor = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(2026, 12, 6, OdiaPanjikaEdition.KOHINOOR)
        val biraja = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(2026, 12, 6, OdiaPanjikaEdition.BIRAJA)
        val radharaman = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(2026, 12, 6, OdiaPanjikaEdition.RADHARAMAN)
        val samanta = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(2026, 12, 6, OdiaPanjikaEdition.SAMANTA_CHANDRASEKHAR)

        assertEquals("2026-12-06", kohinoor.isoDate)
        assertEquals("Sunday", kohinoor.weekdayEn)
        assertEquals("ରବିବାର", kohinoor.weekdayOr)
        assertEquals(1434, kohinoor.odiaSalYear)
        assertTrue(kohinoor.tithiNumber in 1..30)
        assertTrue(kohinoor.tithiProgressPercent in 1..99)
        assertTrue(kohinoor.nakshatraNameOr.isNotBlank())
        assertTrue(kohinoor.yogaNameOr.isNotBlank())
        assertTrue(kohinoor.karanaNameOr.isNotBlank())
        assertTrue(kohinoor.amritaBela.contains("–"))
        assertTrue(kohinoor.rahuKala.contains("–"))

        assertNotEquals(biraja.sunriseTime, radharaman.sunriseTime)
        assertEquals(OdiaPanjikaEdition.SAMANTA_CHANDRASEKHAR, samanta.edition)
    }

    @Test
    fun buildMonthCalendar_generatesFullMonthGridAndDetectsSignatureOdishaFestivals() {
        val april2026 = OdiaCalendarPanjikaAutoUpdateEngine.buildMonthCalendar(2026, 4, OdiaPanjikaEdition.KOHINOOR)
        assertEquals(30, april2026.days.size)
        assertEquals("April", april2026.gregorianMonthNameEn)
        assertTrue(april2026.leadingBlankCells in 0..6)

        val april1 = april2026.days[0]
        assertTrue(april1.events.any { it.titleEn.contains("Utkala Dibasa") })

        assertTrue(
            april2026.days.any { d ->
                d.isSankranti && d.events.any { it.titleEn.contains("Pana Sankranti") }
            }
        )

        val dec2026 = OdiaCalendarPanjikaAutoUpdateEngine.buildMonthCalendar(2026, 12, OdiaPanjikaEdition.BIRAJA)
        assertEquals(31, dec2026.days.size)
        assertTrue(dec2026.days.any { d -> d.events.any { it.titleEn.contains("Manabasa Gurubara") } })
        assertTrue(dec2026.days.any { d -> d.isSankranti && d.events.any { it.titleEn.contains("Dhanu Sankranti") } })
        assertTrue(dec2026.days.any { d -> d.isEkadashi && d.events.any { it.kind == OdiaEventKind.EKADASHI } })
        assertTrue(dec2026.days.any { d -> d.isPurnima })
        assertTrue(dec2026.days.any { d -> d.isAmavasya })
    }

    @Test
    fun parseOpenMeteoSolarEphemeris_parsesLiveBalasoreSunriseSunsetTimes() {
        val sampleJson = """
            {
              "daily": {
                "time": ["2026-12-06", "2026-12-07"],
                "sunrise": ["2026-12-06T06:08", "2026-12-07T06:09"],
                "sunset": ["2026-12-06T17:04", "2026-12-07T17:04"]
              }
            }
        """.trimIndent()

        val parsed = OdiaCalendarPanjikaAutoUpdateEngine.parseOpenMeteoSolarEphemeris(sampleJson)
        assertEquals(2, parsed.size)
        assertEquals(368 to 1024, parsed["2026-12-06"])
        assertEquals("06:08 AM", OdiaCalendarPanjikaAutoUpdateEngine.formatMinutesAs12Hour(368))
        assertEquals("05:04 PM", OdiaCalendarPanjikaAutoUpdateEngine.formatMinutesAs12Hour(1024))
        assertFalse(OdiaCalendarPanjikaAutoUpdateEngine.parseOpenMeteoSolarEphemeris("").isNotEmpty())
    }
}
