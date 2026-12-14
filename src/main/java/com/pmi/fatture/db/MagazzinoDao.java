package com.pmi.fatture.db;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MagazzinoDao {

    public record Giacenza(long prodottoId, String codice, String descrizione, BigDecimal quantita) {
    }

    public record Movimento(long id, long prodottoId, String prodotto, LocalDate data, BigDecimal quantita,
                            String causale, String riferimento, Long ddtId, String note) {
    }

    public static List<Giacenza> giacenze() {
        String sql = """
                SELECT p.id, p.codice, p.descrizione,
                  COALESCE(SUM(m.quantita), 0) AS qta
                FROM prodotti p
                LEFT JOIN movimenti_magazzino m ON m.prodotto_id = p.id
                WHERE p.attivo = 1
                GROUP BY p.id, p.codice, p.descrizione
                ORDER BY p.descrizione
                """;
        List<Giacenza> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new Giacenza(
                        rs.getLong("id"),
                        rs.getString("codice"),
                        rs.getString("descrizione"),
                        rs.getBigDecimal("qta").setScale(3, java.math.RoundingMode.HALF_UP)));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura giacenze: " + e.getMessage(), e);
        }
        return out;
    }

    public static List<Movimento> movimenti(long prodottoId) {
        String sql = """
                SELECT m.*, p.descrizione AS prodotto
                FROM movimenti_magazzino m
                JOIN prodotti p ON p.id = m.prodotto_id
                WHERE m.prodotto_id = ?
                ORDER BY m.data DESC, m.id DESC
                """;
        List<Movimento> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, prodottoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long ddt = rs.getLong("ddt_id");
                    out.add(new Movimento(
                            rs.getLong("id"),
                            rs.getLong("prodotto_id"),
                            rs.getString("prodotto"),
                            rs.getDate("data").toLocalDate(),
                            rs.getBigDecimal("quantita"),
                            rs.getString("causale"),
                            rs.getString("riferimento"),
                            rs.wasNull() ? null : ddt,
                            rs.getString("note")));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura movimenti: " + e.getMessage(), e);
        }
        return out;
    }

    public static void registra(long prodottoId, LocalDate data, BigDecimal quantita, String causale,
                                String riferimento, Long ddtId, String note) {
        if (quantita == null || quantita.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("La quantità del movimento non può essere zero.");
        }
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO movimenti_magazzino (prodotto_id, data, quantita, causale, riferimento, ddt_id, note) "
                             + "VALUES (?,?,?,?,?,?,?)")) {
            ps.setLong(1, prodottoId);
            ps.setDate(2, Date.valueOf(data));
            ps.setBigDecimal(3, quantita);
            ps.setString(4, causale);
            ps.setString(5, riferimento == null ? "" : riferimento);
            if (ddtId == null) ps.setNull(6, Types.BIGINT);
            else ps.setLong(6, ddtId);
            ps.setString(7, note == null ? "" : note);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore registrazione movimento: " + e.getMessage(), e);
        }
    }

    /** Ricostruisce movimenti da DDT: +acquisti, -vendite, abbinando descrizione prodotto. */
    public static int ricostruisciDaDdt() {
        String sql = """
                SELECT d.id AS ddt_id, d.tipo, d.data, d.serie, d.numero, d.anno,
                       r.descrizione, r.quantita, p.id AS prodotto_id
                FROM documenti_trasporto d
                JOIN righe_documento_trasporto r ON r.ddt_id = d.id
                JOIN prodotti p ON LOWER(TRIM(p.descrizione)) = LOWER(TRIM(r.descrizione))
                """;
        int count = 0;
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                try (Statement del = c.createStatement()) {
                    del.executeUpdate("DELETE FROM movimenti_magazzino WHERE causale IN ('DDT_ACQUISTO','DDT_VENDITA')");
                }
                try (PreparedStatement ps = c.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery();
                     PreparedStatement ins = c.prepareStatement(
                             "INSERT INTO movimenti_magazzino (prodotto_id, data, quantita, causale, riferimento, ddt_id, note) "
                                     + "VALUES (?,?,?,?,?,?,?)")) {
                    while (rs.next()) {
                        String tipo = rs.getString("tipo");
                        BigDecimal qta = rs.getBigDecimal("quantita");
                        boolean acquisto = "ACQUISTO".equalsIgnoreCase(tipo);
                        BigDecimal signed = acquisto ? qta : qta.negate();
                        String causale = acquisto ? "DDT_ACQUISTO" : "DDT_VENDITA";
                        String rif = tipo + " " + rs.getString("serie") + rs.getInt("numero") + "/" + rs.getInt("anno");
                        ins.setLong(1, rs.getLong("prodotto_id"));
                        ins.setDate(2, rs.getDate("data"));
                        ins.setBigDecimal(3, signed);
                        ins.setString(4, causale);
                        ins.setString(5, rif);
                        ins.setLong(6, rs.getLong("ddt_id"));
                        ins.setString(7, "");
                        ins.addBatch();
                        count++;
                    }
                    ins.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore ricostruzione magazzino: " + e.getMessage(), e);
        }
        return count;
    }
}
