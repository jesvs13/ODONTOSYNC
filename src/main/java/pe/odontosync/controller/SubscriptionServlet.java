package pe.odontosync.controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import pe.odontosync.User;
import pe.odontosync.Role;
import pe.odontosync.dao.SubscriptionDAO;
import pe.odontosync.demo.DemoConfig;
import pe.odontosync.security.*;
@WebServlet("/modulo/suscripcion")
public final class SubscriptionServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        var session=req.getSession(false);
        if(DemoConfig.enabled()||session==null||!(session.getAttribute("user") instanceof User u)||u.role()!=Role.ADMINISTRADOR||u.mustChangePassword()){res.sendError(403);return;}
        try{
            var status=(SubscriptionPolicy.Status)req.getAttribute("subscriptionStatus");
            if(status==null)status=SubscriptionDAO.load(u.clinicId());
            req.setAttribute("subscriptionStatus",status);req.setAttribute("usage",SubscriptionDAO.usage(u.clinicId()));
            req.setAttribute("user",u);req.setAttribute("active","suscripcion");
            req.getRequestDispatcher("/WEB-INF/views/subscription.jsp").forward(req,res);
        }catch(java.sql.SQLException ex){AppLog.error("No se pudo consultar la suscripción",ex);res.sendError(503);}
    }
}
