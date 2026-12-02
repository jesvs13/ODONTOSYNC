package pe.odontosync.model;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import pe.odontosync.service.SatisfactionService;

public final class SatisfactionReport {
    private SatisfactionReport(){}
    public static DashboardReport from(ClinicaResumen clinic,LocalDate from,LocalDate to,SatisfactionService.Snapshot snapshot){
        var tables=new ArrayList<DashboardReport.Table>();
        append(tables,"Atención odontológica",snapshot.patients());append(tables,"Experiencia con OdontoSync",snapshot.staff());
        return new DashboardReport(clinic.nombre(),clinic.ruc(),"Satisfacción",from+" – "+to,"No aplica",LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),List.copyOf(tables));
    }
    private static void append(List<DashboardReport.Table> tables,String name,ClinicalDashboardDetails details){
        tables.add(new DashboardReport.Table(name,List.of("Indicador","Valor"),details.metrics().stream().map(m->List.<Object>of(m.label(),m.value())).toList(),false));
        tables.add(new DashboardReport.Table(name.equals("Atención odontológica")?"Definiciones de atención":"Definiciones del software",List.of("Indicador","Definición"),details.metrics().stream().map(m->List.<Object>of(m.label(),m.note())).toList(),false));
        for(var s:details.series())tables.add(new DashboardReport.Table(s.title(),List.of("Concepto",s.unit()),s.data().stream().map(i->List.<Object>of(i.label(),i.value())).toList(),true));
    }
}
