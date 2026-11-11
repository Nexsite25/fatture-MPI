package com.pmi.fatture.service.migration;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class SqlSchemaAutoDetector {
    private static final Map<ImportDataset, List<String>> TABLE_ALIASES = Map.ofEntries(
            Map.entry(ImportDataset.CLIENTI, List.of("clienti", "customers", "clients")),
            Map.entry(ImportDataset.FORNITORI, List.of("fornitori", "suppliers", "vendors")),
            Map.entry(ImportDataset.PRODOTTI, List.of("prodotti", "products", "articoli", "items")),
            Map.entry(ImportDataset.FATTURE_VENDITA,
                    List.of("fatture", "invoices", "testata_fatture", "fatture_vendita")),
            Map.entry(ImportDataset.RIGHE_VENDITA,
                    List.of("righe_fattura", "invoice_lines", "righe_fatture", "dettaglio_fatture")),
            Map.entry(ImportDataset.FATTURE_ACQUISTO,
                    List.of("fatture_fornitori", "supplier_invoices", "acquisti",
                            "testata_fatture_fornitori")),
            Map.entry(ImportDataset.RIGHE_ACQUISTO,
                    List.of("righe_fatture_fornitori", "supplier_invoice_lines", "righe_acquisti",
                            "dettaglio_acquisti")),
            Map.entry(ImportDataset.DDT, List.of("documenti_trasporto", "ddt", "test_ddt")),
            Map.entry(ImportDataset.RIGHE_DDT, List.of("righe_documento_trasporto", "righ_ddt", "righe_ddt")),
            Map.entry(ImportDataset.ORDINI, List.of("preventivi_ordini", "ordini", "preventivi")),
            Map.entry(ImportDataset.RIGHE_ORDINI,
                    List.of("righe_preventivi_ordini", "righ_ordi", "righe_ordini")));

    private static final Map<ImportDataset, Map<String, List<String>>> FIELD_ALIASES = fieldAliases();

    private SqlSchemaAutoDetector() {
    }

    public static Optional<String> findTable(ImportDataset dataset, List<String> tables) {
        List<String> aliases = TABLE_ALIASES.getOrDefault(dataset, List.of(dataset.defaultTable()));
        for (String alias : aliases) {
            Optional<String> exact = tables.stream()
                    .filter(table -> normalize(table).equals(normalize(alias)))
                    .findFirst();
            if (exact.isPresent()) return exact;
        }
        return Optional.empty();
    }

    public static String findField(ImportDataset dataset, String target, List<String> columns) {
        Map<String, List<String>> aliases = FIELD_ALIASES.getOrDefault(dataset, Map.of());
        List<String> candidates = aliases.getOrDefault(target, List.of(target));
        for (String candidate : candidates) {
            Optional<String> exact = columns.stream()
                    .filter(column -> normalize(column).equals(normalize(candidate)))
                    .findFirst();
            if (exact.isPresent()) return exact.get();
        }
        return "";
    }

    private static String normalize(String value) {
        return value.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private static Map<ImportDataset, Map<String, List<String>>> fieldAliases() {
        Map<ImportDataset, Map<String, List<String>>> values = new java.util.EnumMap<>(Map.of(
                ImportDataset.CLIENTI, partyAliases("id_cliente", "codice_cliente"),
                ImportDataset.FORNITORI, partyAliases("id_fornitore", "codice_fornitore"),
                ImportDataset.PRODOTTI, Map.of(
                        "external_id", List.of("id", "id_prodotto", "codice"),
                        "codice", List.of("codice", "cod_articolo", "codice_articolo"),
                        "descrizione", List.of("descrizione", "articolo", "nome"),
                        "prezzo", List.of("prezzo", "prezzo_vendita", "prezzo_unitario"),
                        "unita_misura", List.of("unita_misura", "unita", "um"),
                        "attivo", List.of("attivo", "abilitato")),
                ImportDataset.FATTURE_VENDITA, Map.ofEntries(
                        Map.entry("external_id", List.of("id", "id_fattura")),
                        Map.entry("numero", List.of("numero", "num_fattura")),
                        Map.entry("anno", List.of("anno")),
                        Map.entry("data", List.of("data", "data_fattura")),
                        Map.entry("oggetto", List.of("oggetto", "causale")),
                        Map.entry("data_scadenza", List.of("data_scadenza", "scadenza")),
                        Map.entry("cliente_external_id",
                                List.of("cliente_id", "id_cliente", "codice_cliente")),
                        Map.entry("stato", List.of("stato")),
                        Map.entry("pagamento", List.of("pagamento", "metodo_pagamento")),
                        Map.entry("pagata_il", List.of("pagata_il", "data_pagamento")),
                        Map.entry("note", List.of("note"))),
                ImportDataset.RIGHE_VENDITA, lineAliases(),
                ImportDataset.FATTURE_ACQUISTO, Map.of(
                        "external_id", List.of("id", "id_fattura", "id_acquisto"),
                        "fornitore_external_id",
                        List.of("fornitore_id", "id_fornitore", "codice_fornitore"),
                        "numero", List.of("numero", "num_fattura"),
                        "data", List.of("data", "data_fattura"),
                        "totale", List.of("totale", "importo", "totale_importo"),
                        "metodo_pagamento", List.of("metodo_pagamento", "pagamento"),
                        "data_scadenza", List.of("data_scadenza", "scadenza"),
                        "pagata_il", List.of("pagata_il", "data_pagamento"),
                        "data_effettiva_pagamento", List.of("data_effettiva_pagamento"),
                        "note", List.of("note")),
                ImportDataset.RIGHE_ACQUISTO, lineAliases()));
        values.put(ImportDataset.DDT, Map.of(
                "external_id", List.of("id"),
                "tipo", List.of("tipo"),
                "serie", List.of("serie"),
                "numero", List.of("numero"),
                "anno", List.of("anno"),
                "data", List.of("data"),
                "cliente_external_id", List.of("cliente_id"),
                "causale", List.of("causale"),
                "note", List.of("note")));
        values.put(ImportDataset.RIGHE_DDT, Map.of(
                "ddt_external_id", List.of("ddt_id"),
                "descrizione", List.of("descrizione"),
                "quantita", List.of("quantita"),
                "prezzo_unitario", List.of("prezzo_unitario"),
                "sconto_percentuale", List.of("sconto_percentuale"),
                "aliquota_iva", List.of("aliquota_iva"),
                "natura_iva", List.of("natura_iva")));
        values.put(ImportDataset.ORDINI, Map.ofEntries(
                Map.entry("external_id", List.of("id")),
                Map.entry("categoria", List.of("categoria")),
                Map.entry("tipo", List.of("tipo")),
                Map.entry("serie", List.of("serie")),
                Map.entry("numero", List.of("numero")),
                Map.entry("anno", List.of("anno")),
                Map.entry("data", List.of("data")),
                Map.entry("cliente_external_id", List.of("cliente_id")),
                Map.entry("oggetto", List.of("oggetto")),
                Map.entry("stato", List.of("stato")),
                Map.entry("note", List.of("note"))));
        values.put(ImportDataset.RIGHE_ORDINI, Map.of(
                "documento_external_id", List.of("documento_id"),
                "descrizione", List.of("descrizione"),
                "quantita", List.of("quantita"),
                "prezzo_unitario", List.of("prezzo_unitario"),
                "sconto_percentuale", List.of("sconto_percentuale"),
                "aliquota_iva", List.of("aliquota_iva"),
                "natura_iva", List.of("natura_iva")));
        return Map.copyOf(values);
    }

    private static Map<String, List<String>> partyAliases(String idAlias, String codeAlias) {
        return Map.of(
                "external_id", List.of("id", idAlias, codeAlias),
                "ragione_sociale", List.of("ragione_sociale", "nome", "denominazione"),
                "piva", List.of("piva", "partita_iva", "partitaiva"),
                "cf", List.of("cf", "codice_fiscale"),
                "indirizzo", List.of("indirizzo"),
                "cap", List.of("cap"),
                "citta", List.of("citta", "comune"),
                "provincia", List.of("provincia", "prov"),
                "email", List.of("email", "e_mail"),
                "telefono", List.of("telefono", "tel"));
    }

    private static Map<String, List<String>> lineAliases() {
        return Map.of(
                "fattura_external_id", List.of("fattura_id", "fattura_fornitore_id", "id_padre",
                        "id_fattura", "testata_id", "acquisto_id"),
                "descrizione", List.of("descrizione", "articolo"),
                "quantita", List.of("quantita", "qta"),
                "prezzo_unitario", List.of("prezzo_unitario", "prezzo", "costo"),
                "sconto_percentuale", List.of("sconto_percentuale", "sconto"),
                "aliquota_iva", List.of("aliquota_iva", "iva"),
                "natura_iva", List.of("natura_iva", "codice_natura_iva", "natura"));
    }
}
