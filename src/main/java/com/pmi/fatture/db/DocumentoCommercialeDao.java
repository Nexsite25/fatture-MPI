package com.pmi.fatture.db;

import com.pmi.fatture.model.AllegatoDdt;
import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.RigaDocumentoCommerciale;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class DocumentoCommercialeDao {
    private DocumentoCommercialeDao() {
    }

    public static List<DocumentoCommerciale> findAllUpdatedSince(java.time.Instant updatedSince) {
        List<DocumentoCommerciale> all = new ArrayList<>();
        for (DocumentoCommerciale.Categoria category : DocumentoCommerciale.Categoria.values()) {
            for (DocumentoCommerciale.Tipo type : DocumentoCommerciale.Tipo.values()) {
                all.addAll(findAll(category, type, null, null, null, null, null, null));
            }
        }
        if (updatedSince == null) return all;
        java.util.Set<Long> ids = new java.util.HashSet<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id FROM preventivi_ordini WHERE aggiornato_il IS NULL OR aggiornato_il >= ?")) {
            ps.setTimestamp(1, Timestamp.from(updatedSince));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong(1));
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("aggiornato_il")) return all;
            throw new RuntimeException("Errore filtro documenti commerciali: " + e.getMessage(), e);
        }
        return all.stream().filter(doc -> ids.contains(doc.getId())).toList();
    }

    public static List<DocumentoCommerciale> findAll(DocumentoCommerciale.Categoria categoria,
                                                       DocumentoCommerciale.Tipo tipo,
                                                       LocalDate dal, LocalDate al,
                                                       String controparte, String stato,
                                                       Boolean convertito, Boolean evaso) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.*, COALESCE(c.ragione_sociale,f.ragione_sociale) AS denominazione,
                  COALESCE(r.totale_imponibile,0) AS imponibile,
                  COALESCE(a.numero_allegati,0) AS allegati,
                  COALESCE(p.ddt_id,p.fattura_id,p.fattura_fornitore_id) AS documento_convertito_id,
                  CONCAT_WS(' · ',
                    CASE WHEN p.ddt_id IS NOT NULL THEN CONCAT('DDT ',d.serie,'/',d.anno,'/',LPAD(d.numero,3,'0')) END,
                    CASE WHEN p.fattura_id IS NOT NULL THEN CONCAT('FT-',fi.anno,'-',LPAD(fi.numero,3,'0')) END,
                    CASE WHEN p.fattura_fornitore_id IS NOT NULL THEN CONCAT('Fornitore ',ff.numero) END
                  ) AS conversione
                FROM preventivi_ordini p
                LEFT JOIN clienti c ON c.id=p.cliente_id
                LEFT JOIN fornitori f ON f.id=p.fornitore_id
                LEFT JOIN (
                  SELECT documento_id,SUM(%s) AS totale_imponibile
                  FROM righe_preventivi_ordini rp GROUP BY documento_id
                ) r ON r.documento_id=p.id
                LEFT JOIN (
                  SELECT documento_id,COUNT(*) AS numero_allegati
                  FROM allegati_preventivi_ordini GROUP BY documento_id
                ) a ON a.documento_id=p.id
                LEFT JOIN documenti_trasporto d ON d.id=p.ddt_id
                LEFT JOIN fatture fi ON fi.id=p.fattura_id
                LEFT JOIN fatture_fornitori ff ON ff.id=p.fattura_fornitore_id
                WHERE p.categoria=? AND p.tipo=?
                """.formatted(imponibileSql("rp")));
        if (dal != null) sql.append(" AND p.data>=?");
        if (al != null) sql.append(" AND p.data<=?");
        if (controparte != null && !controparte.isBlank()) {
            sql.append(" AND COALESCE(c.ragione_sociale,f.ragione_sociale) LIKE ?");
        }
        if (stato != null && !stato.isBlank() && !"Tutti".equals(stato)) sql.append(" AND p.stato=?");
        if (convertito != null) sql.append(convertito
                ? " AND (p.ddt_id IS NOT NULL OR p.fattura_id IS NOT NULL OR p.fattura_fornitore_id IS NOT NULL)"
                : " AND p.ddt_id IS NULL AND p.fattura_id IS NULL AND p.fattura_fornitore_id IS NULL");
        if (evaso != null) sql.append(" AND p.evaso=?");
        sql.append(" ORDER BY p.data DESC,p.anno DESC,p.numero DESC");

        List<DocumentoCommerciale> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            ps.setString(i++, categoria.name());
            ps.setString(i++, tipo.name());
            if (dal != null) ps.setDate(i++, Date.valueOf(dal));
            if (al != null) ps.setDate(i++, Date.valueOf(al));
            if (controparte != null && !controparte.isBlank()) ps.setString(i++, "%" + controparte.trim() + "%");
            if (stato != null && !stato.isBlank() && !"Tutti".equals(stato)) ps.setString(i++, stato);
            if (evaso != null) ps.setBoolean(i, evaso);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mappa(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura preventivi e ordini: " + e.getMessage(), e);
        }
        return result;
    }

    public static DocumentoCommerciale findById(long id) {
        String sql = """
                SELECT p.*, COALESCE(c.ragione_sociale,f.ragione_sociale) AS denominazione,
                  COALESCE((SELECT SUM(%s) FROM righe_preventivi_ordini r WHERE r.documento_id=p.id),0) AS imponibile,
                  (SELECT COUNT(*) FROM allegati_preventivi_ordini a WHERE a.documento_id=p.id) AS allegati,
                  COALESCE(p.ddt_id,p.fattura_id,p.fattura_fornitore_id) AS documento_convertito_id,
                  CONCAT_WS(' · ',
                    CASE WHEN p.ddt_id IS NOT NULL THEN CONCAT('DDT ',d.serie,'/',d.anno,'/',LPAD(d.numero,3,'0')) END,
                    CASE WHEN p.fattura_id IS NOT NULL THEN CONCAT('FT-',fi.anno,'-',LPAD(fi.numero,3,'0')) END,
                    CASE WHEN p.fattura_fornitore_id IS NOT NULL THEN CONCAT('Fornitore ',ff.numero) END
                  ) AS conversione
                FROM preventivi_ordini p
                LEFT JOIN clienti c ON c.id=p.cliente_id
                LEFT JOIN fornitori f ON f.id=p.fornitore_id
                LEFT JOIN documenti_trasporto d ON d.id=p.ddt_id
                LEFT JOIN fatture fi ON fi.id=p.fattura_id
                LEFT JOIN fatture_fornitori ff ON ff.id=p.fattura_fornitore_id
                WHERE p.id=?
                """.formatted(imponibileSql("r"));
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                DocumentoCommerciale doc = mappa(rs);
                try (PreparedStatement lines = c.prepareStatement(
                        "SELECT * FROM righe_preventivi_ordini WHERE documento_id=? ORDER BY id")) {
                    lines.setLong(1, id);
                    try (ResultSet rows = lines.executeQuery()) {
                        while (rows.next()) doc.getRighe().add(new RigaDocumentoCommerciale(
                                rows.getLong("id"), id, rows.getString("descrizione"),
                                rows.getBigDecimal("quantita"), rows.getBigDecimal("prezzo_unitario"),
                                rows.getBigDecimal("sconto_percentuale"), rows.getBigDecimal("aliquota_iva"),
                                rows.getString("natura_iva")));
                    }
                }
                return doc;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura documento commerciale: " + e.getMessage(), e);
        }
    }

    public static int prossimoNumero(DocumentoCommerciale.Categoria categoria,
                                     DocumentoCommerciale.Tipo tipo, String serie, int anno) {
        try (Connection c = Database.conn()) {
            return prossimoNumero(c, categoria, tipo, serie, anno);
        } catch (SQLException e) {
            throw new RuntimeException("Errore calcolo numero documento: " + e.getMessage(), e);
        }
    }

    public static DocumentoCommerciale salva(DocumentoCommerciale doc) {
        valida(doc);
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            String lock = doc.getId() == 0 ? lockKey(doc) : null;
            boolean locked = false;
            try {
                if (lock != null) {
                    lockNumero(c, lock);
                    locked = true;
                    doc.setNumero(prossimoNumero(c, doc.getCategoria(), doc.getTipo(),
                            doc.getSerie(), doc.getAnno()));
                    inserisciTestata(c, doc);
                } else {
                    try (PreparedStatement current = c.prepareStatement("""
                            SELECT categoria,tipo,serie,numero,anno FROM preventivi_ordini
                            WHERE id=? AND ddt_id IS NULL AND fattura_id IS NULL
                              AND fattura_fornitore_id IS NULL FOR UPDATE
                            """)) {
                        current.setLong(1, doc.getId());
                        try (ResultSet rs = current.executeQuery()) {
                            if (!rs.next()) throw new SQLException("Documento non trovato o già convertito.");
                            boolean numberingKeyChanged = !doc.getCategoria().name().equals(rs.getString("categoria"))
                                    || !doc.getTipo().name().equals(rs.getString("tipo"))
                                    || !doc.getSerie().equals(rs.getString("serie"))
                                    || doc.getAnno() != rs.getInt("anno");
                            if (numberingKeyChanged) {
                                lock = lockKey(doc);
                                lockNumero(c, lock);
                                locked = true;
                                doc.setNumero(prossimoNumero(c, doc.getCategoria(), doc.getTipo(),
                                        doc.getSerie(), doc.getAnno()));
                            } else {
                                doc.setNumero(rs.getInt("numero"));
                            }
                        }
                    }
                    try (PreparedStatement ps = c.prepareStatement("""
                            UPDATE preventivi_ordini
                            SET categoria=?,tipo=?,serie=?,numero=?,anno=?,data=?,consegna=?,
                                cliente_id=?,fornitore_id=?,riferimento=?,stato=?,evaso=?,note=?,valido_fino_al=?,
                                oggetto=?
                            WHERE id=? AND ddt_id IS NULL AND fattura_id IS NULL AND fattura_fornitore_id IS NULL
                            """)) {
                        impostaCampi(ps, doc, 1);
                        ps.setLong(16, doc.getId());
                        if (ps.executeUpdate() != 1) throw new SQLException("Il documento è convertito e non può essere modificato.");
                    }
                    try (PreparedStatement ps = c.prepareStatement(
                            "DELETE FROM righe_preventivi_ordini WHERE documento_id=?")) {
                        ps.setLong(1, doc.getId());
                        ps.executeUpdate();
                    }
                }
                inserisciRighe(c, doc);
                c.commit();
                return doc;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio documento: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("""
                DELETE FROM preventivi_ordini WHERE id=? AND ddt_id IS NULL
                  AND fattura_id IS NULL AND fattura_fornitore_id IS NULL
                """)) {
            ps.setLong(1, id);
            if (ps.executeUpdate() != 1) throw new SQLException("Documento non trovato o già convertito.");
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione documento: " + e.getMessage(), e);
        }
    }

    public static long convertiInDdt(long id) {
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            String lock = null;
            boolean locked = false;
            try {
                DocumentoCommerciale doc = lockOrigine(c, id, "ddt_id");
                lock = "ddt-" + (doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA
                        ? "VENDITA" : "ACQUISTO") + "-" + doc.getSerie() + "-" + doc.getData().getYear();
                lockNumero(c, lock);
                locked = true;
                int number = prossimoNumeroDdt(c, doc);
                long ddtId = inserisciDdt(c, doc, number);
                collegaConversione(c, id, "ddt_id", ddtId);
                c.commit();
                return ddtId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore conversione in DDT: " + e.getMessage(), e);
        }
    }

    public static long convertiInFatturaVendita(long id) {
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            boolean locked = false;
            String lock = null;
            try {
                DocumentoCommerciale doc = lockOrigine(c, id, "fattura_id");
                if (doc.getTipo() != DocumentoCommerciale.Tipo.VENDITA) {
                    throw new IllegalArgumentException("Solo i documenti di vendita generano fatture attive.");
                }
                lock = "fatture-" + doc.getData().getYear();
                lockNumero(c, lock);
                locked = true;
                int number = prossimoNumeroFattura(c, doc.getData().getYear());
                long invoiceId = inserisciFatturaVendita(c, doc, number);
                collegaConversione(c, id, "fattura_id", invoiceId);
                c.commit();
                return invoiceId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore conversione in fattura: " + e.getMessage(), e);
        }
    }

    public static long convertiInFatturaFornitore(long id, String numero, LocalDate data,
                                                   String metodoPagamento, LocalDate dataScadenza) {
        if (numero == null || numero.isBlank() || numero.trim().length() > 60 || data == null
                || metodoPagamento == null || metodoPagamento.length() > 100
                || dataScadenza != null && dataScadenza.isBefore(data)) {
            throw new IllegalArgumentException("Numero, data o dati di pagamento della fattura fornitore non validi.");
        }
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                DocumentoCommerciale doc = lockOrigine(c, id, "fattura_fornitore_id");
                if (doc.getTipo() != DocumentoCommerciale.Tipo.ACQUISTO
                        || doc.getCategoria() != DocumentoCommerciale.Categoria.ORDINE) {
                    throw new IllegalArgumentException("Solo gli ordini di acquisto generano fatture fornitore.");
                }
                long invoiceId;
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO fatture_fornitori
                          (fornitore_id,numero,data,totale,metodo_pagamento,data_scadenza,note)
                        VALUES (?,?,?,?,?,?,?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, doc.getControparteId());
                    ps.setString(2, numero.trim());
                    ps.setDate(3, Date.valueOf(data));
                    ps.setBigDecimal(4, doc.totale().setScale(2, java.math.RoundingMode.HALF_UP));
                    ps.setString(5, metodoPagamento.trim());
                    ps.setDate(6, dataScadenza == null ? null : Date.valueOf(dataScadenza));
                    ps.setString(7, "Registrata dall'ordine " + doc.numeroFormattato());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("ID fattura fornitore non restituito.");
                        invoiceId = keys.getLong(1);
                    }
                }
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO righe_fatture_fornitori
                          (fattura_fornitore_id,descrizione,quantita,prezzo_unitario,
                           sconto_percentuale,aliquota_iva,natura_iva)
                        SELECT ?,descrizione,quantita,prezzo_unitario,
                               sconto_percentuale,aliquota_iva,natura_iva
                        FROM righe_preventivi_ordini WHERE documento_id=? ORDER BY id
                        """)) {
                    ps.setLong(1, invoiceId);
                    ps.setLong(2, id);
                    if (ps.executeUpdate() != doc.getRighe().size()) {
                        throw new SQLException("Impossibile copiare tutte le righe nella fattura fornitore.");
                    }
                }
                collegaConversione(c, id, "fattura_fornitore_id", invoiceId);
                c.commit();
                return invoiceId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore registrazione fattura fornitore dall'ordine: " + e.getMessage(), e);
        }
    }

    public static void aggiungiAllegato(long documentoId, String nome, String mime, byte[] data) {
        if (nome == null || nome.isBlank() || nome.length() > 255 || data == null
                || data.length == 0 || data.length > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("Nome o dimensione allegato non validi (massimo 10 MB).");
        }
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO allegati_preventivi_ordini (documento_id,nome_file,tipo_mime,contenuto) VALUES (?,?,?,?)")) {
            ps.setLong(1, documentoId);
            ps.setString(2, nome);
            ps.setString(3, mime == null ? "application/octet-stream" : mime);
            ps.setBytes(4, data);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio allegato: " + e.getMessage(), e);
        }
    }

    public static List<AllegatoDdt> allegati(long documentoId) {
        List<AllegatoDdt> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("""
                SELECT id,nome_file,tipo_mime FROM allegati_preventivi_ordini WHERE documento_id=? ORDER BY id
                """)) {
            ps.setLong(1, documentoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(new AllegatoDdt(rs.getLong("id"), documentoId,
                        rs.getString("nome_file"), rs.getString("tipo_mime"), null));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura allegati: " + e.getMessage(), e);
        }
        return result;
    }

    public static AllegatoDdt allegato(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM allegati_preventivi_ordini WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new AllegatoDdt(rs.getLong("id"), rs.getLong("documento_id"),
                        rs.getString("nome_file"), rs.getString("tipo_mime"), rs.getBytes("contenuto"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura allegato: " + e.getMessage(), e);
        }
    }

    public static void eliminaAllegato(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "DELETE FROM allegati_preventivi_ordini WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione allegato: " + e.getMessage(), e);
        }
    }

    private static DocumentoCommerciale lockOrigine(Connection c, long id, String targetColumn) throws SQLException {
        if (!List.of("ddt_id", "fattura_id", "fattura_fornitore_id").contains(targetColumn)) {
            throw new IllegalArgumentException("Tipo di conversione non valido.");
        }
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT p.*, COALESCE(cli.ragione_sociale,forn.ragione_sociale) AS denominazione
                FROM preventivi_ordini p
                LEFT JOIN clienti cli ON cli.id=p.cliente_id
                LEFT JOIN fornitori forn ON forn.id=p.fornitore_id
                WHERE p.id=? FOR UPDATE
                """)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Documento non trovato.");
                if (rs.getObject(targetColumn) != null) {
                    throw new SQLException("Questa conversione è già stata eseguita.");
                }
                DocumentoCommerciale doc = new DocumentoCommerciale();
                doc.setId(id);
                doc.setCategoria(DocumentoCommerciale.Categoria.valueOf(rs.getString("categoria")));
                doc.setTipo(DocumentoCommerciale.Tipo.valueOf(rs.getString("tipo")));
                doc.setSerie(rs.getString("serie"));
                doc.setNumero(rs.getInt("numero"));
                doc.setAnno(rs.getInt("anno"));
                doc.setData(rs.getDate("data").toLocalDate());
                doc.setConsegna(rs.getDate("consegna") == null ? null : rs.getDate("consegna").toLocalDate());
                doc.setControparteId(rs.getLong(doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA
                        ? "cliente_id" : "fornitore_id"));
                doc.setControparte(rs.getString("denominazione"));
                doc.setOggetto(rs.getString("oggetto"));
                doc.setRiferimento(rs.getString("riferimento"));
                doc.setNote(rs.getString("note"));
                caricaRighe(c, doc);
                if (doc.getRighe().isEmpty()) throw new SQLException("Il documento non contiene righe.");
                return doc;
            }
        }
    }

    private static void caricaRighe(Connection c, DocumentoCommerciale doc) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM righe_preventivi_ordini WHERE documento_id=? ORDER BY id")) {
            ps.setLong(1, doc.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) doc.getRighe().add(new RigaDocumentoCommerciale(
                        rs.getLong("id"), doc.getId(), rs.getString("descrizione"),
                        rs.getBigDecimal("quantita"), rs.getBigDecimal("prezzo_unitario"),
                        rs.getBigDecimal("sconto_percentuale"), rs.getBigDecimal("aliquota_iva"),
                        rs.getString("natura_iva")));
            }
        }
    }

    private static void collegaConversione(Connection c, long id, String column, long targetId) throws SQLException {
        if (!List.of("ddt_id", "fattura_id", "fattura_fornitore_id").contains(column)) {
            throw new IllegalArgumentException("Tipo di conversione non valido.");
        }
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE preventivi_ordini SET """ + column + """
                =?,stato='CONVERTITO'
                WHERE id=? AND """ + column + """
                IS NULL
                """)) {
            ps.setLong(1, targetId);
            ps.setLong(2, id);
            if (ps.executeUpdate() != 1) throw new SQLException("Il documento è stato convertito da un'altra operazione.");
        }
    }

    private static int prossimoNumeroDdt(Connection c, DocumentoCommerciale doc) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(numero),0)+1 FROM documenti_trasporto
                WHERE tipo=? AND serie=? AND anno=?
                """)) {
            ps.setString(1, doc.getTipo().name());
            ps.setString(2, doc.getSerie());
            ps.setInt(3, doc.getData().getYear());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static long inserisciDdt(Connection c, DocumentoCommerciale doc, int numero) throws SQLException {
        long id;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO documenti_trasporto
                  (tipo,serie,numero,anno,data,cliente_id,fornitore_id,causale,note)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, doc.getTipo().name());
            ps.setString(2, doc.getSerie());
            ps.setInt(3, numero);
            ps.setInt(4, doc.getData().getYear());
            ps.setDate(5, Date.valueOf(doc.getData()));
            ps.setObject(6, doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA ? doc.getControparteId() : null);
            ps.setObject(7, doc.getTipo() == DocumentoCommerciale.Tipo.ACQUISTO ? doc.getControparteId() : null);
            ps.setString(8, "Da " + doc.getCategoria().name().toLowerCase() + " " + doc.numeroFormattato());
            ps.setString(9, doc.getNote());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID DDT non restituito.");
                id = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO righe_documento_trasporto
                  (ddt_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                SELECT ?,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva
                FROM righe_preventivi_ordini WHERE documento_id=?
                """)) {
            ps.setLong(1, id);
            ps.setLong(2, doc.getId());
            ps.executeUpdate();
        }
        return id;
    }

    private static long inserisciFatturaVendita(Connection c, DocumentoCommerciale doc, int numero) throws SQLException {
        long id;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO fatture (numero,anno,data,emessa_il,cliente_id,stato,pagamento,note,oggetto)
                VALUES (?,?,?,CURRENT_TIMESTAMP,?,'EMESSA',?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, numero);
            ps.setInt(2, doc.getData().getYear());
            ps.setDate(3, Date.valueOf(doc.getData()));
            ps.setLong(4, doc.getControparteId());
            ps.setString(5, ImpostazioniDao.get(
                    "fatture.pagamento_default", "Bonifico bancario 30 giorni data fattura"));
            ps.setString(6, "Generata dal " + doc.getCategoria().name().toLowerCase()
                    + " " + doc.numeroFormattato());
            ps.setString(7, doc.getOggetto());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID fattura non restituito.");
                id = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO righe_fattura
                  (fattura_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                SELECT ?,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva
                FROM righe_preventivi_ordini WHERE documento_id=?
                """)) {
            ps.setLong(1, id);
            ps.setLong(2, doc.getId());
            ps.executeUpdate();
        }
        return id;
    }

    private static int prossimoNumeroFattura(Connection c, int anno) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(MAX(numero),0)+1 FROM fatture WHERE anno=?")) {
            ps.setInt(1, anno);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int prossimoNumero(Connection c, DocumentoCommerciale.Categoria categoria,
                                      DocumentoCommerciale.Tipo tipo, String serie, int anno) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(numero),0)+1 FROM preventivi_ordini
                WHERE categoria=? AND tipo=? AND serie=? AND anno=?
                """)) {
            ps.setString(1, categoria.name());
            ps.setString(2, tipo.name());
            ps.setString(3, serie == null ? "" : serie.trim());
            ps.setInt(4, anno);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void inserisciTestata(Connection c, DocumentoCommerciale doc) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO preventivi_ordini
                  (categoria,tipo,serie,numero,anno,data,consegna,cliente_id,fornitore_id,
                   riferimento,stato,evaso,note,valido_fino_al,oggetto)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            impostaCampi(ps, doc, 1);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID documento non restituito.");
                doc.setId(keys.getLong(1));
            }
        }
    }

    private static void impostaCampi(PreparedStatement ps, DocumentoCommerciale doc, int first) throws SQLException {
        ps.setString(first, doc.getCategoria().name());
        ps.setString(first + 1, doc.getTipo().name());
        ps.setString(first + 2, doc.getSerie());
        ps.setInt(first + 3, doc.getNumero());
        ps.setInt(first + 4, doc.getAnno());
        ps.setDate(first + 5, Date.valueOf(doc.getData()));
        ps.setDate(first + 6, doc.getConsegna() == null ? null : Date.valueOf(doc.getConsegna()));
        ps.setObject(first + 7, doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA ? doc.getControparteId() : null);
        ps.setObject(first + 8, doc.getTipo() == DocumentoCommerciale.Tipo.ACQUISTO ? doc.getControparteId() : null);
        ps.setString(first + 9, doc.getRiferimento().trim());
        ps.setString(first + 10, doc.getStato());
        ps.setBoolean(first + 11, doc.isEvaso());
        ps.setString(first + 12, doc.getNote().trim());
        ps.setDate(first + 13, doc.getValidoFinoAl() == null ? null : Date.valueOf(doc.getValidoFinoAl()));
        ps.setString(first + 14, doc.getOggetto().trim());
    }

    private static void inserisciRighe(Connection c, DocumentoCommerciale doc) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO righe_preventivi_ordini
                  (documento_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                VALUES (?,?,?,?,?,?,?)
                """)) {
            for (RigaDocumentoCommerciale r : doc.getRighe()) {
                ps.setLong(1, doc.getId());
                ps.setString(2, r.descrizione().trim());
                ps.setBigDecimal(3, r.quantita());
                ps.setBigDecimal(4, r.prezzoUnitario());
                ps.setBigDecimal(5, r.scontoPercentuale());
                ps.setBigDecimal(6, r.aliquotaIva());
                ps.setString(7, com.pmi.fatture.model.NaturaIva.daCodice(r.naturaIva()).codice());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void valida(DocumentoCommerciale doc) {
        if (doc.getCategoria() == null || doc.getTipo() == null || doc.getData() == null
                || doc.getControparteId() <= 0 || doc.getRighe().isEmpty()) {
            throw new IllegalArgumentException("Tipo, data, controparte e almeno una riga sono obbligatori.");
        }
        if (doc.getConsegna() != null && doc.getConsegna().isBefore(doc.getData())) {
            throw new IllegalArgumentException("La data di consegna non può precedere la data del documento.");
        }
        if (doc.getValidoFinoAl() != null && doc.getValidoFinoAl().isBefore(doc.getData())) {
            throw new IllegalArgumentException("La validità del preventivo non può precedere la data del documento.");
        }
        if (doc.getSerie().length() > 10 || doc.getOggetto().length() > 255
                || doc.getRiferimento().length() > 160
                || doc.getNote().length() > 500 || !List.of("BOZZA", "INVIATO", "CONFERMATO",
                "PARZIALE", "EVASO", "ANNULLATO", "CONVERTITO").contains(doc.getStato())) {
            throw new IllegalArgumentException("Serie, oggetto, riferimento, note o stato non validi.");
        }
        doc.setAnno(doc.getData().getYear());
        for (RigaDocumentoCommerciale r : doc.getRighe()) {
            if (r.descrizione() == null || r.descrizione().isBlank() || r.descrizione().length() > 300
                    || r.quantita() == null || r.prezzoUnitario() == null
                    || r.scontoPercentuale() == null || r.aliquotaIva() == null
                    || r.quantita().signum() <= 0 || r.quantita().stripTrailingZeros().scale() > 3
                    || r.quantita().precision() - r.quantita().scale() > 9
                    || r.prezzoUnitario().signum() < 0 || r.prezzoUnitario().stripTrailingZeros().scale() > 2
                    || r.prezzoUnitario().precision() - r.prezzoUnitario().scale() > 10
                    || r.scontoPercentuale().signum() < 0
                    || r.scontoPercentuale().stripTrailingZeros().scale() > 2
                    || r.scontoPercentuale().compareTo(new BigDecimal("100")) > 0
                    || r.aliquotaIva().signum() < 0
                    || r.aliquotaIva().stripTrailingZeros().scale() > 2
                    || r.aliquotaIva().compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Una o più righe hanno valori non validi.");
            }
            com.pmi.fatture.model.NaturaIva.validaCoerenzaAliquota(r.aliquotaIva(), r.naturaIva());
        }
    }

    private static DocumentoCommerciale mappa(ResultSet rs) throws SQLException {
        DocumentoCommerciale doc = new DocumentoCommerciale();
        doc.setId(rs.getLong("id"));
        doc.setCategoria(DocumentoCommerciale.Categoria.valueOf(rs.getString("categoria")));
        doc.setTipo(DocumentoCommerciale.Tipo.valueOf(rs.getString("tipo")));
        doc.setSerie(rs.getString("serie"));
        doc.setNumero(rs.getInt("numero"));
        doc.setAnno(rs.getInt("anno"));
        doc.setData(rs.getDate("data").toLocalDate());
        Date delivery = rs.getDate("consegna");
        doc.setConsegna(delivery == null ? null : delivery.toLocalDate());
        Date validUntil = rs.getDate("valido_fino_al");
        doc.setValidoFinoAl(validUntil == null ? null : validUntil.toLocalDate());
        doc.setControparteId(rs.getLong(doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA
                ? "cliente_id" : "fornitore_id"));
        doc.setControparte(rs.getString("denominazione"));
        doc.setOggetto(rs.getString("oggetto"));
        doc.setRiferimento(rs.getString("riferimento"));
        doc.setStato(rs.getString("stato"));
        doc.setEvaso(rs.getBoolean("evaso"));
        doc.setNote(rs.getString("note"));
        doc.setConversione(rs.getString("conversione"));
        long target = rs.getLong("documento_convertito_id");
        doc.setDocumentoConvertitoId(rs.wasNull() ? null : target);
        doc.setDdtCreato(rs.getObject("ddt_id") != null);
        doc.setFatturaVenditaCreata(rs.getObject("fattura_id") != null);
        doc.setFatturaFornitoreRegistrata(rs.getObject("fattura_fornitore_id") != null);
        doc.setAllegati(rs.getInt("allegati"));
        doc.setImponibileCache(rs.getBigDecimal("imponibile"));
        return doc;
    }

    private static String imponibileSql(String alias) {
        return "ROUND(" + alias + ".quantita*" + alias + ".prezzo_unitario-ROUND("
                + alias + ".quantita*" + alias + ".prezzo_unitario*"
                + alias + ".sconto_percentuale/100,4),2)";
    }

    private static String lockKey(DocumentoCommerciale doc) {
        return "comm-" + doc.getCategoria() + "-" + doc.getTipo() + "-"
                + doc.getSerie() + "-" + doc.getData().getYear();
    }

    private static void lockNumero(Connection c, String lock) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT GET_LOCK(?,10)")) {
            ps.setString(1, lock);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) throw new SQLException("Impossibile riservare il numero documento.");
            }
        }
    }

    private static void releaseLock(Connection c, String lock) {
        try (PreparedStatement ps = c.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            ps.setString(1, lock);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) throw new SQLException("Blocco di numerazione non rilasciato.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Impossibile rilasciare il blocco di numerazione.", e);
        }
    }
}
