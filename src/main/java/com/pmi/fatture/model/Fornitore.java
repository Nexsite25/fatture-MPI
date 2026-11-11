package com.pmi.fatture.model;

public record Fornitore(long id, String ragioneSociale, String piva, String cf,
                        String indirizzo, String cap, String citta, String provincia,
                        String email, String telefono) {
}
