package pe.odontosync.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.DateTimeException;
import java.sql.SQLException;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcAgendaBlockDAO;

public final class AgendaBlockService {
    private final JdbcAgendaBlockDAO dao;
    public AgendaBlockService(JdbcAgendaBlockDAO dao) { this.dao=dao; }
    public record BlockData(LocalDate date, LocalTime start, LocalTime end, String reason) {}
    public static BlockData validate(String dateValue,boolean allDay,String startValue,String endValue,String reason,LocalDate today) {
        try {
            LocalDate date=LocalDate.parse(dateValue==null?"":dateValue);
            if(date.isBefore(today))throw new IllegalArgumentException("No se pueden registrar bloqueos en fechas pasadas.");
            LocalTime start=allDay?null:LocalTime.parse(startValue==null?"":startValue),end=allDay?null:LocalTime.parse(endValue==null?"":endValue);
            if(!allDay&&!start.isBefore(end))throw new IllegalArgumentException("La hora de fin debe ser posterior al inicio.");
            String text=reason==null?"":reason.strip();
            if(text.isEmpty()||text.length()>255)throw new IllegalArgumentException("Ingresa un motivo de hasta 255 caracteres.");
            return new BlockData(date,start,end,text);
        } catch(DateTimeException ex) { throw new IllegalArgumentException("Fecha u horario de bloqueo no válido."); }
    }
    public long create(User user,long dentist,String date,boolean allDay,String start,String end,String reason) throws SQLException {
        requireAdmin(user);if(dentist<=0)throw new IllegalArgumentException("Selecciona un odontólogo.");
        var data=validate(date,allDay,start,end,reason,LocalDate.now());
        return dao.create(user.clinicId(),dentist,data.date(),data.start(),data.end(),data.reason());
    }
    public void cancel(User user,long id) throws SQLException {requireAdmin(user);dao.cancel(user.clinicId(),id);}
    private void requireAdmin(User user) {if(user==null||user.role()!=Role.ADMINISTRADOR)throw new IllegalArgumentException("Solo Administración puede gestionar bloqueos.");}
}
