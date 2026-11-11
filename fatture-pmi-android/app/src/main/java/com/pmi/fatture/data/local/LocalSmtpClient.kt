package com.pmi.fatture.data.local

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Base64
import javax.net.ssl.SSLSocketFactory

/** Client SMTP minimale per invio fattura con allegato PDF in modalità locale. */
object LocalSmtpClient {

    fun sendInvoice(
        host: String,
        port: Int,
        security: String,
        username: String,
        password: String,
        sender: String,
        recipient: String,
        subject: String,
        body: String,
        pdfBytes: ByteArray,
        pdfName: String
    ) {
        val useSsl = security.equals("SSL_TLS", ignoreCase = true)
        val useStartTls = security.equals("STARTTLS", ignoreCase = true)
        val socket: Socket = if (useSsl) {
            SSLSocketFactory.getDefault().createSocket()
        } else {
            Socket()
        }
        socket.soTimeout = 20_000
        socket.connect(InetSocketAddress(host, port), 10_000)
        var active: Socket = socket
        try {
            fun streams() = BufferedReader(InputStreamReader(active.getInputStream())) to
                BufferedWriter(OutputStreamWriter(active.getOutputStream()))
            var (reader, writer) = streams()
            fun expect(code: Int) {
                val line = reader.readLine() ?: error("SMTP chiuso inaspettatamente.")
                check(line.startsWith(code.toString())) { "SMTP: $line" }
            }
            fun send(cmd: String) {
                writer.write(cmd); writer.write("\r\n"); writer.flush()
            }
            expect(220)
            send("EHLO fatture-pmi")
            while (true) {
                val line = reader.readLine() ?: break
                if (line.length >= 4 && line[3] == ' ') break
            }
            if (useStartTls) {
                send("STARTTLS"); expect(220)
                active = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(active, host, port, true)
                val pair = streams(); reader = pair.first; writer = pair.second
                send("EHLO fatture-pmi")
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.length >= 4 && line[3] == ' ') break
                }
            }
            if (username.isNotBlank()) {
                send("AUTH LOGIN"); expect(334)
                send(Base64.getEncoder().encodeToString(username.toByteArray()))
                expect(334)
                send(Base64.getEncoder().encodeToString(password.toByteArray()))
                expect(235)
            }
            send("MAIL FROM:<$sender>"); expect(250)
            send("RCPT TO:<$recipient>"); expect(250)
            send("DATA"); expect(354)
            val boundary = "fatture_pmi_${System.currentTimeMillis()}"
            val message = buildString {
                append("From: $sender\r\n")
                append("To: $recipient\r\n")
                append("Subject: $subject\r\n")
                append("MIME-Version: 1.0\r\n")
                append("Content-Type: multipart/mixed; boundary=\"$boundary\"\r\n\r\n")
                append("--$boundary\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
                append(body); append("\r\n\r\n")
                append("--$boundary\r\n")
                append("Content-Type: application/pdf; name=\"$pdfName\"\r\n")
                append("Content-Transfer-Encoding: base64\r\n")
                append("Content-Disposition: attachment; filename=\"$pdfName\"\r\n\r\n")
                append(Base64.getMimeEncoder(76, "\r\n".toByteArray()).encodeToString(pdfBytes))
                append("\r\n--$boundary--\r\n.\r\n")
            }
            writer.write(message); writer.flush()
            expect(250)
            send("QUIT")
        } finally {
            runCatching { active.close() }
        }
    }
}
