package com.example

import com.example.data.service.Chandipur48HourTideEngine
import com.example.data.service.TidePeakType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Chandipur48HourTidalChartTest {

    @Test
    fun forecastSpans48HoursAtHalfHourResolutionWithValidBounds() {
        val forecast = Chandipur48HourTideEngine.compute48HourForecast(startEpochMs = 1_760_000_000_000L)
        assertEquals(97, forecast.points.size)
        assertEquals(0.0, forecast.points.first().hoursFromNow, 0.001)
        assertEquals(48.0, forecast.points.last().hoursFromNow, 0.001)
        assertTrue(forecast.points.all { it.tideHeightMeters in 0.1..5.0 })
        assertTrue(forecast.points.all { it.seaRecessionKm in 0.2..5.2 })
    }

    @Test
    fun forecastDetectsMultipleHighAndLowTidePeaksOver48Hours() {
        val forecast = Chandipur48HourTideEngine.compute48HourForecast(startEpochMs = 1_760_000_000_000L)
        // Semi-diurnal Bay of Bengal tides (~12.42h period) produce 3–4 Highs and 3–4 Lows per 48h
        assertTrue("Expected >= 3 high tide peaks, got ${forecast.highPeaks.size}", forecast.highPeaks.size >= 3)
        assertTrue("Expected >= 3 low tide peaks, got ${forecast.lowPeaks.size}", forecast.lowPeaks.size >= 3)

        val avgHigh = forecast.highPeaks.map { it.tideHeightMeters }.average()
        val avgLow = forecast.lowPeaks.map { it.tideHeightMeters }.average()
        assertTrue("High peaks ($avgHigh m) must exceed low peaks ($avgLow m)", avgHigh > avgLow + 1.5)

        // Low tide peaks must produce substantially wider sea recession than high tide peaks
        val avgLowRecession = forecast.lowPeaks.map { it.seaRecessionKm }.average()
        val avgHighRecession = forecast.highPeaks.map { it.seaRecessionKm }.average()
        assertTrue("Low tide recession ($avgLowRecession km) must exceed high tide ($avgHighRecession km)", avgLowRecession > avgHighRecession + 1.5)
    }

    @Test
    fun peaksAreAlternatingHighAndLowAndSafeWalkTracksThreshold() {
        val forecast = Chandipur48HourTideEngine.compute48HourForecast(startEpochMs = 1_760_000_000_000L)
        for (i in 1 until forecast.peaks.size) {
            assertTrue(
                "Adjacent peaks must alternate High/Low",
                forecast.peaks[i].peakType != forecast.peaks[i - 1].peakType
            )
        }
        assertTrue(
            forecast.points.all {
                it.isSafeWalkWindow == (it.tideHeightMeters <= Chandipur48HourTideEngine.SAFE_WALK_THRESHOLD_METERS)
            }
        )
        assertTrue(forecast.peaks.all { it.peakType == TidePeakType.HIGH_TIDE || it.peakType == TidePeakType.LOW_TIDE })
    }

    @Test
    fun marineWaveHeightOverlayAppliesToHourlyPoints() {
        val sampleWaves = List(49) { idx -> if (idx % 2 == 0) 1.4 else 1.1 }
        val forecast = Chandipur48HourTideEngine.compute48HourForecast(
            startEpochMs = 1_760_000_000_000L,
            hourlyWaveHeightsMeters = sampleWaves,
            sourceLabel = "Open-Meteo Marine + Harmonic"
        )
        assertEquals(1.4, forecast.points[0].waveHeightMeters, 0.001)
        assertEquals(1.1, forecast.points[2].waveHeightMeters, 0.001)
        assertEquals("Open-Meteo Marine + Harmonic", forecast.sourceLabel)
    }
}
