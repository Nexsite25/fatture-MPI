package com.pmi.fatture.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.DashboardStats
import com.pmi.fatture.data.model.DashboardSummary
import com.pmi.fatture.data.model.MonthlyStats
import com.pmi.fatture.ui.common.UiState
import java.io.File
import java.time.Year
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DashboardData(
    val stats: DashboardStats,
    val monthlyStats: List<MonthlyStats>,
    val summary: DashboardSummary? = null,
    val selectedYear: Int
)

class DashboardViewModel(private val repo: Repository) : ViewModel() {
    private val _uiState = MutableStateFlow<UiState<DashboardData>>(UiState.Idle)
    val uiState: StateFlow<UiState<DashboardData>> = _uiState.asStateFlow()

    var selectedYear: Int = Year.now().value
        private set

    // Compatibilità schermata esistente (bridge verso StateFlow)
    val stats: DashboardStats?
        get() = (_uiState.value as? UiState.Success)?.data?.stats
    val monthlyStats: List<MonthlyStats>
        get() = (_uiState.value as? UiState.Success)?.data?.monthlyStats.orEmpty()
    val summary: DashboardSummary?
        get() = (_uiState.value as? UiState.Success)?.data?.summary
    val loading: Boolean
        get() = _uiState.value is UiState.Loading
    val error: String?
        get() = (_uiState.value as? UiState.Error)?.message

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    fun load() {
        val previous = _uiState.value as? UiState.Success
        if (previous == null) {
            _uiState.value = UiState.Loading
        } else {
            _refreshing.value = true
        }
        viewModelScope.launch {
            try {
                val yearStats = repo.stats(selectedYear)
                val monthly = repo.statisticheMensili(selectedYear)
                val desktopSummary = runCatching {
                    if (!repo.isLocalMode()) repo.dashboardSummary() else null
                }.getOrNull()
                _uiState.value = UiState.Success(
                    DashboardData(
                        stats = yearStats,
                        monthlyStats = monthly,
                        summary = desktopSummary,
                        selectedYear = selectedYear
                    )
                )
            } catch (e: Exception) {
                if (previous == null) {
                    _uiState.value = UiState.Error(e.message ?: "Impossibile caricare la panoramica.")
                }
                // con dati già mostrati: mantieni Success e segnala via notice lato UI se serve
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun selectYear(year: Int) {
        if (selectedYear == year) return
        selectedYear = year
        load()
    }

    suspend fun exportDatabaseBackup(destination: File) = repo.exportDatabaseBackup(destination)

    suspend fun restoreDatabaseBackup(source: File) = repo.restoreDatabaseBackup(source)
}
