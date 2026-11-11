package com.pmi.fatture.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.db.*;
import com.pmi.fatture.db.FatturaDaoRepository;
import com.pmi.fatture.model.*;
import com.pmi.fatture.service.DocumentAppearance;
import com.pmi.fatture.service.DocumentoCommercialeHtml;
import com.pmi.fatture.service.DocumentoHtml;
import com.pmi.fatture.service.HtmlPdfExporter;
import com.pmi.fatture.service.MailService;
import com.pmi.fatture.service.PdfExporter;
import com.pmi.fatture.service.FatturaService;
import com.pmi.fatture.service.migration.SqlDumpImport;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import jakarta.mail.internet.InternetAddress;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class ApiServer {
    private static final String ROOT = "/api/v1";
    private static final int MAX_BODY_BYTES = 1_048_576;
    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final FatturaService FATTURE = new FatturaService(new FatturaDaoRepository());
    private static HttpsServer server;
    private static boolean shutdownHookRegistered;

    record CustomerInsight(long clienteId, String cliente, int fatture, java.math.BigDecimal fatturato,
                           java.math.BigDecimal incassato, java.math.BigDecimal giorniMediPagamento,
                           java.math.BigDecimal giorniMediRitardo, java.math.BigDecimal percentualeAssolvimento,
                           List<String> ruoli) {
    }

    record CustomerInsightPage(List<CustomerInsight> items, int page, int limit, long total,
                               long totalPages, boolean datiPagamentoMancanti) {
    }

    private ApiServer() {
    }

    private static boolean isConstraintViolation(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().startsWith("23")) return true;
        }
        return false;
    }

    public static synchronized void startIfEnabled() {
        if (!Boolean.parseBoolean(AppConfig.get("api.enabled", "false")) || server != null) return;
        String token = AppConfig.get("api.token", "");
        String bindAddress = AppConfig.get("api.bind", "0.0.0.0").trim();
        String keystoreFile = AppConfig.get("api.keystore.path", "").trim();
        String keystorePassword = AppConfig.get("api.keystore.password", "");
        int port;
        try {
            port = Integer.parseInt(AppConfig.get("api.port", "8443"));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La porta API deve essere un numero valido.", e);
        }
        if (token.length() < 32) throw new IllegalArgumentException("Il token API deve avere almeno 32 caratteri.");
        if (bindAddress.isBlank() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Indirizzo o porta API non validi.");
        }
        if (keystoreFile.isBlank() || keystorePassword.isEmpty() || !Files.isRegularFile(Path.of(keystoreFile))) {
            throw new IllegalArgumentException("Configurare un keystore PKCS12 esistente e la relativa password.");
        }
        try {
            SSLContext sslContext = createSslContext(Path.of(keystoreFile), keystorePassword);
            HttpsServer created = HttpsServer.create(
                    new InetSocketAddress(InetAddress.getByName(bindAddress), port), 0);
            created.setHttpsConfigurator(new HttpsConfigurator(sslContext) {
                @Override public void configure(com.sun.net.httpserver.HttpsParameters parameters) {
                    var sslParameters = getSSLContext().getDefaultSSLParameters();
                    sslParameters.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
                    parameters.setSSLParameters(sslParameters);
                }
            });
            created.createContext(ROOT, exchange -> {
                try {
                    handle(exchange, token);
                } catch (NotFoundException e) {
                    sendError(exchange, 404, e.getMessage());
                } catch (IllegalArgumentException e) {
                    sendError(exchange, 400, e.getMessage());
                } catch (Exception e) {
                    System.getLogger(ApiServer.class.getName()).log(System.Logger.Level.ERROR,
                            "Errore API durante la gestione della richiesta.", e);
                    if (isConstraintViolation(e)) {
                        sendError(exchange, 409, "Operazione in conflitto con dati o collegamenti esistenti.");
                    } else {
                        sendError(exchange, 500, "Errore interno del servizio API.");
                    }
                } finally {
                    exchange.close();
                }
            });
            created.setExecutor(new ThreadPoolExecutor(8, 8, 0L, TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(64), runnable -> {
                Thread thread = new Thread(runnable, "fatturazione-api");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.CallerRunsPolicy()));
            created.start();
            server = created;
            if (!shutdownHookRegistered) {
                Runtime.getRuntime().addShutdownHook(new Thread(ApiServer::stop, "fatturazione-api-shutdown"));
                shutdownHookRegistered = true;
            }
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile avviare l'API HTTPS: " + e.getMessage(), e);
        }
    }

    public static synchronized void stop() {
        if (server == null) return;
        server.stop(1);
        server = null;
    }

    public static synchronized boolean isRunning() {
        return server != null;
    }

    public static String generaToken() {
        return ApiSecurity.generateToken();
    }

    private static SSLContext createSslContext(Path path, String password) {
        try (InputStream input = Files.newInputStream(path)) {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(input, password.toCharArray());
            KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keyStore, password.toCharArray());
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers.getKeyManagers(), null, new SecureRandom());
            return context;
        } catch (Exception e) {
            throw new IllegalArgumentException("Keystore HTTPS non valido: " + e.getMessage(), e);
        }
    }

    private static void handle(com.sun.net.httpserver.HttpExchange exchange, String token) throws IOException {
        if (!ApiSecurity.authorized(exchange.getRequestHeaders().getFirst("Authorization"), token)) {
            exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
            sendError(exchange, 401, "Token Bearer mancante o non valido.");
            return;
        }
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        String path = exchange.getRequestURI().getPath();
        if (!path.startsWith(ROOT + "/")) {
            sendError(exchange, 404, "Endpoint non trovato.");
            return;
        }
        String[] segments = path.substring(ROOT.length() + 1).split("/");
        if (segments.length == 1 && "health".equals(segments[0]) && "GET".equals(exchange.getRequestMethod())) {
            send(exchange, 200, Map.of("status", "ok"));
            return;
        }
        if (segments.length == 2 && "import".equals(segments[0]) && "sql".equals(segments[1])
                && "POST".equals(exchange.getRequestMethod())) {
            importSqlDump(exchange);
            return;
        }
        String method = exchange.getRequestMethod();
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        if (segments.length == 1 && "vat-report".equals(segments[0]) && "GET".equals(method)) {
            int year = integer(query.getOrDefault("year", Integer.toString(LocalDate.now().getYear())), "year");
            VersamentoIva.TipoPeriodo period = VersamentoIva.TipoPeriodo.valueOf(
                    query.getOrDefault("period", "MENSILE").toUpperCase(Locale.ROOT));
            send(exchange, 200, IvaReportDao.riepilogo(year, period));
            return;
        }
        if (segments.length == 1 && "dashboard".equals(segments[0]) && "GET".equals(method)) {
            send(exchange, 200, DashboardDao.summary(LocalDate.now()));
            return;
        }
        if (segments.length == 2 && "dashboard".equals(segments[0])
                && "annual".equals(segments[1]) && "GET".equals(method)) {
            int year = boundedInteger(query, "year", LocalDate.now().getYear(), 1900, 9999);
            FatturaDao.Stats stats = FatturaDao.stats(year);
            send(exchange, 200, Map.of(
                    "year", year,
                    "fattureAnno", stats.fattureAnno(),
                    "fatturato", stats.fatturato(),
                    "incassato", stats.incassato(),
                    "fattureAperte", stats.fattureAperte(),
                    "clienti", ClienteDao.count(),
                    "monthlyStats", FatturaDao.statsMensili(year)));
            return;
        }
        if (segments.length == 2 && "dashboard".equals(segments[0])
                && "customers".equals(segments[1]) && "GET".equals(method)) {
            int year = boundedInteger(query, "year", LocalDate.now().getYear(), 1900, 9999);
            int month = boundedInteger(query, "month", 0, 0, 12);
            int page = boundedInteger(query, "page", 1, 1, Integer.MAX_VALUE);
            int limit = boundedInteger(query, "limit", 20, 1, 100);
            String metric = query.getOrDefault("metric", "OVERDUE").toUpperCase(Locale.ROOT);
            if (!List.of("OVERDUE", "PAYMENT").contains(metric)) {
                throw new IllegalArgumentException("Parametro metric non valido.");
            }
            send(exchange, 200, customerInsights(year, month, page, limit, metric));
            return;
        }
        if (segments.length == 1 && "company-settings".equals(segments[0])) {
            handleCompanySettings(exchange, method);
            return;
        }
        if (segments.length == 1 && "smtp-settings".equals(segments[0])
                && "PUT".equals(method)) {
            saveSmtpSettings(exchange);
            return;
        }
        if (segments.length == 2 && "smtp-settings".equals(segments[0])
                && "test".equals(segments[1]) && "POST".equals(method)) {
            testSmtpSettings(exchange);
            return;
        }
        if (segments.length == 3 && "invoices".equals(segments[0])) {
            long invoiceId = positiveId(segments[1]);
            if ("pdf".equals(segments[2]) && "GET".equals(method)) {
                sendInvoicePdf(exchange, invoiceId);
                return;
            }
            if ("email".equals(segments[2]) && "POST".equals(method)) {
                sendInvoiceEmail(exchange, invoiceId);
                return;
            }
        }
        if (!List.of("clients", "suppliers", "products", "invoices", "supplier-invoices",
                "commercial-documents", "delivery-notes", "vat-payments").contains(segments[0])) {
            sendError(exchange, 404, "Risorsa API non trovata.");
            return;
        }
        dispatchResource(exchange, segments, method, query);
    }

    private static void importSqlDump(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        Path dump = Files.createTempFile("fatturazione-import-", ".sql");
        long total = 0;
        long max = 80L * 1024 * 1024;
        try (InputStream input = exchange.getRequestBody();
             OutputStream output = Files.newOutputStream(dump)) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                total += read;
                if (total > max) throw new IllegalArgumentException("Il dump supera 80 MB.");
                output.write(buffer, 0, read);
            }
        }
        if (total < 32) throw new IllegalArgumentException("Il file SQL è vuoto.");
        try {
            var result = SqlDumpImport.importDump(dump);
            send(exchange, 200, Map.of(
                    "imported", result.imported(),
                    "skipped", result.skipped(),
                    "messages", result.messages()));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String message = e.getMessage() == null ? "Importazione non riuscita." : e.getMessage();
            throw new IllegalArgumentException(message, e);
        } finally {
            Files.deleteIfExists(dump);
        }
    }

    private static void handleCompanySettings(com.sun.net.httpserver.HttpExchange exchange, String method)
                throws IOException {
            if ("GET".equals(method)) {
                send(exchange, 200, companySettings());
                return;
            }
            if (!"PUT".equals(method)) {
                methodNotAllowed(exchange, "GET, PUT");
                return;
            }
            JsonNode body = readJson(exchange);
            String businessName = boundedText(body, "ragioneSociale", 1, 160, true);
            String vatNumber = boundedText(body, "piva", 0, 32, false);
            String address = boundedText(body, "indirizzo", 0, 160, false);
            String postalCode = boundedText(body, "cap", 0, 16, false);
            String city = boundedText(body, "citta", 0, 100, false);
            String province = boundedText(body, "provincia", 0, 4, false);
            String email = boundedText(body, "email", 0, 254, false);
            String phone = boundedText(body, "telefono", 0, 40, false);
            String iban = boundedText(body, "iban", 0, 34, false);
            String vatRate = decimalText(body, "ivaDefault", new java.math.BigDecimal("0"),
                    new java.math.BigDecimal("100"));
            String payment = boundedText(body, "pagamentoDefault", 0, 160, false);
            if (!email.isBlank()) validateEmail(email, "email aziendale");

            Map<String, String> settings = new LinkedHashMap<>();
            settings.put("azienda.ragione_sociale", businessName);
            settings.put("azienda.piva", vatNumber);
            settings.put("azienda.indirizzo", address);
            settings.put("azienda.cap", postalCode);
            settings.put("azienda.citta", city);
            settings.put("azienda.provincia", province);
            settings.put("azienda.email", email);
            settings.put("azienda.telefono", phone);
            settings.put("azienda.iban", iban);
            settings.put("fatture.iva_default", vatRate);
            settings.put("fatture.pagamento_default", payment);
            if (body.has("logoPath")) {
                settings.put("documenti.logo_path", boundedText(body, "logoPath", 0, 500, false));
            }
            if (body.has("firmaPath")) {
                settings.put("documenti.firma_path", boundedText(body, "firmaPath", 0, 500, false));
            }
            if (body.has("documentFont")) {
                settings.put("documenti.font", boundedText(body, "documentFont", 1, 80, true));
            }
            if (body.has("documentPrimaryColor")) {
                settings.put("documenti.colore_primario",
                        boundedText(body, "documentPrimaryColor", 4, 16, true));
            }
            if (body.has("documentAccentColor")) {
                settings.put("documenti.colore_accento",
                        boundedText(body, "documentAccentColor", 4, 16, true));
            }
            if (body.has("documentPageMargin")) {
                int margin = body.path("documentPageMargin").asInt(15);
                if (margin < 0 || margin > 40) {
                    throw new IllegalArgumentException("documentPageMargin non valido.");
                }
                settings.put("documenti.margine_mm", Integer.toString(margin));
            }
            if (body.has("documentLayoutJson")) {
                String layout = optionalText(body, "documentLayoutJson");
                DocumentAppearance.parse(
                        ImpostazioniDao.get("documenti.font", "Arial"),
                        ImpostazioniDao.get("documenti.colore_primario", DocumentAppearance.defaults().primaryColor()),
                        ImpostazioniDao.get("documenti.colore_accento", DocumentAppearance.defaults().accentColor()),
                        DocumentAppearance.load().pageMargin(),
                        layout,
                        ImpostazioniDao.get("documenti.logo_path", ""),
                        ImpostazioniDao.get("documenti.firma_path", ""));
                settings.put("documenti.layout", layout);
            }
            settings.forEach(ImpostazioniDao::set);
            send(exchange, 200, companySettings());
        }

        private static Map<String, Object> companySettings() {
            return Map.ofEntries(
                    Map.entry("ragioneSociale", ImpostazioniDao.get("azienda.ragione_sociale", "")),
                    Map.entry("piva", ImpostazioniDao.get("azienda.piva", "")),
                    Map.entry("indirizzo", ImpostazioniDao.get("azienda.indirizzo", "")),
                    Map.entry("cap", ImpostazioniDao.get("azienda.cap", "")),
                    Map.entry("citta", ImpostazioniDao.get("azienda.citta", "")),
                    Map.entry("provincia", ImpostazioniDao.get("azienda.provincia", "")),
                    Map.entry("email", ImpostazioniDao.get("azienda.email", "")),
                    Map.entry("telefono", ImpostazioniDao.get("azienda.telefono", "")),
                    Map.entry("iban", ImpostazioniDao.get("azienda.iban", "")),
                    Map.entry("ivaDefault", new java.math.BigDecimal(
                            ImpostazioniDao.get("fatture.iva_default", "22"))),
                    Map.entry("pagamentoDefault", ImpostazioniDao.get("fatture.pagamento_default", "")),
                    Map.entry("logoPath", ImpostazioniDao.get("documenti.logo_path", "")),
                    Map.entry("firmaPath", ImpostazioniDao.get("documenti.firma_path", "")),
                    Map.entry("documentFont", DocumentAppearance.load().font()),
                    Map.entry("documentPrimaryColor", DocumentAppearance.load().primaryColor()),
                    Map.entry("documentAccentColor", DocumentAppearance.load().accentColor()),
                    Map.entry("documentPageMargin", DocumentAppearance.load().pageMargin()),
                    Map.entry("documentLayoutJson", ImpostazioniDao.get("documenti.layout", "")),
                    Map.entry("smtpHost", AppConfig.get("smtp.host", "")),
                    Map.entry("smtpPort", integer(AppConfig.get("smtp.port", "587"), "smtpPort")),
                    Map.entry("smtpSecurity", AppConfig.get("smtp.security", "STARTTLS")),
                    Map.entry("smtpUsername", AppConfig.get("smtp.username", "")),
                    Map.entry("smtpSender", AppConfig.get("smtp.sender", "")),
                    Map.entry("smtpConfigured", Boolean.TRUE.equals(smtpSettings().get("smtpConfigured"))));
        }

        private static void saveSmtpSettings(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
            JsonNode body = readJson(exchange);
            MailService.SmtpConfig config = smtpConfig(body, AppConfig.get("smtp.password", ""));
            if (!config.username().isBlank() && config.password().isBlank()) {
                throw new IllegalArgumentException("La password SMTP è obbligatoria per l'utente configurato.");
            }
            storeSmtpSettings(body, config);
            send(exchange, 200, smtpSettings());
        }

        private static void testSmtpSettings(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
            JsonNode body = readJson(exchange);
            MailService.SmtpConfig config = smtpConfig(body, AppConfig.get("smtp.password", ""));
            try {
                MailService.verificaConnessione(config);
            } catch (Exception e) {
                throw new IllegalArgumentException("Verifica della connessione SMTP non riuscita.");
            }
            send(exchange, 200, Map.of("status", "ok"));
        }

        private static Map<String, Object> smtpSettings() {
            String host = AppConfig.get("smtp.host", "");
            String sender = AppConfig.get("smtp.sender", "");
            String password = AppConfig.get("smtp.password", "");
            return Map.of(
                    "smtpHost", host,
                    "smtpPort", integer(AppConfig.get("smtp.port", "587"), "smtpPort"),
                    "smtpSecurity", AppConfig.get("smtp.security", "STARTTLS"),
                    "smtpUsername", AppConfig.get("smtp.username", ""),
                    "smtpSender", sender,
                    "smtpConfigured", !host.isBlank() && !sender.isBlank()
                            && (AppConfig.get("smtp.username", "").isBlank() || !password.isBlank()));
        }

        static MailService.SmtpConfig smtpConfig(JsonNode body, String fallbackPassword) {
            String host = boundedText(body, "host", 1, 255, true).trim();
            if (host.contains("/") || host.contains("\\") || host.contains("@")) {
                throw new IllegalArgumentException("Server SMTP non valido.");
            }
            int port = body.path("port").asInt(-1);
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Porta SMTP non valida.");
            MailService.Security security;
            try {
                security = MailService.Security.valueOf(boundedText(body, "security", 1, 16, true));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Selezionare STARTTLS o SSL_TLS per SMTP.");
            }
            if (security == MailService.Security.NONE) {
                throw new IllegalArgumentException("La connessione SMTP deve usare STARTTLS o SSL/TLS.");
            }
            String username = boundedText(body, "username", 0, 254, false).trim();
            String submittedPassword = body.has("password") ? optionalText(body, "password") : "";
            String password = submittedPassword.isBlank() ? fallbackPassword : submittedPassword;
            String sender = boundedText(body, "sender", 1, 254, true).trim();
            if (password.length() > 1024) throw new IllegalArgumentException("Password SMTP troppo lunga.");
            validateEmail(sender, "mittente SMTP");
            if (!username.isBlank()) validateEmail(username, "utente SMTP");
            return new MailService.SmtpConfig(host, port, username, password, sender, security);
        }

        private static void storeSmtpSettings(JsonNode body, MailService.SmtpConfig config) {
            AppConfig.set("smtp.host", config.host());
            AppConfig.set("smtp.port", Integer.toString(config.port()));
            AppConfig.set("smtp.security", config.security().name());
            AppConfig.set("smtp.username", config.username());
            AppConfig.set("smtp.sender", config.sender());
            if (body.has("password") && !body.path("password").asText().isBlank()) {
                AppConfig.set("smtp.password", config.password());
            }
        }

        private static void sendInvoicePdf(com.sun.net.httpserver.HttpExchange exchange, long id) throws IOException {
            Fattura invoice = require(FatturaDao.findById(id), "Fattura non trovata.");
            byte[] pdf = PdfExporter.genera(invoice);
            String filename = invoice.numeroFormattato() + ".pdf";
            exchange.getResponseHeaders().set("Content-Type", "application/pdf");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, pdf.length);
            exchange.getResponseBody().write(pdf);
        }

        private static void sendInvoiceEmail(com.sun.net.httpserver.HttpExchange exchange, long id) throws IOException {
            Fattura invoice = require(FatturaDao.findById(id), "Fattura non trovata.");
            if (invoice.getClienteEmail() == null || invoice.getClienteEmail().isBlank()) {
                throw new IllegalArgumentException("Il cliente non ha un indirizzo email registrato.");
            }
            String securityName = AppConfig.get("smtp.security", "STARTTLS");
            MailService.Security security;
            try {
                security = MailService.Security.valueOf(securityName);
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("Configurazione SMTP non valida.");
            }
            MailService.SmtpConfig config = new MailService.SmtpConfig(
                    AppConfig.get("smtp.host", ""),
                    integer(AppConfig.get("smtp.port", "587"), "smtpPort"),
                    AppConfig.get("smtp.username", ""),
                    AppConfig.get("smtp.password", ""),
                    AppConfig.get("smtp.sender", ""),
                    security);
            if (security == MailService.Security.NONE) {
                throw new IllegalStateException("La configurazione SMTP deve usare una connessione cifrata.");
            }
            try {
                MailService.inviaFattura(config, invoice, invoice.getClienteEmail());
            } catch (Exception e) {
                throw new IllegalStateException("Invio email non riuscito. Verificare la configurazione SMTP.", e);
            }
            send(exchange, 200, Map.of("status", "sent", "recipient", invoice.getClienteEmail()));
        }

        private static String boundedText(JsonNode body, String field, int minimum, int maximum, boolean required) {
            String value = required ? requiredText(body, field) : optionalText(body, field);
            String normalized = value.trim();
            if (normalized.length() < minimum || normalized.length() > maximum
                    || normalized.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Campo " + field + " non valido.");
            }
            return normalized;
        }

        private static String decimalText(JsonNode body, String field, java.math.BigDecimal minimum,
                                          java.math.BigDecimal maximum) {
            JsonNode value = body.get(field);
            if (value == null || !value.isNumber()) throw new IllegalArgumentException("Campo " + field + " non valido.");
            java.math.BigDecimal decimal = value.decimalValue();
            if (decimal.compareTo(minimum) < 0 || decimal.compareTo(maximum) > 0
                    || decimal.scale() > 2) {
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
    private static void dispatchResource(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                         String method, Map<String, String> query) throws IOException {
        if (segments.length == 3 && "payment".equals(segments[2])) {
            handlePayment(exchange, segments[0], positiveId(segments[1]), method);
            return;
        }
        if (segments.length == 3 && "pdf".equals(segments[2]) && "GET".equals(method)) {
            handleDocumentPdf(exchange, segments[0], positiveId(segments[1]));
            return;
        }
        if (segments.length == 3 && "attachments".equals(segments[2])) {
            handleAttachments(exchange, segments[0], positiveId(segments[1]), method, -1);
            return;
        }
        if (segments.length == 4 && "attachments".equals(segments[2])) {
            handleAttachments(exchange, segments[0], positiveId(segments[1]), method, positiveId(segments[3]));
            return;
        }
        if (segments.length == 3 && "delivery-notes".equals(segments[0]) && "POST".equals(method)) {
            long ddtId = positiveId(segments[1]);
            switch (segments[2]) {
                case "credit-note" -> handleCreditNote(exchange, ddtId);
                case "generate-invoice" -> handleGenerateInvoice(exchange, ddtId);
                case "link-invoice" -> handleLinkInvoice(exchange, ddtId, false);
                case "unlink-invoice" -> handleLinkInvoice(exchange, ddtId, true);
                default -> sendError(exchange, 404, "Endpoint non trovato.");
            }
            return;
        }
        if (segments.length == 3 && "commercial-documents".equals(segments[0])
                && "duplicate".equals(segments[2]) && "POST".equals(method)) {
            handleDuplicateCommercial(exchange, positiveId(segments[1]));
            return;
        }
        if (segments.length == 3 && "delivery-notes".equals(segments[0])
                && "duplicate".equals(segments[2]) && "POST".equals(method)) {
            handleDuplicateDdt(exchange, positiveId(segments[1]));
            return;
        }
        if (segments.length == 1) {
            handleCollection(exchange, segments[0], method, query);
        } else if (segments.length == 2) {
            long id = positiveId(segments[1]);
            handleItem(exchange, segments[0], id, method);
        } else if (segments.length == 4 && "commercial-documents".equals(segments[0])
                && "convert".equals(segments[2]) && "POST".equals(method)) {
            handleConversion(exchange, positiveId(segments[1]), segments[3]);
        } else {
            sendError(exchange, 404, "Endpoint non trovato.");
        }
    }

    private static void handleDocumentPdf(com.sun.net.httpserver.HttpExchange exchange, String resource, long id)
            throws IOException {
        Path temp = Files.createTempFile("fatturazione-pdf-", ".pdf");
        try {
            String filename;
            if ("commercial-documents".equals(resource)) {
                DocumentoCommerciale doc = require(DocumentoCommercialeDao.findById(id),
                        "Documento commerciale non trovato.");
                HtmlPdfExporter.esporta(DocumentoCommercialeHtml.of(doc), temp);
                filename = doc.numeroFormattato() + ".pdf";
            } else if ("delivery-notes".equals(resource)) {
                DocumentoTrasporto ddt = require(DocumentoTrasportoDao.findById(id), "DDT non trovato.");
                HtmlPdfExporter.esporta(DocumentoHtml.of(ddt), temp);
                filename = ddt.numeroFormattato() + ".pdf";
            } else {
                sendError(exchange, 404, "PDF non disponibile per questa risorsa.");
                return;
            }
            byte[] pdf = Files.readAllBytes(temp);
            exchange.getResponseHeaders().set("Content-Type", "application/pdf");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, pdf.length);
            exchange.getResponseBody().write(pdf);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void handleAttachments(com.sun.net.httpserver.HttpExchange exchange, String resource,
                                          long documentId, String method, long attachmentId) throws IOException {
        boolean ddt = "delivery-notes".equals(resource);
        boolean commercial = "commercial-documents".equals(resource);
        if (!ddt && !commercial) {
            sendError(exchange, 404, "Allegati non supportati per questa risorsa.");
            return;
        }
        if (attachmentId < 0) {
            if ("GET".equals(method)) {
                send(exchange, 200, ddt ? DocumentoTrasportoDao.allegati(documentId)
                        : DocumentoCommercialeDao.allegati(documentId));
            } else if ("POST".equals(method)) {
                JsonNode body = readJson(exchange);
                String nome = boundedText(body, "nomeFile", 1, 180, true);
                String mime = boundedText(body, "tipoMime", 1, 120, true);
                String contentBase64 = requiredText(body, "contenutoBase64");
                byte[] data;
                try {
                    data = java.util.Base64.getDecoder().decode(contentBase64);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("contenutoBase64 non valido.");
                }
                if (data.length < 1 || data.length > 10 * 1024 * 1024) {
                    throw new IllegalArgumentException("L'allegato deve avere dimensione tra 1 byte e 10 MB.");
                }
                if (ddt) {
                    require(DocumentoTrasportoDao.findById(documentId), "DDT non trovato.");
                    DocumentoTrasportoDao.aggiungiAllegato(documentId, nome, mime, data);
                    send(exchange, 201, DocumentoTrasportoDao.allegati(documentId));
                } else {
                    require(DocumentoCommercialeDao.findById(documentId), "Documento commerciale non trovato.");
                    DocumentoCommercialeDao.aggiungiAllegato(documentId, nome, mime, data);
                    send(exchange, 201, DocumentoCommercialeDao.allegati(documentId));
                }
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        if ("GET".equals(method)) {
            AllegatoDdt allegato = ddt ? DocumentoTrasportoDao.allegato(attachmentId)
                    : DocumentoCommercialeDao.allegato(attachmentId);
            allegato = require(allegato, "Allegato non trovato.");
            send(exchange, 200, Map.of(
                    "id", allegato.id(),
                    "documentoId", allegato.documentoId(),
                    "nomeFile", allegato.nomeFile(),
                    "tipoMime", allegato.tipoMime(),
                    "contenutoBase64", java.util.Base64.getEncoder().encodeToString(allegato.contenuto())));
        } else if ("DELETE".equals(method)) {
            if (ddt) DocumentoTrasportoDao.eliminaAllegato(attachmentId);
            else DocumentoCommercialeDao.eliminaAllegato(attachmentId);
            noContent(exchange);
        } else methodNotAllowed(exchange, "GET, DELETE");
    }

    private static void handleCreditNote(com.sun.net.httpserver.HttpExchange exchange, long ddtId)
            throws IOException {
        DocumentoTrasporto ddt = require(DocumentoTrasportoDao.findById(ddtId), "DDT non trovato.");
        JsonNode body = readJson(exchange);
        String causale = boundedText(body, "causale", 1, 120, true);
        String note = boundedText(body, "note", 0, 500, false);
        java.util.ArrayList<RigaDocumentoTrasporto> selected = new java.util.ArrayList<>();
        JsonNode rows = body.get("righe");
        if (rows == null || !rows.isArray() || rows.isEmpty()) {
            throw new IllegalArgumentException("Selezionare almeno una riga da stornare.");
        }
        Map<Long, RigaDocumentoTrasporto> byId = new LinkedHashMap<>();
        for (RigaDocumentoTrasporto r : ddt.getRighe()) byId.put(r.id(), r);
        for (JsonNode row : rows) {
            long rigaId = row.path("ddtRigaId").asLong(0);
            RigaDocumentoTrasporto source = byId.get(rigaId);
            if (source == null) throw new IllegalArgumentException("Riga DDT non valida.");
            java.math.BigDecimal qty = row.path("quantita").decimalValue();
            if (qty == null || qty.signum() <= 0 || qty.compareTo(source.quantita()) > 0) {
                throw new IllegalArgumentException("Quantità non valida per la riga " + rigaId + ".");
            }
            selected.add(new RigaDocumentoTrasporto(source.id(), source.documentoId(), source.descrizione(),
                    qty, source.prezzoUnitario(), source.scontoPercentuale(), source.aliquotaIva(),
                    source.naturaIva()));
        }
        long notaId = DocumentoTrasportoDao.creaNotaCredito(ddt, selected, causale, note);
        send(exchange, 201, Map.of("id", notaId));
    }

    private static void handleGenerateInvoice(com.sun.net.httpserver.HttpExchange exchange, long ddtId)
            throws IOException {
        DocumentoTrasporto ddt = require(DocumentoTrasportoDao.findById(ddtId), "DDT non trovato.");
        long fatturaId = DocumentoTrasportoDao.creaFattura(ddt);
        send(exchange, 201, Map.of("id", fatturaId));
    }

    private static void handleLinkInvoice(com.sun.net.httpserver.HttpExchange exchange, long ddtId, boolean unlink)
            throws IOException {
        DocumentoTrasporto ddt = require(DocumentoTrasportoDao.findById(ddtId), "DDT non trovato.");
        if (unlink) {
            if (ddt.getTipo() == DocumentoTrasporto.Tipo.VENDITA) {
                DocumentoTrasportoDao.scollegaFatturaVendita(ddtId);
            } else {
                JsonNode body = readJson(exchange);
                long fatturaId = body.path("fatturaId").asLong(0);
                if (fatturaId <= 0) throw new IllegalArgumentException("fatturaId obbligatorio.");
                DocumentoTrasportoDao.scollegaFatturaFornitore(ddtId, fatturaId);
            }
            send(exchange, 200, require(DocumentoTrasportoDao.findById(ddtId), "DDT non trovato."));
            return;
        }
        JsonNode body = readJson(exchange);
        long fatturaId = body.path("fatturaId").asLong(0);
        if (fatturaId <= 0) throw new IllegalArgumentException("fatturaId obbligatorio.");
        if (ddt.getTipo() == DocumentoTrasporto.Tipo.VENDITA) {
            DocumentoTrasportoDao.collegaFatturaVendita(ddtId, fatturaId);
        } else {
            DocumentoTrasportoDao.collegaFatturaFornitore(ddtId, fatturaId);
        }
        send(exchange, 200, require(DocumentoTrasportoDao.findById(ddtId), "DDT non trovato."));
    }

    private static void handleDuplicateCommercial(com.sun.net.httpserver.HttpExchange exchange, long id)
            throws IOException {
        DocumentoCommerciale original = require(DocumentoCommercialeDao.findById(id),
                "Documento commerciale non trovato.");
        original.setId(0);
        original.setNumero(0);
        original.setRighe(original.getRighe().stream().map(RigaDocumentoCommerciale::senzaId).toList());
        send(exchange, 201, DocumentoCommercialeDao.salva(original));
    }

    private static void handleDuplicateDdt(com.sun.net.httpserver.HttpExchange exchange, long id)
            throws IOException {
        DocumentoTrasporto original = require(DocumentoTrasportoDao.findById(id), "DDT non trovato.");
        original.setId(0);
        original.setNumero(0);
        original.setFatturaId(null);
        original.setRighe(original.getRighe().stream().map(RigaDocumentoTrasporto::senzaId).toList());
        send(exchange, 201, DocumentoTrasportoDao.salva(original));
    }

    private static void handleCollection(com.sun.net.httpserver.HttpExchange exchange, String resource,
                                         String method, Map<String, String> query) throws IOException {
        switch (resource) {
            case "clients" -> {
                if ("GET".equals(method)) send(exchange, 200, ClienteDao.findAll());
                else if ("POST".equals(method)) {
                    Cliente body = readBody(exchange, Cliente.class);
                    long id = ClienteDao.salva(new Cliente(0, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 201, findClient(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "suppliers" -> {
                if ("GET".equals(method)) send(exchange, 200, FornitoreDao.findAll());
                else if ("POST".equals(method)) {
                    Fornitore body = readBody(exchange, Fornitore.class);
                    long id = FornitoreDao.salva(new Fornitore(0, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 201, findSupplier(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "products" -> {
                if ("GET".equals(method)) send(exchange, 200, ProdottoDao.findAll());
                else if ("POST".equals(method)) {
                    Prodotto body = readBody(exchange, Prodotto.class);
                    long id = ProdottoDao.salva(new Prodotto(0, body.codice(), body.descrizione(),
                            body.prezzo(), body.unitaMisura(), body.attivo()));
                    send(exchange, 201, findProduct(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "invoices" -> {
                if ("GET".equals(method)) {
                    int page = paginationParameter(query, "page", 1, Integer.MAX_VALUE);
                    int limit = paginationParameter(query, "limit", 20, 100);
                    FatturaDao.Page result = FatturaDao.findPage(page, limit,
                            optionalDate(query, "from"), optionalDate(query, "to"),
                            optionalTime(query, "fromTime"), optionalTime(query, "toTime"),
                            optionalStatus(query.get("status")),
                            invoiceSort(query.get("sort")),
                            optionalQuery(query.get("q")),
                            "true".equalsIgnoreCase(query.get("lines")));
                    send(exchange, 200, Map.of(
                            "items", result.items(),
                            "page", result.page(),
                            "limit", result.limit(),
                            "total", result.total(),
                            "totalPages", result.totalPages()));
                }
                else if ("POST".equals(method)) {
                    Fattura body = readBody(exchange, Fattura.class);
                    body.setId(0);
                    send(exchange, 201, FATTURE.salva(body));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "supplier-invoices" -> {
                if ("GET".equals(method)) send(exchange, 200, detailedSupplierInvoices());
                else if ("POST".equals(method)) {
                    FatturaFornitore body = readBody(exchange, FatturaFornitore.class);
                    FatturaFornitore invoice = new FatturaFornitore(0, body.fornitoreId(), "",
                            body.numero(), body.data(), body.totale(), body.note(), body.metodoPagamento(),
                            body.dataScadenza(), body.pagataIl(), body.righe(),
                            body.tipoAcquisto() == null ? "FATTURA_EFFETTIVA" : body.tipoAcquisto(),
                            body.importoPrevisto(), body.riferimentoOrdineLavoro() == null
                                    ? "" : body.riferimentoOrdineLavoro(),
                            body.metodoPagamentoDettaglio() == null || body.metodoPagamentoDettaglio().isBlank()
                                    ? body.metodoPagamento() : body.metodoPagamentoDettaglio(),
                            body.dataEffettivaPagamento() == null ? body.pagataIl()
                                    : body.dataEffettivaPagamento(),
                            body.statoFatturazione() == null ? "FATTURATO" : body.statoFatturazione());
                    send(exchange, 201, FatturaFornitoreDao.salva(invoice));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "commercial-documents" -> {
                if ("GET".equals(method)) {
                    send(exchange, 200, DocumentoCommercialeDao.findAll(null, null, null, null,
                            null, null, null, null));
                } else if ("POST".equals(method)) {
                    DocumentoCommerciale body = readBody(exchange, DocumentoCommerciale.class);
                    body.setId(0);
                    send(exchange, 201, DocumentoCommercialeDao.salva(body));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "delivery-notes" -> {
                if ("GET".equals(method)) {
                    send(exchange, 200, DocumentoTrasportoDao.findAll(null, null, null, null, null, null));
                } else if ("POST".equals(method)) {
                    DocumentoTrasporto body = readBody(exchange, DocumentoTrasporto.class);
                    body.setId(0);
                    send(exchange, 201, DocumentoTrasportoDao.salva(body));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "vat-payments" -> {
                if ("GET".equals(method)) {
                    if ("true".equalsIgnoreCase(query.get("all"))) {
                        send(exchange, 200, VersamentoIvaDao.findAll());
                    } else {
                        int year = integer(query.getOrDefault("year", Integer.toString(LocalDate.now().getYear())), "year");
                        send(exchange, 200, VersamentoIvaDao.findByAnno(year));
                    }
                }
                else if ("POST".equals(method)) {
                    VersamentoIva body = readBody(exchange, VersamentoIva.class);
                    long id = VersamentoIvaDao.salva(new VersamentoIva(0, body.tipoPeriodo(), body.anno(),
                            body.periodo(), body.dataVersamento(), body.importo(), body.riferimento(), body.note()));
                    send(exchange, 201, VersamentoIvaDao.findById(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            default -> sendError(exchange, 404, "Risorsa API non trovata.");
        }
    }

    private static void handleItem(com.sun.net.httpserver.HttpExchange exchange, String resource,
                                   long id, String method) throws IOException {
        switch (resource) {
            case "clients" -> {
                if ("GET".equals(method)) send(exchange, 200, findClient(id));
                else if ("PUT".equals(method)) {
                    findClient(id);
                    Cliente body = readBody(exchange, Cliente.class);
                    ClienteDao.salva(new Cliente(id, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 200, findClient(id));
                } else if ("DELETE".equals(method)) {
                    findClient(id);
                    ClienteDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "suppliers" -> {
                if ("GET".equals(method)) send(exchange, 200, findSupplier(id));
                else if ("PUT".equals(method)) {
                    findSupplier(id);
                    Fornitore body = readBody(exchange, Fornitore.class);
                    FornitoreDao.salva(new Fornitore(id, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 200, findSupplier(id));
                } else if ("DELETE".equals(method)) {
                    findSupplier(id);
                    FornitoreDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "products" -> {
                if ("GET".equals(method)) send(exchange, 200, findProduct(id));
                else if ("PUT".equals(method)) {
                    findProduct(id);
                    Prodotto body = readBody(exchange, Prodotto.class);
                    ProdottoDao.salva(new Prodotto(id, body.codice(), body.descrizione(),
                            body.prezzo(), body.unitaMisura(), body.attivo()));
                    send(exchange, 200, findProduct(id));
                } else if ("DELETE".equals(method)) {
                    findProduct(id);
                    ProdottoDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "invoices" -> {
                if ("GET".equals(method)) send(exchange, 200, require(FatturaDao.findById(id), "Fattura non trovata."));
                else if ("PUT".equals(method)) {
                    require(FatturaDao.findById(id), "Fattura non trovata.");
                    Fattura body = readBody(exchange, Fattura.class);
                    body.setId(id);
                    send(exchange, 200, FATTURE.salva(body));
                } else if ("DELETE".equals(method)) {
                    require(FatturaDao.findById(id), "Fattura non trovata.");
                    FatturaDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE, PATCH");
            }
            case "supplier-invoices" -> {
                if ("GET".equals(method)) send(exchange, 200,
                        require(FatturaFornitoreDao.findById(id), "Fattura fornitore non trovata."));
                else if ("PUT".equals(method)) {
                    FatturaFornitore body = readBody(exchange, FatturaFornitore.class);
                    FatturaFornitore current = require(FatturaFornitoreDao.findById(id),
                            "Fattura fornitore non trovata.");
                    FatturaFornitore invoice = new FatturaFornitore(id, body.fornitoreId(), "",
                            body.numero(), body.data(), body.totale(), body.note(), body.metodoPagamento(),
                            body.dataScadenza(),
                            body.dataEffettivaPagamento() == null ? current.pagataIl()
                                    : body.dataEffettivaPagamento(),
                            body.righe(),
                            body.tipoAcquisto() == null ? current.tipoAcquisto() : body.tipoAcquisto(),
                            body.importoPrevisto() == null ? current.importoPrevisto() : body.importoPrevisto(),
                            body.riferimentoOrdineLavoro() == null
                                    ? current.riferimentoOrdineLavoro() : body.riferimentoOrdineLavoro(),
                            body.metodoPagamentoDettaglio() == null
                                    || body.metodoPagamentoDettaglio().isBlank()
                                    ? body.metodoPagamento() == null || body.metodoPagamento().isBlank()
                                            ? current.metodoPagamentoDettaglio() : body.metodoPagamento()
                                    : body.metodoPagamentoDettaglio(),
                            body.dataEffettivaPagamento() == null ? current.dataEffettivaPagamento()
                                    : body.dataEffettivaPagamento(),
                            body.statoFatturazione() == null
                                    ? current.statoFatturazione() : body.statoFatturazione());
                    send(exchange, 200, FatturaFornitoreDao.salva(invoice));
                } else if ("DELETE".equals(method)) {
                    require(FatturaFornitoreDao.findById(id), "Fattura fornitore non trovata.");
                    FatturaFornitoreDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE, PATCH");
            }
            case "commercial-documents" -> {
                if ("GET".equals(method)) send(exchange, 200,
                        require(DocumentoCommercialeDao.findById(id), "Documento commerciale non trovato."));
                else if ("PUT".equals(method)) {
                    require(DocumentoCommercialeDao.findById(id), "Documento commerciale non trovato.");
                    DocumentoCommerciale body = readBody(exchange, DocumentoCommerciale.class);
                    body.setId(id);
                    send(exchange, 200, DocumentoCommercialeDao.salva(body));
                } else if ("DELETE".equals(method)) {
                    require(DocumentoCommercialeDao.findById(id), "Documento commerciale non trovato.");
                    DocumentoCommercialeDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "delivery-notes" -> {
                if ("GET".equals(method)) send(exchange, 200,
                        require(DocumentoTrasportoDao.findById(id), "DDT non trovato."));
                else if ("PUT".equals(method)) {
                    require(DocumentoTrasportoDao.findById(id), "DDT non trovato.");
                    DocumentoTrasporto body = readBody(exchange, DocumentoTrasporto.class);
                    body.setId(id);
                    send(exchange, 200, DocumentoTrasportoDao.salva(body));
                } else if ("DELETE".equals(method)) {
                    require(DocumentoTrasportoDao.findById(id), "DDT non trovato.");
                    DocumentoTrasportoDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "vat-payments" -> {
                if ("GET".equals(method)) {
                    send(exchange, 200, require(VersamentoIvaDao.findById(id), "Versamento IVA non trovato."));
                } else if ("PUT".equals(method)) {
                    require(VersamentoIvaDao.findById(id), "Versamento IVA non trovato.");
                    VersamentoIva body = readBody(exchange, VersamentoIva.class);
                    VersamentoIvaDao.salva(new VersamentoIva(id, body.tipoPeriodo(), body.anno(),
                            body.periodo(), body.dataVersamento(), body.importo(), body.riferimento(), body.note()));
                    send(exchange, 200, require(VersamentoIvaDao.findById(id), "Versamento IVA non trovato."));
                } else if ("DELETE".equals(method)) {
                    require(VersamentoIvaDao.findById(id), "Versamento IVA non trovato.");
                    VersamentoIvaDao.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            default -> sendError(exchange, 404, "Risorsa API non trovata.");
        }
    }

    private static void handlePayment(com.sun.net.httpserver.HttpExchange exchange, String resource,
                                      long id, String method) throws IOException {
        if (!"PATCH".equals(method) || !("invoices".equals(resource) || "supplier-invoices".equals(resource))) {
            methodNotAllowed(exchange, "PATCH");
            return;
        }
        JsonNode body = readJson(exchange);
        if (!body.has("paid") || !body.get("paid").isBoolean()) {
            throw new IllegalArgumentException("Il campo paid deve essere booleano.");
        }
        boolean paid = body.get("paid").booleanValue();
        if ("invoices".equals(resource)) {
            require(FatturaDao.findById(id), "Fattura non trovata.");
            FatturaDao.segnaPagata(id, paid);
            send(exchange, 200, require(FatturaDao.findById(id), "Fattura non trovata."));
        } else {
            require(FatturaFornitoreDao.findById(id), "Fattura fornitore non trovata.");
            FatturaFornitoreDao.segnaPagata(id, paid);
            send(exchange, 200, require(FatturaFornitoreDao.findById(id), "Fattura fornitore non trovata."));
        }
    }

    private static void handleConversion(com.sun.net.httpserver.HttpExchange exchange, long id,
                                         String target) throws IOException {
        switch (target) {
            case "delivery-note" -> send(exchange, 201, Map.of("id", DocumentoCommercialeDao.convertiInDdt(id)));
            case "sales-invoice" -> send(exchange, 201,
                    Map.of("id", DocumentoCommercialeDao.convertiInFatturaVendita(id)));
            case "purchase-invoice" -> {
                JsonNode body = readJson(exchange);
                long invoiceId = DocumentoCommercialeDao.convertiInFatturaFornitore(id,
                        requiredText(body, "number"), requiredDate(body, "date"),
                        optionalText(body, "paymentMethod"),
                        body.hasNonNull("dueDate") ? requiredDate(body, "dueDate") : null);
                send(exchange, 201, Map.of("id", invoiceId));
            }
            default -> sendError(exchange, 404, "Conversione non supportata.");
        }
    }

    private static List<FatturaFornitore> detailedSupplierInvoices() {
        return FatturaFornitoreDao.findAllDetailed();
    }

    private static Cliente findClient(long id) {
        return require(ClienteDao.findById(id), "Cliente non trovato.");
    }

    private static Fornitore findSupplier(long id) {
        return require(FornitoreDao.findById(id), "Fornitore non trovato.");
    }

    private static Prodotto findProduct(long id) {
        return require(ProdottoDao.findById(id), "Prodotto non trovato.");
    }

    private static <T> T require(T value, String message) {
        if (value == null) throw new NotFoundException(message);
        return value;
    }

    private static final class NotFoundException extends IllegalArgumentException {
        private NotFoundException(String message) {
            super(message);
        }
    }

    private static JsonNode readJson(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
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
            if (json == null || !json.isObject()) throw new IllegalArgumentException("Il corpo JSON deve essere un oggetto.");
            return json;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("JSON non valido.", e);
        }
    }

    private static <T> T readBody(com.sun.net.httpserver.HttpExchange exchange, Class<T> type) throws IOException {
        try {
            return JSON.treeToValue(readJson(exchange), type);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Dati JSON non validi per la risorsa richiesta.", e);
        }
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, Object value) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(value);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static void sendError(com.sun.net.httpserver.HttpExchange exchange, int status, String message)
            throws IOException {
        send(exchange, status, Map.of("error", message));
    }

    private static void noContent(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
    }

    private static void methodNotAllowed(com.sun.net.httpserver.HttpExchange exchange, String allowed)
            throws IOException {
        exchange.getResponseHeaders().set("Allow", allowed);
        sendError(exchange, 405, "Metodo HTTP non consentito.");
    }

    private static long positiveId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID risorsa non valido.");
        }
    }

    private static LocalDate optionalDate(Map<String, String> query, String field) {
        String value = query.get(field);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Parametro " + field + " deve essere una data valida (aaaa-mm-gg).", e);
        }
    }

    private static java.time.LocalTime optionalTime(Map<String, String> query, String field) {
        String value = query.get(field);
        if (value == null || value.isBlank()) return null;
        try {
            return java.time.LocalTime.parse(value);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Parametro " + field + " deve essere un orario valido (HH:mm).", e);
        }
    }

    private static String optionalStatus(String value) {
        if (value == null || value.isBlank()) return null;
        if (Fattura.EMESSA.equals(value) || Fattura.PAGATA.equals(value)) return value;
        throw new IllegalArgumentException("Parametro status non valido.");
    }

    private static String optionalQuery(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim();
        if (normalized.length() > 80) throw new IllegalArgumentException("Parametro q troppo lungo.");
        return normalized;
    }

    private static FatturaDao.SortOrder invoiceSort(String value) {
        String sort = value == null || value.isBlank() ? "newest" : value;
        return switch (sort) {
            case "newest" -> FatturaDao.SortOrder.ISSUED_NEWEST;
            case "oldest" -> FatturaDao.SortOrder.ISSUED_OLDEST;
            case "amount_asc" -> FatturaDao.SortOrder.AMOUNT_ASC;
            case "amount_desc" -> FatturaDao.SortOrder.AMOUNT_DESC;
            case "collection" -> FatturaDao.SortOrder.COLLECTION_TIMING;
            default -> throw new IllegalArgumentException("Parametro sort non valido.");
        };
    }

    private static int integer(String value, String field) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Parametro " + field + " non valido.");
        }
    }

    public static int boundedInteger(Map<String, String> query, String field, int defaultValue,
                                     int minimum, int maximum) {
        int value = integer(query.getOrDefault(field, Integer.toString(defaultValue)), field);
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException("Parametro " + field + " deve essere compreso tra "
                    + minimum + " e " + maximum + ".");
        }
        return value;
    }

    private static CustomerInsightPage customerInsights(int year, int month, int page, int limit, String metric) {
        List<FatturaDao.CustomerStats> customers = FatturaDao.statsPerCliente(year, month);
        Comparator<FatturaDao.CustomerStats> nameOrder = Comparator
                .comparing(FatturaDao.CustomerStats::cliente, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(FatturaDao.CustomerStats::clienteId);
        Map<Long, LinkedHashSet<String>> roles = new LinkedHashMap<>();
        markExtreme(customers.stream().min(Comparator
                        .comparing(FatturaDao.CustomerStats::fatturato, Comparator.reverseOrder())
                        .thenComparing(nameOrder)).orElse(null), "BEST_REVENUE", roles);
        markExtreme(customers.stream().min(Comparator
                        .comparing(FatturaDao.CustomerStats::fatturato)
                        .thenComparing(nameOrder)).orElse(null), "WORST_REVENUE", roles);

        java.util.function.Function<FatturaDao.CustomerStats, java.math.BigDecimal> days = customer ->
                "PAYMENT".equals(metric) ? customer.giorniMediPagamento() : customer.giorniMediRitardo();
        List<FatturaDao.CustomerStats> measured = customers.stream().filter(customer -> days.apply(customer) != null)
                .toList();
        markExtreme(measured.stream().min(Comparator.comparing(days).thenComparing(nameOrder))
                .orElse(null), "BEST_PAYER", roles);
        markExtreme(measured.stream().min(Comparator.comparing(days, Comparator.reverseOrder())
                .thenComparing(nameOrder)).orElse(null), "WORST_PAYER", roles);

        long offset = (long) (page - 1) * limit;
        List<CustomerInsight> items = customers.stream().skip(offset).limit(limit)
                .map(customer -> new CustomerInsight(customer.clienteId(), customer.cliente(),
                        customer.fatture(), customer.fatturato(), customer.incassato(),
                        customer.giorniMediPagamento(), customer.giorniMediRitardo(),
                        customer.percentualeAssolvimento(),
                        List.copyOf(roles.getOrDefault(customer.clienteId(), new LinkedHashSet<>()))))
                .toList();
        boolean missingPaymentData = customers.stream().anyMatch(customer -> days.apply(customer) == null);
        long totalPages = customers.isEmpty() ? 0 : (customers.size() + (long) limit - 1) / limit;
        return new CustomerInsightPage(items, page, limit, customers.size(), totalPages, missingPaymentData);
    }

    private static void markExtreme(FatturaDao.CustomerStats customer, String role,
                                    Map<Long, LinkedHashSet<String>> roles) {
        if (customer != null) {
            roles.computeIfAbsent(customer.clienteId(), ignored -> new LinkedHashSet<>()).add(role);
        }
    }

    static int paginationParameter(Map<String, String> query, String field, int defaultValue, int maximum) {
        int value = integer(query.getOrDefault(field, Integer.toString(defaultValue)), field);
        if (value < 1 || value > maximum) {
            throw new IllegalArgumentException(
                    "Parametro " + field + " deve essere compreso tra 1 e " + maximum + ".");
        }
        return value;
    }

    private static String requiredText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Campo " + field + " obbligatorio.");
        }
        return value.asText();
    }

    static LocalDate requiredDate(JsonNode body, String field) {
        try {
            return LocalDate.parse(requiredText(body, field));
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Campo " + field + " deve essere una data valida (aaaa-mm-gg).", e);
        }
    }

    private static String optionalText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || value.isNull()) return "";
        if (!value.isTextual()) {
            throw new IllegalArgumentException("Campo " + field + " deve essere testuale.");
        }
        return value.asText();
    }

    private static Map<String, String> parseQuery(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        java.util.HashMap<String, String> params = new java.util.HashMap<>();
        for (String part : raw.split("&")) {
            String[] pair = part.split("=", 2);
            params.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                    pair.length == 2 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "");
        }
        return params;
    }
}
