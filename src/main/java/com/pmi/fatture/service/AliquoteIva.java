package com.pmi.fatture.service;

import com.pmi.fatture.db.ImpostazioniDao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class AliquoteIva {
    private static final String DEFAULT_RATES = "22;10;5;4";

    private AliquoteIva() {
    }

    public static List<BigDecimal> disponibili() {
        return parse(ImpostazioniDao.get("fatture.aliquote_iva", DEFAULT_RATES));
    }

    public static List<BigDecimal> parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Inserire almeno un'aliquota IVA.");
        }
        LinkedHashSet<BigDecimal> rates = new LinkedHashSet<>();
        String[] tokens = value.split(";", -1);
        for (String token : tokens) {
            BigDecimal rate;
            try {
                rate = new BigDecimal(token.trim().replace(',', '.'));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Aliquote IVA non valide: separarle con un punto e virgola.");
            }
            BigDecimal normalized = rate.stripTrailingZeros();
            if (rate.signum() <= 0 || rate.compareTo(new BigDecimal("100")) > 0
                    || Math.max(0, normalized.scale()) > 2
                    || Math.max(0, normalized.precision() - normalized.scale()) > 3) {
                throw new IllegalArgumentException("Ogni aliquota deve essere > 0 e <= 100, con massimo 2 decimali.");
            }
            rates.add(normalized);
        }
        if (rates.size() != tokens.length) {
            throw new IllegalArgumentException("Non inserire aliquote IVA duplicate.");
        }
        return new ArrayList<>(rates);
    }

    public static String format(BigDecimal rate) {
        return rate.stripTrailingZeros().toPlainString();
    }
}
