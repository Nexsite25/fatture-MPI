package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class FatturaServiceTest {

    @Test
    void savesValidInvoiceThroughRepository() {
        AtomicBoolean saved = new AtomicBoolean();
        FatturaService service = new FatturaService(invoice -> {
            saved.set(true);
            return invoice;
        });

        Fattura result = service.salva(validInvoice());

        assertTrue(saved.get());
        assertEquals(1, result.getClienteId());
    }

    @Test
    void rejectsDueDateBeforeInvoiceDateBeforeSaving() {
        AtomicBoolean saved = new AtomicBoolean();
        FatturaService service = new FatturaService(invoice -> {
            saved.set(true);
            return invoice;
        });
        Fattura invoice = validInvoice();
        invoice.setDataScadenza(invoice.getData().minusDays(1));

        assertThrows(IllegalArgumentException.class, () -> service.salva(invoice));
        assertFalse(saved.get());
    }

    @Test
    void rejectsInvoiceWithoutLinesBeforeSaving() {
        FatturaService service = new FatturaService(invoice -> invoice);
        Fattura invoice = validInvoice();
        invoice.getRighe().clear();

        assertThrows(IllegalArgumentException.class, () -> service.salva(invoice));
    }

    private static Fattura validInvoice() {
        Fattura invoice = new Fattura();
        invoice.setClienteId(1);
        invoice.setData(LocalDate.of(2026, 1, 1));
        invoice.setAnno(2026);
        invoice.getRighe().add(new RigaFattura(0, 0, "Servizio", BigDecimal.ONE,
                BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO));
        return invoice;
    }
}
