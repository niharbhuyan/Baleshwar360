package com.example

import com.example.data.firebase.CarpoolCorridor
import com.example.data.firebase.CarpoolRide
import com.example.data.firebase.CarpoolStatus
import com.example.data.firebase.CloudTravelJournalEntry
import com.example.data.firebase.HeritagePassportStamp
import com.example.data.service.ChandipurSafeWalkService
import com.example.ui.viewmodel.BalasoreViewModel
import com.example.ui.viewmodel.UniqueFeatureSheetType
import com.example.widget.BalasoreTideWeatherSummaryWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextGenFeaturesUnitTest {

    @Test
    fun testAllSixNextGenSheetsOpenAndCloseInViewModel() {
        val viewModel = BalasoreViewModel()
        assertNull(viewModel.uiState.value.activeFeatureSheet)

        val nextGenSheets = listOf(
            UniqueFeatureSheetType.AI_CIVIC_GRIEVANCE_DRAFTER,
            UniqueFeatureSheetType.TIDE_WEATHER_GLANCE_WIDGET_HUB,
            UniqueFeatureSheetType.AI_ODIA_SIGNBOARD_TRANSLATOR,
            UniqueFeatureSheetType.BALASORE_CARPOOL_SHARE,
            UniqueFeatureSheetType.CLOUD_HERITAGE_PASSPORT_SYNC,
            UniqueFeatureSheetType.OFFLINE_CYCLONE_SOS_BEACON
        )

        nextGenSheets.forEach { sheet ->
            viewModel.openFeatureSheet(sheet)
            assertEquals(sheet, viewModel.uiState.value.activeFeatureSheet)
        }

        viewModel.closeFeatureSheet()
        assertNull(viewModel.uiState.value.activeFeatureSheet)
    }

    @Test
    fun testComputeLiveChandipurTideHeightWithinPhysicalBounds() {
        val now = System.currentTimeMillis()
        val sampleWindow = ChandipurSafeWalkService.UpcomingWalkWindow(
            windowOpenEpochMs = now - 60 * 60 * 1000L,
            alertTriggerEpochMs = now - 90 * 60 * 1000L,
            minutesUntilAlert = 0L,
            windowOpenMinuteOfDay = 360,
            estimatedRecessionKm = 3.2,
            safeWindowDurationHours = 2.0,
            telemetrySource = "UnitTest",
            windowCloseEpochMs = now + 60 * 60 * 1000L,
            isCurrentlyInWindow = true,
            isSpringTide = true
        )

        val springHeight = BalasoreTideWeatherSummaryWidgetProvider.computeLiveChandipurTideHeightMeters(sampleWindow)
        assertTrue("Expected tide height within [0.3, 3.8], got $springHeight", springHeight in 0.3..3.8)
        assertTrue("Near low tide midpoint, height should be shallow (< 1.2m), got $springHeight", springHeight < 1.2)

        val fallbackHeight = BalasoreTideWeatherSummaryWidgetProvider.computeLiveChandipurTideHeightMeters(null)
        assertEquals(1.5, fallbackHeight, 0.001)
    }

    @Test
    fun testCarpoolCorridorAndStatusMappings() {
        assertEquals(CarpoolCorridor.STATION_REMUNA, CarpoolCorridor.fromCode(null))
        assertEquals(CarpoolCorridor.STATION_REMUNA, CarpoolCorridor.fromCode("UNKNOWN"))
        assertEquals(CarpoolCorridor.NH16_CUTTACK_BBSR, CarpoolCorridor.fromCode("NH16_CUTTACK_BBSR"))

        assertEquals(CarpoolStatus.OPEN, CarpoolStatus.fromCode(null))
        assertEquals(CarpoolStatus.FULL, CarpoolStatus.fromCode("FULL"))
        assertEquals(CarpoolStatus.CANCELLED, CarpoolStatus.fromCode("CANCELLED"))
    }

    @Test
    fun testFirestoreModelDefaultValuesSafeForDeserialization() {
        val ride = CarpoolRide()
        assertEquals(CarpoolStatus.OPEN.code, ride.status)
        assertEquals(1, ride.seatsAvailable)

        val stamp = HeritagePassportStamp(stampId = "stamp_chandipur", siteTitle = "Chandipur Sea Beach")
        assertEquals("stamp_chandipur", stamp.stampId)

        val journal = CloudTravelJournalEntry(title = "Low Tide Walk", rating = 5)
        assertEquals(5, journal.rating)
        assertEquals("Inspired", journal.moodTag)
    }

    @Test
    fun testPlayStoreRatingAndAutoUpdateConstantsAndDefaults() {
        assertEquals("com.niharsales.baleshwar360", com.example.util.PlayStoreReviewManager.PLAY_STORE_PACKAGE_ID)
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.niharsales.baleshwar360",
            com.example.util.PlayStoreReviewManager.PLAY_STORE_WEB_URL
        )
        assertEquals(
            "market://details?id=com.niharsales.baleshwar360",
            com.example.util.PlayStoreReviewManager.PLAY_STORE_MARKET_URI
        )
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.niharsales.baleshwar360",
            com.example.util.PlayStoreUpdateManager.PLAY_STORE_WEB_URL
        )
        assertTrue(com.example.util.PlayStoreUpdateManager.DEFAULT_AUTO_CHECK_INTERVAL_MS >= 60_000L)

        val viewModel = BalasoreViewModel()
        assertTrue(viewModel.uiState.value.isHourlyAutoRefreshEnabled)
        assertTrue(viewModel.uiState.value.isNewsAutoUpdateEnabled)
        assertTrue(viewModel.uiState.value.isAutoUpdateBackgroundEnabled)
        viewModel.autoRefreshOnForegroundResume()
    }
}
