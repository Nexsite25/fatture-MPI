package com.pmi.fatture.service;

import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.model.Fattura;
import jakarta.activation.DataHandler;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

public final class MailService {

    public enum Security {
        STARTTLS, SSL_TLS, NONE
    }

    public record SmtpConfig(String host, int port, String username, String password,
                             String sender, Security security) {
        public SmtpConfig {
            if (host == null || host.isBlank()) throw new IllegalArgumentException("Inserire il server SMTP.");
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Porta SMTP non valida.");
            if (sender == null || sender.isBlank()) throw new IllegalArgumentException("Inserire l’indirizzo mittente.");
            if (security == null) throw new IllegalArgumentException("Selezionare la sicurezza SMTP.");
            username = username == null ? "" : username.trim();
            password = password == null ? "" : password;
            if (!username.isBlank() && password.isBlank()) {
                throw new IllegalArgumentException("Inserire la password SMTP per l’utente configurato.");
            }
        }

        @Override
        public String toString() {
            return "SmtpConfig[host=" + host + ", port=" + port + ", username=" + username
                    + ", password=[REDACTED], sender=" + sender + ", security=" + security + "]";
        }
    }

    private MailService() {
    }

    public static void inviaFattura(SmtpConfig config, Fattura fattura, String destinatario)
            throws Exception {
        InternetAddress to = indirizzo(destinatario, "indirizzo email del cliente");
        InternetAddress from = indirizzo(config.sender(), "mittente");
        byte[] pdf = PdfExporter.genera(fattura);

        Session mailSession = session(config);
        MimeMessage message = new MimeMessage(mailSession);
        message.setFrom(from);
        message.setRecipient(Message.RecipientType.TO, to);
        message.setSubject("Fattura " + fattura.numeroFormattato(), StandardCharsets.UTF_8.name());
        message.setSentDate(new Date());

        MimeBodyPart body = new MimeBodyPart();
        String mittente = ImpostazioniDao.get("azienda.ragione_sociale", "Azienda");
        body.setText("Gentile " + fattura.getClienteDenominazione() + ",\n\n"
                + "in allegato inviamo la fattura " + fattura.numeroFormattato() + ".\n"
                + "Per qualsiasi informazione restiamo a disposizione.\n\n"
                + "Cordiali saluti\n" + mittente,
                StandardCharsets.UTF_8.name());

        MimeBodyPart attachment = new MimeBodyPart();
        attachment.setDataHandler(new DataHandler(
                new ByteArrayDataSource(pdf, "application/pdf")));
        attachment.setFileName(fattura.numeroFormattato() + ".pdf");

        MimeMultipart multipart = new MimeMultipart();
        multipart.addBodyPart(body);
        multipart.addBodyPart(attachment);
        message.setContent(multipart);

        try (Transport transport = mailSession.getTransport("smtp")) {
            transport.connect(config.host(), config.port(),
                    config.username().isBlank() ? null : config.username(),
                    config.username().isBlank() ? null : config.password());
            transport.sendMessage(message, message.getAllRecipients());
        }
    }

    public static void verificaConnessione(SmtpConfig config) throws Exception {
        try (Transport transport = session(config).getTransport("smtp")) {
            transport.connect(config.host(), config.port(),
                    config.username().isBlank() ? null : config.username(),
                    config.username().isBlank() ? null : config.password());
        }
    }

    private static Session session(SmtpConfig config) {
        Properties properties = new Properties();
        properties.put("mail.smtp.host", config.host());
        properties.put("mail.smtp.port", Integer.toString(config.port()));
        properties.put("mail.smtp.auth", Boolean.toString(!config.username().isBlank()));
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "15000");
        properties.put("mail.smtp.writetimeout", "15000");

        if (config.security() == Security.STARTTLS) {
            properties.put("mail.smtp.starttls.enable", "true");
            properties.put("mail.smtp.starttls.required", "true");
        } else if (config.security() == Security.SSL_TLS) {
            properties.put("mail.smtp.ssl.enable", "true");
        }

        Authenticator authenticator = config.username().isBlank() ? null : new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(config.username(), config.password());
            }
        };
        return Session.getInstance(properties, authenticator);
    }

    private static InternetAddress indirizzo(String value, String description) throws Exception {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Manca " + description + ".");
        }
        InternetAddress address = new InternetAddress(value.trim(), true);
        address.validate();
        return address;
    }
}
