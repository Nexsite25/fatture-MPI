package com.pmi.fatture.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.pmi.fatture.data.DataMode
import com.pmi.fatture.ui.common.AppBackground
import com.pmi.fatture.ui.theme.BrandBlue
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandNavy
import com.pmi.fatture.ui.theme.BrandText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScaffold(
    nav: NavHostController,
    dataMode: DataMode,
    onLogout: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentEntry by nav.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val title = when (currentRoute) {
        Routes.DASHBOARD -> "Panoramica"
        Routes.REPORTISTICA -> "Reportistica"
        Routes.CLIENTI -> "Clienti"
        Routes.PRODOTTI -> "Prodotti e servizi"
        Routes.MAGAZZINO -> "Magazzino"
        Routes.FORNITORI -> "Fornitori"
        Routes.FATTURE -> "Fatture"
        Routes.ACQUISTI -> "Acquisti fornitori"
        Routes.COMMERCIALI -> "Preventivi e ordini"
        Routes.DDT -> "Documenti di trasporto"
        Routes.IVA -> "Gestione IVA"
        Routes.IMPOSTAZIONI -> "Impostazioni"
        else -> "Gestione aziendale"
    }

    val voci = listOf(
        Triple("Dashboard", Routes.DASHBOARD, Icons.Filled.Home),
        Triple("Reportistica", Routes.REPORTISTICA, Icons.Filled.Assessment),
        Triple("Clienti", Routes.CLIENTI, Icons.Filled.Person),
        Triple("Prodotti e servizi", Routes.PRODOTTI, Icons.Filled.Star),
        Triple("Magazzino", Routes.MAGAZZINO, Icons.Filled.Inventory2),
        Triple("Fornitori", Routes.FORNITORI, Icons.Filled.Person),
        Triple("Fatture", Routes.FATTURE, Icons.Filled.DateRange),
        Triple("Acquisti", Routes.ACQUISTI, Icons.Filled.ShoppingCart),
        Triple("Preventivi e ordini", Routes.COMMERCIALI, Icons.Filled.DateRange),
        Triple("Documenti di trasporto", Routes.DDT, Icons.Filled.DateRange),
        Triple("Gestione IVA", Routes.IVA, Icons.Filled.Assessment),
        Triple("Impostazioni", Routes.IMPOSTAZIONI, Icons.Filled.Settings)
    )

    val drawerContent: @Composable () -> Unit = {
        ModalDrawerSheet(
            drawerContainerColor = BrandNavy,
            drawerContentColor = Color.White,
            drawerShape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF122844), BrandNavy)
                        )
                    )
                    .padding(start = 22.dp, top = 30.dp, end = 18.dp, bottom = 20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .background(BrandBlue, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "FP",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Fatture PMI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "Gestione aziendale",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA9BAD4)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = if (dataMode == DataMode.LOCAL)
                            Color(0xFF1F3A2E) else Color(0xFF1A2F55),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            if (dataMode == DataMode.LOCAL) "Database locale"
                            else "Server cloud · HTTPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dataMode == DataMode.LOCAL)
                                Color(0xFF8FE0C2) else Color(0xFF9FC1FF),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF24344F))
            Spacer(Modifier.height(6.dp))
            voci.forEach { (titolo, rotta, icona) ->
                val selected = currentRoute == rotta
                NavigationDrawerItem(
                    label = { Text(titolo, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
                    icon = { Icon(icona, contentDescription = titolo) },
                    selected = selected,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = Color(0xFF1E3A67),
                        unselectedContainerColor = Color.Transparent,
                        selectedTextColor = Color.White,
                        unselectedTextColor = Color(0xFFB6C4D8),
                        selectedIconColor = Color(0xFF9FC1FF),
                        unselectedIconColor = Color(0xFF91A4C0)
                    ),
                    onClick = {
                        scope.launch { drawer.close() }
                        nav.navigate(rotta) {
                            popUpTo(Routes.DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            HorizontalDivider(color = Color(0xFF24344F), modifier = Modifier.padding(top = 8.dp))
            NavigationDrawerItem(
                label = {
                    Text(
                        if (dataMode == DataMode.REMOTE)
                            "Esci o passa a locale…" else "Esci / collega cloud"
                    )
                },
                icon = {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Esci o cambia archivio"
                    )
                },
                selected = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    unselectedTextColor = Color(0xFFB6C4D8),
                    unselectedIconColor = Color(0xFF91A4C0)
                ),
                onClick = {
                    scope.launch { drawer.close() }
                    onLogout()
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    BoxWithConstraints {
        val permanent = maxWidth >= 840.dp
        val scaffold: @Composable () -> Unit = {
            AppBackground {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        "Fatture PMI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandMuted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = BrandText,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            navigationIcon = {
                                if (!permanent) {
                                    IconButton(onClick = { scope.launch { drawer.open() } }) {
                                        Icon(Icons.Filled.Menu, "Apri navigazione", tint = BrandNavy)
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.White.copy(alpha = 0.92f),
                                titleContentColor = BrandText,
                                navigationIconContentColor = BrandNavy
                            )
                        )
                    },
                    containerColor = Color.Transparent,
                    content = content
                )
            }
        }
        if (permanent) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = scaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = drawerContent,
                content = scaffold
            )
        }
    }
}
