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
    val collected: java.math.BigDecimal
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
                val invoices = repo.fatture().filter { it.anno == selectedYear }
                monthlyStats = repo.statisticheMensili(selectedYear)
                invoiceCount = invoices.size
                customerStats = invoices
                    .groupBy { it.clienteId to it.clienteDenominazione }
                    .map { (customer, customerInvoices) ->
                        CustomerChartStats(
                            name = customer.second,
                            invoiceCount = customerInvoices.size,
                            billed = customerInvoices.fold(java.math.BigDecimal.ZERO) { total, invoice ->
                                total.add(invoice.totale)
                            },
                            collected = customerInvoices.filter { it.stato == "PAGATA" }
                                .fold(java.math.BigDecimal.ZERO) { total, invoice ->
                                    total.add(invoice.totale)
                                }
                        )
                    }
                    .sortedWith(compareByDescending<CustomerChartStats> { it.billed }.thenBy { it.name })
                    .take(10)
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
