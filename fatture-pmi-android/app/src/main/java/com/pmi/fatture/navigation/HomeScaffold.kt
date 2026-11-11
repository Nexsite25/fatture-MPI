package com.pmi.fatture.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.CompositionLocalProvider
import com.pmi.fatture.data.DataMode
import com.pmi.fatture.ui.common.LocalWidthSizeClass
import com.pmi.fatture.ui.common.WidthSizeClass
import com.pmi.fatture.ui.common.widthSizeClass
import com.pmi.fatture.ui.theme.BrandBlue
import com.pmi.fatture.ui.theme.BrandCanvas
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandSeparator
import com.pmi.fatture.ui.theme.BrandSidebar
import com.pmi.fatture.ui.theme.BrandText
import kotlinx.coroutines.launch

private enum class Formato { TELEFONO, BARRA, LATERALE }

private fun formatoDa(width: WidthSizeClass): Formato = when (width) {
    WidthSizeClass.Compact -> Formato.TELEFONO
    WidthSizeClass.Medium -> Formato.BARRA
    WidthSizeClass.Expanded -> Formato.LATERALE
}

private data class Voce(
    val label: String,
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

private val voci = listOf(
    Voce("Panoramica", "Panoramica", "Riepilogo operativo dell'azienda.", Routes.DASHBOARD, Icons.Outlined.Home),
    Voce("Reportistica", "Analisi fatture", "Andamento mensile e classifica clienti per fatturato e tempi d'incasso.", Routes.REPORTISTICA, Icons.Outlined.Assessment),
    Voce("Clienti", "Clienti", "Anagrafiche, recapiti e dati fiscali dei clienti.", Routes.CLIENTI, Icons.Outlined.Person),
    Voce("Fornitori", "Fornitori", "Anagrafiche e documenti dei fornitori.", Routes.FORNITORI, Icons.Outlined.Store),
    Voce("Acquisti", "Fatture fornitore e pagamenti", "Fatture fornitori, scadenze e stato dei pagamenti.", Routes.ACQUISTI, Icons.Outlined.ShoppingCart),
    Voce("IVA e versamenti", "Riepilogo IVA e versamenti", "Aliquote, nature IVA e versamenti manuali per periodo.", Routes.IVA, Icons.Outlined.Percent),
    Voce("Prodotti e servizi", "Prodotti e servizi", "Catalogo prodotti e servizi con prezzi aggiornati.", Routes.PRODOTTI, Icons.Outlined.Inventory2),
    Voce("Fatture", "Fatture", "Emissioni, incassi, documenti e scadenze.", Routes.FATTURE, Icons.Outlined.Receipt),
    Voce("DDT", "Documenti di trasporto", "Documenti di trasporto in acquisto e vendita.", Routes.DDT, Icons.Outlined.LocalShipping),
    Voce("Preventivi / Ordini", "Preventivi / Ordini di acquisto", "Preventivi di vendita e ordini di acquisto.", Routes.COMMERCIALI, Icons.Outlined.Description),
    Voce("Importa DB", "Importa anagrafiche e storico dati", "Importa dati da database SQL/NoSQL, dump JSON e file TXT/CSV.", Routes.IMPORTA, Icons.Outlined.UploadFile),
    Voce("Impostazioni", "Impostazioni", "Dati aziendali, preferenze e configurazione email.", Routes.IMPOSTAZIONI, Icons.Outlined.Settings),
    Voce("Guida", "Guida", "Come usare l'applicazione.", Routes.GUIDA, Icons.Outlined.HelpOutline)
)

private val iconIdle = Color(0xFF3C3C43)

@Composable
fun HomeScaffold(
    nav: NavHostController,
    dataMode: DataMode,
    onLogout: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val currentEntry by nav.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val sectionRoute = when {
        currentRoute == null -> null
        currentRoute.startsWith("cliente_edit") -> Routes.CLIENTI
        currentRoute.startsWith("fattura_detail") || currentRoute == "fattura_new" -> Routes.FATTURE
        else -> currentRoute
    }
    val current = voci.firstOrNull { it.route == sectionRoute }
    val open: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sizeClass = widthSizeClass(maxWidth)
        val formato = formatoDa(sizeClass)
        CompositionLocalProvider(LocalWidthSizeClass provides sizeClass) {
            val pagina: @Composable () -> Unit = {
                Scaffold(containerColor = BrandCanvas) { padding ->
                    Row(Modifier.fillMaxSize().padding(padding)) {
                        if (formato == Formato.BARRA) {
                            BarraIcone(currentRoute, dataMode, open, onLogout)
                        } else if (formato == Formato.LATERALE) {
                            PannelloLaterale(currentRoute, dataMode, open, onLogout)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            Intestazione(
                                current = current,
                                dataMode = dataMode,
                                mostraMenu = formato == Formato.TELEFONO,
                                onMenu = { scope.launch { drawerState.open() } },
                                onGuida = { open(Routes.GUIDA) }
                            )
                            HorizontalDivider(color = BrandSeparator)
                            Box(Modifier.weight(1f).fillMaxWidth()) { content(PaddingValues(0.dp)) }
                        }
                    }
                }
            }
            if (formato == Formato.TELEFONO) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = BrandSidebar,
                            drawerShape = RoundedCornerShape(0.dp)
                        ) {
                            PannelloLaterale(currentRoute, dataMode, { route ->
                                scope.launch { drawerState.close() }
                                open(route)
                            }, onLogout, Modifier.fillMaxHeight().width(304.dp))
                        }
                    },
                    content = pagina
                )
            } else {
                pagina()
            }
        }
    }
}

