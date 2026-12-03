package pe.odontosync.controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import pe.odontosync.User;
import pe.odontosync.Role;
import pe.odontosync.dao.JdbcPatientSurveyDAO;
import pe.odontosync.security.CsrfTokens;
import pe.odontosync.security.AppLog;

@WebServlet("/modulo/encuestas-pacientes")
public final class PatientSurveyAdminServlet extends HttpServlet {
    private final JdbcPatientSurveyDAO dao=new JdbcPatientSurveyDAO();
    private User user(HttpServletRequest req){var s=req.getSession(false);return s!=null && s.getAttribute("user") instanceof User u && !u.mustChangePassword() && (u.role()==Role.ADMINISTRADOR || u.role()==Role.RECEPCIONISTA)?u:null;}
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{handle(req,res,false);}
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{handle(req,res,true);}
    private void handle(HttpServletRequest req,HttpServletResponse res,boolean post)throws IOException,ServletException{
        User u=user(req);if(u==null || (post&&!CsrfTokens.valid(req))){res.sendError(403);return;}
        CsrfTokens.ensure(req.getSession(false));
        try{
            String raw=req.getParameter("fecha");LocalDate date=raw==null||raw.isBlank()?LocalDate.now():LocalDate.parse(raw);
            if(date.getYear()<1000 || date.isAfter(LocalDate.now()))throw new IllegalArgumentException("Selecciona una fecha válida.");
            if(post){long id=Long.parseLong(req.getParameter("cita"));String base=publicBase(req);String token=dao.issue(u.clinicId(),id);req.setAttribute("surveyLink",base+"/encuesta#"+token);}
            req.setAttribute("appointments",dao.list(u.clinicId(),date));req.setAttribute("date",date);
        }catch(IllegalArgumentException|java.time.DateTimeException ex){res.setStatus(400);req.setAttribute("surveyError","No se pudo generar el enlace. Verifica la cita, la fecha y que no haya sido respondida.");}
        catch(java.sql.SQLException ex){AppLog.error("Error al gestionar invitaciones",ex);res.sendError(503,"No se pudieron consultar las encuestas.");return;}
        req.setAttribute("user",u);req.setAttribute("active","encuestas-pacientes");req.getRequestDispatcher("/WEB-INF/views/patient-survey-admin.jsp").forward(req,res);
    }
    private String publicBase(HttpServletRequest req){
        String value=pe.odontosync.demo.DemoConfig.enabled() ? pe.odontosync.demo.DemoConfig.publicUrl() : System.getenv("ODONTOSYNC_PUBLIC_URL");
        if(value==null||value.isBlank()){
            // Local preview only; no trust in an arbitrary Host header.
            if(!"localhost".equals(req.getServerName())&&!"127.0.0.1".equals(req.getServerName()))throw new IllegalArgumentException("URL pública no configurada.");
            value=req.getScheme()+"://"+req.getServerName()+":"+req.getServerPort()+req.getContextPath();
        }
        value=value.trim(); URI uri=URI.create(value);boolean local="localhost".equals(uri.getHost())||"127.0.0.1".equals(uri.getHost());
        if(uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null || !("https".equalsIgnoreCase(uri.getScheme()) || (local&&"http".equalsIgnoreCase(uri.getScheme()))))throw new IllegalArgumentException("URL pública no válida.");
        return value.replaceAll("/+$","");
    }
}
