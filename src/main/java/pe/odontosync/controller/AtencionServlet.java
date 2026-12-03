package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import org.apache.commons.lang3.StringUtils;
import pe.odontosync.Role;
import pe.odontosync.config.RadiografiaConfig;
import pe.odontosync.service.HistoriaClinicaService;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcClinicaAtencionDAO;
import pe.odontosync.dao.JdbcRecetaDAO;
import pe.odontosync.dao.JdbcPacienteDAO;
import pe.odontosync.service.RecetaService;
import pe.odontosync.service.PacienteService;
import pe.odontosync.model.AtencionCitaDetalle;
import pe.odontosync.security.AuditLog;
import pe.odontosync.security.AppLog;
import pe.odontosync.service.AtencionClinicaService;

/** Registra la atención clínica de una cita confirmada. */
@WebServlet("/atencion")
public final class AtencionServlet extends HttpServlet {
    private final AtencionClinicaService service = new AtencionClinicaService(new JdbcClinicaAtencionDAO());

    private final HistoriaClinicaService histories = new HistoriaClinicaService(new JdbcClinicaAtencionDAO());
    private final RecetaService recipes = new RecetaService(new JdbcRecetaDAO());
    private final PacienteService patients = new PacienteService(new JdbcPacienteDAO());

    private void loadRecipes(HttpServletRequest req, User current, AtencionCitaDetalle appointment) throws SQLException {
        if ("ATENDIDA".equals(appointment.estadoCita()) && appointment.consulta().isPresent()) {
            req.setAttribute("patientRecipes", recipes.historyForAppointment(current, appointment.idPaciente(), appointment.idCita()));
            req.setAttribute("recipePatient", patients.findVisible(current, appointment.idPaciente()).orElse(null));
        }
    }

