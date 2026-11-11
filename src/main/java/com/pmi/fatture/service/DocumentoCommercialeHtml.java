package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.RigaDocumentoCommerciale;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class DocumentoCommercialeHtml {
    private static final NumberFormat EUR = NumberFormat.getCurrencyInstance(Locale.ITALY);

    private DocumentoCommercialeHtml() {
    }

    public static String of(DocumentoCommerciale doc) {
        return of(doc, DocumentAppearance.load(), CompanyProfile.load());
    }

    public static String of(DocumentoCommerciale doc, DocumentAppearance appearance, CompanyProfile company) {
        BigDecimal imponibile = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        StringBuilder rows = new StringBuilder();
        for (RigaDocumentoCommerciale row : doc.getRighe()) {
            imponibile = imponibile.add(row.imponibileRiga());
            iva = iva.add(row.ivaRiga());
            rows.append("<tr><td>").append(escape(row.descrizione())).append("</td><td class='num'>")
                    .append(row.quantita().stripTrailingZeros().toPlainString())
                    .append("</td><td class='num'>").append(EUR.format(row.prezzoUnitario()))
                    .append("</td><td class='num'>").append(row.scontoPercentuale().stripTrailingZeros().toPlainString())
                    .append("%</td><td class='num'>")
                    .append(escape(com.pmi.fatture.model.NaturaIva.etichettaAliquota(
                            row.aliquotaIva(), row.naturaIva())))
                    .append("</td><td class='num'>").append(EUR.format(row.imponibileRiga())).append("</td></tr>");
        }
        String title = (doc.getCategoria() == DocumentoCommerciale.Categoria.PREVENTIVO
                ? "PREVENTIVO" : "ORDINE") + (doc.getTipo() == DocumentoCommerciale.Tipo.ACQUISTO
                ? " DI ACQUISTO" : " DI VENDITA");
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
        html.append(appearance.element("title", escape(title), "document-title"));
        html.append("<div id='layout-meta' class='document-element'><strong>Numero:</strong> ")
                .append(escape(doc.numeroFormattato())).append(" · ")
                .append(escape(doc.getTipo().name()))
                .append("<br/><strong>Data:</strong> ").append(escape(doc.getData().toString()))
                .append("<br/><strong>Consegna:</strong> ")
                .append(escape(doc.getConsegna() == null ? "—" : doc.getConsegna().toString()))
                .append(validitaHtml(doc))
                .append(doc.getOggetto() == null || doc.getOggetto().isBlank()
                        ? "" : "<br/><strong>Oggetto:</strong> " + escape(doc.getOggetto()))
                .append("<br/><strong>Riferimento:</strong> ").append(escape(doc.getRiferimento()))
                .append("<br/><strong>Stato:</strong> ").append(escape(doc.getStato())).append("</div>");
        html.append("<div id='layout-party' class='document-element'><strong>")
                .append(doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA ? "Cliente" : "Fornitore")
                .append(":</strong> ").append(escape(doc.getControparte())).append("</div>");
        html.append("<div id='layout-items' class='document-element'><table class='document-table'>")
                .append("<thead><tr><th>Descrizione</th><th class='num'>Q.tà</th><th class='num'>Prezzo</th>")
                .append("<th class='num'>Sconto</th><th class='num'>IVA</th><th class='num'>Imponibile</th></tr></thead>")
                .append("<tbody>").append(rows).append("</tbody></table></div>");
        html.append("<div id='layout-totals' class='document-element'><table class='totals'>")
                .append("<tr><td>Imponibile</td><td class='num'>").append(EUR.format(imponibile))
                .append("</td></tr><tr><td>IVA</td><td class='num'>").append(EUR.format(iva))
                .append("</td></tr><tr class='grand'><td>Totale</td><td class='num'>")
                .append(EUR.format(imponibile.add(iva))).append("</td></tr></table></div>");
        if (doc.getNote() != null && !doc.getNote().isBlank()) {
            html.append(appearance.element("notes",
                    "<div class='notes'>" + escape(doc.getNote()) + "</div>", ""));
        }
        html.append(DocumentBrandingHtml.footer(appearance, company));
        html.append(DocumentBrandingHtml.signature(appearance, company)).append("</div></body></html>");
        return html.toString();
    }

    private static String validitaHtml(DocumentoCommerciale doc) {
        return doc.getValidoFinoAl() == null ? ""
                : "<br/><b>Valido fino al:</b> " + escape(doc.getValidoFinoAl().toString());
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
