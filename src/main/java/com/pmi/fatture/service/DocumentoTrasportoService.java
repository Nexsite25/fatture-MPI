package com.pmi.fatture.service;

import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.db.Timestamps;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.RigaDocumentoTrasporto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DocumentoTrasportoService {
    private DocumentoTrasportoService() {
    }

    public static List<DocumentoTrasporto> findAll(DocumentoTrasporto.Tipo tipo, LocalDate dal, LocalDate al,
                                                   String controparte, String causale, Boolean fatturato) {
        return DocumentoTrasportoDao.findAll(tipo, dal, al, controparte, causale, fatturato);
    }

    public static List<DocumentoTrasporto> findAll(Instant updatedSince) {
        return DocumentoTrasportoDao.findAllUpdatedSince(updatedSince);
    }

    public static DocumentoTrasporto findById(long id) {
        return DocumentoTrasportoDao.findById(id);
    }

    public static int prossimoNumero(DocumentoTrasporto.Tipo tipo, String serie, int anno) {
        return DocumentoTrasportoDao.prossimoNumero(tipo, serie, anno);
    }

    public static DocumentoTrasporto salva(DocumentoTrasporto documento) {
        DocumentoTrasporto saved = DocumentoTrasportoDao.salva(documento);
        Timestamps.touch("documenti_trasporto", saved.getId());
        return DocumentoTrasportoDao.findById(saved.getId());
    }

    public static void elimina(long id) {
        DocumentoTrasportoDao.elimina(id);
    }

    public static long creaFattura(DocumentoTrasporto d) {
        return DocumentoTrasportoDao.creaFattura(d);
    }

    public static void collegaFatturaVendita(long ddtId, long fatturaId) {
        DocumentoTrasportoDao.collegaFatturaVendita(ddtId, fatturaId);
        Timestamps.touch("documenti_trasporto", ddtId);
    }

    public static void collegaFatturaFornitore(long ddtId, long fatturaId) {
        DocumentoTrasportoDao.collegaFatturaFornitore(ddtId, fatturaId);
        Timestamps.touch("documenti_trasporto", ddtId);
    }

    public static void scollegaFatturaFornitore(long ddtId, long fatturaId) {
        DocumentoTrasportoDao.scollegaFatturaFornitore(ddtId, fatturaId);
        Timestamps.touch("documenti_trasporto", ddtId);
    }

    public static BigDecimal residuoFattura(long fatturaId) {
        return DocumentoTrasportoDao.residuoFattura(fatturaId);
    }
}
