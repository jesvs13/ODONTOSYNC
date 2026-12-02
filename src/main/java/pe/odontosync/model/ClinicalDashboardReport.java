package pe.odontosync.model;

import java.util.ArrayList;
import java.util.List;
import pe.odontosync.model.DashboardReport.Table;

/** Appends data without modifying any original report table or report contract. */
public final class ClinicalDashboardReport {
    private ClinicalDashboardReport() { }
    public static DashboardReport extend(DashboardReport report, ClinicalDashboardDetails details) {
        var tables = new ArrayList<>(report.tables());
        if (details == null) {
            tables.add(new Table("Aviso de disponibilidad", List.of("Sección", "Estado"),
                List.of(List.<Object>of("Indicadores de gestión", "No disponibles.")), false));
        } else {
            tables.add(new Table("Indicadores de gestión", List.of("Indicador", "Valor"),
                details.metrics().stream().map(m -> List.<Object>of(m.label(), m.value())).toList(), false));
            for (var series : details.series()) {
                tables.add(new Table(series.title(), List.of("Concepto", series.unit()),
                    series.data().stream().map(i -> List.<Object>of(i.label(),i.value())).toList(), true));
            }
            tables.add(new Table("Interpretación de indicadores", List.of("Indicador", "Definición"),
                details.metrics().stream().map(m -> List.<Object>of(m.label(),m.note())).toList(), false));
        }
        return new DashboardReport(report.clinic(),report.ruc(),report.title(),report.period(),report.dentist(),report.generated(),List.copyOf(tables));
    }
}
