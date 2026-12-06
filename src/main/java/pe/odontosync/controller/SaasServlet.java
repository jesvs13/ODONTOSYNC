package pe.odontosync.controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import pe.odontosync.User;
import pe.odontosync.config.PerformanceLog;
import static pe.odontosync.config.PerformanceLog.Stage.*;
import pe.odontosync.dao.JdbcReporteDAO;
import pe.odontosync.security.*;
import pe.odontosync.service.*;
import pe.odontosync.security.AccountIdentity;

@WebServlet("/modulo/saas")
public final class SaasServlet extends HttpServlet {
    private static final Set<String> VIEWS=Set.of("resumen","clientes","planes","suscripciones","pagos","ux");
    private final SaasService service=new SaasService();
    // Only the non-secret result is retained for one GET after the POST.
    public record ClinicRegistrationNotice(long clinicId,String name,String username,String email,boolean sent,String message) implements java.io.Serializable {}
    private User owner(HttpServletRequest req){HttpSession s=req.getSession(false);return s!=null&&s.getAttribute("user") instanceof User u&&SaasAccess.allowed(u)?u:null;}
    private String section(HttpServletRequest req){String value=req.getParameter("section");return value!=null&&VIEWS.contains(value)?value:"resumen";}
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        User u=owner(req);if(u==null){res.sendError(403);return;}
        req.setCharacterEncoding("UTF-8");res.setHeader("Cache-Control","no-store");
        try{
            LocalDate today=SaasService.today();LocalDate from=req.getParameter("from")==null?today.minusMonths(5).withDayOfMonth(1):LocalDate.parse(req.getParameter("from"));LocalDate to=req.getParameter("to")==null?today:LocalDate.parse(req.getParameter("to"));
            long stage=PerformanceLog.start();
            pe.odontosync.model.SaasSnapshot snapshot;
            try { snapshot=service.load(u,from,to); }
            finally { PerformanceLog.end(SAAS_DATA,stage); }
            String export=req.getParameter("export");
            if(export!=null){if(!Set.of("pdf","xlsx").contains(export)){res.sendError(400);return;}var report="ux".equals(section(req))?HeartReports.report(snapshot,new pe.odontosync.dao.JdbcHeartDAO().load(u,from,to)):service.report(snapshot);byte[] bytes="pdf".equals(export)?new DashboardPdfService().generate(report):new ReporteExcelService(new JdbcReporteDAO()).exportDashboard(report);res.setContentType("pdf".equals(export)?"application/pdf":"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");res.setHeader("Content-Disposition","attachment; filename=odontosync_saas_"+today+"."+export);res.setContentLength(bytes.length);res.getOutputStream().write(bytes);AuditLog.reportExported(u,"saas."+export);return;}
            HttpSession session=req.getSession(false);req.setAttribute("flash",session.getAttribute("saasFlash"));req.setAttribute("error",session.getAttribute("saasError"));session.removeAttribute("saasFlash");session.removeAttribute("saasError");
            if("clientes".equals(section(req))){
                AccountCreationView.prepare(req,"saas");
                synchronized(session){
                    req.setAttribute("clinicRegistration",session.getAttribute("saasClinicRegistration"));
                    session.removeAttribute("saasClinicRegistration");
                }
                String clinicView=req.getParameter("clinicView");
                if(clinicView!=null){
                    if(!Set.of("edit","history").contains(clinicView)){res.sendError(400);return;}
                    long clinic=id(req,"clinic");
                    var selected=snapshot.clinics.stream().filter(c->c.customer()&&c.id()==clinic).findFirst().orElse(null);
                    if(selected==null){res.sendError(404);return;}
                    req.setAttribute("selectedClinic",selected);req.setAttribute("clinicView",clinicView);
                    if("history".equals(clinicView)){
                        long before=req.getParameter("before")==null?0:id(req,"before");
                        try{req.setAttribute("clinicHistory",service.clinicHistory(u,clinic,before));}
                        catch(SQLException ex){AppLog.warn("No se pudo consultar historial de clínica.");req.setAttribute("clinicHistoryUnavailable",true);}
                    }
                }
            }
            if("ux".equals(section(req))) {
                try { req.setAttribute("heart",new pe.odontosync.dao.JdbcHeartDAO().load(u,from,to)); }
                catch(SQLException ex) { AppLog.warn("No se pudo consultar HEART UX."); req.setAttribute("heartUnavailable",true); }
            }
            req.setAttribute("user",u);req.setAttribute("snapshot",snapshot);req.setAttribute("section",section(req));req.setAttribute("csrf",CsrfTokens.ensure(session));stage=PerformanceLog.start();
            try { req.getRequestDispatcher("/WEB-INF/views/saas.jsp").forward(req,res); }
            finally { PerformanceLog.end(SAAS_VIEW,stage); }
        }catch(SecurityException ex){res.sendError(403);}catch(IllegalArgumentException|java.time.DateTimeException ex){res.sendError(400,"Período no válido.");}catch(SQLException ex){AppLog.error("No se pudo consultar el panel empresarial",ex);res.sendError(503,"No se pudo consultar el panel empresarial.");}
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        req.setCharacterEncoding("UTF-8");User u=owner(req);if(u==null||!CsrfTokens.valid(req)){res.sendError(403);return;}
        HttpSession session=req.getSession(false);String action=req.getParameter("action");String section=section(req);
        try{
            if(action==null)throw new IllegalArgumentException("Acción no válida.");long id;String entity;
            switch(action){
                case "enroll" -> {id=service.enroll(u,id(req,"clinic"));entity="cliente";section="clientes";}
                case "createClinic" -> {
                    section="clientes";
                    AccountCreationView.consume(req,"saas");
                    try(CreatedAccount created=service.createClinic(u,value(req,"name"),value(req,"ruc"),value(req,"email"),value(req,"phone"),value(req,"address"),value(req,"first"),value(req,"last"),value(req,"secondLast"),value(req,"adminEmail"),value(req,"dni"))) {
                        AuditLog.businessChange(u,action,"cliente",created.id());
                        String username=AccountIdentity.username(created.correo());
                        var delivery=new AccountInvitationService().send(created.id(),username,true);
                        session.setAttribute("saasClinicRegistration",new ClinicRegistrationNotice(created.id(),value(req,"name").trim(),username,delivery.email(),delivery.sent(),delivery.message()));
                    }
                    res.setHeader("Cache-Control","no-store");
                    res.setStatus(HttpServletResponse.SC_SEE_OTHER);
                    res.setHeader("Location",req.getContextPath()+"/modulo/saas?section=clientes#nueva-clinica");
                    return;
                }
                case "updateClinic" -> {section="clientes";id=service.updateClinic(u,id(req,"clinic"),value(req,"name"),value(req,"ruc"),value(req,"email"),value(req,"expectedName"),value(req,"expectedRuc"),value(req,"expectedEmail"),value(req,"reason"));entity="cliente";}
                case "resendActivation" -> {
                    service.verifyOwner(u);
                    long clinic=id(req,"clinic");
                    var delivery=new AccountInvitationService().send(clinic,value(req,"username").trim().toLowerCase(Locale.ROOT),true);
                    AuditLog.businessChange(u,action,"cliente",clinic);
                    session.setAttribute(delivery.sent()?"saasFlash":"saasError",delivery.message());
                    res.sendRedirect(req.getContextPath()+"/modulo/saas?section=clientes");return;
                }
                case "plan" -> {long plan=Long.parseLong(value(req,"plan"));if(plan<0)throw new IllegalArgumentException("Plan no válido.");id=service.plan(u,plan,value(req,"name"),value(req,"price"),Integer.parseInt(value(req,"limit")),value(req,"description"),"1".equals(value(req,"active")),Integer.parseInt(value(req,"admins")),Integer.parseInt(value(req,"receptionists")),features(req));entity="plan";section="planes";}
                case "subscribe" -> {id=service.subscribe(u,id(req,"clinic"),id(req,"plan"),"renew".equals(value(req,"contractType")));entity="suscripcion";section="suscripciones";}
                case "cancel" -> {if(!"1".equals(value(req,"confirm")))throw new IllegalArgumentException("Confirma la cancelación.");id=service.cancel(u,id(req,"clinic"));entity="cliente";section="suscripciones";}
                case "pay" -> {id=service.pay(u,id(req,"term"),LocalDate.parse(value(req,"date")),value(req,"amount"),value(req,"method"),value(req,"reference"));entity="pago";section="pagos";}
                default -> throw new IllegalArgumentException("Acción no válida.");
            }
            AuditLog.businessChange(u,action,entity,id);session.setAttribute("saasFlash","Cambios guardados correctamente.");
        }catch(SecurityException ex){res.sendError(403);return;}catch(IllegalArgumentException|java.time.DateTimeException ex){session.setAttribute("saasError",ex instanceof NumberFormatException||ex instanceof java.time.DateTimeException?"Revisa los datos ingresados.":ex.getMessage());}
        catch(SQLException ex){AppLog.error("No se pudo guardar operación empresarial",ex);session.setAttribute("saasError",ex.getSQLState()!=null&&ex.getSQLState().startsWith("23")?"El registro ya existe o no es válido.":"No se pudo guardar la operación. Inténtalo nuevamente.");}
        res.sendRedirect(req.getContextPath()+"/modulo/saas?section="+section);
    }
    private String value(HttpServletRequest req,String name){String s=req.getParameter(name);return s==null?"":s;}
    private long id(HttpServletRequest req,String name){long id=Long.parseLong(value(req,name));if(id<=0)throw new IllegalArgumentException("Identificador no válido.");return id;}
    private static int features(HttpServletRequest req){int mask=0;for(int f:new int[]{1,2,4,8,16})if("1".equals(req.getParameter("feature"+f)))mask|=f;return mask;}
}
