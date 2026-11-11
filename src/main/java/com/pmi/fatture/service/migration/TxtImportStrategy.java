package com.pmi.fatture.service.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

public final class TxtImportStrategy implements ImportStrategy {
    private static final ObjectMapper JSON = new ObjectMapper();
    private Map<String, String> params = Map.of();

    @Override
    public void connect(Map<String, String> connectionParams) {
        params = Map.copyOf(connectionParams);
    }

    @Override
    public List<Map<String, Object>> extract(ImportDataset dataset, Map<String, String> fieldMapping,
                                             LongConsumer progressCallback) throws Exception {
        Path file = Path.of(required("file." + dataset.name()));
        String format = extension(file).toLowerCase(java.util.Locale.ROOT);
        List<String> headers = availableFields(dataset);
        Map<String, String> mapping = normalizeMapping(fieldMapping, headers);
        List<Map<String, Object>> rows = new ArrayList<>();
        if (format.equals("json") || format.equals("jsonl")) {
            readJson(file, mapping, rows, progressCallback, format);
            return rows;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String first = reader.readLine();
            if (first == null) return List.of();
            String delimiter = params.getOrDefault("delimiter", ";");
            if (delimiter.equals("fixed")) {
                readFixedWidth(reader, first, headers, mapping, rows, progressCallback);
            } else {
                long count = 0;
                List<String> values;
                while ((values = readDelimitedRecord(reader, delimiter.charAt(0))) != null) {
                    if (values.size() == 1 && values.getFirst().isBlank()) continue;
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (Map.Entry<String, String> entry : mapping.entrySet()) {
                        int index = headers.indexOf(entry.getValue());
                        row.put(entry.getKey(), index >= 0 && index < values.size() ? values.get(index) : null);
                    }
                    rows.add(row);
                    progressCallback.accept(++count);
                }
            }
        }
        return rows;
    }

