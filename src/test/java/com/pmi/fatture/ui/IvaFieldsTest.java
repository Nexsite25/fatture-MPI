package com.pmi.fatture.ui;

import com.pmi.fatture.model.NaturaIva;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IvaFieldsTest {
    private static final List<BigDecimal> RATES = List.of(
            new BigDecimal("22"), new BigDecimal("10"), new BigDecimal("5"), new BigDecimal("4"));

    @Test
    void dropdownOffersConfiguredRatesAndAllNatureCodes() {
        var selector = IvaFields.trattamento(RATES, new BigDecimal("22"), "");

        assertEquals(RATES.size() + NaturaIva.values().length - 1, selector.getItemCount());
        assertEquals("22% — Aliquota IVA", selector.getItemAt(0).toString());
        assertTrue(items(selector).contains("N4 — Esenti"));
        assertTrue(items(selector).contains("N6.9 — Inversione contabile - altri casi"));
    }

    @Test
    void selectedTaxTypeSuppliesConsistentRateAndNature() {
        var taxable = IvaFields.trattamento(RATES, new BigDecimal("10"), "");
        assertEquals(new BigDecimal("10"), IvaFields.valoreAliquota(taxable));
        assertEquals("", IvaFields.codiceNatura(taxable));

        var exempt = IvaFields.trattamento(RATES, BigDecimal.ZERO, "N4");
        assertEquals(BigDecimal.ZERO, IvaFields.valoreAliquota(exempt));
        assertEquals("N4", IvaFields.codiceNatura(exempt));
    }

    @Test
    void keepsSavedCustomTaxRateAvailableWhenEditing() {
        var selector = IvaFields.trattamento(RATES, new BigDecimal("7.5"), "");

        assertEquals("7.5% — Aliquota IVA", selector.getSelectedItem().toString());
        assertEquals(RATES.size() + NaturaIva.values().length, selector.getItemCount());
    }

    private static List<String> items(javax.swing.JComboBox<IvaFields.Trattamento> selector) {
        return java.util.stream.IntStream.range(0, selector.getItemCount())
                .mapToObj(index -> selector.getItemAt(index).toString()).toList();
    }
}
