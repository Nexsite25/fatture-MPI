package com.pmi.fatture.ui.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.DataMode
import com.pmi.fatture.data.model.DashboardStats
import com.pmi.fatture.data.model.DashboardSummary
import com.pmi.fatture.data.model.MonthlyStats
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.SectionCard
import com.pmi.fatture.ui.common.StatCard
import com.pmi.fatture.ui.common.UiState
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.BrandBlue
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandNavy
import com.pmi.fatture.ui.theme.BrandText
import com.pmi.fatture.ui.theme.StatAmber
import com.pmi.fatture.ui.theme.StatAmberText
import com.pmi.fatture.ui.theme.StatBlue
import com.pmi.fatture.ui.theme.StatGreen
import com.pmi.fatture.ui.theme.StatGreenText
import com.pmi.fatture.ui.theme.StatPurple
import com.pmi.fatture.ui.theme.StatPurpleText
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DashboardScreen(vm: DashboardViewModel, dataMode: DataMode) {
    LaunchedEffect(Unit) { vm.load() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupToSave by remember { mutableStateOf<File?>(null) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var restoreConfirmText by remember { mutableStateOf("") }
    var backupBusy by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/sql")
    ) { uri ->
        val file = backupToSave
        backupToSave = null
        if (uri == null || file == null) {
            file?.delete()
            backupBusy = false
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            file.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("Impossibile aprire il file di destinazione.")
                    }
                    backupStatus = "Backup esportato correttamente."
                } catch (e: Exception) {
                    backupStatus = e.message ?: "Impossibile salvare il backup."
                } finally {
                    file.delete()
                    backupBusy = false
                }
            }
        }
    }
    val chooseBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreUri = uri
            confirmRestore = true
        }
    }

    val uiState by vm.uiState.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val data = (uiState as? UiState.Success)?.data
    val stats = data?.stats
    if (stats == null) {
        if (uiState is UiState.Error) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                ErrorText((uiState as UiState.Error).message)
                Button(onClick = vm::load, modifier = Modifier.padding(start = 16.dp)) {
                    Text("Riprova")
                }
            }
        } else {
            LoadingBox()
        }
        return
    }
    val summary = data?.summary
    val isLoading = uiState is UiState.Loading || refreshing

    val percent = if (stats.fatturato.signum() == 0) BigDecimal.ZERO else
        stats.incassato.multiply(BigDecimal("100"))
            .divide(stats.fatturato, 1, RoundingMode.HALF_UP)
    val percentLabel = "${percent.stripTrailingZeros().toPlainString()}%"

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrowLayout = maxWidth < 420.dp
        val singleColumnMetrics = maxWidth < 360.dp
        val horizontalPadding = if (singleColumnMetrics) 12.dp else 16.dp
        val listState = rememberLazyListState()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = horizontalPadding, top = 18.dp, end = horizontalPadding, bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "dashboard-header") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(BrandNavy, BrandBlue)),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (narrowLayout) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Rendimento aziendale",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Fatture, incassi e indicatori dell’anno selezionato.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            YearPicker(vm)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Rendimento aziendale",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    "Fatture, incassi e indicatori dell’anno selezionato.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                            YearPicker(vm)
                        }
                    }
                    if (isLoading) {
                        LinearProgressIndicator(
                            Modifier.fillMaxWidth(),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                }
            }
            if (summary != null) {
                item(key = "dashboard-ops") {
                    OperativitaCard(summary)
                }
            }
            item(key = "dashboard-metrics") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (singleColumnMetrics) {
                        StatCard(
                            "Fatturato",
                            eur(stats.fatturato),
                            Modifier.fillMaxWidth(),
                            background = StatBlue,
                            icon = Icons.Filled.AccountBalanceWallet
                        )
                        StatCard(
                            "Incassato",
                            eur(stats.incassato),
                            Modifier.fillMaxWidth(),
                            background = StatGreen,
                            valueColor = StatGreenText,
                            icon = Icons.Filled.Payments
                        )
                        StatCard(
                            "Riscossione",
                            percentLabel,
                            Modifier.fillMaxWidth(),
                            background = StatPurple,
                            valueColor = StatPurpleText,
                            icon = Icons.Filled.Percent
                        )
                        StatCard(
                            "Fatture emesse",
                            stats.fattureAnno.toString(),
                            Modifier.fillMaxWidth(),
                            background = StatAmber,
                            valueColor = StatAmberText,
                            icon = Icons.Filled.ReceiptLong
                        )
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatCard(
                                "Fatturato",
                                eur(stats.fatturato),
                                Modifier.weight(1f),
                                background = StatBlue,
                                icon = Icons.Filled.AccountBalanceWallet
                            )
                            StatCard(
                                "Incassato",
                                eur(stats.incassato),
                                Modifier.weight(1f),
                                background = StatGreen,
                                valueColor = StatGreenText,
                                icon = Icons.Filled.Payments
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatCard(
                                "Riscossione",
                                percentLabel,
                                Modifier.weight(1f),
                                background = StatPurple,
                                valueColor = StatPurpleText,
                                icon = Icons.Filled.Percent
                            )
                            StatCard(
                                "Fatture emesse",
                                stats.fattureAnno.toString(),
                                Modifier.weight(1f),
                                background = StatAmber,
                                valueColor = StatAmberText,
                                icon = Icons.Filled.ReceiptLong
                            )
                        }
                    }
                }
            }
            item(key = "dashboard-monthly-chart") {
                MonthlyChartCard(data?.monthlyStats.orEmpty())
            }
            item(key = "dashboard-indicators") {
                IndicatorCard(stats, percent.toFloat())
            }
            (uiState as? UiState.Error)?.message?.let { message ->
                item(key = "dashboard-error") {
                    Column {
                        ErrorText(message)
                        Button(onClick = vm::load) { Text("Riprova statistiche") }
                    }
                }
            }
            item(key = "database-backup") {
                DatabaseBackupCard(
                    dataMode = dataMode,
                    busy = backupBusy,
                    status = backupStatus,
                    onExport = {
                        if (backupBusy) return@DatabaseBackupCard
                        backupBusy = true
                        backupStatus = "Creazione del backup in corso…"
                        scope.launch {
                            val dir = context.noBackupFilesDir
                            dir.mkdirs()
                            val file = File(
                                dir,
                                "fatturazione-backup-${System.currentTimeMillis()}.sql"
                            )
                            try {
                                vm.exportDatabaseBackup(file)
                                backupToSave = file
                                saveBackup.launch(file.name)
                            } catch (e: Exception) {
                                file.delete()
                                backupStatus = e.message ?: "Impossibile creare il backup."
                                backupBusy = false
                            }
                        }
                    },
                    onImport = {
                        chooseBackup.launch(arrayOf(
                            "application/sql", "application/x-sql", "text/plain", "application/octet-stream"
                        ))
                    }
                )
            }
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = {
                confirmRestore = false
                restoreUri = null
                restoreConfirmText = ""
            },
            title = { Text("Ripristinare il database remoto?") },
            text = {
                Column {
                    Text(
                        "Questa operazione sostituisce l'intero database sul server desktop. "
                            + "Prima verrà creata una copia automatica. "
                            + "Per confermare digita RIPRISTINA."
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = restoreConfirmText,
                        onValueChange = { restoreConfirmText = it },
                        label = { Text("Conferma") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restoreConfirmText.trim() == "RIPRISTINA" && !backupBusy,
                    onClick = {
                        val uri = restoreUri
                        confirmRestore = false
                        restoreUri = null
                        restoreConfirmText = ""
                        if (uri == null || backupBusy) return@Button
                        backupBusy = true
                        backupStatus = "Ripristino in corso…"
                        scope.launch {
                            val dir = context.noBackupFilesDir
                            dir.mkdirs()
                            val file = File(dir, "fatturazione-ripristino-${System.currentTimeMillis()}.sql")
                            try {
                                withContext(Dispatchers.IO) {
                                    context.contentResolver.openInputStream(uri)?.use { input ->
                                        file.outputStream().use { output -> input.copyTo(output) }
                                    } ?: error("Impossibile leggere il file selezionato.")
                                }
                                val result = vm.restoreDatabaseBackup(file)
                                backupStatus = "Ripristino completato. Copia automatica: " +
                                    (result["automaticBackup"] ?: "creata sul server")
                                vm.load()
                            } catch (e: Exception) {
                                backupStatus = e.message ?: "Impossibile ripristinare il database."
                            } finally {
                                file.delete()
                                backupBusy = false
                            }
                        }
                    }
                ) {
                    Text("Ripristina")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmRestore = false
                    restoreUri = null
                    restoreConfirmText = ""
                }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
private fun DatabaseBackupCard(
    dataMode: DataMode,
    busy: Boolean,
    status: String?,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    SectionCard(
        title = "Backup database",
        subtitle = "Esporta un file SQL o ripristina un backup sul server desktop collegato."
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onExport,
                enabled = dataMode == DataMode.REMOTE && !busy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Esporta")
            }
            OutlinedButton(
                onClick = onImport,
                enabled = dataMode == DataMode.REMOTE && !busy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Importa")
            }
        }
        if (busy) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (dataMode == DataMode.LOCAL) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Collegati al server desktop per gestire il suo database.",
                style = MaterialTheme.typography.bodySmall,
                color = BrandMuted
            )
        }
        status?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        }
    }
}

