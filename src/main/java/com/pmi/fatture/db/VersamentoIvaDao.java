package com.pmi.fatture.db;

import com.pmi.fatture.model.VersamentoIva;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class VersamentoIvaDao {
    private VersamentoIvaDao() {
    }

    public static List<VersamentoIva> findByAnno(int anno) {
        List<VersamentoIva> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("""
                SELECT * FROM versamenti_iva WHERE anno=?
                ORDER BY data_versamento DESC,id DESC
                """)) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mappa(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura versamenti IVA: " + e.getMessage(), e);
        }
        return result;
    }

    public static List<VersamentoIva> findAll() {
        List<VersamentoIva> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("""
                SELECT * FROM versamenti_iva
                ORDER BY data_versamento DESC,id DESC
                """);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura versamenti IVA: " + e.getMessage(), e);
        }
        return result;
    }

    public static VersamentoIva findById(long id) {
        if (id <= 0) throw new IllegalArgumentException("Versamento IVA non valido.");
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM versamenti_iva WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mappa(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura versamento IVA: " + e.getMessage(), e);
        }
    }

    public static long salva(VersamentoIva versamento) {
        valida(versamento);
        String sql = versamento.id() == 0
                ? """
                  INSERT INTO versamenti_iva
                    (tipo_periodo,anno,periodo,data_versamento,importo,riferimento,note)
                  VALUES (?,?,?,?,?,?,?)
                  """
                : """
                  UPDATE versamenti_iva SET tipo_periodo=?,anno=?,periodo=?,data_versamento=?,
                    importo=?,riferimento=?,note=? WHERE id=?
                  """;
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql,
                     versamento.id() == 0 ? Statement.RETURN_GENERATED_KEYS : Statement.NO_GENERATED_KEYS)) {
            imposta(ps, versamento);
            if (versamento.id() > 0) ps.setLong(8, versamento.id());
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Versamento IVA non trovato.");
            if (versamento.id() > 0) return versamento.id();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID versamento IVA non restituito.");
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio versamento IVA: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        if (id <= 0) throw new IllegalArgumentException("Versamento IVA non valido.");
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("DELETE FROM versamenti_iva WHERE id=?")) {
            ps.setLong(1, id);
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Versamento IVA non trovato.");
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione versamento IVA: " + e.getMessage(), e);
        }
    }

    private static void valida(VersamentoIva payment) {
        if (payment == null || payment.id() < 0 || payment.tipoPeriodo() == null
                || payment.anno() < 2000 || payment.anno() > 9999
                || payment.periodo() < 1 || payment.periodo() > payment.tipoPeriodo().numeroPeriodi()
                || payment.dataVersamento() == null || payment.importo() == null
                || payment.importo().signum() <= 0 || payment.importo().stripTrailingZeros().scale() > 2
                || payment.importo().precision() - payment.importo().scale() > 10
                || payment.riferimento() == null || payment.riferimento().length() > 160
                || payment.note() == null || payment.note().length() > 500) {
            throw new IllegalArgumentException("Dati versamento IVA non validi.");
        }
    }

    private static void imposta(PreparedStatement ps, VersamentoIva payment) throws SQLException {
        ps.setString(1, payment.tipoPeriodo().name());
        ps.setInt(2, payment.anno());
        ps.setInt(3, payment.periodo());
        ps.setDate(4, Date.valueOf(payment.dataVersamento()));
        ps.setBigDecimal(5, payment.importo());
        ps.setString(6, payment.riferimento().trim());
        ps.setString(7, payment.note().trim());
    }

    private static VersamentoIva mappa(ResultSet rs) throws SQLException {
        Date date = rs.getDate("data_versamento");
        return new VersamentoIva(rs.getLong("id"),
                VersamentoIva.TipoPeriodo.valueOf(rs.getString("tipo_periodo")),
                rs.getInt("anno"), rs.getInt("periodo"), date.toLocalDate(),
                rs.getBigDecimal("importo"), rs.getString("riferimento"), rs.getString("note"));
    }
}
