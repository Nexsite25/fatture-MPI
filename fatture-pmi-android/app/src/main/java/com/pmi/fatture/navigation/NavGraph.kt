package com.pmi.fatture.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pmi.fatture.FattureApp
import com.pmi.fatture.data.DataMode
import com.pmi.fatture.data.model.Cliente
import com.pmi.fatture.ui.AppViewModelFactory
import com.pmi.fatture.ui.acquisti.AcquistiScreen
import com.pmi.fatture.ui.acquisti.AcquistiViewModel
import com.pmi.fatture.ui.clienti.ClienteEditScreen
import com.pmi.fatture.ui.clienti.ClientiScreen
import com.pmi.fatture.ui.clienti.ClientiViewModel
import com.pmi.fatture.ui.manualFactory
import com.pmi.fatture.ui.dashboard.DashboardScreen
import com.pmi.fatture.ui.dashboard.DashboardViewModel
import com.pmi.fatture.ui.fatture.FatturaDetailScreen
import com.pmi.fatture.ui.fatture.FatturaDetailViewModel
import com.pmi.fatture.ui.fatture.FatturaEditScreen
import com.pmi.fatture.ui.fatture.FatturaEditViewModel
import com.pmi.fatture.ui.fatture.FattureScreen
import com.pmi.fatture.ui.fatture.FattureViewModel
import com.pmi.fatture.ui.fatture.InvoicePreviewDraftStore
import com.pmi.fatture.ui.fatture.InvoicePreviewScreen
import com.pmi.fatture.ui.fatture.InvoicePreviewViewModel
import com.pmi.fatture.ui.login.LoginScreen
import com.pmi.fatture.ui.login.LoginViewModel
import com.pmi.fatture.ui.prodotti.ProdottiScreen
import com.pmi.fatture.ui.prodotti.ProdottiViewModel
import com.pmi.fatture.ui.impostazioni.ImpostazioniScreen
import com.pmi.fatture.ui.impostazioni.ImpostazioniViewModel
import com.pmi.fatture.ui.fornitori.FornitoriScreen
import com.pmi.fatture.ui.fornitori.FornitoriViewModel
import com.pmi.fatture.ui.magazzino.MagazzinoScreen
import com.pmi.fatture.ui.magazzino.MagazzinoViewModel
import com.pmi.fatture.ui.registri.DocumentiCommercialiScreen
import com.pmi.fatture.ui.registri.DdtScreen
import com.pmi.fatture.ui.registri.IvaScreen
import com.pmi.fatture.ui.registri.RegistriViewModel
import com.pmi.fatture.ui.reportistica.ReportisticaScreen
import com.pmi.fatture.ui.reportistica.ReportisticaViewModel
import kotlinx.coroutines.launch

object Routes {
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val CLIENTI = "clienti"
    const val PRODOTTI = "prodotti"
    const val MAGAZZINO = "magazzino"
    const val FORNITORI = "fornitori"
    const val FATTURE = "fatture"
    const val ACQUISTI = "acquisti"
    const val COMMERCIALI = "commerciali"
    const val DDT = "ddt"
    const val IVA = "iva"
    const val REPORTISTICA = "reportistica"
    const val IMPOSTAZIONI = "impostazioni"
    const val FATTURA_DETAIL = "fattura_detail/{fatturaId}"
    const val FATTURA_PREVIEW = "fattura_preview/{fatturaId}"
    fun fatturaDetail(id: Long) = "fattura_detail/$id"
    fun fatturaPreview(id: Long) = "fattura_preview/$id"
    fun fatturaPreviewDraft() = "fattura_preview/-1"
    fun clienteEdit(id: Long) = "cliente_edit?clienteId=$id"
}

