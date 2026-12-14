package com.pmi.fatture.service;

import com.pmi.fatture.db.DocumentoCommercialeDao;
import com.pmi.fatture.db.Timestamps;
import com.pmi.fatture.model.DocumentoCommerciale;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class DocumentoCommercialeService {
    private DocumentoCommercialeService() {
    }

    public static List<DocumentoCommerciale> findAll(DocumentoCommerciale.Categoria categoria,
                                                     DocumentoCommerciale.Tipo tipo,
                                                     LocalDate dal, LocalDate al,
                                                     String controparte, String stato,
                                                     Boolean convertito, Boolean evaso) {
        return DocumentoCommercialeDao.findAll(categoria, tipo, dal, al, controparte, stato, convertito, evaso);
    }

    public static List<DocumentoCommerciale> findAll(Instant updatedSince) {
        if (updatedSince != null) return DocumentoCommercialeDao.findAllUpdatedSince(updatedSince);
        List<DocumentoCommerciale> result = new ArrayList<>();
        for (DocumentoCommerciale.Categoria category : DocumentoCommerciale.Categoria.values()) {
            for (DocumentoCommerciale.Tipo type : DocumentoCommerciale.Tipo.values()) {
                result.addAll(DocumentoCommercialeDao.findAll(category, type, null, null,
                        null, null, null, null));
            }
        }
        return result;
    }

    public static DocumentoCommerciale findById(long id) {
        return DocumentoCommercialeDao.findById(id);
    }

    public static int prossimoNumero(DocumentoCommerciale.Categoria categoria,
                                     DocumentoCommerciale.Tipo tipo, String serie, int anno) {
        return DocumentoCommercialeDao.prossimoNumero(categoria, tipo, serie, anno);
    }

    public static DocumentoCommerciale salva(DocumentoCommerciale doc) {
        DocumentoCommerciale saved = DocumentoCommercialeDao.salva(doc);
        Timestamps.touch("preventivi_ordini", saved.getId());
        return DocumentoCommercialeDao.findById(saved.getId());
    }

    public static void elimina(long id) {
        DocumentoCommercialeDao.elimina(id);
    }

    public static long convertiInDdt(long id) {
        return DocumentoCommercialeDao.convertiInDdt(id);
    }

    public static long convertiInFatturaVendita(long id) {
        return DocumentoCommercialeDao.convertiInFatturaVendita(id);
    }

    public static long convertiInFatturaFornitore(long id, String numero, LocalDate data,
                                                  String metodoPagamento, LocalDate dataScadenza) {
        return DocumentoCommercialeDao.convertiInFatturaFornitore(id, numero, data, metodoPagamento, dataScadenza);
    }
}
