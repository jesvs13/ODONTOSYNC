package pe.odontosync.dao;
import java.sql.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.*;

public final class JdbcPatientSurveyDAO {
    public record Appointment(long id,String patient,String time,String status) {}
    private static final String ATTENDED=" FROM citas c JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita AND e.nombre='ATENDIDA' ";
    public List<Appointment> list(long clinic,LocalDate date) throws SQLException {
        var result=new ArrayList<Appointment>();
        String sql="SELECT c.id_cita,CONCAT(p.nombres,' ',p.apellidos),c.hora_inicio,CASE WHEN s.respondida_en IS NOT NULL THEN 'Respondida' WHEN s.vence_en>CURRENT_TIMESTAMP THEN 'Enlace vigente' WHEN s.id_cita IS NOT NULL THEN 'Vencida' ELSE 'Sin invitación' END"+ATTENDED+" JOIN pacientes p ON p.id_paciente=c.id_paciente AND p.id_clinica=c.id_clinica LEFT JOIN satisfaccion_pacientes s ON s.id_cita=c.id_cita AND s.id_clinica=c.id_clinica WHERE c.id_clinica=? AND c.fecha=? ORDER BY c.hora_inicio,c.id_cita";
        try(var cn=DatabaseConnection.getConnection();var ps=cn.prepareStatement(sql)) {
            ps.setLong(1,clinic);ps.setDate(2,Date.valueOf(date));ps.setQueryTimeout(8);
            try(var rs=ps.executeQuery()){while(rs.next())result.add(new Appointment(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4)));}
        }
        return List.copyOf(result);
    }
    public String issue(long clinic,long appointment) throws SQLException {
        String token=PatientSurvey.token();
        try(var cn=DatabaseConnection.getConnection()) {
            cn.setAutoCommit(false);
            try {
                // Serialize issuance and validate tenant and attended status before writing.
                try(var ps=cn.prepareStatement("SELECT c.id_cita"+ATTENDED+" WHERE c.id_clinica=? AND c.id_cita=? FOR UPDATE OF c")) {
                    ps.setLong(1,clinic);ps.setLong(2,appointment);ps.setQueryTimeout(8);
                    try(var rs=ps.executeQuery()){if(!rs.next())throw new IllegalArgumentException("La cita no está disponible para una encuesta.");}
                }
                boolean exists=false;
                try(var ps=cn.prepareStatement("SELECT respondida_en FROM satisfaccion_pacientes WHERE id_cita=? AND id_clinica=? FOR UPDATE")) {
                    ps.setLong(1,appointment);ps.setLong(2,clinic);ps.setQueryTimeout(8);
                    try(var rs=ps.executeQuery()){if(rs.next()){exists=true;if(rs.getTimestamp(1)!=null)throw new IllegalArgumentException("Esta encuesta ya fue respondida.");}}
                }
                String sql=exists?"UPDATE satisfaccion_pacientes SET token_hash=?,vence_en=DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 7 DAY) WHERE id_cita=? AND id_clinica=? AND respondida_en IS NULL":"INSERT INTO satisfaccion_pacientes(token_hash,vence_en,id_cita,id_clinica) VALUES (?,DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 7 DAY),?,?)";
                try(var ps=cn.prepareStatement(sql)){ps.setString(1,PatientSurvey.hash(token));ps.setLong(2,appointment);ps.setLong(3,clinic);ps.setQueryTimeout(8);if(ps.executeUpdate()!=1)throw new SQLException("No se pudo generar la invitación.");}
                cn.commit();return token;
            } catch(SQLException|RuntimeException ex){cn.rollback();throw ex;}
        }
    }
    public boolean respond(String token,PatientSurvey.Rating r) throws SQLException {
        String sql="UPDATE satisfaccion_pacientes s JOIN citas c ON c.id_cita=s.id_cita AND c.id_clinica=s.id_clinica JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita SET s.atencion=?,s.espera=?,s.trato=?,s.organizacion=?,s.satisfaccion=?,s.recomendacion=?,s.respondida_en=CURRENT_TIMESTAMP WHERE s.token_hash=? AND s.respondida_en IS NULL AND s.vence_en>CURRENT_TIMESTAMP AND e.nombre='ATENDIDA'";
        try(var cn=DatabaseConnection.getConnection();var ps=cn.prepareStatement(sql)) {
            ps.setInt(1,r.attention());ps.setInt(2,r.waitTime());ps.setInt(3,r.courtesy());ps.setInt(4,r.organization());ps.setInt(5,r.satisfaction());ps.setInt(6,r.recommendation());ps.setString(7,PatientSurvey.hash(token));ps.setQueryTimeout(8);return ps.executeUpdate()==1;
        }
    }
    public ClinicalDashboardDetails load(long clinic,LocalDate from,LocalDate to) throws SQLException {
        var metrics=new ArrayList<ClinicalDashboardDetails.Metric>();var series=new ArrayList<ClinicalDashboardDetails.Series>();
        String where=" FROM satisfaccion_pacientes WHERE id_clinica=? AND invitada_en>=? AND invitada_en<? ";
        try(var cn=DatabaseConnection.getConnection()) {
            cn.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);cn.setReadOnly(true);cn.setAutoCommit(false);
            try(var ps=range(cn,"SELECT COUNT(*),COUNT(respondida_en),COALESCE(SUM(satisfaccion>=4),0),COALESCE(SUM(recomendacion>=9),0),COALESCE(SUM(recomendacion<=6),0),COALESCE(SUM(atencion),0),COALESCE(SUM(espera),0),COALESCE(SUM(trato),0),COALESCE(SUM(organizacion),0),COALESCE(SUM(satisfaccion),0)"+where,clinic,from,to);var rs=ps.executeQuery()) {
                rs.next();long invited=rs.getLong(1),answered=rs.getLong(2);
                add(metrics,"Invitaciones generadas",invited,"Una por cita atendida");add(metrics,"Encuestas respondidas",answered,"Invitaciones del período");
                add(metrics,"Tasa de respuesta (%)",UxSnapshot.percent(answered,invited),"Respondidas / invitaciones generadas");add(metrics,"Satisfacción del paciente (%)",UxSnapshot.percent(rs.getLong(3),answered),"Valoraciones de 4 o 5 sobre respuestas");
                add(metrics,"NPS de la clínica",UxSnapshot.percent(rs.getLong(4)-rs.getLong(5),answered),"Promotores menos detractores, en puntos");
                add(metrics,"Valoración general (1–5)",PatientSurvey.average(rs.getLong(10),answered),"Promedio de satisfacción general");
                if(answered>0){String[] names={"Atención","Espera","Trato","Organización","Experiencia general"};var data=new ArrayList<DashboardCategory>();for(int i=0;i<5;i++)data.add(new DashboardCategory(names[i],PatientSurvey.average(rs.getLong(i+6),answered)));series.add(new ClinicalDashboardDetails.Series("Valoración por aspecto (1–5)","horizontal","Puntuación",data));}
            }
            try(var ps=range(cn,"SELECT DATE(invitada_en),COUNT(respondida_en),SUM(satisfaccion>=4)"+where+" AND respondida_en IS NOT NULL GROUP BY DATE(invitada_en) ORDER BY DATE(invitada_en)",clinic,from,to);var rs=ps.executeQuery()){
                var data=new ArrayList<DashboardCategory>();while(rs.next())data.add(new DashboardCategory(rs.getDate(1).toString(),UxSnapshot.percent(rs.getLong(3),rs.getLong(2))));series.add(new ClinicalDashboardDetails.Series("CSAT de pacientes (%)","line","%",data));
            }
            try(var ps=range(cn,"SELECT satisfaccion,COUNT(*)"+where+" AND respondida_en IS NOT NULL GROUP BY satisfaccion ORDER BY satisfaccion",clinic,from,to);var rs=ps.executeQuery()){
                var data=new ArrayList<DashboardCategory>();while(rs.next())data.add(new DashboardCategory(rs.getInt(1)+" de 5",BigDecimal.valueOf(rs.getLong(2))));series.add(new ClinicalDashboardDetails.Series("Respuestas de pacientes","donut","Respuestas",data));
            }
            cn.commit();
        }
        return new ClinicalDashboardDetails(metrics,series,List.of());
    }
    private static PreparedStatement range(Connection cn,String sql,long clinic,LocalDate from,LocalDate to)throws SQLException{var ps=cn.prepareStatement(sql);try{ps.setLong(1,clinic);ps.setDate(2,Date.valueOf(from));ps.setDate(3,Date.valueOf(to.plusDays(1)));ps.setQueryTimeout(8);return ps;}catch(SQLException ex){ps.close();throw ex;}}
    private static void add(List<ClinicalDashboardDetails.Metric> list,String name,Object value,String note){list.add(new ClinicalDashboardDetails.Metric(name,value==null?"Sin datos":value,note));}
}
