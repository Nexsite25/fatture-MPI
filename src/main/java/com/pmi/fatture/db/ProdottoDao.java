package com.pmi.fatture.db;

import com.pmi.fatture.model.Prodotto;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProdottoDao {

    public static List<Prodotto> findAll() {
        String sql = "SELECT * FROM prodotti ORDER BY descrizione";
        List<Prodotto> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura prodotti: " + e.getMessage(), e);
        }
        return out;
    }

    public static Prodotto findById(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM prodotti WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mappa(rs) : null;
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
                        return keys.getLong(1);
                    }
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE prodotti SET codice=?, descrizione=?, prezzo=?, unita_misura=?, attivo=? WHERE id=?")) {
                    riempi(ps, p);
                    ps.setLong(6, p.id());
                    ps.executeUpdate();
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
