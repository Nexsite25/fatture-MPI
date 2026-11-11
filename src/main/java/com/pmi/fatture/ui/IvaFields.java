package com.pmi.fatture.ui;

import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.service.AliquoteIva;

import javax.swing.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class IvaFields {
    record Trattamento(BigDecimal aliquota, NaturaIva natura) {
        @Override
        public String toString() {
            return natura.imponibile()
                    ? AliquoteIva.format(aliquota) + "% — Aliquota IVA"
                    : natura.codice() + " — " + natura.descrizione();
        }
    }

    private IvaFields() {
    }

    static JComboBox<Trattamento> trattamento(BigDecimal aliquota, String natura) {
        List<BigDecimal> rates = AliquoteIva.disponibili();
        BigDecimal selectedRate = aliquota == null ? defaultRate(rates) : aliquota;
        return trattamento(rates, selectedRate, natura);
    }

    static JComboBox<Trattamento> trattamento(List<BigDecimal> rates, BigDecimal aliquota, String natura) {
        List<Trattamento> choices = new ArrayList<>();
        rates.forEach(rate -> choices.add(new Trattamento(rate, NaturaIva.IMPONIBILE)));
        NaturaIva[] natures = NaturaIva.values();
        for (NaturaIva item : natures) {
            if (!item.imponibile()) choices.add(new Trattamento(BigDecimal.ZERO, item));
        }
        NaturaIva selectedNature = NaturaIva.daCodice(natura);
        if (selectedNature.imponibile() && rates.stream().noneMatch(rate -> rate.compareTo(aliquota) == 0)) {
            choices.add(new Trattamento(aliquota, selectedNature));
        }
        JComboBox<Trattamento> field = new JComboBox<>(choices.toArray(Trattamento[]::new));
        Trattamento selected = choices.stream()
                .filter(choice -> choice.natura() == selectedNature
                        && (selectedNature.imponibile()
                        ? choice.aliquota().compareTo(aliquota) == 0 : true))
                .findFirst().orElseThrow();
        field.setSelectedItem(selected);
        return field;
    }

    static BigDecimal valoreAliquota(JComboBox<Trattamento> field) {
        Trattamento selected = (Trattamento) field.getSelectedItem();
        if (selected == null) throw new IllegalArgumentException("Selezionare una tipologia IVA.");
        BigDecimal rate = selected.aliquota();
        if (rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0
                || Math.max(0, rate.stripTrailingZeros().scale()) > 2
                || Math.max(0, rate.stripTrailingZeros().precision() - rate.stripTrailingZeros().scale()) > 3) {
            throw new IllegalArgumentException("Aliquota IVA non valida.");
        }
        return rate;
    }

    static String codiceNatura(JComboBox<Trattamento> field) {
        Trattamento selected = (Trattamento) field.getSelectedItem();
        if (selected == null) throw new IllegalArgumentException("Selezionare una tipologia IVA.");
        return selected.natura().codice();
    }

    static BigDecimal defaultRate(List<BigDecimal> rates) {
        String configured = com.pmi.fatture.db.ImpostazioniDao.get("fatture.iva_default", "22");
        BigDecimal defaultRate = AliquoteIva.parse(configured).get(0);
        if (!rates.contains(defaultRate)) {
            throw new IllegalArgumentException("L'aliquota predefinita deve essere presente tra quelle disponibili.");
        }
        return defaultRate;
    }
}
