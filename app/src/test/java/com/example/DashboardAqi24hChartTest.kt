package com.example

import com.example.data.remote.AqiHourlyTrendPoint
import com.example.ui.components.AqiChartSeries
import com.example.ui.components.BalasoreAqi24hChartHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardAqi24hChartTest {

    @Test
    fun buildOfflineDiurnalSeries_produces24ValidOfflinePoints() {
        val points = BalasoreAqi24hChartHelper.buildOfflineDiurnalSeries(
            anchorPm25 = 20.0,
            anchorPm10 = 40.0
        )

        assertEquals(24, points.size)
        points.forEach { pt ->
            assertFalse(pt.isLive)
            assertTrue(pt.aqiCpcb > 0)
            assertTrue(pt.pm25 > 0.0)
            assertTrue(pt.pm10 > 0.0)
            assertTrue(pt.hourLabel.isNotBlank())
        }
    }

    @Test
    fun computeStats_calculatesMinAvgMaxAndTrendDirections() {
        val improving = listOf(
            AqiHourlyTrendPoint("1a", "t1", aqiCpcb = 90, pm25 = 35.0, pm10 = 60.0, isLive = true),
            AqiHourlyTrendPoint("2a", "t2", aqiCpcb = 70, pm25 = 25.0, pm10 = 50.0, isLive = true),
            AqiHourlyTrendPoint("3a", "t3", aqiCpcb = 50, pm25 = 15.0, pm10 = 40.0, isLive = true)
        )
        val improvingStats = BalasoreAqi24hChartHelper.computeStats(improving, AqiChartSeries.AQI)
        assertEquals(50.0, improvingStats.minValue, 0.01)
        assertEquals(90.0, improvingStats.maxValue, 0.01)
        assertEquals(70.0, improvingStats.avgValue, 0.01)
        assertEquals(-40.0, improvingStats.deltaFromStart, 0.01)
        assertEquals("IMPROVING", improvingStats.trendDirection)

        val rising = improving.reversed()
        val risingStats = BalasoreAqi24hChartHelper.computeStats(rising, AqiChartSeries.PM25)
        assertEquals("RISING", risingStats.trendDirection)
        assertEquals(20.0, risingStats.deltaFromStart, 0.01)

        val stable = listOf(
            AqiHourlyTrendPoint("1a", "t1", aqiCpcb = 60, pm25 = 18.0, pm10 = 36.0, isLive = true),
            AqiHourlyTrendPoint("2a", "t2", aqiCpcb = 62, pm25 = 19.0, pm10 = 37.0, isLive = true)
        )
        val stableStats = BalasoreAqi24hChartHelper.computeStats(stable, AqiChartSeries.AQI)
        assertEquals("STABLE", stableStats.trendDirection)
    }

    @Test
    fun computeStats_handlesEmptyListGracefully() {
        val stats = BalasoreAqi24hChartHelper.computeStats(emptyList(), AqiChartSeries.AQI)
        assertEquals(0.0, stats.minValue, 0.001)
        assertEquals(0.0, stats.avgValue, 0.001)
        assertEquals(0.0, stats.maxValue, 0.001)
        assertEquals("STABLE", stats.trendDirection)
    }

    @Test
    fun computeYAxisDomain_includesReferenceThresholdWithPadding() {
        val lowPoints = listOf(
            AqiHourlyTrendPoint("1a", "t1", aqiCpcb = 30, pm25 = 8.0, pm10 = 15.0, isLive = true),
            AqiHourlyTrendPoint("2a", "t2", aqiCpcb = 45, pm25 = 10.0, pm10 = 20.0, isLive = true)
        )

        val (aqiMin, aqiMax) = BalasoreAqi24hChartHelper.computeYAxisDomain(lowPoints, AqiChartSeries.AQI)
        assertTrue(aqiMin >= 0.0)
        assertTrue(aqiMin < 30.0)
        assertTrue(aqiMax >= AqiChartSeries.AQI.referenceValue)

        val (pm25Min, pm25Max) = BalasoreAqi24hChartHelper.computeYAxisDomain(lowPoints, AqiChartSeries.PM25)
        assertTrue(pm25Min >= 0.0)
        assertTrue(pm25Max >= AqiChartSeries.PM25.referenceValue)

        val (pm10Min, pm10Max) = BalasoreAqi24hChartHelper.computeYAxisDomain(lowPoints, AqiChartSeries.PM10)
        assertTrue(pm10Min >= 0.0)
        assertTrue(pm10Max >= AqiChartSeries.PM10.referenceValue)
    }

    @Test
    fun valueForSeriesAndFormatValue_matchSeriesUnits() {
        val pt = AqiHourlyTrendPoint("9a", "2026-12-26T09:00", aqiCpcb = 74, pm25 = 22.34, pm10 = 48.76, isLive = true)
        assertEquals(74.0, BalasoreAqi24hChartHelper.valueForSeries(pt, AqiChartSeries.AQI), 0.001)
        assertEquals(22.34, BalasoreAqi24hChartHelper.valueForSeries(pt, AqiChartSeries.PM25), 0.001)
        assertEquals(48.76, BalasoreAqi24hChartHelper.valueForSeries(pt, AqiChartSeries.PM10), 0.001)

        assertEquals("74", BalasoreAqi24hChartHelper.formatValue(74.2, AqiChartSeries.AQI))
        assertEquals("22.3", BalasoreAqi24hChartHelper.formatValue(22.34, AqiChartSeries.PM25))
        assertEquals("48.8", BalasoreAqi24hChartHelper.formatValue(48.76, AqiChartSeries.PM10))
    }
}
