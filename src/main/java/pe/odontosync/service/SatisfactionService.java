package pe.odontosync.service;
import java.time.LocalDate;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pe.odontosync.User;
import pe.odontosync.Role;
import pe.odontosync.dao.JdbcPatientSurveyDAO;
import pe.odontosync.model.*;

public final class SatisfactionService {
    public record Snapshot(ClinicalDashboardDetails patients,ClinicalDashboardDetails staff) {}
    public Snapshot load(User user,LocalDate from,LocalDate to)throws SQLException{
        if(user==null || user.role()!=Role.ADMINISTRADOR || user.mustChangePassword() || user.clinicId()<=0)throw new IllegalArgumentException("Acceso no autorizado.");
        if(from==null || to==null || from.isAfter(to) || from.getYear()<1000 || to.getYear()>9998)throw new IllegalArgumentException("Selecciona un rango de fechas válido.");
        return new Snapshot(new JdbcPatientSurveyDAO().load(user.clinicId(),from,to),staff(new UxService().load(user,from,to)));
    }
    public static ClinicalDashboardDetails staff(UxSnapshot ux){
        var metrics=new ArrayList<ClinicalDashboardDetails.Metric>();
        add(metrics,"Satisfacción con OdontoSync (%)",ux.csat(),"Valoraciones de 4 o 5 sobre respuestas");
        add(metrics,"NPS del software",ux.nps(),"Promotores menos detractores, en puntos");
        add(metrics,"Facilidad de uso (1–7)",ux.ces(),"Promedio de facilidad percibida");
        add(metrics,"Valoraciones del personal",ux.responses(),"Una valoración por usuario al día");
        add(metrics,"Usuarios participantes",ux.respondents(),"Usuarios distintos que valoraron");
        add(metrics,"Último acceso en el período (%)",ux.accessRate(),"Cuentas activas con último acceso en el período");
        var series=List.of(new ClinicalDashboardDetails.Series("Respuestas del personal","donut","Respuestas",ux.satisfaction()),new ClinicalDashboardDetails.Series("CSAT del personal (%)","line","%",ux.trend().stream().map(p->new DashboardCategory(p.label(),p.value())).toList()));
        return new ClinicalDashboardDetails(metrics,series,List.of());
    }
    private static void add(List<ClinicalDashboardDetails.Metric> list,String name,Object value,String note){list.add(new ClinicalDashboardDetails.Metric(name,value==null?"Sin datos":value,note));}
}
