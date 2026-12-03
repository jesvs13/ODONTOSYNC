package pe.odontosync.mail;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrevoMailerTest {
    @Test void smtpRemainsDefault() {
        assertFalse(BrevoMailer.selected(Map.of()));
        assertTrue(BrevoMailer.selected(Map.of("ODONTOSYNC_MAIL_PROVIDER", "brevo")));
        assertThrows(IllegalArgumentException.class, () -> BrevoMailer.selected(Map.of("ODONTOSYNC_MAIL_PROVIDER", "unknown")));
    }
    @Test void requiresBothCredentials() {
        assertFalse(BrevoMailer.configured(Map.of()));
        assertFalse(BrevoMailer.configured(Map.of("ODONTOSYNC_BREVO_API_KEY", "test")));
        assertTrue(BrevoMailer.configured(Map.of("ODONTOSYNC_BREVO_API_KEY", "test", "ODONTOSYNC_BREVO_FROM", "test@example.invalid")));
    }
    @Test void escapesJsonAndPreservesAccents() {
        assertEquals("\"Código \\\"A\\\"\\n\\\\\\u0001\"", BrevoMailer.json("Código \"A\"\n\\\u0001"));
        assertEquals("\"\\ud83d\\ude00\"", BrevoMailer.json("\ud83d\ude00"));
        String payload = BrevoMailer.payload("from@example.invalid", "to@example.invalid", "Prueba", "Texto", null);
        assertTrue(payload.contains("\"textContent\":\"Texto\""));
        assertFalse(payload.contains("htmlContent"));
        assertTrue(BrevoMailer.payload("from@example.invalid", "to@example.invalid", "Prueba", "Texto", "<p>Hola</p>")
            .contains("\"htmlContent\":\"<p>Hola</p>\""));
    }
}
