package com.pmi.fatture.service;

import com.pmi.fatture.config.AppConfig;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Gestisce l'attivazione della licenza.
 * - Attivazione online: richiede Internet; contatta il servizio di licenze configurato.
 * - Attivazione offline: chiavi dimostrative DEMO-XXXX, valide senza connessione.
 */
public class ActivationService {

    public enum Esito {OK, CHIAVE_NON_VALIDA, ERRORE_RETE, FORMATO_NON_VALIDO}

    public record Risultato(Esito esito, String messaggio) {
    }

    public static Risultato attivaOnline(String key) {
        if (key == null || key.isBlank()) {
            return new Risultato(Esito.FORMATO_NON_VALIDO, "Inserire una chiave di attivazione.");
        }
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(6)).build();
            String url = AppConfig.activationUrl() + "?key="
                    + URLEncoder.encode(key.trim(), StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null
                    && resp.body().toUpperCase().contains("OK")) {
                AppConfig.setActivated(key.trim());
                return new Risultato(Esito.OK, "Attivazione completata con successo. Grazie!");
            }
            return new Risultato(Esito.CHIAVE_NON_VALIDA,
                    "Chiave non valida o scaduta (risposta del server: " + resp.body() + ").");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Risultato(Esito.ERRORE_RETE, "Operazione interrotta.");
        } catch (Exception e) {
            return new Risultato(Esito.ERRORE_RETE,
                    "Impossibile contattare il server di attivazione: " + e.getMessage()
                            + "\nVerificare la connessione a Internet o usare l'attivazione offline.");
        }
    }

    public static Risultato attivaOffline(String key) {
        // Licenze dimostrative locali: DEMO-XXXX (nessuna connessione richiesta)
        if (key != null && key.trim().toUpperCase().matches("DEMO-[A-Z0-9]{4,12}")) {
            AppConfig.setActivated(key.trim());
            return new Risultato(Esito.OK, "Licenza dimostrativa attivata (modalità offline).");
        }
        return new Risultato(Esito.FORMATO_NON_VALIDO,
                "Chiave offline non valida. Formato atteso: DEMO-XXXX");
    }
}
