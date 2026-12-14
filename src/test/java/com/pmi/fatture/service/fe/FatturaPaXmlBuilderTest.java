package com.pmi.fatture.service.fe;

import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.model.ScadenzaFattura;
import com.pmi.fatture.service.CompanyProfile;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FatturaPaXmlBuilderTest {

    @Test
    void generaXmlConHeaderEBody() {
        Fattura f = new Fattura();
        f.setNumero(9);
        f.setAnno(2026);
        f.setData(LocalDate.of(2026, 3, 1));
        f.setOggetto("Consulenza");
        f.getRighe().add(new RigaFattura(0, 0, "Attivita", BigDecimal.ONE,
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("22"), ""));
        f.getScadenze().add(new ScadenzaFattura(0, 0, 1, LocalDate.of(2026, 4, 1),
                new BigDecimal("122.00"), null, ""));

        Cliente cliente = new Cliente(1, "Cliente SPA", "12345678901", "",
                "Via Milano 2", "20100", "Milano", "MI", "", "", "", "AB12345", "IT");
        CompanyProfile company = new CompanyProfile("Azienda SPA", "10987654321", "",
                "Via Torino 3", "10100", "Torino", "TO", "", "", "", "", "RF01", "IT");

        String xml = FatturaPaXmlBuilder.build(f, cliente, company, "00001");
        assertTrue(xml.contains("FatturaElettronica"));
        assertTrue(xml.contains("<FormatoTrasmissione>FPR12</FormatoTrasmissione>"));
        assertTrue(xml.contains("<CodiceDestinatario>AB12345</CodiceDestinatario>"));
        assertTrue(xml.contains("<Numero>9</Numero>"));
        assertTrue(xml.contains("<Descrizione>Attivita</Descrizione>"));
        assertTrue(xml.contains("<ImportoPagamento>122.00</ImportoPagamento>"));
        assertTrue(xml.contains("<ProgressivoInvio>00001</ProgressivoInvio>"));
    }
}
