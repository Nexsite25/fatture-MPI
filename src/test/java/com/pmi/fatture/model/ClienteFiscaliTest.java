package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClienteFiscaliTest {

    @Test
    void codiceDestinatarioEffettivoDaPec() {
        Cliente cliente = new Cliente(1, "ACME", "12345678901", "", "Via Roma 1", "00100",
                "Roma", "RM", "", "", "cliente@pec.it", "", "IT");
        assertEquals("0000000", cliente.codiceDestinatarioEffettivo());
    }

    @Test
    void codiceDestinatarioEsplicito() {
        Cliente cliente = new Cliente(1, "ACME", "12345678901", "", "Via Roma 1", "00100",
                "Roma", "RM", "", "", "", "AB12345", "it");
        assertEquals("AB12345", cliente.codiceDestinatario());
        assertEquals("IT", cliente.nazione());
        assertEquals("AB12345", cliente.codiceDestinatarioEffettivo());
    }
}
