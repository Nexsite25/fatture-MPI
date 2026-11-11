package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;

@FunctionalInterface
public interface FatturaRepository {
    Fattura salva(Fattura invoice);
}
