package com.pmi.fatture.db;

import com.pmi.fatture.model.RiepilogoIva;
import com.pmi.fatture.model.VersamentoIva;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class IvaReportDao {
    private IvaReportDao() {
    }

    public static List<RiepilogoIva> riepilogo(int anno, VersamentoIva.TipoPeriodo tipoPeriodo) {
        if (anno < 2000 || anno > 9999 || tipoPeriodo == null) {
            throw new IllegalArgumentException("Anno o periodicità IVA non validi.");
        }
        int periodCount = tipoPeriodo.numeroPeriodi();
        BigDecimal[] salesVat = valori(periodCount);
        BigDecimal[] purchaseVat = valori(periodCount);
        BigDecimal[] creditVat = valori(periodCount);
        BigDecimal[] payments = valori(periodCount);
        caricaIvaFatture(anno, salesVat);
        caricaIvaAcquisti(anno, purchaseVat);
        caricaIvaNoteCredito(anno, creditVat);
        for (VersamentoIva payment : VersamentoIvaDao.findByAnno(anno)) {
            if (payment.tipoPeriodo() == tipoPeriodo) {
                payments[payment.periodo() - 1] = payments[payment.periodo() - 1].add(payment.importo());
            }
        }
        List<RiepilogoIva> result = new ArrayList<>();
        for (int period = 1; period <= periodCount; period++) {
            BigDecimal netSalesVat = salesVat[period - 1].subtract(creditVat[period - 1])
                    .setScale(2, RoundingMode.HALF_UP);
            result.add(new RiepilogoIva(period, etichetta(period, tipoPeriodo), netSalesVat,
                    purchaseVat[period - 1].setScale(2, RoundingMode.HALF_UP),
                    payments[period - 1].setScale(2, RoundingMode.HALF_UP)));
        }
        return result;
    }

    private static void caricaIvaFatture(int anno, BigDecimal[] totals) {
        String sql = """
                SELECT %s AS periodo,COALESCE(SUM(%s),0) AS iva
                FROM fatture f JOIN righe_fattura r ON r.fattura_id=f.id
                WHERE f.anno=? GROUP BY periodo
                """.formatted(periodExpr("f", totals.length), vatSql("r"));
        caricaPeriodi(sql, anno, totals);
    }

    private static void caricaIvaNoteCredito(int anno, BigDecimal[] totals) {
        String sql = """
                SELECT %s AS periodo,COALESCE(SUM(%s),0) AS iva
                FROM note_credito nc JOIN righe_nota_credito r ON r.nota_credito_id=nc.id
                WHERE nc.anno=? GROUP BY periodo
                """.formatted(periodExpr("nc", totals.length), vatSql("r"));
        caricaPeriodi(sql, anno, totals);
    }

    private static void caricaIvaAcquisti(int anno, BigDecimal[] totals) {
        String sql = """
                SELECT %s AS periodo,COALESCE(SUM(%s),0) AS iva
                FROM fatture_fornitori f JOIN righe_fatture_fornitori r
                  ON r.fattura_fornitore_id=f.id
                WHERE YEAR(f.data)=? GROUP BY periodo
                """.formatted(periodExpr("f", totals.length), vatSql("r"));
        caricaPeriodi(sql, anno, totals);
    }

    private static void caricaPeriodi(String sql, int anno, BigDecimal[] totals) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int period = rs.getInt("periodo");
                    if (period >= 1 && period <= totals.length) {
                        totals[period - 1] = rs.getBigDecimal("iva");
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore calcolo riepilogo IVA: " + e.getMessage(), e);
        }
    }

    private static String periodExpr(String alias, int periods) {
        return periods == 12 ? "MONTH(" + alias + ".data)" : "QUARTER(" + alias + ".data)";
    }

    private static String vatSql(String alias) {
        String taxable = "ROUND(" + alias + ".quantita*" + alias + ".prezzo_unitario-ROUND("
                + alias + ".quantita*" + alias + ".prezzo_unitario*"
                + alias + ".sconto_percentuale/100,4),2)";
        return "CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + taxable + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END";
    }

    private static BigDecimal[] valori(int count) {
        BigDecimal[] values = new BigDecimal[count];
        java.util.Arrays.fill(values, BigDecimal.ZERO);
        return values;
    }

    private static String etichetta(int period, VersamentoIva.TipoPeriodo type) {
        if (type == VersamentoIva.TipoPeriodo.MENSILE) {
            return Month.of(period).getDisplayName(TextStyle.FULL, Locale.ITALIAN);
        }
        return "Trimestre " + period;
    }
}
