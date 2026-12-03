package pe.odontosync.service;
import java.time.LocalDateTime;
import java.util.*;
import pe.odontosync.model.*;

public final class HeartReports {
    private HeartReports(){}
    public static DashboardReport report(SaasSnapshot s,HeartSnapshot h){
        List<DashboardReport.Table> tables=new ArrayList<>();
        tables.add(new DashboardReport.Table("Satisfacción",List.of("Indicador","Valor"),s.metrics().subList(14,19).stream().map(m->List.<Object>of(m.name(),m.value())).toList(),false));
        tables.add(new DashboardReport.Table("Participación, adopción y retención",List.of("Indicador","Valor"),List.of(
            List.<Object>of("DAU",h.dau()),List.<Object>of("WAU (7 días)",h.wau()),List.<Object>of("MAU (30 días)",h.mau()),List.<Object>of("Usuarios activos del período",h.active()),List.<Object>of("Días activos por usuario",h.frequency()),List.<Object>of("Nuevos observados",h.newUsers()),List.<Object>of("Usuarios recurrentes",h.recurring()),List.<Object>of("Clínicas activas en uso",h.activeClinics()),List.<Object>of("Retención exacta día 7",h.day7().rate()),List.<Object>of("Elegibles día 7",h.day7().eligible()),List.<Object>of("Retención exacta día 30",h.day30().rate()),List.<Object>of("Elegibles día 30",h.day30().eligible())),false));
        tables.add(new DashboardReport.Table("Actividad diaria",List.of("Fecha","Usuarios"),h.days().stream().map(p->List.<Object>of(p.label(),p.count())).toList(),true));
        tables.add(new DashboardReport.Table("Uso por módulo",List.of("Módulo","Usuarios","Primer uso observado","Alcance"),h.modules().stream().map(p->List.<Object>of(p.label(),p.count(),p.firstUse(),HeartSnapshot.percent(p.count(),h.active()))).toList(),false));
        tables.add(new DashboardReport.Table("Actividad por rol",List.of("Rol","Usuarios"),h.roles().stream().map(p->List.<Object>of(p.label(),p.count())).toList(),false));
        tables.add(new DashboardReport.Table("Actividad por clínica",List.of("Clínica","Usuarios","Nuevos observados"),h.clinics().stream().map(p->List.<Object>of(p.name(),p.users(),p.newUsers())).toList(),false));
        tables.add(new DashboardReport.Table("Éxito de tareas (abandono estimado tras 30 min)",List.of("Tarea","Éxitos","Errores","Abandono","Pendientes","Tasa éxito","Tiempo medio","Medidos"),h.tasks().stream().map(t->List.<Object>of(HeartSnapshot.taskLabel(t.name()),t.success(),t.error(),t.abandoned(),t.pending(),t.rate(),t.duration(),t.timed())).toList(),false));
        return new DashboardReport("OdontoSync Business","—","Experiencia de usuario HEART",s.from+" – "+s.to,"No aplica",LocalDateTime.now(HeartTelemetry.ZONE).toString(),List.copyOf(tables));
    }
}
