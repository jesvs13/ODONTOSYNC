package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import org.apache.commons.io.IOUtils;
import pe.odontosync.dao.JdbcClinicaDAO;
import pe.odontosync.dao.JdbcClinicalDashboardDAO;
import pe.odontosync.model.ClinicalDashboardDetails;
import pe.odontosync.model.ClinicalDashboardReport;
import pe.odontosync.model.SatisfactionReport;
import pe.odontosync.service.SatisfactionService;
import pe.odontosync.dao.JdbcReporteDAO;
import pe.odontosync.dao.DashboardStockReportDAO;
import pe.odontosync.model.DashboardReport;
import pe.odontosync.model.DashboardAnalyticsSnapshot;
import pe.odontosync.service.ReporteExcelService;
import pe.odontosync.service.DashboardPdfService;
import pe.odontosync.security.AuditLog;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcDashboardAnalyticsDAO;
import pe.odontosync.dao.JdbcOdontologoDAO;
import pe.odontosync.model.OdontologoDetalle;
import pe.odontosync.security.AppLog;
import pe.odontosync.service.DashboardAnalyticsService;
import pe.odontosync.service.OdontologoService;

@WebServlet("/modulo/dashboard")
public final class DashboardAnalyticsServlet extends HttpServlet {
    private final DashboardAnalyticsService dashboardService =
        new DashboardAnalyticsService(new JdbcDashboardAnalyticsDAO());
    private final OdontologoService dentistService =
        new OdontologoService(new JdbcOdontologoDAO());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {

        var session = req.getSession(false);
        User current = session == null ? null : (User) session.getAttribute("user");
        if (current == null || current.role() != Role.ADMINISTRADOR) {
            res.sendError(
                HttpServletResponse.SC_FORBIDDEN,
                "El dashboard analítico está disponible solo para Administración."
            );
            return;
        }

        String export = clean(req.getParameter("export"));
        String section = "resumen";
        req.setAttribute("user", current);
        req.setAttribute("active", "dashboard");
        try {
            section = section(req.getParameter("section"));
            req.setAttribute("section", section);
            if (!export.isEmpty() && !List.of("pdf", "xlsx").contains(export))
                throw new IllegalArgumentException("Formato de exportación no válido.");
            PeriodRange range = "inventario".equals(section) ? new PeriodRange("30d", LocalDate.now(), LocalDate.now()) : periodRange(req);
            boolean dentistFilterEnabled = usesDentistFilter(section);

            List<OdontologoDetalle> dentists = dentistFilterEnabled
                ? dentistService.list(current, "")
                    .stream()
                    .filter(d -> "ACTIVO".equalsIgnoreCase(d.estado()))
                    .toList()
                : List.of();

            Long dentistUserId = dentistFilterEnabled
                ? parseDentist(req.getParameter("odontologo"))
                : null;

            if (dentistUserId != null && dentists.stream()
                .noneMatch(d -> d.idUsuario() == dentistUserId)) {
                throw new IllegalArgumentException(
                    "El odontólogo seleccionado no pertenece a tu clínica."
                );
            }

            req.setAttribute("period", range.period());
            req.setAttribute("from", range.from());
            req.setAttribute("to", range.to());
            req.setAttribute("dentistUserId", dentistUserId);
            req.setAttribute("dentists", dentists);
            if ("satisfaccion".equals(section)) {
                var satisfaction = new SatisfactionService().load(current,range.from(),range.to());
                req.setAttribute("satisfaction",satisfaction);
                if (!export.isEmpty()) {
                    var clinic = new JdbcClinicaDAO().findById(current.clinicId()).orElseThrow();
                    var report = SatisfactionReport.from(clinic,range.from(),range.to(),satisfaction);
                    byte[] bytes = "pdf".equals(export) ? new DashboardPdfService().generate(report)
                        : new ReporteExcelService(new JdbcReporteDAO()).exportDashboard(report);
                    res.setContentType("pdf".equals(export) ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                    res.setHeader("Content-Disposition", "attachment; filename=odontosync_satisfaccion_" + LocalDate.now() + "." + export);
                    res.setHeader("Cache-Control", "no-store"); res.setContentLength(bytes.length);
                    res.getOutputStream().write(bytes); res.getOutputStream().flush();
                    AuditLog.reportExported(current,"dashboard-satisfaccion." + export);
                    return;
                }
                req.getRequestDispatcher("/WEB-INF/views/dashboard.jsp").forward(req,res); return;
            }
            DashboardAnalyticsSnapshot snapshot = dashboardService.loadSection(
                current, range.from(), range.to(), dentistUserId, section);
            List<DashboardReport.Stock> stock = List.of();
            ClinicalDashboardDetails details = null;
            boolean stockReady = !"inventario".equals(section);
            try {
                if ("inventario".equals(section)) {
                    stock = new DashboardStockReportDAO().lowStock(current.clinicId());
                    stockReady = true;
                }
                details = new JdbcClinicalDashboardDAO().load(current, range.from(), range.to(), dentistUserId, section, snapshot, stock);
            } catch (java.sql.SQLException ex) {
                AppLog.error("Fallo en indicadores clínicos complementarios", ex);
                req.setAttribute("clinicalDetailsError", true);
                if (!export.isEmpty() && !stockReady) { res.sendError(503, "No se pudo consultar el stock del reporte. Intenta nuevamente."); return; }
            }
            if (details!=null && "resumen".equals(section) && req.getAttribute("subscriptionStatus") instanceof pe.odontosync.security.SubscriptionPolicy.Status access) {
                boolean finance=access.canRead(pe.odontosync.security.SubscriptionPolicy.FINANCE), inventory=access.canRead(pe.odontosync.security.SubscriptionPolicy.INVENTORY);
                java.util.Set<String> financeMetrics=java.util.Set.of("Ingresos anteriores (S/)","Variación de ingresos (%)","Pagos registrados","Importe promedio por pago (S/)","Ingreso por día del período (S/)");
                java.util.Set<String> inventoryMetrics=java.util.Set.of("Insumos por reponer","Disponibilidad de insumos (%)");
                details=new ClinicalDashboardDetails(details.metrics().stream().filter(m->(finance||!financeMetrics.contains(m.label()))&&(inventory||!inventoryMetrics.contains(m.label()))).toList(),details.series().stream().filter(s->finance||!"Evolución de ingresos".equals(s.title())).toList(),inventory?details.stock():List.of());
            }
            req.setAttribute("clinicalDetails", details);
            if (!export.isEmpty()) {
                String dentistName = dentistUserId == null ? "Todos los odontólogos" : dentists.stream()
                    .filter(d -> d.idUsuario() == dentistUserId).findFirst().orElseThrow().nombreCompleto();
                var clinic = new JdbcClinicaDAO().findById(current.clinicId())
                    .orElseThrow(() -> new IllegalArgumentException("La clínica autenticada no existe."));
                var report = DashboardReport.from(clinic, section, range.from(), range.to(), dentistName, snapshot, stock);
                report = ClinicalDashboardReport.extend(report, details);
                byte[] bytes = "pdf".equals(export) ? new DashboardPdfService().generate(report)
                    : new ReporteExcelService(new JdbcReporteDAO()).exportDashboard(report);
                res.setContentType("pdf".equals(export) ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                res.setHeader("Content-Disposition", "attachment; filename=odontosync_" + section + "_" + LocalDate.now() + "." + export);
                res.setHeader("Cache-Control", "no-store");
                res.setContentLength(bytes.length);
                try (ByteArrayInputStream input = new ByteArrayInputStream(bytes)) { IOUtils.copy(input, res.getOutputStream()); }
                res.getOutputStream().flush();
                AuditLog.reportExported(current, "dashboard-" + section + "." + export);
                return;
            }
            req.setAttribute("dashboard", snapshot);

            req.getRequestDispatcher(
                "/WEB-INF/views/dashboard.jsp"
            ).forward(req, res);
        } catch (IllegalArgumentException ex) {
            if (!export.isEmpty()) { res.sendError(400, ex.getMessage()); return; }
            req.setAttribute("dashboardError", ex.getMessage());
            req.setAttribute("dentists", List.of());
            req.getRequestDispatcher(
                "/WEB-INF/views/dashboard.jsp"
            ).forward(req, res);
        } catch (Exception ex) {
            AppLog.error("Fallo en dashboard analítico", ex);
            res.sendError(
                HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                "No se pudo consultar el dashboard de la clínica."
            );
        }
    }

    private String section(String raw) {
        return switch (clean(raw)) {
            case "", "resumen" -> "resumen";
            case "citas" -> "citas";
            case "pacientes" -> "pacientes";
            case "finanzas" -> "finanzas";
            case "inventario" -> "inventario";
            case "satisfaccion" -> "satisfaccion";
            default -> throw new IllegalArgumentException(
                "La sección del dashboard no es válida."
            );
        };
    }

    private boolean usesDentistFilter(String section) {
        return "citas".equals(section) || "finanzas".equals(section);
    }

    private PeriodRange periodRange(HttpServletRequest req) {
        String period = clean(req.getParameter("period"));
        LocalDate today = LocalDate.now();

        return switch (period) {
            case "7d" -> new PeriodRange(
                "7d",
                today.minusDays(6),
                today
            );
            case "month" -> new PeriodRange(
                "month",
                today.with(TemporalAdjusters.firstDayOfMonth()),
                today
            );
            case "year" -> new PeriodRange(
                "year",
                LocalDate.of(today.getYear(), 1, 1),
                today
            );
            case "custom" -> new PeriodRange(
                "custom",
                parseDate(req.getParameter("from"), "Fecha inicial no válida."),
                parseDate(req.getParameter("to"), "Fecha final no válida.")
            );
            case "", "30d" -> new PeriodRange(
                "30d",
                today.minusDays(29),
                today
            );
            default -> throw new IllegalArgumentException(
                "El período seleccionado no es válido."
            );
        };
    }

    private Long parseDentist(String raw) {
        String value = clean(raw);
        if (value.isEmpty()) {
            return null;
        }
        try {
            long id = Long.parseLong(value);
            if (id <= 0) {
                throw new NumberFormatException();
            }
            return id;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                "El odontólogo seleccionado no es válido."
            );
        }
    }

    private LocalDate parseDate(String raw, String message) {
        try {
            return LocalDate.parse(clean(raw));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(message);
        }
    }

    private String clean(String raw) {
        return raw == null ? "" : raw.trim();
    }

    private record PeriodRange(
        String period,
        LocalDate from,
        LocalDate to
    ) { }
}
