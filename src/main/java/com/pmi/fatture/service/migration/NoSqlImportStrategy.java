package com.pmi.fatture.service.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoClientSettings;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;

public final class NoSqlImportStrategy implements ImportStrategy {
    private static final int COUCH_PAGE_SIZE = 500;
    private static final ObjectMapper JSON = new ObjectMapper();
    private String engine;
    private String databaseName;
    private String host;
    private int port;
    private String username;
    private String password;
    private Map<String, String> params = Map.of();
    private MongoClient mongoClient;
    private MongoDatabase mongoDatabase;
    private HttpClient httpClient;
    private URI couchBase;

    @Override
    public void connect(Map<String, String> connectionParams) throws Exception {
        close();
        params = Map.copyOf(connectionParams);
        engine = required(connectionParams, "engine").toLowerCase(java.util.Locale.ROOT);
        databaseName = required(connectionParams, "database");
        host = required(connectionParams, "host");
        username = connectionParams.getOrDefault("username", "");
        password = connectionParams.getOrDefault("password", "");
        port = Integer.parseInt(connectionParams.getOrDefault("port", engine.equals("mongodb") ? "27017" : "5984"));
        if (engine.equals("mongodb")) {
            var settingsBuilder = MongoClientSettings.builder()
                    .applyToClusterSettings(builder -> builder.hosts(List.of(new ServerAddress(host, port))))
                    .applyToSocketSettings(builder -> builder.connectTimeout(10, TimeUnit.SECONDS));
            if (!username.isBlank()) {
                settingsBuilder.credential(com.mongodb.MongoCredential.createCredential(username,
                        connectionParams.getOrDefault("authDatabase", databaseName), password.toCharArray()));
            }
            mongoClient = MongoClients.create(settingsBuilder.build());
            mongoDatabase = mongoClient.getDatabase(databaseName);
            mongoDatabase.runCommand(new Document("ping", 1));
        } else if (engine.equals("couchdb")) {
            String scheme = connectionParams.getOrDefault("scheme", "http");
            if (!scheme.equals("http") && !scheme.equals("https")) {
                throw new IllegalArgumentException("Schema CouchDB non valido.");
            }
            couchBase = URI.create(connectionParams.getOrDefault("scheme", "http") + "://" + host + ":" + port);
            httpClient = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
            request(couchBase.resolve("/" + encode(databaseName)), "GET");
        } else {
            throw new IllegalArgumentException("Sorgente NoSQL non supportata.");
        }
    }

    @Override
    public List<Map<String, Object>> extract(ImportDataset dataset, Map<String, String> fieldMapping,
                                             LongConsumer progressCallback) throws Exception {
        ensureConnected();
        String collectionName = fieldMapping.getOrDefault("_collection",
                params.getOrDefault("collection." + dataset.name(), dataset.defaultTable()));
        Map<String, String> mappings = new LinkedHashMap<>(fieldMapping);
        mappings.remove("_collection");
        Map<String, String> sources = normalizeMapping(mappings, availableFields(dataset));
        List<Map<String, Object>> result = new ArrayList<>();
        long count = 0;
        if (engine.equals("mongodb")) {
            MongoCollection<Document> collection = mongoDatabase.getCollection(collectionName);
            for (Document document : collection.find()) {
                Map<String, Object> output = new LinkedHashMap<>();
                for (Map.Entry<String, String> entry : sources.entrySet()) {
                    output.put(entry.getKey(), nestedValue(document, entry.getValue()));
                }
                result.add(output);
                progressCallback.accept(++count);
            }
        } else {
            String startKey = null;
            while (true) {
                JsonNode root = couchPage(startKey);
                JsonNode rows = root.path("rows");
                if (!rows.isArray() || rows.isEmpty()) break;
                Iterator<JsonNode> page = rows.elements();
                while (page.hasNext()) {
                    JsonNode row = page.next();
                    JsonNode document = row.path("doc");
                    if (!hasCouchType(document, collectionName)) continue;
                    Map<String, Object> output = new LinkedHashMap<>();
                    for (Map.Entry<String, String> entry : sources.entrySet()) {
                        JsonNode value = document.at("/" + entry.getValue().replace(".", "/"));
                        output.put(entry.getKey(), value.isMissingNode() || value.isNull()
                                ? null : JSON.convertValue(value, Object.class));
                    }
                    result.add(output);
                    progressCallback.accept(++count);
                }
                JsonNode lastRow = rows.get(rows.size() - 1);
                String lastId = lastRow.path("id").asText();
                if (rows.size() < COUCH_PAGE_SIZE || lastId.isBlank() || lastId.equals(startKey)) break;
                startKey = lastId;
            }
        }
        return result;
    }

