package com.pmi.fatture.service;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.model.Cliente;

import java.util.List;
import java.util.Optional;

public final class ClienteService {
    private ClienteService() {
    }

    public static List<Cliente> findAll() {
        return ClienteDao.findAll();
    }

    public static List<Cliente> findAll(java.time.Instant updatedSince) {
        return ClienteDao.findAll(updatedSince);
    }

    public static Optional<Cliente> findById(long id) {
        return ClienteDao.findById(id);
    }

    public static long salva(Cliente cliente) {
        if (cliente.ragioneSociale().isBlank()) {
            throw new IllegalArgumentException("La ragione sociale è obbligatoria.");
        }
        String codice = cliente.codiceDestinatario();
        if (!codice.isBlank() && codice.length() != 7) {
            throw new IllegalArgumentException("Il codice destinatario SDI deve avere 7 caratteri.");
        }
        if (cliente.nazione().length() > 2) {
            throw new IllegalArgumentException("La nazione deve essere un codice ISO di 2 caratteri.");
        }
        return ClienteDao.salva(cliente);
    }

    public static void elimina(long id) {
        ClienteDao.elimina(id);
    }
}