@Composable
private fun Intestazione(
    current: Voce?,
    dataMode: DataMode,
    mostraMenu: Boolean,
    onMenu: () -> Unit,
    onGuida: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (mostraMenu) 4.dp else 22.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mostraMenu) {
            IconButton(onClick = onMenu) {
                Icon(Icons.Outlined.Menu, contentDescription = "Apri sezioni", tint = BrandText)
            }
        }
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                current?.title ?: "Fatturazione",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = BrandText,
                maxLines = 2
            )
            Text(
                current?.subtitle ?: if (dataMode == DataMode.REMOTE) "Collegato al server" else "Archivio locale",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 13.sp,
                color = BrandMuted
            )
        }
        IconButton(onClick = onGuida) {
            Icon(Icons.Outlined.HelpOutline, contentDescription = "Come si usa", tint = iconIdle)
        }
    }
}

@Composable
private fun BarraIcone(
    currentRoute: String?,
    dataMode: DataMode,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit
) {
    Column(
        Modifier.width(72.dp).fillMaxHeight().background(BrandSidebar).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("PMI", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = BrandText)
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            voci.forEach { voce ->
                val selected = voce.route == currentRoute ||
                    (currentRoute?.startsWith("cliente_edit") == true && voce.route == Routes.CLIENTI) ||
                    ((currentRoute?.startsWith("fattura_detail") == true || currentRoute == "fattura_new") &&
                        voce.route == Routes.FATTURE)
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) BrandBlue else Color.Transparent)
                        .clickable { onNavigate(voce.route) }
                        .semantics { contentDescription = voce.label },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        voce.icon,
                        contentDescription = voce.label,
                        tint = if (selected) Color.White else iconIdle,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        val exitLabel = if (dataMode == DataMode.REMOTE) "Archivio locale" else "Esci"
        IconButton(onClick = onLogout) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = exitLabel, tint = iconIdle)
        }
    }
}

@Composable
private fun PannelloLaterale(
    currentRoute: String?,
    dataMode: DataMode,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(BrandSidebar)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 16.dp)
    ) {
        Text("Fatture PMI", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BrandText, modifier = Modifier.padding(start = 10.dp))
        Text(
            if (dataMode == DataMode.REMOTE) "Server" else "Locale",
            fontSize = 11.sp,
            color = BrandMuted,
            modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 18.dp)
        )
        Text(
            "GESTIONE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF8E8E93),
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        voci.forEach { voce ->
            val selected = voce.route == currentRoute ||
                (currentRoute?.startsWith("cliente_edit") == true && voce.route == Routes.CLIENTI) ||
                ((currentRoute?.startsWith("fattura_detail") == true || currentRoute == "fattura_new") &&
                    voce.route == Routes.FATTURE)
            VoceRiga(voce.label, voce.icon, selected) { onNavigate(voce.route) }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = BrandSeparator)
        Spacer(Modifier.height(8.dp))
        VoceRiga(
            if (dataMode == DataMode.REMOTE) "Archivio locale" else "Esci",
            Icons.AutoMirrored.Outlined.Logout,
            false,
            onLogout
        )
    }
}

@Composable
private fun VoceRiga(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val foreground = if (selected) Color.White else iconIdle
    Row(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) BrandBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(16.dp))
        Text(label, color = if (selected) Color.White else BrandText, fontSize = 13.sp, maxLines = 1)
    }
}
