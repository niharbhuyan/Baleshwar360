package com.example

import com.example.data.model.AppLanguage
import com.example.ui.components.formatTopBarLastSyncTime
import com.example.ui.viewmodel.BalasoreViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TopAppBarSyncStatusTest {

    @Test
    fun formatTopBarLastSyncTime_nullOrZero_returnsLocalizedNotSyncedYet() {
        assertEquals("Not synced yet", formatTopBarLastSyncTime(null, 1_700_000_000_000L, AppLanguage.ENGLISH))
        assertEquals("Not synced yet", formatTopBarLastSyncTime(0L, 1_700_000_000_000L, AppLanguage.ENGLISH))
        assertEquals("ଏପର୍ଯ୍ୟନ୍ତ ସିଙ୍କ୍ ହୋଇନି", formatTopBarLastSyncTime(null, 1_700_000_000_000L, AppLanguage.ODIA))
        assertEquals("अभी सिंक नहीं हुआ", formatTopBarLastSyncTime(null, 1_700_000_000_000L, AppLanguage.HINDI))
        assertEquals("এখনও সিঙ্ক হয়নি", formatTopBarLastSyncTime(null, 1_700_000_000_000L, AppLanguage.BENGALI))
    }

    @Test
    fun formatTopBarLastSyncTime_withinMinute_returnsJustNowWithClock() {
        val now = 1_700_000_000_000L
        val synced = now - 25_000L
        val formattedEn = formatTopBarLastSyncTime(synced, now, AppLanguage.ENGLISH)
        val formattedOd = formatTopBarLastSyncTime(synced, now, AppLanguage.ODIA)

        assertTrue("Expected 'Just now • ...' but got '$formattedEn'", formattedEn.startsWith("Just now • "))
        assertTrue("Expected 'ଏବେ • ...' but got '$formattedOd'", formattedOd.startsWith("ଏବେ • "))
    }

    @Test
    fun formatTopBarLastSyncTime_withinHour_returnsMinutesAgoWithClock() {
        val now = 1_700_000_000_000L
        val synced = now - (12 * 60_000L)
        val formatted = formatTopBarLastSyncTime(synced, now, AppLanguage.ENGLISH)

        assertTrue("Expected '12m ago • ...' but got '$formatted'", formatted.startsWith("12m ago • "))
    }

    @Test
    fun formatTopBarLastSyncTime_sameDayHoursAgo_returnsTodayPrefix() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 15)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val synced = now - (3 * 3_600_000L)
        val formatted = formatTopBarLastSyncTime(synced, now, AppLanguage.ENGLISH)

        assertTrue("Expected 'Today, ...' but got '$formatted'", formatted.startsWith("Today, "))
    }

    @Test
    fun formatTopBarLastSyncTime_previousDay_includesDateAndTime() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 10, 0, 0)
        }.timeInMillis
        val yesterday = now - (36 * 3_600_000L)
        val formatted = formatTopBarLastSyncTime(yesterday, now, AppLanguage.ENGLISH)

        assertFalse(formatted.startsWith("Today"))
        assertFalse(formatted.startsWith("Just now"))
        assertTrue("Expected formatted date with comma, got '$formatted'", formatted.contains(","))
    }

    @Test
    fun viewModel_connectivityAndOfflineForceSync_preservesLastSuccessfulSyncTime() {
        val viewModel = BalasoreViewModel()
        assertTrue("Expected device online by default", viewModel.uiState.value.isDeviceOnline)
        val initialSyncTime = viewModel.uiState.value.lastSuccessfulSyncTimestamp
        assertNotNull(initialSyncTime)

        viewModel.updateConnectivityStatus(false)
        assertFalse(viewModel.uiState.value.isDeviceOnline)

        viewModel.forceSyncAllData()
        assertFalse("Should not remain refreshing when offline", viewModel.uiState.value.isRefreshing)
        assertEquals(initialSyncTime, viewModel.uiState.value.lastSuccessfulSyncTimestamp)
        assertTrue(viewModel.uiState.value.lastSyncStatusMessage.contains("Offline", ignoreCase = true))

        viewModel.updateConnectivityStatus(true)
        assertTrue(viewModel.uiState.value.isDeviceOnline)
    }
}
