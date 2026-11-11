package com.pmi.fatture.service;

import com.pmi.fatture.db.ImpostazioniDao;

public record CompanyProfile(String name, String vatNumber, String address, String postalCode,
                             String city, String province, String email, String phone, String iban) {
    public CompanyProfile {
        name = value(name);
        vatNumber = value(vatNumber);
        address = value(address);
        postalCode = value(postalCode);
        city = value(city);
        province = value(province);
        email = value(email);
        phone = value(phone);
        iban = value(iban);
    }

    public static CompanyProfile load() {
        return new CompanyProfile(
                ImpostazioniDao.get("azienda.ragione_sociale", "Azienda"),
                ImpostazioniDao.get("azienda.piva", ""),
                ImpostazioniDao.get("azienda.indirizzo", ""),
                ImpostazioniDao.get("azienda.cap", ""),
                ImpostazioniDao.get("azienda.citta", ""),
                ImpostazioniDao.get("azienda.provincia", ""),
                ImpostazioniDao.get("azienda.email", ""),
                ImpostazioniDao.get("azienda.telefono", ""),
                ImpostazioniDao.get("azienda.iban", ""));
    }

    public static CompanyProfile sample() {
        return new CompanyProfile("Azienda Demo", "", "", "", "", "", "", "", "");
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }
}
