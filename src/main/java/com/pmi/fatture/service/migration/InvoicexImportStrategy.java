package com.pmi.fatture.service.migration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

public final class InvoicexImportStrategy implements ImportStrategy {
    private static final Map<String, List<String>> PARTY_ALIASES = Map.ofEntries(
            Map.entry("ragione_sociale", List.of("ragione_sociale", "nome", "denominazione")),
            Map.entry("piva", List.of("piva", "partita_iva")),
            Map.entry("cf", List.of("cf", "codice_fiscale")),
            Map.entry("indirizzo", List.of("indirizzo")),
            Map.entry("cap", List.of("cap")),
            Map.entry("citta", List.of("citta", "comune")),
            Map.entry("provincia", List.of("provincia", "prov")),
            Map.entry("email", List.of("email")),
            Map.entry("telefono", List.of("telefono", "tel")));
    private static final Map<ImportDataset, Map<String, String>> TABLES = Map.of(
            ImportDataset.CLIENTI, Map.of("table", "clienti"),
            ImportDataset.FORNITORI, Map.of("table", "fornitori"),
            ImportDataset.PRODOTTI, Map.of("table", "articoli"),
            ImportDataset.FATTURE_VENDITA, Map.of("table", "testata_fatture"),
            ImportDataset.RIGHE_VENDITA, Map.of("table", "righe_fatture"),
            ImportDataset.FATTURE_ACQUISTO, Map.of("table", "testata_fatture_fornitori"),
            ImportDataset.RIGHE_ACQUISTO, Map.of("table", "righe_fatture_fornitori"));
    private static final Map<ImportDataset, Map<String, List<String>>> FIELD_ALIASES = aliases();
    private final SqlImportStrategy delegate = new SqlImportStrategy();

    @Override
    public void connect(Map<String, String> connectionParams) throws Exception {
        Map<String, String> params = new LinkedHashMap<>(connectionParams);
        params.put("engine", connectionParams.getOrDefault("engine", "mysql"));
        for (ImportDataset dataset : ImportDataset.values()) {
            params.putIfAbsent("table." + dataset.name(),
                    TABLES.getOrDefault(dataset, Map.of("table", dataset.defaultTable())).get("table"));
        }
        delegate.connect(params);
    }

    @Override
    public List<Map<String, Object>> extract(ImportDataset dataset, Map<String, String> ignoredMapping,
                                             LongConsumer progressCallback) throws Exception {
        Map<String, String> mapping = fixedMapping(dataset, delegate.availableFields(dataset));
        return delegate.extract(dataset, mapping, progressCallback);
    }

    @Override
    public List<String> availableFields(ImportDataset dataset) throws Exception {
        return delegate.availableFields(dataset);
    }

    public static Map<String, String> fixedMapping(ImportDataset dataset, List<String> available) {
        Map<String, String> mapping = new LinkedHashMap<>();
        for (String target : dataset.fields()) {
            List<String> aliases = FIELD_ALIASES.getOrDefault(dataset, Map.of())
                    .getOrDefault(target, List.of(target));
            String found = aliases.stream().map(alias -> available.stream()
                            .filter(name -> name.equalsIgnoreCase(alias)).findFirst().orElse(null))
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (found != null) mapping.put(target, found);
        }
        if (mapping.isEmpty()) throw new IllegalArgumentException(
                "Non è stato riconosciuto alcun campo Invoicex nella tabella " + dataset.defaultTable() + ".");
        return Map.copyOf(mapping);
    }

    private static Map<ImportDataset, Map<String, List<String>>> aliases() {
        Map<ImportDataset, Map<String, List<String>>> values = new java.util.EnumMap<>(ImportDataset.class);
        Map<String, List<String>> customerAliases = new LinkedHashMap<>(PARTY_ALIASES);
        customerAliases.put("external_id", List.of("codice_cliente", "id"));
        values.put(ImportDataset.CLIENTI, Map.copyOf(customerAliases));
        Map<String, List<String>> supplierAliases = new LinkedHashMap<>(PARTY_ALIASES);
        supplierAliases.put("external_id", List.of("codice_fornitore", "id"));
        values.put(ImportDataset.FORNITORI, Map.copyOf(supplierAliases));
        values.put(ImportDataset.PRODOTTI, Map.ofEntries(
                Map.entry("external_id", List.of("id", "codice")),
                Map.entry("codice", List.of("codice", "cod_articolo", "codice_articolo")),
                Map.entry("descrizione", List.of("descrizione", "articolo", "nome")),
                Map.entry("prezzo", List.of("prezzo", "prezzo_vendita", "prezzo_unitario")),
                Map.entry("unita_misura", List.of("unita_misura", "unita", "um")),
                Map.entry("attivo", List.of("attivo", "abilitato"))));
        values.put(ImportDataset.FATTURE_VENDITA, Map.ofEntries(
                Map.entry("external_id", List.of("id", "id_fattura")),
                Map.entry("numero", List.of("numero", "num_fattura")),
                Map.entry("anno", List.of("anno")),
                Map.entry("data", List.of("data", "data_fattura")),
                Map.entry("oggetto", List.of("oggetto", "causale")),
                Map.entry("data_scadenza", List.of("data_scadenza", "scadenza")),
                Map.entry("pagata_il", List.of("pagata_il", "data_pagamento")),
                Map.entry("cliente_external_id", List.of("codice_cliente", "cliente_id", "id_cliente")),
                Map.entry("stato", List.of("stato")),
                Map.entry("pagamento", List.of("pagamento", "metodo_pagamento")),
                Map.entry("note", List.of("note"))));
        values.put(ImportDataset.RIGHE_VENDITA, lineAliases());
        values.put(ImportDataset.FATTURE_ACQUISTO, Map.ofEntries(
                Map.entry("external_id", List.of("id", "id_fattura")),
                Map.entry("fornitore_external_id", List.of("codice_fornitore", "fornitore_id", "id_fornitore")),
                Map.entry("numero", List.of("numero", "num_fattura")),
                Map.entry("data", List.of("data", "data_fattura")),
                Map.entry("totale", List.of("totale", "importo")),
                Map.entry("metodo_pagamento", List.of("metodo_pagamento", "pagamento")),
                Map.entry("data_scadenza", List.of("data_scadenza", "scadenza")),
                Map.entry("pagata_il", List.of("pagata_il", "data_pagamento")),
                Map.entry("data_effettiva_pagamento", List.of("data_effettiva_pagamento", "data_pagamento")),
                Map.entry("note", List.of("note"))));
        values.put(ImportDataset.RIGHE_ACQUISTO, lineAliases());
        return Map.copyOf(values);
    }

    private static Map<String, List<String>> lineAliases() {
        return Map.ofEntries(
                Map.entry("fattura_external_id", List.of("id_fattura", "fattura_id", "testata_id")),
                Map.entry("descrizione", List.of("descrizione", "articolo")),
                Map.entry("quantita", List.of("quantita", "qta")),
                Map.entry("prezzo_unitario", List.of("prezzo_unitario", "prezzo", "costo")),
                Map.entry("sconto_percentuale", List.of("sconto_percentuale", "sconto")),
                Map.entry("aliquota_iva", List.of("aliquota_iva", "iva")),
                Map.entry("natura_iva", List.of("natura_iva", "natura")));
    }

    @Override
    public void close() throws Exception {
        delegate.close();
    }
}
