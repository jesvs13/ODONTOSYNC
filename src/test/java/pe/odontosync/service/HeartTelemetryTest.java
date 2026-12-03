package pe.odontosync.service;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import pe.odontosync.*;

class HeartTelemetryTest {
    private User user(Role role){return new User(1,2,"Test","Clínica",role,false);}
    @Test void excludesPlatformAndPendingPassword(){assertFalse(HeartTelemetry.clinical(user(Role.SUPERADMIN)));assertFalse(HeartTelemetry.clinical(new User(1,2,"Test","Clínica",Role.ADMINISTRADOR,true)));}
    @Test void taskPermissions(){assertTrue(HeartTelemetry.allowed(user(Role.RECEPCIONISTA),"cita"));assertFalse(HeartTelemetry.allowed(user(Role.RECEPCIONISTA),"usuario"));assertTrue(HeartTelemetry.allowed(user(Role.ODONTOLOGO),"atencion"));assertFalse(HeartTelemetry.allowed(user(Role.ODONTOLOGO),"pago"));}
    @Test void pathAllowlist(){assertEquals("cita",HeartTelemetry.task("/agenda","crear"));assertEquals("paciente",HeartTelemetry.task("/agenda","crear_paciente"));assertNull(HeartTelemetry.task("/agenda","estado"));assertNull(HeartTelemetry.task("/atencion","receta"));assertNull(HeartTelemetry.module(user(Role.RECEPCIONISTA),"/modulo/saas"));}
}
