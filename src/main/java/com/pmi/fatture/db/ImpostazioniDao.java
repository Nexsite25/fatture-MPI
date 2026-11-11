package com.pmi.fatture.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ImpostazioniDao {

    public static String get(String chiave, String defVal) {
        String sql = "SELECT valore FROM impostazioni WHERE chiave = ?";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, chiave);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : defVal;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura impostazioni: " + e.getMessage(), e);
        }
    }

    public static void set(String chiave, String valore) {
        String sql = "INSERT INTO impostazioni (chiave, valore) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE valore = VALUES(valore)";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, chiave);
            ps.setString(2, valore);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio impostazioni: " + e.getMessage(), e);
        }
    }
}
