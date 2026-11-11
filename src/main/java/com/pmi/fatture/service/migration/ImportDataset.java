package com.pmi.fatture.service.migration;

import java.util.List;

public enum ImportDataset {
    CLIENTI("Anagrafiche clienti", "clienti",
            List.of("external_id", "ragione_sociale", "piva", "cf", "indirizzo",
                    "cap", "citta", "provincia", "email", "telefono")),
    FORNITORI("Anagrafiche fornitori", "fornitori",
            List.of("external_id", "ragione_sociale", "piva", "cf", "indirizzo",
                    "cap", "citta", "provincia", "email", "telefono")),
    PRODOTTI("Prodotti e servizi", "prodotti",
            List.of("external_id", "codice", "descrizione", "prezzo", "unita_misura", "attivo")),
    FATTURE_VENDITA("Fatture attive", "fatture",
            List.of("external_id", "numero", "anno", "data", "oggetto", "data_scadenza",
                    "cliente_external_id", "stato", "pagamento", "pagata_il", "note")),
    RIGHE_VENDITA("Righe fatture attive", "righe_fattura",
            List.of("fattura_external_id", "descrizione", "quantita", "prezzo_unitario",
                    "sconto_percentuale", "aliquota_iva", "natura_iva")),
    FATTURE_ACQUISTO("Fatture passive", "fatture_fornitori",
            List.of("external_id", "fornitore_external_id", "numero", "data", "totale",
                    "metodo_pagamento", "data_scadenza", "pagata_il",
                    "data_effettiva_pagamento", "note")),
    RIGHE_ACQUISTO("Righe fatture passive", "righe_fatture_fornitori",
            List.of("fattura_external_id", "descrizione", "quantita", "prezzo_unitario",
                    "sconto_percentuale", "aliquota_iva", "natura_iva")),
    DDT("Documenti di trasporto", "documenti_trasporto",
            List.of("external_id", "tipo", "serie", "numero", "anno", "data",
                    "cliente_external_id", "causale", "note")),
    RIGHE_DDT("Righe DDT", "righe_documento_trasporto",
            List.of("ddt_external_id", "descrizione", "quantita", "prezzo_unitario",
                    "sconto_percentuale", "aliquota_iva", "natura_iva")),
    ORDINI("Preventivi e ordini", "preventivi_ordini",
            List.of("external_id", "categoria", "tipo", "serie", "numero", "anno", "data",
                    "cliente_external_id", "oggetto", "stato", "note")),
    RIGHE_ORDINI("Righe preventivi e ordini", "righe_preventivi_ordini",
            List.of("documento_external_id", "descrizione", "quantita", "prezzo_unitario",
                    "sconto_percentuale", "aliquota_iva", "natura_iva"));

    private final String label;
    private final String defaultTable;
    private final List<String> fields;

    ImportDataset(String label, String defaultTable, List<String> fields) {
        this.label = label;
        this.defaultTable = defaultTable;
        this.fields = fields;
    }

    public String label() { return label; }
    public String defaultTable() { return defaultTable; }
    public List<String> fields() { return fields; }

    public boolean isInvoice() {
        return this == FATTURE_VENDITA || this == FATTURE_ACQUISTO;
    }

    public boolean isLine() {
        return this == RIGHE_VENDITA || this == RIGHE_ACQUISTO || this == RIGHE_DDT || this == RIGHE_ORDINI;
    }

    public ImportDataset parentInvoice() {
        return switch (this) {
            case RIGHE_VENDITA -> FATTURE_VENDITA;
            case RIGHE_ACQUISTO -> FATTURE_ACQUISTO;
            case RIGHE_DDT -> DDT;
            case RIGHE_ORDINI -> ORDINI;
            default -> throw new IllegalStateException("Il dataset non è un dettaglio documento.");
        };
    }
}
