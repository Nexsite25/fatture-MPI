package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.ui.Ui;

import java.time.format.DateTimeFormatter;

/**
 * Genera il layout italiano della fattura, condiviso da anteprima, stampa e PDF.
 */
public class InvoiceHtml {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private InvoiceHtml() {
    }

    public static String of(Fattura f) {
        return of(f, DocumentAppearance.load(), CompanyProfile.load());
    }

    public static String of(Fattura f, DocumentAppearance appearance, CompanyProfile company) {
        String iban = company.iban();

        StringBuilder html = new StringBuilder(5000);
        html.append(DocumentBrandingHtml.start(appearance, """
                table{border-collapse:collapse;width:100%}
                td,th{padding:6px 8px;vertical-align:top}
                .head{border:0}
                .docmeta{font-size:10pt;font-weight:bold}
                .muted{color:#666;font-weight:normal}
                .section{background:ACCENT;color:#fff;text-align:left;font-size:10pt;font-weight:bold}
                .customer{border:0}
                .customer td{border:0;padding:3px 8px}
                .label{width:120px;font-weight:bold}
                .items th{background:ACCENT;color:#fff;font-size:8.5pt}
                .items td{border:1px solid #a4a4a4}
                .right{text-align:right;white-space:nowrap}
                .center{text-align:center}
                .description{width:38%}
                .blank td{height:19px}
                .payment{width:100%;border:1px solid #777}
                .payment td{height:58px;line-height:1.6}
                .totals{width:100%}
                .totals td{border:0;padding:5px 7px}
                .total td{border-top:1px solid #555;font-size:13pt;font-weight:bold;padding-top:9px}
                .notes{margin-top:14px;border:1px solid #aaa}
                .notes td{line-height:1.5}
                .thanks{border:1px solid #777;text-align:center;padding:4px;font-weight:bold}
                .status{margin-top:5px;text-transform:uppercase;font-size:8.5pt;color:#555}
                """.replace("ACCENT", appearance.accentColor())));
        html.append(DocumentBrandingHtml.company(appearance, company));
        html.append(appearance.element("title", "FATTURA", "document-title"));

        html.append("<div id='layout-meta' class='document-element'><table><tr>")
                .append("<td class='head docmeta'>Numero fattura: ")
                .append(esc(f.numeroFormattato())).append("</td>")
                .append("<td class='head docmeta right'>Data: ")
                .append(esc(f.getData().format(DATA))).append("</td>")
                .append("</tr>");
        if (f.getOggetto() != null && !f.getOggetto().isBlank()) {
            html.append("<tr><td class='head docmeta' colspan='2'>Oggetto: ")
                    .append(esc(f.getOggetto())).append("</td></tr>");
        }
        html.append("<tr><td class='head status'>Stato: ")
                .append(esc(statoItaliano(f.getStato())))
                .append("</td><td class='head right muted'>")
                .append(f.getEmessaIl() == null ? "" : "Data emissione: "
                        + esc(f.getEmessaIl().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"))))
                .append("</td></tr></table>");
        if (f.getDataScadenza() != null) {
            html.append("<div class='docmeta'>Scadenza: ")
                    .append(esc(f.getDataScadenza().format(DATA))).append("</div>");
        }
        html.append("</div>");

        html.append("<div id='layout-party' class='document-element'><table><tr><td class='section' colspan='2'>")
                .append("FATTURA INTESTATA A</td></tr></table>")
                .append("<table class='customer'>")
                .append(customerRow("Ragione sociale", f.getClienteDenominazione()));
        appendCustomerRow(html, "Indirizzo", f.getClienteIndirizzo());
        appendCustomerRow(html, "CAP e città",
                indirizzoCitta(f.getClienteCap(), f.getClienteCitta(), f.getClienteProvincia()));
        appendCustomerRow(html, "Partita IVA", f.getClientePiva());
        appendCustomerRow(html, "Codice fiscale", f.getClienteCf());
        appendCustomerRow(html, "Email", f.getClienteEmail());
        appendCustomerRow(html, "Telefono", f.getClienteTelefono());
        html.append("</table></div>");

        if (f.getNote() != null && !f.getNote().isBlank()) {
            html.append("<div id='layout-notes' class='document-element'>");
            html.append("<table class='notes'><tr><td><strong>Note iniziali</strong><br/>")
                    .append(esc(f.getNote())).append("</td></tr></table></div>");
        }

        html.append("<div id='layout-items' class='document-element'><table><tr><td class='section' colspan='6'>")
                .append("BENI E SERVIZI</td></tr></table>")
                .append("<table class='items document-table'><thead><tr>")
                .append("<th class='description'>DESCRIZIONE</th>")
                .append("<th class='right'>PREZZO UNITARIO</th>")
                .append("<th class='center'>QUANTITÀ</th>")
                .append("<th class='right'>SCONTO</th>")
                .append("<th class='center'>IVA</th>")
                .append("<th class='right'>IMPONIBILE</th>")
                .append("</tr></thead><tbody>");

        for (RigaFattura riga : f.getRighe()) {
            html.append("<tr><td>").append(esc(riga.descrizione())).append("</td>")
                    .append("<td class='right'>").append(Ui.eur(riga.prezzoUnitario())).append("</td>")
                    .append("<td class='center'>").append(esc(numero(riga.quantita().stripTrailingZeros().toPlainString())))
                    .append("</td><td class='right'>")
                    .append(esc(numero(riga.scontoPercentuale().stripTrailingZeros().toPlainString()))).append("%</td>")
                    .append("<td class='center'>")
                    .append(esc(com.pmi.fatture.model.NaturaIva.etichettaAliquota(
                            riga.aliquotaIva(), riga.naturaIva()))).append("</td>")
                    .append("<td class='right'>").append(Ui.eur(riga.imponibileRiga())).append("</td></tr>");
        }
        int blankRows = Math.max(0, 6 - f.getRighe().size());
        for (int i = 0; i < blankRows; i++) {
            html.append("<tr class='blank'><td>&#160;</td><td></td><td></td><td></td><td></td><td></td></tr>");
        }
        html.append("</tbody></table></div>");

        html.append("<div id='layout-payment' class='document-element'><table class='payment'><tr><td>");
        if (f.getPagamento() != null && !f.getPagamento().isBlank()) {
            html.append("<strong>Modalità di pagamento</strong><br/>").append(esc(f.getPagamento()));
        } else {
            html.append("<strong>Modalità di pagamento</strong><br/>Da concordare");
        }
        if (!iban.isBlank()) html.append("<br/><strong>IBAN:</strong> ").append(esc(iban));
        html.append("</td></tr></table></div>")
                .append("<div id='layout-totals' class='document-element'><table class='totals'>")
                .append("<tr><td>Imponibile</td><td class='right'>").append(Ui.eur(f.imponibile())).append("</td></tr>")
                .append("<tr><td>IVA</td><td class='right'>").append(Ui.eur(f.iva())).append("</td></tr>")
                .append("<tr class='total'><td>TOTALE DA PAGARE</td><td class='right'>")
                .append(Ui.eur(f.totale())).append("</td></tr></table></div>");

        html.append(appearance.element("footer", "<div class='thanks'>Grazie per la fiducia.</div>",
                "document-footer"));
        html.append(DocumentBrandingHtml.signature(appearance, company)).append("</div></body></html>");
        return html.toString();
    }

    private static String customerRow(String label, String value) {
        return "<tr><td class='label'>" + esc(label) + ":</td><td>" + esc(value) + "</td></tr>";
    }

    private static void appendCustomerRow(StringBuilder html, String label, String value) {
        if (value != null && !value.isBlank()) html.append(customerRow(label, value));
    }

    private static String indirizzoCitta(String cap, String citta, String provincia) {
        StringBuilder value = new StringBuilder();
        if (cap != null && !cap.isBlank()) value.append(cap.trim());
        if (citta != null && !citta.isBlank()) {
            if (!value.isEmpty()) value.append(' ');
            value.append(citta.trim());
        }
        if (provincia != null && !provincia.isBlank()) value.append(" (").append(provincia.trim()).append(')');
        return value.toString();
    }

    private static String statoItaliano(String stato) {
        if (Fattura.PAGATA.equals(stato)) return "Pagata";
        if (Fattura.EMESSA.equals(stato)) return "Emessa";
        return stato == null ? "" : stato;
    }

    private static String numero(String value) {
        return value.replace('.', ',');
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
