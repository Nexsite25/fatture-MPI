package com.pmi.fatture.db;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.FatturaRepository;

public final class FatturaDaoRepository implements FatturaRepository {
    @Override
    public Fattura salva(Fattura invoice) {
        return FatturaDao.salva(invoice);
    }
}
