package com.pmi.fatture.db;

import com.pmi.fatture.model.Fornitore;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class FornitoreDao {
    private FornitoreDao() {
    }

    public static List<Fornitore> findAll() {
        List<Fornitore> fornitori = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM fornitori ORDER BY ragione_sociale");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                fornitori.add(new Fornitore(rs.getLong("id"), rs.getString("ragione_sociale"),
                        rs.getString("piva"), rs.getString("cf"), rs.getString("indirizzo"),
                        rs.getString("cap"), rs.getString("citta"), rs.getString("provincia"),
                        rs.getString("email"), rs.getString("telefono")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fornitori: " + e.getMessage(), e);
        }
        return fornitori;
    }

    public static Fornitore findById(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM fornitori WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Fornitore(rs.getLong("id"), rs.getString("ragione_sociale"),
                        rs.getString("piva"), rs.getString("cf"), rs.getString("indirizzo"),
                        rs.getString("cap"), rs.getString("citta"), rs.getString("provincia"),
                        rs.getString("email"), rs.getString("telefono"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fornitore: " + e.getMessage(), e);
        }
    }

    public static long salva(Fornitore f) {
        String sql = f.id() == 0
                ? "INSERT INTO fornitori (ragione_sociale,piva,cf,indirizzo,cap,citta,provincia,email,telefono) VALUES (?,?,?,?,?,?,?,?,?)"
                : "UPDATE fornitori SET ragione_sociale=?,piva=?,cf=?,indirizzo=?,cap=?,citta=?,provincia=?,email=?,telefono=? WHERE id=?";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                sql, f.id() == 0 ? Statement.RETURN_GENERATED_KEYS : Statement.NO_GENERATED_KEYS)) {
            ps.setString(1, f.ragioneSociale());
            ps.setString(2, f.piva());
            ps.setString(3, f.cf());
            ps.setString(4, f.indirizzo());
            ps.setString(5, f.cap());
            ps.setString(6, f.citta());
            ps.setString(7, f.provincia());
            ps.setString(8, f.email());
            ps.setString(9, f.telefono());
            if (f.id() != 0) ps.setLong(10, f.id());
            ps.executeUpdate();
            if (f.id() > 0) return f.id();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID fornitore non restituito.");
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio fornitore: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("DELETE FROM fornitori WHERE id=?")) {
            ps.setLong(1, id);
            if (ps.executeUpdate() == 0) throw new SQLException("Fornitore non trovato.");
        } catch (SQLException e) {
            throw new RuntimeException("Impossibile eliminare il fornitore (potrebbe avere documenti collegati): "
                    + e.getMessage(), e);
        }
    }
}
