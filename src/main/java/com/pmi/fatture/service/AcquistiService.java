package com.pmi.fatture.service;

import com.pmi.fatture.db.FatturaFornitoreDao;
import com.pmi.fatture.model.FatturaFornitore;

import java.util.List;

public final class AcquistiService {
    private AcquistiService() {
    }

    public static List<FatturaFornitore> findAll() {
        return FatturaFornitoreDao.findAll();
    }

    public static FatturaFornitore salva(FatturaFornitore invoice) {
        if (invoice.fornitoreId() <= 0) {
            throw new IllegalArgumentException("Selezionare un fornitore.");
        }
        if (invoice.numero() == null || invoice.numero().isBlank()) {
            throw new IllegalArgumentException("Il numero fattura fornitore è obbligatorio.");
        }
        return FatturaFornitoreDao.salva(invoice);
    }

    public static void segnaPagata(long id, boolean pagata) {
        FatturaFornitoreDao.segnaPagata(id, pagata);
    }
}
