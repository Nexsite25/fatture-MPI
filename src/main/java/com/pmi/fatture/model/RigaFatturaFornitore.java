package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record RigaFatturaFornitore(long id, long fatturaId, String descrizione,
                                   BigDecimal quantita, BigDecimal prezzoUnitario,
                                   BigDecimal scontoPercentuale, BigDecimal aliquotaIva,
                                   String naturaIva) {
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public BigDecimal imponibileRiga() {
        BigDecimal base = quantita.multiply(prezzoUnitario);
        BigDecimal discount = base.multiply(scontoPercentuale)
                .divide(HUNDRED, 4, RoundingMode.HALF_UP);
        return base.subtract(discount).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal ivaRiga() {
        if (!NaturaIva.daCodice(naturaIva).imponibile()) return BigDecimal.ZERO.setScale(2);
        return imponibileRiga().multiply(aliquotaIva).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public RigaFatturaFornitore senzaId() {
        return new RigaFatturaFornitore(0, 0, descrizione, quantita, prezzoUnitario,
                scontoPercentuale, aliquotaIva, naturaIva);
    }
}