    @Override
    public List<String> availableFields(ImportDataset dataset) throws Exception {
        ensureConnected();
        String collectionName = params.getOrDefault("collection." + dataset.name(),
                dataset.defaultTable());
        if (engine.equals("mongodb")) {
            Document sample = mongoDatabase.getCollection(collectionName).find().first();
            return sample == null ? List.of() : flattenKeys(sample, "");
        }
        String startKey = null;
        while (true) {
            JsonNode root = couchPage(startKey);
            JsonNode rows = root.path("rows");
            if (!rows.isArray() || rows.isEmpty()) return List.of();
            Iterator<JsonNode> page = rows.elements();
            while (page.hasNext()) {
                JsonNode document = page.next().path("doc");
                if (hasCouchType(document, collectionName)) return flattenJsonKeys(document, "");
            }
            JsonNode lastRow = rows.get(rows.size() - 1);
            String lastId = lastRow.path("id").asText();
            if (rows.size() < COUCH_PAGE_SIZE || lastId.isBlank() || lastId.equals(startKey)) return List.of();
            startKey = lastId;
        }
    }

    private JsonNode couchPage(String startKey) throws Exception {
        String query = "/_all_docs?include_docs=true&limit=" + COUCH_PAGE_SIZE;
        if (startKey != null) {
            String encodedKey = encode(JSON.writeValueAsString(startKey));
            query += "&startkey=" + encodedKey + "&startkey_docid=" + encodedKey + "&skip=1";
        }
        return JSON.readTree(request(couchBase.resolve("/" + encode(databaseName) + query), "GET"));
    }

    private static boolean hasCouchType(JsonNode document, String expectedType) {
        JsonNode type = document.path("type");
        return type.isTextual() && type.asText().equalsIgnoreCase(expectedType);
    }

    private static List<String> flattenJsonKeys(JsonNode document, String prefix) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : document.properties()) {
            if (entry.getKey().startsWith("_") && !entry.getKey().equals("_id")) continue;
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            keys.add(key);
            if (entry.getValue().isObject()) keys.addAll(flattenJsonKeys(entry.getValue(), key));
        }
        return List.copyOf(keys);
    }

    private String request(URI uri, String method) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(java.time.Duration.ofSeconds(60)).header("Accept", "application/json");
        if (!username.isBlank()) {
            String token = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8));
            request.header("Authorization", "Basic " + token);
        }
        HttpResponse<String> response = httpClient.send(request.method(method,
                HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("CouchDB ha restituito HTTP " + response.statusCode()
                    + ": " + response.body());
        }
        return response.body();
    }

    private static List<String> flattenKeys(Map<String, Object> document, String prefix) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, Object> entry : document.entrySet()) {
            if (entry.getKey().startsWith("_") && !entry.getKey().equals("_id")) continue;
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            keys.add(key);
            if (entry.getValue() instanceof Document nested) keys.addAll(flattenKeys(nested, key));
        }
        return List.copyOf(keys);
    }

    private static Object nestedValue(Document document, String path) {
        Object value = document;
        for (String part : path.split("\\.")) {
            if (!(value instanceof Map<?, ?> map)) return null;
            value = map.get(part);
        }
        return value;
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

    private void ensureConnected() {
        if (engine == null) throw new IllegalStateException("Connessione NoSQL non aperta.");
    }

    private static String required(Map<String, String> params, String key) {
        String value = params.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Parametro mancante: " + key);
        return value.trim();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public void close() {
        if (mongoClient != null) {
            mongoClient.close();
            mongoClient = null;
            mongoDatabase = null;
        }
        if (httpClient != null) {
            httpClient.close();
            httpClient = null;
        }
        couchBase = null;
        engine = null;
    }
}
