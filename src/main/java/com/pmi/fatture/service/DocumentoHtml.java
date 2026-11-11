package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.NotaCredito;
import com.pmi.fatture.model.RigaDocumentoTrasporto;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class DocumentoHtml {
    private static final NumberFormat EUR = NumberFormat.getCurrencyInstance(Locale.ITALY);

    private DocumentoHtml() {
    }

    public static String of(DocumentoTrasporto d) {
        return of(d, DocumentAppearance.load(), CompanyProfile.load());
    }

    public static String of(DocumentoTrasporto d, DocumentAppearance appearance, CompanyProfile company) {
        String kind = d.getTipo() == DocumentoTrasporto.Tipo.VENDITA ? "DDT DI VENDITA" : "DDT DI ACQUISTO";
        return pagina(kind, d.numeroFormattato(), d.getData().toString(), d.getControparte(),
                d.getDestinazioneMerce(), d.getCausale(), d.getNote(), d.getRighe(), "Totale imponibile",
                appearance, company);
    }

    public static String of(NotaCredito n) {
        return of(n, DocumentAppearance.load(), CompanyProfile.load());
    }

    public static String of(NotaCredito n, DocumentAppearance appearance, CompanyProfile company) {
        return pagina("NOTA DI CREDITO", n.numeroFormattato(), n.getData().toString(), n.getCliente(),
                "", n.getCausale(), "Riferimento fattura: " + n.getFatturaNumero()
                        + " — DDT: " + n.getDdtNumero() + (n.getNote().isBlank() ? "" : "\n" + n.getNote()),
                n.getRighe(), "Totale imponibile", appearance, company);
    }

    private static String pagina(String titolo, String numero, String data, String controparte,
                                 String destinazione, String causale, String note,
                                 java.util.List<RigaDocumentoTrasporto> righe,
                                 String label, DocumentAppearance appearance, CompanyProfile company) {
        BigDecimal imponibile = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        StringBuilder righeHtml = new StringBuilder();
        for (RigaDocumentoTrasporto r : righe) {
            imponibile = imponibile.add(r.imponibileRiga());
            iva = iva.add(r.ivaRiga());
            righeHtml.append("<tr><td>").append(escape(r.descrizione())).append("</td><td class='num'>")
                    .append(r.quantita().stripTrailingZeros().toPlainString()).append("</td><td class='num'>")
                    .append(euro(r.prezzoUnitario())).append("</td><td class='num'>")
                    .append(r.scontoPercentuale().stripTrailingZeros().toPlainString()).append("%</td><td class='num'>")
                    .append(escape(com.pmi.fatture.model.NaturaIva.etichettaAliquota(
                            r.aliquotaIva(), r.naturaIva()))).append("</td><td class='num'>")
                    .append(euro(r.imponibileRiga())).append("</td></tr>");
        }
        String css = """
                table{width:100%;border-collapse:collapse;font-size:11px}
                th{text-align:left}td,th{padding:6px 8px;border-bottom:1px solid #dce2ea}
                .num{text-align:right;white-space:nowrap}
                .totals td{border:0;padding:4px 8px}
                .grand{font-size:15px;font-weight:bold;border-top:1px solid #777!important}
                .notes{white-space:pre-wrap;border:1px solid #dce2ea;padding:8px}
                .document-title{border-bottom:2px solid ACCENT;padding-bottom:5px}
                """.replace("ACCENT", appearance.accentColor());
        StringBuilder html = new StringBuilder(DocumentBrandingHtml.start(appearance, css));
        html.append(DocumentBrandingHtml.company(appearance, company));
        html.append(appearance.element("title", escape(titolo), "document-title"));
        html.append("<div id='layout-meta' class='document-element'><strong>Numero:</strong> ")
                .append(escape(numero)).append("<br/><strong>Data:</strong> ")
                .append(escape(data)).append("</div>");
        html.append("<div id='layout-party' class='document-element'><strong>")
                .append(titolo.contains("ACQUISTO") ? "Fornitore" : "Cliente")
                .append(":</strong> ").append(escape(controparte)).append(destinazioneHtml(destinazione))
                .append("<br/><strong>Causale:</strong> ").append(escape(causale)).append("</div>");
        html.append("<div id='layout-items' class='document-element'><table class='document-table'>")
                .append("<thead><tr><th>Descrizione</th><th class='num'>Q.tà</th><th class='num'>Prezzo</th>")
                .append("<th class='num'>Sconto</th><th class='num'>IVA</th><th class='num'>Imponibile</th></tr></thead>")
                .append("<tbody>").append(righeHtml).append("</tbody></table></div>");
        html.append("<div id='layout-totals' class='document-element'><table class='totals'>")
                .append("<tr><td>").append(escape(label)).append("</td><td class='num'>")
                .append(euro(imponibile)).append("</td></tr><tr><td>IVA</td><td class='num'>")
                .append(euro(iva)).append("</td></tr><tr class='grand'><td>Totale</td><td class='num'>")
                .append(euro(imponibile.add(iva))).append("</td></tr></table></div>");
        if (note != null && !note.isBlank()) {
            html.append(appearance.element("notes", "<div class='notes'>" + escape(note) + "</div>", ""));
        }
        html.append(DocumentBrandingHtml.footer(appearance, company));
        html.append(DocumentBrandingHtml.signature(appearance, company)).append("</div></body></html>");
        return html.toString();
    }

    private static String destinazioneHtml(String destinazione) {
        return destinazione == null || destinazione.isBlank()
                ? ""
                : "<br/><b>Destinazione merce:</b> " + escape(destinazione);
    }

    private static String euro(BigDecimal value) {
        return EUR.format(value);
    }

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
