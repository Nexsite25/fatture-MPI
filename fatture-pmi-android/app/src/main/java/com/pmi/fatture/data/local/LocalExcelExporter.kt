package com.pmi.fatture.data.local

import com.pmi.fatture.data.model.DocumentoCommerciale
import com.pmi.fatture.data.model.Fattura
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writer XLSX minimale (Office Open XML) senza Apache POI,
 * sufficiente per esportare elenchi documenti.
 */
object LocalExcelExporter {

    fun fatture(items: List<Fattura>): ByteArray {
        val rows = mutableListOf(
            listOf("Numero", "Data", "Cliente", "Stato", "Imponibile", "IVA", "Totale")
        )
        items.forEach { f ->
            rows += listOf(
                f.numeroFormattato,
                f.data,
                f.clienteDenominazione,
                f.stato,
                f.imponibile.toPlainString(),
                f.iva.toPlainString(),
                f.totale.toPlainString()
            )
        }
        return workbook("Fatture", rows)
    }

    fun commerciali(items: List<DocumentoCommerciale>): ByteArray {
        val rows = mutableListOf(
            listOf("Categoria", "Tipo", "Numero", "Data", "Controparte", "Oggetto", "Totale")
        )
        items.forEach { d ->
            val progressivo = if (d.numero < 10) "%02d".format(d.numero) else "%03d".format(d.numero)
            rows += listOf(
                d.categoria,
                d.tipo,
                "${d.serie}$progressivo/${d.anno}",
                d.data,
                d.controparte,
                d.oggetto,
                d.totale.toPlainString()
            )
        }
        return workbook("Documenti", rows)
    }

    private fun workbook(sheetName: String, rows: List<List<String>>): ByteArray {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                append("""<row r="${rIdx + 1}">""")
                cols.forEachIndexed { cIdx, value ->
                    val ref = cellRef(cIdx, rIdx + 1)
                    val escaped = value
                        .replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("\"", "&quot;")
                    append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }
        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets><sheet name="$sheetName" sheetId="1" r:id="rId1"/></sheets>
            </workbook>
        """.trimIndent()
        val rels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()
        val wbRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            </Relationships>
        """.trimIndent()
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            </Types>
        """.trimIndent()

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(path: String, text: String) {
                val bytes = text.toByteArray(StandardCharsets.UTF_8)
                val entry = ZipEntry(path)
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.compressedSize = bytes.size.toLong()
                val crc = CRC32(); crc.update(bytes); entry.crc = crc.value
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", workbookXml)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
        return out.toByteArray()
    }

    private fun cellRef(col: Int, row: Int): String {
        var c = col
        val sb = StringBuilder()
        do {
            sb.insert(0, ('A'.code + c % 26).toChar())
            c = c / 26 - 1
        } while (c >= 0)
        return sb.toString() + row
    }
}
