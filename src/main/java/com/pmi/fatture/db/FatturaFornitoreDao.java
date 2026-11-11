package com.pmi.fatture.db;

import com.pmi.fatture.model.FatturaFornitore;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaFatturaFornitore;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class FatturaFornitoreDao {
    private FatturaFornitoreDao() {
    }

    public static List<FatturaFornitore> findByFornitore(long fornitoreId) {
        String sql = """
                SELECT ff.*, f.ragione_sociale
                FROM fatture_fornitori ff JOIN fornitori f ON f.id=ff.fornitore_id
                WHERE ff.fornitore_id=? ORDER BY ff.data DESC, ff.id DESC
                """;
        List<FatturaFornitore> result = new ArrayList<>();
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, fornitoreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mappa(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fatture fornitore: " + e.getMessage(), e);
        }
        return result;
    }

    public static FatturaFornitore salva(FatturaFornitore invoice) {
        valida(invoice);
        BigDecimal totale = invoice.righe().stream()
                .map(row -> row.imponibileRiga().add(row.ivaRiga()))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                long id = invoice.id();
                if (id == 0) {
                    try (PreparedStatement ps = c.prepareStatement("""
                            INSERT INTO fatture_fornitori
                              (fornitore_id,numero,data,totale,metodo_pagamento,data_scadenza,pagata_il,note,
                               tipo_acquisto,importo_previsto,riferimento_ordine_lavoro,
                               metodo_pagamento_dettaglio,data_effettiva_pagamento,stato_fatturazione)
                            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                            """, Statement.RETURN_GENERATED_KEYS)) {
                        impostaTestata(ps, invoice, totale);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new SQLException("ID fattura fornitore non restituito.");
                            id = keys.getLong(1);
                        }
                    }
                } else {
                    try (PreparedStatement ps = c.prepareStatement("""
                            UPDATE fatture_fornitori SET fornitore_id=?,numero=?,data=?,totale=?,
                              metodo_pagamento=?,data_scadenza=?,pagata_il=?,note=?,tipo_acquisto=?,importo_previsto=?,
                              riferimento_ordine_lavoro=?,metodo_pagamento_dettaglio=?,
                              data_effettiva_pagamento=?,stato_fatturazione=? WHERE id=?
                            """)) {
                        impostaTestata(ps, invoice, totale);
                        ps.setLong(15, id);
                        if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Fattura fornitore non trovata.");
                    }
                    try (PreparedStatement delete = c.prepareStatement(
                            "DELETE FROM righe_fatture_fornitori WHERE fattura_fornitore_id=?")) {
                        delete.setLong(1, id);
                        delete.executeUpdate();
                    }
                }
                inserisciRighe(c, id, invoice.righe());
                c.commit();
                return new FatturaFornitore(id, invoice.fornitoreId(), invoice.fornitore(),
                        invoice.numero().trim(), invoice.data(), totale, invoice.note().trim(),
                        invoice.metodoPagamento().trim(), invoice.dataScadenza(), invoice.pagataIl(),
                        invoice.righe(), invoice.tipoAcquisto(), invoice.importoPrevisto(),
                        invoice.riferimentoOrdineLavoro(), invoice.metodoPagamentoDettaglio(),
                        invoice.dataEffettivaPagamento(), invoice.statoFatturazione());
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore salvataggio fattura fornitore: " + e.getMessage(), e);
        }
    }

    public static List<FatturaFornitore> findAll() {
        String sql = """
                SELECT ff.*, f.ragione_sociale FROM fatture_fornitori ff
                JOIN fornitori f ON f.id=ff.fornitore_id ORDER BY ff.data DESC, ff.id DESC
                """;
        List<FatturaFornitore> result = new ArrayList<>();
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(mappa(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura fatture fornitore: " + e.getMessage(), e);
        }
        return result;
    }

    public static List<FatturaFornitore> findAllDetailed() {
        List<FatturaFornitore> invoices = findAll();
        if (invoices.isEmpty()) return invoices;
        List<FatturaFornitore> detailed = new ArrayList<>(invoices.size());

        for (int offset = 0; offset < invoices.size(); offset += 500) {
            List<FatturaFornitore> batch = invoices.subList(offset, Math.min(offset + 500, invoices.size()));
            String placeholders = String.join(",", java.util.Collections.nCopies(batch.size(), "?"));
            String sql = "SELECT * FROM righe_fatture_fornitori WHERE fattura_fornitore_id IN ("
                    + placeholders + ") ORDER BY fattura_fornitore_id,id";
            java.util.Map<Long, List<RigaFatturaFornitore>> rowsByInvoice = new java.util.HashMap<>();
            try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < batch.size(); i++) {
                    ps.setLong(i + 1, batch.get(i).id());
                    rowsByInvoice.put(batch.get(i).id(), new ArrayList<>());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long invoiceId = rs.getLong("fattura_fornitore_id");
                        List<RigaFatturaFornitore> rows = rowsByInvoice.get(invoiceId);
                        if (rows == null) throw new SQLException("Riga collegata a una fattura non caricata.");
                        rows.add(new RigaFatturaFornitore(
                                rs.getLong("id"), invoiceId, rs.getString("descrizione"),
                                rs.getBigDecimal("quantita"), rs.getBigDecimal("prezzo_unitario"),
                                rs.getBigDecimal("sconto_percentuale"), rs.getBigDecimal("aliquota_iva"),
                                rs.getString("natura_iva")));
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Errore lettura dettagli fatture fornitore: " + e.getMessage(), e);
            }
            for (FatturaFornitore invoice : batch) {
                detailed.add(new FatturaFornitore(invoice.id(), invoice.fornitoreId(), invoice.fornitore(),
                        invoice.numero(), invoice.data(), invoice.totale(), invoice.note(),
                        invoice.metodoPagamento(), invoice.dataScadenza(), invoice.pagataIl(),
                        rowsByInvoice.get(invoice.id()), invoice.tipoAcquisto(), invoice.importoPrevisto(),
                        invoice.riferimentoOrdineLavoro(), invoice.metodoPagamentoDettaglio(),
                        invoice.dataEffettivaPagamento(), invoice.statoFatturazione()));
            }
        }
        return detailed;
    }

    public static FatturaFornitore findById(long id) {
        if (id <= 0) throw new IllegalArgumentException("Fattura fornitore non valida.");
        try (Connection c = Database.conn()) {
            FatturaFornitore header;
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT ff.*,f.ragione_sociale FROM fatture_fornitori ff
                    JOIN fornitori f ON f.id=ff.fornitore_id WHERE ff.id=?
                    """)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    header = mappa(rs);
                }
            }
            List<RigaFatturaFornitore> rows = new ArrayList<>();
            try (PreparedStatement lines = c.prepareStatement("""
                    SELECT * FROM righe_fatture_fornitori
                    WHERE fattura_fornitore_id=? ORDER BY id
                    """)) {
                lines.setLong(1, id);
                try (ResultSet line = lines.executeQuery()) {
                    while (line.next()) rows.add(new RigaFatturaFornitore(
                            line.getLong("id"), id, line.getString("descrizione"),
                            line.getBigDecimal("quantita"), line.getBigDecimal("prezzo_unitario"),
                            line.getBigDecimal("sconto_percentuale"), line.getBigDecimal("aliquota_iva"),
                            line.getString("natura_iva")));
                }
            }
            return new FatturaFornitore(header.id(), header.fornitoreId(), header.fornitore(),
                    header.numero(), header.data(), header.totale(), header.note(),
                    header.metodoPagamento(), header.dataScadenza(), header.pagataIl(), rows,
                    header.tipoAcquisto(), header.importoPrevisto(), header.riferimentoOrdineLavoro(),
                    header.metodoPagamentoDettaglio(), header.dataEffettivaPagamento(),
                    header.statoFatturazione());
        } catch (SQLException e) {
            throw new RuntimeException("Errore lettura dettaglio fattura fornitore: " + e.getMessage(), e);
        }
    }

    public static void aggiornaPagamento(long id, String metodoPagamento, LocalDate dataScadenza) {
        if (id <= 0 || metodoPagamento == null || metodoPagamento.length() > 100) {
            throw new IllegalArgumentException("Metodo di pagamento non valido.");
        }
        String sql = """
                UPDATE fatture_fornitori
                SET metodo_pagamento=?,metodo_pagamento_dettaglio=?,data_scadenza=?
                WHERE id=? AND (? IS NULL OR data<=?)
                """;
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, metodoPagamento.trim());
            ps.setString(2, metodoPagamento.trim());
            ps.setDate(3, dataScadenza == null ? null : Date.valueOf(dataScadenza));
            ps.setLong(4, id);
            ps.setDate(5, dataScadenza == null ? null : Date.valueOf(dataScadenza));
            ps.setDate(6, dataScadenza == null ? null : Date.valueOf(dataScadenza));
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException(
                        "Fattura fornitore non trovata oppure scadenza precedente alla data della fattura.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore aggiornamento pagamento fornitore: " + e.getMessage(), e);
        }
    }

    public static void segnaPagata(long id, boolean pagata) {
        if (id <= 0) throw new IllegalArgumentException("Fattura fornitore non valida.");
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(
                "UPDATE fatture_fornitori SET pagata_il=?,data_effettiva_pagamento=? WHERE id=?")) {
            Date paidDate = pagata ? Date.valueOf(LocalDate.now()) : null;
            ps.setDate(1, paidDate);
            ps.setDate(2, paidDate);
            ps.setLong(3, id);
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Fattura fornitore non trovata.");
        } catch (SQLException e) {
            throw new RuntimeException("Errore aggiornamento stato pagamento: " + e.getMessage(), e);
        }
    }

    public static void elimina(long id) {
        if (id <= 0) throw new IllegalArgumentException("Fattura fornitore non valida.");
        try (Connection c = Database.conn()) {
            try (PreparedStatement linked = c.prepareStatement(
                    "SELECT 1 FROM ddt_fatture_fornitori WHERE fattura_fornitore_id=? LIMIT 1")) {
                linked.setLong(1, id);
                try (ResultSet rs = linked.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalArgumentException("Scollegare prima la fattura dai DDT associati.");
                    }
                }
            }
            try (PreparedStatement delete = c.prepareStatement(
                    "DELETE FROM fatture_fornitori WHERE id=?")) {
                delete.setLong(1, id);
                if (delete.executeUpdate() != 1) throw new IllegalArgumentException("Fattura fornitore non trovata.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Errore eliminazione fattura fornitore: " + e.getMessage(), e);
        }
    }

    private static FatturaFornitore mappa(ResultSet rs) throws SQLException {
        Date dueDate = rs.getDate("data_scadenza");
        Date paidDate = rs.getDate("pagata_il");
        Date effectivePaidDate = rs.getDate("data_effettiva_pagamento");
        BigDecimal expected = rs.getBigDecimal("importo_previsto");
        return new FatturaFornitore(rs.getLong("id"), rs.getLong("fornitore_id"),
                rs.getString("ragione_sociale"), rs.getString("numero"),
                rs.getDate("data").toLocalDate(), rs.getBigDecimal("totale"), rs.getString("note"),
                rs.getString("metodo_pagamento"), dueDate == null ? null : dueDate.toLocalDate(),
                paidDate == null ? null : paidDate.toLocalDate(), List.of(),
                rs.getString("tipo_acquisto"), expected, rs.getString("riferimento_ordine_lavoro"),
                rs.getString("metodo_pagamento_dettaglio"),
                effectivePaidDate == null ? null : effectivePaidDate.toLocalDate(),
                rs.getString("stato_fatturazione"));
    }

    private static void impostaTestata(PreparedStatement ps, FatturaFornitore invoice,
                                       BigDecimal totale) throws SQLException {
        ps.setLong(1, invoice.fornitoreId());
        ps.setString(2, invoice.numero().trim());
        ps.setDate(3, Date.valueOf(invoice.data()));
        ps.setBigDecimal(4, totale);
        ps.setString(5, invoice.metodoPagamento().trim());
        ps.setDate(6, invoice.dataScadenza() == null ? null : Date.valueOf(invoice.dataScadenza()));
        LocalDate paidDate = invoice.dataEffettivaPagamento() != null
                ? invoice.dataEffettivaPagamento() : invoice.pagataIl();
        ps.setDate(7, paidDate == null ? null : Date.valueOf(paidDate));
        ps.setString(8, invoice.note().trim());
        ps.setString(9, invoice.tipoAcquisto());
        if (invoice.importoPrevisto() == null) ps.setNull(10, Types.DECIMAL);
        else ps.setBigDecimal(10, invoice.importoPrevisto());
        ps.setString(11, invoice.riferimentoOrdineLavoro().trim());
        ps.setString(12, invoice.metodoPagamentoDettaglio().trim());
        ps.setDate(13, paidDate == null ? null : Date.valueOf(paidDate));
        ps.setString(14, invoice.statoFatturazione());
    }

    private static void inserisciRighe(Connection c, long invoiceId, List<RigaFatturaFornitore> rows)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO righe_fatture_fornitori
                  (fattura_fornitore_id,descrizione,quantita,prezzo_unitario,sconto_percentuale,aliquota_iva,natura_iva)
                VALUES (?,?,?,?,?,?,?)
                """)) {
            for (RigaFatturaFornitore row : rows) {
                ps.setLong(1, invoiceId);
                ps.setString(2, row.descrizione().trim());
                ps.setBigDecimal(3, row.quantita());
                ps.setBigDecimal(4, row.prezzoUnitario());
                ps.setBigDecimal(5, row.scontoPercentuale());
                ps.setBigDecimal(6, row.aliquotaIva());
                ps.setString(7, NaturaIva.daCodice(row.naturaIva()).codice());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void valida(FatturaFornitore invoice) {
        if (invoice == null || invoice.id() < 0 || invoice.fornitoreId() <= 0
                || invoice.numero() == null || invoice.numero().isBlank() || invoice.numero().length() > 60
                || invoice.data() == null || invoice.note() == null || invoice.note().length() > 500
                || invoice.metodoPagamento() == null || invoice.metodoPagamento().length() > 100
                || invoice.tipoAcquisto() == null || !List.of(
                        "PREVISTO", "ORDINE_LAVORO", "FATTURA_EFFETTIVA").contains(invoice.tipoAcquisto())
                || invoice.importoPrevisto() != null && (invoice.importoPrevisto().signum() < 0
                        || invoice.importoPrevisto().scale() > 2
                        || invoice.importoPrevisto().precision() - invoice.importoPrevisto().scale() > 10)
                || invoice.riferimentoOrdineLavoro() == null || invoice.riferimentoOrdineLavoro().length() > 120
                || invoice.metodoPagamentoDettaglio() == null
                        || invoice.metodoPagamentoDettaglio().length() > 100
                || invoice.statoFatturazione() == null || !List.of(
                        "DA_FATTURARE", "FATTURATO_PARZIALE", "FATTURATO")
                        .contains(invoice.statoFatturazione())
                || invoice.dataScadenza() != null && invoice.dataScadenza().isBefore(invoice.data())
                || invoice.righe().isEmpty()) {
            throw new IllegalArgumentException("Dati fattura fornitore non validi: inserire almeno una riga.");
        }
        for (RigaFatturaFornitore row : invoice.righe()) {
            if (row.descrizione() == null || row.descrizione().isBlank() || row.descrizione().length() > 300
                    || row.quantita() == null || row.prezzoUnitario() == null
                    || row.scontoPercentuale() == null || row.aliquotaIva() == null
                    || row.quantita().signum() <= 0 || row.quantita().stripTrailingZeros().scale() > 3
                    || row.quantita().precision() - row.quantita().scale() > 9
                    || row.prezzoUnitario().signum() < 0 || row.prezzoUnitario().stripTrailingZeros().scale() > 2
                    || row.prezzoUnitario().precision() - row.prezzoUnitario().scale() > 10
                    || row.scontoPercentuale().signum() < 0
                    || row.scontoPercentuale().stripTrailingZeros().scale() > 2
                    || row.scontoPercentuale().compareTo(new BigDecimal("100")) > 0
                    || row.aliquotaIva().signum() < 0 || row.aliquotaIva().stripTrailingZeros().scale() > 2
                    || row.aliquotaIva().compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Una o più righe fattura fornitore non sono valide.");
            }
            NaturaIva.validaCoerenzaAliquota(row.aliquotaIva(), row.naturaIva());
        }
        BigDecimal total = invoice.righe().stream()
                .map(row -> row.imponibileRiga().add(row.ivaRiga()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.setScale(2, java.math.RoundingMode.HALF_UP).precision() > 12) {
            throw new IllegalArgumentException("Il totale supera il limite massimo gestibile.");
        }
    }
}
