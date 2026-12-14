package com.pmi.fatture.api;

import java.util.List;
import java.util.Map;

/** Helper per paginazione query string e envelope JSON. */
public final class ApiPage {
    public static final int DEFAULT_SIZE = 50;
    public static final int MAX_SIZE = 200;

    private ApiPage() {
    }

    public record Request(boolean enabled, int page, int size, int offset) {
        public static Request from(Map<String, String> query) {
            if (query == null || !query.containsKey("page")) {
                return new Request(false, 1, DEFAULT_SIZE, 0);
            }
            int page = Math.max(1, parsePositive(query.get("page"), "page"));
            int size = Math.min(MAX_SIZE, Math.max(1,
                    query.containsKey("size") ? parsePositive(query.get("size"), "size") : DEFAULT_SIZE));
            return new Request(true, page, size, (page - 1) * size);
        }

        private static int parsePositive(String value, String field) {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed <= 0) throw new NumberFormatException();
                return parsed;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Parametro " + field + " non valido.");
            }
        }
    }

    public static Map<String, Object> envelope(List<?> items, Request request, int total) {
        return Map.of(
                "items", items,
                "page", request.page(),
                "size", request.size(),
                "total", total);
    }
}
