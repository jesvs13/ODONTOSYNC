package pe.odontosync.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record AgendaBlock(long id, long dentistId, String dentist, LocalDate date,
                          LocalTime start, LocalTime end, String reason, String status) {
    public boolean allDay() { return start == null; }
}
