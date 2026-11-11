package com.pmi.fatture.service.migration;

import com.pmi.fatture.db.Database;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.LongConsumer;

public final class ImportService {
    public enum DuplicatePolicy { IGNORE, OVERWRITE, DUPLICATE }

    public record Request(ImportStrategy strategy, Map<String, String> connectionParams,
                          Set<ImportDataset> datasets,
                          Map<ImportDataset, Map<String, String>> mappings,
                          DuplicatePolicy duplicatePolicy) {
        public Request {
            connectionParams = Map.copyOf(connectionParams);
            datasets = Set.copyOf(datasets);
            Map<ImportDataset, Map<String, String>> copy = new EnumMap<>(ImportDataset.class);
            mappings.forEach((dataset, mapping) -> copy.put(dataset, Map.copyOf(mapping)));
            mappings = Map.copyOf(copy);
        }
    }

    public record Result(long imported, long skipped, List<String> messages) {
        public Result { messages = List.copyOf(messages); }
    }

    private ImportService() {
    }

    public static Result run(Request request, LongConsumer progress,
                             BiConsumer<ImportDataset, Long> categoryProgress) throws Exception {
        validateScope(request.datasets());
        List<String> messages = new ArrayList<>();
        Map<ImportDataset, List<Map<String, Object>>> extracted = new EnumMap<>(ImportDataset.class);
        try (ImportStrategy strategy = request.strategy()) {
            strategy.connect(request.connectionParams());
            for (ImportDataset dataset : ordered(request.datasets())) {
                List<Map<String, Object>> rows = strategy.extract(dataset,
                        request.mappings().getOrDefault(dataset, Map.of()), count -> {
                            categoryProgress.accept(dataset, count);
                            progress.accept(1);
                        });
                extracted.put(dataset, rows);
                messages.add(dataset.label() + ": letti " + rows.size() + " record.");
            }
        }

        long imported = 0;
        long skipped = 0;
        try (Connection connection = Database.conn()) {
            connection.setAutoCommit(false);
            try {
                Map<ImportDataset, Map<String, Long>> idMaps = new EnumMap<>(ImportDataset.class);
                Set<String> skippedSales = new HashSet<>();
                Set<String> skippedPurchases = new HashSet<>();
                Set<String> skippedTransport = new HashSet<>();
                Set<String> skippedOrders = new HashSet<>();
                for (ImportDataset dataset : ordered(request.datasets())) {
                    List<Map<String, Object>> rows = extracted.getOrDefault(dataset, List.of());
                    Map<String, Long> ids = dataset.isLine() ? Map.of() : new HashMap<>();
                    idMaps.put(dataset, ids);
                    for (Map<String, Object> row : rows) {
                        try {
                            boolean accepted = importRow(connection, dataset, row, ids, idMaps,
                                    skippedSales, skippedPurchases, skippedTransport, skippedOrders,
                                    request.duplicatePolicy(),
                                    request.datasets().contains(ImportDataset.RIGHE_VENDITA),
                                    request.datasets().contains(ImportDataset.RIGHE_ACQUISTO));
                            if (accepted) imported++;
                            else skipped++;
                        } catch (IllegalArgumentException ex) {
                            skipped++;
                            messages.add(dataset.label() + ": record saltato — " + ex.getMessage());
                        }
                    }
                }
                connection.commit();
            } catch (Exception e) {
                connection.rollback();
                throw e;
            }
        }
        messages.add("Importazione conclusa: " + imported + " record inseriti/aggiornati, "
                + skipped + " saltati.");
        return new Result(imported, skipped, messages);
    }

