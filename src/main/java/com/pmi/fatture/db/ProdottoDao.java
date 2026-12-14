package com.pmi.fatture.db;

import com.pmi.fatture.model.Prodotto;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProdottoDao {

    public static List<Prodotto> findAll() {
        return findAll(null);
    }

    public static List<Prodotto> findAll(java.time.Instant updatedSince) {
        String sql = "SELECT * FROM prodotti WHERE (? IS NULL OR aggiornato_il IS NULL OR aggiornato_il >= ?) "
                + "ORDER BY descrizione";
        List<Prodotto> out = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            Timestamps.bindSince(ps, 1, updatedSince);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mappa(rs));
            }
        } catch (SQLException e) {
            if (updatedSince != null && e.getMessage() != null
                    && e.getMessage().toLowerCase().contains("aggiornato_il")) {
                return findAllFallback();
            }
            throw new RuntimeException("Errore lettura prodotti: " + e.getMessage(), e);
        }
        return out;
    }

    private static List<Prodotto> findAllFallback() {
        List<Prodotto> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM prodotti ORDER BY descrizione");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura prodotti: " + e.getMessage(), e);
        }
        return out;
    }

    public static Optional<Prodotto> findById(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM prodotti WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mappa(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura prodotto: " + e.getMessage(), e);
        }
    }

    public static long salva(Prodotto p) {
        try (Connection c = Database.conn()) {
            if (p.id() == 0) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO prodotti (codice, descrizione, prezzo, unita_misura, attivo) VALUES (?,?,?,?,?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    riempi(ps, p);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        long id = keys.getLong(1);
                        Timestamps.touch(c, "prodotti", id);
                        return id;
                    }
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE prodotti SET codice=?, descrizione=?, prezzo=?, unita_misura=?, attivo=? WHERE id=?")) {
                    riempi(ps, p);
                    ps.setLong(6, p.id());
                    ps.executeUpdate();
                    Timestamps.touch(c, "prodotti", p.id());
                    return p.id();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio prodotto: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("DELETE FROM prodotti WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione prodotto: " + e.getMessage(), e);
        }
    }

    private static void riempi(PreparedStatement ps, Prodotto p) throws SQLException {
        ps.setString(1, p.codice());
        ps.setString(2, p.descrizione());
        ps.setBigDecimal(3, p.prezzo());
        ps.setString(4, p.unitaMisura());
        ps.setBoolean(5, p.attivo());
    }

    static Prodotto mappa(ResultSet rs) throws SQLException {
        return new Prodotto(
                rs.getLong("id"),
                rs.getString("codice"),
                rs.getString("descrizione"),
                rs.getBigDecimal("prezzo"),
                rs.getString("unita_misura"),
                rs.getBoolean("attivo"));
    }
}
