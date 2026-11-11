package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.util.Arrays;

public enum NaturaIva {
    IMPONIBILE("", "Imponibile (aliquota applicata)"),
    N1("N1", "Escluse ex art. 15"),
    N2_1("N2.1", "Non soggette - artt. 7-7-septies"),
    N2_2("N2.2", "Non soggette - altri casi"),
    N3_1("N3.1", "Non imponibili - esportazioni"),
    N3_2("N3.2", "Non imponibili - cessioni intracomunitarie"),
    N3_3("N3.3", "Non imponibili - cessioni verso San Marino"),
    N3_4("N3.4", "Non imponibili - assimilate alle esportazioni"),
    N3_5("N3.5", "Non imponibili - dichiarazioni d'intento"),
    N3_6("N3.6", "Non imponibili - altri casi"),
    N4("N4", "Esenti"),
    N5("N5", "Regime del margine / IVA non esposta"),
    N6_1("N6.1", "Inversione contabile - rottami e recupero"),
    N6_2("N6.2", "Inversione contabile - oro e argento puro"),
    N6_3("N6.3", "Inversione contabile - subappalto edile"),
    N6_4("N6.4", "Inversione contabile - cessione fabbricati"),
    N6_5("N6.5", "Inversione contabile - telefoni cellulari"),
    N6_6("N6.6", "Inversione contabile - prodotti elettronici"),
    N6_7("N6.7", "Inversione contabile - comparto edile"),
    N6_8("N6.8", "Inversione contabile - settore energetico"),
    N6_9("N6.9", "Inversione contabile - altri casi"),
    N7("N7", "IVA assolta in altro Stato UE");

    private final String codice;
    private final String descrizione;

    NaturaIva(String codice, String descrizione) {
        this.codice = codice;
        this.descrizione = descrizione;
    }

    public String codice() {
        return codice;
    }

    public String descrizione() {
        return descrizione;
    }

    public boolean imponibile() {
        return this == IMPONIBILE;
    }

    public static NaturaIva daCodice(String codice) {
        if (codice == null || codice.isBlank()) return IMPONIBILE;
        return Arrays.stream(values())
                .filter(natura -> natura.codice.equalsIgnoreCase(codice.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Codice natura IVA non riconosciuto: " + codice));
    }

    public static String etichettaAliquota(BigDecimal aliquota, String codice) {
        NaturaIva natura = daCodice(codice);
        if (!natura.imponibile()) return "0% " + natura.codice;
        return aliquota.stripTrailingZeros().toPlainString() + "%";
    }

    public static void validaCoerenzaAliquota(BigDecimal aliquota, String codice) {
        NaturaIva natura = daCodice(codice);
        if (!natura.imponibile() && (aliquota == null || aliquota.signum() != 0)) {
            throw new IllegalArgumentException("Le operazioni con natura IVA devono avere aliquota zero.");
        }
    }

    @Override
    public String toString() {
        return codice.isEmpty() ? descrizione : codice + " — " + descrizione;
    }
}
