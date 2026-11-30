package com.example

import com.example.data.local.CivicReportEntity
import com.example.ui.features.civic.CivicReportSortOrder
import com.example.ui.features.civic.buildCivic30DayTrends
import com.example.ui.features.civic.sortCivicReports
import com.example.ui.features.map.CivicEyeClusterNode
import com.example.ui.features.map.CivicEyeHeatmapEngine
import com.example.ui.features.map.CivicEyeMarkerClusterer
import com.example.ui.features.map.CivicHeatBand
import com.example.ui.features.map.CivicPinStatusStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CivicEyeClusteringAndTrendsTest {

    private val now = 1_760_000_000_000L
    private val dayMs = 86_400_000L

    private fun sampleReports(): List<CivicReportEntity> = listOf(
        // Three overlapping markers in Balasore Town (OT Road / Cinema Chhak / Station Bazaar)
        CivicReportEntity(
            id = "rep_1",
            title = "OT Road Pothole Cluster",
            category = "Potholes",
            wardLocation = "Ward 14 - OT Road",
            description = "Deep pothole near Phandi Chhak",
            status = "PENDING",
            urgency = "CRITICAL",
            reportedTimestamp = now - (1 * dayMs),
            latitude = 21.4948,
            longitude = 86.9318,
            upvotesCount = 42
        ),
        CivicReportEntity(
            id = "rep_2",
            title = "Cinema Chhak Street Light Outage",
            category = "Street Light",
            wardLocation = "Ward 12 - Cinema Chhak",
            description = "Dark street light poles",
            status = "IN_PROGRESS",
            urgency = "HIGH",
            reportedTimestamp = now - (5 * dayMs),
            latitude = 21.4931,
            longitude = 86.9339,
            upvotesCount = 28
        ),
        CivicReportEntity(
            id = "rep_3",
            title = "Motiganj Drainage Cleared",
            category = "Drainage",
            wardLocation = "Ward 7 - Motiganj",
            description = "Storm drainage culvert restored",
            status = "RESOLVED",
            urgency = "LOW",
            reportedTimestamp = now - (12 * dayMs),
            latitude = 21.4912,
            longitude = 86.9372,
            upvotesCount = 15
        ),
        // Distant marker near Talasari coastal belt (should stay separate)
        CivicReportEntity(
            id = "rep_4",
            title = "Talasari Beach Approach Street Light",
            category = "Street Light",
            wardLocation = "Talasari Coastal Road",
            description = "Coastal lamp post repair",
            status = "PENDING",
            urgency = "MEDIUM",
            reportedTimestamp = now - (3 * dayMs),
            latitude = 21.6085,
            longitude = 87.4695,
            upvotesCount = 19
        )
    )

    @Test
    fun osmClusterer_aggregatesOverlappingReportsWhenZoomedOut() {
        val reports = sampleReports()
        val nodes = CivicEyeMarkerClusterer.clusterForOsmZoom(
            reports = reports,
            zoomLevel = 11.0,
            clusteringEnabled = true
        )

        val clusters = nodes.filterIsInstance<CivicEyeClusterNode.Cluster>()
        val singles = nodes.filterIsInstance<CivicEyeClusterNode.Single>()

        assertEquals(1, clusters.size)
        assertEquals(1, singles.size)

        val townCluster = clusters.first()
        assertEquals(3, townCluster.count)
        assertEquals(1, townCluster.pendingCount)
        assertEquals(1, townCluster.inProgressCount)
        assertEquals(1, townCluster.resolvedCount)
        assertEquals(CivicPinStatusStyle.PENDING, townCluster.dominantStatus)
        assertEquals("rep_4", singles.first().report.id)
    }

    @Test
    fun osmClusterer_expandsAllMarkersIndividuallyWhenZoomedIn() {
        val reports = sampleReports()
        val nodes = CivicEyeMarkerClusterer.clusterForOsmZoom(
            reports = reports,
            zoomLevel = CivicEyeMarkerClusterer.OSM_EXPAND_ZOOM_THRESHOLD + 0.5,
            clusteringEnabled = true
        )

        assertEquals(4, nodes.size)
        assertTrue(nodes.all { it is CivicEyeClusterNode.Single })
    }

    @Test
    fun vectorClusterer_clustersAtLowZoomAndExpandsAtHighZoom() {
        val reports = sampleReports()
        val zoomedOut = CivicEyeMarkerClusterer.clusterForVectorZoom(reports, zoomScale = 1.0f)
        val zoomedIn = CivicEyeMarkerClusterer.clusterForVectorZoom(reports, zoomScale = 2.0f)

        assertTrue(zoomedOut.any { it is CivicEyeClusterNode.Cluster && it.count == 3 })
        assertEquals(4, zoomedIn.size)
        assertTrue(zoomedIn.all { it is CivicEyeClusterNode.Single })
    }

    @Test
    fun sortCivicReports_ordersByNewestOldestAndHighestPriority() {
        val reports = sampleReports()

        val newest = sortCivicReports(reports, CivicReportSortOrder.NEWEST)
        assertEquals(listOf("rep_1", "rep_4", "rep_2", "rep_3"), newest.map { it.id })

        val oldest = sortCivicReports(reports, CivicReportSortOrder.OLDEST)
        assertEquals(listOf("rep_3", "rep_2", "rep_4", "rep_1"), oldest.map { it.id })

        val priority = sortCivicReports(reports, CivicReportSortOrder.HIGHEST_PRIORITY)
        assertEquals(listOf("rep_1", "rep_2", "rep_4", "rep_3"), priority.map { it.id })
    }

    @Test
    fun buildCivic30DayTrends_returns30ContinuousDailyPointsWithStatusVolumes() {
        val trends = buildCivic30DayTrends(sampleReports(), nowMillis = now)

        assertEquals(30, trends.size)
        assertTrue(trends.all { it.pendingVolume >= 1 && it.inProgressVolume >= 1 && it.resolvedVolume >= 1 })
        assertTrue(trends.all { it.dateLabel.isNotBlank() })
        assertEquals(0, trends.first().dayIndex)
        assertEquals(29, trends.last().dayIndex)
    }

    @Test
    fun heatmapEngine_distinguishesHighVolumeHotspotsFromSingleReports() {
        val cells = CivicEyeHeatmapEngine.computeDensityCellsForReports(sampleReports())

        assertEquals(2, cells.size)
        val singleCell = cells.first { it.reportCount == 1 }
        val highVolumeCell = cells.first { it.reportCount == 3 }

        assertEquals(CivicHeatBand.SINGLE, singleCell.band)
        assertTrue(highVolumeCell.band == CivicHeatBand.HOTSPOT || highVolumeCell.band == CivicHeatBand.HIGH)
        assertTrue(highVolumeCell.intensity > singleCell.intensity)
    }
}
