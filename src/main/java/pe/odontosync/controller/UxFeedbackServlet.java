package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import pe.odontosync.User;
import pe.odontosync.model.UxSnapshot;
import pe.odontosync.security.CsrfTokens;
import pe.odontosync.security.AppLog;
import pe.odontosync.service.UxService;

@WebServlet("/modulo/ux-feedback")
public final class UxFeedbackServlet extends HttpServlet {
    private final UxService service=new UxService();
    private User current(HttpServletRequest req) {
        var session=req.getSession(false);
        return session!=null && session.getAttribute("user") instanceof User u && !u.mustChangePassword() ? u : null;
    }
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res) throws ServletException,IOException {
        User user=current(req); if(user==null){res.sendError(403);return;}
        CsrfTokens.ensure(req.getSession(false)); render(req,res,user);
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res) throws ServletException,IOException {
        User user=current(req); if(user==null || !CsrfTokens.valid(req)){res.sendError(403);return;}
        try {
            var rating=new UxSnapshot.Rating(Integer.parseInt(req.getParameter("csat")),Integer.parseInt(req.getParameter("nps")),Integer.parseInt(req.getParameter("ces")));
            service.save(user,rating);
            res.sendRedirect(req.getContextPath()+"/modulo/ux-feedback?saved=1");
        } catch(IllegalArgumentException ex) {
            res.setStatus(400); req.setAttribute("uxError","Selecciona una respuesta válida en cada pregunta."); render(req,res,user);
        } catch(java.sql.SQLException ex) {
            AppLog.error("No se pudo guardar valoración UX",ex); res.sendError(503,"No se pudo guardar tu valoración.");
        }
    }
    private void render(HttpServletRequest req,HttpServletResponse res,User user) throws ServletException,IOException {
        req.setAttribute("user",user); req.setAttribute("active","ux-feedback");
        req.getRequestDispatcher("/WEB-INF/views/ux-feedback.jsp").forward(req,res);
    }
}
