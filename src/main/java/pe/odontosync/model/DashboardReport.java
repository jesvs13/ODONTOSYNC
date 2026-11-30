package pe.odontosync.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import com.google.common.collect.ImmutableList;

/** Shared report data for both exports, using the same snapshot as the dashboard. */
public record DashboardReport(String clinic, String ruc, String title, String period,
                              String dentist, String generated, List<Table> tables) {
    public record Table(String name, List<String> headers, List<List<Object>> rows, boolean chart) { }
    public record Stock(String name, String unit, BigDecimal current, BigDecimal minimum) { }
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public static DashboardReport from(ClinicaResumen clinic, String section, LocalDate from, LocalDate to,
                                       String dentist, DashboardAnalyticsSnapshot snapshot, List<Stock> lowStock) {
        Objects.requireNonNull(clinic); Objects.requireNonNull(snapshot);
        var tables = new ArrayList<Table>();
        var summary = snapshot.summary();
        String title = switch (section) {
            case "resumen" -> "Resumen ejecutivo";
            case "citas" -> "Citas y atención";
            case "pacientes" -> "Pacientes";
            case "finanzas" -> "Finanzas";
            case "inventario" -> "Inventario";
            default -> throw new IllegalArgumentException("Sección no válida.");
        };
        switch (section) {
            case "resumen" -> tables.add(metrics(List.of(
                row("Pacientes activos registrados (total vigente)", summary.patients()),
                row("Citas del período", summary.appointments()),
                row("Ingresos (S/)", summary.income()),
                row("Tasa de asistencia (%)", rate(summary)))));
            case "citas" -> {
                tables.add(metrics(List.of(row("Citas del período", summary.appointments()),
                    row("Tasa de asistencia (%)", rate(summary)))));
                tables.add(points("Citas por período", "Cantidad", snapshot.appointmentsTrend()));
                tables.add(categories("Estado de citas", "Cantidad", snapshot.appointmentStatus()));
                tables.add(categories("Atenciones por odontólogo", "Cantidad", snapshot.attentionsByDentist()));
            }
            case "pacientes" -> {
                tables.add(metrics(List.of(row("Pacientes activos registrados (total vigente)", summary.patients()))));
                tables.add(points("Pacientes nuevos", "Cantidad", snapshot.newPatientsTrend()));
            }
            case "finanzas" -> {
                tables.add(metrics(List.of(row("Ingresos del período (S/)", summary.income()))));
                tables.add(points("Evolución de ingresos", "Importe (S/)", snapshot.incomeTrend()));
                tables.add(categories("Métodos de pago", "Importe (S/)", snapshot.paymentMethods()));
            }
            case "inventario" -> {
                int total = 0, low = 0, empty = 0;
                for (var item : snapshot.inventoryStatus()) {
                    int count = item.value().intValue(); total += count;
                    String label = item.label().toLowerCase(Locale.ROOT);
                    if (label.contains("bajo")) low += count;
                    if (label.contains("sin stock")) empty += count;
                }
                tables.add(metrics(List.of(row("Insumos activos registrados", total), row("Stock bajo", low), row("Sin stock", empty))));
                tables.add(categories("Estado del inventario", "Cantidad", snapshot.inventoryStatus()));
                List<List<Object>> rows = lowStock.stream().map(i -> List.<Object>of(clean(i.name()), clean(i.unit()), i.current(), i.minimum())).toList();
                tables.add(new Table("Insumos por reponer", ImmutableList.of("Insumo", "Unidad", "Stock", "Mínimo"), rows, false));
            }
        }
        return new DashboardReport(clean(clinic.nombre()), clean(clinic.ruc()), title,
            "inventario".equals(section) ? "Stock vigente al generar" : DATE.format(from) + " – " + DATE.format(to),
            "inventario".equals(section) || "resumen".equals(section) || "pacientes".equals(section) ? "No aplica" : clean(dentist),
            STAMP.format(LocalDateTime.now()), List.copyOf(tables));
    }
    private static BigDecimal rate(DashboardSummary summary) { return BigDecimal.valueOf(summary.attendanceRate()).setScale(1, java.math.RoundingMode.HALF_UP); }
    private static String clean(String value) { return StringUtils.defaultIfBlank(StringUtils.normalizeSpace(value), "—"); }
    private static List<Object> row(String name, Number value) { return List.of(clean(name), value); }
    private static Table metrics(List<List<Object>> rows) { return new Table("Indicadores", ImmutableList.of("Indicador", "Valor"), rows, false); }
    private static Table points(String name, String unit, List<DashboardPoint> data) {
        return new Table(name, ImmutableList.of("Fecha", unit), data.stream().map(i -> row(i.label(), i.value())).toList(), true);
    }
    private static Table categories(String name, String unit, List<DashboardCategory> data) {
        return new Table(name, ImmutableList.of("Concepto", unit), data.stream().map(i -> row(i.label(), i.value())).toList(), true);
    }
}
