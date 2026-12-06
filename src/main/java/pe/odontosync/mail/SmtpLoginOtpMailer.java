package pe.odontosync.mail;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;
import pe.odontosync.User;
import pe.odontosync.service.LoginOtpDeliveryException;
import pe.odontosync.service.LoginOtpMailer;

/** Entrega el segundo factor de inicio de sesión usando el SMTP ya configurado. */
public final class SmtpLoginOtpMailer implements LoginOtpMailer {
    @Override
    public void sendCode(User userAccount, String email, String code, Duration validity)
        throws LoginOtpDeliveryException {
        if (pe.odontosync.demo.DemoConfig.enabled()) {
            try { pe.odontosync.demo.DemoRuntime.recordMail("Código de seguridad simulado"); return; }
            catch (java.sql.SQLException ex) { throw new LoginOtpDeliveryException("Demo no disponible",ex); }
        }
        EmailPremium.Content content = EmailPremium.otp(userAccount.name(), userAccount.clinicName(), code, validity);
        try {
            if (BrevoMailer.selected()) {
                BrevoMailer.send(email, content.subject(), content.plain(), content.html());
                return;
            }
        } catch (java.io.IOException | IllegalArgumentException ex) {
            throw new LoginOtpDeliveryException("No se pudo entregar el correo por Brevo.", ex);
        }
        String host = required("ODONTOSYNC_SMTP_HOST");
        int port = intEnv("ODONTOSYNC_SMTP_PORT", 1025);
        boolean auth = booleanEnv("ODONTOSYNC_SMTP_AUTH", false);
        boolean startTls = booleanEnv("ODONTOSYNC_SMTP_STARTTLS", false);
        String smtpUser = optional("ODONTOSYNC_SMTP_USER", "");
        String password = optional("ODONTOSYNC_SMTP_PASSWORD", "");
        String from = optional("ODONTOSYNC_SMTP_FROM", "no-reply@odontosync.test");

        if (auth && (smtpUser.isBlank() || password.isBlank())) {
            throw new LoginOtpDeliveryException(
                "SMTP requiere ODONTOSYNC_SMTP_USER y ODONTOSYNC_SMTP_PASSWORD."
            );
        }

        Properties props = new Properties();
        props.setProperty("mail.smtp.host", host);
        props.setProperty("mail.smtp.port", Integer.toString(port));
        props.setProperty("mail.smtp.auth", Boolean.toString(auth));
        props.setProperty("mail.smtp.starttls.enable", Boolean.toString(startTls));
        props.setProperty("mail.smtp.starttls.required", Boolean.toString(startTls));
        props.setProperty("mail.smtp.connectiontimeout", "8000");
        props.setProperty("mail.smtp.timeout", "8000");
        props.setProperty("mail.smtp.writetimeout", "8000");

        Session session = auth
            ? Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(smtpUser, password);
                }
            })
            : Session.getInstance(props);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(
                new InternetAddress(from, "OdontoSync", StandardCharsets.UTF_8.name())
            );
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(email));
            message.setSubject(
                content.subject(),
                StandardCharsets.UTF_8.name()
            );
            MimeMultipart alternative = new MimeMultipart("alternative");
            MimeBodyPart text = new MimeBodyPart(); text.setText(content.plain(), "UTF-8"); alternative.addBodyPart(text);
            MimeBodyPart rich = new MimeBodyPart(); rich.setContent(content.html(), "text/html; charset=UTF-8"); alternative.addBodyPart(rich);
            message.setContent(alternative);
            Transport.send(message);
        } catch (MessagingException | java.io.UnsupportedEncodingException ex) {
            throw new LoginOtpDeliveryException(
                "No se pudo entregar el código de seguridad.", ex
            );
        }
    }

    private String required(String name) throws LoginOtpDeliveryException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new LoginOtpDeliveryException("Configura " + name + ".");
        }
        return value.trim();
    }

    private String optional(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private int intEnv(String name, int fallback) throws LoginOtpDeliveryException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 1 || parsed > 65535) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException ex) {
            throw new LoginOtpDeliveryException(name + " no contiene un puerto válido.");
        }
    }

    private boolean booleanEnv(String name, boolean fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank()
            ? fallback
            : Boolean.parseBoolean(value.trim());
    }
}
