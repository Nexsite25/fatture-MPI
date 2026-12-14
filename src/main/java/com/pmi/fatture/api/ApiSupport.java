package com.pmi.fatture.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pmi.fatture.config.AppRole;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;

/** Utility condivise tra ApiServer e handler per risorsa. */
public final class ApiSupport {
    public static final int MAX_BODY_BYTES = 1_048_576;
    public static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private ApiSupport() {
    }

    public static void requireAdminApi() {
        if (!AppRole.current().canAccessApiAdmin()) {
            throw new ForbiddenException("Operazione riservata al ruolo ADMIN.");
        }
    }

    public static void send(com.sun.net.httpserver.HttpExchange exchange, int status, Object value)
            throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(value);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    public static void sendError(com.sun.net.httpserver.HttpExchange exchange, int status, String message)
            throws IOException {
        send(exchange, status, Map.of("error", message));
    }

    public static void noContent(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
    }

    public static void methodNotAllowed(com.sun.net.httpserver.HttpExchange exchange, String allowed)
            throws IOException {
        exchange.getResponseHeaders().set("Allow", allowed);
        sendError(exchange, 405, "Metodo HTTP non consentito.");
    }

    public static <T> T readBody(com.sun.net.httpserver.HttpExchange exchange, Class<T> type) throws IOException {
        return JSON.treeToValue(readJson(exchange), type);
    }

    public static JsonNode readJson(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        String normalizedContentType = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
        if (!(normalizedContentType.equals("application/json")
                || normalizedContentType.startsWith("application/json;"))) {
            throw new IllegalArgumentException("Content-Type deve essere application/json.");
        }
        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (bytes.length > MAX_BODY_BYTES) throw new IllegalArgumentException("Corpo richiesta troppo grande.");
        try {
            JsonNode json = JSON.readTree(bytes);
            if (json == null || !json.isObject()) {
                throw new IllegalArgumentException("Il corpo JSON deve essere un oggetto.");
            }
            return json;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("JSON non valido.", e);
        }
    }

    public static Map<String, String> parseQuery(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        java.util.HashMap<String, String> params = new java.util.HashMap<>();
        for (String part : raw.split("&")) {
            String[] pair = part.split("=", 2);
            params.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                    pair.length == 2 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "");
        }
        return params;
    }

    public static long positiveId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID risorsa non valido.");
        }
    }

    public static int integer(String value, String field) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Parametro " + field + " non valido.");
        }
    }

    public static String requiredText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Campo " + field + " obbligatorio.");
        }
        return value.asText();
    }

    public static String optionalText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || value.isNull()) return "";
        if (!value.isTextual()) {
            throw new IllegalArgumentException("Campo " + field + " deve essere testuale.");
        }
        return value.asText();
    }

    public static LocalDate requiredDate(JsonNode body, String field) {
        try {
            return LocalDate.parse(requiredText(body, field));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Campo " + field + " deve essere una data valida (aaaa-mm-gg).", e);
        }
    }

    public static LocalDate optionalDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data non valida (aaaa-mm-gg).", e);
        }
    }

    public static Instant optionalInstant(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Parametro updated_since non valido (ISO-8601).", e);
        }
    }

    public static String boundedText(JsonNode body, String field, int minimum, int maximum, boolean required) {
        String value = required ? requiredText(body, field) : optionalText(body, field);
        String normalized = value.trim();
        if (normalized.length() < minimum || normalized.length() > maximum
                || normalized.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Campo " + field + " non valido.");
        }
        return normalized;
    }

    public static String decimalText(JsonNode body, String field, BigDecimal minimum, BigDecimal maximum) {
        JsonNode value = body.get(field);
        if (value == null || !value.isNumber()) throw new IllegalArgumentException("Campo " + field + " non valido.");
        BigDecimal decimal = value.decimalValue();
        if (decimal.compareTo(minimum) < 0 || decimal.compareTo(maximum) > 0 || decimal.scale() > 2) {
            throw new IllegalArgumentException("Campo " + field + " non valido.");
        }
        return decimal.stripTrailingZeros().toPlainString();
    }

    public static final class NotFoundException extends IllegalArgumentException {
        public NotFoundException(String message) {
            super(message);
        }
    }

    public static final class ForbiddenException extends RuntimeException {
        public ForbiddenException(String message) {
            super(message);
        }
    }
}
