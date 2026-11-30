package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ScheduledTideAlertEntity
import com.example.data.notification.ChandipurTideNotificationScheduler
import com.example.data.notification.ChandipurTideType
import com.example.data.repository.ScheduledTideAlertRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TideAlertListFilter {
    ALL,
    HIGH_TIDE,
    LOW_TIDE
}

data class ScheduledTideAlertsUiState(
    val allUpcomingAlerts: List<ScheduledTideAlertEntity> = emptyList(),
    val filteredAlerts: List<ScheduledTideAlertEntity> = emptyList(),
    val selectedFilter: TideAlertListFilter = TideAlertListFilter.ALL,
    val highTideCount: Int = 0,
    val lowTideCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long? = null
)

/**
 * ViewModel exposing reactive SQLite-backed upcoming Chandipur High & Low Tide alerts
 * for display in the Upcoming Tide Alerts list view.
 */
class ScheduledTideAlertsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ScheduledTideAlertRepository.create(application)

    private val _selectedFilter = MutableStateFlow(TideAlertListFilter.ALL)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncedAtMs = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<ScheduledTideAlertsUiState> = combine(
        repository.observeAllAlerts(),
        _selectedFilter,
        _isSyncing,
        _lastSyncedAtMs
    ) { allRows, filter, syncing, lastSynced ->
        val now = System.currentTimeMillis()
        val upcoming = allRows
            .filter {
                it.status == ScheduledTideAlertEntity.STATUS_SCHEDULED && it.peakEpochMs > now
            }
            .sortedBy { it.triggerEpochMs }

        val highCount = upcoming.count { it.tideType == ChandipurTideType.HIGH_TIDE.wireKey }
        val lowCount = upcoming.count { it.tideType == ChandipurTideType.LOW_TIDE.wireKey }

        val filtered = when (filter) {
            TideAlertListFilter.ALL -> upcoming
            TideAlertListFilter.HIGH_TIDE -> upcoming.filter { it.tideType == ChandipurTideType.HIGH_TIDE.wireKey }
            TideAlertListFilter.LOW_TIDE -> upcoming.filter { it.tideType == ChandipurTideType.LOW_TIDE.wireKey }
        }

        ScheduledTideAlertsUiState(
            allUpcomingAlerts = upcoming,
            filteredAlerts = filtered,
            selectedFilter = filter,
            highTideCount = highCount,
            lowTideCount = lowCount,
            isSyncing = syncing,
            lastSyncedAtMs = lastSynced ?: upcoming.maxOfOrNull { it.lastSyncedEpochMs }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ScheduledTideAlertsUiState()
    )

    init {
        syncFromScheduler()
    }

    fun setFilter(filter: TideAlertListFilter) {
        _selectedFilter.value = filter
    }

    fun syncFromScheduler() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                repository.synchronizeWithScheduler(getApplication())
                _lastSyncedAtMs.value = System.currentTimeMillis()
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun scheduleAllUpcoming(leadMinutes: Int = ChandipurTideNotificationScheduler.getLeadMinutes(getApplication())) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                ChandipurTideNotificationScheduler.scheduleAllUpcomingTides(
                    context = getApplication(),
                    leadMinutes = leadMinutes
                )
                repository.synchronizeWithScheduler(getApplication())
                _lastSyncedAtMs.value = System.currentTimeMillis()
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun cancelAlert(eventId: String) {
        viewModelScope.launch {
            repository.cancelAndDeleteAlert(getApplication(), eventId)
            _lastSyncedAtMs.value = System.currentTimeMillis()
        }
    }

    fun clearAllAlerts() {
        viewModelScope.launch {
            repository.clearAllScheduledAlerts(getApplication())
            _lastSyncedAtMs.value = System.currentTimeMillis()
        }
    }
}
