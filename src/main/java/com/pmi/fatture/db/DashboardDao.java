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
            MonetarySummary amounts = monetarySummary(c, monthStart, nextMonth);
            return new Summary(
                    amounts.billed(), amounts.collected(), amounts.outstanding(), amounts.vatCollected(),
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

    private record MonetarySummary(BigDecimal billed, BigDecimal collected,
                                   BigDecimal outstanding, BigDecimal vatCollected) {
    }

    private static MonetarySummary monetarySummary(Connection c, LocalDate monthStart,
                                                    LocalDate nextMonth) throws SQLException {
        String sql = """
                WITH periodo AS (
                  SELECT ? AS inizio_mese, ? AS inizio_mese_successivo
                ),
                fatture_totali AS (
                  SELECT f.id,f.data,f.pagata_il,f.stato,
                    COALESCE(SUM(%s),0) AS totale,
                    COALESCE(SUM(%s),0) AS iva
                  FROM fatture f
                  LEFT JOIN righe_fattura r ON r.fattura_id=f.id
                  GROUP BY f.id,f.data,f.pagata_il,f.stato
                ),
                note_totali AS (
                  SELECT nc.fattura_id,
                    COALESCE(SUM(CASE WHEN nc.data>=p.inizio_mese
                      AND nc.data<p.inizio_mese_successivo THEN %s ELSE 0 END),0) AS mese,
                    COALESCE(SUM(CASE WHEN f.stato='PAGATA' AND nc.data>=p.inizio_mese
                      AND nc.data<p.inizio_mese_successivo THEN %s ELSE 0 END),0) AS mese_pagato,
                    COALESCE(SUM(CASE WHEN f.stato='EMESSA' THEN %s ELSE 0 END),0) AS aperto,
                    COALESCE(SUM(CASE WHEN f.stato='PAGATA' AND nc.data>=p.inizio_mese
                      AND nc.data<p.inizio_mese_successivo THEN %s ELSE 0 END),0) AS iva_pagata
                  FROM note_credito nc
                  JOIN fatture f ON f.id=nc.fattura_id
                  JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                  CROSS JOIN periodo p
                  GROUP BY nc.fattura_id
                )
                SELECT
                  COALESCE(SUM(CASE WHEN ft.data>=p.inizio_mese
                    AND ft.data<p.inizio_mese_successivo THEN ft.totale ELSE 0 END),0)
                    - COALESCE(SUM(nt.mese),0) AS fatturato_mese,
                  COALESCE(SUM(CASE WHEN ft.stato='PAGATA' AND ft.pagata_il>=p.inizio_mese
                    AND ft.pagata_il<p.inizio_mese_successivo THEN ft.totale ELSE 0 END),0)
                    - COALESCE(SUM(nt.mese_pagato),0) AS incassato_mese,
                  COALESCE(SUM(CASE WHEN ft.stato='EMESSA' THEN ft.totale ELSE 0 END),0)
                    - COALESCE(SUM(nt.aperto),0) AS da_incassare,
                  COALESCE(SUM(CASE WHEN ft.stato='PAGATA' AND ft.pagata_il>=p.inizio_mese
                    AND ft.pagata_il<p.inizio_mese_successivo THEN ft.iva ELSE 0 END),0)
                    - COALESCE(SUM(nt.iva_pagata),0) AS iva_incassata
                FROM fatture_totali ft
                LEFT JOIN note_totali nt ON nt.fattura_id=ft.id
                CROSS JOIN periodo p
                """.formatted(totalSql("r"), vatSql("r"), totalSql("r"),
                totalSql("r"), totalSql("r"), vatSql("r"));
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(monthStart));
            ps.setDate(2, Date.valueOf(nextMonth));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Totali monetari non disponibili.");
                return new MonetarySummary(
                        money(rs.getBigDecimal("fatturato_mese")),
                        money(rs.getBigDecimal("incassato_mese")),
                        money(rs.getBigDecimal("da_incassare")),
                        money(rs.getBigDecimal("iva_incassata")));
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
