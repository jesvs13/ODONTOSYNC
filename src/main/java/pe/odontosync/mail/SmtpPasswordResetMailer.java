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
import pe.odontosync.Html;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import pe.odontosync.model.PasswordResetAccount;
import pe.odontosync.service.PasswordResetDeliveryException;
import pe.odontosync.service.PasswordResetMailer;

/** Entrega enlaces de recuperacion por SMTP. Admite SMTP local sin autenticacion. */
public final class SmtpPasswordResetMailer implements PasswordResetMailer {
    @Override
    public void sendResetLink(PasswordResetAccount account, String resetLink)
        throws PasswordResetDeliveryException {
        send(account, "Restablece tu contraseña de OdontoSync", body(account, resetLink), null);
    }

    public void sendActivationLink(PasswordResetAccount account, String username, String link) throws PasswordResetDeliveryException {
        String clinic = safeName(account.clinicName());
        String first = safeName(account.firstName());
        String subject = "Acceso a " + clinic + " — OdontoSync";
        String plain = "Hola " + first + ",\n\nBienvenido/a a " + clinic + ".\nTu usuario: " + username + "\nEstablece tu contraseña: " + link + "\n\nEl enlace vence en 24 horas y es de un solo uso. Luego inicia sesión y valida el código OTP. No compartas este enlace.\nOdontoSync";
        String html = "<div style=\"font-family:Arial,sans-serif;color:#123b4c;max-width:560px;margin:auto\"><div style=\"background:#123b4c;color:white;padding:24px\"><strong>OdontoSync</strong><h2>" + Html.escape(clinic) + "</h2></div><div style=\"padding:24px\"><h2>¡Te damos la bienvenida, " + Html.escape(first) + "!</h2><p>Tu cuenta ya está registrada.</p><p><strong>Nombre de usuario:</strong> " + Html.escape(username) + "</p><p>Establece tu contraseña personal para comenzar.</p><p><a style=\"background:#087f87;color:white;padding:12px 20px;text-decoration:none;border-radius:6px\" href=\"" + Html.escape(link) + "\">Establecer contraseña</a></p><p>El enlace es de un solo uso y vence en 24 horas. Después, inicia sesión y verifica el código OTP enviado a este correo.</p><p>No compartas el enlace. Si no esperabas este mensaje, contacta con tu clínica.</p></div></div>";
        send(account,subject,plain,html);
    }

    private void send(PasswordResetAccount account, String subject, String plain, String html) throws PasswordResetDeliveryException {
        if (pe.odontosync.demo.DemoConfig.enabled()) {
            try { pe.odontosync.demo.DemoRuntime.recordMail("Correo de acceso o recuperación simulado"); return; }
            catch (java.sql.SQLException ex) { throw new PasswordResetDeliveryException("Demo no disponible",ex); }
        }
        try {
            if (BrevoMailer.selected()) {
                BrevoMailer.send(account.email(), subject, plain, html);
                return;
            }
        } catch (java.io.IOException | IllegalArgumentException ex) {
            throw new PasswordResetDeliveryException("No se pudo entregar el correo por Brevo.", ex);
        }
        String host = required("ODONTOSYNC_SMTP_HOST");
        int port = intEnv("ODONTOSYNC_SMTP_PORT", 1025);
        boolean auth = booleanEnv("ODONTOSYNC_SMTP_AUTH", false);
        boolean startTls = booleanEnv("ODONTOSYNC_SMTP_STARTTLS", false);
        String user = optional("ODONTOSYNC_SMTP_USER", "");
        String password = optional("ODONTOSYNC_SMTP_PASSWORD", "");
        String from = optional("ODONTOSYNC_SMTP_FROM", "no-reply@odontosync.test");

        if (auth && (user.isBlank() || password.isBlank())) {
            throw new PasswordResetDeliveryException(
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
                    return new PasswordAuthentication(user, password);
                }
            })
            : Session.getInstance(props);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from, "OdontoSync", StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(account.email()));
            message.setSubject(subject, StandardCharsets.UTF_8.name());
            if (html == null) message.setText(plain, StandardCharsets.UTF_8.name());
            else {
                MimeMultipart alternative = new MimeMultipart("alternative");
                MimeBodyPart text = new MimeBodyPart(); text.setText(plain, "UTF-8"); alternative.addBodyPart(text);
                MimeBodyPart rich = new MimeBodyPart(); rich.setContent(html, "text/html; charset=UTF-8"); alternative.addBodyPart(rich);
                message.setContent(alternative);
            }
            Transport.send(message);
        } catch (MessagingException | java.io.UnsupportedEncodingException ex) {
            throw new PasswordResetDeliveryException(
                "No se pudo entregar el correo de recuperacion.", ex
            );
        }
    }

    private String body(PasswordResetAccount account, String resetLink) {
        return "Hola " + safeName(account.firstName()) + ",\n\n"
            + "Se solicito restablecer la contrasena de tu cuenta de OdontoSync"
            + " en " + safeName(account.clinicName()) + ".\n\n"
            + "Abre este enlace dentro de los proximos 15 minutos:\n"
            + resetLink + "\n\n"
            + "El enlace solo puede utilizarse una vez.\n"
            + "Si no solicitaste este cambio, ignora este mensaje.\n\n"
            + "OdontoSync";
    }

    private String safeName(String value) {
        if (value == null || value.isBlank()) return "usuario";
        return value.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    private String required(String name) throws PasswordResetDeliveryException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new PasswordResetDeliveryException("Falta configurar " + name + ".");
        }
        return value.trim();
    }

    private String optional(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private int intEnv(String name, int fallback) throws PasswordResetDeliveryException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 1 || parsed > 65535) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException ex) {
            throw new PasswordResetDeliveryException(name + " no contiene un puerto valido.");
        }
    }

    private boolean booleanEnv(String name, boolean fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : Boolean.parseBoolean(value.trim());
    }
}
