package pe.odontosync.service;

import java.net.URI;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import pe.odontosync.dao.JdbcAccountInvitationDAO;
import pe.odontosync.mail.SmtpPasswordResetMailer;
import pe.odontosync.mail.BrevoMailer;
import pe.odontosync.mail.EmailPremium.AccessPurpose;
import pe.odontosync.model.PasswordResetAccount;
import pe.odontosync.security.AccountIdentity;

/** Emite un enlace para establecer una contraseña; nunca entrega la clave temporal. */
public final class AccountInvitationService {
    public static final Duration VALIDITY = Duration.ofHours(24);
    public record Delivery(boolean sent, String email, String message) { }
    @FunctionalInterface public interface Sender {
        Delivery send(long clinicId, String username, boolean business);
        // Mantiene compatibles los dobles de prueba existentes de tres argumentos.
        default Delivery sendAdministrativeReset(long clinicId, String username) {
            return send(clinicId, username, false);
        }
    }
    private final JdbcAccountInvitationDAO dao = new JdbcAccountInvitationDAO();
    private final SmtpPasswordResetMailer mailer = new SmtpPasswordResetMailer();

    public Sender sender() {
        return new Sender() {
            @Override public Delivery send(long clinicId, String username, boolean business) {
                return AccountInvitationService.this.send(clinicId, username, business);
            }
            @Override public Delivery sendAdministrativeReset(long clinicId, String username) {
                return AccountInvitationService.this.send(clinicId, username, false, AccessPurpose.ADMIN_RESET);
            }
        };
    }

    public Delivery send(long clinicId, String username, boolean business) {
        return send(clinicId, username, business, business ? AccessPurpose.CLINIC_WELCOME : AccessPurpose.USER_CREATED);
    }

    private Delivery send(long clinicId, String username, boolean business, AccessPurpose purpose) {
        if (!AccountIdentity.validUsername(username) || clinicId <= 0)
            return new Delivery(false, "", "Cuenta no disponible.");
        if (!pe.odontosync.demo.DemoConfig.enabled() && !AccountIdentity.localMailpit() && !AccountIdentity.realDelivery())
            return new Delivery(false, "", "El servicio de correo no está habilitado.");
        if (AccountIdentity.realDelivery() && !BrevoMailer.selected() && !"true".equalsIgnoreCase(System.getenv("ODONTOSYNC_SMTP_STARTTLS")))
            return new Delivery(false, "", "Configura una conexión SMTP segura antes de enviar enlaces reales.");
        String email = "";
        try {
            String base = publicBase(pe.odontosync.demo.DemoConfig.enabled() ? pe.odontosync.demo.DemoConfig.publicUrl() : System.getenv("ODONTOSYNC_PUBLIC_URL"));
            String token = new SecurePasswordResetTokenGenerator().generate();
            Instant now = Instant.now();
            Optional<PasswordResetAccount> issued = dao.issue(clinicId, username, business,
                PasswordResetService.tokenHash(token), now, now.plus(VALIDITY), !AccountIdentity.realDelivery());
            if (issued.isEmpty()) return new Delivery(false, "", "La cuenta debe estar activa, pendiente de establecer su contraseña y tener un correo personal registrado.");
            PasswordResetAccount account = issued.get();
            email = account.email();
            mailer.sendActivationLink(account, username, base + "/restablecer-password?token=" + token, purpose);
            return new Delivery(true, email, pe.odontosync.demo.DemoConfig.enabled() ? "Correo simulado en la demo; no se ha enviado a un buzón real." : "Enlace de acceso enviado al servicio de correo.");
        } catch (SQLException | PasswordResetDeliveryException | IllegalArgumentException ex) {
            // No registrar el enlace, token, contraseña ni datos SMTP.
            return new Delivery(false, email, "No se pudo enviar el enlace. Revisa la configuración del correo e inténtalo nuevamente.");
        }
    }

    static String publicBase(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("URL no configurada");
        URI uri = URI.create(raw.trim());
        String host = uri.getHost();
        boolean local = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
        if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
            || !("https".equalsIgnoreCase(uri.getScheme()) || (local && "http".equalsIgnoreCase(uri.getScheme()))))
            throw new IllegalArgumentException("URL no válida");
        return uri.toString().replaceAll("/+$", "");
    }
}
