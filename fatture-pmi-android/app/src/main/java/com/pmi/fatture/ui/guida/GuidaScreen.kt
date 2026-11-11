package com.pmi.fatture.ui.guida

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.common.ContentWidth
import com.pmi.fatture.ui.theme.BrandMuted
import com.pmi.fatture.ui.theme.BrandText

private data class Voce(val titolo: String, val testo: String)

private val voci = listOf(
    Voce(
        "Per iniziare",
        "Sul telefono apri il menu laterale; su tablet trovi le sezioni nella barra a sinistra. " +
            "Puoi lavorare in archivio locale o collegarti al gestionale desktop via HTTPS e token."
    ),
    Voce(
        "Panoramica e reportistica",
        "La panoramica mostra i KPI del mese. La reportistica analizza andamento mensile e clienti."
    ),
    Voce(
        "Fatture",
        "Emissione, incasso e scadenze. Una fattura già emessa non si modifica: Duplica ne crea una copia. " +
            "PDF ed email funzionano in locale e in cloud. Su tablet elenco e dettaglio restano affiancati."
    ),
    Voce(
        "DDT e note di credito",
        "I DDT si creano, duplicano, collegano a fattura e possono generare fattura o nota di credito " +
            "(righe/quantità entro il residuo). Allegati fino a 10 MB."
    ),
    Voce(
        "Preventivi e ordini",
        "Si compilano, duplicano, esportano in PDF/Excel e si convertono in DDT o fattura."
    ),
    Voce(
        "Importa DB",
        "In cloud puoi inviare dump .sql. In locale puoi importare CSV/TXT clienti o prodotti e JSON clienti."
    ),
    Voce(
        "Impostazioni",
        "Dati aziendali, logo/firma, layout PDF, SMTP, licenza e profili cloud multipli."
    )
)

@Composable
fun GuidaScreen() {
    ContentWidth {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Ogni scheda spiega una voce del programma e quando usarla.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandMuted
            )
            voci.forEach { voce ->
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(voce.titolo, fontWeight = FontWeight.SemiBold, color = BrandText)
                        Text(voce.testo, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
                    }
                }
            }
        }
    }
}
