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
import pe.odontosync.User;
import pe.odontosync.dao.JdbcHorarioDAO;
import pe.odontosync.model.HorarioDetalle;
import pe.odontosync.security.AppLog;
import pe.odontosync.security.AuditLog;
import pe.odontosync.service.HorarioService;

/** CRUD de disponibilidad semanal. Administración edita; Recepción y Odontología consultan. */
@WebServlet("/horarios")
public final class HorarioServlet extends HttpServlet {
    private final pe.odontosync.dao.JdbcAgendaBlockDAO blockDao = new pe.odontosync.dao.JdbcAgendaBlockDAO();
    private final pe.odontosync.service.AgendaBlockService blockService = new pe.odontosync.service.AgendaBlockService(blockDao);
    private final HorarioService service = new HorarioService(new JdbcHorarioDAO());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        User current = currentUser(req, res);
        if (current == null) return;
        try {
            req.setAttribute("user", current);
            req.setAttribute("active", "horarios");
            req.setAttribute("canManageSchedules", service.canManage(current.role()));
            var schedules = service.list(current);
            var dentists = service.dentists(current);
            req.setAttribute("odontologosHorario", dentists);
            boolean personal = current.role() == pe.odontosync.Role.ODONTOLOGO;
            Long selected = null;
            String filter = value(req,"odontologo");
            if (!personal && !filter.isBlank()) {
                long id = parseId(filter);
                if (dentists.stream().noneMatch(d -> d.idOdontologo()==id)) throw new IllegalArgumentException("Odontólogo no encontrado.");
                selected = id;
            }
            if (!personal && selected == null && !dentists.isEmpty()) selected = dentists.get(0).idOdontologo();
            java.time.LocalDate week;
            try { week = (value(req,"semana").isBlank() ? java.time.LocalDate.now() : java.time.LocalDate.parse(value(req,"semana"))).with(java.time.DayOfWeek.MONDAY); }
            catch(java.time.DateTimeException ex) { throw new IllegalArgumentException("Semana no válida."); }
            req.setAttribute("weekStart",week);

            String edit = req.getParameter("editar");
            if (edit != null && !edit.isBlank()) {
                if (!service.canManage(current.role())) {
                    res.sendError(403, "Tu perfil puede consultar horarios, pero no modificarlos.");
                    return;
                }
                HorarioDetalle editSchedule = service.find(current, parseId(edit))
                    .orElseThrow(() -> new IllegalArgumentException("El horario solicitado no existe."));
                req.setAttribute("editSchedule", editSchedule);
                selected = editSchedule.idOdontologo();
            }

            final Long dentistFilter = selected;
            req.setAttribute("selectedDentist", dentistFilter);
            req.setAttribute("horarios", personal ? schedules : schedules.stream().filter(h -> dentistFilter != null && h.idOdontologo()==dentistFilter).toList());
            req.setAttribute("agendaBlocks", personal || dentistFilter != null ? blockDao.list(current.clinicId(), personal ? current.id() : null, dentistFilter, week, week.plusDays(6)) : java.util.List.of());
            HttpSession session = req.getSession(false);
            if (session != null) {
                req.setAttribute("success", session.getAttribute("scheduleSuccess"));
                req.setAttribute("error", session.getAttribute("scheduleError"));
                session.removeAttribute("scheduleSuccess");
                session.removeAttribute("scheduleError");
            }
            req.getRequestDispatcher("/WEB-INF/views/horarios.jsp").forward(req, res);
        } catch (IllegalArgumentException ex) {
            flash(req, "scheduleError", ex.getMessage());
            res.sendRedirect(req.getContextPath() + "/horarios");
        } catch (SQLException ex) {
            AppLog.error("Fallo consultando horarios", ex);
            res.sendError(503, "No se pudo consultar MySQL.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        User current = currentUser(req, res);
        if (current == null) return;
        req.setCharacterEncoding("UTF-8");
        if (!validCsrf(req)) {
            res.sendError(403, "Solicitud rechazada.");
            return;
        }
        if (!service.canManage(current.role())) {
            res.sendError(403, "Solo Administración puede modificar horarios.");
            return;
        }

        try {
            switch (value(req, "accion")) {
                case "crear" -> {
                    long dentistId = parseId(value(req, "id_odontologo"));
                    service.create(
                        current, dentistId, value(req, "dia_semana"),
                        value(req, "hora_inicio"), value(req, "hora_fin"), value(req, "estado")
                    );
                    AuditLog.businessChange(current, "CREATE", "HORARIO_ODONTOLOGO", dentistId);
                    flash(req, "scheduleSuccess", "Horario registrado correctamente.");
                }
                case "actualizar" -> {
                    long id = parseId(value(req, "id_horario"));
                    service.update(
                        current, id, parseId(value(req, "id_odontologo")),
                        value(req, "dia_semana"), value(req, "hora_inicio"), value(req, "hora_fin"), value(req, "estado")
                    );
                    AuditLog.businessChange(current, "UPDATE", "HORARIO", id);
                    flash(req, "scheduleSuccess", "Horario actualizado correctamente.");
                }
                case "estado" -> {
                    long id = parseId(value(req, "id_horario"));
                    service.changeStatus(current, id, value(req, "estado"));
                    AuditLog.businessChange(current, "STATUS_CHANGE", "HORARIO", id);
                    flash(req, "scheduleSuccess", "Estado del horario actualizado.");
                }
                case "bloquear" -> {
                    long dentistId = parseId(value(req,"id_odontologo"));
                    String type=value(req,"tipo");
                    if(!java.util.List.of("dia","parcial").contains(type)) throw new IllegalArgumentException("Tipo de bloqueo no válido.");
                    long id = blockService.create(current, dentistId, value(req,"fecha"), "dia".equals(type), value(req,"hora_inicio"),value(req,"hora_fin"),value(req,"motivo"));
                    AuditLog.businessChange(current,"CREATE","BLOQUEO_AGENDA",id);
                    flash(req,"scheduleSuccess","Bloqueo registrado correctamente.");
                    res.sendRedirect(req.getContextPath()+"/horarios?odontologo="+dentistId+"&semana="+java.time.LocalDate.parse(value(req,"fecha")));
                    return;
                }
                case "cancelar_bloqueo" -> {
                    long id=parseId(value(req,"id_bloqueo"));blockService.cancel(current,id);
                    AuditLog.businessChange(current,"CANCEL","BLOQUEO_AGENDA",id);
                    flash(req,"scheduleSuccess","Bloqueo cancelado. La disponibilidad se ha actualizado.");
                }
                default -> throw new IllegalArgumentException("Acción no válida.");
            }
        } catch (IllegalArgumentException ex) {
            flash(req, "scheduleError", ex.getMessage());
        } catch (SQLException ex) {
            AppLog.error("Fallo guardando CRUD de horarios", ex);
            flash(req, "scheduleError", "No se pudo guardar en MySQL. Verifica los permisos de Horarios y Bloqueos.");
        }
        String target=req.getContextPath()+"/horarios";
        try {
            String filter=value(req,"volver_odontologo"), week=value(req,"volver_semana");
            if(!filter.isBlank()&&!week.isBlank())target += "?odontologo="+parseId(filter)+"&semana="+java.time.LocalDate.parse(week);
        } catch(IllegalArgumentException | java.time.DateTimeException ignored) { }
        res.sendRedirect(target);
    }

    private User currentUser(HttpServletRequest req, HttpServletResponse res) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");
        if (user == null) {
            res.sendRedirect(req.getContextPath() + "/login");
            return null;
        }
        if (!user.role().allows("horarios")) {
            res.sendError(403, "No tienes permiso para acceder a horarios.");
            return null;
        }
        return user;
    }

    private boolean validCsrf(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute("csrf");
        String supplied = req.getParameter("csrf");
        return expected != null && expected.equals(supplied);
    }

    private void flash(HttpServletRequest req, String key, String message) {
        req.getSession().setAttribute(key, message);
    }

    private String value(HttpServletRequest req, String name) {
        return StringUtils.trimToEmpty(req.getParameter(name));
    }

    private long parseId(String raw) {
        try {
            long id = Long.parseLong(raw);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Identificador no válido.");
        }
    }
}
