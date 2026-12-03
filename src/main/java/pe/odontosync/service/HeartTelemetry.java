package pe.odontosync.service;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.security.AppLog;

/** Minimal, best-effort telemetry; never records request values or patient identifiers. */
public final class HeartTelemetry {
    private HeartTelemetry() {}
    private static final String OUTCOME = HeartTelemetry.class.getName()+".outcome";
    private static final AtomicLong retryAfter = new AtomicLong();
    public static final ZoneId ZONE=ZoneId.of("America/Lima");
    public static final List<String> TASKS=List.of("paciente","cita","atencion","pago","usuario");
    public static boolean enabled(){return !pe.odontosync.demo.DemoConfig.enabled() && !"false".equalsIgnoreCase(System.getenv("ODONTOSYNC_HEART_ENABLED"));}
    public static boolean clinical(User u){return u!=null&&u.role()!=null&&u.role()!=Role.SUPERADMIN&&!u.mustChangePassword();}
    public static boolean allowed(User u,String task){
        if(!clinical(u)||task==null)return false;
        return switch(task){
            case "paciente","cita","pago" -> u.role()==Role.ADMINISTRADOR||u.role()==Role.RECEPCIONISTA;
            case "atencion" -> u.role()==Role.ODONTOLOGO;
            case "usuario" -> u.role()==Role.ADMINISTRADOR;
            default -> false;
        };
    }
    public static String module(User u,String path){
        if(!clinical(u)||path==null)return null;
        if("/panel".equals(path))return "inicio";
        if("/atencion".equals(path))return u.role()==Role.ODONTOLOGO?"atencion":null;
        if("/modulo/ux-feedback".equals(path))return "ux-feedback";
        if("/modulo/encuestas-pacientes".equals(path))return u.role()!=Role.ODONTOLOGO?"encuestas-pacientes":null;
        String m=path.startsWith("/modulo/")?path.substring(8):path.startsWith("/")?path.substring(1):"";
        return u.role().allows(m)?m:null;
    }
    public static String task(String path,String action){
        if(path==null)return null;
        return switch(path){
            case "/pacientes" -> "crear".equals(action)?"paciente":null;
            case "/agenda" -> "crear".equals(action)?"cita":"crear_paciente".equals(action)?"paciente":null;
            case "/atencion" -> !"receta".equals(action)?"atencion":null;
            case "/modulo/pagos" -> "registrar".equals(action)?"pago":null;
            case "/usuarios" -> "crear".equals(action)?"usuario":null;
            default -> null;
        };
    }
    public static void outcome(HttpServletRequest req,boolean ok){if(!Boolean.TRUE.equals(req.getAttribute(OUTCOME)))req.setAttribute(OUTCOME,ok);}
    private static String token(String raw){
        if(raw==null||!raw.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))return null;
        return raw.toLowerCase(Locale.ROOT);
    }
    private static boolean run(String sql,Object... args){
        if(!enabled()||System.currentTimeMillis()<retryAfter.get())return false;
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setQueryTimeout(2);for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);p.executeUpdate();return true;
        }catch(SQLException|RuntimeException|LinkageError ex){
            if(retryAfter.getAndSet(System.currentTimeMillis()+60_000)<System.currentTimeMillis())AppLog.warn("Telemetría HEART no disponible; reintento en 60 segundos.");
            return false;
        }
    }
    public static void activity(HttpServletRequest req,User u,String path){
        String m=module(u,path);if(m==null||!enabled())return;
        LocalDate date=LocalDate.now(ZONE);String key="heart:"+date+":"+m;
        var session=req.getSession(false);if(session==null||Boolean.TRUE.equals(session.getAttribute(key)))return;
        if(run("""
            INSERT INTO ux_actividad_diaria(id_clinica,id_usuario,fecha,modulo,rol)
            SELECT id_clinica,?,?,?,? FROM saas_clientes WHERE id_clinica=? AND incorporada<=?
            ON DUPLICATE KEY UPDATE rol=ux_actividad_diaria.rol
            """,u.id(),java.sql.Date.valueOf(date),m,u.role().name(),u.clinicId(),java.sql.Date.valueOf(date))) {
            // Keep session metadata bounded: remove keys from earlier days.
            for(String name:Collections.list(session.getAttributeNames()))if(name.startsWith("heart:")&&!name.startsWith("heart:"+date+":"))session.removeAttribute(name);
            session.setAttribute(key,true);
        }
    }
    public static boolean start(User u,String task,String raw){
        String id=token(raw);if(id==null||!allowed(u,task))return false;
        long now=System.currentTimeMillis();java.sql.Date d=java.sql.Date.valueOf(LocalDate.now(ZONE));
        return run("""
            INSERT INTO ux_intentos(id_clinica,id_usuario,intento,tarea,fecha,inicio_ms,resultado)
            SELECT id_clinica,?,?,?,?,?,'PENDIENTE' FROM saas_clientes WHERE id_clinica=? AND incorporada<=?
            ON DUPLICATE KEY UPDATE intento=ux_intentos.intento
            """,u.id(),id,task,d,now,u.clinicId(),d);
    }
    public static void finish(HttpServletRequest req,User u,String path){
        if(!(req.getAttribute(OUTCOME) instanceof Boolean ok))return;
        String task=task(path,req.getParameter("accion"));if(!allowed(u,task))return;
        String id=token(req.getParameter("heart_attempt"));if(id==null)id=UUID.randomUUID().toString();
        long now=System.currentTimeMillis();java.sql.Date d=java.sql.Date.valueOf(LocalDate.now(ZONE));
        // First terminal outcome wins; a late start cannot overwrite a completed attempt.
        run("""
            INSERT INTO ux_intentos(id_clinica,id_usuario,intento,tarea,fecha,fin_ms,resultado)
            SELECT id_clinica,?,?,?,?,?,? FROM saas_clientes WHERE id_clinica=? AND incorporada<=?
            ON DUPLICATE KEY UPDATE
              fin_ms=IF(ux_intentos.tarea=VALUES(tarea) AND ux_intentos.resultado='PENDIENTE',VALUES(fin_ms),ux_intentos.fin_ms),
              resultado=IF(ux_intentos.tarea=VALUES(tarea) AND ux_intentos.resultado='PENDIENTE',VALUES(resultado),ux_intentos.resultado)
            """,u.id(),id,task,d,now,ok?"EXITO":"ERROR",u.clinicId(),d);
    }
}
