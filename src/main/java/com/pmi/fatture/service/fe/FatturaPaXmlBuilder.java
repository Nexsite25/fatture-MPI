package com.pmi.fatture.service.fe;

import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.model.ScadenzaFattura;
import com.pmi.fatture.service.CompanyProfile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FatturaPaXmlBuilder {
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private FatturaPaXmlBuilder() {
    }

    public static String build(Fattura fattura, Cliente cliente, CompanyProfile company, String progressivo) {
        FatturaPaValidator.requireValid(fattura, cliente, company);
        String codice = cliente.codiceDestinatarioEffettivo();
        String formato = "XXXXXXX".equals(codice) ? "FPA12" : "FPR12";
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<p:FatturaElettronica versione=\"").append(formato)
                .append("\" xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\" ")
                .append("xmlns:p=\"http://ivaservizi.agenziaentrate.gov.it/docs/xsd/fatture/v1.2\" ")
                .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n");
        xml.append("  <FatturaElettronicaHeader>\n");
        xml.append("    <DatiTrasmissione>\n");
        xml.append("      <IdTrasmittente>\n");
        xml.append("        <IdPaese>").append(esc(company.nazione())).append("</IdPaese>\n");
        xml.append("        <IdCodice>").append(esc(idCodice(company))).append("</IdCodice>\n");
        xml.append("      </IdTrasmittente>\n");
        xml.append("      <ProgressivoInvio>").append(esc(progressivo)).append("</ProgressivoInvio>\n");
        xml.append("      <FormatoTrasmissione>").append(formato).append("</FormatoTrasmissione>\n");
        xml.append("      <CodiceDestinatario>").append(esc(codice)).append("</CodiceDestinatario>\n");
        if (!cliente.pec().isBlank() && ("0000000".equals(codice) || "XXXXXXX".equals(codice))) {
            xml.append("      <PECDestinatario>").append(esc(cliente.pec())).append("</PECDestinatario>\n");
        }
        xml.append("    </DatiTrasmissione>\n");
        appendCedente(xml, company);
        appendCessionario(xml, cliente);
        xml.append("  </FatturaElettronicaHeader>\n");
        xml.append("  <FatturaElettronicaBody>\n");
        xml.append("    <DatiGenerali>\n");
        xml.append("      <DatiGeneraliDocumento>\n");
        xml.append("        <TipoDocumento>TD01</TipoDocumento>\n");
        xml.append("        <Divisa>EUR</Divisa>\n");
        xml.append("        <Data>").append(fattura.getData().format(ISO_DATE)).append("</Data>\n");
        xml.append("        <Numero>").append(esc(String.valueOf(fattura.getNumero()))).append("</Numero>\n");
        if (!fattura.getOggetto().isBlank()) {
            xml.append("        <Causale>").append(esc(trim(fattura.getOggetto(), 200))).append("</Causale>\n");
        }
        xml.append("        <ImportoTotaleDocumento>")
                .append(money(fattura.totale())).append("</ImportoTotaleDocumento>\n");
        xml.append("      </DatiGeneraliDocumento>\n");
        xml.append("    </DatiGenerali>\n");
        xml.append("    <DatiBeniServizi>\n");
        int line = 1;
        Map<String, VatSummary> summaries = new LinkedHashMap<>();
        for (RigaFattura riga : fattura.getRighe()) {
            BigDecimal imponibile = riga.imponibileRiga();
            BigDecimal iva = riga.ivaRiga();
            String natura = riga.naturaIva() == null ? "" : riga.naturaIva().trim();
            xml.append("      <DettaglioLinee>\n");
            xml.append("        <NumeroLinea>").append(line++).append("</NumeroLinea>\n");
            xml.append("        <Descrizione>").append(esc(trim(riga.descrizione(), 1000))).append("</Descrizione>\n");
            xml.append("        <Quantita>").append(qty(riga.quantita())).append("</Quantita>\n");
            xml.append("        <PrezzoUnitario>").append(unit(riga.prezzoUnitario())).append("</PrezzoUnitario>\n");
            if (riga.scontoPercentuale() != null && riga.scontoPercentuale().compareTo(BigDecimal.ZERO) > 0) {
                xml.append("        <ScontoMaggiorazione>\n");
                xml.append("          <Tipo>SC</Tipo>\n");
                xml.append("          <Percentuale>").append(unit(riga.scontoPercentuale())).append("</Percentuale>\n");
                xml.append("        </ScontoMaggiorazione>\n");
            }
            xml.append("        <PrezzoTotale>").append(money(imponibile)).append("</PrezzoTotale>\n");
            xml.append("        <AliquotaIVA>").append(unit(riga.aliquotaIva())).append("</AliquotaIVA>\n");
            if (!natura.isBlank()) {
                xml.append("        <Natura>").append(esc(natura)).append("</Natura>\n");
            }
            xml.append("      </DettaglioLinee>\n");
            String key = unit(riga.aliquotaIva()) + "|" + natura;
            summaries.computeIfAbsent(key, ignored -> new VatSummary(riga.aliquotaIva(), natura))
                    .add(imponibile, iva);
        }
        for (VatSummary summary : summaries.values()) {
            xml.append("      <DatiRiepilogo>\n");
            xml.append("        <AliquotaIVA>").append(unit(summary.rate)).append("</AliquotaIVA>\n");
            if (!summary.natura.isBlank()) {
                xml.append("        <Natura>").append(esc(summary.natura)).append("</Natura>\n");
            }
            xml.append("        <ImponibileImporto>").append(money(summary.taxable)).append("</ImponibileImporto>\n");
            xml.append("        <Imposta>").append(money(summary.tax)).append("</Imposta>\n");
            xml.append("        <EsigibilitaIVA>I</EsigibilitaIVA>\n");
            xml.append("      </DatiRiepilogo>\n");
        }
        xml.append("    </DatiBeniServizi>\n");
        appendPagamento(xml, fattura);
        xml.append("  </FatturaElettronicaBody>\n");
        xml.append("</p:FatturaElettronica>\n");
        return xml.toString();
    }

    public static String suggestedFileName(CompanyProfile company, String progressivo) {
        String id = idCodice(company).replaceAll("[^A-Za-z0-9]", "");
        if (id.isBlank()) id = "00000000000";
        return "IT" + id + "_" + progressivo + ".xml";
    }

    private static void appendCedente(StringBuilder xml, CompanyProfile company) {
        xml.append("    <CedentePrestatore>\n");
        xml.append("      <DatiAnagrafici>\n");
        xml.append("        <IdFiscaleIVA>\n");
        xml.append("          <IdPaese>").append(esc(company.nazione())).append("</IdPaese>\n");
        xml.append("          <IdCodice>").append(esc(digits(company.vatNumber(), company.fiscalCode())))
                .append("</IdCodice>\n");
        xml.append("        </IdFiscaleIVA>\n");
        if (!company.fiscalCode().isBlank()) {
            xml.append("        <CodiceFiscale>").append(esc(company.fiscalCode())).append("</CodiceFiscale>\n");
        }
        xml.append("        <Anagrafica>\n");
        xml.append("          <Denominazione>").append(esc(trim(company.name(), 80))).append("</Denominazione>\n");
        xml.append("        </Anagrafica>\n");
        xml.append("        <RegimeFiscale>").append(esc(company.regimeFiscale())).append("</RegimeFiscale>\n");
        xml.append("      </DatiAnagrafici>\n");
        xml.append("      <Sede>\n");
        xml.append("        <Indirizzo>").append(esc(trim(company.address(), 60))).append("</Indirizzo>\n");
        xml.append("        <CAP>").append(esc(company.postalCode())).append("</CAP>\n");
        xml.append("        <Comune>").append(esc(trim(company.city(), 60))).append("</Comune>\n");
        xml.append("        <Provincia>").append(esc(trim(company.province(), 2).toUpperCase())).append("</Provincia>\n");
        xml.append("        <Nazione>").append(esc(company.nazione())).append("</Nazione>\n");
        xml.append("      </Sede>\n");
        xml.append("    </CedentePrestatore>\n");
    }

    private static void appendCessionario(StringBuilder xml, Cliente cliente) {
        xml.append("    <CessionarioCommittente>\n");
        xml.append("      <DatiAnagrafici>\n");
        if (!cliente.piva().isBlank()) {
            xml.append("        <IdFiscaleIVA>\n");
            xml.append("          <IdPaese>").append(esc(cliente.nazione())).append("</IdPaese>\n");
            xml.append("          <IdCodice>").append(esc(digits(cliente.piva(), ""))).append("</IdCodice>\n");
            xml.append("        </IdFiscaleIVA>\n");
        }
        if (!cliente.cf().isBlank()) {
            xml.append("        <CodiceFiscale>").append(esc(cliente.cf())).append("</CodiceFiscale>\n");
        }
        xml.append("        <Anagrafica>\n");
        xml.append("          <Denominazione>").append(esc(trim(cliente.ragioneSociale(), 80)))
                .append("</Denominazione>\n");
        xml.append("        </Anagrafica>\n");
        xml.append("      </DatiAnagrafici>\n");
        xml.append("      <Sede>\n");
        xml.append("        <Indirizzo>").append(esc(trim(cliente.indirizzo(), 60))).append("</Indirizzo>\n");
        xml.append("        <CAP>").append(esc(cliente.cap())).append("</CAP>\n");
        xml.append("        <Comune>").append(esc(trim(cliente.citta(), 60))).append("</Comune>\n");
        xml.append("        <Provincia>").append(esc(trim(cliente.provincia(), 2).toUpperCase()))
                .append("</Provincia>\n");
        xml.append("        <Nazione>").append(esc(cliente.nazione())).append("</Nazione>\n");
        xml.append("      </Sede>\n");
        xml.append("    </CessionarioCommittente>\n");
    }

    private static void appendPagamento(StringBuilder xml, Fattura fattura) {
        xml.append("    <DatiPagamento>\n");
        xml.append("      <CondizioniPagamento>")
                .append(fattura.getScadenze().size() > 1 ? "TP01" : "TP02")
                .append("</CondizioniPagamento>\n");
        if (fattura.getScadenze().isEmpty()) {
            xml.append("      <DettaglioPagamento>\n");
            xml.append("        <ModalitaPagamento>MP05</ModalitaPagamento>\n");
            if (fattura.getDataScadenza() != null) {
                xml.append("        <DataScadenzaPagamento>")
                        .append(fattura.getDataScadenza().format(ISO_DATE))
                        .append("</DataScadenzaPagamento>\n");
            }
            xml.append("        <ImportoPagamento>").append(money(fattura.totale())).append("</ImportoPagamento>\n");
            xml.append("      </DettaglioPagamento>\n");
        } else {
            for (ScadenzaFattura scadenza : fattura.getScadenze()) {
                xml.append("      <DettaglioPagamento>\n");
                xml.append("        <ModalitaPagamento>MP05</ModalitaPagamento>\n");
                xml.append("        <DataScadenzaPagamento>")
                        .append(scadenza.getDataScadenza().format(ISO_DATE))
                        .append("</DataScadenzaPagamento>\n");
                xml.append("        <ImportoPagamento>").append(money(scadenza.getImporto()))
                        .append("</ImportoPagamento>\n");
                xml.append("      </DettaglioPagamento>\n");
            }
        }
        xml.append("    </DatiPagamento>\n");
    }

    private static String idCodice(CompanyProfile company) {
        return digits(company.vatNumber(), company.fiscalCode());
    }

    private static String digits(String primary, String fallback) {
        String value = primary == null || primary.isBlank() ? fallback : primary;
        if (value == null) return "";
        return value.replaceAll("[^A-Za-z0-9]", "");
    }

    private static String money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String unit(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String qty(BigDecimal value) {
        return (value == null ? BigDecimal.ONE : value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String trim(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static final class VatSummary {
        private final BigDecimal rate;
        private final String natura;
        private BigDecimal taxable = BigDecimal.ZERO;
        private BigDecimal tax = BigDecimal.ZERO;

        private VatSummary(BigDecimal rate, String natura) {
            this.rate = rate == null ? BigDecimal.ZERO : rate;
            this.natura = natura == null ? "" : natura;
        }

        private void add(BigDecimal imponibile, BigDecimal iva) {
            taxable = taxable.add(imponibile);
            tax = tax.add(iva);
        }
    }
}
