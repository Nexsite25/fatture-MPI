package com.pmi.fatture.model;

public record Cliente(long id, String ragioneSociale, String piva, String cf,
                      String indirizzo, String cap, String citta, String provincia,
                      String email, String telefono,
                      String pec, String codiceDestinatario, String nazione) {

    public Cliente {
        ragioneSociale = nz(ragioneSociale);
        piva = nz(piva);
        cf = nz(cf);
        indirizzo = nz(indirizzo);
        cap = nz(cap);
        citta = nz(citta);
        provincia = nz(provincia);
        email = nz(email);
        telefono = nz(telefono);
        pec = nz(pec);
        codiceDestinatario = nz(codiceDestinatario).toUpperCase();
        nazione = nz(nazione).isBlank() ? "IT" : nz(nazione).toUpperCase();
    }

    public String indirizzoCompleto() {
        StringBuilder sb = new StringBuilder();
        if (indirizzo != null && !indirizzo.isBlank()) sb.append(indirizzo);
        if (cap != null && !cap.isBlank()) sb.append(sb.length() > 0 ? ", " : "").append(cap);
        if (citta != null && !citta.isBlank()) sb.append(sb.length() > 0 ? " " : "").append(citta);
        if (provincia != null && !provincia.isBlank()) sb.append(" (").append(provincia).append(")");
        return sb.toString();
    }

    /** Codice SDI effettivo: se vuoto e c'è PEC → 0000000. */
    public String codiceDestinatarioEffettivo() {
        if (!codiceDestinatario.isBlank()) return codiceDestinatario;
        if (!pec.isBlank()) return "0000000";
        return "";
    }

    private static String nz(String value) {
        return value == null ? "" : value.trim();
    }
}
