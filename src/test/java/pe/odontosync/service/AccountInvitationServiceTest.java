package pe.odontosync.service;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.time.Duration;

class AccountInvitationServiceTest {
    @Test void permiteUrlLocalExactaYHttps() {
        assertEquals("http://localhost:8080/odontosync",AccountInvitationService.publicBase("http://localhost:8080/odontosync/"));
        assertEquals("https://app.example.com",AccountInvitationService.publicBase("https://app.example.com/"));
    }
    @Test void rechazaHttpExternoYUrlsConCredencialesOConsulta() {
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase("http://localhost.example.com"));
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase("http://example.com"));
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase("https://user@example.com"));
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase("https://example.com?next=x"));
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase("https://example.com#token"));
        assertThrows(IllegalArgumentException.class,()->AccountInvitationService.publicBase(null));
    }
    @Test void vigenciaYHashDeToken() {
        assertEquals(Duration.ofHours(24),AccountInvitationService.VALIDITY);
        var gen=new SecurePasswordResetTokenGenerator();
        String first=gen.generate(),second=gen.generate();
        assertEquals(43,first.length());
        assertNotEquals(first,second);
        assertNotEquals(first,PasswordResetService.tokenHash(first));
        assertEquals(64,PasswordResetService.tokenHash(first).length());
    }
}
