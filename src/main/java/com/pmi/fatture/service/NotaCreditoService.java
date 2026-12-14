package com.pmi.fatture.service;

import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.NotaCredito;
import com.pmi.fatture.model.RigaDocumentoTrasporto;

import java.util.List;

public final class NotaCreditoService {
    private NotaCreditoService() {
    }

    public static NotaCredito findById(long id) {
        NotaCredito nota = DocumentoTrasportoDao.findNotaCredito(id);
        if (nota == null) throw new IllegalArgumentException("Nota di credito non trovata.");
        return nota;
    }

    public static long crea(DocumentoTrasporto ddt, List<RigaDocumentoTrasporto> righe,
                            String causale, String note) {
        return DocumentoTrasportoDao.creaNotaCredito(ddt, righe, causale, note);
    }
}
