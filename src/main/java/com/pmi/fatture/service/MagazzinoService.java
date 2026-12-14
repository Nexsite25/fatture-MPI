package com.pmi.fatture.service;

import com.pmi.fatture.db.MagazzinoDao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class MagazzinoService {
    private MagazzinoService() {
    }

    public static List<MagazzinoDao.Giacenza> giacenze() {
        return MagazzinoDao.giacenze();
    }

    public static List<MagazzinoDao.Movimento> movimenti(long prodottoId) {
        return MagazzinoDao.movimenti(prodottoId);
    }

    public static void registra(long prodottoId, LocalDate data, BigDecimal quantita, String causale,
                                String riferimento, Long ddtId, String note) {
        MagazzinoDao.registra(prodottoId, data, quantita, causale, riferimento, ddtId, note);
    }

    public static int ricostruisciDaDdt() {
        return MagazzinoDao.ricostruisciDaDdt();
    }
}
