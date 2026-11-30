package pe.odontosync.model;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CalendarFreeTest {
    private final LocalDate date=LocalDate.of(2026,12,1);
    private AgendaAvailability.Range range(String a,String b){return new AgendaAvailability.Range(LocalTime.parse(a),LocalTime.parse(b));}
    @Test void excludesBusyAndBlockedAndMergesFreeIntervals(){
        var slots=AgendaAvailability.slots(15,List.of(range("08:00","11:00")),List.of(range("09:00","09:30")),List.of(range("10:00","10:30")),List.of());
        assertEquals(List.of(new CalendarFree(date,LocalTime.parse("08:00"),LocalTime.parse("09:00")),new CalendarFree(date,LocalTime.parse("09:30"),LocalTime.parse("10:00")),new CalendarFree(date,LocalTime.parse("10:30"),LocalTime.parse("11:00"))),CalendarFree.merge(date,slots,date.atStartOfDay()));
    }
    @Test void allDayBlockRemovesFreeIntervals(){
        var slots=AgendaAvailability.slots(15,List.of(range("08:00","11:00")),List.of(new AgendaAvailability.Range(null,null)),List.of(),List.of());
        assertTrue(CalendarFree.merge(date,slots,date.atStartOfDay()).isEmpty());
    }
    @Test void doesNotLabelPastTimeFree(){
        var slots=AgendaAvailability.slots(15,List.of(range("08:00","10:00")),List.of(),List.of(),List.of());
        assertEquals(List.of(new CalendarFree(date,LocalTime.parse("09:15"),LocalTime.parse("10:00"))),CalendarFree.merge(date,slots,date.atTime(9,1)));
        assertTrue(CalendarFree.merge(date,slots,date.plusDays(1).atStartOfDay()).isEmpty());
    }
    @Test void neverBridgesSplitWorkDays(){
        var slots=AgendaAvailability.slots(15,List.of(range("08:00","09:00"),range("10:00","11:00")),List.of(),List.of(),List.of());
        assertEquals(2,CalendarFree.merge(date,slots,date.atStartOfDay()).size());
    }
}
