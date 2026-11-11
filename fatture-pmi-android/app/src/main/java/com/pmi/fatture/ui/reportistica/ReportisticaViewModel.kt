package com.pmi.fatture.ui.reportistica

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.MonthlyStats
import kotlinx.coroutines.launch
import java.time.Year

data class CustomerChartStats(
    val name: String,
    val invoiceCount: Int,
    val billed: java.math.BigDecimal,
    val collected: java.math.BigDecimal,
    val paymentDays: java.math.BigDecimal?,
    val lateDays: java.math.BigDecimal?,
    val roles: List<String>
)

class ReportisticaViewModel(private val repo: Repository) : ViewModel() {
    var monthlyStats by mutableStateOf<List<MonthlyStats>>(emptyList())
        private set
    var customerStats by mutableStateOf<List<CustomerChartStats>>(emptyList())
        private set
    var invoiceCount by mutableStateOf(0)
        private set
    var selectedYear by mutableStateOf(Year.now().value)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val annual = repo.dashboardAnnual(selectedYear)
                val customers = repo.customerInsights(selectedYear, limit = 100)
                monthlyStats = annual.monthlyStats
                invoiceCount = annual.fattureAnno
                customerStats = customers.items
                    .filter { it.fatture > 0 }
                    .sortedByDescending { it.fatturato }
                    .take(10)
                    .map { customer ->
                        CustomerChartStats(
                            name = customer.cliente,
                            invoiceCount = customer.fatture,
                            billed = customer.fatturato,
                            collected = customer.incassato,
                            paymentDays = customer.giorniMediPagamento,
                            lateDays = customer.giorniMediRitardo,
                            roles = customer.ruoli
                        )
                    }
            } catch (e: Exception) {
                error = e.message ?: "Impossibile caricare la reportistica."
            } finally {
                loading = false
            }
        }
    }

    fun selectYear(year: Int) {
        if (year == selectedYear) return
        selectedYear = year
        load()
    }
}