    private static boolean importRow(Connection c, ImportDataset dataset, Map<String, Object> row,
                                     Map<String, Long> datasetIds,
                                     Map<ImportDataset, Map<String, Long>> allIds,
                                     Set<String> skippedSales, Set<String> skippedPurchases,
                                     Set<String> skippedTransport, Set<String> skippedOrders,
                                     DuplicatePolicy duplicatePolicy, boolean replaceSalesLines,
                                     boolean replacePurchaseLines) throws SQLException {
        return switch (dataset) {
            case CLIENTI -> importParty(c, dataset, row, datasetIds, duplicatePolicy, false);
            case FORNITORI -> importParty(c, dataset, row, datasetIds, duplicatePolicy, true);
            case PRODOTTI -> importProduct(c, row, datasetIds, duplicatePolicy);
            case FATTURE_VENDITA -> importSalesInvoice(c, row, datasetIds,
                    allIds.get(ImportDataset.CLIENTI), skippedSales, duplicatePolicy, replaceSalesLines);
            case FATTURE_ACQUISTO -> importPurchaseInvoice(c, row, datasetIds,
                    allIds.get(ImportDataset.FORNITORI), skippedPurchases, duplicatePolicy,
                    replacePurchaseLines);
            case RIGHE_VENDITA -> importSalesLine(c, row, allIds.get(ImportDataset.FATTURE_VENDITA),
                    skippedSales);
            case RIGHE_ACQUISTO -> importPurchaseLine(c, row, allIds.get(ImportDataset.FATTURE_ACQUISTO),
                    skippedPurchases);
            case DDT -> importTransport(c, row, datasetIds, allIds.get(ImportDataset.CLIENTI), skippedTransport);
            case RIGHE_DDT -> importGenericLine(c, row, "righe_documento_trasporto", "ddt_id",
                    "ddt_external_id", allIds.get(ImportDataset.DDT), skippedTransport);
            case ORDINI -> importOrder(c, row, datasetIds, allIds.get(ImportDataset.CLIENTI), skippedOrders);
            case RIGHE_ORDINI -> importGenericLine(c, row, "righe_preventivi_ordini", "documento_id",
                    "documento_external_id", allIds.get(ImportDataset.ORDINI), skippedOrders);
        };
    }

