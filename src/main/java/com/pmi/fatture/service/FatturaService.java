package com.pmi.fatture.service;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.db.ScadenzaFatturaDao;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.ScadenzaFattura;
import com.pmi.fatture.service.fe.FatturaPaExporter;
import com.pmi.fatture.service.fe.FatturaPaValidator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class FatturaService {
    private static final Set<String> FE_STATUSES = Set.of(
            Fattura.FE_BOZZA, Fattura.FE_PRONTA, Fattura.FE_INVIATA, Fattura.FE_ACCETTATA, Fattura.FE_RIFIUTATA);

    private FatturaService() {
    }

    public static Fattura salva(Fattura fattura) {
        validaScadenze(fattura);
        Fattura saved = FatturaDao.salva(fattura);
        ScadenzaFatturaDao.replaceAll(saved.getId(), fattura.getScadenze());
        aggiornaStatoPagamentoDaRate(saved.getId());
        return FatturaDao.findById(saved.getId());
    }

    public static void aggiornaStatoFe(long fatturaId, String nuovoStato, String messaggio) {
        Fattura fattura = FatturaDao.findById(fatturaId);
        String status = nuovoStato == null ? "" : nuovoStato.trim().toUpperCase(Locale.ROOT);
        if (!FE_STATUSES.contains(status)) {
            throw new IllegalArgumentException("Stato FE non valido: " + nuovoStato);
        }
        if (!transizioneFeConsentita(fattura.getStatoFe(), status)) {
            throw new IllegalArgumentException("Transizione FE non consentita: "
                    + fattura.getStatoFe() + " → " + status);
        }
        if (Fattura.FE_PRONTA.equals(status) || Fattura.FE_INVIATA.equals(status)) {
            Cliente cliente = ClienteDao.findById(fattura.getClienteId())
                    .orElseThrow(() -> new IllegalArgumentException("Cliente della fattura non trovato."));
            FatturaPaValidator.requireValid(fattura, cliente, CompanyProfile.load());
        }
        FatturaDao.aggiornaStatoFe(fatturaId, status, messaggio == null ? "" : messaggio.trim());
    }

    public static FatturaPaExporter.ExportResult esportaFatturaPa(long fatturaId, Path destination)
            throws java.io.IOException {
        Fattura fattura = FatturaDao.findById(fatturaId);
        if (Fattura.FE_BOZZA.equals(fattura.getStatoFe())) {
            aggiornaStatoFe(fatturaId, Fattura.FE_PRONTA, "");
            fattura = FatturaDao.findById(fatturaId);
        }
        return FatturaPaExporter.exportTo(fattura, destination);
    }

    public static String xmlFatturaPa(long fatturaId) {
        return FatturaPaExporter.xmlFor(FatturaDao.findById(fatturaId));
    }

    public static void segnaPagata(long fatturaId, boolean pagata) {
        List<ScadenzaFattura> rate = ScadenzaFatturaDao.findByFattura(fatturaId);
        if (rate.isEmpty()) {
            FatturaDao.segnaPagata(fatturaId, pagata);
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (ScadenzaFattura rata : rate) {
            rata.setPagataIl(pagata ? (rata.getPagataIl() == null ? now : rata.getPagataIl()) : null);
        }
        ScadenzaFatturaDao.replaceAll(fatturaId, rate);
        aggiornaStatoPagamentoDaRate(fatturaId);
    }

    public static void segnaRataPagata(long fatturaId, long rataId, boolean pagata) {
        List<ScadenzaFattura> rate = ScadenzaFatturaDao.findByFattura(fatturaId);
        boolean found = false;
        LocalDateTime now = LocalDateTime.now();
        for (ScadenzaFattura rata : rate) {
            if (rata.getId() == rataId) {
                rata.setPagataIl(pagata ? now : null);
                found = true;
            }
        }
        if (!found) throw new IllegalArgumentException("Rata non trovata.");
        ScadenzaFatturaDao.replaceAll(fatturaId, rate);
        aggiornaStatoPagamentoDaRate(fatturaId);
    }

    public static BigDecimal residuo(Fattura fattura) {
        if (fattura.getScadenze().isEmpty()) {
            return Fattura.PAGATA.equals(fattura.getStato()) ? BigDecimal.ZERO.setScale(2)
                    : fattura.totale();
        }
        BigDecimal pagato = fattura.getScadenze().stream()
                .filter(ScadenzaFattura::isPagata)
                .map(ScadenzaFattura::getImporto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return fattura.totale().subtract(pagato).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public static void validaScadenze(Fattura fattura) {
        if (fattura.getScadenze().isEmpty()) return;
        BigDecimal somma = BigDecimal.ZERO;
        int expected = 1;
        for (ScadenzaFattura rata : fattura.getScadenze()) {
            if (rata.getNumeroRata() != expected) {
                throw new IllegalArgumentException("Le rate devono essere numerate progressivamente da 1.");
            }
            if (rata.getDataScadenza() == null) {
                throw new IllegalArgumentException("Ogni rata richiede una data di scadenza.");
            }
            if (rata.getImporto() == null || rata.getImporto().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Ogni rata richiede un importo positivo.");
            }
            somma = somma.add(rata.getImporto());
            expected++;
        }
        if (somma.setScale(2, RoundingMode.HALF_UP).compareTo(fattura.totale()) != 0) {
            throw new IllegalArgumentException("La somma delle rate (" + somma
                    + ") deve coincidere con il totale fattura (" + fattura.totale() + ").");
        }
    }

    public static void aggiornaStatoPagamentoDaRate(long fatturaId) {
        List<ScadenzaFattura> rate = ScadenzaFatturaDao.findByFattura(fatturaId);
        if (rate.isEmpty()) return;
        boolean tuttePagate = rate.stream().allMatch(ScadenzaFattura::isPagata);
        FatturaDao.segnaPagata(fatturaId, tuttePagate);
    }

    private static boolean transizioneFeConsentita(String from, String to) {
        if (from.equals(to)) return true;
        return switch (from) {
            case Fattura.FE_BOZZA -> Set.of(Fattura.FE_PRONTA).contains(to);
            case Fattura.FE_PRONTA -> Set.of(Fattura.FE_BOZZA, Fattura.FE_INVIATA).contains(to);
            case Fattura.FE_INVIATA -> Set.of(Fattura.FE_ACCETTATA, Fattura.FE_RIFIUTATA).contains(to);
            case Fattura.FE_ACCETTATA -> false;
            case Fattura.FE_RIFIUTATA -> Set.of(Fattura.FE_BOZZA, Fattura.FE_PRONTA).contains(to);
            default -> false;
        };
    }
}
