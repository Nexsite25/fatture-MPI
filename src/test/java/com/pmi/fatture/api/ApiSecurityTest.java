package com.pmi.fatture.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.service.MailService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ApiSecurityTest {
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void generatesStrongUrlSafeTokens() {
        String first = ApiSecurity.generateToken();
        String second = ApiSecurity.generateToken();

        assertEquals(43, first.length());
        assertTrue(first.matches("[A-Za-z0-9_-]+"));
        assertNotEquals(first, second);
    }

    @Test
    void acceptsOnlyMatchingBearerTokens() {
        assertTrue(ApiSecurity.authorized("Bearer secret-token", "secret-token"));
        assertTrue(ApiSecurity.authorized("bearer secret-token", "secret-token"));
        assertFalse(ApiSecurity.authorized(null, "secret-token"));
        assertFalse(ApiSecurity.authorized("x".repeat(129), "secret-token"));
        assertFalse(ApiSecurity.authorized("Basic secret-token", "secret-token"));
        assertFalse(ApiSecurity.authorized("Bearer different-token", "secret-token"));
    }

    @Test
    void invoiceJsonRoundTripPreservesLineAndDate() throws Exception {
        Fattura invoice = new Fattura();
        invoice.setNumero(1);
        invoice.setAnno(2026);
        invoice.setData(LocalDate.of(2026, 10, 19));
        invoice.setClienteId(7);
        invoice.getRighe().add(new RigaFattura(0, 0, "Servizio", BigDecimal.ONE,
                new BigDecimal("50.00"), BigDecimal.ZERO, new BigDecimal("22.00")));

        byte[] json = mapper.writeValueAsBytes(invoice);
        var encoded = mapper.readTree(json);
        Fattura decoded = mapper.readValue(json, Fattura.class);

        assertEquals(invoice.getData(), decoded.getData());
        assertEquals(invoice.getClienteId(), decoded.getClienteId());
        assertEquals("2026-10-19", encoded.get("data").textValue());
        assertEquals(1, decoded.getRighe().size());
        assertEquals("Servizio", decoded.getRighe().getFirst().descrizione());
        assertEquals(0, new BigDecimal("50.00").compareTo(encoded.get("imponibile").decimalValue()));
        assertEquals(0, new BigDecimal("11.00").compareTo(encoded.get("iva").decimalValue()));
        assertEquals(0, new BigDecimal("61.00").compareTo(encoded.get("totale").decimalValue()));
        assertEquals("FT-2026-01", encoded.get("numeroFormattato").textValue());
    }

    @Test
    void parsesValidApiDate() throws Exception {
        var body = mapper.readTree("{\"date\":\"2026-10-19\"}");

        assertEquals(LocalDate.of(2026, 10, 19), ApiServer.requiredDate(body, "date"));
    }

    @Test
    void rejectsMalformedOrMissingApiDateAsClientInput() throws Exception {
        var malformed = mapper.readTree("{\"date\":\"19/10/2026\"}");
        var missing = mapper.readTree("{}");

        assertThrows(IllegalArgumentException.class, () -> ApiServer.requiredDate(malformed, "date"));
        assertThrows(IllegalArgumentException.class, () -> ApiServer.requiredDate(missing, "date"));
    }

    @Test
    void validatesSmtpSettingsAndRequiresEncryptedTransport() throws Exception {
        var valid = mapper.readTree("""
                {"host":"smtp.example.test","port":587,"security":"STARTTLS",
                 "username":"billing@example.test","password":"secret",
                 "sender":"billing@example.test"}
                """);
        MailService.SmtpConfig config = ApiServer.smtpConfig(valid, "");
        assertEquals(MailService.Security.STARTTLS, config.security());

        var unencrypted = mapper.readTree("""
                {"host":"smtp.example.test","port":25,"security":"NONE",
                 "username":"","password":"","sender":"billing@example.test"}
                """);
        assertThrows(IllegalArgumentException.class, () -> ApiServer.smtpConfig(unencrypted, ""));
    }

    @Test
    void keepsStoredSmtpPasswordWhenUpdateLeavesPasswordBlank() throws Exception {
        var update = mapper.readTree("""
                {"host":"smtp.example.test","port":465,"security":"SSL_TLS",
                 "username":"billing@example.test","password":"",
                 "sender":"billing@example.test"}
                """);

        MailService.SmtpConfig config = ApiServer.smtpConfig(update, "stored-secret");

        assertEquals("stored-secret", config.password());
    }
}