    private static boolean importParty(Connection c, ImportDataset dataset, Map<String, Object> row,
                                       Map<String, Long> ids, DuplicatePolicy policy, boolean supplier)
            throws SQLException {
        String table = supplier ? "fornitori" : "clienti";
        String externalId = text(row, "external_id");
        String name = requiredText(row, "ragione_sociale");
        String piva = sanitizeVat(text(row, "piva"));
        Long existing = piva.isBlank() ? null : findByText(c, table, "piva", piva);
        if (existing != null && policy == DuplicatePolicy.IGNORE) {
            remember(ids, externalId, existing);
            return false;
        }
        if (existing != null && policy == DuplicatePolicy.DUPLICATE) piva = suffix(piva, "_OLD", 20);
        String[] partyValues = {name, piva, text(row, "cf"), text(row, "indirizzo"), text(row, "cap"),
                text(row, "citta"), text(row, "provincia"), text(row, "email"), text(row, "telefono")};
        long id;
        if (existing != null && policy == DuplicatePolicy.OVERWRITE) {
            String sql = "UPDATE " + table + " SET ragione_sociale=?,piva=?,cf=?,indirizzo=?,cap=?,"
                    + "citta=?,provincia=?,email=?,telefono=? WHERE id=?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bindStrings(ps, partyValues);
                ps.setLong(10, existing);
                ps.executeUpdate();
            }
            id = existing;
        } else {
            String sql = "INSERT INTO " + table
                    + " (ragione_sociale,piva,cf,indirizzo,cap,citta,provincia,email,telefono) VALUES (?,?,?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindStrings(ps, partyValues);
                ps.executeUpdate();
                id = generatedId(ps);
            }
        }
        remember(ids, externalId, id);
        return true;
    }

    private static boolean importProduct(Connection c, Map<String, Object> row, Map<String, Long> ids,
                                         DuplicatePolicy policy) throws SQLException {
        String externalId = text(row, "external_id");
        String code = text(row, "codice");
        String description = requiredText(row, "descrizione");
        BigDecimal price = decimal(row, "prezzo", BigDecimal.ZERO);
        String unit = text(row, "unita_misura");
        if (unit.isBlank()) unit = "pz";
        boolean active = !Set.of("0", "false", "no", "n").contains(text(row, "attivo").toLowerCase(Locale.ROOT));
        Long existing = code.isBlank() ? null : findByText(c, "prodotti", "codice", code);
        if (existing != null && policy == DuplicatePolicy.IGNORE) {
            remember(ids, externalId, existing);
            return false;
        }
        if (existing != null && policy == DuplicatePolicy.DUPLICATE) code = suffix(code, "_OLD", 30);
        long id;
        if (existing != null && policy == DuplicatePolicy.OVERWRITE) {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE prodotti SET codice=?,descrizione=?,prezzo=?,unita_misura=?,attivo=? WHERE id=?")) {
                ps.setString(1, code);
                ps.setString(2, description);
                ps.setBigDecimal(3, price);
                ps.setString(4, unit);
                ps.setBoolean(5, active);
                ps.setLong(6, existing);
                ps.executeUpdate();
            }
            id = existing;
        } else {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO prodotti(codice,descrizione,prezzo,unita_misura,attivo) VALUES(?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setString(2, description);
                ps.setBigDecimal(3, price);
                ps.setString(4, unit);
                ps.setBoolean(5, active);
                ps.executeUpdate();
                id = generatedId(ps);
            }
        }
        remember(ids, externalId, id);
        return true;
    }

    private static boolean importSalesInvoice(Connection c, Map<String, Object> row,
                                              Map<String, Long> ids, Map<String, Long> customers,
                                              Set<String> skipped, DuplicatePolicy policy,
                                              boolean replaceLines) throws SQLException {
        String externalId = requiredText(row, "external_id");
        long customerId = reference(customers, row, "cliente_external_id");
        int year = integer(row, "anno", 0);
        LocalDate date = date(row, "data");
        int number = integer(row, "numero", 0);
        if (year == 0) year = date.getYear();
        if (number <= 0) throw new IllegalArgumentException("Numero fattura non valido.");
        Long existing = invoiceId(c, "fatture", number, year);
        if (existing != null && policy == DuplicatePolicy.IGNORE) {
            remember(ids, externalId, existing);
            skipped.add(externalId);
            return false;
        }
        if (existing != null && policy == DuplicatePolicy.DUPLICATE) {
            number = nextInvoiceNumber(c, year);
            existing = null;
        }
        String status = text(row, "stato");
        if (!Set.of("EMESSA", "PAGATA").contains(status)) status = "EMESSA";
        String[] values = {text(row, "oggetto"), text(row, "pagamento"), text(row, "note")};
        Date paymentDate = nullableDate(row, "pagata_il");
        long id;
        if (existing != null) {
            try (PreparedStatement ps = c.prepareStatement("""
                    UPDATE fatture SET data=?,oggetto=?,data_scadenza=?,cliente_id=?,stato=?,
                      pagamento=?,pagata_il=?,note=? WHERE id=?
                    """)) {
                ps.setDate(1, Date.valueOf(date));
                ps.setString(2, values[0]);
                ps.setDate(3, nullableDate(row, "data_scadenza"));
                ps.setLong(4, customerId);
                ps.setString(5, status);
                ps.setString(6, values[1]);
                ps.setDate(7, paymentDate);
                ps.setString(8, values[2]);
                ps.setLong(9, existing);
                ps.executeUpdate();
            }
            if (replaceLines) deleteInvoiceLines(c, "righe_fattura", "fattura_id", existing);
            id = existing;
        } else {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO fatture(numero,anno,data,oggetto,data_scadenza,cliente_id,stato,
                      pagamento,pagata_il,note)
                    VALUES(?,?,?,?,?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, number);
                ps.setInt(2, year);
                ps.setDate(3, Date.valueOf(date));
                ps.setString(4, values[0]);
                ps.setDate(5, nullableDate(row, "data_scadenza"));
                ps.setLong(6, customerId);
                ps.setString(7, status);
                ps.setString(8, values[1]);
                ps.setDate(9, paymentDate);
                ps.setString(10, values[2]);
                ps.executeUpdate();
                id = generatedId(ps);
            }
        }
        remember(ids, externalId, id);
        return true;
    }

    private static boolean importPurchaseInvoice(Connection c, Map<String, Object> row,
                                                 Map<String, Long> ids, Map<String, Long> suppliers,
                                                 Set<String> skipped, DuplicatePolicy policy,
                                                 boolean replaceLines)
            throws SQLException {
        String externalId = requiredText(row, "external_id");
        long supplierId = reference(suppliers, row, "fornitore_external_id");
        String number = requiredText(row, "numero");
        LocalDate date = date(row, "data");
        Date paymentDate = nullableDate(row, "pagata_il");
        Date effectivePaymentDate = nullableDate(row, "data_effettiva_pagamento");
        if (effectivePaymentDate == null) effectivePaymentDate = paymentDate;
        Long existing = findSupplierInvoice(c, supplierId, number);
        if (existing != null && policy == DuplicatePolicy.IGNORE) {
            remember(ids, externalId, existing);
            skipped.add(externalId);
            return false;
        }
        String[] fields = {text(row, "metodo_pagamento"), text(row, "note")};
        long id;
        if (existing != null && policy == DuplicatePolicy.OVERWRITE) {
            try (PreparedStatement ps = c.prepareStatement("""
                    UPDATE fatture_fornitori SET data=?,totale=?,metodo_pagamento=?,
                      metodo_pagamento_dettaglio=?,data_scadenza=?,pagata_il=?,
                      data_effettiva_pagamento=?,note=? WHERE id=?
                    """)) {
                ps.setDate(1, Date.valueOf(date));
                ps.setBigDecimal(2, decimal(row, "totale", BigDecimal.ZERO));
                ps.setString(3, fields[0]);
                ps.setString(4, fields[0]);
                ps.setDate(5, nullableDate(row, "data_scadenza"));
                ps.setDate(6, paymentDate);
                ps.setDate(7, effectivePaymentDate);
                ps.setString(8, fields[1]);
                ps.setLong(9, existing);
                ps.executeUpdate();
            }
            if (replaceLines) deleteInvoiceLines(c, "righe_fatture_fornitori",
                    "fattura_fornitore_id", existing);
            id = existing;
        } else {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO fatture_fornitori(fornitore_id,numero,data,totale,metodo_pagamento,
                      metodo_pagamento_dettaglio,data_scadenza,pagata_il,data_effettiva_pagamento,note)
                    VALUES(?,?,?,?,?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, supplierId);
                ps.setString(2, number);
                ps.setDate(3, Date.valueOf(date));
                ps.setBigDecimal(4, decimal(row, "totale", BigDecimal.ZERO));
                ps.setString(5, fields[0]);
                ps.setString(6, fields[0]);
                ps.setDate(7, nullableDate(row, "data_scadenza"));
                ps.setDate(8, paymentDate);
                ps.setDate(9, effectivePaymentDate);
                ps.setString(10, fields[1]);
                ps.executeUpdate();
                id = generatedId(ps);
            }
        }
        remember(ids, externalId, id);
        return true;
    }

    private static boolean importSalesLine(Connection c, Map<String, Object> row,
                                           Map<String, Long> invoices, Set<String> skipped)
            throws SQLException {
        String externalInvoiceId = requiredText(row, "fattura_external_id");
        if (skipped.contains(externalInvoiceId)) return false;
        Long invoiceId = invoices.get(externalInvoiceId);
        if (invoiceId == null) throw new SQLException("Riferimento fattura attiva non risolto: " + externalInvoiceId);
        insertLine(c, "righe_fattura", "fattura_id", invoiceId, row);
        return true;
    }

    private static boolean importPurchaseLine(Connection c, Map<String, Object> row,
                                              Map<String, Long> invoices, Set<String> skipped)
            throws SQLException {
        String externalInvoiceId = requiredText(row, "fattura_external_id");
        if (skipped.contains(externalInvoiceId)) return false;
        Long invoiceId = invoices.get(externalInvoiceId);
        if (invoiceId == null) throw new SQLException("Riferimento fattura passiva non risolto: " + externalInvoiceId);
        insertLine(c, "righe_fatture_fornitori", "fattura_fornitore_id", invoiceId, row);
        return true;
    }

    private static boolean importTransport(Connection c, Map<String, Object> row, Map<String, Long> ids,
                                          Map<String, Long> customers, Set<String> skipped) throws SQLException {
        String externalId = requiredText(row, "external_id");
        long customerId = reference(customers, row, "cliente_external_id");
        int year = integer(row, "anno", 0);
        int number = integer(row, "numero", 0);
        String series = text(row, "serie");
        String type = text(row, "tipo");
        if (type.isBlank()) type = "VENDITA";
        LocalDate date = date(row, "data");
        if (year == 0) year = date.getYear();
        if (number <= 0) number = 1;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO documenti_trasporto(tipo, serie, numero, anno, data, cliente_id, causale, note)
                VALUES(?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, type);
            ps.setString(2, series);
            ps.setInt(3, number);
            ps.setInt(4, year);
            ps.setDate(5, Date.valueOf(date));
            ps.setLong(6, customerId);
            ps.setString(7, text(row, "causale"));
            ps.setString(8, text(row, "note"));
            ps.executeUpdate();
            remember(ids, externalId, generatedId(ps));
        } catch (SQLException ex) {
            if (isDuplicate(ex)) {
                skipped.add(externalId);
                return false;
            }
            throw ex;
        }
        return true;
    }

    private static boolean importOrder(Connection c, Map<String, Object> row, Map<String, Long> ids,
                                       Map<String, Long> customers, Set<String> skipped) throws SQLException {
        String externalId = requiredText(row, "external_id");
        long customerId = reference(customers, row, "cliente_external_id");
        LocalDate date = date(row, "data");
        int year = integer(row, "anno", date.getYear());
        int number = integer(row, "numero", 1);
        String category = text(row, "categoria");
        if (category.isBlank()) category = "ORDINE";
        String type = text(row, "tipo");
        if (type.isBlank()) type = "VENDITA";
        String status = text(row, "stato");
        if (status.isBlank()) status = "CONFERMATO";
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO preventivi_ordini(categoria, tipo, serie, numero, anno, data, cliente_id,
                  oggetto, stato, note)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category);
            ps.setString(2, type);
            ps.setString(3, text(row, "serie"));
            ps.setInt(4, number);
            ps.setInt(5, year);
            ps.setDate(6, Date.valueOf(date));
            ps.setLong(7, customerId);
            ps.setString(8, text(row, "oggetto"));
            ps.setString(9, status);
            ps.setString(10, text(row, "note"));
            ps.executeUpdate();
            remember(ids, externalId, generatedId(ps));
        } catch (SQLException ex) {
            if (isDuplicate(ex)) {
                skipped.add(externalId);
                return false;
            }
            throw ex;
        }
        return true;
    }

    private static boolean isDuplicate(SQLException ex) {
        return ex.getSQLState() != null && ex.getSQLState().startsWith("23");
    }

    private static boolean importGenericLine(Connection c, Map<String, Object> row, String table, String fk,
                                             String externalField, Map<String, Long> parents, Set<String> skipped)
            throws SQLException {
        String externalId = requiredText(row, externalField);
        if (skipped.contains(externalId)) return false;
        Long parentId = parents == null ? null : parents.get(externalId);
        if (parentId == null) throw new SQLException("Riferimento documento non risolto: " + externalId);
        insertLine(c, table, fk, parentId, row);
        return true;
    }

    private static void insertLine(Connection c, String table, String fk, long invoiceId,
                                   Map<String, Object> row) throws SQLException {
        String description = requiredText(row, "descrizione");
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + table + "(" + fk
                + ",descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)"
                + " VALUES(?,?,?,?,?,?,?)")) {
            ps.setLong(1, invoiceId);
            ps.setString(2, description);
            ps.setBigDecimal(3, decimal(row, "quantita", BigDecimal.ONE));
            ps.setBigDecimal(4, decimal(row, "prezzo_unitario", BigDecimal.ZERO));
            ps.setBigDecimal(5, decimal(row, "sconto_percentuale", BigDecimal.ZERO));
            ps.setBigDecimal(6, decimal(row, "aliquota_iva", new BigDecimal("22")));
            ps.setString(7, text(row, "natura_iva"));
            ps.executeUpdate();
        }
    }

    private static void deleteInvoiceLines(Connection c, String table, String foreignKey, long invoiceId)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "DELETE FROM " + table + " WHERE " + foreignKey + "=?")) {
            ps.setLong(1, invoiceId);
            ps.executeUpdate();
        }
    }

    private static void validateScope(Set<ImportDataset> datasets) {
        if (datasets.isEmpty()) throw new IllegalArgumentException("Selezionare almeno una categoria.");
        if (datasets.contains(ImportDataset.FATTURE_VENDITA)
                && !datasets.contains(ImportDataset.CLIENTI)) {
            throw new IllegalArgumentException("Per importare le fatture attive selezionare anche i clienti.");
        }
        if (datasets.contains(ImportDataset.RIGHE_VENDITA)
                && !datasets.contains(ImportDataset.FATTURE_VENDITA)) {
            throw new IllegalArgumentException("Le righe attive richiedono le relative fatture.");
        }
        if (datasets.contains(ImportDataset.FATTURE_ACQUISTO)
                && !datasets.contains(ImportDataset.FORNITORI)) {
            throw new IllegalArgumentException("Per importare le fatture passive selezionare anche i fornitori.");
        }
        if (datasets.contains(ImportDataset.RIGHE_ACQUISTO)
                && !datasets.contains(ImportDataset.FATTURE_ACQUISTO)) {
            throw new IllegalArgumentException("Le righe passive richiedono le relative fatture.");
        }
        if (datasets.contains(ImportDataset.DDT) && !datasets.contains(ImportDataset.CLIENTI)) {
            throw new IllegalArgumentException("Per importare i DDT selezionare anche i clienti.");
        }
        if (datasets.contains(ImportDataset.RIGHE_DDT) && !datasets.contains(ImportDataset.DDT)) {
            throw new IllegalArgumentException("Le righe DDT richiedono i relativi documenti.");
        }
        if (datasets.contains(ImportDataset.ORDINI) && !datasets.contains(ImportDataset.CLIENTI)) {
            throw new IllegalArgumentException("Per importare gli ordini selezionare anche i clienti.");
        }
        if (datasets.contains(ImportDataset.RIGHE_ORDINI) && !datasets.contains(ImportDataset.ORDINI)) {
            throw new IllegalArgumentException("Le righe ordine richiedono i relativi documenti.");
        }
    }

    private static List<ImportDataset> ordered(Set<ImportDataset> datasets) {
        return List.of(ImportDataset.CLIENTI, ImportDataset.FORNITORI, ImportDataset.PRODOTTI,
                ImportDataset.FATTURE_VENDITA, ImportDataset.FATTURE_ACQUISTO,
                ImportDataset.DDT, ImportDataset.ORDINI,
                ImportDataset.RIGHE_VENDITA, ImportDataset.RIGHE_ACQUISTO,
                ImportDataset.RIGHE_DDT, ImportDataset.RIGHE_ORDINI).stream()
                .filter(datasets::contains).toList();
    }

    private static long reference(Map<String, Long> ids, Map<String, Object> row, String field)
            throws SQLException {
        String external = requiredText(row, field);
        Long id = ids == null ? null : ids.get(external);
        if (id == null) throw new SQLException("Riferimento non risolto per " + field + ": " + external);
        return id;
    }

    private static void remember(Map<String, Long> ids, String externalId, long id) {
        if (externalId != null && !externalId.isBlank()) ids.put(externalId, id);
    }

    private static Long findByText(Connection c, String table, String column, String value) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM " + table
                + " WHERE " + column + "=? AND ?<>'' ORDER BY id LIMIT 1")) {
            ps.setString(1, value);
            ps.setString(2, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private static Long invoiceId(Connection c, String table, int number, int year) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM " + table + " WHERE numero=? AND anno=?")) {
            ps.setInt(1, number);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private static Long findSupplierInvoice(Connection c, long supplierId, String number) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM fatture_fornitori WHERE fornitore_id=? AND numero=? ORDER BY id LIMIT 1")) {
            ps.setLong(1, supplierId);
            ps.setString(2, number);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private static int nextInvoiceNumber(Connection c, int year) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(MAX(numero),0)+1 FROM fatture WHERE anno=?")) {
            ps.setInt(1, year);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static long generatedId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (!keys.next()) throw new SQLException("ID generato non restituito.");
            return keys.getLong(1);
        }
    }

    private static void bindStrings(PreparedStatement ps, String[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) ps.setString(i + 1, values[i]);
    }

    private static String text(Map<String, Object> row, String field) {
        Object value = row.get(field);
        return value == null ? "" : value.toString().trim();
    }

    private static String requiredText(Map<String, Object> row, String field) {
        String value = text(row, field);
        if (value.isBlank()) throw new IllegalArgumentException("Campo obbligatorio vuoto: " + field);
        return value;
    }

    private static int integer(Map<String, Object> row, String field, int fallback) {
        String value = text(row, field);
        if (value.isBlank()) return fallback;
        try {
            return new BigDecimal(value.replace(",", ".")).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("Valore numerico non valido per " + field + ": " + value);
        }
    }

    private static BigDecimal decimal(Map<String, Object> row, String field, BigDecimal fallback) {
        String value = text(row, field);
        if (value.isBlank()) return fallback;
        value = value.replace("\u00a0", "").replace(" ", "");
        if (value.contains(",") && value.contains(".")) {
            value = value.lastIndexOf(',') > value.lastIndexOf('.')
                    ? value.replace(".", "").replace(",", ".") : value.replace(",", "");
        } else {
            value = value.replace(",", ".");
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valore numerico non valido per " + field + ": " + value);
        }
    }

    private static LocalDate date(Map<String, Object> row, String field) {
        String value = text(row, field);
        if (value.isBlank()) throw new IllegalArgumentException("Data obbligatoria mancante: " + field);
        if (row.get(field) instanceof java.sql.Date sqlDate) return sqlDate.toLocalDate();
        if (row.get(field) instanceof java.util.Date date) {
            return date.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        }
        for (DateTimeFormatter format : List.of(DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("dd/MM/yyyy"), DateTimeFormatter.ofPattern("d/M/yyyy"),
                DateTimeFormatter.ofPattern("yyyyMMdd"))) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
            }
        }
        if (value.length() >= 10) {
            try {
                return LocalDate.parse(value.substring(0, 10), DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (DateTimeParseException ignored) {
            }
        }
        throw new IllegalArgumentException("Formato data non riconosciuto per " + field + ": " + value);
    }

    private static Date nullableDate(Map<String, Object> row, String field) {
        String value = text(row, field);
        return value.isBlank() ? null : Date.valueOf(date(row, field));
    }

    private static String suffix(String value, String suffix, int maxLength) {
        if (value.isBlank()) return value;
        return value.substring(0, Math.min(value.length(), maxLength - suffix.length())) + suffix;
    }

    private static String sanitizeVat(String value) {
        if (value.isBlank()) return "";
        String normalized = value.replace(" ", "").replace(".", "").replace("-", "");
        if (normalized.regionMatches(true, 0, "IT", 0, 2)) normalized = normalized.substring(2);
        if (!normalized.matches("\\d{11}")) return "";
        return normalized;
    }
}
