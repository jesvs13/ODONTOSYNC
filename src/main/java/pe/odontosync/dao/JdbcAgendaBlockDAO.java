package pe.odontosync.dao;

import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.AgendaBlock;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Bloqueos excepcionales; nunca modifica el horario recurrente ni cancela citas. */
public final class JdbcAgendaBlockDAO {
    public List<AgendaBlock> list(long clinicId, Long userId, Long dentistId, LocalDate from, LocalDate to) throws SQLException {
        String sql = """
            SELECT b.*, CONCAT(o.nombres,' ',o.apellidos) nombre
            FROM bloqueos_agenda b JOIN odontologos o ON o.id_odontologo=b.id_odontologo
            WHERE o.id_clinica=? AND b.fecha BETWEEN ? AND ?
            """ + (userId == null ? "" : " AND o.id_usuario=?")
                + (dentistId == null ? "" : " AND o.id_odontologo=?") + " ORDER BY b.fecha,b.hora_inicio,b.id_bloqueo";
        List<AgendaBlock> result = new ArrayList<>();
        try (Connection cn=DatabaseConnection.getConnection(); PreparedStatement ps=cn.prepareStatement(sql)) {
            ps.setLong(1,clinicId); ps.setDate(2,Date.valueOf(from)); ps.setDate(3,Date.valueOf(to));
            int i=4; if(userId!=null) ps.setLong(i++,userId); if(dentistId!=null) ps.setLong(i,dentistId);
            try(ResultSet rs=ps.executeQuery()) { while(rs.next()) {
                Time start=rs.getTime("hora_inicio"), end=rs.getTime("hora_fin");
                result.add(new AgendaBlock(rs.getLong("id_bloqueo"),rs.getLong("id_odontologo"),rs.getString("nombre"),rs.getDate("fecha").toLocalDate(),start==null?null:start.toLocalTime(),end==null?null:end.toLocalTime(),rs.getString("motivo"),rs.getString("estado")));
            }}
        }
        return result;
    }

    public long create(long clinicId,long dentistId,LocalDate date,LocalTime start,LocalTime end,String reason) throws SQLException {
        try(Connection cn=DatabaseConnection.getConnection()) {
            // Mismo bloqueo de clínica utilizado por las altas/reprogramaciones de Agenda.
            JdbcEspecialidadDAO.lockCatalog(cn,clinicId);
            try(PreparedStatement ps=cn.prepareStatement("SELECT 1 FROM odontologos WHERE id_clinica=? AND id_odontologo=? AND estado='ACTIVO'")) {
                ps.setLong(1,clinicId); ps.setLong(2,dentistId);
                try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new IllegalArgumentException("Odontólogo activo no encontrado en tu clínica.");}
            }
            String period=start==null?"":" AND (b.hora_inicio IS NULL OR (b.hora_inicio<? AND b.hora_fin>?))";
            try(PreparedStatement ps=cn.prepareStatement("SELECT 1 FROM bloqueos_agenda b WHERE b.id_odontologo=? AND b.fecha=? AND b.estado='ACTIVO'"+period+" LIMIT 1")) {
                ps.setLong(1,dentistId);ps.setDate(2,Date.valueOf(date));if(start!=null){ps.setTime(3,Time.valueOf(end));ps.setTime(4,Time.valueOf(start));}
                try(ResultSet rs=ps.executeQuery()){if(rs.next())throw new IllegalArgumentException("Ya existe un bloqueo activo que coincide con ese intervalo.");}
            }
            String conflict=start==null?"":" AND c.hora_inicio<? AND c.hora_fin>?";
            try(PreparedStatement ps=cn.prepareStatement("SELECT 1 FROM citas c JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita WHERE c.id_clinica=? AND c.id_odontologo=? AND c.fecha=? AND e.nombre NOT IN ('CANCELADA','NO_ASISTIO')"+conflict+" LIMIT 1")) {
                ps.setLong(1,clinicId);ps.setLong(2,dentistId);ps.setDate(3,Date.valueOf(date));if(start!=null){ps.setTime(4,Time.valueOf(end));ps.setTime(5,Time.valueOf(start));}
                try(ResultSet rs=ps.executeQuery()){if(rs.next())throw new IllegalArgumentException("Existen citas en ese intervalo. Reprograma o cancela las citas pendientes antes de bloquearlo.");}
            }
            try(PreparedStatement ps=cn.prepareStatement("INSERT INTO bloqueos_agenda(id_odontologo,fecha,hora_inicio,hora_fin,motivo) VALUES (?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1,dentistId);ps.setDate(2,Date.valueOf(date));
                if(start==null){ps.setNull(3,Types.TIME);ps.setNull(4,Types.TIME);}else{ps.setTime(3,Time.valueOf(start));ps.setTime(4,Time.valueOf(end));}
                ps.setString(5,reason);if(ps.executeUpdate()!=1)throw new SQLException("No se registró el bloqueo.");
                try(ResultSet rs=ps.getGeneratedKeys()){if(!rs.next())throw new SQLException("No se obtuvo el identificador del bloqueo.");return rs.getLong(1);}
            }
        }
    }
    public void cancel(long clinicId,long id) throws SQLException {
        try(Connection cn=DatabaseConnection.getConnection()) {
            JdbcEspecialidadDAO.lockCatalog(cn,clinicId);
            try(PreparedStatement ps=cn.prepareStatement("UPDATE bloqueos_agenda b JOIN odontologos o ON o.id_odontologo=b.id_odontologo SET b.estado='CANCELADO' WHERE o.id_clinica=? AND b.id_bloqueo=? AND b.estado='ACTIVO'")) {
                ps.setLong(1,clinicId);ps.setLong(2,id);if(ps.executeUpdate()!=1)throw new IllegalArgumentException("Bloqueo activo no encontrado en tu clínica.");
            }
        }
    }
}
