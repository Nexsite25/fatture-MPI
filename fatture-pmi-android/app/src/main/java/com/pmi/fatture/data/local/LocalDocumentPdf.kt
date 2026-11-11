package com.pmi.fatture.data.local

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.pmi.fatture.data.model.DocumentoCommerciale
import com.pmi.fatture.data.model.DocumentoTrasporto
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.data.model.RigaDocumentoTrasporto
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** Generatore PDF locale minimale (A4) per modalità offline. */
object LocalDocumentPdf {
    private val eur = NumberFormat.getCurrencyInstance(Locale.ITALY)
    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun fattura(f: Fattura, azienda: String = "Fatturazione PMI"): ByteArray =
        render(
            titolo = "FATTURA ${f.numeroFormattato}",
            sottotitolo = "Data ${f.data} · ${f.clienteDenominazione}",
            azienda = azienda,
            note = f.note,
            righe = f.righe.map {
                listOf(
                    it.descrizione,
                    it.quantita.toPlainString(),
                    eur.format(it.prezzoUnitario),
                    eur.format(it.imponibile)
                )
            },
            totali = listOf(
                "Imponibile" to eur.format(f.imponibile),
                "IVA" to eur.format(f.iva),
                "Totale" to eur.format(f.totale)
            )
        )

    fun commerciale(d: DocumentoCommerciale, azienda: String = "Fatturazione PMI"): ByteArray =
        render(
            titolo = run {
                val progressivo = if (d.numero < 10) "%02d".format(d.numero) else "%03d".format(d.numero)
                "${d.categoria} ${d.serie}$progressivo/${d.anno}"
            },
            sottotitolo = "Data ${d.data} · ${d.controparte}",
            azienda = azienda,
            note = d.oggetto + if (d.note.isBlank()) "" else "\n${d.note}",
            righe = d.righe.map {
                listOf(
                    it.descrizione,
                    it.quantita.toPlainString(),
                    eur.format(it.prezzoUnitario),
                    eur.format(it.imponibileRiga)
                )
            },
            totali = listOf("Totale" to eur.format(d.totale))
        )

    fun ddt(d: DocumentoTrasporto, azienda: String = "Fatturazione PMI"): ByteArray {
        val progressivo = if (d.numero < 10) "%02d".format(d.numero) else "%03d".format(d.numero)
        return render(
            titolo = "DDT ${d.anno}-$progressivo",
            sottotitolo = "Data ${d.data} · ${d.controparte}",
            azienda = azienda,
            note = listOf(d.causale, d.destinazioneMerce, d.note).filter { it.isNotBlank() }.joinToString("\n"),
            righe = d.righe.map {
                listOf(
                    it.descrizione,
                    it.quantita.toPlainString(),
                    eur.format(it.prezzoUnitario),
                    eur.format(it.imponibile())
                )
            },
            totali = emptyList()
        )
    }

    private fun RigaDocumentoTrasporto.imponibile(): BigDecimal {
        val base = quantita.multiply(prezzoUnitario)
        val sconto = base.multiply(scontoPercentuale).divide(BigDecimal("100"), 4, RoundingMode.HALF_UP)
        return base.subtract(sconto).setScale(2, RoundingMode.HALF_UP)
    }

    private fun render(
        titolo: String,
        sottotitolo: String,
        azienda: String,
        note: String,
        righe: List<List<String>>,
        totali: List<Pair<String, String>>
    ): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 10f }
        var y = 48f
        canvas.drawText(azienda, 40f, y, titlePaint); y += 22f
        canvas.drawText(titolo, 40f, y, titlePaint); y += 18f
        canvas.drawText(sottotitolo, 40f, y, body); y += 20f
        if (note.isNotBlank()) {
            note.lineSequence().forEach {
                canvas.drawText(it.take(90), 40f, y, body); y += 14f
            }
            y += 8f
        }
        canvas.drawText("Descrizione", 40f, y, body)
        canvas.drawText("Q.tà", 300f, y, body)
        canvas.drawText("Prezzo", 360f, y, body)
        canvas.drawText("Importo", 460f, y, body)
        y += 14f
        righe.forEach { row ->
            if (y > PAGE_H - 80) return@forEach
            canvas.drawText(row.getOrElse(0) { "" }.take(40), 40f, y, body)
            canvas.drawText(row.getOrElse(1) { "" }, 300f, y, body)
            canvas.drawText(row.getOrElse(2) { "" }, 360f, y, body)
            canvas.drawText(row.getOrElse(3) { "" }, 460f, y, body)
            y += 13f
        }
        y += 16f
        totali.forEach { (label, value) ->
            canvas.drawText("$label: $value", 360f, y, body); y += 14f
        }
        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }
}
