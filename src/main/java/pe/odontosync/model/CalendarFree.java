package pe.odontosync.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.ArrayList;

/** Une intervalos de 15 minutos contiguos que el motor de Agenda declara disponibles. */
public record CalendarFree(LocalDate date, LocalTime start, LocalTime end) {
    public static List<CalendarFree> merge(LocalDate date,List<AgendaAvailability.Slot> slots,LocalDateTime now) {
        List<CalendarFree> result=new ArrayList<>();
        LocalTime start=null,end=null;
        for(var slot:slots) {
            if(!"DISPONIBLE".equals(slot.status()) || date.atTime(slot.start()).isBefore(now)) continue;
            if(start!=null&&!end.equals(slot.start())) {result.add(new CalendarFree(date,start,end));start=null;}
            if(start==null)start=slot.start();end=slot.end();
        }
        if(start!=null)result.add(new CalendarFree(date,start,end));
        return List.copyOf(result);
    }
}
