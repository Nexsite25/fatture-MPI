package com.pmi.fatture.service.fe;

import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.service.CompanyProfile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class FatturaPaValidator {
    private FatturaPaValidator() {
    }

    public static List<String> validate(Fattura fattura, Cliente cliente, CompanyProfile company) {
        List<String> errors = new ArrayList<>();
        if (company == null) {
            errors.add("Profilo aziendale non disponibile.");
            return errors;
        }
        if (company.vatNumber().isBlank() && company.fiscalCode().isBlank()) {
            errors.add("Impostare Partita IVA o Codice fiscale dell'azienda.");
        }
        if (company.address().isBlank() || company.postalCode().isBlank()
                || company.city().isBlank() || company.province().isBlank()) {
            errors.add("Completare indirizzo, CAP, città e provincia dell'azienda.");
        }
        if (company.regimeFiscale().isBlank() || company.regimeFiscale().length() != 4) {
            errors.add("Regime fiscale aziendale non valido (es. RF01).");
        }
        if (cliente == null) {
            errors.add("Cliente della fattura non trovato.");
            return errors;
        }
        if (cliente.ragioneSociale().isBlank()) {
            errors.add("Ragione sociale del cliente obbligatoria.");
        }
        if (cliente.piva().isBlank() && cliente.cf().isBlank()) {
            errors.add("Il cliente deve avere Partita IVA o Codice fiscale.");
        }
        if (cliente.indirizzo().isBlank() || cliente.cap().isBlank()
                || cliente.citta().isBlank() || cliente.provincia().isBlank()) {
            errors.add("Completare indirizzo, CAP, città e provincia del cliente.");
        }
        String codice = cliente.codiceDestinatarioEffettivo();
        if (codice.isBlank()) {
            errors.add("Impostare il codice destinatario SDI oppure la PEC del cliente.");
        } else if (codice.length() != 7) {
            errors.add("Il codice destinatario SDI deve avere 7 caratteri.");
        }
        if ("XXXXXXX".equals(codice) && cliente.pec().isBlank()) {
            errors.add("Per destinatario PA (XXXXXXX) è obbligatoria la PEC.");
        }
        if (fattura.getRighe() == null || fattura.getRighe().isEmpty()) {
            errors.add("La fattura deve contenere almeno una riga.");
        } else {
            int i = 1;
            for (RigaFattura riga : fattura.getRighe()) {
                if (riga.descrizione() == null || riga.descrizione().isBlank()) {
                    errors.add("Riga " + i + ": descrizione obbligatoria.");
                }
                if (riga.aliquotaIva() != null && riga.aliquotaIva().compareTo(BigDecimal.ZERO) == 0
                        && (riga.naturaIva() == null || riga.naturaIva().isBlank())) {
                    errors.add("Riga " + i + ": aliquota 0% richiede una natura IVA.");
                }
                i++;
            }
        }
        return errors;
    }

    public static void requireValid(Fattura fattura, Cliente cliente, CompanyProfile company) {
        List<String> errors = validate(fattura, cliente, company);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("\n", errors));
        }
    }
}
