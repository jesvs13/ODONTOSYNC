package pe.odontosync.demo;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import pe.odontosync.User;
import pe.odontosync.Role;
import pe.odontosync.security.CsrfTokens;
import pe.odontosync.config.PerformanceLog;
import static pe.odontosync.config.PerformanceLog.Stage.DEMO_PREPARE;

/** Single-replica, bounded pool; a visitor owns one private schema for the whole session. */
@WebListener
public final class DemoRuntime implements ServletContextListener {
    private static final String KEY=DemoRuntime.class.getName()+".lease";
    private static final long IDLE=20*60_000L, LIFE=45*60_000L;
    private static final boolean PREWARM=DemoConfig.prewarm(System.getenv());
    private static volatile boolean stopping;
    private static final ThreadLocal<Slot> BOUND=new ThreadLocal<>();
    private static final List<Slot> SLOTS=new ArrayList<>();
    static { if(DemoConfig.enabled()) for(int i=1;i<=DemoConfig.slots(System.getenv());i++) SLOTS.add(new Slot("odemo_slot0"+i)); }
    private static volatile DemoConfig.Settings settings;
    private static volatile Connection guard;
    private ScheduledExecutorService cleaner;
    private static class Slot {
        final String name; volatile String owner; volatile long created,touched,preparedAt;
        final ArrayDeque<String> mail=new ArrayDeque<>();
        Slot(String name){this.name=name;}
    }
    @FunctionalInterface public interface Next { void run() throws IOException,ServletException; }
    private static Connection raw() throws SQLException {
        var s=settings; if(s==null)throw new SQLException("Demo no inicializada");
        return DriverManager.getConnection(s.url(),s.user(),s.password());
    }
    private static synchronized boolean ready(){
        try{
            if(guard==null||guard.isClosed()||!guard.isValid(2))return false;
            try(Statement st=guard.createStatement();ResultSet r=st.executeQuery("SELECT IS_USED_LOCK('odontosync-demo-v1')=CONNECTION_ID()")){return r.next()&&r.getBoolean(1);}
        }catch(SQLException e){return false;}
    }
    private static Connection schema(String name) throws SQLException {
        if(!DemoConfig.slotName(name))throw new SQLException("Esquema no permitido");
        Connection c=raw();try{c.setCatalog(name);return c;}catch(SQLException e){c.close();throw e;}
    }
    public static Connection connection() throws SQLException {
        Slot s=BOUND.get(); if(s==null||s.owner==null||!ready())throw new SQLException("No hay sesión demo activa");
        return schema(s.name);
    }
    private static void drop(Slot slot) throws SQLException {
        if(!DemoConfig.slotName(slot.name)||!ready())throw new SQLException("Demo no disponible");
        try(Connection c=raw(); Statement st=c.createStatement()){st.execute("DROP DATABASE IF EXISTS `"+slot.name+"`");}
    }
    private static void build(Slot slot) throws SQLException {
        drop(slot);
        try(Connection c=raw(); Statement st=c.createStatement()){st.execute("CREATE DATABASE `"+slot.name+"` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");}
        try(InputStream in=DemoRuntime.class.getResourceAsStream("/demo/schema.sql")){
            if(in==null)throw new IOException("Esquema demo ausente");
            String sql=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            try(Connection c=schema(slot.name);Statement st=c.createStatement()){
                st.setQueryTimeout(20);
                for(String part:sql.split("(?m)^-- DEMO_STATEMENT --$"))if(!part.isBlank())st.execute(part.trim());
            }
        }catch(IOException e){throw new SQLException("Esquema demo no disponible",e);}
    }
    /** Called only during startup or while holding the free slot's monitor. */
    private static void prepare(Slot s) throws SQLException {
        s.preparedAt=0;
        long date=System.currentTimeMillis();
        long stage=PerformanceLog.start();
        try {
            build(s);
            s.preparedAt=date; // Published only after every schema statement succeeded.
        } finally { PerformanceLog.end(DEMO_PREPARE,stage); }
    }
    private static boolean prepared(Slot s,long now){return DemoConfig.preparedToday(s.preparedAt,now);}
    @Override public void contextInitialized(ServletContextEvent e){
        if(!DemoConfig.enabled())return;
        stopping=false;
        try{
            settings=DemoConfig.settings(System.getenv());Class.forName("com.mysql.cj.jdbc.Driver");
            guard=raw();try(Statement st=guard.createStatement();ResultSet r=st.executeQuery("SELECT GET_LOCK('odontosync-demo-v1',0)")){
                if(!r.next()||r.getInt(1)!=1)throw new SQLException("Solo una instancia demo por servidor");
            }
            // Fixed names only; cleans remnants of an interrupted prior demo process.
            for(Slot s:SLOTS){if(PREWARM)prepare(s);else drop(s);}
            cleaner=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"odontosync-demo-cleaner");t.setDaemon(true);return t;});
            if(PREWARM)cleaner.scheduleWithFixedDelay(()->sweepPrepared(e.getServletContext()),1,3,TimeUnit.SECONDS);
            else cleaner.scheduleWithFixedDelay(DemoRuntime::sweep,1,1,TimeUnit.MINUTES);
        }catch(Exception ex){closeGuard();throw new IllegalStateException("No se pudo iniciar la demo aislada",ex);}
    }
    @Override public void contextDestroyed(ServletContextEvent e){
        stopping=true;
        if(cleaner!=null)cleaner.shutdownNow();
        if(DemoConfig.enabled()&&ready())for(Slot s:SLOTS)synchronized(s){release(s);}
        closeGuard();
    }
    private static void closeGuard(){try{if(guard!=null)guard.close();}catch(SQLException ignored){}finally{guard=null;settings=null;}}
    private static boolean expired(Slot s,long now){return now-s.created>=LIFE||now-s.touched>=IDLE;}
    private static void release(Slot s){s.preparedAt=0;s.owner=null;s.mail.clear();try{drop(s);}catch(SQLException ignored){/* rebuild always drops before reuse */}}
    private static void sweep(){for(Slot s:SLOTS)synchronized(s){if(s.owner!=null&&expired(s,System.currentTimeMillis()))release(s);}}
    private static void sweepPrepared(ServletContext context){
        for(Slot s:SLOTS){
            if(stopping)return;
            long now=System.currentTimeMillis();
            // Avoid blocking on slots with ongoing, unexpired visitors or a ready schema.
            if(s.owner!=null ? !expired(s,now) : prepared(s,now))continue;
            synchronized(s){
                if(stopping)return;
                now=System.currentTimeMillis();
                if(s.owner!=null&&expired(s,now))release(s);
                if(s.owner==null&&!prepared(s,now)){
                    try{prepare(s);}
                    catch(SQLException|RuntimeException ex){
                        s.preparedAt=0;
                        try{drop(s);}catch(SQLException ignored){}
                        context.log("No se pudo preparar un espacio demo; se reintentará.",ex);
                    }
                }
            }
        }
    }
    private static Slot find(HttpSession session){
        if(session==null)return null;Object key=session.getAttribute(KEY);if(!(key instanceof String))return null;
        for(Slot s:SLOTS)if(key.equals(s.owner))return s;return null;
    }
    public static boolean active(HttpSession session){return find(session)!=null;}
    public static boolean enter(HttpServletRequest req, Role role) throws SQLException {
        if(stopping||!DemoConfig.enabled()||role==null||role==Role.SUPERADMIN||!ready())throw new SQLException("Demo no disponible");
        HttpSession session=req.getSession(); Slot current=find(session);
        if(current!=null){synchronized(current){if(!Objects.equals(session.getAttribute(KEY),current.owner))return false;setRole(req,current,role);return true;}}
        synchronized(session){
        if(find(session)!=null)return false;
        for(Slot s:SLOTS){if(s.owner!=null||(PREWARM&&!prepared(s,System.currentTimeMillis())))continue;synchronized(s){
            if(stopping||s.owner!=null||(PREWARM&&!prepared(s,System.currentTimeMillis())))continue;
            try{if(!PREWARM)prepare(s);s.preparedAt=0;s.owner=UUID.randomUUID().toString();s.created=s.touched=System.currentTimeMillis();session.setAttribute(KEY,s.owner);session.setMaxInactiveInterval(20*60);setRole(req,s,role);return true;}
            catch(SQLException|RuntimeException e){session.removeAttribute(KEY);release(s);throw e;}
        }}return false;
        }
    }
    private static void setRole(HttpServletRequest req,Slot s,Role role)throws SQLException{
        int id=switch(role){case ADMINISTRADOR->1;case ODONTOLOGO->2;case RECEPCIONISTA->3;default->throw new SQLException("Perfil no permitido");};
        try(Connection c=schema(s.name);PreparedStatement p=c.prepareStatement("SELECT u.id_usuario,u.id_clinica,CONCAT(u.nombres,' ',u.apellidos),c.nombre,u.version_credencial FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol JOIN clinicas c ON c.id_clinica=u.id_clinica WHERE u.id_usuario=? AND u.id_clinica=1 AND r.nombre=? AND u.estado='ACTIVO' AND c.estado='ACTIVA'")){
            p.setInt(1,id);p.setString(2,role.name());try(ResultSet r=p.executeQuery()){
                if(!r.next())throw new SQLException("Perfil demo modificado; reinicia la demostración");
                HttpSession session=req.getSession();req.changeSessionId();session.setAttribute("user",new User(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),role,false,r.getLong(5)));session.removeAttribute("csrf");CsrfTokens.ensure(session);
            }
        }
    }
    public static void reset(HttpServletRequest req){HttpSession session=req.getSession(false);Slot s=find(session);if(s!=null)synchronized(s){if(Objects.equals(session.getAttribute(KEY),s.owner))release(s);}if(session!=null)session.invalidate();}
    public static void recordMail(String type)throws SQLException{Slot s=BOUND.get();if(s==null||s.owner==null)throw new SQLException("Demo no activa");if(s.mail.size()>=20)s.mail.removeFirst();s.mail.addLast(type);}
    public static List<String> inbox(){Slot s=BOUND.get();return s==null?List.of():List.copyOf(s.mail);}
    public static void wrap(HttpServletRequest req,HttpServletResponse res,Next next)throws IOException,ServletException{
        String path=req.getServletPath();if(path==null||path.isEmpty())path="/";if(req.getPathInfo()!=null)path+=req.getPathInfo();
        res.setHeader("Cache-Control","no-store");res.setHeader("X-Robots-Tag","noindex, nofollow");
        if(!ready()){res.sendError(503,"Demostración temporalmente no disponible.");return;}
        if(DemoConfig.staticPath(path)){next.run();return;}
        if(DemoConfig.blocked(path,req.getMethod())){res.sendError(403,"Operación no disponible en la demostración.");return;}
        if(path.equals("/")||path.equals("/index.jsp")||path.equals("/login")){res.sendRedirect(req.getContextPath()+"/demo");return;}
        HttpSession session=req.getSession(false);Slot s=find(session);
        if(s==null){if(path.equals("/demo")){next.run();return;}res.sendRedirect(req.getContextPath()+"/demo");return;}
        synchronized(s){
            if(!Objects.equals(session.getAttribute(KEY),s.owner)||expired(s,System.currentTimeMillis())){
                if(Objects.equals(session.getAttribute(KEY),s.owner))release(s);session.invalidate();res.sendRedirect(req.getContextPath()+"/demo");return;
            }
            s.touched=System.currentTimeMillis();BOUND.set(s);
            try{next.run();}finally{BOUND.remove();try{session.getAttribute(KEY);}catch(IllegalStateException e){if(s.owner!=null)release(s);}}
        }
    }
}
