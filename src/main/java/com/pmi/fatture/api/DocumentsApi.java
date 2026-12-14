package com.pmi.fatture.api;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.service.DocumentoCommercialeService;
import com.pmi.fatture.service.DocumentoTrasportoService;
import com.pmi.fatture.service.NotaCreditoService;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.pmi.fatture.api.ApiSupport.*;

/** Handler API per DDT, preventivi/ordini e note di credito. */
final class DocumentsApi {
    private DocumentsApi() {
    }

    static boolean handle(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                          String method, Map<String, String> query) throws IOException {
        if (segments.length >= 1 && "credit-notes".equals(segments[0])) {
            if (segments.length == 2 && "GET".equals(method)) {
                send(exchange, 200, NotaCreditoService.findById(positiveId(segments[1])));
                return true;
            }
            sendError(exchange, 404, "Endpoint nota di credito non trovato.");
            return true;
        }
        if ("commercial-documents".equals(segments[0])) {
            handleCommercial(exchange, segments, method, query);
            return true;
        }
        if ("delivery-notes".equals(segments[0])) {
            handleDelivery(exchange, segments, method, query);
            return true;
        }
        return false;
    }

    private static void handleCommercial(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                         String method, Map<String, String> query) throws IOException {
        if (segments.length == 4 && "convert".equals(segments[2]) && "POST".equals(method)) {
            long id = positiveId(segments[1]);
            String target = segments[3];
            var body = readJson(exchange);
            switch (target) {
                case "delivery-note" -> send(exchange, 201,
                        Map.of("id", DocumentoCommercialeService.convertiInDdt(id)));
                case "sales-invoice" -> send(exchange, 201,
                        Map.of("id", DocumentoCommercialeService.convertiInFatturaVendita(id)));
                case "purchase-invoice" -> {
                    String numero = requiredText(body, "number");
                    LocalDate data = requiredDate(body, "date");
                    String metodo = optionalText(body, "paymentMethod");
                    LocalDate scadenza = body.hasNonNull("dueDate") ? requiredDate(body, "dueDate") : null;
                    send(exchange, 201, Map.of("id", DocumentoCommercialeService.convertiInFatturaFornitore(
                            id, numero, data, metodo, scadenza)));
                }
                default -> sendError(exchange, 404, "Conversione non supportata.");
            }
            return;
        }
        if (segments.length == 1) {
            if ("GET".equals(method)) {
                Instant since = optionalInstant(query.get("updated_since"));
                send(exchange, 200, DocumentoCommercialeService.findAll(since));
            } else if ("POST".equals(method)) {
                DocumentoCommerciale body = readBody(exchange, DocumentoCommerciale.class);
                body.setId(0);
                send(exchange, 201, DocumentoCommercialeService.salva(body));
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        if (segments.length == 2) {
            long id = positiveId(segments[1]);
            if ("GET".equals(method)) send(exchange, 200, DocumentoCommercialeService.findById(id));
            else if ("PUT".equals(method)) {
                DocumentoCommerciale body = readBody(exchange, DocumentoCommerciale.class);
                body.setId(id);
                send(exchange, 200, DocumentoCommercialeService.salva(body));
            } else if ("DELETE".equals(method)) {
                DocumentoCommercialeService.elimina(id);
                noContent(exchange);
            } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            return;
        }
        sendError(exchange, 404, "Endpoint non trovato.");
    }

    private static void handleDelivery(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                       String method, Map<String, String> query) throws IOException {
        if (segments.length == 1) {
            if ("GET".equals(method)) {
                Instant since = optionalInstant(query.get("updated_since"));
                send(exchange, 200, DocumentoTrasportoService.findAll(since));
            } else if ("POST".equals(method)) {
                DocumentoTrasporto body = readBody(exchange, DocumentoTrasporto.class);
                body.setId(0);
                send(exchange, 201, DocumentoTrasportoService.salva(body));
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        if (segments.length == 2) {
            long id = positiveId(segments[1]);
            if ("GET".equals(method)) send(exchange, 200, DocumentoTrasportoService.findById(id));
            else if ("PUT".equals(method)) {
                DocumentoTrasporto body = readBody(exchange, DocumentoTrasporto.class);
                body.setId(id);
                send(exchange, 200, DocumentoTrasportoService.salva(body));
            } else if ("DELETE".equals(method)) {
                DocumentoTrasportoService.elimina(id);
                noContent(exchange);
            } else methodNotAllowed(exchange, "GET, PUT, DELETE");
            return;
        }
        sendError(exchange, 404, "Endpoint non trovato.");
    }
}
