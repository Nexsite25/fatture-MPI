package com.pmi.fatture.data.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Layout HTML fedele all'anteprima desktop (struttura InvoiceHtml). */
object InvoicePreviewHtml {

    private val DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")

    fun of(f: Fattura, azienda: AziendaSettings? = null): String {
        val company = azienda ?: AziendaSettings()
        val sb = StringBuilder(4000)
        sb.append("<!DOCTYPE html><html><head><meta charset='utf-8'><style>")
        sb.append(
            """
            body{font-family:Arial,Helvetica,sans-serif;color:#152033;margin:16px;font-size:11pt}
            table{border-collapse:collapse;width:100%}
            td,th{padding:6px 8px;vertical-align:top}
            .section{background:#1E5AEF;color:#fff;text-align:left;font-size:10pt;font-weight:bold}
            .items th{background:#1E5AEF;color:#fff;font-size:8.5pt}
            .items td{border:1px solid #a4a4a4}
            .right{text-align:right;white-space:nowrap}
            .total td{border-top:1px solid #555;font-size:13pt;font-weight:bold;padding-top:9px}
            .muted{color:#666}
            .company{margin-bottom:12px}
            """.trimIndent()
        )
        sb.append("</style></head><body>")
        sb.append("<div class='company'><strong>").append(esc(company.ragioneSociale.ifBlank { "Azienda" }))
            .append("</strong><br/>")
        if (company.indirizzo.isNotBlank()) sb.append(esc(company.indirizzo)).append("<br/>")
        val locality = buildString {
            append(company.cap)
            if (company.citta.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append(company.citta)
            }
            if (company.provincia.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append('(').append(company.provincia).append(')')
            }
        }
        if (locality.isNotBlank()) sb.append(esc(locality))
        if (company.piva.isNotBlank()) sb.append("<br/>P.IVA ").append(esc(company.piva))
        sb.append("</div>")

        sb.append("<h2>FATTURA</h2>")
        sb.append("<table><tr><td><strong>Numero:</strong> ").append(esc(f.numeroFormattato))
            .append("</td><td class='right'><strong>Data:</strong> ")
            .append(esc(formatDate(f.data))).append("</td></tr></table>")

        sb.append("<table><tr><td class='section' colspan='2'>FATTURA INTESTATA A</td></tr></table>")
        sb.append("<table>")
        row(sb, "Ragione sociale", f.clienteDenominazione)
        if (f.note.isNotBlank()) row(sb, "Note", f.note)
        sb.append("</table>")

        sb.append("<table><tr><td class='section' colspan='5'>BENI E SERVIZI</td></tr></table>")
        sb.append("<table class='items'><thead><tr>")
            .append("<th>DESCRIZIONE</th><th class='right'>Q.TÀ</th><th class='right'>PREZZO</th>")
            .append("<th class='right'>IVA</th><th class='right'>IMPORTO</th></tr></thead><tbody>")
        f.righe.forEach { r ->
            sb.append("<tr><td>").append(esc(r.descrizione))
            if (r.naturaIva.isNotBlank()) {
                sb.append("<div class='muted'>Natura ").append(esc(r.naturaIva)).append("</div>")
            }
            sb.append("</td><td class='right'>").append(esc(r.quantita.toPlainString()))
                .append("</td><td class='right'>").append(esc(money(r.prezzoUnitario)))
                .append("</td><td class='right'>").append(esc(r.aliquotaIva.toPlainString())).append("%")
                .append("</td><td class='right'>").append(esc(money(r.imponibile))).append("</td></tr>")
        }
        sb.append("</tbody></table>")

        val imponibile = f.righe.fold(BigDecimal.ZERO) { a, r -> a.add(r.imponibile) }
        val iva = f.righe.fold(BigDecimal.ZERO) { a, r -> a.add(r.iva) }
        val totale = if (f.totale.signum() != 0) f.totale else imponibile.add(iva)
        sb.append("<table class='totals' style='margin-top:12px;width:45%;margin-left:auto'>")
            .append("<tr><td>Imponibile</td><td class='right'>").append(esc(money(imponibile))).append("</td></tr>")
            .append("<tr><td>IVA</td><td class='right'>").append(esc(money(iva))).append("</td></tr>")
            .append("<tr class='total'><td>TOTALE</td><td class='right'>").append(esc(money(totale))).append("</td></tr>")
            .append("</table>")

        if (f.pagamento.isNotBlank()) {
            sb.append("<p><strong>Pagamento:</strong> ").append(esc(f.pagamento)).append("</p>")
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun row(sb: StringBuilder, label: String, value: String) {
        if (value.isBlank()) return
        sb.append("<tr><td style='width:140px;font-weight:bold'>").append(esc(label))
            .append("</td><td>").append(esc(value)).append("</td></tr>")
    }

    private fun formatDate(iso: String): String =
        runCatching { LocalDate.parse(iso).format(DATE) }.getOrElse { iso }

    private fun money(value: BigDecimal): String =
        "€ " + value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',')

    private fun esc(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
