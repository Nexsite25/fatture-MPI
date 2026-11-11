package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VersamentoIva(long id, TipoPeriodo tipoPeriodo, int anno, int periodo,
                            LocalDate dataVersamento, BigDecimal importo, String riferimento, String note) {
    public enum TipoPeriodo {
        MENSILE("Mensile", 12),
        TRIMESTRALE("Trimestrale", 4);

        private final String etichetta;
        private final int numeroPeriodi;

        TipoPeriodo(String etichetta, int numeroPeriodi) {
            this.etichetta = etichetta;
            this.numeroPeriodi = numeroPeriodi;
        }

        public int numeroPeriodi() {
            return numeroPeriodi;
        }

        public String etichetta() {
            return etichetta;
        }

        @Override
        public String toString() {
            return etichetta;
        }
    }

    public String etichettaPeriodo() {
        return tipoPeriodo == TipoPeriodo.MENSILE
                ? "%02d/%d".formatted(periodo, anno)
                : "T%d/%d".formatted(periodo, anno);
    }
}
