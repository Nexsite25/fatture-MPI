package com.pmi.fatture.service;

import com.pmi.fatture.db.ProdottoDao;
import com.pmi.fatture.model.Prodotto;

import java.util.List;
import java.util.Optional;

public final class ProdottoService {
    private ProdottoService() {
    }

    public static List<Prodotto> findAll() {
        return ProdottoDao.findAll();
    }

    public static List<Prodotto> findAll(java.time.Instant updatedSince) {
        return ProdottoDao.findAll(updatedSince);
    }

    public static Optional<Prodotto> findById(long id) {
        return ProdottoDao.findById(id);
    }

    public static long salva(Prodotto prodotto) {
        if (prodotto.descrizione() == null || prodotto.descrizione().isBlank()) {
            throw new IllegalArgumentException("La descrizione prodotto è obbligatoria.");
        }
        return ProdottoDao.salva(prodotto);
    }

    public static void elimina(long id) {
        ProdottoDao.elimina(id);
    }
}
