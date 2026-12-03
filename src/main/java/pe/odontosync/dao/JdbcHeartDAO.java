package pe.odontosync.dao;
import java.sql.*;
import java.time.*;
import java.util.*;
import pe.odontosync.User;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.HeartSnapshot;
import pe.odontosync.model.HeartSnapshot.*;
import pe.odontosync.security.SaasAccess;
import pe.odontosync.service.HeartTelemetry;

/** Only aggregate reads for the platform owner. No clinical tables or survey comments. */
public final class JdbcHeartDAO {
    private static final String ACT="ux_actividad_diaria a JOIN saas_clientes c ON c.id_clinica=a.id_clinica AND a.fecha>=c.incorporada";
    private static final String FIRST="SELECT a.id_clinica,a.id_usuario,MIN(a.fecha) first_day FROM "+ACT+" WHERE a.fecha<=? GROUP BY a.id_clinica,a.id_usuario";
    @FunctionalInterface private interface MapRow<T>{T map(ResultSet r)throws SQLException;}
    private static <T> List<T> query(Connection c,String sql,MapRow<T> mapper,Object... args)throws SQLException{
        try(PreparedStatement p=c.prepareStatement(sql)){p.setQueryTimeout(10);for(int i=0;i<args.length;i++)p.setObject(i+1,args[i] instanceof LocalDate d?java.sql.Date.valueOf(d):args[i]);
            try(ResultSet r=p.executeQuery()){List<T> out=new ArrayList<>();while(r.next())out.add(mapper.map(r));return List.copyOf(out);}}
    }
    private static long count(Connection c,String sql,Object... args)throws SQLException{return query(c,sql,r->r.getLong(1),args).get(0);}
    private static long active(Connection c,LocalDate from,LocalDate to)throws SQLException{return count(c,"SELECT COUNT(DISTINCT a.id_clinica,a.id_usuario) FROM "+ACT+" WHERE a.fecha BETWEEN ? AND ?",from,to);}
    private static Retention retention(Connection c,LocalDate from,LocalDate to,int days)throws SQLException{
        // Exact-day return, only first-observed cohorts with a full follow-up window.
        String sql="SELECT COUNT(*),COALESCE(SUM(EXISTS(SELECT 1 FROM ux_actividad_diaria x WHERE x.id_clinica=f.id_clinica AND x.id_usuario=f.id_usuario AND x.fecha=DATE_ADD(f.first_day,INTERVAL "+days+" DAY))),0) FROM ("+FIRST+") f WHERE f.first_day BETWEEN ? AND ?";
        return query(c,sql,r->new Retention(r.getLong(1),r.getLong(2)),to,from,to.minusDays(days)).get(0);
    }
    public HeartSnapshot load(User owner,LocalDate from,LocalDate to)throws SQLException{
        if(!SaasAccess.allowed(owner))throw new SecurityException("Acceso restringido.");
        new JdbcSaasDAO().verifyOwner(owner);
        try(Connection c=DatabaseConnection.getConnection()){
            c.setReadOnly(true);c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);c.setAutoCommit(false);
            long dau=active(c,to,to),wau=active(c,to.minusDays(6),to),mau=active(c,to.minusDays(29),to),active=active(c,from,to);
            long newUsers=count(c,"SELECT COUNT(*) FROM ("+FIRST+") f WHERE first_day BETWEEN ? AND ?",to,from,to);
            long clinics=count(c,"SELECT COUNT(DISTINCT a.id_clinica) FROM "+ACT+" WHERE a.fecha BETWEEN ? AND ?",from,to);
            var rawDays=query(c,"SELECT a.fecha,COUNT(DISTINCT a.id_clinica,a.id_usuario) FROM "+ACT+" WHERE a.fecha BETWEEN ? AND ? GROUP BY a.fecha ORDER BY a.fecha",r->new Point(r.getString(1),r.getLong(2)),from,to);
            Map<String,Long> daily=new HashMap<>();for(Point p:rawDays)daily.put(p.label(),p.count());List<Point> days=new ArrayList<>();for(LocalDate d=from;!d.isAfter(to);d=d.plusDays(1))days.add(new Point(d.toString(),daily.getOrDefault(d.toString(),0L)));
            var modules=query(c,"SELECT modulo,COUNT(*),SUM(first_day>=?) FROM (SELECT a.id_clinica,a.id_usuario,a.modulo,MIN(a.fecha) first_day,MAX(a.fecha) last_day FROM "+ACT+" WHERE a.fecha<=? AND a.modulo<>'inicio' GROUP BY a.id_clinica,a.id_usuario,a.modulo) m WHERE last_day>=? GROUP BY modulo ORDER BY 2 DESC,1",r->new HeartSnapshot.Module(r.getString(1),r.getLong(2),r.getLong(3)),from,to,from);
            var roles=query(c,"SELECT a.rol,COUNT(DISTINCT a.id_clinica,a.id_usuario) FROM "+ACT+" WHERE a.fecha BETWEEN ? AND ? GROUP BY a.rol ORDER BY 2 DESC,1",r->new Point(r.getString(1),r.getLong(2)),from,to);
            var perClinic=query(c,"SELECT cl.nombre,COUNT(DISTINCT a.id_usuario),COUNT(DISTINCT CASE WHEN f.first_day BETWEEN ? AND ? THEN a.id_usuario END) FROM "+ACT+" JOIN clinicas cl ON cl.id_clinica=a.id_clinica JOIN ("+FIRST+") f ON f.id_clinica=a.id_clinica AND f.id_usuario=a.id_usuario WHERE a.fecha BETWEEN ? AND ? GROUP BY cl.id_clinica,cl.nombre ORDER BY 2 DESC,1",r->new Clinic(r.getString(1),r.getLong(2),r.getLong(3)),from,to,to,from,to);
            long cutoff=Math.min(System.currentTimeMillis(),to.plusDays(1).atStartOfDay(HeartTelemetry.ZONE).toInstant().toEpochMilli()-1);
            // Historical results are evaluated as of the selected end date.
            var rawTasks=query(c,"""
                SELECT tarea, SUM(estado_medido='EXITO'),SUM(estado_medido='ERROR'),SUM(estado_medido='ABANDONO'),SUM(estado_medido='PENDIENTE'),
                  SUM(estado_medido='EXITO' AND inicio_ms IS NOT NULL AND fin_ms>=inicio_ms),
                  AVG(CASE WHEN estado_medido='EXITO' AND inicio_ms IS NOT NULL AND fin_ms>=inicio_ms THEN (fin_ms-inicio_ms)/1000.0 END)
                FROM (SELECT a.*,CASE WHEN fin_ms IS NOT NULL AND fin_ms<=? THEN resultado
                 WHEN inicio_ms IS NOT NULL AND inicio_ms<=? THEN 'ABANDONO' ELSE 'PENDIENTE' END estado_medido
                FROM ux_intentos a JOIN saas_clientes c ON c.id_clinica=a.id_clinica AND a.fecha>=c.incorporada
                WHERE a.fecha BETWEEN ? AND ?) t GROUP BY tarea
                """,r->new Task(r.getString(1),r.getLong(2),r.getLong(3),r.getLong(4),r.getLong(5),r.getLong(6),r.getDouble(7)),cutoff,cutoff-1_800_000,from,to);
            Map<String,Task> byName=new HashMap<>();for(Task t:rawTasks)byName.put(t.name(),t);
            List<Task> tasks=HeartTelemetry.TASKS.stream().map(n->byName.getOrDefault(n,new Task(n,0,0,0,0,0,0))).toList();
            HeartSnapshot result=new HeartSnapshot(dau,wau,mau,active,newUsers,clinics,retention(c,from,to,7),retention(c,from,to,30),List.copyOf(days),modules,roles,perClinic,tasks);c.commit();return result;
        }
    }
}
