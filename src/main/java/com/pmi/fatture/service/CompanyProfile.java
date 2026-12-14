package com.pmi.fatture.service;

import com.pmi.fatture.db.ImpostazioniDao;

public record CompanyProfile(String name, String vatNumber, String fiscalCode, String address,
                             String postalCode, String city, String province, String email,
                             String phone, String iban, String pec, String regimeFiscale,
                             String nazione) {
    public CompanyProfile {
        name = value(name);
        vatNumber = value(vatNumber);
        fiscalCode = value(fiscalCode);
        address = value(address);
        postalCode = value(postalCode);
        city = value(city);
        province = value(province);
        email = value(email);
        phone = value(phone);
        iban = value(iban);
        pec = value(pec);
        regimeFiscale = value(regimeFiscale).isBlank() ? "RF01" : value(regimeFiscale);
        nazione = value(nazione).isBlank() ? "IT" : value(nazione).toUpperCase();
    }

    public static CompanyProfile load() {
        return new CompanyProfile(
                ImpostazioniDao.get("azienda.ragione_sociale", "Azienda"),
                ImpostazioniDao.get("azienda.piva", ""),
                ImpostazioniDao.get("azienda.cf", ""),
                ImpostazioniDao.get("azienda.indirizzo", ""),
                ImpostazioniDao.get("azienda.cap", ""),
                ImpostazioniDao.get("azienda.citta", ""),
                ImpostazioniDao.get("azienda.provincia", ""),
                ImpostazioniDao.get("azienda.email", ""),
                ImpostazioniDao.get("azienda.telefono", ""),
                ImpostazioniDao.get("azienda.iban", ""),
                ImpostazioniDao.get("azienda.pec", ""),
                ImpostazioniDao.get("azienda.regime_fiscale", "RF01"),
                ImpostazioniDao.get("azienda.nazione", "IT"));
    }

    public static CompanyProfile sample() {
        return new CompanyProfile("Azienda Demo", "", "", "", "", "", "", "", "", "", "", "RF01", "IT");
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }
}
