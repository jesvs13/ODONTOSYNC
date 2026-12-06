package pe.odontosync.service;

import org.junit.jupiter.api.Test;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.model.SaasSnapshot.Clinic;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class SaasClinicRegistrationTest {
    private final User owner = new User(1, 1, "Prueba", "Plataforma", Role.SUPERADMIN);

    @Test void invalidAddressRejectedBeforeDatabaseAccess() {
        for (String address : new String[]{"x".repeat(256), "Calle\nPrueba"}) {
            var error = assertThrows(IllegalArgumentException.class, () -> new SaasService().createClinic(
                owner, "Clínica Prueba", "", "", "", address, "Ana", "Pérez", "", "ana@example.com", "12345678"));
            assertEquals("Completa los campos con valores válidos.", error.getMessage());
        }
    }

    @Test void existingAddressMayRemainNull() {
        var existing = new Clinic(2, "Clínica Prueba", null, null, true, LocalDate.of(2026,12,6), 1, 1, null);
        assertNull(existing.address());
        var newClinic = new Clinic(3, "Clínica Prueba", null, null, true, LocalDate.of(2026,12,6), 1, 1, "Av. Ejemplo 100");
        assertEquals("Av. Ejemplo 100", newClinic.address());
    }
}
