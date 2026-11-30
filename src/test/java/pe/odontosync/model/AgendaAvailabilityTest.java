package pe.odontosync.model;

import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AgendaAvailabilityTest {
    private AgendaAvailability.Range r(String a,String b) {
        return new AgendaAvailability.Range(LocalTime.parse(a),LocalTime.parse(b));
    }
    @Test void respetaDuracionYLimites() {
        var slots=AgendaAvailability.slots(30,List.of(r("09:00","10:00")),List.of(),List.of(),List.of());
        assertEquals(3,slots.size());
        assertEquals(LocalTime.parse("09:30"),slots.get(0).end());
        assertEquals(LocalTime.parse("10:00"),slots.get(2).end());
    }
    @Test void marcaCrucesDeOdontologoYPaciente() {
        var slots=AgendaAvailability.slots(30,List.of(r("09:00","11:00")),List.of(),List.of(r("09:30","10:00")),List.of(r("10:00","10:30")));
        assertEquals("DISPONIBLE",slots.get(0).status());
        assertEquals("OCUPADO",slots.get(1).status());
        assertEquals("OCUPADO",slots.get(2).status());
        assertEquals("PACIENTE_OCUPADO",slots.get(4).status());
        assertEquals("DISPONIBLE",slots.get(6).status());
    }
    @Test void bloqueoCompletoDeJornada() {
        var slots=AgendaAvailability.slots(30,List.of(r("09:00","10:00")),List.of(new AgendaAvailability.Range(null,null)),List.of(),List.of());
        assertTrue(slots.stream().allMatch(s->s.status().equals("BLOQUEADO")));
    }
    @Test void bloqueoParcialYTurnosSeparados() {
        var slots=AgendaAvailability.slots(45,List.of(r("09:00","10:00"),r("14:00","15:00")),List.of(r("09:30","10:00")),List.of(),List.of());
        assertEquals(4,slots.size());assertEquals("BLOQUEADO",slots.get(0).status());
        assertEquals("DISPONIBLE",slots.get(2).status());
    }
    @Test void validaDuracion() {
        assertThrows(IllegalArgumentException.class,()->AgendaAvailability.slots(14,List.of(),List.of(),List.of(),List.of()));
        assertThrows(IllegalArgumentException.class,()->AgendaAvailability.slots(241,List.of(),List.of(),List.of(),List.of()));
    }
}
