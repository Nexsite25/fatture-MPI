package com.pmi.fatture.db;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaFattura;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FatturaDao {

    public record Stats(int fattureAnno, BigDecimal fatturato, BigDecimal incassato, int fattureAperte) {
    }

    public record MonthlyStats(int mese, BigDecimal fatturato, BigDecimal incassato) {
    }

    public record CustomerStats(long clienteId, String cliente, int fatture,
                                BigDecimal fatturato, BigDecimal incassato,
                                BigDecimal giorniMediPagamento, BigDecimal giorniMediRitardo) {
        public CustomerStats(long clienteId, String cliente, int fatture,
                             BigDecimal fatturato, BigDecimal incassato,
                             BigDecimal giorniMediPagamento) {
            this(clienteId, cliente, fatture, fatturato, incassato, giorniMediPagamento, null);
        }

        public BigDecimal percentualeAssolvimento() {
            if (fatturato.signum() <= 0) return BigDecimal.ZERO;
            return incassato.multiply(BigDecimal.valueOf(100))
                    .divide(fatturato, 1, java.math.RoundingMode.HALF_UP);
        }
    }

    public record Page(List<Fattura> items, int page, int limit, long total, long totalPages) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public enum SortOrder {
        ISSUED_NEWEST, ISSUED_OLDEST, AMOUNT_ASC, AMOUNT_DESC, COLLECTION_TIMING
    }

    public static List<Integer> anniDisponibili() {
        String sql = "SELECT DISTINCT anno FROM fatture ORDER BY anno DESC";
        List<Integer> anni = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) anni.add(rs.getInt("anno"));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura anni fatture: " + e.getMessage(), e);
        }
        return anni;
    }

    public static List<MonthlyStats> statsMensili(int anno) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP);
        MonthlyStats[] mesi = new MonthlyStats[12];
        Arrays.setAll(mesi, i -> new MonthlyStats(i + 1, zero, zero));

        String billedSql = """
                SELECT MONTH(f.data) AS mese,
                  COALESCE(SUM(%s), 0) AS fatturato,
                  0 AS incassato
                FROM fatture f
                LEFT JOIN righe_fattura r ON r.fattura_id = f.id
                WHERE f.anno = ?
                GROUP BY MONTH(f.data)
                ORDER BY MONTH(f.data)
                """.formatted(totaleSql("r"));
        String collectedSql = """
                SELECT MONTH(f.pagata_il) AS mese, 0 AS fatturato,
                  COALESCE(SUM(%s), 0) AS incassato
                FROM fatture f
                LEFT JOIN righe_fattura r ON r.fattura_id = f.id
                WHERE f.stato='PAGATA' AND f.pagata_il >= ? AND f.pagata_il < ?
                GROUP BY MONTH(f.pagata_il)
                ORDER BY MONTH(f.pagata_il)
                """.formatted(totaleSql("r"));
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(billedSql)) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int mese = rs.getInt("mese");
                    if (mese >= 1 && mese <= 12) {
                        mesi[mese - 1] = new MonthlyStats(mese,
                                rs.getBigDecimal("fatturato").setScale(2, java.math.RoundingMode.HALF_UP),
                                rs.getBigDecimal("incassato").setScale(2, java.math.RoundingMode.HALF_UP));
                    }
                }
            }
            try (PreparedStatement collected = c.prepareStatement(collectedSql)) {
                collected.setDate(1, Date.valueOf(LocalDate.of(anno, 1, 1)));
                collected.setDate(2, Date.valueOf(LocalDate.of(anno + 1, 1, 1)));
                try (ResultSet rs = collected.executeQuery()) {
                    while (rs.next()) {
                        int month = rs.getInt("mese");
                        if (month >= 1 && month <= 12) {
                            MonthlyStats current = mesi[month - 1];
                            mesi[month - 1] = new MonthlyStats(month, current.fatturato(),
                                    rs.getBigDecimal("incassato")
                                            .setScale(2, java.math.RoundingMode.HALF_UP));
                        }
                    }
                }
            }
            String creditsSql = """
                    SELECT MONTH(nc.data) AS mese,
                      COALESCE(SUM(%s),0) AS note_credito,
                      COALESCE(SUM(CASE WHEN f.stato='PAGATA' AND f.pagata_il IS NOT NULL THEN
                        %s ELSE 0 END),0) AS note_incassate
                    FROM note_credito nc JOIN fatture f ON f.id=nc.fattura_id
                    JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                    WHERE nc.anno=? GROUP BY MONTH(nc.data)
                    """.formatted(totaleSql("r"), totaleSql("r"));
            try (PreparedStatement credits = c.prepareStatement(creditsSql)) {
                credits.setInt(1, anno);
                try (ResultSet rs = credits.executeQuery()) {
                    while (rs.next()) {
                        int month = rs.getInt("mese");
                        if (month < 1 || month > 12) continue;
                        MonthlyStats current = mesi[month - 1];
                        mesi[month - 1] = new MonthlyStats(month,
                                current.fatturato().subtract(rs.getBigDecimal("note_credito"))
                                        .setScale(2, java.math.RoundingMode.HALF_UP),
                                current.incassato().subtract(rs.getBigDecimal("note_incassate"))
                                        .setScale(2, java.math.RoundingMode.HALF_UP));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura andamento mensile: " + e.getMessage(), e);
        }
        return List.of(mesi);
    }

    public static List<CustomerStats> statsPerCliente(int anno) {
        return statsPerCliente(anno, 0);
    }

    public static List<CustomerStats> statsPerCliente(int anno, int mese) {
        if (mese < 0 || mese > 12) {
            throw new IllegalArgumentException("Il mese deve essere compreso tra 1 e 12, oppure 0 per tutto l'anno.");
        }
        String sql = """
                WITH fatture_anno AS (
                  SELECT f.id,f.cliente_id,f.stato,f.data,f.data_scadenza,f.pagata_il,
                    COALESCE(SUM(%s),0) AS totale
                  FROM fatture f
                  LEFT JOIN righe_fattura r ON r.fattura_id=f.id
                  WHERE f.anno=? AND (?=0 OR MONTH(f.data)=?)
                  GROUP BY f.id,f.cliente_id,f.stato,f.data,f.data_scadenza,f.pagata_il
                ),
                crediti_anno AS (
                  SELECT nc.fattura_id,COALESCE(SUM(%s),0) AS totale
                  FROM note_credito nc
                  JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                  WHERE nc.anno=? AND (?=0 OR MONTH(nc.data)=?)
                  GROUP BY nc.fattura_id
                ),
                metriche_cliente AS (
                  SELECT f.cliente_id,COUNT(f.id) AS numero_fatture,
                    COALESCE(SUM(f.totale-COALESCE(nc.totale,0)),0) AS fatturato,
                    COALESCE(SUM(CASE WHEN f.stato='PAGATA'
                      THEN f.totale-COALESCE(nc.totale,0) ELSE 0 END),0) AS incassato,
                    AVG(CASE WHEN f.stato='PAGATA' AND f.pagata_il IS NOT NULL
                      THEN DATEDIFF(DATE(f.pagata_il),f.data) END) AS giorni_medi,
                    AVG(CASE WHEN f.stato='PAGATA' AND f.pagata_il IS NOT NULL
                                  AND f.data_scadenza IS NOT NULL
                      THEN DATEDIFF(DATE(f.pagata_il),f.data_scadenza) END)
                      AS giorni_medi_ritardo
                  FROM fatture_anno f
                  LEFT JOIN crediti_anno nc ON nc.fattura_id=f.id
                  GROUP BY f.cliente_id
                )
                SELECT c.id,c.ragione_sociale,COALESCE(mc.numero_fatture,0) AS numero_fatture,
                  COALESCE(mc.fatturato,0) AS fatturato,COALESCE(mc.incassato,0) AS incassato,
                  mc.giorni_medi,mc.giorni_medi_ritardo
                FROM clienti c
                LEFT JOIN metriche_cliente mc ON mc.cliente_id=c.id
                ORDER BY fatturato DESC,c.ragione_sociale
                """.formatted(totaleSql("r"), totaleSql("r"));
        List<CustomerStats> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, anno);
            ps.setInt(2, mese);
            ps.setInt(3, mese);
            ps.setInt(4, anno);
            ps.setInt(5, mese);
            ps.setInt(6, mese);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal days = rs.getBigDecimal("giorni_medi");
                    BigDecimal lateDays = rs.getBigDecimal("giorni_medi_ritardo");
                    result.add(new CustomerStats(
                            rs.getLong("id"), rs.getString("ragione_sociale"),
                            rs.getInt("numero_fatture"),
                            money(rs.getBigDecimal("fatturato")),
                            money(rs.getBigDecimal("incassato")),
                            days == null ? null : days.setScale(1, java.math.RoundingMode.HALF_UP),
                            lateDays == null ? null : lateDays.setScale(1, java.math.RoundingMode.HALF_UP)));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura statistiche per cliente: " + e.getMessage(), e);
        }
        return result;
    }

    public static List<Fattura> findAll(LocalDate dateFrom, LocalDate dateTo,
                                        LocalTime timeFrom, LocalTime timeTo,
                                        String status, SortOrder sortOrder) {
        StringBuilder sql = new StringBuilder("""
                SELECT f.*, c.ragione_sociale, MAX(c.email) AS cliente_email,
                  MAX(c.indirizzo) AS cliente_indirizzo, MAX(c.cap) AS cliente_cap,
                  MAX(c.citta) AS cliente_citta, MAX(c.provincia) AS cliente_provincia,
                  MAX(c.piva) AS cliente_piva, MAX(c.cf) AS cliente_cf, MAX(c.telefono) AS cliente_telefono,
                  COALESCE(SUM(%s), 0) AS imp,
                  COALESCE(SUM(%s), 0) AS iva_tot,
                  COALESCE(SUM(%s), 0) AS totale
                FROM fatture f
                JOIN clienti c ON c.id = f.cliente_id
                LEFT JOIN righe_fattura r ON r.fattura_id = f.id
                WHERE 1 = 1
                """.formatted(imponibileSql("r"), ivaSql("r"), totaleSql("r")));
        if (dateFrom != null) sql.append(" AND f.data >= ?");
        if (dateTo != null) sql.append(" AND f.data <= ?");
        if (timeFrom != null) sql.append(" AND TIME(f.emessa_il) >= ?");
        if (timeTo != null) sql.append(" AND TIME(f.emessa_il) <= ?");
        if (Fattura.EMESSA.equals(status) || Fattura.PAGATA.equals(status)) {
            sql.append(" AND f.stato = ?");
        }
        sql.append(" GROUP BY f.id, c.ragione_sociale ORDER BY ");
        sql.append(switch (sortOrder) {
            case ISSUED_NEWEST -> "f.data DESC, f.emessa_il DESC, f.anno DESC, f.numero DESC";
            case ISSUED_OLDEST -> "f.data ASC, f.emessa_il ASC, f.anno ASC, f.numero ASC";
            case AMOUNT_ASC -> "totale ASC, f.data DESC, f.numero DESC";
            case AMOUNT_DESC -> "totale DESC, f.data DESC, f.numero DESC";
            case COLLECTION_TIMING -> """
                    CASE WHEN f.stato = 'EMESSA' THEN 0 ELSE 1 END,
                    CASE WHEN f.stato = 'EMESSA' THEN DATEDIFF(CURRENT_DATE, f.data) END DESC,
                    CASE WHEN f.stato = 'PAGATA' AND f.pagata_il IS NOT NULL
                         THEN DATEDIFF(DATE(f.pagata_il), f.data) END DESC,
                    f.data ASC, f.numero ASC
                    """;
        });
        List<Fattura> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int parameter = 1;
            if (dateFrom != null) ps.setDate(parameter++, Date.valueOf(dateFrom));
            if (dateTo != null) ps.setDate(parameter++, Date.valueOf(dateTo));
            if (timeFrom != null) ps.setTime(parameter++, Time.valueOf(timeFrom));
            if (timeTo != null) ps.setTime(parameter++, Time.valueOf(timeTo));
            if (Fattura.EMESSA.equals(status) || Fattura.PAGATA.equals(status)) {
                ps.setString(parameter, status);
            }
            try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Fattura f = mappaTestata(rs);
                f.setImponibileCache(rs.getBigDecimal("imp").setScale(2, java.math.RoundingMode.HALF_UP));
                f.setIvaCache(rs.getBigDecimal("iva_tot").setScale(2, java.math.RoundingMode.HALF_UP));
                out.add(f);
            }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fatture: " + e.getMessage(), e);
        }
        return out;
    }

    public static List<Fattura> findAllDetailed() {
        List<Fattura> invoices = findAll(null, null, null, null, null, SortOrder.ISSUED_NEWEST);
        if (invoices.isEmpty()) return invoices;

        for (int offset = 0; offset < invoices.size(); offset += 500) {
            List<Fattura> batch = invoices.subList(offset, Math.min(offset + 500, invoices.size()));
            loadLines(batch);
        }
        return invoices;
    }

    public static Page findPage(int page, int limit) {
        return findPage(page, limit, null, null, null, null, null,
                SortOrder.ISSUED_NEWEST, null, true);
    }

    public static Page findPage(int page, int limit, LocalDate dateFrom, LocalDate dateTo,
                                LocalTime timeFrom, LocalTime timeTo, String status,
                                SortOrder sortOrder, String query, boolean withLines) {
        if (page < 1 || limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Pagina o limite non valido.");
        }
        SortOrder order = sortOrder == null ? SortOrder.ISSUED_NEWEST : sortOrder;
        String where = invoiceWhere(dateFrom, dateTo, timeFrom, timeTo, status, query);
        String countSql = """
                SELECT COUNT(*)
                FROM fatture f
                JOIN clienti c ON c.id = f.cliente_id
                """ + where;
        String sql = """
                SELECT f.*, c.ragione_sociale, MAX(c.email) AS cliente_email,
                  MAX(c.indirizzo) AS cliente_indirizzo, MAX(c.cap) AS cliente_cap,
                  MAX(c.citta) AS cliente_citta, MAX(c.provincia) AS cliente_provincia,
                  MAX(c.piva) AS cliente_piva, MAX(c.cf) AS cliente_cf, MAX(c.telefono) AS cliente_telefono,
                  COALESCE(SUM(%s), 0) AS imp,
                  COALESCE(SUM(%s), 0) AS iva_tot
                FROM fatture f
                JOIN clienti c ON c.id = f.cliente_id
                LEFT JOIN righe_fattura r ON r.fattura_id = f.id
                %s
                GROUP BY f.id, c.ragione_sociale
                ORDER BY %s
                LIMIT ? OFFSET ?
                """.formatted(imponibileSql("r"), ivaSql("r"), where, invoiceOrder(order));
        long offset = (long) (page - 1) * limit;
        List<Fattura> items = new ArrayList<>();
        long total;
        try (Connection c = Database.conn();
             PreparedStatement count = c.prepareStatement(countSql)) {
            bindInvoiceFilters(count, 1, dateFrom, dateTo, timeFrom, timeTo, status, query);
            try (ResultSet rs = count.executeQuery()) {
                rs.next();
                total = rs.getLong(1);
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int parameter = bindInvoiceFilters(ps, 1, dateFrom, dateTo, timeFrom, timeTo, status, query);
                ps.setInt(parameter++, limit);
                ps.setLong(parameter, offset);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Fattura invoice = mappaTestata(rs);
                        invoice.setImponibileCache(rs.getBigDecimal("imp")
                                .setScale(2, java.math.RoundingMode.HALF_UP));
                        invoice.setIvaCache(rs.getBigDecimal("iva_tot")
                                .setScale(2, java.math.RoundingMode.HALF_UP));
                        items.add(invoice);
                    }
                }
            }
            if (withLines) loadLines(c, items);
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura pagina fatture: " + e.getMessage(), e);
        }
        long totalPages = total == 0 ? 0 : (total + limit - 1) / limit;
        return new Page(items, page, limit, total, totalPages);
    }

    private static String invoiceWhere(LocalDate dateFrom, LocalDate dateTo, LocalTime timeFrom,
                                       LocalTime timeTo, String status, String query) {
        StringBuilder sql = new StringBuilder(" WHERE 1 = 1");
        if (dateFrom != null) sql.append(" AND f.data >= ?");
        if (dateTo != null) sql.append(" AND f.data <= ?");
        if (timeFrom != null) sql.append(" AND f.emessa_il IS NOT NULL AND TIME(f.emessa_il) >= ?");
        if (timeTo != null) sql.append(" AND f.emessa_il IS NOT NULL AND TIME(f.emessa_il) <= ?");
        if (Fattura.EMESSA.equals(status) || Fattura.PAGATA.equals(status)) sql.append(" AND f.stato = ?");
        if (query != null && !query.isBlank()) {
            sql.append("""
                     AND (LOWER(c.ragione_sociale) LIKE LOWER(?)
                       OR LOWER(CONCAT('FT-', f.anno, '-', CASE WHEN f.numero < 10
                            THEN LPAD(f.numero, 2, '0') ELSE LPAD(f.numero, 3, '0') END)) LIKE LOWER(?)
                       OR LOWER(CONCAT('FT-', f.anno, '-', f.numero)) LIKE LOWER(?))
                    """);
        }
        return sql.toString();
    }

    private static String invoiceOrder(SortOrder sortOrder) {
        return switch (sortOrder) {
            case ISSUED_NEWEST -> "f.data DESC, f.emessa_il DESC, f.anno DESC, f.numero DESC";
            case ISSUED_OLDEST -> "f.data ASC, f.emessa_il ASC, f.anno ASC, f.numero ASC";
            case AMOUNT_ASC -> "imp + iva_tot ASC, f.data DESC, f.numero DESC";
            case AMOUNT_DESC -> "imp + iva_tot DESC, f.data DESC, f.numero DESC";
            case COLLECTION_TIMING -> """
                    CASE WHEN f.stato = 'EMESSA' THEN 0 ELSE 1 END,
                    CASE WHEN f.stato = 'EMESSA' THEN DATEDIFF(CURRENT_DATE, f.data) END DESC,
                    CASE WHEN f.stato = 'PAGATA' AND f.pagata_il IS NOT NULL
                         THEN DATEDIFF(DATE(f.pagata_il), f.data) END DESC,
                    f.data ASC, f.numero ASC
                    """;
        };
    }

    private static int bindInvoiceFilters(PreparedStatement ps, int start, LocalDate dateFrom, LocalDate dateTo,
                                          LocalTime timeFrom, LocalTime timeTo, String status, String query)
            throws SQLException {
        int parameter = start;
        if (dateFrom != null) ps.setDate(parameter++, Date.valueOf(dateFrom));
        if (dateTo != null) ps.setDate(parameter++, Date.valueOf(dateTo));
        if (timeFrom != null) ps.setTime(parameter++, Time.valueOf(timeFrom));
        if (timeTo != null) ps.setTime(parameter++, Time.valueOf(timeTo));
        if (Fattura.EMESSA.equals(status) || Fattura.PAGATA.equals(status)) {
            ps.setString(parameter++, status);
        }
        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            ps.setString(parameter++, like);
            ps.setString(parameter++, like);
            ps.setString(parameter++, like);
        }
        return parameter;
    }

    private static void loadLines(List<Fattura> invoices) {
        try (Connection c = Database.conn()) {
            loadLines(c, invoices);
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura dettagli fatture: " + e.getMessage(), e);
        }
    }

    private static void loadLines(Connection connection, List<Fattura> invoices) throws SQLException {
        if (invoices.isEmpty()) return;
        String placeholders = String.join(",", java.util.Collections.nCopies(invoices.size(), "?"));
        String sql = "SELECT * FROM righe_fattura WHERE fattura_id IN (" + placeholders
                + ") ORDER BY fattura_id,id";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            java.util.Map<Long, Fattura> byId = invoices.stream()
                    .collect(java.util.stream.Collectors.toMap(Fattura::getId, invoice -> invoice));
            for (int i = 0; i < invoices.size(); i++) ps.setLong(i + 1, invoices.get(i).getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long invoiceId = rs.getLong("fattura_id");
                    Fattura invoice = byId.get(invoiceId);
                    if (invoice == null) throw new SQLException("Riga collegata a una fattura non caricata.");
                    invoice.getRighe().add(new RigaFattura(
                            rs.getLong("id"), invoiceId, rs.getString("descrizione"),
                            rs.getBigDecimal("quantita"), rs.getBigDecimal("prezzo_unitario"),
                            rs.getBigDecimal("sconto_percentuale"), rs.getBigDecimal("aliquota_iva"),
                            rs.getString("natura_iva")));
                }
            }
        }
    }

    public static Fattura findById(long id) {
        String sql = """
                SELECT f.*, c.ragione_sociale, c.email AS cliente_email,
                  c.indirizzo AS cliente_indirizzo, c.cap AS cliente_cap,
                  c.citta AS cliente_citta, c.provincia AS cliente_provincia,
                  c.piva AS cliente_piva, c.cf AS cliente_cf, c.telefono AS cliente_telefono
                """
                + "FROM fatture f JOIN clienti c ON c.id = f.cliente_id WHERE f.id = ?";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Fattura f = mappaTestata(rs);
                caricaRighe(c, f);
                return f;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fattura: " + e.getMessage(), e);
        }
    }

    public static synchronized int prossimoNumero(int anno) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(MAX(numero), 0) + 1 FROM fatture WHERE anno = ?")) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static synchronized Fattura salva(Fattura f) {
        for (RigaFattura row : f.getRighe()) {
            NaturaIva.validaCoerenzaAliquota(row.aliquotaIva(), row.naturaIva());
        }
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            String lock = f.getId() == 0 ? "fatture-" + f.getAnno() : null;
            boolean locked = false;
            try {
                if (lock != null) {
                    acquireNumberLock(c, lock);
                    locked = true;
                    f.setNumero(prossimoNumero(c, f.getAnno()));
                }
                if (f.getId() == 0) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO fatture (numero, anno, data, oggetto, data_scadenza, emessa_il, "
                                    + "cliente_id, stato, pagamento, note) "
                                    + "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?, ?, ?)",
                            Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, f.getNumero());
                        ps.setInt(2, f.getAnno());
                        ps.setDate(3, Date.valueOf(f.getData()));
                        ps.setString(4, f.getOggetto());
                        ps.setDate(5, f.getDataScadenza() == null ? null : Date.valueOf(f.getDataScadenza()));
                        ps.setLong(6, f.getClienteId());
                        ps.setString(7, f.getStato());
                        ps.setString(8, f.getPagamento());
                        ps.setString(9, f.getNote());
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            keys.next();
                            f.setId(keys.getLong(1));
                        }
                    }
                } else {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE fatture SET numero=?, anno=?, data=?, oggetto=?, data_scadenza=?, "
                                    + "cliente_id=?, stato=?, pagamento=?, note=? WHERE id=?")) {
                        ps.setInt(1, f.getNumero());
                        ps.setInt(2, f.getAnno());
                        ps.setDate(3, Date.valueOf(f.getData()));
                        ps.setString(4, f.getOggetto());
                        ps.setDate(5, f.getDataScadenza() == null ? null : Date.valueOf(f.getDataScadenza()));
                        ps.setLong(6, f.getClienteId());
                        ps.setString(7, f.getStato());
                        ps.setString(8, f.getPagamento());
                        ps.setString(9, f.getNote());
                        ps.setLong(10, f.getId());
                        ps.executeUpdate();
                    }
                    try (PreparedStatement del = c.prepareStatement("DELETE FROM righe_fattura WHERE fattura_id=?")) {
                        del.setLong(1, f.getId());
                        del.executeUpdate();
                    }
                }
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO righe_fattura (fattura_id, descrizione, quantita, prezzo_unitario, sconto_percentuale, aliquota_iva, natura_iva) "
                                + "VALUES (?,?,?,?,?,?,?)")) {
                    for (RigaFattura r : f.getRighe()) {
                        ins.setLong(1, f.getId());
                        ins.setString(2, r.descrizione());
                        ins.setBigDecimal(3, r.quantita());
                        ins.setBigDecimal(4, r.prezzoUnitario());
                        ins.setBigDecimal(5, r.scontoPercentuale());
                        ins.setBigDecimal(6, r.aliquotaIva());
                        ins.setString(7, NaturaIva.daCodice(r.naturaIva()).codice());
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }
                c.commit();
                return f;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseNumberLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio fattura: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("DELETE FROM fatture WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione fattura: " + e.getMessage(), e);
        }
    }

    public static void segnaPagata(long id, boolean pagata) {
        String sql = "UPDATE fatture SET stato = ?, "
                + "pagata_il = CASE WHEN ? = 'PAGATA' THEN CURRENT_TIMESTAMP ELSE NULL END WHERE id = ?";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pagata ? Fattura.PAGATA : Fattura.EMESSA);
            ps.setString(2, pagata ? Fattura.PAGATA : Fattura.EMESSA);
            ps.setLong(3, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static Stats stats(int anno) {
        String sql = """
                SELECT COUNT(DISTINCT f.id) AS n,
                  COALESCE(SUM(%s), 0) AS fatturato,
                  COALESCE(SUM(CASE WHEN f.stato = 'PAGATA' THEN %s ELSE 0 END), 0) AS incassato,
                  COUNT(DISTINCT CASE WHEN f.stato = 'EMESSA' THEN f.id END) AS aperte
                FROM fatture f LEFT JOIN righe_fattura r ON r.fattura_id = f.id
                WHERE f.anno = ?
                """.formatted(totaleSql("r"), totaleSql("r"));
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, anno);
            Stats invoices;
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                invoices = new Stats(rs.getInt("n"),
                        rs.getBigDecimal("fatturato").setScale(2, java.math.RoundingMode.HALF_UP),
                        rs.getBigDecimal("incassato").setScale(2, java.math.RoundingMode.HALF_UP),
                        rs.getInt("aperte"));
            }
            TotaliNoteCredito credits = totaliNoteCredito(c, anno);
            return new Stats(invoices.fattureAnno(),
                    invoices.fatturato().subtract(credits.totale()).setScale(2, java.math.RoundingMode.HALF_UP),
                    invoices.incassato().subtract(credits.incassate()).setScale(2, java.math.RoundingMode.HALF_UP),
                    invoices.fattureAperte());
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private record TotaliNoteCredito(BigDecimal totale, BigDecimal incassate) {
    }

    private static TotaliNoteCredito totaliNoteCredito(Connection c, int anno) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(%s),0) AS totale,
                  COALESCE(SUM(CASE WHEN f.stato='PAGATA' THEN
                    %s ELSE 0 END),0) AS incassate
                FROM note_credito nc JOIN fatture f ON f.id=nc.fattura_id
                JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                WHERE nc.anno=?
                """.formatted(totaleSql("r"), totaleSql("r"));
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Totali note di credito non disponibili.");
                return new TotaliNoteCredito(
                        rs.getBigDecimal("totale").setScale(2, java.math.RoundingMode.HALF_UP),
                        rs.getBigDecimal("incassate").setScale(2, java.math.RoundingMode.HALF_UP));
            }
        }
    }

    private static void caricaRighe(Connection c, Fattura f) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM righe_fattura WHERE fattura_id = ? ORDER BY id")) {
            ps.setLong(1, f.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    f.getRighe().add(new RigaFattura(
                            rs.getLong("id"), f.getId(), rs.getString("descrizione"),
                            rs.getBigDecimal("quantita"), rs.getBigDecimal("prezzo_unitario"),
                            rs.getBigDecimal("sconto_percentuale"), rs.getBigDecimal("aliquota_iva"),
                            rs.getString("natura_iva")));
                }
            }
        }
    }

    private static Fattura mappaTestata(ResultSet rs) throws SQLException {
        Fattura f = new Fattura();
        f.setId(rs.getLong("id"));
        f.setNumero(rs.getInt("numero"));
        f.setAnno(rs.getInt("anno"));
        f.setData(rs.getDate("data").toLocalDate());
        Date dueDate = rs.getDate("data_scadenza");
        f.setDataScadenza(dueDate == null ? null : dueDate.toLocalDate());
        Timestamp issuedAt = rs.getTimestamp("emessa_il");
        f.setEmessaIl(issuedAt == null ? null : issuedAt.toLocalDateTime());
        Timestamp paidAt = rs.getTimestamp("pagata_il");
        f.setPagataIl(paidAt == null ? null : paidAt.toLocalDateTime());
        f.setClienteId(rs.getLong("cliente_id"));
        f.setClienteDenominazione(rs.getString("ragione_sociale"));
        f.setClienteEmail(rs.getString("cliente_email"));
        f.setClienteIndirizzo(rs.getString("cliente_indirizzo"));
        f.setClienteCap(rs.getString("cliente_cap"));
        f.setClienteCitta(rs.getString("cliente_citta"));
        f.setClienteProvincia(rs.getString("cliente_provincia"));
        f.setClientePiva(rs.getString("cliente_piva"));
        f.setClienteCf(rs.getString("cliente_cf"));
        f.setClienteTelefono(rs.getString("cliente_telefono"));
        f.setStato(rs.getString("stato"));
        f.setPagamento(rs.getString("pagamento"));
        f.setNote(rs.getString("note"));
        f.setOggetto(rs.getString("oggetto"));
        return f;
    }

    private static int prossimoNumero(Connection c, int anno) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(MAX(numero),0)+1 FROM fatture WHERE anno=?")) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Numero fattura non disponibile.");
                return rs.getInt(1);
            }
        }
    }

    private static String imponibileSql(String alias) {
        return "ROUND(" + alias + ".quantita*" + alias + ".prezzo_unitario-ROUND("
                + alias + ".quantita*" + alias + ".prezzo_unitario*"
                + alias + ".sconto_percentuale/100,4),2)";
    }

    private static String totaleSql(String alias) {
        String imponibile = imponibileSql(alias);
        return "(" + imponibile + "+CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + imponibile + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END)";
    }

    private static String ivaSql(String alias) {
        return "CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + imponibileSql(alias) + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END";
    }

    private static BigDecimal money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static void acquireNumberLock(Connection c, String lock) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT GET_LOCK(?,10)")) {
            ps.setString(1, lock);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) throw new SQLException("Impossibile riservare il numero fattura.");
            }
        }
    }

    private static void releaseNumberLock(Connection c, String lock) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            ps.setString(1, lock);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new SQLException("Impossibile rilasciare il blocco numerazione fatture.");
                }
            }
        }
    }
}
