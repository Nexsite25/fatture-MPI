package com.pmi.fatture.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.service.MailService;
import jakarta.mail.internet.InternetAddress;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Impostazioni azienda/SMTP estratte da ApiServer. */
final class CompanySettingsApi {
    private CompanySettingsApi() {
    }

    static void handle(com.sun.net.httpserver.HttpExchange exchange, String method,
                       BiConsumer<com.sun.net.httpserver.HttpExchange, String> methodNotAllowed,
                       Function<com.sun.net.httpserver.HttpExchange, JsonNode> readJson,
                       TriConsumer send) throws IOException {
        if ("GET".equals(method)) {
            send.accept(exchange, 200, companySettings());
            return;
        }
        if (!"PUT".equals(method)) {
            methodNotAllowed.accept(exchange, "GET, PUT");
            return;
        }
        JsonNode body = readJson.apply(exchange);
        String businessName = boundedText(body, "ragioneSociale", 1, 160, true);
        String vatNumber = boundedText(body, "piva", 0, 32, false);
        String fiscalCode = boundedText(body, "cf", 0, 32, false);
        String address = boundedText(body, "indirizzo", 0, 160, false);
        String postalCode = boundedText(body, "cap", 0, 16, false);
        String city = boundedText(body, "citta", 0, 100, false);
        String province = boundedText(body, "provincia", 0, 4, false);
        String nazione = boundedText(body, "nazione", 0, 2, false);
        String email = boundedText(body, "email", 0, 254, false);
        String phone = boundedText(body, "telefono", 0, 40, false);
        String pec = boundedText(body, "pec", 0, 254, false);
        String regime = boundedText(body, "regimeFiscale", 0, 10, false);
        String iban = boundedText(body, "iban", 0, 34, false);
        String vatRate = decimalText(body, "ivaDefault", BigDecimal.ZERO, new BigDecimal("100"));
        String payment = boundedText(body, "pagamentoDefault", 0, 160, false);
        if (!email.isBlank()) validateEmail(email, "email aziendale");
        if (!pec.isBlank()) validateEmail(pec, "PEC aziendale");

        Map.ofEntries(
                Map.entry("azienda.ragione_sociale", businessName),
                Map.entry("azienda.piva", vatNumber),
                Map.entry("azienda.cf", fiscalCode),
                Map.entry("azienda.indirizzo", address),
                Map.entry("azienda.cap", postalCode),
                Map.entry("azienda.citta", city),
                Map.entry("azienda.provincia", province),
                Map.entry("azienda.nazione", nazione.isBlank() ? "IT" : nazione.toUpperCase()),
                Map.entry("azienda.email", email),
                Map.entry("azienda.telefono", phone),
                Map.entry("azienda.pec", pec),
                Map.entry("azienda.regime_fiscale", regime.isBlank() ? "RF01" : regime.toUpperCase()),
                Map.entry("azienda.iban", iban),
                Map.entry("fatture.iva_default", vatRate),
                Map.entry("fatture.pagamento_default", payment)
        ).forEach(ImpostazioniDao::set);
        send.accept(exchange, 200, companySettings());
    }

    static Map<String, Object> companySettings() {
        return Map.ofEntries(
                Map.entry("ragioneSociale", ImpostazioniDao.get("azienda.ragione_sociale", "")),
                Map.entry("piva", ImpostazioniDao.get("azienda.piva", "")),
                Map.entry("cf", ImpostazioniDao.get("azienda.cf", "")),
                Map.entry("indirizzo", ImpostazioniDao.get("azienda.indirizzo", "")),
                Map.entry("cap", ImpostazioniDao.get("azienda.cap", "")),
                Map.entry("citta", ImpostazioniDao.get("azienda.citta", "")),
                Map.entry("provincia", ImpostazioniDao.get("azienda.provincia", "")),
                Map.entry("nazione", ImpostazioniDao.get("azienda.nazione", "IT")),
                Map.entry("email", ImpostazioniDao.get("azienda.email", "")),
                Map.entry("telefono", ImpostazioniDao.get("azienda.telefono", "")),
                Map.entry("pec", ImpostazioniDao.get("azienda.pec", "")),
                Map.entry("regimeFiscale", ImpostazioniDao.get("azienda.regime_fiscale", "RF01")),
                Map.entry("iban", ImpostazioniDao.get("azienda.iban", "")),
                Map.entry("ivaDefault", new BigDecimal(ImpostazioniDao.get("fatture.iva_default", "22"))),
                Map.entry("pagamentoDefault", ImpostazioniDao.get("fatture.pagamento_default", "")),
                Map.entry("smtpHost", AppConfig.get("smtp.host", "")),
                Map.entry("smtpPort", integer(AppConfig.get("smtp.port", "587"))),
                Map.entry("smtpSecurity", AppConfig.get("smtp.security", "STARTTLS")),
                Map.entry("smtpUsername", AppConfig.get("smtp.username", "")),
                Map.entry("smtpSender", AppConfig.get("smtp.sender", "")),
                Map.entry("smtpConfigured", !AppConfig.get("smtp.host", "").isBlank()
                        && !AppConfig.get("smtp.sender", "").isBlank()));
    }

    private static String boundedText(JsonNode body, String field, int minimum, int maximum, boolean required) {
        JsonNode node = body.get(field);
        String value = node == null || node.isNull() ? "" : node.asText("");
        String normalized = value.trim();
        if (required && normalized.isBlank()) throw new IllegalArgumentException("Campo " + field + " obbligatorio.");
        if (normalized.length() < minimum || normalized.length() > maximum
                || normalized.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Campo " + field + " non valido.");
        }
        return normalized;
    }

    private static String decimalText(JsonNode body, String field, BigDecimal minimum, BigDecimal maximum) {
        JsonNode value = body.get(field);
        if (value == null || !value.isNumber()) throw new IllegalArgumentException("Campo " + field + " non valido.");
        BigDecimal decimal = value.decimalValue();
        if (decimal.compareTo(minimum) < 0 || decimal.compareTo(maximum) > 0 || decimal.scale() > 2) {
            throw new IllegalArgumentException("Campo " + field + " non valido.");
        }
        return decimal.stripTrailingZeros().toPlainString();
    }

    private static void validateEmail(String address, String field) {
        try {
            InternetAddress parsed = new InternetAddress(address, true);
            parsed.validate();
        } catch (Exception e) {
            throw new IllegalArgumentException("Campo " + field + " non valido.");
        }
    }

    private static int integer(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 587;
        }
    }

    @FunctionalInterface
    interface TriConsumer {
        void accept(com.sun.net.httpserver.HttpExchange exchange, int status, Object body) throws IOException;
    }
}
