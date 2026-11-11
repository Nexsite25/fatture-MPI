package com.pmi.fatture.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.DashboardSummary
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandText
import com.pmi.fatture.ui.theme.StatAmber
import com.pmi.fatture.ui.theme.StatAmberText
import com.pmi.fatture.ui.theme.StatBlue
import com.pmi.fatture.ui.theme.StatGreen
import com.pmi.fatture.ui.theme.StatGreenText
import com.pmi.fatture.ui.theme.StatPurple
import com.pmi.fatture.ui.theme.StatPurpleText

@Composable
fun DashboardScreen(vm: DashboardViewModel) {
    LaunchedEffect(Unit) { vm.load() }
    val summary = vm.summary

    if (summary == null) {
        if (vm.loading && vm.error == null) {
            LoadingBox()
        } else {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                ErrorText(vm.error ?: "Riepilogo non disponibile.")
                Button(
                    onClick = vm::load,
                    enabled = !vm.loading,
                    modifier = Modifier.padding(start = 16.dp).heightIn(min = 48.dp)
                ) {
                    Text("Riprova")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Riepilogo operativo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrandText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Indicatori aggiornati in base ai documenti registrati.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandMuted
                )
            }
        }
        item {
            if (vm.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            SummaryCards(summary)
        }
        item {
            SummaryNote()
        }
        vm.error?.let { message ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErrorText(message)
                    Button(onClick = vm::load, enabled = !vm.loading,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Riprova aggiornamento")
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCards(summary: DashboardSummary) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth < 310.dp -> 1
            maxWidth >= 700.dp -> 3
            else -> 2
        }
        val gap = 10.dp
        val cards = listOf(
            SummaryMetric(
                "Fatturato del mese",
                eur(summary.fatturatoMese),
                "Al netto delle note di credito",
                StatBlue,
                MaterialTheme.colorScheme.primary
            ),
            SummaryMetric(
                "Incassato nel mese",
                eur(summary.incassatoMese),
                "Pagamenti registrati nel mese",
                StatGreen,
                StatGreenText
            ),
            SummaryMetric(
                "Da incassare",
                eur(summary.daIncassare),
                "Fatture ancora emesse",
                StatAmber,
                StatAmberText
            ),
            SummaryMetric(
                "IVA su vendite incassate",
                eur(summary.ivaIncassata),
                "Al netto delle note di credito",
                StatPurple,
                StatPurpleText
            ),
            SummaryMetric(
                "Ordini in attesa",
                summary.ordiniInAttesa.toString(),
                "Ordini di acquisto non evasi",
                StatBlue,
                MaterialTheme.colorScheme.primary
            ),
            SummaryMetric(
                "Preventivi in scadenza",
                summary.preventiviInScadenza.toString(),
                "Scadono entro i prossimi 30 giorni",
                StatAmber,
                StatAmberText
            ),
            SummaryMetric(
                "DDT da fatturare",
                summary.ddtDaFatturare.toString(),
                "Documenti di vendita senza fattura",
                StatGreen,
                StatGreenText
            )
        )

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            cards.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    row.forEach { metric ->
                        SummaryMetricCard(metric, Modifier.weight(1f))
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private data class SummaryMetric(
    val title: String,
    val value: String,
    val caption: String,
    val background: Color,
    val accent: Color
)

@Composable
private fun SummaryMetricCard(metric: SummaryMetric, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.heightIn(min = 128.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = metric.background),
        border = BorderStroke(1.dp, metric.accent.copy(alpha = 0.35f))
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                metric.title,
                style = MaterialTheme.typography.labelLarge,
                color = BrandText,
                fontWeight = FontWeight.Medium
            )
            Text(
                metric.value,
                style = MaterialTheme.typography.titleLarge,
                color = metric.accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                metric.caption,
                style = MaterialTheme.typography.labelSmall,
                color = BrandMuted
            )
        }
    }
}

@Composable
private fun SummaryNote() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F8FB)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            "IVA calcolata sulle fatture di vendita pagate nel mese. " +
                "Versamenti fiscali e IVA sugli acquisti non sono registrati.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodySmall,
            color = BrandMuted
        )
    }
}
