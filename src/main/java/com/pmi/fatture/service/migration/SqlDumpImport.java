package com.pmi.fatture.service.migration;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Importa un dump .sql con le stesse regole della procedura desktop, senza mappatura manuale. */
public final class SqlDumpImport {
    private SqlDumpImport() {
    }

    public static ImportService.Result importDump(Path file) throws Exception {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("engine", "sqlite");
        params.put("database", file.toAbsolutePath().toString());
        Set<ImportDataset> selected = EnumSet.noneOf(ImportDataset.class);
        Map<ImportDataset, Map<String, String>> mappings = new EnumMap<>(ImportDataset.class);
        try (SqlImportStrategy probe = new SqlImportStrategy()) {
            probe.connect(params);
            List<String> tables = probe.availableTables();
            for (ImportDataset dataset : ImportDataset.values()) {
                String table = SqlSchemaAutoDetector.findTable(dataset, tables).orElse("");
                if (table.isBlank()) continue;
                params.put("table." + dataset.name(), table);
                List<String> fields = probe.availableFields(dataset, table);
                Map<String, String> mapping = new LinkedHashMap<>();
                boolean complete = true;
                for (String required : required(dataset)) {
                    String source = SqlSchemaAutoDetector.findField(dataset, required, fields);
                    if (source.isBlank()) {
                        complete = false;
                        break;
                    }
                    mapping.put(required, source);
                }
                if (!complete) continue;
                for (String target : dataset.fields()) {
                    if (mapping.containsKey(target)) continue;
                    String source = SqlSchemaAutoDetector.findField(dataset, target, fields);
                    if (!source.isBlank()) mapping.put(target, source);
                }
                selected.add(dataset);
                mappings.put(dataset, mapping);
            }
        }
        prune(selected);
        mappings.keySet().retainAll(selected);
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("Il dump non contiene tabelle riconoscibili da importare.");
        }
        try (SqlImportStrategy strategy = new SqlImportStrategy()) {
            return ImportService.run(new ImportService.Request(
                    strategy, params, selected, mappings, ImportService.DuplicatePolicy.IGNORE),
                    ignored -> { }, (dataset, count) -> { });
        }
    }

    private static void prune(Set<ImportDataset> selected) {
        if (!selected.contains(ImportDataset.CLIENTI)) {
            selected.remove(ImportDataset.FATTURE_VENDITA);
            selected.remove(ImportDataset.DDT);
            selected.remove(ImportDataset.ORDINI);
        }
        if (!selected.contains(ImportDataset.FORNITORI)) selected.remove(ImportDataset.FATTURE_ACQUISTO);
        if (!selected.contains(ImportDataset.FATTURE_VENDITA)) selected.remove(ImportDataset.RIGHE_VENDITA);
        if (!selected.contains(ImportDataset.FATTURE_ACQUISTO)) selected.remove(ImportDataset.RIGHE_ACQUISTO);
        if (!selected.contains(ImportDataset.DDT)) selected.remove(ImportDataset.RIGHE_DDT);
        if (!selected.contains(ImportDataset.ORDINI)) selected.remove(ImportDataset.RIGHE_ORDINI);
    }

    private static List<String> required(ImportDataset dataset) {
        return switch (dataset) {
            case CLIENTI, FORNITORI -> List.of("external_id", "ragione_sociale");
            case PRODOTTI -> List.of("external_id", "descrizione");
            case FATTURE_VENDITA -> List.of("external_id", "numero", "data", "cliente_external_id");
            case FATTURE_ACQUISTO -> List.of("external_id", "numero", "data", "fornitore_external_id");
            case RIGHE_VENDITA, RIGHE_ACQUISTO -> List.of("fattura_external_id", "descrizione");
            case DDT, ORDINI -> List.of("external_id", "numero", "data", "cliente_external_id");
            case RIGHE_DDT -> List.of("ddt_external_id", "descrizione");
            case RIGHE_ORDINI -> List.of("documento_external_id", "descrizione");
        };
    }
}
