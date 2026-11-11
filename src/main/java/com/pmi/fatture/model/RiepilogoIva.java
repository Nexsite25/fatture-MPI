package com.pmi.fatture.model;

import java.math.BigDecimal;

public record RiepilogoIva(int periodo, String etichetta,
                           BigDecimal ivaVendite, BigDecimal ivaAcquisti,
                           BigDecimal versamentiRegistrati) {
    public RiepilogoIva(int periodo, String etichetta,
                        BigDecimal ivaVendite, BigDecimal versamentiRegistrati) {
        this(periodo, etichetta, ivaVendite, BigDecimal.ZERO, versamentiRegistrati);
    }

    public BigDecimal differenzaInformativa() {
        return ivaVendite.subtract(ivaAcquisti).subtract(versamentiRegistrati);
    }
}
