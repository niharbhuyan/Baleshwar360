package com.example

import com.example.ui.components.BalasoreLiveAqiEstimator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLiveAqiAndMotionTest {

    @Test
    fun computePm25AndPm10SubIndices_mapStandardCpcbBreakpoints() {
        assertEquals(0, BalasoreLiveAqiEstimator.computePm25SubIndex(0.0))
        assertEquals(50, BalasoreLiveAqiEstimator.computePm25SubIndex(30.0))
        assertEquals(100, BalasoreLiveAqiEstimator.computePm25SubIndex(60.0))
        assertEquals(200, BalasoreLiveAqiEstimator.computePm25SubIndex(90.0))
        assertEquals(300, BalasoreLiveAqiEstimator.computePm25SubIndex(120.0))
        assertEquals(400, BalasoreLiveAqiEstimator.computePm25SubIndex(250.0))
        assertEquals(500, BalasoreLiveAqiEstimator.computePm25SubIndex(999.0))

        assertEquals(0, BalasoreLiveAqiEstimator.computePm10SubIndex(0.0))
        assertEquals(50, BalasoreLiveAqiEstimator.computePm10SubIndex(50.0))
        assertEquals(100, BalasoreLiveAqiEstimator.computePm10SubIndex(100.0))
        assertEquals(200, BalasoreLiveAqiEstimator.computePm10SubIndex(250.0))
        assertEquals(500, BalasoreLiveAqiEstimator.computePm10SubIndex(999.0))
    }

    @Test
    fun computeIndiaCpcbAqi_usesHighestSubIndexAndClampsNegativeInputs() {
        assertEquals(0, BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(-5.0, -10.0))
        val pm10Dominated = BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(pm25 = 15.0, pm10 = 100.0)
        assertEquals(100, pm10Dominated)

        val pm25Dominated = BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(pm25 = 90.0, pm10 = 60.0)
        assertEquals(200, pm25Dominated)
    }

    @Test
    fun cpcbStatusLabel_andGaugeSweep_coverAllTiers() {
        assertEquals("Good", BalasoreLiveAqiEstimator.cpcbStatusLabel(32, isOdia = false))
        assertEquals("ଉତ୍ତମ", BalasoreLiveAqiEstimator.cpcbStatusLabel(32, isOdia = true))
        assertEquals("Satisfactory", BalasoreLiveAqiEstimator.cpcbStatusLabel(78, isOdia = false))
        assertEquals("Moderate", BalasoreLiveAqiEstimator.cpcbStatusLabel(150, isOdia = false))
        assertEquals("Poor", BalasoreLiveAqiEstimator.cpcbStatusLabel(240, isOdia = false))
        assertEquals("Very Poor", BalasoreLiveAqiEstimator.cpcbStatusLabel(340, isOdia = false))
        assertEquals("Severe", BalasoreLiveAqiEstimator.cpcbStatusLabel(450, isOdia = false))

        assertTrue(BalasoreLiveAqiEstimator.gaugeSweepFraction(0) in 0.06f..1f)
        assertEquals(1f, BalasoreLiveAqiEstimator.gaugeSweepFraction(500), 0.0001f)
    }
}
