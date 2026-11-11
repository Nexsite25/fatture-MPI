package com.pmi.fatture.model;

public record Cliente(long id, String ragioneSociale, String piva, String cf,
                      String indirizzo, String cap, String citta, String provincia,
                      String email, String telefono) {

    public String indirizzoCompleto() {
        StringBuilder sb = new StringBuilder();
        if (indirizzo != null && !indirizzo.isBlank()) sb.append(indirizzo);
        if (cap != null && !cap.isBlank()) sb.append(sb.length() > 0 ? ", " : "").append(cap);
        if (citta != null && !citta.isBlank()) sb.append(sb.length() > 0 ? " " : "").append(citta);
        if (provincia != null && !provincia.isBlank()) sb.append(" (").append(provincia).append(")");
        return sb.toString();
    }
}
