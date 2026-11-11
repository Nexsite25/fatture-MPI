package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record FatturaFornitore(long id, long fornitoreId, String fornitore,
                               String numero, LocalDate data, BigDecimal totale, String note,
                               String metodoPagamento, LocalDate dataScadenza, LocalDate pagataIl,
                               List<RigaFatturaFornitore> righe, String tipoAcquisto,
                               BigDecimal importoPrevisto, String riferimentoOrdineLavoro,
                               String metodoPagamentoDettaglio, LocalDate dataEffettivaPagamento,
                               String statoFatturazione) {
    public FatturaFornitore(long id, long fornitoreId, String fornitore, String numero,
                            LocalDate data, BigDecimal totale, String note, String metodoPagamento,
                            LocalDate dataScadenza, LocalDate pagataIl) {
        this(id, fornitoreId, fornitore, numero, data, totale, note, metodoPagamento,
                dataScadenza, pagataIl, List.of());
    }

    public FatturaFornitore(long id, long fornitoreId, String fornitore, String numero,
                            LocalDate data, BigDecimal totale, String note, String metodoPagamento,
                            LocalDate dataScadenza, LocalDate pagataIl,
                            List<RigaFatturaFornitore> righe) {
        this(id, fornitoreId, fornitore, numero, data, totale, note, metodoPagamento,
                dataScadenza, pagataIl, righe, "FATTURA_EFFETTIVA", null, "", metodoPagamento,
                pagataIl, "FATTURATO");
    }

    public FatturaFornitore {
        righe = List.copyOf(righe);
    }

    public boolean pagata() {
        return pagataIl != null;
    }

    public BigDecimal imponibile() {
        return righe.stream().map(RigaFatturaFornitore::imponibileRiga)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal iva() {
        return righe.stream().map(RigaFatturaFornitore::ivaRiga)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public String toString() {
        return numero + " — " + data + " — " + fornitore + " — " + totale + " €"
                + (pagata() ? " — PAGATA" : " — DA PAGARE");
    }
}
