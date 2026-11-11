package com.pmi.fatture.model;

import java.math.BigDecimal;

public record Prodotto(long id, String codice, String descrizione, BigDecimal prezzo,
                       String unitaMisura, boolean attivo) {
}
