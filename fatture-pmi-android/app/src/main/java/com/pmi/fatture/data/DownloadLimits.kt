package com.pmi.fatture.data

import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream

object DownloadLimits {
    const val MAX_PDF_BYTES: Long = 15L * 1024L * 1024L
}

/** Legge il body limitando la dimensione (protezione OOM su PDF/XML). */
fun ResponseBody.readBytesCapped(maxBytes: Long = DownloadLimits.MAX_PDF_BYTES): ByteArray {
    val declared = contentLength()
    if (declared > maxBytes) {
        close()
        throw IllegalStateException(
            "File troppo grande (massimo ${maxBytes / (1024 * 1024)} MB)."
        )
    }
    byteStream().use { input ->
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException(
                    "File troppo grande (massimo ${maxBytes / (1024 * 1024)} MB)."
                )
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }
}
