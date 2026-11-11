package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaFattura;

import java.util.Objects;

public final class FatturaService {
    private final FatturaRepository repository;

    public FatturaService(FatturaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Fattura salva(Fattura invoice) {
        validate(invoice);
        return repository.salva(invoice);
    }

    static void validate(Fattura invoice) {
        Objects.requireNonNull(invoice, "fattura");
        if (invoice.getClienteId() <= 0) {
            throw new IllegalArgumentException("Selezionare un cliente valido.");
        }
        if (invoice.getData() == null || (invoice.getDataScadenza() != null
                && invoice.getDataScadenza().isBefore(invoice.getData()))) {
            throw new IllegalArgumentException("Date della fattura non valide.");
        }
        if (invoice.getAnno() != invoice.getData().getYear()) {
            throw new IllegalArgumentException("L'anno deve corrispondere alla data della fattura.");
        }
        if (invoice.getRighe().isEmpty()) {
            throw new IllegalArgumentException("Aggiungere almeno una riga alla fattura.");
        }
        if (invoice.getOggetto().length() > 255) {
            throw new IllegalArgumentException("L'oggetto può contenere al massimo 255 caratteri.");
        }
        if (invoice.getPagamento() == null || invoice.getPagamento().length() > 100) {
            throw new IllegalArgumentException("La modalità di pagamento può contenere al massimo 100 caratteri.");
        }
        if (invoice.getNote() == null || invoice.getNote().length() > 500) {
            throw new IllegalArgumentException("Le note possono contenere al massimo 500 caratteri.");
        }
        if (!Fattura.EMESSA.equals(invoice.getStato()) && !Fattura.PAGATA.equals(invoice.getStato())) {
            throw new IllegalArgumentException("Stato fattura non valido.");
        }
        for (RigaFattura row : invoice.getRighe()) {
            NaturaIva.validaCoerenzaAliquota(row.aliquotaIva(), row.naturaIva());
        }
    }
}
