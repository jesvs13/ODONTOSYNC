package pe.odontosync.security;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AccountIdentityTest {
    @Test void aliasSeConvierteEnUsuarioEstable() {
        assertEquals("mlopez",AccountIdentity.username("MLopez@odontosync.pe"));
        assertEquals("carlos.odontologo",AccountIdentity.username("carlos.odontologo@odontosync.pe"));
        assertTrue(AccountIdentity.validUsername("carlos.odontologo"));
        assertFalse(AccountIdentity.validUsername("mlopez@odontosync.pe"));
        assertFalse(AccountIdentity.validUsername("nombre usuario"));
    }
    @Test void validaCorreoIndependienteDelUsuario() {
        assertEquals("maria+otp@example.com",AccountIdentity.contact(" Maria+OTP@example.com "));
        assertEquals("carlos@example.org",AccountIdentity.contact("carlos@example.org"));
        assertThrows(IllegalArgumentException.class,()->AccountIdentity.contact("sin-correo"));
        assertThrows(IllegalArgumentException.class,()->AccountIdentity.contact("a..b@example.com"));
        assertThrows(IllegalArgumentException.class,()->AccountIdentity.contact("a@example.com\nBcc: x@example.com"));
    }
    @Test void aliasHistoricoSoloPermitidoEnMailpitLocalExplicito() {
        assertFalse(AccountIdentity.localMailpit(Map.of()));
        assertFalse(AccountIdentity.localMailpit(Map.of("ODONTOSYNC_SMTP_HOST","localhost")));
        assertTrue(AccountIdentity.localMailpit(Map.of("ODONTOSYNC_LEGACY_MAILPIT","true","ODONTOSYNC_SMTP_HOST","localhost","ODONTOSYNC_SMTP_PORT","1025")));
        assertFalse(AccountIdentity.localMailpit(Map.of("ODONTOSYNC_LEGACY_MAILPIT","true","ODONTOSYNC_SMTP_HOST","smtp.example.com")));
        assertFalse(AccountIdentity.localMailpit(Map.of("ODONTOSYNC_LEGACY_MAILPIT","true","ODONTOSYNC_SMTP_HOST","localhost","ODONTOSYNC_PUBLIC_URL","https://app.example.com")));
        assertFalse(AccountIdentity.localMailpit(Map.of("ODONTOSYNC_LEGACY_MAILPIT","true","ODONTOSYNC_SMTP_HOST","localhost","ODONTOSYNC_SMTP_AUTH","true")));
    }
}
