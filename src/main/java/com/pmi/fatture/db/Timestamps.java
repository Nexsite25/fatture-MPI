package com.pmi.fatture.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

/** Helper per aggiornato_il e filtri updated_since. */
public final class Timestamps {
    private Timestamps() {
    }

    public static void touch(Connection connection, String table, long id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE " + quote(table) + " SET aggiornato_il=? WHERE id=?")) {
            ps.setTimestamp(1, Timestamp.from(Instant.now()));
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public static void touch(String table, long id) {
        try (Connection c = Database.conn()) {
            touch(c, table, id);
        } catch (SQLException e) {
            // Colonna assente su DB non migrato: non bloccare il salvataggio.
            if (isMissingColumn(e)) return;
            throw new RuntimeException("Impossibile aggiornare aggiornato_il: " + e.getMessage(), e);
        }
    }

    public static String sinceClause(String alias) {
        String col = (alias == null || alias.isBlank()) ? "aggiornato_il" : alias + ".aggiornato_il";
        return " AND (? IS NULL OR " + col + " IS NULL OR " + col + " >= ?)";
    }

    public static int bindSince(PreparedStatement ps, int index, Instant since) throws SQLException {
        if (since == null) {
            ps.setTimestamp(index++, null);
            ps.setTimestamp(index++, null);
        } else {
            Timestamp ts = Timestamp.from(since);
            ps.setTimestamp(index++, ts);
            ps.setTimestamp(index++, ts);
        }
        return index;
    }

    private static boolean isMissingColumn(SQLException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return msg.contains("aggiornato_il") || msg.contains("column") && msg.contains("not found");
    }

    private static String quote(String identifier) {
        if (!identifier.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Nome tabella non valido.");
        }
        return "`" + identifier + "`";
    }
}
