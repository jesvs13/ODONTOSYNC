package pe.odontosync.mail;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.odontosync.model.PasswordResetAccount;
import static org.junit.jupiter.api.Assertions.*;

class EmailPremiumTest {
    private static final String LINK = "https://example.invalid/odontosync/restablecer-password?token=FICTICIO&x=1";
    private static final PasswordResetAccount WORKER = new PasswordResetAccount(2, 1, "test@example.invalid", "Ana <img>", "Clínica & Dental", 0, "ODONTOLOGO");
    private static final PasswordResetAccount ADMIN = new PasswordResetAccount(3, 1, "admin@example.invalid", "Ana", "Clínica & Dental", 0, "ADMINISTRADOR");

    @Test void otpHasCopyableCodeAndActualValidity() {
        var mail = EmailPremium.otp("Ana <img>", "Clínica & Dental", "012345", Duration.ofMinutes(5));
        assertTrue(mail.html().contains(">012345</p>"));
        assertTrue(mail.plain().contains("012345"));
        assertTrue(mail.html().contains("5 minutos"));
        assertTrue(mail.html().contains("Ana &lt;img&gt;"));
        assertTrue(mail.html().contains("Clínica &amp; Dental"));
        assertTrue(EmailPremium.otp("Ana", "Clínica", "012345", Duration.ofMinutes(1)).html().contains("1 minuto."));
    }

    @Test void allFiveScenariosAreDistinctAndRetainTextFallback() {
        var otp = EmailPremium.otp("Ana", "Clínica", "012345", Duration.ofMinutes(5));
        var welcome = EmailPremium.access(ADMIN, "ana.admin", LINK, EmailPremium.AccessPurpose.CLINIC_WELCOME);
        var created = EmailPremium.access(WORKER, "ana.odontologa", LINK, EmailPremium.AccessPurpose.USER_CREATED);
        var reset = EmailPremium.access(WORKER, "ana.odontologa", LINK, EmailPremium.AccessPurpose.ADMIN_RESET);
        var recovery = EmailPremium.recovery(WORKER, LINK);
        var subjects = new HashSet<String>();
        for (var mail : List.of(otp, welcome, created, reset, recovery)) {
            assertTrue(subjects.add(mail.subject()));
            assertFalse(mail.plain().isBlank());
            assertTrue(mail.html().contains("Equipo OdontoSync"));
            String payload = BrevoMailer.payload("sender@example.invalid", "recipient@example.invalid", mail.subject(), mail.plain(), mail.html());
            assertTrue(payload.contains("\"textContent\":"));
            assertTrue(payload.contains("\"htmlContent\":"));
        }
        assertTrue(welcome.html().contains("Administrador"));
        assertTrue(created.html().contains("Odontólogo"));
        assertTrue(created.html().contains("ana.odontologa"));
        assertTrue(reset.html().contains("Restablece tu acceso"));
        assertFalse(reset.html().contains("BIENVENIDA A ODONTOSYNC"));
        for (var mail : List.of(welcome, created, reset, recovery)) {
            assertTrue(mail.plain().contains(LINK));
            assertTrue(mail.html().contains("href=\"" + LINK.replace("&", "&amp;") + "\""));
            assertTrue(mail.html().contains("un solo uso"));
        }
        for (var mail : List.of(welcome, created, reset)) assertTrue(mail.html().contains("24 horas"));
        assertTrue(recovery.html().contains("15 minutos"));
    }

    @Test void legacyAccountWithoutRoleStillRendersAndUserDataIsEscaped() {
        var old = new PasswordResetAccount(1, 1, "x@example.invalid", "Ana", "Clínica", 9);
        assertEquals(9, old.credentialVersion());
        assertNull(old.role());
        var mail = EmailPremium.access(old, "<usuario>", LINK, EmailPremium.AccessPurpose.USER_CREATED);
        assertFalse(mail.html().contains("Perfil asignado"));
        assertTrue(mail.html().contains("&lt;usuario&gt;"));
        assertFalse(mail.html().contains("<usuario>"));
    }

    @Test void logoUsesOnlyPublicHttpsBaseWithoutTokensOrUserInfo() {
        assertEquals("https://example.invalid/odontosync/brand/logo-email.png", EmailPremium.logoUrl("https://example.invalid/odontosync/"));
        assertEquals("", EmailPremium.logoUrl(null));
        assertEquals("", EmailPremium.logoUrl("http://localhost:8080"));
        assertEquals("", EmailPremium.logoUrl("https://example.invalid/?token=FICTICIO"));
        assertEquals("", EmailPremium.logoUrl("https://user@example.invalid"));
    }
}
