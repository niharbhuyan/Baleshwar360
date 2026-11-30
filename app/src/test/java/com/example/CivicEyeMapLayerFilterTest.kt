package com.example

import com.example.data.local.CivicReportEntity
import com.example.ui.features.map.CivicEyeMapFilterState
import com.example.ui.features.map.CivicEyeStatusBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CivicEyeMapLayerFilterTest {

    private val sampleReports = listOf(
        CivicReportEntity(
            id = "rep-pending",
            title = "Station Square Pothole",
            description = "Deep pothole near Station Square",
            category = "Pothole & Road Damage",
            wardLocation = "Ward 14",
            status = "PENDING",
            latitude = 21.4934,
            longitude = 86.9135
        ),
        CivicReportEntity(
            id = "rep-draft",
            title = "Offline Streetlight Outage",
            description = "Unlit stretch near Remuna Golei",
            category = "Streetlight Outage",
            wardLocation = "Ward 22",
            status = "DRAFT",
            latitude = 21.5180,
            longitude = 86.8920
        ),
        CivicReportEntity(
            id = "rep-progress",
            title = "Motiganj Storm Drain Blockage",
            description = "Desilting in progress",
            category = "Drainage & Waterlogging",
            wardLocation = "Ward 8",
            status = "IN_PROGRESS",
            latitude = 21.4962,
            longitude = 86.9310
        ),
        CivicReportEntity(
            id = "rep-resolved",
            title = "Chandipur Road Sanitation Cleared",
            description = "Cleared by municipal crew",
            category = "Waste & Sanitation",
            wardLocation = "Ward 19",
            status = "RESOLVED",
            latitude = 21.4750,
            longitude = 86.9950
        )
    )

    @Test
    fun bucketForStatusMapsAllRawStatusesAccurately() {
        assertEquals(CivicEyeStatusBucket.PENDING, CivicEyeMapFilterState.bucketForStatus("PENDING"))
        assertEquals(CivicEyeStatusBucket.PENDING, CivicEyeMapFilterState.bucketForStatus("DRAFT"))
        assertEquals(CivicEyeStatusBucket.IN_PROGRESS, CivicEyeMapFilterState.bucketForStatus("IN_PROGRESS"))
        assertEquals(CivicEyeStatusBucket.RESOLVED, CivicEyeMapFilterState.bucketForStatus("RESOLVED"))
    }

    @Test
    fun defaultFilterShowsAllStatusBucketsAndComputesExactCounts() {
        val state = CivicEyeMapFilterState()
        val counts = state.computeStatusCounts(sampleReports)
        assertEquals(2, counts.pendingCount)
        assertEquals(1, counts.inProgressCount)
        assertEquals(1, counts.resolvedCount)
        assertEquals(4, counts.totalCount)

        val visible = state.filterReports(sampleReports)
        assertEquals(4, visible.size)
    }

    @Test
    fun independentStatusTogglesFilterPendingInProgressAndResolvedMarkers() {
        val base = CivicEyeMapFilterState()

        // Hide Pending (hides both PENDING and DRAFT)
        val noPending = base.togglePending()
        assertEquals(listOf("rep-progress", "rep-resolved"), noPending.filterReports(sampleReports).map { it.id })

        // Hide In-Progress
        val noInProgress = base.toggleInProgress()
        assertEquals(listOf("rep-pending", "rep-draft", "rep-resolved"), noInProgress.filterReports(sampleReports).map { it.id })

        // Hide Resolved
        val noResolved = base.toggleResolved()
        assertEquals(listOf("rep-pending", "rep-draft", "rep-progress"), noResolved.filterReports(sampleReports).map { it.id })

        // Show ONLY In-Progress
        val onlyInProgress = base.togglePending().toggleResolved()
        assertEquals(listOf("rep-progress"), onlyInProgress.filterReports(sampleReports).map { it.id })

        // Hide all three status buckets
        val noneVisible = base.togglePending().toggleInProgress().toggleResolved()
        assertTrue(noneVisible.filterReports(sampleReports).isEmpty())
    }

    @Test
    fun layerToggleHidesAllCivicMarkersUnlessIgnored() {
        val hiddenLayer = CivicEyeMapFilterState().toggleLayer()
        assertTrue(hiddenLayer.filterReports(sampleReports).isEmpty())
        assertEquals(4, hiddenLayer.filterReports(sampleReports, ignoreLayerToggle = true).size)
    }

    @Test
    fun categoryAndStatusFiltersComposeCleanly() {
        val drainageOnly = CivicEyeMapFilterState().withCategory("DRAINAGE")
        val counts = drainageOnly.computeStatusCounts(sampleReports)
        assertEquals(0, counts.pendingCount)
        assertEquals(1, counts.inProgressCount)
        assertEquals(0, counts.resolvedCount)
        assertEquals(listOf("rep-progress"), drainageOnly.filterReports(sampleReports).map { it.id })

        // Toggling off In-Progress removes the remaining drainage report
        assertTrue(drainageOnly.toggleInProgress().filterReports(sampleReports).isEmpty())
    }
}
