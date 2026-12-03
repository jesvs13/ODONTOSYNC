package pe.odontosync.demo;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import pe.odontosync.Role;
import pe.odontosync.security.CsrfTokens;

@WebServlet({"/demo","/demo/inbox"})
public final class DemoServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        if(!DemoConfig.enabled()){res.sendError(404);return;}
        req.setAttribute("demoActive",DemoRuntime.active(req.getSession()));
        req.setAttribute("csrf",CsrfTokens.ensure(req.getSession()));
        req.setAttribute("demoMail",DemoRuntime.inbox());
        req.getRequestDispatcher("/WEB-INF/views/demo.jsp").forward(req,res);
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        if(!DemoConfig.enabled()){res.sendError(404);return;}
        if(!CsrfTokens.valid(req)){res.sendError(403);return;}
        if("reset".equals(req.getParameter("action"))){DemoRuntime.reset(req);res.sendRedirect(req.getContextPath()+"/demo");return;}
        Role role;
        try{role=Role.valueOf(req.getParameter("role"));}catch(IllegalArgumentException|NullPointerException ex){res.sendError(400);return;}
        if(role==Role.SUPERADMIN){res.sendError(403);return;}
        try{
            if(!DemoRuntime.enter(req,role)){res.setStatus(503);req.setAttribute("demoError","Todas las sesiones están ocupadas. Intenta ingresar más tarde.");doGet(req,res);return;}
            res.sendRedirect(req.getContextPath()+"/panel");
        }catch(SQLException|RuntimeException ex){getServletContext().log("Error al preparar perfil demo",ex);res.setStatus(503);req.setAttribute("demoError","No se pudo preparar el perfil. Si ya tenías una sesión, reiníciala.");doGet(req,res);}
    }
}
