package pe.odontosync.model;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Intervalos de disponibilidad; los extremos coincidentes no se solapan. */
public final class AgendaAvailability {
    private AgendaAvailability() {}
    public record Range(LocalTime start, LocalTime end) {
        public boolean overlaps(LocalTime from, LocalTime to) {
            return start == null || (end != null && start.isBefore(to) && end.isAfter(from));
        }
        public boolean covers(LocalTime from, LocalTime to) {
            return start != null && end != null && !start.isAfter(from) && !end.isBefore(to);
        }
    }
    public record Slot(LocalTime start, LocalTime end, String status) {}
    public static List<Slot> slots(int minutes, List<Range> schedules, List<Range> blocks,
                                   List<Range> appointments, List<Range> patientAppointments) {
        if (minutes < 15 || minutes > 240) throw new IllegalArgumentException("Duración no válida.");
        List<Slot> result = new ArrayList<>();
        for (int i = 0; i + minutes < 1440; i += 15) {
            LocalTime from = LocalTime.ofSecondOfDay(i * 60L);
            LocalTime to = LocalTime.ofSecondOfDay((i + minutes) * 60L);
            if (schedules.stream().noneMatch(r -> r.covers(from, to))) continue;
            String status = blocks.stream().anyMatch(r -> r.overlaps(from, to)) ? "BLOQUEADO"
                : appointments.stream().anyMatch(r -> r.overlaps(from, to)) ? "OCUPADO"
                : patientAppointments.stream().anyMatch(r -> r.overlaps(from, to)) ? "PACIENTE_OCUPADO" : "DISPONIBLE";
            result.add(new Slot(from, to, status));
        }
        return List.copyOf(result);
    }
}
