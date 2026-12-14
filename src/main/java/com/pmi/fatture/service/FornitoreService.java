package com.pmi.fatture.service;

import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.Fornitore;

import java.util.List;
import java.util.Optional;

public final class FornitoreService {
    private FornitoreService() {
    }

    public static List<Fornitore> findAll() {
        return FornitoreDao.findAll();
    }

    public static List<Fornitore> findAll(java.time.Instant updatedSince) {
        return FornitoreDao.findAll(updatedSince);
    }

    public static Optional<Fornitore> findById(long id) {
        return FornitoreDao.findById(id);
    }

    public static long salva(Fornitore fornitore) {
        if (fornitore.ragioneSociale() == null || fornitore.ragioneSociale().isBlank()) {
            throw new IllegalArgumentException("La ragione sociale è obbligatoria.");
        }
        return FornitoreDao.salva(fornitore);
    }

    public static void elimina(long id) {
        FornitoreDao.elimina(id);
    }
}