    private void loadClinicalContext(HttpServletRequest req, User current, AtencionCitaDetalle appointment) {
        long patientId = appointment.idPaciente(); // Never accept a separate patient identifier from the request.
        try {
            req.setAttribute("attentionHistory", histories.load(current, patientId));
        } catch (SQLException | IllegalArgumentException ex) {
            AppLog.error("Fallo consultando historia desde atención", ex);
        }
        try {
            req.setAttribute("attentionPriorRecipes", recipes.historyForPatient(current, patientId).stream()
                .filter(recipe -> recipe.idCita() != appointment.idCita()).toList());
        } catch (SQLException | IllegalArgumentException ex) {
            AppLog.error("Fallo consultando recetas anteriores desde atención", ex);
        }
        try {
            req.setAttribute("attentionRadiographs", RadiografiaConfig.service().historyForPatient(current, patientId));
            AuditLog.businessChange(current, "LIST", "RADIOGRAFIAS_PACIENTE", patientId);
        } catch (SQLException | IllegalArgumentException | IllegalStateException ex) {
            AppLog.error("Fallo consultando radiografías desde atención", ex);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        User current = currentDentist(req, res);
        if (current == null) return;
        try {
            long appointmentId = parseId(value(req, "id"), "cita");
            AtencionCitaDetalle appointment = service.load(current, appointmentId);
            req.setAttribute("user", current);
            req.setAttribute("active", "agenda");
            req.setAttribute("attention", appointment);
            loadRecipes(req, current, appointment);
            loadClinicalContext(req, current, appointment);
            res.setHeader("Cache-Control", "no-store");
            HttpSession session = req.getSession(false);
            if (session != null) {
                req.setAttribute("success", session.getAttribute("attentionSuccess"));
                req.setAttribute("error", session.getAttribute("attentionError"));
                session.removeAttribute("attentionSuccess");
                session.removeAttribute("attentionError");
                if (Long.valueOf(appointmentId).equals(session.getAttribute("attentionSavedId"))) {
                    req.setAttribute("attentionSaved", Boolean.TRUE);
                    session.removeAttribute("attentionSavedId");
                }
            }
            req.getRequestDispatcher("/WEB-INF/views/atencion.jsp").forward(req, res);
        } catch (IllegalArgumentException ex) {
            flash(req, "agendaError", ex.getMessage());
            res.sendRedirect(req.getContextPath() + "/agenda");
        } catch (SQLException ex) {
            AppLog.error("Fallo consultando atención clínica", ex);
            res.sendError(503, "No se pudo consultar la información clínica en MySQL.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        User current = currentDentist(req, res);
        if (current == null) return;
        req.setCharacterEncoding("UTF-8");
        if (!validCsrf(req)) {
            res.sendError(403, "Solicitud rechazada.");
            return;
        }
        if ("receta".equals(value(req, "accion"))) {
            emitRecipe(req, res, current);
            return;
        }
        long appointmentId;
        try {
            appointmentId = parseId(value(req, "id_cita"), "cita");
            long consultationId = service.save(
                current, appointmentId, value(req, "motivo_consulta"), value(req, "diagnostico"),
                value(req, "tratamiento"), value(req, "observaciones"), value(req, "recomendaciones")
            );
            AuditLog.clinicalAttentionSaved(current, appointmentId, consultationId);
                    pe.odontosync.service.HeartTelemetry.outcome(req,true);
            req.getSession().setAttribute("attentionSavedId", appointmentId);
            flash(req, "attentionSuccess", "Atención clínica guardada. La cita quedó en estado ATENDIDA y la historia del paciente fue actualizada.");
        } catch (IllegalArgumentException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            appointmentId = safeId(value(req, "id_cita"));
            flash(req, "attentionError", ex.getMessage());
        } catch (SQLException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            appointmentId = safeId(value(req, "id_cita"));
            AppLog.error("Fallo guardando atención clínica", ex);
            flash(req, "attentionError", friendlySqlError(ex));
        }
        if (appointmentId > 0) res.sendRedirect(req.getContextPath() + "/atencion?id=" + appointmentId);
        else res.sendRedirect(req.getContextPath() + "/agenda");
    }

    private void emitRecipe(HttpServletRequest req, HttpServletResponse res, User current)
        throws ServletException, IOException {
        long id = safeId(value(req, "id_cita"));
        RecetaFormData draft = null;
        AtencionCitaDetalle appointment = null;
        try {
            appointment = service.load(current, id);
            if (!"ATENDIDA".equals(appointment.estadoCita()) || appointment.consulta().isEmpty()) {
                throw new IllegalArgumentException("Primero registra la atención de la cita.");
            }
            draft = RecetaFormData.parse(req::getParameterValues);
            long recipeId = recipes.createStructured(current, appointment.idPaciente(), id, draft.items(), draft.general());
            AuditLog.businessChange(current, "CREATE", "RECETA", recipeId);
            flash(req, "attentionSuccess", "Receta médica emitida correctamente.");
        } catch (IllegalArgumentException ex) {
            if (appointment != null && draft != null) {
                try {
                    req.setAttribute("user", current);
                    req.setAttribute("active", "agenda");
                    req.setAttribute("attention", appointment);
                    loadRecipes(req, current, appointment);
                    loadClinicalContext(req, current, appointment);
                    req.setAttribute("recipeDraftItems", draft.items());
                    req.setAttribute("recipeDraftGeneral", draft.general());
                    req.setAttribute("recipeDraftError", ex.getMessage());
                    res.setHeader("Cache-Control", "no-store");
                    req.getRequestDispatcher("/WEB-INF/views/atencion.jsp").forward(req, res);
                    return;
                } catch (SQLException loadError) {
                    AppLog.error("Fallo recargando atención", loadError);
                }
            }
            flash(req, "attentionError", ex.getMessage());
        } catch (SQLException ex) {
            AppLog.error("Fallo emitiendo receta desde atención", ex);
            flash(req, "attentionError", "No se pudo emitir la receta. Verifica el listado antes de reintentar.");
        }
        res.sendRedirect(req.getContextPath() + (id > 0 ? "/atencion?id=" + id : "/agenda"));
    }

    private String friendlySqlError(SQLException ex) {
        String state = ex.getSQLState();
        String message = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
        if ((state != null && state.startsWith("28")) || message.contains("denied to user") || message.contains("command denied")) {
            return "MySQL rechazó los permisos para guardar información clínica. Ejecuta permisos_atencion_historia.sql.";
        }
        if ("45000".equals(state)) {
            return ex.getMessage();
        }
        if (state != null && state.startsWith("23")) {
            return "No se pudo guardar la atención por una relación de datos inválida. Verifica la cita y vuelve a intentarlo.";
        }
        return "No se pudo guardar la atención clínica por un error de base de datos. Revisa el log de Tomcat si el problema continúa.";
    }

    private User currentDentist(HttpServletRequest req, HttpServletResponse res) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");
        if (user == null) {
            res.sendRedirect(req.getContextPath() + "/login");
            return null;
        }
        if (user.role() != Role.ODONTOLOGO) {
            res.sendError(403, "Solo el odontólogo puede registrar la atención clínica.");
            return null;
        }
        return user;
    }

    private boolean validCsrf(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute("csrf");
        return expected != null && expected.equals(req.getParameter("csrf"));
    }

    private String value(HttpServletRequest req, String name) {
        return StringUtils.trimToEmpty(req.getParameter(name));
    }

    private long parseId(String raw, String label) {
        try {
            long id = Long.parseLong(raw);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Identificador de " + label + " no válido.");
        }
    }

    private long safeId(String raw) {
        try { return Long.parseLong(raw); } catch (Exception ignored) { return 0; }
    }

    private void flash(HttpServletRequest req, String key, String message) {
        req.getSession().setAttribute(key, message);
    }
}
