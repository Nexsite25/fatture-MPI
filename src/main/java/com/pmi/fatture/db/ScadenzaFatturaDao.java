package com.pmi.fatture.db;

import com.pmi.fatture.model.ScadenzaFattura;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ScadenzaFatturaDao {

    public static List<ScadenzaFattura> findByFattura(long fatturaId) {
        return findByFatture(List.of(fatturaId)).getOrDefault(fatturaId, List.of());
    }

    /** Carica le scadenze di più fatture in una sola query (evita N+1). */
    public static Map<Long, List<ScadenzaFattura>> findByFatture(Collection<Long> fatturaIds) {
        Map<Long, List<ScadenzaFattura>> byInvoice = new HashMap<>();
        if (fatturaIds == null || fatturaIds.isEmpty()) return byInvoice;
        List<Long> ids = fatturaIds.stream().filter(id -> id != null && id > 0).distinct().toList();
        if (ids.isEmpty()) return byInvoice;
        for (Long id : ids) byInvoice.put(id, new ArrayList<>());
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT * FROM scadenze_fattura WHERE fattura_id IN (" + placeholders
                + ") ORDER BY fattura_id, numero_rata";
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) ps.setLong(i + 1, ids.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ScadenzaFattura scadenza = mappa(rs);
                    byInvoice.computeIfAbsent(scadenza.getFatturaId(), ignored -> new ArrayList<>())
                            .add(scadenza);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura scadenze fattura: " + e.getMessage(), e);
        }
        return byInvoice;
    }

    public static void replaceAll(long fatturaId, List<ScadenzaFattura> scadenze) {
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement del = c.prepareStatement(
                        "DELETE FROM scadenze_fattura WHERE fattura_id=?")) {
                    del.setLong(1, fatturaId);
                    del.executeUpdate();
                }
                if (scadenze != null && !scadenze.isEmpty()) {
                    try (PreparedStatement ins = c.prepareStatement(
                            "INSERT INTO scadenze_fattura (fattura_id, numero_rata, data_scadenza, importo, "
                                    + "pagata_il, note) VALUES (?,?,?,?,?,?)")) {
                        for (ScadenzaFattura s : scadenze) {
                            ins.setLong(1, fatturaId);
                            ins.setInt(2, s.getNumeroRata());
                            ins.setDate(3, Date.valueOf(s.getDataScadenza()));
                            ins.setBigDecimal(4, s.getImporto());
                            if (s.getPagataIl() == null) ins.setTimestamp(5, null);
                            else ins.setTimestamp(5, Timestamp.valueOf(s.getPagataIl()));
                            ins.setString(6, s.getNote() == null ? "" : s.getNote());
                            ins.addBatch();
                        }
                        ins.executeBatch();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio scadenze fattura: " + e.getMessage(), e);
        }
    }

    public static BigDecimal totalePagato(long fatturaId) {
        String sql = "SELECT COALESCE(SUM(importo),0) FROM scadenze_fattura "
                + "WHERE fattura_id=? AND pagata_il IS NOT NULL";
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, fatturaId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1).setScale(2, java.math.RoundingMode.HALF_UP);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private static ScadenzaFattura mappa(ResultSet rs) throws SQLException {
        Timestamp paid = rs.getTimestamp("pagata_il");
        return new ScadenzaFattura(
                rs.getLong("id"),
                rs.getLong("fattura_id"),
                rs.getInt("numero_rata"),
                rs.getDate("data_scadenza").toLocalDate(),
                rs.getBigDecimal("importo"),
                paid == null ? null : paid.toLocalDateTime(),
                rs.getString("note"));
    }
}
