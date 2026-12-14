package com.pmi.fatture.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pmi.fatture.FattureApp
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.SessionManager
import com.pmi.fatture.ui.acquisti.AcquistiViewModel
import com.pmi.fatture.ui.clienti.ClientiViewModel
import com.pmi.fatture.ui.dashboard.DashboardViewModel
import com.pmi.fatture.ui.fatture.FatturaEditViewModel
import com.pmi.fatture.ui.fatture.FattureViewModel
import com.pmi.fatture.ui.login.LoginViewModel
import com.pmi.fatture.ui.prodotti.ProdottiViewModel
import com.pmi.fatture.ui.impostazioni.ImpostazioniViewModel
import com.pmi.fatture.ui.fornitori.FornitoriViewModel
import com.pmi.fatture.ui.magazzino.MagazzinoViewModel
import com.pmi.fatture.ui.registri.RegistriViewModel
import com.pmi.fatture.ui.reportistica.ReportisticaViewModel

object AppViewModelFactory {

    fun factory(app: FattureApp): ViewModelProvider.Factory = viewModelFactory {
        initializer { LoginViewModel(app.repository) }
        initializer { DashboardViewModel(app.repository) }
        initializer { ClientiViewModel(app.repository) }
        initializer { ProdottiViewModel(app.repository) }
        initializer { FattureViewModel(app.repository) }
        initializer { FatturaEditViewModel(app.repository) }
        initializer { AcquistiViewModel(app.repository) }
        initializer { ImpostazioniViewModel(app.repository) }
        initializer { FornitoriViewModel(app.repository) }
        initializer { MagazzinoViewModel(app.repository) }
        initializer { RegistriViewModel(app.repository) }
        initializer { ReportisticaViewModel(app.repository) }
    }
}

/** Helper per i ViewModel che non sono nel Factory (parametri dinamici). */
fun <T : ViewModel> manualFactory(creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM {
            @Suppress("UNCHECKED_CAST")
            return creator() as VM
        }
    }
