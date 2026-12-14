package com.pmi.fatture.api;

import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fornitore;
import com.pmi.fatture.model.Prodotto;
import com.pmi.fatture.service.ClienteService;
import com.pmi.fatture.service.FornitoreService;
import com.pmi.fatture.service.ProdottoService;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

import static com.pmi.fatture.api.ApiSupport.*;

/** Handler API per clienti, fornitori e prodotti. */
final class MasterDataApi {
    private MasterDataApi() {
    }

    static boolean handle(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                          String method, Map<String, String> query) throws IOException {
        return switch (segments[0]) {
            case "clients" -> {
                handleClients(exchange, segments, method, query);
                yield true;
            }
            case "suppliers" -> {
                handleSuppliers(exchange, segments, method, query);
                yield true;
            }
            case "products" -> {
                handleProducts(exchange, segments, method, query);
                yield true;
            }
            default -> false;
        };
    }

    private static void handleClients(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                      String method, Map<String, String> query) throws IOException {
        Instant since = optionalInstant(query.get("updated_since"));
        if (segments.length == 1) {
            if ("GET".equals(method)) send(exchange, 200, ClienteService.findAll(since));
            else if ("POST".equals(method)) {
                Cliente body = readBody(exchange, Cliente.class);
                long id = ClienteService.salva(withId(body, 0));
                send(exchange, 201, findClient(id));
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        long id = positiveId(segments[1]);
        if ("GET".equals(method)) send(exchange, 200, findClient(id));
        else if ("PUT".equals(method)) {
            findClient(id);
            Cliente body = readBody(exchange, Cliente.class);
            ClienteService.salva(withId(body, id));
            send(exchange, 200, findClient(id));
        } else if ("DELETE".equals(method)) {
            requireAdminApi();
            findClient(id);
            ClienteService.elimina(id);
            noContent(exchange);
        } else methodNotAllowed(exchange, "GET, PUT, DELETE");
    }

    private static void handleSuppliers(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                        String method, Map<String, String> query) throws IOException {
        Instant since = optionalInstant(query.get("updated_since"));
        if (segments.length == 1) {
            if ("GET".equals(method)) send(exchange, 200, FornitoreService.findAll(since));
            else if ("POST".equals(method)) {
                Fornitore body = readBody(exchange, Fornitore.class);
                long id = FornitoreService.salva(new Fornitore(0, body.ragioneSociale(), body.piva(), body.cf(),
                        body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono()));
                send(exchange, 201, findSupplier(id));
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        long id = positiveId(segments[1]);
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
            FornitoreService.elimina(id);
            noContent(exchange);
        } else methodNotAllowed(exchange, "GET, PUT, DELETE");
    }

    private static void handleProducts(com.sun.net.httpserver.HttpExchange exchange, String[] segments,
                                       String method, Map<String, String> query) throws IOException {
        Instant since = optionalInstant(query.get("updated_since"));
        if (segments.length == 1) {
            if ("GET".equals(method)) send(exchange, 200, ProdottoService.findAll(since));
            else if ("POST".equals(method)) {
                Prodotto body = readBody(exchange, Prodotto.class);
                long id = ProdottoService.salva(new Prodotto(0, body.codice(), body.descrizione(),
                        body.prezzo(), body.unitaMisura(), body.attivo()));
                send(exchange, 201, findProduct(id));
            } else methodNotAllowed(exchange, "GET, POST");
            return;
        }
        long id = positiveId(segments[1]);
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
            ProdottoService.elimina(id);
            noContent(exchange);
        } else methodNotAllowed(exchange, "GET, PUT, DELETE");
    }

    private static Cliente findClient(long id) {
        return ClienteService.findById(id)
                .orElseThrow(() -> new NotFoundException("Cliente non trovato."));
    }

    private static Fornitore findSupplier(long id) {
        return FornitoreService.findById(id)
                .orElseThrow(() -> new NotFoundException("Fornitore non trovato."));
    }

    private static Prodotto findProduct(long id) {
        return ProdottoService.findById(id)
                .orElseThrow(() -> new NotFoundException("Prodotto non trovato."));
    }

    private static Cliente withId(Cliente body, long id) {
        return new Cliente(id, body.ragioneSociale(), body.piva(), body.cf(),
                body.indirizzo(), body.cap(), body.citta(), body.provincia(), body.email(), body.telefono(),
                body.pec(), body.codiceDestinatario(), body.nazione());
    }
}
