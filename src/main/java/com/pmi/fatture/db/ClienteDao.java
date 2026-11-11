package com.pmi.fatture.db;

import com.pmi.fatture.model.Cliente;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ClienteDao {

    public static List<Cliente> findAll() {
        String sql = "SELECT * FROM clienti ORDER BY ragione_sociale";
        List<Cliente> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura clienti: " + e.getMessage(), e);
        }
        return out;
    }

    public static Cliente findById(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM clienti WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mappa(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura cliente: " + e.getMessage(), e);
        }
    }

    public static int count() {
        try (Connection c = Database.conn();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM clienti")) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static long salva(Cliente cl) {
        try (Connection c = Database.conn()) {
            if (cl.id() == 0) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO clienti (ragione_sociale, piva, cf, indirizzo, cap, citta, provincia, email, telefono) "
                                + "VALUES (?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    riempi(ps, cl);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        return keys.getLong(1);
                    }
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE clienti SET ragione_sociale=?, piva=?, cf=?, indirizzo=?, cap=?, citta=?, provincia=?, email=?, telefono=? "
                                + "WHERE id=?")) {
                    riempi(ps, cl);
                    ps.setLong(10, cl.id());
                    ps.executeUpdate();
                    return cl.id();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio cliente: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("DELETE FROM clienti WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Impossibile eliminare il cliente (esistono fatture collegate?): " + e.getMessage(), e);
        }
    }

    private static void riempi(PreparedStatement ps, Cliente cl) throws SQLException {
        ps.setString(1, cl.ragioneSociale());
        ps.setString(2, cl.piva());
        ps.setString(3, cl.cf());
        ps.setString(4, cl.indirizzo());
        ps.setString(5, cl.cap());
        ps.setString(6, cl.citta());
        ps.setString(7, cl.provincia());
        ps.setString(8, cl.email());
        ps.setString(9, cl.telefono());
    }

    static Cliente mappa(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getLong("id"),
                rs.getString("ragione_sociale"),
                rs.getString("piva"),
                rs.getString("cf"),
                rs.getString("indirizzo"),
                rs.getString("cap"),
                rs.getString("citta"),
                rs.getString("provincia"),
                rs.getString("email"),
                rs.getString("telefono"));
    }
}
