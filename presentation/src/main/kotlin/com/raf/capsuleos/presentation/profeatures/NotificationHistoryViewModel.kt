package com.raf.capsuleos.presentation.profeatures

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.raf.capsuleos.domain.model.NotificationHistoryAppGroup
import com.raf.capsuleos.domain.model.NotificationHistoryLogic
import com.raf.capsuleos.domain.repository.CapsuleSettingsRepository
import com.raf.capsuleos.domain.repository.NotificationHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** App filter chip metadata surfaced above the 24-hour Notification History feed. */
@Immutable
data class HistoryAppChip(
    val packageName: String,
    val appName: String,
    val count: Int,
)

/** Immutable UI state backing [NotificationHistoryScreen]. */
@Immutable
data class NotificationHistoryUiState(
    val isLoading: Boolean = true,
    val isEnabled: Boolean = true,
    val searchQuery: String = "",
    val selectedPackage: String? = null,
    val groupedHistory: List<NotificationHistoryAppGroup> = emptyList(),
    val appChips: List<HistoryAppChip> = emptyList(),
    val totalCount: Int = 0,
)

/**
 * Coordinates the 24-hour local Notification History screen: toggle persistence, search,
 * app-chip filtering, automatic expiry pruning, and single/app/all deletion actions.
 */
@HiltViewModel
class NotificationHistoryViewModel @Inject constructor(
    private val historyRepository: NotificationHistoryRepository,
    private val settingsRepository: CapsuleSettingsRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedPackage = MutableStateFlow<String?>(null)
    private val hasLoadedHistory = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            historyRepository.pruneExpired()
        }
    }

    val uiState: StateFlow<NotificationHistoryUiState> = combine(
        settingsRepository.observePreferences().map { it.enableNotificationHistory }.distinctUntilChanged(),
        historyRepository.observeHistory().onEach { hasLoadedHistory.value = true },
        searchQuery,
        selectedPackage,
        hasLoadedHistory,
    ) { enabled, entries, query, pkg, loaded ->
        val nowMs = System.currentTimeMillis()
        val fresh = NotificationHistoryLogic.pruneExpired(entries, nowMs)
        val appChips = fresh
            .groupBy { it.packageName }
            .map { (pkgName, items) ->
                val latest = items.maxBy { it.timestampMs }
                HistoryAppChip(
                    packageName = pkgName,
                    appName = latest.appName.ifBlank { pkgName },
                    count = items.size,
                ) to latest.timestampMs
            }
            .sortedByDescending { it.second }
            .map { it.first }
        val activeSelectedPkg = pkg?.takeIf { sel -> appChips.any { it.packageName == sel } }
        val grouped = NotificationHistoryLogic.filterAndGroupByApp(
            entries = fresh,
            query = query,
            selectedPackage = activeSelectedPkg,
            nowMs = nowMs,
        )
        NotificationHistoryUiState(
            isLoading = !loaded,
            isEnabled = enabled,
            searchQuery = query,
            selectedPackage = activeSelectedPkg,
            groupedHistory = grouped,
            appChips = appChips,
            totalCount = fresh.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
        initialValue = NotificationHistoryUiState(),
    )

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { it.copy(enableNotificationHistory = enabled) }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectPackage(packageName: String?) {
        selectedPackage.value = if (selectedPackage.value == packageName) null else packageName
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            historyRepository.deleteEntry(id)
        }
    }

    fun clearApp(packageName: String) {
        viewModelScope.launch {
            historyRepository.clearAppHistory(packageName)
            if (selectedPackage.value == packageName) {
                selectedPackage.value = null
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            historyRepository.clearAll()
            selectedPackage.value = null
        }
    }

    fun pruneNow() {
        viewModelScope.launch {
            historyRepository.pruneExpired()
        }
    }
}
