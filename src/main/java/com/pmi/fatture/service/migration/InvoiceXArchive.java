package com.pmi.fatture.service.migration;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Completa un dump InvoiceX quando mancano anagrafiche o testate:
 * ricostruisce clienti, fornitori, fatture, DDT e ordini dalle righe e dallo storico.
 */
final class InvoiceXArchive {
    private static final Pattern SNAPSHOT = Pattern.compile(
            "\\((\\d+), '([^']*)', '((?:\\\\'|[^'])*)', '([A-Za-z0-9+/=]{40,})'");
    private static final Pattern IDENTITY = Pattern.compile(
            "id:(\\d+)\\s+numero:([^/\\s]*)/(\\d+)/(\\d+)");
    private static final byte[] DESC = "descrizione".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PRICE = "prezzo".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] QTY = "quantita".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] VALUE = "value".getBytes(StandardCharsets.US_ASCII);

    private InvoiceXArchive() {
    }

    static void complete(Connection connection, Path sqlFile, List<String> notes) throws Exception {
        ensureTables(connection);
        Map<String, Snapshot> snapshots = readSnapshots(sqlFile);
        Map<String, Long> customers = loadIds(connection, "clienti");
        Map<String, Long> suppliers = loadIds(connection, "fornitori");
        if (count(connection, "clienti") == 0) {
            long id = insertParty(connection, "clienti", 0, "Anagrafica non inclusa nel dump",
                    "", "", "", "", "", "", "", "");
            customers.put("0", id);
            notes.add("Anagrafica clienti assente: i documenti senza intestatario restano consultabili.");
        }
        if (count(connection, "fornitori") == 0) {
            insertParty(connection, "fornitori", 0, "Fornitore non incluso nel dump",
                    "", "", "", "", "", "", "", "");
            suppliers.put("0", 0L);
        }
        int recoveredCustomers = recoverParties(connection, "clienti", snapshots, customers, false);
        int recoveredSuppliers = recoverParties(connection, "fornitori", snapshots, suppliers, true);
        if (recoveredCustomers > 0) notes.add("Clienti ricostruiti dallo storico: " + recoveredCustomers + ".");
        if (recoveredSuppliers > 0) notes.add("Fornitori ricostruiti dallo storico: " + recoveredSuppliers + ".");

        if (count(connection, "fatture") == 0 && tableExists(connection, "righ_fatt")) {
            int invoices = rebuildSales(connection, snapshots, customers);
            notes.add("Testate fattura assenti: ricostruite " + invoices + " fatture dalle righe e dallo storico.");
        }
        if (count(connection, "righe_fattura") == 0 && tableExists(connection, "righ_fatt")) {
            int lines = copySalesLines(connection);
            notes.add("Righe fattura attive importate dal formato InvoiceX: " + lines + ".");
        }
        addSnapshotSales(connection, snapshots, customers, notes);

        if (count(connection, "fatture_fornitori") == 0 && tableExists(connection, "test_fatt_acquisto")) {
            int purchases = rebuildPurchases(connection, snapshots, suppliers);
            notes.add("Fatture passive ricostruite: " + purchases + ".");
        }
        if (count(connection, "righe_fatture_fornitori") == 0 && tableExists(connection, "righ_fatt_acquisto")) {
            notes.add("Righe fatture passive importate: " + copyPurchaseLines(connection) + ".");
        }
        if (count(connection, "prodotti") == 0 && hasColumn(connection, "righ_fatt", "codice_articolo")) {
            int products = rebuildProducts(connection);
            if (products > 0) notes.add("Articoli ricostruiti dalle righe documento: " + products + ".");
        }
        if (count(connection, "documenti_trasporto") == 0 && tableExists(connection, "righ_ddt")) {
            notes.add("DDT ricostruiti dalle righe (testata assente): " + rebuildTransport(connection, customers) + ".");
        }
        if (count(connection, "preventivi_ordini") == 0 && tableExists(connection, "righ_ordi")) {
            notes.add("Ordini ricostruiti dalle righe (testata assente): " + rebuildOrders(connection, customers) + ".");
        }
        if (!tableExists(connection, "clie_forn") && !tableExists(connection, "test_fatt")) {
            notes.add("Nel dump mancano le tabelle clie_forn e test_fatt: nomi e date sono ricavati dove lo storico o le righe li contengono.");
        }
    }

    private static void ensureTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS clienti (
                      id INTEGER PRIMARY KEY, ragione_sociale TEXT NOT NULL, piva TEXT DEFAULT '',
                      cf TEXT DEFAULT '', indirizzo TEXT DEFAULT '', cap TEXT DEFAULT '',
                      citta TEXT DEFAULT '', provincia TEXT DEFAULT '', email TEXT DEFAULT '', telefono TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS fornitori (
                      id INTEGER PRIMARY KEY, ragione_sociale TEXT NOT NULL, piva TEXT DEFAULT '',
                      cf TEXT DEFAULT '', indirizzo TEXT DEFAULT '', cap TEXT DEFAULT '',
                      citta TEXT DEFAULT '', provincia TEXT DEFAULT '', email TEXT DEFAULT '', telefono TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS prodotti (
                      id INTEGER PRIMARY KEY, codice TEXT DEFAULT '', descrizione TEXT NOT NULL,
                      prezzo REAL DEFAULT 0, unita_misura TEXT DEFAULT 'pz', attivo INTEGER DEFAULT 1)
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS fatture (
                      id INTEGER PRIMARY KEY, numero INTEGER NOT NULL, anno INTEGER NOT NULL, data TEXT NOT NULL,
                      oggetto TEXT DEFAULT '', data_scadenza TEXT, pagata_il TEXT, cliente_id INTEGER NOT NULL,
                      stato TEXT DEFAULT 'EMESSA', pagamento TEXT DEFAULT '', note TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS righe_fattura (
                      id INTEGER PRIMARY KEY, fattura_id INTEGER NOT NULL, descrizione TEXT NOT NULL,
                      quantita REAL DEFAULT 1, prezzo_unitario REAL DEFAULT 0, sconto_percentuale REAL DEFAULT 0,
                      aliquota_iva REAL DEFAULT 22, natura_iva TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS fatture_fornitori (
                      id INTEGER PRIMARY KEY, fornitore_id INTEGER NOT NULL, numero TEXT NOT NULL, data TEXT NOT NULL,
                      totale REAL DEFAULT 0, metodo_pagamento TEXT DEFAULT '', data_scadenza TEXT, pagata_il TEXT,
                      data_effettiva_pagamento TEXT, note TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS righe_fatture_fornitori (
                      id INTEGER PRIMARY KEY, fattura_fornitore_id INTEGER NOT NULL, descrizione TEXT NOT NULL,
                      quantita REAL DEFAULT 1, prezzo_unitario REAL DEFAULT 0, sconto_percentuale REAL DEFAULT 0,
                      aliquota_iva REAL DEFAULT 22, natura_iva TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS documenti_trasporto (
                      id INTEGER PRIMARY KEY, tipo TEXT NOT NULL, serie TEXT DEFAULT '', numero INTEGER NOT NULL,
                      anno INTEGER NOT NULL, data TEXT NOT NULL, cliente_id INTEGER, fornitore_id INTEGER,
                      destinazione_merce TEXT DEFAULT '', causale TEXT DEFAULT '', note TEXT DEFAULT '', fattura_id INTEGER)
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS righe_documento_trasporto (
                      id INTEGER PRIMARY KEY, ddt_id INTEGER NOT NULL, descrizione TEXT NOT NULL,
                      quantita REAL DEFAULT 1, prezzo_unitario REAL DEFAULT 0, sconto_percentuale REAL DEFAULT 0,
                      aliquota_iva REAL DEFAULT 22, natura_iva TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS preventivi_ordini (
                      id INTEGER PRIMARY KEY, categoria TEXT NOT NULL, tipo TEXT NOT NULL, serie TEXT DEFAULT '',
                      numero INTEGER NOT NULL, anno INTEGER NOT NULL, data TEXT NOT NULL, cliente_id INTEGER,
                      fornitore_id INTEGER, oggetto TEXT DEFAULT '', riferimento TEXT DEFAULT '', stato TEXT DEFAULT 'CONFERMATO',
                      evaso INTEGER DEFAULT 0, note TEXT DEFAULT '')
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS righe_preventivi_ordini (
                      id INTEGER PRIMARY KEY, documento_id INTEGER NOT NULL, descrizione TEXT NOT NULL,
                      quantita REAL DEFAULT 1, prezzo_unitario REAL DEFAULT 0, sconto_percentuale REAL DEFAULT 0,
                      aliquota_iva REAL DEFAULT 22, natura_iva TEXT DEFAULT '')
                    """);
        }
    }

    private static Map<String, Snapshot> readSnapshots(Path sqlFile) throws Exception {
        Map<String, Snapshot> latest = new LinkedHashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(sqlFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.contains("modifica fattura") && !line.contains("modifica ordine")
                        && !line.contains("modifica ddt")) continue;
                Matcher matcher = SNAPSHOT.matcher(line);
                if (!matcher.find()) continue;
                String when = matcher.group(2);
                String note = matcher.group(3).replace("\\'", "'");
                String kind = kindOf(note);
                if (kind == null) continue;
                Matcher identity = IDENTITY.matcher(note);
                if (!identity.find()) continue;
                byte[] payload;
                try {
                    payload = Base64.getDecoder().decode(matcher.group(4));
                } catch (IllegalArgumentException ex) {
                    continue;
                }
                String key = kind + ":" + identity.group(1);
                Snapshot previous = latest.get(key);
                if (previous != null && previous.when.compareTo(when) > 0) continue;
                Party party = readParty(payload);
                List<Line> lines = readLines(payload);
                latest.put(key, new Snapshot(kind, Long.parseLong(identity.group(1)),
                        identity.group(2), Integer.parseInt(identity.group(3)),
                        Integer.parseInt(identity.group(4)), when, party, lines));
            }
        }
        return latest;
    }

    private static String kindOf(String note) {
        String text = note.toLowerCase(Locale.ROOT);
        if (text.contains("fattura acquisto")) return "ACQUISTO";
        if (text.contains("fattura")) return "VENDITA";
        if (text.contains("ordine acquisto")) return "ORDINE_ACQUISTO";
        if (text.contains("ordine")) return "ORDINE";
        if (text.contains("ddt acquisto")) return "DDT_ACQUISTO";
        if (text.contains("ddt")) return "DDT";
        return null;
    }

    private static int recoverParties(Connection connection, String table, Map<String, Snapshot> snapshots,
                                      Map<String, Long> ids, boolean suppliers) throws SQLException {
        int added = 0;
        Set<String> names = new HashSet<>();
        for (Snapshot snapshot : snapshots.values()) {
            boolean purchase = snapshot.kind.contains("ACQUISTO");
            if (purchase != suppliers || snapshot.party == null) continue;
            String key = snapshot.party.name.toLowerCase(Locale.ROOT) + "|" + snapshot.party.vat;
            if (!names.add(key) || ids.containsKey(key)) continue;
            long id = snapshot.party.code > 0 && !ids.containsValue(snapshot.party.code)
                    ? snapshot.party.code : nextId(connection, table);
            insertParty(connection, table, id, snapshot.party.name, snapshot.party.vat, snapshot.party.vat,
                    snapshot.party.address, snapshot.party.cap, snapshot.party.city,
                    snapshot.party.province, snapshot.party.email, snapshot.party.phone);
            ids.put(key, id);
            ids.put(snapshot.kind + ":" + snapshot.id, id);
            added++;
        }
        return added;
    }

    private static int rebuildSales(Connection connection, Map<String, Snapshot> snapshots,
                                    Map<String, Long> customers) throws SQLException {
        Set<String> numbers = new HashSet<>();
        int inserted = 0;
        String sql = """
                SELECT id_padre, MAX(numero) AS numero, MAX(anno) AS anno,
                       MIN(substr(ts, 1, 10)) AS data, MIN(descrizione) AS oggetto
                FROM righ_fatt GROUP BY id_padre
                """;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                long id = rows.getLong("id_padre");
                Snapshot snapshot = snapshots.get("VENDITA:" + id);
                int year = snapshot != null && snapshot.year > 0 ? snapshot.year : rows.getInt("anno");
                int sourceNumber = snapshot != null && snapshot.number > 0
                        ? snapshot.number : rows.getInt("numero");
                int number = uniqueNumber(numbers, year, sourceNumber);
                String data = snapshot != null && !snapshot.when.isBlank()
                        ? snapshot.when.substring(0, 10) : dateOr(rows.getString("data"), year);
                String subject = snapshot != null && !snapshot.lines.isEmpty()
                        ? snapshot.lines.getFirst().description : text(rows.getString("oggetto"));
                long customer = customerId(customers, snapshot);
                String note = number == sourceNumber
                        ? "Documento ricostruito dal dump."
                        : "Documento ricostruito. Numero originale " + sourceNumber + ".";
                insertSales(connection, id, number, year, data, clip(subject, 250), customer,
                        "EMESSA", "", note);
                inserted++;
            }
        }
        return inserted;
    }

    private static void addSnapshotSales(Connection connection, Map<String, Snapshot> snapshots,
                                         Map<String, Long> customers, List<String> notes) throws SQLException {
        Set<Long> present = loadIdSet(connection, "fatture");
        Set<String> numbers = loadNumbers(connection, "fatture");
        int added = 0;
        int lines = 0;
        for (Snapshot snapshot : snapshots.values()) {
            if (!snapshot.kind.equals("VENDITA") || present.contains(snapshot.id)) continue;
            int number = uniqueNumber(numbers, snapshot.year, snapshot.number);
            insertSales(connection, snapshot.id, number, snapshot.year,
                    snapshot.when.substring(0, 10), firstSubject(snapshot), customerId(customers, snapshot),
                    "EMESSA", "", "Testata ricostruita dallo storico InvoiceX.");
            lines += insertSnapshotLines(connection, "righe_fattura", "fattura_id", snapshot);
            added++;
        }
        if (added > 0) notes.add("Fatture presenti solo nello storico: " + added + ", con " + lines + " righe.");
    }

    private static int copySalesLines(Connection connection) throws SQLException {
        if (!tableExists(connection, "codici_iva")) {
            try (Statement statement = connection.createStatement()) {
                return statement.executeUpdate("""
                        INSERT INTO righe_fattura(id, fattura_id, descrizione, quantita, prezzo_unitario,
                          sconto_percentuale, aliquota_iva, natura_iva)
                        SELECT id, id_padre, substr(COALESCE(NULLIF(descrizione, ''), 'Riga'), 1, 300),
                               COALESCE(quantita, 1), COALESCE(prezzo, 0), COALESCE(sconto1, 0),
                               CASE WHEN iva GLOB '[0-9]*' THEN CAST(iva AS REAL) ELSE 22 END, ''
                        FROM righ_fatt
                        WHERE descrizione IS NOT NULL AND descrizione <> ''
                        """);
            }
        }
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate("""
                    INSERT INTO righe_fattura(id, fattura_id, descrizione, quantita, prezzo_unitario,
                      sconto_percentuale, aliquota_iva, natura_iva)
                    SELECT r.id, r.id_padre, substr(COALESCE(NULLIF(r.descrizione, ''), 'Riga'), 1, 300),
                           COALESCE(r.quantita, 1), COALESCE(r.prezzo, 0), COALESCE(r.sconto1, 0),
                           CASE WHEN iv.percentuale IS NOT NULL THEN iv.percentuale
                                WHEN r.iva GLOB '[0-9]*' THEN CAST(r.iva AS REAL) ELSE 22 END,
                           COALESCE(iv.codice_natura_xmlpa, '')
                    FROM righ_fatt r LEFT JOIN codici_iva iv ON iv.codice = r.iva
                    WHERE r.descrizione IS NOT NULL AND r.descrizione <> ''
                    """);
        }
    }

    private static int rebuildPurchases(Connection connection, Map<String, Snapshot> snapshots,
                                        Map<String, Long> suppliers) throws SQLException {
        int inserted = 0;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT id, numero, anno, data, numero_doc, data_doc, fornitore, importo, pagamento, note
                     FROM test_fatt_acquisto
                     """)) {
            while (rows.next()) {
                long id = rows.getLong("id");
                Snapshot snapshot = snapshots.get("ACQUISTO:" + id);
                long supplier = supplierId(connection, suppliers, rows.getLong("fornitore"), snapshot);
                String number = text(rows.getString("numero_doc"));
                if (number.isBlank()) number = rows.getInt("numero") + "/" + rows.getInt("anno");
                String data = dateOr(rows.getString("data_doc"), rows.getInt("anno"));
                if ("0000-00-00".equals(data)) data = dateOr(rows.getString("data"), rows.getInt("anno"));
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO fatture_fornitori(id, fornitore_id, numero, data, totale, metodo_pagamento, note)
                        VALUES(?,?,?,?,?,?,?)
                        """)) {
                    insert.setLong(1, id);
                    insert.setLong(2, supplier);
                    insert.setString(3, number);
                    insert.setString(4, data);
                    insert.setDouble(5, rows.getDouble("importo"));
                    insert.setString(6, text(rows.getString("pagamento")));
                    insert.setString(7, clip(text(rows.getString("note")), 500));
                    insert.executeUpdate();
                }
                inserted++;
            }
        }
        return inserted;
    }

    private static int copyPurchaseLines(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate("""
                    INSERT INTO righe_fatture_fornitori(id, fattura_fornitore_id, descrizione, quantita,
                      prezzo_unitario, sconto_percentuale, aliquota_iva, natura_iva)
                    SELECT id, id_padre, substr(COALESCE(NULLIF(descrizione, ''), 'Riga'), 1, 300),
                           COALESCE(quantita, 1), COALESCE(prezzo, 0), COALESCE(sconto1, 0),
                           CASE WHEN iva GLOB '[0-9]*' THEN CAST(iva AS REAL) ELSE 22 END, ''
                    FROM righ_fatt_acquisto
                    WHERE descrizione IS NOT NULL AND descrizione <> ''
                    """);
        }
    }

    private static int rebuildProducts(Connection connection) throws SQLException {
        if (!tableExists(connection, "righ_fatt")) return 0;
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate("""
                    INSERT INTO prodotti(id, codice, descrizione, prezzo, unita_misura, attivo)
                    SELECT ROW_NUMBER() OVER (ORDER BY codice_articolo), codice_articolo,
                           substr(MIN(descrizione), 1, 250), MAX(COALESCE(prezzo, 0)),
                           COALESCE(NULLIF(MIN(um), ''), 'pz'), 1
                    FROM righ_fatt
                    WHERE codice_articolo IS NOT NULL AND codice_articolo <> ''
                    GROUP BY codice_articolo
                    """);
        }
    }

    private static int rebuildTransport(Connection connection, Map<String, Long> customers) throws SQLException {
        int inserted = 0;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT id_padre, MAX(serie) AS serie, MAX(numero) AS numero, MAX(anno) AS anno,
                            MIN(descrizione) AS oggetto
                     FROM righ_ddt GROUP BY id_padre
                     """)) {
            while (rows.next()) {
                long id = rows.getLong("id_padre");
                int year = rows.getInt("anno");
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO documenti_trasporto(id, tipo, serie, numero, anno, data, cliente_id,
                          destinazione_merce, causale, note)
                        VALUES(?, 'VENDITA', ?, ?, ?, ?, ?, '', 'DDT', ?)
                        """)) {
                    insert.setLong(1, id);
                    insert.setString(2, text(rows.getString("serie")));
                    insert.setInt(3, rows.getInt("numero"));
                    insert.setInt(4, year);
                    insert.setString(5, year + "-01-01");
                    insert.setLong(6, customers.getOrDefault("0", 0L));
                    insert.setString(7, "DDT ricostruito. " + clip(text(rows.getString("oggetto")), 200));
                    insert.executeUpdate();
                }
                inserted++;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO righe_documento_trasporto(id, ddt_id, descrizione, quantita, prezzo_unitario,
                      sconto_percentuale, aliquota_iva, natura_iva)
                    SELECT id, id_padre, substr(COALESCE(NULLIF(descrizione, ''), 'Riga'), 1, 300),
                           COALESCE(quantita, 1), COALESCE(prezzo, 0), COALESCE(sconto1, 0),
                           CASE WHEN iva GLOB '[0-9]*' THEN CAST(iva AS REAL) ELSE 22 END, ''
                    FROM righ_ddt WHERE descrizione IS NOT NULL AND descrizione <> ''
                    """);
        }
        return inserted;
    }

    private static int rebuildOrders(Connection connection, Map<String, Long> customers) throws SQLException {
        int inserted = 0;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT id_padre, MAX(serie) AS serie, MAX(numero) AS numero, MAX(anno) AS anno,
                            MIN(descrizione) AS oggetto
                     FROM righ_ordi GROUP BY id_padre
                     """)) {
            while (rows.next()) {
                long id = rows.getLong("id_padre");
                int year = rows.getInt("anno");
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO preventivi_ordini(id, categoria, tipo, serie, numero, anno, data, cliente_id,
                          oggetto, riferimento, stato, evaso, note)
                        VALUES(?, 'ORDINE', 'VENDITA', ?, ?, ?, ?, ?, ?, '', 'CONFERMATO', 0, ?)
                        """)) {
                    insert.setLong(1, id);
                    insert.setString(2, text(rows.getString("serie")));
                    insert.setInt(3, Math.max(rows.getInt("numero"), 1));
                    insert.setInt(4, year > 0 ? year : 2000);
                    insert.setString(5, (year > 0 ? year : 2000) + "-01-01");
                    insert.setLong(6, customers.getOrDefault("0", 0L));
                    insert.setString(7, clip(text(rows.getString("oggetto")), 250));
                    insert.setString(8, "Ordine ricostruito dalle righe: la testata non è nel dump.");
                    insert.executeUpdate();
                }
                inserted++;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO righe_preventivi_ordini(id, documento_id, descrizione, quantita, prezzo_unitario,
                      sconto_percentuale, aliquota_iva, natura_iva)
                    SELECT id, id_padre, substr(COALESCE(NULLIF(descrizione, ''), 'Riga'), 1, 300),
                           COALESCE(quantita, 1), COALESCE(prezzo, 0), COALESCE(sconto1, 0),
                           CASE WHEN iva GLOB '[0-9]*' THEN CAST(iva AS REAL) ELSE 22 END, ''
                    FROM righ_ordi WHERE descrizione IS NOT NULL AND descrizione <> ''
                    """);
        }
        return inserted;
    }

    private static void insertSales(Connection connection, long id, int number, int year, String data,
                                    String subject, long customer, String status, String payment, String note)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT OR REPLACE INTO fatture(id, numero, anno, data, oggetto, cliente_id, stato, pagamento, note)
                VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            insert.setLong(1, id);
            insert.setInt(2, number);
            insert.setInt(3, year > 0 ? year : 2000);
            insert.setString(4, data);
            insert.setString(5, clip(subject, 250));
            insert.setLong(6, customer);
            insert.setString(7, status);
            insert.setString(8, payment);
            insert.setString(9, clip(note, 500));
            insert.executeUpdate();
        }
    }

    private static int insertSnapshotLines(Connection connection, String table, String foreignKey, Snapshot snapshot)
            throws SQLException {
        int count = 0;
        for (Line line : snapshot.lines) {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO " + table + "(id, " + foreignKey
                            + ", descrizione, quantita, prezzo_unitario, sconto_percentuale, aliquota_iva, natura_iva)"
                            + " VALUES(?,?,?,?,?,0,?, '')")) {
                insert.setLong(1, nextId(connection, table));
                insert.setLong(2, snapshot.id);
                insert.setString(3, clip(line.description, 300));
                insert.setDouble(4, line.quantity);
                insert.setDouble(5, line.price);
                insert.setDouble(6, line.vat);
                insert.executeUpdate();
            }
            count++;
        }
        return count;
    }

    private static long insertParty(Connection connection, String table, long id, String name, String vat,
                                    String taxCode, String address, String cap, String city, String province,
                                    String email, String phone) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT OR REPLACE INTO %s(id, ragione_sociale, piva, cf, indirizzo, cap, citta, provincia, email, telefono)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """.formatted(table))) {
            insert.setLong(1, id);
            insert.setString(2, clip(name, 150));
            insert.setString(3, clip(vat, 20));
            insert.setString(4, clip(taxCode, 20));
            insert.setString(5, clip(address, 150));
            insert.setString(6, clip(cap, 10));
            insert.setString(7, clip(city, 100));
            insert.setString(8, clip(province, 50));
            insert.setString(9, clip(email, 120));
            insert.setString(10, clip(phone, 30));
            insert.executeUpdate();
        }
        return id;
    }

    private static long supplierId(Connection connection, Map<String, Long> suppliers, long sourceId, Snapshot snapshot)
            throws SQLException {
        String key = "fornitore:" + sourceId;
        if (suppliers.containsKey(key)) return suppliers.get(key);
        String name = snapshot != null && snapshot.party != null
                ? snapshot.party.name : "Fornitore " + sourceId + " (anagrafica assente)";
        long id = sourceId > 0 ? sourceId : nextId(connection, "fornitori");
        insertParty(connection, "fornitori", id, name, "", "", "", "", "", "", "", "");
        suppliers.put(key, id);
        return id;
    }

    private static long customerId(Map<String, Long> customers, Snapshot snapshot) {
        if (snapshot != null && snapshot.party != null) {
            String key = snapshot.party.name.toLowerCase(Locale.ROOT) + "|" + snapshot.party.vat;
            Long id = customers.get(key);
            if (id != null) return id;
        }
        return customers.getOrDefault("0", 0L);
    }

    private static int uniqueNumber(Set<String> used, int year, int number) {
        int candidate = Math.max(number, 1);
        while (!used.add(year + ":" + candidate)) candidate++;
        return candidate;
    }

    private static String firstSubject(Snapshot snapshot) {
        return snapshot.lines.isEmpty() ? "Fattura " + snapshot.number + "/" + snapshot.year
                : snapshot.lines.getFirst().description;
    }

    static String partyName(byte[] data) {
        Party party = readParty(data);
        return party == null ? "" : party.name;
    }

    private static Party readParty(byte[] data) {
        int at = keyAt(data, "ragione_sociale", 0);
        if (at < 0) return null;
        String name = stringValue(data, at);
        if (name == null || name.isBlank()) return null;
        Integer code = intValue(data, keyAt(data, "codice", 0));
        return new Party(code == null ? 0 : code, name.trim(),
                text(stringAt(data, "piva_cfiscale")), text(stringAt(data, "indirizzo")),
                text(stringAt(data, "cap")), text(stringAt(data, "localita")),
                text(stringAt(data, "provincia")), text(stringAt(data, "email")),
                text(stringAt(data, "telefono")));
    }

    static List<Line> readLines(byte[] data) {
        List<Line> lines = new ArrayList<>();
        int from = 0;
        while (lines.size() < 300) {
            int at = keyAt(data, DESC, from);
            if (at < 0) break;
            String description = stringValue(data, at);
            from = at + 1;
            if (description == null || description.isBlank() || description.length() > 2000) continue;
            int limit = Math.min(data.length, at + 900);
            int priceAt = keyAt(data, PRICE, at);
            int quantityAt = keyAt(data, QTY, at);
            double price = priceAt > at && priceAt < limit ? decimalValue(data, priceAt) : 0;
            double quantity = quantityAt > at && quantityAt < limit ? quantityValue(data, quantityAt, limit) : 1;
            int vatAt = keyAt(data, "iva".getBytes(StandardCharsets.US_ASCII), at);
            double vat = 22;
            if (vatAt > at && vatAt < limit) {
                String code = stringValue(data, vatAt);
                if (code != null && code.chars().allMatch(Character::isDigit)) vat = Double.parseDouble(code);
            }
            lines.add(new Line(description.trim(), quantity <= 0 ? 1 : quantity, price, vat));
        }
        return lines;
    }

    private static String stringAt(byte[] data, String key) {
        int at = keyAt(data, key, 0);
        return at < 0 ? "" : text(stringValue(data, at));
    }

    private static String stringValue(byte[] data, int afterKey) {
        if (afterKey < 0 || afterKey >= data.length) return null;
        int tag = data[afterKey] & 0xff;
        if (tag == 'N' || tag == 0) return null;
        return readString(data, tag == 'S' || tag == 'o' ? afterKey + 1 : afterKey);
    }

    private static Integer intValue(byte[] data, int afterKey) {
        if (afterKey < 0 || afterKey >= data.length) return null;
        int tag = data[afterKey] & 0xff;
        if (tag == 0xF8 && afterKey + 1 < data.length) return data[afterKey + 1] & 0xff;
        if (tag == '<' && afterKey + 2 < data.length) {
            return ((data[afterKey + 1] & 0xff) << 8) | (data[afterKey + 2] & 0xff);
        }
        return null;
    }

    private static double decimalValue(byte[] data, int afterKey) {
        String value = stringValue(data, afterKey);
        if (value == null) return 0;
        try {
            return Double.parseDouble(value.replace(',', '.'));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static double quantityValue(byte[] data, int afterKey, int limit) {
        int valueAt = keyAt(data, VALUE, afterKey);
        if (valueAt > afterKey && valueAt < limit) return decimalValue(data, valueAt);
        return decimalValue(data, afterKey);
    }

    private static String readString(byte[] data, int offset) {
        if (offset < 0 || offset >= data.length) return null;
        int length = data[offset] & 0xff;
        if (length == 0 || length > 240 || offset + 1 + length > data.length) return null;
        byte[] slice = new byte[length];
        System.arraycopy(data, offset + 1, slice, 0, length);
        for (byte value : slice) {
            int unsigned = value & 0xff;
            if (unsigned < 9 || (unsigned < 32 && unsigned != 10 && unsigned != 13)) return null;
        }
        return new String(slice, StandardCharsets.UTF_8);
    }

    private static int keyAt(byte[] data, String key, int from) {
        return keyAt(data, key.getBytes(StandardCharsets.US_ASCII), from);
    }

    private static int keyAt(byte[] data, byte[] key, int from) {
        int start = Math.max(from, 0);
        for (int i = start; i + key.length < data.length; i++) {
            if ((data[i] & 0xff) != key.length) continue;
            boolean match = true;
            for (int j = 0; j < key.length; j++) {
                if (data[i + 1 + j] != key[j]) {
                    match = false;
                    break;
                }
            }
            if (match) return i + 1 + key.length;
        }
        return -1;
    }

    private static boolean hasColumn(Connection connection, String table, String column) throws SQLException {
        if (!tableExists(connection, table)) return false;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rows.next()) {
                if (column.equalsIgnoreCase(rows.getString("name"))) return true;
            }
        }
        return false;
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?")) {
            statement.setString(1, table);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static long count(Connection connection, String table) throws SQLException {
        if (!tableExists(connection, table)) return 0;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rows.next() ? rows.getLong(1) : 0;
        }
    }

    private static Map<String, Long> loadIds(Connection connection, String table) throws SQLException {
        Map<String, Long> ids = new HashMap<>();
        if (!tableExists(connection, table)) return ids;
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT id FROM " + table)) {
            while (rows.next()) ids.put(Long.toString(rows.getLong(1)), rows.getLong(1));
        }
        return ids;
    }

    private static Set<Long> loadIdSet(Connection connection, String table) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT id FROM " + table)) {
            while (rows.next()) ids.add(rows.getLong(1));
        }
        return ids;
    }

    private static Set<String> loadNumbers(Connection connection, String table) throws SQLException {
        Set<String> numbers = new HashSet<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT numero, anno FROM " + table)) {
            while (rows.next()) numbers.add(rows.getInt("anno") + ":" + rows.getInt("numero"));
        }
        return numbers;
    }

    private static long nextId(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table)) {
            return rows.next() ? rows.getLong(1) : 1;
        }
    }

    private static String dateOr(String value, int year) {
        if (value != null && value.length() >= 10 && value.charAt(4) == '-' && !value.startsWith("0000")) {
            return value.substring(0, 10);
        }
        return (year > 0 ? year : 2000) + "-01-01";
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static String clip(String value, int max) {
        String text = text(value).replace('\n', ' ');
        return text.length() <= max ? text : text.substring(0, max);
    }

    private record Party(int code, String name, String vat, String address, String cap, String city,
                         String province, String email, String phone) {
    }

    private record Line(String description, double quantity, double price, double vat) {
    }

    private record Snapshot(String kind, long id, String series, int number, int year, String when,
                            Party party, List<Line> lines) {
    }
}
