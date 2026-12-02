package pe.odontosync.controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import pe.odontosync.dao.JdbcPatientSurveyDAO;
import pe.odontosync.model.PatientSurvey;
import pe.odontosync.security.CsrfTokens;
import pe.odontosync.security.AppLog;

@WebServlet("/encuesta")
public final class PatientSurveyServlet extends HttpServlet {
    private final JdbcPatientSurveyDAO dao=new JdbcPatientSurveyDAO();
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{render(req,res);}
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        if(!CsrfTokens.valid(req)){res.sendError(403);return;}
        try{
            var rating=new PatientSurvey.Rating(value(req,"atencion"),value(req,"espera"),value(req,"trato"),value(req,"organizacion"),value(req,"satisfaccion"),value(req,"recomendacion"));
            if(dao.respond(req.getParameter("token"),rating))req.setAttribute("surveyDone",true);
            else{res.setStatus(400);req.setAttribute("surveyError","El enlace venció, no es válido o ya fue utilizado.");}
        }catch(IllegalArgumentException ex){res.setStatus(400);req.setAttribute("surveyError","Comprueba el enlace y las respuestas.");}
        catch(java.sql.SQLException ex){AppLog.error("Error al guardar encuesta de atención",ex);res.sendError(503,"No se pudo registrar la encuesta. Intenta nuevamente.");return;}
        render(req,res);
    }
    private int value(HttpServletRequest req,String name){return Integer.parseInt(req.getParameter(name));}
    private void render(HttpServletRequest req,HttpServletResponse res)throws IOException,ServletException{
        res.setHeader("Cache-Control","no-store");CsrfTokens.ensure(req.getSession());req.getRequestDispatcher("/WEB-INF/views/patient-survey.jsp").forward(req,res);
    }
}
