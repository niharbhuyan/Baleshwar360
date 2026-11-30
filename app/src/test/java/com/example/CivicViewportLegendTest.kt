package com.example

import com.example.data.local.CivicReportEntity
import com.example.ui.features.map.CivicMapViewportBounds
import com.example.ui.features.map.CivicViewportLegendCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CivicViewportLegendTest {

    private fun report(
        id: String,
        status: String,
        lat: Double,
        lng: Double
    ) = CivicReportEntity(
        id = id,
        title = "Issue $id",
        category = "Potholes",
        wardLocation = "Ward 14",
        description = "Test",
        status = status,
        latitude = lat,
        longitude = lng
    )

    @Test
    fun `unbounded viewport counts all reports across pending, in-progress, and resolved`() {
        val reports = listOf(
            report("r1", "PENDING", 21.494, 86.931),
            report("r2", "DRAFT", 21.495, 86.932),
            report("r3", "IN_PROGRESS", 21.496, 86.933),
            report("r4", "RESOLVED", 21.445, 87.015)
        )

        val counts = CivicViewportLegendCalculator.countVisibleReports(reports, viewport = null)
        assertFalse(counts.isViewportBounded)
        assertEquals(2, counts.pendingCount)
        assertEquals(1, counts.inProgressCount)
        assertEquals(1, counts.resolvedCount)
        assertEquals(4, counts.totalInViewport)
        assertEquals(4, counts.totalAllReports)
    }

    @Test
    fun `panning and zooming into town center only counts markers inside viewport bounds`() {
        val reports = listOf(
            report("town_pending", "PENDING", 21.493, 86.932),
            report("town_inprog", "IN_PROGRESS", 21.491, 86.928),
            report("town_resolved", "RESOLVED", 21.496, 86.935),
            report("chandipur_pending", "PENDING", 21.442, 87.018),
            report("remuna_resolved", "RESOLVED", 21.540, 86.875)
        )

        val townBounds = CivicMapViewportBounds(
            northLat = 21.505,
            southLat = 21.485,
            eastLng = 86.945,
            westLng = 86.915
        )
        assertTrue(townBounds.contains(21.493, 86.932))
        assertFalse(townBounds.contains(21.442, 87.018))

        val counts = CivicViewportLegendCalculator.countVisibleReports(reports, townBounds)
        assertTrue(counts.isViewportBounded)
        assertEquals(1, counts.pendingCount)
        assertEquals(1, counts.inProgressCount)
        assertEquals(1, counts.resolvedCount)
        assertEquals(3, counts.totalInViewport)
        assertEquals(5, counts.totalAllReports)
    }

    @Test
    fun `panning outside Balasore reports zero visible counts while preserving total count`() {
        val reports = listOf(
            report("r1", "PENDING", 21.493, 86.932),
            report("r2", "IN_PROGRESS", 21.491, 86.928)
        )
        val offshoreBounds = CivicMapViewportBounds(
            northLat = 20.80,
            southLat = 20.50,
            eastLng = 88.20,
            westLng = 87.80
        )

        val counts = CivicViewportLegendCalculator.countVisibleReports(reports, offshoreBounds)
        assertEquals(0, counts.pendingCount)
        assertEquals(0, counts.inProgressCount)
        assertEquals(0, counts.resolvedCount)
        assertEquals(0, counts.totalInViewport)
        assertEquals(2, counts.totalAllReports)
    }
}
