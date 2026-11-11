package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record RigaDocumentoTrasporto(long id, long documentoId, String descrizione,
                                     BigDecimal quantita, BigDecimal prezzoUnitario,
                                     BigDecimal scontoPercentuale, BigDecimal aliquotaIva,
                                     String naturaIva) {
    public RigaDocumentoTrasporto(long id, long documentoId, String descrizione,
                                  BigDecimal quantita, BigDecimal prezzoUnitario,
                                  BigDecimal scontoPercentuale, BigDecimal aliquotaIva) {
        this(id, documentoId, descrizione, quantita, prezzoUnitario, scontoPercentuale, aliquotaIva, "");
    }

    public BigDecimal imponibileRiga() {
        BigDecimal base = quantita.multiply(prezzoUnitario);
        BigDecimal sconto = base.multiply(scontoPercentuale)
                .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        return base.subtract(sconto).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal ivaRiga() {
        if (!NaturaIva.daCodice(naturaIva).imponibile()) return BigDecimal.ZERO.setScale(2);
        return imponibileRiga().multiply(aliquotaIva)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    public RigaDocumentoTrasporto senzaId() {
        return new RigaDocumentoTrasporto(0, 0, descrizione, quantita, prezzoUnitario,
                scontoPercentuale, aliquotaIva, naturaIva);
    }
}
