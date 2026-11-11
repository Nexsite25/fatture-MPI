package com.pmi.fatture.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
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
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.login.LoginScreen
import com.pmi.fatture.ui.login.LoginViewModel
import com.pmi.fatture.ui.prodotti.ProdottiScreen
import com.pmi.fatture.ui.prodotti.ProdottiViewModel
import com.pmi.fatture.ui.impostazioni.ImpostazioniScreen
import com.pmi.fatture.ui.impostazioni.ImpostazioniViewModel
import com.pmi.fatture.ui.importa.ImportaScreen
import com.pmi.fatture.ui.importa.ImportaViewModel
import com.pmi.fatture.ui.guida.GuidaScreen
import com.pmi.fatture.ui.fornitori.FornitoriScreen
import com.pmi.fatture.ui.fornitori.FornitoriViewModel
import com.pmi.fatture.ui.licenza.LicenzaScreen
import com.pmi.fatture.ui.registri.DocumentiCommercialiScreen
import com.pmi.fatture.ui.registri.DdtScreen
import com.pmi.fatture.ui.registri.IvaScreen
import com.pmi.fatture.ui.registri.RegistriViewModel
import com.pmi.fatture.ui.reportistica.ReportisticaScreen
import com.pmi.fatture.ui.reportistica.ReportisticaViewModel
import kotlinx.coroutines.launch

object Routes {
    const val LOGIN = "login"
    const val LICENZA = "licenza"
    const val DASHBOARD = "dashboard"
    const val CLIENTI = "clienti"
    const val PRODOTTI = "prodotti"
    const val FORNITORI = "fornitori"
    const val FATTURE = "fatture"
    const val ACQUISTI = "acquisti"
    const val COMMERCIALI = "commerciali"
    const val DDT = "ddt"
    const val IVA = "iva"
    const val REPORTISTICA = "reportistica"
    const val IMPORTA = "importa"
    const val GUIDA = "guida"
    const val IMPOSTAZIONI = "impostazioni"
    const val FATTURA_DETAIL = "fattura_detail/{fatturaId}"
    fun fatturaDetail(id: Long) = "fattura_detail/$id"
    fun clienteEdit(id: Long) = "cliente_edit?clienteId=$id"
}

