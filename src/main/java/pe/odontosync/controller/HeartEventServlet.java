package pe.odontosync.controller;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import pe.odontosync.User;
import pe.odontosync.security.CsrfTokens;
import pe.odontosync.service.HeartTelemetry;

@WebServlet("/modulo/ux-event")
public final class HeartEventServlet extends HttpServlet {
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException{
        var session=req.getSession(false);
        User u=session!=null&&session.getAttribute("user") instanceof User x?x:null;
        String task=req.getParameter("task");
        if(!HeartTelemetry.allowed(u,task)||!CsrfTokens.valid(req)){res.sendError(403);return;}
        // A lightweight per-session limit for browser starts (not clinical transactions).
        synchronized(session){
            long minute=System.currentTimeMillis()/60000;
            Long previous=(Long)session.getAttribute("heartMinute");
            int count=previous!=null&&previous==minute&&session.getAttribute("heartCount") instanceof Integer i?i:0;
            if(count>=30){res.setStatus(429);return;}
            session.setAttribute("heartMinute",minute);session.setAttribute("heartCount",count+1);
        }
        res.setStatus(HeartTelemetry.start(u,task,req.getParameter("attempt"))?204:503);
    }
}
