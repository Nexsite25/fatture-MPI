package com.pmi.fatture.ui.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.DashboardSummary
import kotlinx.coroutines.launch

class DashboardViewModel(private val repo: Repository) : ViewModel() {
    var summary by mutableStateOf<DashboardSummary?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun load() {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                summary = repo.dashboardSummary()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile caricare la panoramica."
            } finally {
                loading = false
            }
        }
    }
}
