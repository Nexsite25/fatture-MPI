package com.pmi.fatture.db;

import com.pmi.fatture.model.Cliente;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ClienteDao {

    public static List<Cliente> findAll() {
        return findAll(null);
    }

    public static List<Cliente> findAll(java.time.Instant updatedSince) {
        String sql = "SELECT * FROM clienti WHERE (? IS NULL OR aggiornato_il IS NULL OR aggiornato_il >= ?) "
                + "ORDER BY ragione_sociale";
        List<Cliente> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            Timestamps.bindSince(ps, 1, updatedSince);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mappa(rs));
            }
        } catch (SQLException e) {
            if (updatedSince != null && e.getMessage() != null
                    && e.getMessage().toLowerCase().contains("aggiornato_il")) {
                return findAllFallback();
            }
            throw new RuntimeException("Errore lettura clienti: " + e.getMessage(), e);
        }
        return out;
    }

    private static List<Cliente> findAllFallback() {
        List<Cliente> out = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM clienti ORDER BY ragione_sociale");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura clienti: " + e.getMessage(), e);
        }
        return out;
    }

    public static Optional<Cliente> findById(long id) {
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM clienti WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mappa(rs));
                return Optional.empty();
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
                        "INSERT INTO clienti (ragione_sociale, piva, cf, indirizzo, cap, citta, provincia, "
                                + "email, telefono, pec, codice_destinatario, nazione) "
                                + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    riempi(ps, cl);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        long id = keys.getLong(1);
                        Timestamps.touch(c, "clienti", id);
                        return id;
                    }
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE clienti SET ragione_sociale=?, piva=?, cf=?, indirizzo=?, cap=?, citta=?, "
                                + "provincia=?, email=?, telefono=?, pec=?, codice_destinatario=?, nazione=?, "
                                + "aggiornato_il=CURRENT_TIMESTAMP WHERE id=?")) {
                    riempi(ps, cl);
                    ps.setLong(13, cl.id());
                    try {
                        ps.executeUpdate();
                    } catch (SQLException updateError) {
                        if (updateError.getMessage() != null
                                && updateError.getMessage().toLowerCase().contains("aggiornato_il")) {
                            try (PreparedStatement legacy = c.prepareStatement(
                                    "UPDATE clienti SET ragione_sociale=?, piva=?, cf=?, indirizzo=?, cap=?, citta=?, "
                                            + "provincia=?, email=?, telefono=?, pec=?, codice_destinatario=?, nazione=? "
                                            + "WHERE id=?")) {
                                riempi(legacy, cl);
                                legacy.setLong(13, cl.id());
                                legacy.executeUpdate();
                            }
                        } else throw updateError;
                    }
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
        ps.setString(10, cl.pec());
        ps.setString(11, cl.codiceDestinatario());
        ps.setString(12, cl.nazione());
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
                rs.getString("telefono"),
                columnOrEmpty(rs, "pec"),
                columnOrEmpty(rs, "codice_destinatario"),
                columnOrEmpty(rs, "nazione").isBlank() ? "IT" : columnOrEmpty(rs, "nazione"));
    }

    private static String columnOrEmpty(ResultSet rs, String column) throws SQLException {
        try {
            String value = rs.getString(column);
            return value == null ? "" : value;
        } catch (SQLException e) {
            return "";
        }
    }
}
