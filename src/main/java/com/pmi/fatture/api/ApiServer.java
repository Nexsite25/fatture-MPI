package com.pmi.fatture.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.db.*;
import com.pmi.fatture.model.*;
import com.pmi.fatture.service.AcquistiService;
import com.pmi.fatture.service.ClienteService;
import com.pmi.fatture.service.CompanyProfile;
import com.pmi.fatture.service.FatturaService;
import com.pmi.fatture.service.FornitoreService;
import com.pmi.fatture.service.InvoiceHtml;
import com.pmi.fatture.service.MagazzinoService;
import com.pmi.fatture.service.MailService;
import com.pmi.fatture.service.PdfExporter;
import com.pmi.fatture.service.ProdottoService;
import com.pmi.fatture.service.fe.FatturaPaValidator;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import jakarta.mail.internet.InternetAddress;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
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
    private static final ApiRateLimiter RATE_LIMITER = new ApiRateLimiter(120);
    private static final ApiRateLimiter RESTORE_LIMITER = new ApiRateLimiter(5);
    private static HttpsServer server;
    private static boolean shutdownHookRegistered;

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
                } catch (ApiSupport.ForbiddenException e) {
                    sendError(exchange, 403, e.getMessage());
                } catch (ApiSupport.NotFoundException | NotFoundException e) {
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
            }, new ThreadPoolExecutor.AbortPolicy()));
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
        String requestId = java.util.UUID.randomUUID().toString();
        exchange.getResponseHeaders().set("X-Request-Id", requestId);
        long started = System.nanoTime();
        String client = exchange.getRemoteAddress() == null ? "unknown"
                : exchange.getRemoteAddress().getAddress().getHostAddress();
        if (!RATE_LIMITER.allow(client)) {
            sendError(exchange, 429, "Troppe richieste. Riprovare tra un minuto.");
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
        String method = exchange.getRequestMethod();
        try {
            route(exchange, token, client, segments, method);
        } finally {
            long ms = (System.nanoTime() - started) / 1_000_000L;
            System.getLogger(ApiServer.class.getName()).log(System.Logger.Level.INFO,
                    () -> method + " " + path + " [" + requestId + "] " + ms + "ms");
        }
    }

    private static void route(com.sun.net.httpserver.HttpExchange exchange, String token, String client,
                              String[] segments, String method) throws IOException {
        // Health / OpenAPI pubblici senza Bearer
        if (segments.length >= 1 && "health".equals(segments[0]) && "GET".equals(method)) {
            if (segments.length == 1 || "live".equals(segments[1])) {
                send(exchange, 200, Map.of("status", "ok"));
                return;
            }
            if ("ready".equals(segments[1])) {
                try (var ignored = Database.conn()) {
                    send(exchange, 200, Map.of("status", "ok", "database", "up"));
                } catch (Exception e) {
                    sendError(exchange, 503, "Database non disponibile.");
                }
                return;
            }
            sendError(exchange, 404, "Endpoint health non trovato.");
            return;
        }
        if (segments.length == 1 && "openapi.yaml".equals(segments[0]) && "GET".equals(method)) {
            sendOpenApi(exchange);
            return;
        }
        if (!ApiSecurity.authorized(exchange.getRequestHeaders().getFirst("Authorization"), token)) {
            exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
            sendError(exchange, 401, "Token Bearer mancante o non valido.");
            return;
        }
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        if (segments.length == 2 && "database".equals(segments[0])) {
            requireAdminApi();
            if ("backup".equals(segments[1]) && "GET".equals(method)) {
                sendDatabaseBackup(exchange);
                return;
            }
            if ("restore".equals(segments[1]) && "POST".equals(method)) {
                if (!RESTORE_LIMITER.allow(client + ":restore")) {
                    sendError(exchange, 429, "Troppi ripristini. Riprovare più tardi.");
                    return;
                }
                restoreDatabaseBackup(exchange);
                return;
            }
            methodNotAllowed(exchange, "GET, POST");
            return;
        }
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
        if (segments.length == 1 && "company-settings".equals(segments[0])) {
            if (!"GET".equals(method)) requireAdminApi();
            handleCompanySettings(exchange, method);
            return;
        }
        if (segments.length == 2 && "smtp-settings".equals(segments[0])
                && "PUT".equals(method)) {
            requireAdminApi();
            saveSmtpSettings(exchange);
            return;
        }
        if (segments.length == 2 && "smtp-settings".equals(segments[0])
                && "test".equals(segments[1]) && "POST".equals(method)) {
            requireAdminApi();
            testSmtpSettings(exchange);
            return;
        }
        if (segments.length == 2 && "invoices".equals(segments[0])
                && "preview".equals(segments[1]) && "POST".equals(method)) {
            previewInvoice(exchange);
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
            if ("fatturapa".equals(segments[2]) && "GET".equals(method)) {
                InvoiceFeApi.sendXml(exchange, invoiceId);
                return;
            }
            if ("fe-status".equals(segments[2]) && "PATCH".equals(method)) {
                JsonNode body = readJson(exchange);
                send(exchange, 200, InvoiceFeApi.patchStatus(invoiceId,
                        requiredText(body, "status"), optionalText(body, "message")));
                return;
            }
        }
        if (segments.length == 1 && "inventory".equals(segments[0]) && "GET".equals(method)) {
            send(exchange, 200, MagazzinoService.giacenze());
            return;
        }
        if (segments.length == 2 && "inventory".equals(segments[0]) && "rebuild".equals(segments[1])
                && "POST".equals(method)) {
            requireAdminApi();
            int created = MagazzinoService.ricostruisciDaDdt();
            send(exchange, 200, Map.of("created", created));
            return;
        }
        if (MasterDataApi.handle(exchange, segments, method, query)) return;
        if (DocumentsApi.handle(exchange, segments, method, query)) return;
        if (!List.of("invoices", "supplier-invoices", "vat-payments").contains(segments[0])) {
            sendError(exchange, 404, "Risorsa API non trovata.");
            return;
        }
        dispatchResource(exchange, segments, method, query);
    }

    private static void sendOpenApi(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        try (InputStream in = ApiServer.class.getResourceAsStream("/openapi-v1.yaml")) {
            if (in == null) throw new IllegalStateException("openapi-v1.yaml non trovato.");
            byte[] bytes = in.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/yaml; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private static void sendDatabaseBackup(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        String filename = DatabaseBackupService.suggestedFileName();
        Path backup = DatabaseBackupService.backupDirectory().resolve(filename);
        try {
            DatabaseBackupService.createBackup(backup);
            exchange.getResponseHeaders().set("Content-Type", "application/sql; charset=utf-8");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            exchange.sendResponseHeaders(200, Files.size(backup));
            try (InputStream input = Files.newInputStream(backup)) {
                input.transferTo(exchange.getResponseBody());
            }
        } catch (java.sql.SQLException e) {
            throw new IOException("Impossibile creare il backup del database.", e);
        }
    }

    private static void restoreDatabaseBackup(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
        if (!(normalized.startsWith("application/sql") || normalized.startsWith("text/plain")
                || normalized.startsWith("application/octet-stream")
                || normalized.startsWith("application/x-sql"))) {
            throw new IllegalArgumentException("Il backup deve essere un file SQL.");
        }
        try {
            Path safetyCopy = DatabaseBackupService.restore(exchange.getRequestBody());
            send(exchange, 200, Map.of(
                    "message", "Database ripristinato correttamente.",
                    "automaticBackup", safetyCopy.getFileName().toString()));
        } catch (java.sql.SQLException e) {
            throw new IOException("Impossibile ripristinare il database.", e);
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
            String vatRate = decimalText(body, "ivaDefault", new java.math.BigDecimal("0"),
                    new java.math.BigDecimal("100"));
            String payment = boundedText(body, "pagamentoDefault", 0, 160, false);
            if (!email.isBlank()) validateEmail(email, "email aziendale");
            if (!pec.isBlank()) validateEmail(pec, "PEC aziendale");

            Map<String, String> settings = Map.ofEntries(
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
                    Map.entry("fatture.pagamento_default", payment));
            settings.forEach(ImpostazioniDao::set);
            send(exchange, 200, companySettings());
        }

        private static Map<String, Object> companySettings() {
            return CompanySettingsApi.companySettings();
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
            MailService.SmtpConfig config = smtpConfig(body, optionalText(body, "password"));
            try {
                MailService.verificaConnessione(config);
            } catch (Exception e) {
                throw new IOException("Test SMTP non riuscito: " + e.getMessage(), e);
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

        private static void previewInvoice(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
            Fattura draft = readBody(exchange, Fattura.class);
            if (draft.getAnno() <= 0 && draft.getData() != null) {
                draft.setAnno(draft.getData().getYear());
            }
            if (draft.getNumero() <= 0) {
                draft.setNumero(1);
            }
            Cliente cliente = null;
            if (draft.getClienteId() > 0) {
                cliente = ClienteDao.findById(draft.getClienteId()).orElse(null);
                if (cliente != null) {
                    if (draft.getClienteDenominazione() == null || draft.getClienteDenominazione().isBlank()) {
                        draft.setClienteDenominazione(cliente.ragioneSociale());
                    }
                    draft.setClienteEmail(cliente.email());
                    draft.setClienteIndirizzo(cliente.indirizzo());
                    draft.setClienteCap(cliente.cap());
                    draft.setClienteCitta(cliente.citta());
                    draft.setClienteProvincia(cliente.provincia());
                    draft.setClientePiva(cliente.piva());
                    draft.setClienteCf(cliente.cf());
                    draft.setClienteTelefono(cliente.telefono());
                }
            }
            List<String> errors = FatturaPaValidator.validate(draft, cliente, CompanyProfile.load());
            String html = InvoiceHtml.of(draft);
            send(exchange, 200, Map.of(
                    "html", html,
                    "errors", errors
            ));
        }

        private static void sendInvoicePdf(com.sun.net.httpserver.HttpExchange exchange, long id) throws IOException {
            Fattura invoice = FatturaDao.findById(id);
            byte[] pdf = PdfExporter.genera(invoice);
            String filename = invoice.numeroFormattato() + ".pdf";
            exchange.getResponseHeaders().set("Content-Type", "application/pdf");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, pdf.length);
            exchange.getResponseBody().write(pdf);
        }

        private static void sendInvoiceEmail(com.sun.net.httpserver.HttpExchange exchange, long id) throws IOException {
            Fattura invoice = FatturaDao.findById(id);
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

    private static void handleCollection(com.sun.net.httpserver.HttpExchange exchange, String resource,
                                         String method, Map<String, String> query) throws IOException {
        switch (resource) {
            case "clients" -> {
                if ("GET".equals(method)) send(exchange, 200, ClienteService.findAll());
                else if ("POST".equals(method)) {
                    Cliente body = readBody(exchange, Cliente.class);
                    long id = ClienteService.salva(withClientId(body, 0));
                    send(exchange, 201, findClient(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "suppliers" -> {
                if ("GET".equals(method)) send(exchange, 200, FornitoreService.findAll());
                else if ("POST".equals(method)) {
                    Fornitore body = readBody(exchange, Fornitore.class);
                    long id = FornitoreService.salva(new Fornitore(0, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 201, findSupplier(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "products" -> {
                if ("GET".equals(method)) send(exchange, 200, ProdottoService.findAll());
                else if ("POST".equals(method)) {
                    Prodotto body = readBody(exchange, Prodotto.class);
                    long id = ProdottoService.salva(new Prodotto(0, body.codice(), body.descrizione(),
                            body.prezzo(), body.unitaMisura(), body.attivo()));
                    send(exchange, 201, findProduct(id));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "invoices" -> {
                if ("GET".equals(method)) sendInvoices(exchange, query);
                else if ("POST".equals(method)) {
                    Fattura body = readBody(exchange, Fattura.class);
                    body.setId(0);
                    send(exchange, 201, FatturaService.salva(body));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "supplier-invoices" -> {
                if ("GET".equals(method)) sendSupplierInvoices(exchange, query);
                else if ("POST".equals(method)) {
                    FatturaFornitore body = readBody(exchange, FatturaFornitore.class);
                    FatturaFornitore invoice = new FatturaFornitore(0, body.fornitoreId(), "",
                            body.numero(), body.data(), body.totale(), body.note(), body.metodoPagamento(),
                            body.dataScadenza(), null, body.righe());
                    send(exchange, 201, AcquistiService.salva(invoice));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "commercial-documents" -> {
                if ("GET".equals(method)) {
                    List<DocumentoCommerciale> result = new ArrayList<>();
                    for (DocumentoCommerciale.Categoria category : DocumentoCommerciale.Categoria.values()) {
                        for (DocumentoCommerciale.Tipo type : DocumentoCommerciale.Tipo.values()) {
                            result.addAll(DocumentoCommercialeDao.findAll(category, type, null, null,
                                    null, null, null, null));
                        }
                    }
                    send(exchange, 200, result);
                } else if ("POST".equals(method)) {
                    DocumentoCommerciale body = readBody(exchange, DocumentoCommerciale.class);
                    body.setId(0);
                    send(exchange, 201, DocumentoCommercialeDao.salva(body));
                } else methodNotAllowed(exchange, "GET, POST");
            }
            case "delivery-notes" -> {
                if ("GET".equals(method)) {
                    List<DocumentoTrasporto> result = new ArrayList<>();
                    for (DocumentoTrasporto.Tipo type : DocumentoTrasporto.Tipo.values()) {
                        result.addAll(DocumentoTrasportoDao.findAll(type, null, null, null, null, null));
                    }
                    send(exchange, 200, result);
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
                    ClienteService.salva(withClientId(body, id));
                    send(exchange, 200, findClient(id));
                } else if ("DELETE".equals(method)) {
                    requireAdminApi();
                    findClient(id);
                    ClienteService.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "suppliers" -> {
                if ("GET".equals(method)) send(exchange, 200, findSupplier(id));
                else if ("PUT".equals(method)) {
                    findSupplier(id);
                    Fornitore body = readBody(exchange, Fornitore.class);
                    FornitoreService.salva(new Fornitore(id, body.ragioneSociale(), body.piva(), body.cf(),
                            body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                    send(exchange, 200, findSupplier(id));
                } else if ("DELETE".equals(method)) {
                    requireAdminApi();
                    findSupplier(id);
                    FornitoreService.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "products" -> {
                if ("GET".equals(method)) send(exchange, 200, findProduct(id));
                else if ("PUT".equals(method)) {
                    findProduct(id);
                    Prodotto body = readBody(exchange, Prodotto.class);
                    ProdottoService.salva(new Prodotto(id, body.codice(), body.descrizione(),
                            body.prezzo(), body.unitaMisura(), body.attivo()));
                    send(exchange, 200, findProduct(id));
                } else if ("DELETE".equals(method)) {
                    requireAdminApi();
                    findProduct(id);
                    ProdottoService.elimina(id); noContent(exchange);
                } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            case "invoices" -> {
                if ("GET".equals(method)) send(exchange, 200, FatturaDao.findById(id));
                else if ("PUT".equals(method)) {
                    FatturaDao.findById(id);
                    Fattura body = readBody(exchange, Fattura.class);
                    body.setId(id);
                    send(exchange, 200, FatturaService.salva(body));
                } else if ("DELETE".equals(method)) {
                    FatturaDao.findById(id);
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
                            body.dataScadenza(), current.pagataIl(), body.righe());
                    send(exchange, 200, AcquistiService.salva(invoice));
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
            FatturaDao.findById(id);
            FatturaService.segnaPagata(id, paid);
            send(exchange, 200, FatturaDao.findById(id));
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

    private static void requireAdminApi() {
        ApiSupport.requireAdminApi();
    }

    private static void sendInvoices(com.sun.net.httpserver.HttpExchange exchange, Map<String, String> query)
            throws IOException {
        LocalDate from = optionalDate(query.get("from"));
        LocalDate to = optionalDate(query.get("to"));
        String status = query.get("status");
        if (status != null && !status.isBlank()
                && !Fattura.EMESSA.equals(status) && !Fattura.PAGATA.equals(status)) {
            throw new IllegalArgumentException("Parametro status non valido (EMESSA|PAGATA).");
        }
        java.time.Instant since = ApiSupport.optionalInstant(query.get("updated_since"));
        ApiPage.Request page = ApiPage.Request.from(query);
        if (!page.enabled()) {
            send(exchange, 200, FatturaDao.findAllDetailed(from, to, status, null, null, since));
            return;
        }
        int total = FatturaDao.count(from, to, status);
        List<Fattura> items = FatturaDao.findAllDetailed(from, to, status, page.size(), page.offset(), since);
        send(exchange, 200, ApiPage.envelope(items, page, total));
    }

    private static void sendSupplierInvoices(com.sun.net.httpserver.HttpExchange exchange,
                                             Map<String, String> query) throws IOException {
        String tipo = query.get("tipo");
        // Android può passare tipo=ORDINE: le fatture fornitore non includono ordini.
        if (tipo != null && "ORDINE".equalsIgnoreCase(tipo.trim())) {
            send(exchange, 200, List.of());
            return;
        }
        List<FatturaFornitore> invoices = FatturaFornitoreDao.findAllDetailed();
        ApiPage.Request page = ApiPage.Request.from(query);
        if (!page.enabled()) {
            send(exchange, 200, invoices);
            return;
        }
        int total = invoices.size();
        int toIndex = Math.min(page.offset() + page.size(), total);
        List<FatturaFornitore> slice = page.offset() >= total
                ? List.of()
                : invoices.subList(page.offset(), toIndex);
        send(exchange, 200, ApiPage.envelope(slice, page, total));
    }

    private static LocalDate optionalDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Data non valida (aaaa-mm-gg).", e);
        }
    }

    private static Cliente findClient(long id) {
        return ClienteService.findById(id)
                .orElseThrow(() -> new NotFoundException("Cliente non trovato."));
    }

    private static Cliente withClientId(Cliente body, long id) {
        return new Cliente(id, body.ragioneSociale(), body.piva(), body.cf(),
                body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono(),
                body.pec(), body.codiceDestinatario(), body.nazione());
    }

    private static Fornitore findSupplier(long id) {
        return FornitoreService.findById(id)
                .orElseThrow(() -> new NotFoundException("Fornitore non trovato."));
    }

    private static Prodotto findProduct(long id) {
        return ProdottoService.findById(id)
                .orElseThrow(() -> new NotFoundException("Prodotto non trovato."));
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

    private static final class ForbiddenException extends RuntimeException {
        private ForbiddenException(String message) {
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

    private static int integer(String value, String field) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Parametro " + field + " non valido.");
        }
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
