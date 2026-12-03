package pe.odontosync.dao;

import java.sql.*;
import java.time.*;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.demo.DemoConfig;
import pe.odontosync.security.SubscriptionPolicy;
import pe.odontosync.security.SubscriptionPolicy.*;

/** Uses the same customer row lock as subscription changes; all quota increases serialize. */
public final class SubscriptionDAO {
    private SubscriptionDAO() {}
    public static LocalDate today(){return LocalDate.now(ZoneId.of("America/Lima"));}
    public static Status load(long clinic)throws SQLException {
        if(DemoConfig.enabled())return SubscriptionPolicy.LEGACY;
        try(Connection c=DatabaseConnection.getConnection()){return status(c,clinic,false);}
    }
    private static boolean customer(Connection c,long clinic,boolean lock)throws SQLException{
        try(var p=c.prepareStatement("SELECT id_clinica FROM saas_clientes WHERE id_clinica=?"+(lock?" FOR UPDATE":""))){p.setLong(1,clinic);try(var r=p.executeQuery()){return r.next();}}
    }
    private static Status status(Connection c,long clinic,boolean lock)throws SQLException{
        if(!customer(c,clinic,lock))return "true".equalsIgnoreCase(System.getenv("ODONTOSYNC_REQUIRE_SUBSCRIPTION"))?new Status(State.NO_CONTRACT,"Sin contrato",null,null):SubscriptionPolicy.LEGACY;
        LocalDate now=today();
        // Prefer a currently active term over older canceled/expired terms; future terms do not activate early.
        try(var p=c.prepareStatement("""
            SELECT p.nombre,s.fin,s.cancelada,s.limite_administradores,s.limite_recepcionistas,s.limite_odontologos,s.prestaciones,s.precio
            FROM saas_suscripciones s JOIN saas_planes p ON p.id=s.id_plan
            WHERE s.id_clinica=? AND s.inicio<=?
            ORDER BY (s.fin>? AND (s.cancelada IS NULL OR s.cancelada>?)) DESC,s.inicio DESC,s.id DESC LIMIT 1
            """+(lock?" FOR UPDATE OF s":""))){p.setLong(1,clinic);for(int i=2;i<=4;i++)p.setObject(i,now);try(var r=p.executeQuery()){
                if(!r.next())return new Status(State.NO_CONTRACT,"Sin contrato",null,null);
                LocalDate end=r.getDate(2).toLocalDate();Date cancelled=r.getDate(3);
                return new Status(SubscriptionPolicy.state(now,end,cancelled==null?null:cancelled.toLocalDate()),r.getString(1),end,new Rights(r.getInt(4),r.getInt(5),r.getInt(6),r.getInt(7)),r.getBigDecimal(8));
            }}
    }
    private static final String USERS="""
        SELECT u.id_usuario,r.nombre,u.estado,o.estado FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol
        LEFT JOIN odontologos o ON o.id_usuario=u.id_usuario AND o.id_clinica=u.id_clinica
        WHERE u.id_clinica=? AND r.nombre=?
        """;
    private static boolean counted(String role,String account,String professional){return "ACTIVO".equals(account)||("ODONTOLOGO".equals(role)&&"ACTIVO".equals(professional));}
    public static int used(Connection c,long clinic,String role)throws SQLException{
        try(var p=c.prepareStatement(USERS)){p.setLong(1,clinic);p.setString(2,role);try(var r=p.executeQuery()){int n=0;while(r.next())if(counted(role,r.getString(3),r.getString(4)))n++;return n;}}
    }
    public static int[] usage(long clinic)throws SQLException{try(var c=DatabaseConnection.getConnection()){return new int[]{used(c,clinic,"ADMINISTRADOR"),used(c,clinic,"RECEPCIONISTA"),used(c,clinic,"ODONTOLOGO")};}}
    /** Advisory snapshot for the creation form; enforce() remains authoritative. */
    public static int[][] creationCapacity(long clinic,Status s)throws SQLException {
        if(DemoConfig.enabled()||s==null||s.state()==State.LEGACY||s.rights()==null||!s.writable())return null;
        try(var c=DatabaseConnection.getConnection()){
            int[] used={used(c,clinic,"ADMINISTRADOR"),used(c,clinic,"RECEPCIONISTA"),used(c,clinic,"ODONTOLOGO")};
            int[] limits={s.rights().admins(),s.rights().receptionists(),s.rights().dentists()};
            try(var p=c.prepareStatement("SELECT limite_administradores,limite_recepcionistas,limite_odontologos FROM saas_suscripciones WHERE id_clinica=? AND inicio>? AND cancelada IS NULL")){
                p.setLong(1,clinic);p.setObject(2,today());try(var r=p.executeQuery()){while(r.next())for(int i=0;i<3;i++)limits[i]=Math.min(limits[i],r.getInt(i+1));}
            }
            return new int[][]{used,limits};
        }
    }
    public static void lockForChange(Connection c,long clinic)throws SQLException{if(!DemoConfig.enabled())customer(c,clinic,true);}
    public static void enforce(Connection c,long clinic,long existingUser,String role,boolean active)throws SQLException{
        if(DemoConfig.enabled())return;
        Status s=status(c,clinic,true);
        if(!s.writable())throw new IllegalArgumentException("La suscripción no permite cambios. Contacta con OdontoSync.");
        if(!active||s.state()==State.LEGACY)return;
        int limit=s.rights().limit(role);
        // A queued renewal cannot be oversubscribed by new seats before its start.
        String col=switch(role){case "ADMINISTRADOR"->"limite_administradores";case "RECEPCIONISTA"->"limite_recepcionistas";case "ODONTOLOGO"->"limite_odontologos";default->throw new IllegalArgumentException("Perfil no válido.");};
        try(var p=c.prepareStatement("SELECT "+col+" FROM saas_suscripciones WHERE id_clinica=? AND inicio>? AND cancelada IS NULL FOR UPDATE")){p.setLong(1,clinic);p.setObject(2,today());try(var r=p.executeQuery()){while(r.next())limit=Math.min(limit,r.getInt(1));}}
        int n=0;boolean already=false;
        // Current locking read, avoiding a stale REPEATABLE READ snapshot. Lock only usuarios, not roles/outer join.
        try(var p=c.prepareStatement(USERS+" FOR UPDATE OF u")){p.setLong(1,clinic);p.setString(2,role);try(var r=p.executeQuery()){while(r.next())if(counted(role,r.getString(3),r.getString(4))){n++;if(r.getLong(1)==existingUser)already=true;}}}
        if(!already&&n>=limit){
            String label=switch(role){case "ADMINISTRADOR"->"administradores";case "RECEPCIONISTA"->"recepcionistas";default->"odontólogos";};
            throw new IllegalArgumentException("Cupo de "+label+" alcanzado ("+n+" de "+limit+"). Libera un cupo o solicita una ampliación.");
        }
        SubscriptionPolicy.checkIncrease(n,limit,already);
    }
}
