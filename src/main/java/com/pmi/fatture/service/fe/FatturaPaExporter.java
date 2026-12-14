package com.pmi.fatture.service.fe;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.CompanyProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FatturaPaExporter {
    private FatturaPaExporter() {
    }

    public static ExportResult exportTo(Fattura fattura, Path destination) throws IOException {
        Cliente cliente = ClienteDao.findById(fattura.getClienteId())
                .orElseThrow(() -> new IllegalArgumentException("Cliente della fattura non trovato."));
        CompanyProfile company = CompanyProfile.load();
        String progressivo = nextProgressivo();
        String xml = FatturaPaXmlBuilder.build(fattura, cliente, company, progressivo);
        String fileName = FatturaPaXmlBuilder.suggestedFileName(company, progressivo);
        Path target = destination;
        if (Files.isDirectory(destination)) {
            target = destination.resolve(fileName);
        }
        Files.writeString(target, xml, StandardCharsets.UTF_8);
        return new ExportResult(target, fileName, progressivo, xml);
    }

    public static String xmlFor(Fattura fattura) {
        Cliente cliente = ClienteDao.findById(fattura.getClienteId())
                .orElseThrow(() -> new IllegalArgumentException("Cliente della fattura non trovato."));
        CompanyProfile company = CompanyProfile.load();
        String progressivo = peekProgressivo();
        return FatturaPaXmlBuilder.build(fattura, cliente, company, progressivo);
    }

    public static synchronized String nextProgressivo() {
        int current = Integer.parseInt(ImpostazioniDao.get("fe.progressivo", "0"));
        int next = current + 1;
        if (next > 99999) next = 1;
        ImpostazioniDao.set("fe.progressivo", Integer.toString(next));
        return formatProgressivo(next);
    }

    public static String peekProgressivo() {
        int current = Integer.parseInt(ImpostazioniDao.get("fe.progressivo", "0")) + 1;
        if (current > 99999) current = 1;
        return formatProgressivo(current);
    }

    private static String formatProgressivo(int value) {
        return String.format("%05d", value);
    }

    public record ExportResult(Path path, String fileName, String progressivo, String xml) {
    }
}
