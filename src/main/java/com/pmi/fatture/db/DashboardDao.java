package com.pmi.fatture.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public final class DashboardDao {
    public record Summary(BigDecimal fatturatoMese, BigDecimal incassatoMese,
                          BigDecimal daIncassare, BigDecimal ivaIncassata,
                          int ordiniInAttesa, int preventiviInScadenza, int ddtDaFatturare) {
    }

    private DashboardDao() {
    }

    public static Summary summary(LocalDate today) {
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate nextMonth = monthStart.plusMonths(1);
        try (Connection c = Database.conn()) {
            BigDecimal billed = sumInvoices(c, totalSql("r"), "f.data >= ? AND f.data < ?",
                    monthStart, nextMonth)
                    .subtract(sumCredits(c, totalSql("r"), "nc.data >= ? AND nc.data < ?",
                            monthStart, nextMonth));
            BigDecimal collected = sumInvoices(c, totalSql("r"),
                    "f.stato='PAGATA' AND f.pagata_il >= ? AND f.pagata_il < ?",
                    monthStart, nextMonth)
                    .subtract(sumCredits(c, totalSql("r"),
                            "f.stato='PAGATA' AND nc.data >= ? AND nc.data < ?",
                            monthStart, nextMonth));
            BigDecimal outstanding = sumInvoices(c, totalSql("r"), "f.stato='EMESSA'", null, null)
                    .subtract(sumCredits(c, totalSql("r"), "f.stato='EMESSA'", null, null));
            BigDecimal vatCollected = sumInvoices(c, vatSql("r"),
                    "f.stato='PAGATA' AND f.pagata_il >= ? AND f.pagata_il < ?",
                    monthStart, nextMonth)
                    .subtract(sumCredits(c, vatSql("r"),
                            "f.stato='PAGATA' AND nc.data >= ? AND nc.data < ?",
                            monthStart, nextMonth));
            return new Summary(
                    money(billed), money(collected), money(outstanding), money(vatCollected),
                    count(c, """
                            SELECT COUNT(*) FROM preventivi_ordini
                            WHERE categoria='ORDINE' AND tipo='ACQUISTO' AND evaso=0
                              AND stato NOT IN ('ANNULLATO','EVASO','CONVERTITO')
                            """, null, null),
                    count(c, """
                            SELECT COUNT(*) FROM preventivi_ordini
                            WHERE categoria='PREVENTIVO' AND tipo='VENDITA'
                              AND stato NOT IN ('ANNULLATO','CONVERTITO')
                              AND valido_fino_al >= ? AND valido_fino_al <= ?
                            """, today, today.plusDays(30)),
                    count(c, """
                            SELECT COUNT(*) FROM documenti_trasporto
                            WHERE tipo='VENDITA' AND fattura_id IS NULL
                            """, null, null));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura riepilogo dashboard: " + e.getMessage(), e);
        }
    }

    private static BigDecimal sumInvoices(Connection c, String amount, String filter,
                                          LocalDate from, LocalDate to) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(importo),0) FROM (
                  SELECT f.id,COALESCE(SUM(%s),0) AS importo
                  FROM fatture f LEFT JOIN righe_fattura r ON r.fattura_id=f.id
                  %s
                  GROUP BY f.id
                ) totali
                """.formatted(amount, filter.isBlank() ? "" : "WHERE " + filter);
        return queryAmount(c, sql, from, to);
    }

    private static BigDecimal sumCredits(Connection c, String amount, String filter,
                                         LocalDate from, LocalDate to) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(importo),0) FROM (
                  SELECT nc.id,COALESCE(SUM(%s),0) AS importo
                  FROM note_credito nc
                  JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                  JOIN fatture f ON f.id=nc.fattura_id
                  %s
                  GROUP BY nc.id
                ) totali
                """.formatted(amount, filter.isBlank() ? "" : "WHERE " + filter);
        return queryAmount(c, sql, from, to);
    }

    private static BigDecimal queryAmount(Connection c, String sql,
                                          LocalDate from, LocalDate to) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (from != null && to != null) {
                ps.setDate(1, Date.valueOf(from));
                ps.setDate(2, Date.valueOf(to));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Totale non disponibile.");
                return money(rs.getBigDecimal(1));
            }
        }
    }

    private static int count(Connection c, String sql, LocalDate from, LocalDate to) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (from != null && to != null) {
                ps.setDate(1, Date.valueOf(from));
                ps.setDate(2, Date.valueOf(to));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Conteggio non disponibile.");
                return rs.getInt(1);
            }
        }
    }

    private static BigDecimal money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
    }

    private static String imponibileSql(String alias) {
        return "ROUND(" + alias + ".quantita*" + alias + ".prezzo_unitario-ROUND("
                + alias + ".quantita*" + alias + ".prezzo_unitario*"
                + alias + ".sconto_percentuale/100,4),2)";
    }

    private static String totalSql(String alias) {
        String taxable = imponibileSql(alias);
        return "(" + taxable + "+CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + taxable + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END)";
    }

    private static String vatSql(String alias) {
        return "CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + imponibileSql(alias) + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END";
    }
}
