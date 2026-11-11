package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record RigaFattura(long id, long fatturaId, String descrizione, BigDecimal quantita,
                          BigDecimal prezzoUnitario, BigDecimal scontoPercentuale,
                          BigDecimal aliquotaIva, String naturaIva) {

    private static final BigDecimal CENTO = new BigDecimal("100");

    public RigaFattura(long id, long fatturaId, String descrizione, BigDecimal quantita,
                       BigDecimal prezzoUnitario, BigDecimal scontoPercentuale, BigDecimal aliquotaIva) {
        this(id, fatturaId, descrizione, quantita, prezzoUnitario, scontoPercentuale, aliquotaIva, "");
    }

    public BigDecimal imponibileRiga() {
        BigDecimal base = prezzoUnitario.multiply(quantita);
        BigDecimal sconto = base.multiply(scontoPercentuale).divide(CENTO, 4, RoundingMode.HALF_UP);
        return base.subtract(sconto).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal ivaRiga() {
        if (!NaturaIva.daCodice(naturaIva).imponibile()) return BigDecimal.ZERO.setScale(2);
        return imponibileRiga().multiply(aliquotaIva).divide(CENTO, 2, RoundingMode.HALF_UP);
    }
}