@Composable
fun NavGraph(app: FattureApp, nav: NavHostController) {
    val factory = remember { AppViewModelFactory.factory(app) }
    val token by app.session.token.collectAsState(initial = null)
    val baseUrl by app.session.baseUrl.collectAsState(initial = null)
    val dataMode by app.session.dataMode.collectAsState(initial = DataMode.REMOTE)
    val licenseKey by app.session.licenseKey.collectAsState(initial = null)
    val licensed = !licenseKey.isNullOrBlank()

    LaunchedEffect(token, baseUrl, dataMode, licensed) {
        if (!licensed) {
            if (nav.currentDestination?.route != Routes.LICENZA) {
                nav.navigate(Routes.LICENZA) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            return@LaunchedEffect
        }
        when (dataMode) {
            DataMode.LOCAL -> {
                if (nav.currentDestination?.route == Routes.LOGIN
                    || nav.currentDestination?.route == Routes.LICENZA
                ) {
                    nav.navigate(Routes.DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            DataMode.REMOTE -> {
                if (token != null && baseUrl != null) {
                    app.repository.api(token!!, baseUrl!!)
                    if (nav.currentDestination?.route == Routes.LOGIN
                        || nav.currentDestination?.route == Routes.LICENZA
                    ) {
                        nav.navigate(Routes.DASHBOARD) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                } else if (nav.currentDestination?.route != Routes.LOGIN
                    && nav.currentDestination?.route != Routes.LICENZA
                ) {
                    nav.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                } else if (nav.currentDestination?.route == Routes.LICENZA) {
                    nav.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val logout: () -> Unit = {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            if (dataMode == DataMode.REMOTE) {
                app.repository.startLocalMode()
                nav.navigate(Routes.DASHBOARD) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            } else {
                app.repository.logout()
                nav.navigate(Routes.LOGIN) { popUpTo(0) }
            }
        }
    }

    NavHost(navController = nav, startDestination = if (licensed) Routes.LOGIN else Routes.LICENZA) {

        page(Routes.LICENZA) {
            LicenzaScreen(app.repository) {
                nav.navigate(Routes.LOGIN) {
                    popUpTo(Routes.LICENZA) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        page(Routes.LOGIN) {
            val vm: LoginViewModel = viewModel(factory = factory)
            LoginScreen(vm) {
                nav.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        page("dashboard") {
            val vm: DashboardViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DashboardScreen(vm) }
            }
        }

        page(Routes.REPORTISTICA) {
            val vm: ReportisticaViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ReportisticaScreen(vm) }
            }
        }

        page("clienti") {
            val vm: ClientiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    ClientiScreen(vm,
                        onEdit = { nav.navigate(Routes.clienteEdit(it)) },
                        onNuovo = { nav.navigate(Routes.clienteEdit(-1)) })
                }
            }
        }

        page(
            route = "cliente_edit?clienteId={clienteId}",
            arguments = listOf(navArgument("clienteId") { type = NavType.LongType })
        ) { entry ->
            val clienteId = entry.arguments?.getLong("clienteId") ?: -1L
            val listEntry = remember(entry) { nav.getBackStackEntry(Routes.CLIENTI) }
            val clientiVm: ClientiViewModel = viewModel(viewModelStoreOwner = listEntry, factory = factory)
            val cliente: Cliente? = if (clienteId > 0)
                clientiVm.clienti.find { it.id == clienteId } else null
            var lookupFinished by remember(clienteId) { mutableStateOf(false) }
            if (clientiVm.loading) lookupFinished = false
            if (clienteId > 0 && cliente == null && !clientiVm.loading) {
                LaunchedEffect(clienteId) {
                    clientiVm.load()
                    lookupFinished = true
                }
            }
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (clienteId > 0 && cliente == null) {
                        if (!lookupFinished || clientiVm.loading) LoadingBox()
                        else ErrorText(clientiVm.error ?: "Cliente non trovato.")
                    } else {
                        ClienteEditScreen(
                            vm = clientiVm,
                            cliente = cliente,
                            onSaved = { nav.popBackStack() },
                            onBack = { nav.popBackStack() }
                        )
                    }
                }
            }
        }

        page("prodotti") {
            val vm: ProdottiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ProdottiScreen(vm) }
            }
        }

        page(Routes.FORNITORI) {
            val vm: FornitoriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { FornitoriScreen(vm) }
            }
        }

        page("fatture") {
            val vm: FattureViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    FattureScreen(vm,
                        onDetail = { nav.navigate(Routes.fatturaDetail(it)) },
                        onNuova = { nav.navigate("fattura_new") })
                }
            }
        }

        page("fattura_new") {
            val vm: FatturaEditViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    FatturaEditScreen(vm,
                        onSaved = { nav.navigate(Routes.fatturaDetail(it)) { popUpTo("fatture") } },
                        onBack = { nav.popBackStack() })
                }
            }
        }

        page(
            route = Routes.FATTURA_DETAIL,
            arguments = listOf(navArgument("fatturaId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("fatturaId") ?: 0L
            val vm: FatturaDetailViewModel = viewModel(factory = manualFactory {
                FatturaDetailViewModel(app.repository, id)
            })
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) {
                    FatturaDetailScreen(vm, onBack = { nav.popBackStack() })
                }
            }
        }

        page("acquisti") {
            val vm: AcquistiViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { AcquistiScreen(vm) }
            }
        }

        page(Routes.COMMERCIALI) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DocumentiCommercialiScreen(vm) }
            }
        }

        page(Routes.DDT) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { DdtScreen(vm) }
            }
        }

        page(Routes.IVA) {
            val vm: RegistriViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { IvaScreen(vm) }
            }
        }

        page(Routes.IMPOSTAZIONI) {
            val vm: ImpostazioniViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ImpostazioniScreen(vm) }
            }
        }

        page(Routes.IMPORTA) {
            val vm: ImportaViewModel = viewModel(factory = factory)
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { ImportaScreen(vm) }
            }
        }

        page(Routes.GUIDA) {
            HomeScaffold(nav, dataMode, onLogout = logout) { padding ->
                Box(Modifier.padding(padding)) { GuidaScreen() }
            }
        }
    }
}

private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 8 }
        },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = {
            fadeIn(tween(240)) + slideInHorizontally(tween(280)) { -it / 8 }
        },
        popExitTransition = {
            fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 }
        },
        content = content
    )
}