@Composable
fun NavGraph(app: FattureApp, nav: NavHostController) {
    val factory = remember { AppViewModelFactory.factory(app) }
    val token by app.session.token.collectAsState(initial = null)
    val baseUrl by app.session.baseUrl.collectAsState(initial = null)
    // null finché DataStore non emette: evita flash login con default REMOTE a cold start.
    val dataMode by app.session.dataMode.collectAsState(initial = null)

    LaunchedEffect(token, baseUrl, dataMode) {
        val mode = dataMode ?: return@LaunchedEffect
        when (mode) {
            DataMode.LOCAL -> {
                if (nav.currentDestination?.route == Routes.LOGIN) {
                    nav.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            DataMode.REMOTE -> {
                if (token != null && baseUrl != null) {
                    app.repository.api(token!!, baseUrl!!)
                    if (nav.currentDestination?.route == Routes.LOGIN) {
                        nav.navigate(Routes.DASHBOARD) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                } else if (nav.currentDestination?.route != Routes.LOGIN) {
                    nav.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }
    val effectiveMode = dataMode ?: DataMode.REMOTE

    val scope = rememberCoroutineScope()
    var showLogoutDialog by remember { mutableStateOf(false) }

    val goLocal: () -> Unit = {
        scope.launch {
            app.repository.startLocalMode()
            nav.navigate(Routes.DASHBOARD) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    val clearSession: () -> Unit = {
        scope.launch {
            app.repository.logout()
            nav.navigate(Routes.LOGIN) { popUpTo(0) }
        }
    }
    val logout: () -> Unit = {
        if (effectiveMode == DataMode.REMOTE) {
            showLogoutDialog = true
        } else {
            clearSession()
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Uscita") },
            text = {
                Text(
                    "Puoi passare all'archivio locale mantenendo le credenziali cloud, " +
                        "oppure uscire cancellando il token API salvato."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    goLocal()
                }) { Text("Passa a locale") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    clearSession()
                }) { Text("Esci e cancella token") }
            }
        )
    }

    NavHost(navController = nav, startDestination = Routes.LOGIN) {

        composable(Routes.LOGIN) {
            val vm: LoginViewModel = viewModel(factory = factory)
            LoginScreen(vm) {
                nav.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        composable("dashboard") {
            val vm: DashboardViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DashboardScreen(vm, effectiveMode) }
            }
        }

        composable(Routes.REPORTISTICA) {
            val vm: ReportisticaViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ReportisticaScreen(vm) }
            }
        }

        composable("clienti") {
            val vm: ClientiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    ClientiScreen(vm,
                        onEdit = { nav.navigate(Routes.clienteEdit(it)) },
                        onNuovo = { nav.navigate(Routes.clienteEdit(-1)) })
                }
            }
        }

        composable(
            route = "cliente_edit?clienteId={clienteId}",
            arguments = listOf(navArgument("clienteId") { type = NavType.LongType })
        ) { entry ->
            val clienteId = entry.arguments?.getLong("clienteId") ?: -1L
            val clientiVm: ClientiViewModel = viewModel(factory = factory)
            if (clientiVm.clienti.isEmpty()) LaunchedEffect(Unit) { clientiVm.load() }
            val cliente: Cliente? = if (clienteId > 0)
                clientiVm.clienti.find { it.id == clienteId } else null
            ClienteEditScreen(
                vm = clientiVm,
                cliente = cliente,
                onSaved = { nav.popBackStack() },
                onBack = { nav.popBackStack() }
            )
        }

        composable("prodotti") {
            val vm: ProdottiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ProdottiScreen(vm) }
            }
        }

        composable(Routes.MAGAZZINO) {
            val vm: MagazzinoViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { MagazzinoScreen(vm) }
            }
        }

        composable(Routes.FORNITORI) {
            val vm: FornitoriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { FornitoriScreen(vm) }
            }
        }

        composable("fatture") {
            val vm: FattureViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    FattureScreen(
                        vm,
                        onDetail = { nav.navigate(Routes.fatturaDetail(it)) },
                        onNuova = { nav.navigate("fattura_new") },
                        isRemote = effectiveMode == DataMode.REMOTE,
                        onPreview = { nav.navigate(Routes.fatturaPreview(it)) }
                    )
                }
            }
        }

        composable("fattura_new") {
            val vm: FatturaEditViewModel = viewModel(factory = factory)
            FatturaEditScreen(
                vm,
                onSaved = { nav.navigate(Routes.fatturaDetail(it)) { popUpTo("fatture") } },
                onBack = { nav.popBackStack() },
                onPreview = { nav.navigate(Routes.fatturaPreviewDraft()) }
            )
        }

        composable(
            route = Routes.FATTURA_DETAIL,
            arguments = listOf(navArgument("fatturaId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("fatturaId") ?: 0L
            val vm: FatturaDetailViewModel = viewModel(factory = manualFactory {
                FatturaDetailViewModel(app.repository, id)
            })
            FatturaDetailScreen(
                vm,
                onBack = { nav.popBackStack() },
                onPreview = { nav.navigate(Routes.fatturaPreview(id)) }
            )
        }

        composable(
            route = Routes.FATTURA_PREVIEW,
            arguments = listOf(navArgument("fatturaId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("fatturaId") ?: 0L
            val draft = if (id < 0) InvoicePreviewDraftStore.take() else null
            val vm: InvoicePreviewViewModel = viewModel(
                key = "preview-$id-${draft?.hashCode() ?: 0}",
                factory = manualFactory {
                    InvoicePreviewViewModel(app.repository, id, draft)
                }
            )
            InvoicePreviewScreen(vm, onBack = { nav.popBackStack() })
        }

        composable("acquisti") {
            val vm: AcquistiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { AcquistiScreen(vm) }
            }
        }

        composable(Routes.COMMERCIALI) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DocumentiCommercialiScreen(vm) }
            }
        }

        composable(Routes.DDT) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DdtScreen(vm) }
            }
        }

        composable(Routes.IVA) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { IvaScreen(vm) }
            }
        }

        composable(Routes.IMPOSTAZIONI) {
            val vm: ImpostazioniViewModel = viewModel(factory = factory)
            HomeScaffold(nav, effectiveMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ImpostazioniScreen(vm) }
            }
        }
    }
}
