package com.pmi.fatture.api;

import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.FatturaService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Endpoint FE/FatturaPA estratti da ApiServer. */
final class InvoiceFeApi {
    private InvoiceFeApi() {
    }

    static void sendXml(com.sun.net.httpserver.HttpExchange exchange, long id) throws IOException {
        Fattura invoice = FatturaDao.findById(id);
        byte[] body = FatturaService.xmlFatturaPa(id).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/xml; charset=utf-8");
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"" + invoice.numeroFormattato() + "-fatturapa.xml\"");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    static Fattura patchStatus(long id, String status, String message) {
        FatturaService.aggiornaStatoFe(id, status, message);
        return FatturaDao.findById(id);
    }
}