    @Override
    public List<String> availableFields(ImportDataset dataset) throws Exception {
        Path file = Path.of(required("file." + dataset.name()));
        String format = params.getOrDefault("format", extension(file));
        if (format.equalsIgnoreCase("json") || format.equalsIgnoreCase("jsonl")) {
            return jsonHeaders(file, format);
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) return List.of();
            header = stripBom(header);
            String delimiter = params.getOrDefault("delimiter", ";");
            if (delimiter.equals("fixed")) return parseWidths(required("widths")).stream()
                    .map(width -> "Campo " + width.index()).toList();
            return List.copyOf(parseDelimited(header, delimiter.charAt(0)));
        }
    }

    private void readJson(Path file, Map<String, String> mapping, List<Map<String, Object>> rows,
                          LongConsumer progressCallback, String format) throws Exception {
        if (format.equalsIgnoreCase("jsonl")) {
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                String line;
                long count = 0;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank()) continue;
                    rows.add(mapJsonRow(JSON.readTree(line), mapping));
                    progressCallback.accept(++count);
                }
            }
            return;
        }
        JsonNode root = JSON.readTree(file.toFile());
        JsonNode collection = root.isArray() ? root
                : root.has("rows") && root.get("rows").isArray() ? root.get("rows")
                : root.has("docs") && root.get("docs").isArray() ? root.get("docs") : root;
        if (!collection.isArray()) {
            throw new IllegalArgumentException("Il JSON deve contenere un array di record.");
        }
        Iterator<JsonNode> documents = collection.elements();
        long count = 0;
        while (documents.hasNext()) {
            rows.add(mapJsonRow(documents.next(), mapping));
            progressCallback.accept(++count);
        }
    }

    private static Map<String, Object> mapJsonRow(JsonNode document, Map<String, String> mapping) {
        if (document.has("doc") && document.get("doc").isObject()) document = document.get("doc");
        Map<String, Object> row = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            JsonNode value = document.at(jsonPointer(entry.getValue()));
            row.put(entry.getKey(), value.isMissingNode() || value.isNull()
                    ? null : JSON.convertValue(value, Object.class));
        }
        return row;
    }

    private static String jsonPointer(String path) {
        return "/" + java.util.Arrays.stream(path.split("\\."))
                .map(part -> part.replace("~", "~0").replace("/", "~1"))
                .collect(java.util.stream.Collectors.joining("/"));
    }

    private static List<String> flattenJsonKeys(JsonNode document, String prefix) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : document.properties()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            keys.add(key);
            if (entry.getValue().isObject()) keys.addAll(flattenJsonKeys(entry.getValue(), key));
        }
        return List.copyOf(keys);
    }

    private void readFixedWidth(BufferedReader reader, String first, List<String> names,
                                Map<String, String> mapping, List<Map<String, Object>> rows,
                                LongConsumer progressCallback) throws Exception {
        List<Width> widths = parseWidths(required("widths"));
        if (widths.size() != names.size()) {
            throw new IllegalArgumentException("Il numero di larghezze deve corrispondere ai campi.");
        }
        String line = first;
        long count = 0;
        while (line != null) {
            if (line.isBlank()) {
                line = reader.readLine();
                continue;
            }
            Map<String, String> values = new LinkedHashMap<>();
            int offset = 0;
            for (Width width : widths) {
                int end = Math.min(line.length(), offset + width.size());
                values.put(names.get(width.index() - 1), line.substring(Math.min(offset, line.length()), end).trim());
                offset += width.size();
            }
            Map<String, Object> row = new LinkedHashMap<>();
            mapping.forEach((target, source) -> row.put(target, values.get(source)));
            rows.add(row);
            progressCallback.accept(++count);
            line = reader.readLine();
        }
    }

    private static List<Width> parseWidths(String value) {
        List<Width> widths = new ArrayList<>();
        int index = 1;
        for (String part : value.split(",")) {
            int size = Integer.parseInt(part.trim());
            if (size <= 0) throw new IllegalArgumentException("Le larghezze devono essere positive.");
            widths.add(new Width(index++, size));
        }
        return List.copyOf(widths);
    }

    private record Width(int index, int size) { }

    private List<String> jsonHeaders(Path file, String format) throws Exception {
        JsonNode sample;
        if (format.equalsIgnoreCase("jsonl")) {
            try (var lines = Files.lines(file, StandardCharsets.UTF_8)) {
                sample = JSON.readTree(lines.filter(line -> !line.isBlank()).findFirst().orElse("{}"));
            }
        } else {
            JsonNode root = JSON.readTree(file.toFile());
            JsonNode records = root.isArray() ? root
                    : root.has("rows") && root.get("rows").isArray() ? root.get("rows")
                    : root.has("docs") && root.get("docs").isArray() ? root.get("docs") : root;
            if (!records.isArray() || records.isEmpty()) return List.of();
            sample = records.get(0);
        }
        if (sample.has("doc") && sample.get("doc").isObject()) sample = sample.get("doc");
        return flattenJsonKeys(sample, "");
    }

    private Map<String, String> normalizeMapping(Map<String, String> mapping, List<String> headers) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) continue;
            String match = headers.stream().filter(header -> header.equalsIgnoreCase(entry.getValue()))
                    .findFirst().orElseThrow(() ->
                            new IllegalArgumentException("Campo sorgente non trovato: " + entry.getValue()));
            result.put(entry.getKey(), match);
        }
        return result;
    }

    private static List<String> parseDelimited(String line, char delimiter) {
        List<String> values = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if (current == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == delimiter && !quoted) {
                values.add(field.toString().trim());
                field.setLength(0);
            } else {
                field.append(current);
            }
        }
        if (quoted) throw new IllegalArgumentException("Campo CSV con virgolette non chiuse.");
        values.add(field.toString().trim());
        return values;
    }

    private static List<String> readDelimitedRecord(BufferedReader reader, char delimiter) throws Exception {
        List<String> values = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean hasContent = false;
        int next;
        while ((next = reader.read()) != -1) {
            char current = (char) next;
            hasContent = true;
            if (current == '"') {
                if (quoted) {
                    reader.mark(1);
                    int following = reader.read();
                    if (following == '"') {
                        field.append('"');
                    } else {
                        quoted = false;
                        if (following != -1) reader.reset();
                    }
                } else {
                    quoted = true;
                }
            } else if (current == delimiter && !quoted) {
                values.add(field.toString().trim());
                field.setLength(0);
            } else if ((current == '\n' || current == '\r') && !quoted) {
                if (current == '\r') {
                    reader.mark(1);
                    if (reader.read() != '\n') reader.reset();
                }
                values.add(field.toString().trim());
                return values;
            } else {
                field.append(current);
            }
        }
        if (quoted) throw new IllegalArgumentException("Campo CSV con virgolette non chiuse.");
        if (!hasContent && values.isEmpty() && field.isEmpty()) return null;
        values.add(field.toString().trim());
        return values;
    }

    private static String stripBom(String value) {
        return value.startsWith("\uFEFF") ? value.substring(1) : value;
    }

    private String required(String key) {
        String value = params.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Selezionare il file per " + key + ".");
        return value;
    }

    private static String extension(Path file) {
        String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".jsonl") || name.endsWith(".ndjson") ? "jsonl"
                : name.endsWith(".json") ? "json" : "csv";
    }

    @Override
    public void close() {
    }
}
