package com.pmi.fatture.db;

import com.pmi.fatture.model.AllegatoDdt;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.FatturaFornitore;
import com.pmi.fatture.model.RigaDocumentoTrasporto;
import com.pmi.fatture.model.NotaCredito;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class DocumentoTrasportoDao {
    private DocumentoTrasportoDao() {
    }

    public static List<DocumentoTrasporto> findAllUpdatedSince(java.time.Instant updatedSince) {
        List<DocumentoTrasporto> result = new ArrayList<>();
        for (DocumentoTrasporto.Tipo type : DocumentoTrasporto.Tipo.values()) {
            result.addAll(findAll(type, null, null, null, null, null));
        }
        if (updatedSince == null) return result;
        String sql = """
                SELECT id FROM documenti_trasporto
                WHERE aggiornato_il IS NULL OR aggiornato_il >= ?
                """;
        java.util.Set<Long> ids = new java.util.HashSet<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.from(updatedSince));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong(1));
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("aggiornato_il")) {
                return result;
            }
            throw new RuntimeException("Errore filtro DDT aggiornati: " + e.getMessage(), e);
        }
        return result.stream().filter(d -> ids.contains(d.getId())).toList();
    }

    public static List<DocumentoTrasporto> findAll(DocumentoTrasporto.Tipo tipo, LocalDate dal,
                                                    LocalDate al, String controparte,
                                                    String causale, Boolean fatturato) {
        StringBuilder sql = new StringBuilder("""
                SELECT d.*, COALESCE(c.ragione_sociale, f.ragione_sociale) AS denominazione,
                  COALESCE((SELECT SUM(%s)
                    FROM righe_documento_trasporto r WHERE r.ddt_id=d.id),0) AS imponibile,
                  (SELECT COUNT(*) FROM allegati_ddt a WHERE a.ddt_id=d.id) AS allegati,
                  CASE WHEN d.tipo='VENDITA' THEN
                    CONCAT('FT-', fi.anno, '-', IF(fi.numero<10,LPAD(fi.numero,2,'0'),LPAD(fi.numero,3,'0')))
                    ELSE COALESCE(link_fatture.numeri,'') END AS fattura_numero,
                  CASE WHEN d.tipo='VENDITA' THEN d.fattura_id IS NOT NULL
                    ELSE COALESCE(link_fatture.numero_fatture,0)>0 END AS fatturato,
                  nc.id AS nota_credito_id,
                  CASE WHEN nc.id IS NULL THEN '' ELSE CONCAT('NC-',nc.anno,'-',LPAD(nc.numero,3,'0')) END AS nota_credito_numero
                FROM documenti_trasporto d
                LEFT JOIN clienti c ON c.id=d.cliente_id
                LEFT JOIN fornitori f ON f.id=d.fornitore_id
                LEFT JOIN fatture fi ON fi.id=d.fattura_id
                LEFT JOIN (
                    SELECT df.ddt_id, COUNT(*) AS numero_fatture,
                      GROUP_CONCAT(ff.numero ORDER BY ff.data SEPARATOR ', ') AS numeri
                    FROM ddt_fatture_fornitori df JOIN fatture_fornitori ff
                      ON ff.id=df.fattura_fornitore_id GROUP BY df.ddt_id
                ) link_fatture ON link_fatture.ddt_id=d.id
                LEFT JOIN note_credito nc ON nc.ddt_id=d.id
                WHERE d.tipo=?
                """.formatted(imponibileSql("r")));
        if (dal != null) sql.append(" AND d.data>=?");
        if (al != null) sql.append(" AND d.data<=?");
        if (controparte != null && !controparte.isBlank()) {
            sql.append(" AND COALESCE(c.ragione_sociale,f.ragione_sociale) LIKE ?");
        }
        if (causale != null && !causale.isBlank()) sql.append(" AND d.causale LIKE ?");
        if (fatturato != null) {
            sql.append(fatturato
                    ? " AND (d.fattura_id IS NOT NULL OR EXISTS (SELECT 1 FROM ddt_fatture_fornitori x WHERE x.ddt_id=d.id))"
                    : " AND d.fattura_id IS NULL AND NOT EXISTS (SELECT 1 FROM ddt_fatture_fornitori x WHERE x.ddt_id=d.id)");
        }
        sql.append(" ORDER BY d.data DESC, d.anno DESC, d.numero DESC");
        List<DocumentoTrasporto> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int p = 1;
            ps.setString(p++, tipo.name());
            if (dal != null) ps.setDate(p++, Date.valueOf(dal));
            if (al != null) ps.setDate(p++, Date.valueOf(al));
            if (controparte != null && !controparte.isBlank()) ps.setString(p++, "%" + controparte.trim() + "%");
            if (causale != null && !causale.isBlank()) ps.setString(p, "%" + causale.trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mappa(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura DDT: " + e.getMessage(), e);
        }
        return result;
    }

    public static DocumentoTrasporto findById(long id) {
        String sql = """
                SELECT d.*, COALESCE(c.ragione_sociale,f.ragione_sociale) AS denominazione,
                  CONCAT('FT-',fi.anno,'-',IF(fi.numero<10,LPAD(fi.numero,2,'0'),LPAD(fi.numero,3,'0'))) AS fattura_numero,
                  (SELECT COUNT(*) FROM allegati_ddt a WHERE a.ddt_id=d.id) AS allegati,
                  COALESCE((SELECT SUM(%s)
                    FROM righe_documento_trasporto r WHERE r.ddt_id=d.id),0) AS imponibile,
                  nc.id AS nota_credito_id,
                  CASE WHEN nc.id IS NULL THEN '' ELSE CONCAT('NC-',nc.anno,'-',LPAD(nc.numero,3,'0')) END AS nota_credito_numero
                FROM documenti_trasporto d
                LEFT JOIN clienti c ON c.id=d.cliente_id
                LEFT JOIN fornitori f ON f.id=d.fornitore_id
                LEFT JOIN fatture fi ON fi.id=d.fattura_id
                LEFT JOIN note_credito nc ON nc.ddt_id=d.id
                WHERE d.id=?
                """.formatted(imponibileSql("r"));
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                DocumentoTrasporto d = mappa(rs);
                caricaRighe(c, d);
                caricaFattureFornitore(c, d);
                return d;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura DDT: " + e.getMessage(), e);
        }
    }

    public static int prossimoNumero(DocumentoTrasporto.Tipo tipo, String serie, int anno) {
        String sql = """
                SELECT COALESCE(MAX(numero),0)+1 FROM documenti_trasporto
                WHERE tipo=? AND serie=? AND anno=?
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, tipo.name());
            ps.setString(2, serie == null ? "" : serie.trim());
            ps.setInt(3, anno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Numero progressivo non disponibile.");
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore calcolo numero DDT: " + e.getMessage(), e);
        }
    }

    public static DocumentoTrasporto salva(DocumentoTrasporto d) {
        valida(d);
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            String lock = d.getId() == 0
                    ? "ddt-" + d.getTipo() + "-" + d.getSerie() + "-" + d.getAnno() : null;
            boolean locked = false;
            try {
                if (lock != null) {
                    lockNumero(c, lock);
                    locked = true;
                    d.setNumero(prossimoNumero(c, d.getTipo(), d.getSerie(), d.getAnno()));
                    inserisciTestata(c, d);
                }
                else {
                    try (PreparedStatement ps = c.prepareStatement("""
                            UPDATE documenti_trasporto
                            SET serie=?,numero=?,anno=?,data=?,cliente_id=?,fornitore_id=?,causale=?,note=?,
                                destinazione_merce=?
                            WHERE id=? AND fattura_id IS NULL
                              AND NOT EXISTS (SELECT 1 FROM ddt_fatture_fornitori WHERE ddt_id=?)
                            """)) {
                        ps.setString(1, d.getSerie());
                        ps.setInt(2, d.getNumero());
                        ps.setInt(3, d.getAnno());
                        ps.setDate(4, Date.valueOf(d.getData()));
                        ps.setObject(5, d.getTipo() == DocumentoTrasporto.Tipo.VENDITA ? d.getControparteId() : null);
                        ps.setObject(6, d.getTipo() == DocumentoTrasporto.Tipo.ACQUISTO ? d.getControparteId() : null);
                        ps.setString(7, d.getCausale());
                        ps.setString(8, d.getNote());
                        ps.setString(9, d.getDestinazioneMerce());
                        ps.setLong(10, d.getId());
                        ps.setLong(11, d.getId());
                        if (ps.executeUpdate() != 1) {
                            throw new SQLException("Il DDT è collegato a una fattura e non può essere modificato.");
                        }
                    }
                    try (PreparedStatement ps = c.prepareStatement("DELETE FROM righe_documento_trasporto WHERE ddt_id=?")) {
                        ps.setLong(1, d.getId());
                        ps.executeUpdate();
                    }
                }
                inserisciRighe(c, d);
                c.commit();
                return d;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio DDT: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("""
                DELETE FROM documenti_trasporto
                WHERE id=? AND fattura_id IS NULL
                  AND NOT EXISTS (SELECT 1 FROM ddt_fatture_fornitori WHERE ddt_id=?)
                  AND NOT EXISTS (SELECT 1 FROM note_credito WHERE ddt_id=?)
                """)) {
            ps.setLong(1, id);
            ps.setLong(2, id);
            ps.setLong(3, id);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("DDT non trovato o collegato a una fattura/nota di credito; scollegare prima i documenti.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione DDT: " + e.getMessage(), e);
        }
    }

    public static void collegaFatturaFornitore(long ddtId, long fatturaId) {
        String sql = """
                INSERT INTO ddt_fatture_fornitori (ddt_id,fattura_fornitore_id)
                SELECT d.id, ff.id FROM documenti_trasporto d
                JOIN fatture_fornitori ff ON ff.id=?
                WHERE d.id=? AND d.tipo='ACQUISTO' AND d.fornitore_id=ff.fornitore_id
                  AND d.fattura_id IS NULL
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, fatturaId);
            ps.setLong(2, ddtId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("La fattura deve appartenere allo stesso fornitore del DDT.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore collegamento fattura fornitore: " + e.getMessage(), e);
        }
    }

    public static void scollegaFatturaFornitore(long ddtId, long fatturaId) {
        try (Connection c = Database.conn(); PreparedStatement ps =
                     c.prepareStatement("DELETE FROM ddt_fatture_fornitori WHERE ddt_id=? AND fattura_fornitore_id=?")) {
            ps.setLong(1, ddtId);
            ps.setLong(2, fatturaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore scollegamento fattura fornitore: " + e.getMessage(), e);
        }
    }

    public static void collegaFatturaVendita(long ddtId, long fatturaId) {
        String sql = """
                UPDATE documenti_trasporto d JOIN fatture f ON f.id=?
                SET d.fattura_id=f.id
                WHERE d.id=? AND d.tipo='VENDITA' AND d.cliente_id=f.cliente_id
                  AND d.fattura_id IS NULL
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, fatturaId);
            ps.setLong(2, ddtId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("La fattura deve appartenere allo stesso cliente e non essere già collegata.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore collegamento fattura: " + e.getMessage(), e);
        }
    }

    public static void scollegaFatturaVendita(long ddtId) {
        String sql = """
                UPDATE documenti_trasporto d
                SET d.fattura_id=NULL
                WHERE d.id=? AND d.tipo='VENDITA'
                  AND NOT EXISTS (SELECT 1 FROM note_credito nc WHERE nc.ddt_id=d.id)
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, ddtId);
            if (ps.executeUpdate() != 1) throw new SQLException("Nota di credito già generata: collegamento non rimovibile.");
        } catch (SQLException e) {
            throw new RuntimeException("Errore scollegamento fattura: " + e.getMessage(), e);
        }
    }

    public static long creaFattura(DocumentoTrasporto d) {
        if (d.getTipo() != DocumentoTrasporto.Tipo.VENDITA) throw new IllegalArgumentException("Solo i DDT di vendita generano fatture attive.");
        String lock = "fatture-" + d.getAnno();
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            boolean locked = false;
            try {
                lockNumero(c, lock);
                locked = true;
                try (PreparedStatement check = c.prepareStatement("SELECT fattura_id FROM documenti_trasporto WHERE id=? FOR UPDATE")) {
                    check.setLong(1, d.getId());
                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next() || rs.getObject(1) != null) throw new SQLException("Il DDT ha già una fattura collegata.");
                    }
                }
                int numero = prossimoNumeroFattura(c, d.getAnno());
                long fatturaId;
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO fatture (numero,anno,data,emessa_il,cliente_id,stato,pagamento,note)
                        VALUES (?,?,?,CURRENT_TIMESTAMP,?,'EMESSA',?,?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, numero);
                    ps.setInt(2, d.getAnno());
                    ps.setDate(3, Date.valueOf(d.getData()));
                    ps.setLong(4, d.getControparteId());
                    ps.setString(5, ImpostazioniDao.get(
                            "fatture.pagamento_default", "Bonifico bancario 30 giorni data fattura"));
                    ps.setString(6, "Generata dal DDT " + d.numeroFormattato());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("ID fattura non restituito.");
                        fatturaId = keys.getLong(1);
                    }
                }
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO righe_fattura
                          (fattura_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                        SELECT ?,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva
                        FROM righe_documento_trasporto WHERE ddt_id=?
                        """)) {
                    ps.setLong(1, fatturaId);
                    ps.setLong(2, d.getId());
                    if (ps.executeUpdate() == 0) throw new SQLException("Il DDT non contiene righe.");
                }
                try (PreparedStatement ps = c.prepareStatement("UPDATE documenti_trasporto SET fattura_id=? WHERE id=? AND fattura_id IS NULL")) {
                    ps.setLong(1, fatturaId);
                    ps.setLong(2, d.getId());
                    if (ps.executeUpdate() != 1) throw new SQLException("Impossibile collegare la fattura al DDT.");
                }
                c.commit();
                return fatturaId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore generazione fattura dal DDT: " + e.getMessage(), e);
        }
    }

    public static long creaNotaCredito(DocumentoTrasporto d, List<RigaDocumentoTrasporto> righe,
                                       String causale, String note) {
        if (d.getTipo() != DocumentoTrasporto.Tipo.VENDITA || d.getFatturaId() == null) {
            throw new IllegalArgumentException("Collegare prima il DDT a una fattura attiva.");
        }
        validaRigheNota(d, righe);
        if (causale.isBlank() || causale.length() > 120 || note.length() > 500) {
            throw new IllegalArgumentException("Causale obbligatoria (massimo 120 caratteri) e note entro 500 caratteri.");
        }
        BigDecimal importoNota = righe.stream()
                .map(r -> r.imponibileRiga().add(r.ivaRiga()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int annoNota = LocalDate.now().getYear();
        String lock = "note-credito-" + annoNota;
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            boolean locked = false;
            try {
                lockNumero(c, lock);
                locked = true;
                try (PreparedStatement check = c.prepareStatement("""
                        SELECT d.fattura_id,
                          COALESCE((SELECT SUM(%s) FROM righe_fattura r WHERE r.fattura_id=d.fattura_id),0) AS totale,
                          COALESCE((SELECT SUM(%s)
                            FROM righe_nota_credito nr JOIN note_credito nc ON nc.id=nr.nota_credito_id
                            WHERE nc.fattura_id=d.fattura_id),0) AS gia_stornato
                        FROM documenti_trasporto d WHERE d.id=? AND d.tipo='VENDITA' FOR UPDATE
                        """.formatted(totaleSql("r"), totaleSql("nr")))) {
                    check.setLong(1, d.getId());
                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next() || rs.getLong("fattura_id") != d.getFatturaId()) {
                            throw new SQLException("La fattura collegata al DDT è cambiata.");
                        }
                        BigDecimal residuo = rs.getBigDecimal("totale").subtract(rs.getBigDecimal("gia_stornato"));
                        if (importoNota.compareTo(residuo) > 0) {
                            throw new SQLException("La nota di credito supera il residuo della fattura dopo gli storni già registrati.");
                        }
                    }
                }
                int numero;
                try (PreparedStatement ps = c.prepareStatement("SELECT COALESCE(MAX(numero),0)+1 FROM note_credito WHERE anno=?")) {
                    ps.setInt(1, annoNota);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        numero = rs.getInt(1);
                    }
                }
                long id;
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO note_credito (numero,anno,data,cliente_id,fattura_id,ddt_id,causale,note)
                        VALUES (?,?,?,?,?,?,?,?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, numero);
                    ps.setInt(2, annoNota);
                    ps.setDate(3, Date.valueOf(LocalDate.now()));
                    ps.setLong(4, d.getControparteId());
                    ps.setLong(5, d.getFatturaId());
                    ps.setLong(6, d.getId());
                    ps.setString(7, causale);
                    ps.setString(8, note);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("ID nota di credito non restituito.");
                        id = keys.getLong(1);
                    }
                }
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO righe_nota_credito
                          (nota_credito_id,ddt_riga_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                        VALUES (?,?,?,?,?,?,?,?)
                        """)) {
                    for (RigaDocumentoTrasporto r : righe) {
                        ps.setLong(1, id);
                        ps.setLong(2, r.id());
                        ps.setString(3, r.descrizione());
                        ps.setBigDecimal(4, r.quantita());
                        ps.setBigDecimal(5, r.prezzoUnitario());
                        ps.setBigDecimal(6, r.scontoPercentuale());
                        ps.setBigDecimal(7, r.aliquotaIva());
                        ps.setString(8, com.pmi.fatture.model.NaturaIva.daCodice(r.naturaIva()).codice());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
                return id;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                if (locked) releaseLock(c, lock);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore generazione nota di credito: " + e.getMessage(), e);
        }
    }

    public static NotaCredito findNotaCredito(long id) {
        String sql = """
                SELECT nc.*, c.ragione_sociale,
                  CONCAT('FT-',f.anno,'-',IF(f.numero<10,LPAD(f.numero,2,'0'),LPAD(f.numero,3,'0'))) AS fattura_numero,
                  CONCAT(CASE WHEN d.serie='' THEN '' ELSE CONCAT(d.serie,'/') END,
                    d.anno,'/',LPAD(d.numero,3,'0')) AS ddt_numero
                FROM note_credito nc JOIN clienti c ON c.id=nc.cliente_id
                JOIN fatture f ON f.id=nc.fattura_id
                JOIN documenti_trasporto d ON d.id=nc.ddt_id
                WHERE nc.id=?
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                NotaCredito nota = new NotaCredito();
                nota.setId(rs.getLong("id"));
                nota.setNumero(rs.getInt("numero"));
                nota.setAnno(rs.getInt("anno"));
                nota.setData(rs.getDate("data").toLocalDate());
                nota.setCliente(rs.getString("ragione_sociale"));
                nota.setFatturaNumero(rs.getString("fattura_numero"));
                nota.setDdtNumero(rs.getString("ddt_numero"));
                nota.setCausale(rs.getString("causale"));
                nota.setNote(rs.getString("note"));
                try (PreparedStatement lines = c.prepareStatement(
                        "SELECT * FROM righe_nota_credito WHERE nota_credito_id=? ORDER BY id")) {
                    lines.setLong(1, id);
                    try (ResultSet rows = lines.executeQuery()) {
                        while (rows.next()) nota.getRighe().add(new RigaDocumentoTrasporto(
                                rows.getLong("ddt_riga_id"), id, rows.getString("descrizione"),
                                rows.getBigDecimal("quantita"), rows.getBigDecimal("prezzo_unitario"),
                                rows.getBigDecimal("sconto_percentuale"), rows.getBigDecimal("aliquota_iva"),
                                rows.getString("natura_iva")));
                    }
                }
                return nota;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura nota di credito: " + e.getMessage(), e);
        }
    }

    public static BigDecimal residuoFattura(long fatturaId) {
        String sql = """
                SELECT
                  COALESCE((SELECT SUM(%s) FROM righe_fattura r WHERE r.fattura_id=f.id),0)
                  - COALESCE((SELECT SUM(%s)
                    FROM righe_nota_credito nr JOIN note_credito nc ON nc.id=nr.nota_credito_id
                    WHERE nc.fattura_id=f.id),0) AS residuo
                FROM fatture f WHERE f.id=?
                """.formatted(totaleSql("r"), totaleSql("nr"));
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, fatturaId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Fattura collegata non trovata.");
                return rs.getBigDecimal("residuo").max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore calcolo residuo fattura: " + e.getMessage(), e);
        }
    }

    private static void validaRigheNota(DocumentoTrasporto d, List<RigaDocumentoTrasporto> righe) {
        if (righe == null || righe.isEmpty()) throw new IllegalArgumentException("Selezionare almeno una riga da stornare.");
        java.util.Map<Long, RigaDocumentoTrasporto> originali = new java.util.HashMap<>();
        d.getRighe().forEach(r -> originali.put(r.id(), r));
        java.util.Set<Long> selezionate = new java.util.HashSet<>();
        for (RigaDocumentoTrasporto r : righe) {
            RigaDocumentoTrasporto originale = originali.get(r.id());
            if (originale == null || !selezionate.add(r.id())
                    || r.quantita().signum() <= 0 || r.quantita().compareTo(originale.quantita()) > 0
                    || !r.descrizione().equals(originale.descrizione())
                    || r.prezzoUnitario().compareTo(originale.prezzoUnitario()) != 0
                    || r.scontoPercentuale().compareTo(originale.scontoPercentuale()) != 0
                    || r.aliquotaIva().compareTo(originale.aliquotaIva()) != 0
                    || !com.pmi.fatture.model.NaturaIva.daCodice(r.naturaIva())
                    .equals(com.pmi.fatture.model.NaturaIva.daCodice(originale.naturaIva()))) {
                throw new IllegalArgumentException("Le righe della nota devono riferirsi al DDT e non superare quantità e prezzi originali.");
            }
        }
    }

    public static void aggiungiAllegato(long ddtId, String nome, String mime, byte[] data) {
        if (data.length == 0 || data.length > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("L'allegato deve avere dimensione compresa tra 1 byte e 10 MB.");
        }
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO allegati_ddt (ddt_id,nome_file,tipo_mime,contenuto) VALUES (?,?,?,?)")) {
            ps.setLong(1, ddtId);
            ps.setString(2, nome);
            ps.setString(3, mime == null ? "application/octet-stream" : mime);
            ps.setBytes(4, data);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio allegato: " + e.getMessage(), e);
        }
    }

    public static List<AllegatoDdt> allegati(long ddtId) {
        List<AllegatoDdt> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps =
                     c.prepareStatement("SELECT id,ddt_id,nome_file,tipo_mime FROM allegati_ddt WHERE ddt_id=? ORDER BY id")) {
            ps.setLong(1, ddtId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(new AllegatoDdt(rs.getLong("id"), ddtId,
                        rs.getString("nome_file"), rs.getString("tipo_mime"), null));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura allegati: " + e.getMessage(), e);
        }
        return result;
    }

    public static AllegatoDdt allegato(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps =
                     c.prepareStatement("SELECT * FROM allegati_ddt WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new AllegatoDdt(rs.getLong("id"), rs.getLong("ddt_id"),
                        rs.getString("nome_file"), rs.getString("tipo_mime"), rs.getBytes("contenuto"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura allegato: " + e.getMessage(), e);
        }
    }

    public static void eliminaAllegato(long id) {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement("DELETE FROM allegati_ddt WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione allegato: " + e.getMessage(), e);
        }
    }

    private static void inserisciTestata(Connection c, DocumentoTrasporto d) throws SQLException {
        String sql = """
                INSERT INTO documenti_trasporto
                  (tipo,serie,numero,anno,data,cliente_id,fornitore_id,causale,note,destinazione_merce)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """;
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, d.getTipo().name());
            ps.setString(2, d.getSerie());
            ps.setInt(3, d.getNumero());
            ps.setInt(4, d.getAnno());
            ps.setDate(5, Date.valueOf(d.getData()));
            ps.setObject(6, d.getTipo() == DocumentoTrasporto.Tipo.VENDITA ? d.getControparteId() : null);
            ps.setObject(7, d.getTipo() == DocumentoTrasporto.Tipo.ACQUISTO ? d.getControparteId() : null);
            ps.setString(8, d.getCausale());
            ps.setString(9, d.getNote());
            ps.setString(10, d.getDestinazioneMerce());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("ID DDT non restituito.");
                d.setId(keys.getLong(1));
            }
        }
    }

    private static void inserisciRighe(Connection c, DocumentoTrasporto d) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO righe_documento_trasporto
                  (ddt_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                VALUES (?,?,?,?,?,?,?)
                """)) {
            for (RigaDocumentoTrasporto r : d.getRighe()) {
                ps.setLong(1, d.getId());
                ps.setString(2, r.descrizione());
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

    private static void valida(DocumentoTrasporto d) {
        if (d.getTipo() == null) throw new IllegalArgumentException("Tipo documento obbligatorio.");
        if (d.getData() == null) throw new IllegalArgumentException("Data obbligatoria.");
        if (d.getControparteId() <= 0) throw new IllegalArgumentException("Cliente o fornitore obbligatorio.");
        if (d.getNumero() <= 0 || d.getAnno() != d.getData().getYear()) throw new IllegalArgumentException("Numero o anno documento non valido.");
        if (d.getSerie().length() > 10 || d.getCausale().length() > 120 || d.getNote().length() > 500) {
            throw new IllegalArgumentException("Serie, causale o note superano la lunghezza massima consentita.");
        }
        if (d.getRighe().isEmpty()) throw new IllegalArgumentException("Inserire almeno una riga.");
        for (RigaDocumentoTrasporto r : d.getRighe()) {
            if (r.descrizione().isBlank() || r.descrizione().length() > 300
                    || r.quantita().stripTrailingZeros().scale() > 3
                    || r.prezzoUnitario().stripTrailingZeros().scale() > 2
                    || r.scontoPercentuale().stripTrailingZeros().scale() > 2
                    || r.aliquotaIva().stripTrailingZeros().scale() > 2
                    || r.quantita().precision() - r.quantita().scale() > 9
                    || r.prezzoUnitario().precision() - r.prezzoUnitario().scale() > 10
                    || r.quantita().signum() <= 0 || r.prezzoUnitario().signum() < 0
                    || r.scontoPercentuale().signum() < 0 || r.scontoPercentuale().compareTo(new BigDecimal("100")) > 0
                    || r.aliquotaIva().signum() < 0 || r.aliquotaIva().compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Una o più righe DDT contengono valori non validi.");
            }
            com.pmi.fatture.model.NaturaIva.validaCoerenzaAliquota(r.aliquotaIva(), r.naturaIva());
        }
    }

    private static void caricaRighe(Connection c, DocumentoTrasporto d) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM righe_documento_trasporto WHERE ddt_id=? ORDER BY id")) {
            ps.setLong(1, d.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) d.getRighe().add(new RigaDocumentoTrasporto(
                        rs.getLong("id"), d.getId(), rs.getString("descrizione"),
                        rs.getBigDecimal("quantita"), rs.getBigDecimal("prezzo_unitario"),
                        rs.getBigDecimal("sconto_percentuale"), rs.getBigDecimal("aliquota_iva"),
                        rs.getString("natura_iva")));
            }
        }
    }

    private static void caricaFattureFornitore(Connection c, DocumentoTrasporto d) throws SQLException {
        String sql = """
                SELECT ff.*, f.ragione_sociale FROM ddt_fatture_fornitori df
                JOIN fatture_fornitori ff ON ff.id=df.fattura_fornitore_id
                JOIN fornitori f ON f.id=ff.fornitore_id WHERE df.ddt_id=? ORDER BY ff.data DESC
                """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, d.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) d.getFattureFornitore().add(new FatturaFornitore(
                        rs.getLong("id"), rs.getLong("fornitore_id"), rs.getString("ragione_sociale"),
                        rs.getString("numero"), rs.getDate("data").toLocalDate(),
                        rs.getBigDecimal("totale"), rs.getString("note"), rs.getString("metodo_pagamento"),
                        rs.getDate("data_scadenza") == null ? null : rs.getDate("data_scadenza").toLocalDate(),
                        rs.getDate("pagata_il") == null ? null : rs.getDate("pagata_il").toLocalDate()));
            }
        }
    }

    private static DocumentoTrasporto mappa(ResultSet rs) throws SQLException {
        DocumentoTrasporto d = new DocumentoTrasporto();
        d.setId(rs.getLong("id"));
        d.setTipo(DocumentoTrasporto.Tipo.valueOf(rs.getString("tipo")));
        d.setSerie(rs.getString("serie"));
        d.setNumero(rs.getInt("numero"));
        d.setAnno(rs.getInt("anno"));
        d.setData(rs.getDate("data").toLocalDate());
        d.setControparteId(rs.getLong(d.getTipo() == DocumentoTrasporto.Tipo.VENDITA ? "cliente_id" : "fornitore_id"));
        d.setControparte(rs.getString("denominazione"));
        d.setDestinazioneMerce(rs.getString("destinazione_merce"));
        d.setCausale(rs.getString("causale"));
        d.setNote(rs.getString("note"));
        long invoiceId = rs.getLong("fattura_id");
        d.setFatturaId(rs.wasNull() ? null : invoiceId);
        d.setFatturaNumero(rs.getString("fattura_numero"));
        d.setAllegati(rs.getInt("allegati"));
        d.setImponibileCache(rs.getBigDecimal("imponibile"));
        long creditId = rs.getLong("nota_credito_id");
        d.setNotaCreditoId(rs.wasNull() ? null : creditId);
        d.setNotaCreditoNumero(rs.getString("nota_credito_numero"));
        return d;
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

    private static String imponibileSql(String alias) {
        return "ROUND(" + alias + ".quantita*" + alias + ".prezzo_unitario-ROUND("
                + alias + ".quantita*" + alias + ".prezzo_unitario*"
                + alias + ".sconto_percentuale/100,4),2)";
    }

    private static String totaleSql(String alias) {
        String imponibile = imponibileSql(alias);
        return "(" + imponibile + "+CASE WHEN " + alias + ".natura_iva='' THEN ROUND("
                + imponibile + "*" + alias + ".aliquota_iva/100,2) ELSE 0 END)";
    }

    private static int prossimoNumero(Connection c, DocumentoTrasporto.Tipo tipo, String serie, int anno)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(numero),0)+1 FROM documenti_trasporto
                WHERE tipo=? AND serie=? AND anno=?
                """)) {
            ps.setString(1, tipo.name());
            ps.setString(2, serie);
            ps.setInt(3, anno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Numero progressivo DDT non disponibile.");
                return rs.getInt(1);
            }
        }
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
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new SQLException("Il blocco di numerazione non è stato rilasciato.");
                }
            }
        } catch (SQLException e) {
            // The server releases named locks when the connection closes.
            throw new RuntimeException("Impossibile rilasciare il blocco numerazione documento.", e);
        }
    }
}
