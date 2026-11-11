package com.pmi.fatture.ui.reportistica

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.MonthlyStats
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandText
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ReportisticaScreen(vm: ReportisticaViewModel) {
    LaunchedEffect(Unit) { vm.load() }
    if (vm.loading && vm.monthlyStats.isEmpty() && vm.customerStats.isEmpty()) {
        LoadingBox()
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, top = 18.dp, end = 16.dp, bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Reportistica",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrandText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Andamento del fatturato e incassi per anno e cliente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandMuted
                    )
                }
                ReportYearPicker(vm)
            }
        }
        if (vm.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        vm.error?.let { message ->
            item {
                Column {
                    ErrorText(message)
                    Button(onClick = vm::load) { Text("Riprova") }
                }
            }
        }
        item {
            MonthlyRevenueChart(vm.monthlyStats, vm.invoiceCount)
        }
        item {
            CustomerRevenueChart(vm.customerStats)
        }
    }
}

@Composable
private fun ReportYearPicker(vm: ReportisticaViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val currentYear = java.time.Year.now().value
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(vm.selectedYear.toString())
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (currentYear downTo currentYear - 9).forEach { year ->
                DropdownMenuItem(
                    text = { Text(year.toString()) },
                    onClick = {
                        expanded = false
                        vm.selectYear(year)
                    }
                )
            }
        }
    }
}

@Composable
private fun MonthlyRevenueChart(data: List<MonthlyStats>, invoiceCount: Int) {
    val billedColor = MaterialTheme.colorScheme.primary
    val collectedColor = Color(0xFF20A477)
    ReportCard {
        Text("Fatturato e incassato", style = MaterialTheme.typography.titleMedium,
            color = BrandText, fontWeight = FontWeight.Bold)
        Text("$invoiceCount fatture · importi IVA inclusa",
            style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        Spacer(Modifier.height(18.dp))
        Canvas(Modifier.fillMaxWidth().height(190.dp)) {
            val monthly = data.associateBy { it.mese }
            val maxValue = data.maxOfOrNull {
                maxOf(it.fatturato.toFloat(), it.incassato.toFloat())
            }?.coerceAtLeast(1f) ?: 1f
            val groupWidth = size.width / 12f
            val barWidth = groupWidth * .28f
            val chartHeight = size.height
            for (month in 1..12) {
                val values = monthly[month] ?: MonthlyStats(mese = month)
                val x = groupWidth * month
                val billedHeight = chartHeight * values.fatturato.toFloat().coerceAtLeast(0f) / maxValue
                val collectedHeight = chartHeight * values.incassato.toFloat().coerceAtLeast(0f) / maxValue
                if (billedHeight > 0f) drawRoundRect(
                    billedColor,
                    topLeft = Offset(x - barWidth - groupWidth * .04f, chartHeight - billedHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth, billedHeight.coerceAtLeast(2.dp.toPx())),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                )
                if (collectedHeight > 0f) drawRoundRect(
                    collectedColor,
                    topLeft = Offset(x + groupWidth * .04f, chartHeight - collectedHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth, collectedHeight.coerceAtLeast(2.dp.toPx())),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..12).forEach { month ->
                Text(
                    Month.of(month).getDisplayName(TextStyle.SHORT, Locale.ITALY)
                        .take(1).uppercase(Locale.ITALY),
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandMuted
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ChartLegend("Fatturato", billedColor)
            ChartLegend("Incassato", collectedColor)
        }
    }
}

@Composable
private fun CustomerRevenueChart(data: List<CustomerChartStats>) {
    val barColor = MaterialTheme.colorScheme.primary
    ReportCard {
        Text("Clienti per fatturato", style = MaterialTheme.typography.titleMedium,
            color = BrandText, fontWeight = FontWeight.Bold)
        Text("Classifica dei primi 10 clienti nell'anno selezionato.",
            style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        Spacer(Modifier.height(12.dp))
        if (data.isEmpty()) {
            Text("Nessuna fattura registrata per l'anno selezionato.",
                style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
        } else {
            val maximum = data.maxOf { it.billed }.toFloat().coerceAtLeast(1f)
            data.forEach { customer ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(customer.name, maxLines = 1,
                                style = MaterialTheme.typography.bodyMedium, color = BrandText)
                            val days = customer.lateDays ?: customer.paymentDays
                            val detail = buildString {
                                append("Incassato ${eur(customer.collected)}")
                                if (days != null) append(" · ${days.toPlainString()} gg")
                                if (customer.roles.isNotEmpty()) {
                                    append(" · ")
                                    append(customer.roles.joinToString { ruoloCliente(it) })
                                }
                            }
                            Text(detail, style = MaterialTheme.typography.labelSmall, color = BrandMuted)
                        }
                        Text(eur(customer.billed), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold, color = BrandText)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (customer.billed.toFloat() / maximum).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text("${customer.invoiceCount} fatture", style = MaterialTheme.typography.labelSmall,
                        color = BrandMuted)
                }
            }
        }
    }
}

private fun ruoloCliente(role: String): String = when (role) {
    "BEST_REVENUE" -> "miglior fatturato"
    "WORST_REVENUE" -> "minor fatturato"
    "BEST_PAYER" -> "miglior pagatore"
    "WORST_PAYER" -> "peggior pagatore"
    else -> role
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(10.dp).height(10.dp)) { drawCircle(color) }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrandMuted)
    }
}

@Composable
private fun ReportCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .75f)
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
    }
}