@Composable
private fun OperativitaCard(summary: DashboardSummary) {
    SectionCard(title = "Operatività (cloud)") {
        IndicatorRow("Da incassare (mese)", eur(summary.daIncassare))
        IndicatorRow("Fatturato mese", eur(summary.fatturatoMese))
        IndicatorRow("Incassato mese", eur(summary.incassatoMese))
        IndicatorRow("Ordini in attesa", summary.ordiniInAttesa.toString())
        IndicatorRow("Preventivi in scadenza", summary.preventiviInScadenza.toString())
        IndicatorRow("DDT da fatturare", summary.ddtDaFatturare.toString())
    }
}

@Composable
private fun YearPicker(vm: DashboardViewModel) {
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
private fun MonthlyChartCard(data: List<MonthlyStats>) {
    val billedColor = MaterialTheme.colorScheme.primary
    val paidColor = Color(0xFF20A477)
    val monthlyStats = remember(data) { data.associateBy { it.mese } }
    val maximum = remember(data) {
        data.maxOfOrNull {
            maxOf(it.fatturato.toFloat(), it.incassato.toFloat())
        }?.coerceAtLeast(1f) ?: 1f
    }
    SectionCard(
        title = "Andamento mensile",
        subtitle = "Fatturato e incassato, IVA inclusa"
    ) {
        Canvas(Modifier.fillMaxWidth().height(126.dp)) {
            val groupWidth = size.width / 12f
            val barWidth = groupWidth * 0.27f
            val chartHeight = size.height - 4.dp.toPx()
            for (month in 1..12) {
                val stats = monthlyStats[month] ?: MonthlyStats(mese = month)
                val x = (month - 1) * groupWidth
                val billedHeight = chartHeight * stats.fatturato.toFloat() / maximum
                val paidHeight = chartHeight * stats.incassato.toFloat() / maximum
                if (stats.fatturato.signum() > 0) {
                    drawRoundRect(
                        color = billedColor,
                        topLeft = Offset(x + groupWidth * 0.18f, chartHeight - billedHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, billedHeight.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    )
                }
                if (stats.incassato.signum() > 0) {
                    drawRoundRect(
                        color = paidColor,
                        topLeft = Offset(x + groupWidth * 0.55f, chartHeight - paidHeight),
                        size = androidx.compose.ui.geometry.Size(barWidth, paidHeight.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    )
                }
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
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ChartLegend("Fatturato", billedColor)
            ChartLegend("Incassato", paidColor)
        }
    }
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.width(10.dp).height(10.dp)) {
            drawCircle(color)
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrandMuted)
    }
}

@Composable
private fun IndicatorCard(stats: DashboardStats, collectionPercent: Float) {
    SectionCard(title = "Altri indicatori") {
        IndicatorRow("Da incassare", eur(stats.fatturato.subtract(stats.incassato)))
        IndicatorRow("Fatture aperte", stats.fattureAperte.toString())
        IndicatorRow("Clienti registrati", stats.clienti.toString())
        IndicatorRow("Da pagare fornitori", eur(stats.daPagareFornitori))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Incassi sul fatturato",
                style = MaterialTheme.typography.labelMedium,
                color = BrandMuted
            )
            Text(
                "${collectionPercent.toInt().coerceIn(0, 100)}%",
                style = MaterialTheme.typography.labelMedium,
                color = BrandText,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(7.dp))
        LinearProgressIndicator(
            progress = { (collectionPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Valori delle fatture IVA inclusa; non rappresentano l'utile netto.",
            style = MaterialTheme.typography.bodySmall,
            color = BrandMuted
        )
    }
}

@Composable
private fun IndicatorRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = BrandText,
            fontWeight = FontWeight.SemiBold
        )
    }
}
