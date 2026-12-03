package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import org.apache.commons.lang3.StringUtils;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcAgendaDAO;
import pe.odontosync.model.CitaDetalle;
import pe.odontosync.security.AppLog;
import pe.odontosync.security.AuditLog;
import pe.odontosync.service.AgendaService;

/** Agenda funcional: alta, reprogramación, estados, filtros y validación de disponibilidad. */
@WebServlet("/agenda")
public final class AgendaServlet extends HttpServlet {
    private final JdbcAgendaDAO dao = new JdbcAgendaDAO();
    private final AgendaService service = new AgendaService(dao);
    private final pe.odontosync.service.PacienteService patientService =
        new pe.odontosync.service.PacienteService(new pe.odontosync.dao.JdbcPacienteDAO());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        User current = currentUser(req, res);
        if (current == null) return;

        if ("disponibilidad".equals(value(req, "accion"))) {
            availability(req, res, current);
            return;
        }
        try {
            boolean hasFilters = req.getParameterMap().keySet().stream()
                .anyMatch(k -> k.equals("desde") || k.equals("hasta") || k.equals("estado") || k.equals("q"));
            LocalDate today = LocalDate.now();
            LocalDate monday = today.with(java.time.DayOfWeek.MONDAY);
            String from = hasFilters ? value(req, "desde") : monday.toString();
            String to = hasFilters ? value(req, "hasta") : monday.plusDays(6).toString();
            String status = value(req, "estado");
            String query = value(req, "q");

            req.setAttribute("user", current);
            req.setAttribute("active", "agenda");
            req.setAttribute("canScheduleAgenda", service.canSchedule(current.role()));
            var appointments = service.list(current, from, to, status, query);
            String dentistFilter = service.canSchedule(current.role()) ? value(req, "odontologo") : "";
            if (!dentistFilter.isBlank()) {
                long dentistId = parseId(dentistFilter, "odontólogo");
                appointments = appointments.stream().filter(c -> c.idOdontologo() == dentistId).toList();
            }
            req.setAttribute("filterDentist", dentistFilter);
            req.setAttribute("agenda", appointments);
            req.setAttribute("calendarBlocks", dao.calendarBlocks(current.clinicId(),
                current.role() == pe.odontosync.Role.ODONTOLOGO ? current.id() : null,
                dentistFilter.isBlank() ? null : parseId(dentistFilter, "odontólogo"),
                from.isBlank() ? null : LocalDate.parse(from), to.isBlank() ? null : LocalDate.parse(to)));
            // Espacios libres calculados sin filtros de búsqueda/estado para no ocultar ocupaciones.
            boolean scopedCalendar = current.role() == pe.odontosync.Role.ODONTOLOGO || !dentistFilter.isBlank();
            if (scopedCalendar && !from.isBlank() && !to.isBlank()) {
                LocalDate a = LocalDate.parse(from), b = LocalDate.parse(to);
                long days = java.time.temporal.ChronoUnit.DAYS.between(a,b);
                if (days >= 0 && days <= 6) {
                    var scheduleDao = new pe.odontosync.dao.JdbcHorarioDAO();
                    var weekly = current.role() == pe.odontosync.Role.ODONTOLOGO
                        ? scheduleDao.findDetailedByDentistUser(current.clinicId(),current.id())
                        : scheduleDao.findDetailedByClinic(current.clinicId()).stream().filter(h -> h.idOdontologo()==parseId(dentistFilter,"odontólogo")).toList();
                    req.setAttribute("calendarWork",weekly.stream().filter(h -> "ACTIVO".equals(h.estado())).toList());
                    var free = new java.util.ArrayList<pe.odontosync.model.CalendarFree>();
                    if (!weekly.isEmpty()) {
                        long dentistId = weekly.get(0).idOdontologo();
                        var now = java.time.LocalDateTime.now();
                        for (LocalDate date=a; !date.isAfter(b);date=date.plusDays(1)) {
                            if(date.isBefore(now.toLocalDate())) continue;
                            var slots=dao.availability(current.clinicId(),dentistId,null,date,15,null);
                            free.addAll(pe.odontosync.model.CalendarFree.merge(date,slots,now));
                        }
                    }
                    req.setAttribute("calendarFree",free);
                }
            }
            req.setAttribute("agendaStates", service.states());
            req.setAttribute("filterFrom", from);
            req.setAttribute("filterTo", to);
            req.setAttribute("filterStatus", status);
            req.setAttribute("filterQuery", query);

            if (service.canSchedule(current.role())) {
                req.setAttribute("agendaPatients", service.patients(current));
                req.setAttribute("agendaDentists", service.dentists(current));
                req.setAttribute("agendaSpecialties", service.specialties(current));
                req.setAttribute("agendaDentistSpecialtyIds", service.dentistSpecialtyIds(current));
                String patient = value(req, "paciente");
                if (!patient.isBlank()) req.setAttribute("preselectedPatientId", parseId(patient, "paciente"));
            }

            String edit = value(req, "editar");
            if (!edit.isBlank()) {
                if (!service.canSchedule(current.role())) {
                    res.sendError(403, "Tu perfil puede consultar la agenda, pero no reprogramar citas.");
                    return;
                }
                CitaDetalle selected = service.findVisible(current, parseId(edit, "cita"))
                    .orElseThrow(() -> new IllegalArgumentException("La cita solicitada no existe."));
                if (!java.util.List.of("PENDIENTE", "CONFIRMADA").contains(selected.estado())) {
                    throw new IllegalArgumentException("Solo se pueden reprogramar citas pendientes o confirmadas.");
                }
                req.setAttribute("editAppointment", selected);
            }

            HttpSession session = req.getSession(false);
            if (session != null) {
                req.setAttribute("success", session.getAttribute("agendaSuccess"));
                req.setAttribute("error", session.getAttribute("agendaError"));
                session.removeAttribute("agendaSuccess");
                session.removeAttribute("agendaError");
            }
            req.getRequestDispatcher("/WEB-INF/views/agenda.jsp").forward(req, res);
        } catch (IllegalArgumentException ex) {
            flash(req, "agendaError", ex.getMessage());
            res.sendRedirect(req.getContextPath() + "/agenda");
        } catch (SQLException ex) {
            AppLog.error("Fallo consultando agenda", ex);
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

        if ("crear_paciente".equals(value(req, "accion"))) {
            createPatient(req, res, current);
            return;
        }
        try {
            switch (value(req, "accion")) {
                case "crear" -> {
                    long id = service.create(
                        current,
                        parseId(value(req, "id_paciente"), "paciente"),
                        parseId(value(req, "id_odontologo"), "odontólogo"),
                        value(req, "id_especialidad"), value(req, "fecha"),
                        value(req, "hora_inicio"), value(req, "hora_fin"),
                        value(req, "motivo"), value(req, "observaciones")
                    );
                    AuditLog.businessChange(current, "CREATE", "CITA", id);
                    pe.odontosync.service.HeartTelemetry.outcome(req,true);
                    flash(req, "agendaSuccess", "Cita registrada correctamente con estado PENDIENTE.");
                    res.sendRedirect(req.getContextPath() + "/agenda?desde=" + value(req,"fecha") + "&hasta=" + value(req,"fecha") + "&vista=day&dia=" + value(req,"fecha"));
                    return;
                }
                case "actualizar" -> {
                    long id = parseId(value(req, "id_cita"), "cita");
                    service.update(
                        current, id,
                        parseId(value(req, "id_paciente"), "paciente"),
                        parseId(value(req, "id_odontologo"), "odontólogo"),
                        value(req, "id_especialidad"), value(req, "fecha"),
                        value(req, "hora_inicio"), value(req, "hora_fin"),
                        value(req, "motivo"), value(req, "observaciones")
                    );
                    AuditLog.businessChange(current, "UPDATE", "CITA", id);
                    flash(req, "agendaSuccess", "Cita reprogramada correctamente.");
                }
                case "estado" -> {
                    long id = parseId(value(req, "id_cita"), "cita");
                    service.changeStatus(current, id, value(req, "estado"));
                    AuditLog.businessChange(current, "STATUS_CHANGE", "CITA", id);
                    flash(req, "agendaSuccess", "Estado de la cita actualizado correctamente.");
                }
                default -> throw new IllegalArgumentException("Acción de agenda no válida.");
            }
        } catch (IllegalArgumentException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            flash(req, "agendaError", ex.getMessage());
        } catch (SQLException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            AppLog.error("Fallo guardando agenda", ex);
            String sqlState = ex.getSQLState();
            String message;
            if ("45000".equals(sqlState)) {
                message = "El horario dejó de estar disponible. Actualiza la disponibilidad y selecciona otro horario.";
            } else if ("23000".equals(sqlState)) {
                message = "No se pudo guardar la cita por una relación inválida. Verifica paciente, odontólogo y especialidad.";
            } else if (sqlState != null && sqlState.startsWith("42")) {
                message = "No se pudo guardar la cita por un error interno de consulta SQL. Revisa el log de Tomcat.";
            } else if (sqlState != null && sqlState.startsWith("28")) {
                message = "MySQL rechazó las credenciales o permisos de la aplicación.";
            } else if (sqlState != null && sqlState.startsWith("08")) {
                message = "No se pudo conectar con MySQL. Verifica que el servidor esté disponible.";
            } else {
                message = "No se pudo guardar la cita por un error de base de datos. Revisa el log de Tomcat.";
            }
            flash(req, "agendaError", message);
        }
        res.sendRedirect(req.getContextPath() + "/agenda");
    }

    private void availability(HttpServletRequest req, HttpServletResponse res, User current) throws IOException {
        if (!service.canSchedule(current.role())) { res.sendError(403); return; }
        res.setHeader("Cache-Control", "no-store");
        res.setContentType("text/plain;charset=UTF-8");
        try {
            long dentistId = parseId(value(req, "id_odontologo"), "odontólogo");
            String rawPatient = value(req, "id_paciente"), rawEdit = value(req, "id_cita");
            Long patientId = rawPatient.isBlank() ? null : parseId(rawPatient, "paciente");
            Long exclude = rawEdit.isBlank() ? null : parseId(rawEdit, "cita");
            LocalDate date = LocalDate.parse(value(req, "fecha"));
            int minutes = Integer.parseInt(value(req, "duracion"));
            if (date.isBefore(LocalDate.now()) || minutes < 15 || minutes > 240
                || !dao.dentistIsActive(current.clinicId(), dentistId)
                || (patientId != null && !dao.patientIsActive(current.clinicId(), patientId))) {
                throw new IllegalArgumentException("Selecciona una fecha y datos activos de tu clínica.");
            }
            if (exclude != null) {
                var existing = service.findVisible(current, exclude).orElseThrow(() -> new IllegalArgumentException("Cita no disponible."));
                if (!java.util.List.of("PENDIENTE", "CONFIRMADA").contains(existing.estado()))
                    throw new IllegalArgumentException("Cita no reprogramable.");
            }
            var slots = dao.availability(current.clinicId(), dentistId, patientId, date, minutes, exclude);
            for (var slot : slots) res.getWriter().println(slot.start() + "," + slot.end() + "," + slot.status());
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            res.setStatus(400); res.getWriter().print("Verifica la fecha, duración, paciente y odontólogo.");
        } catch (SQLException ex) {
            AppLog.error("Fallo consultando disponibilidad", ex);
            res.setStatus(503); res.getWriter().print("No se pudo consultar la disponibilidad.");
        }
    }

    private void createPatient(HttpServletRequest req, HttpServletResponse res, User current) throws IOException {
        if (!service.canSchedule(current.role())) { res.sendError(403); return; }
        res.setHeader("Cache-Control", "no-store");
        res.setContentType("text/plain;charset=UTF-8");
        try {
            long id = patientService.create(current, value(req,"tipo_documento"), value(req,"numero_documento"),
                value(req,"nombres"), value(req,"apellidos"), value(req,"fecha_nacimiento"), value(req,"sexo"),
                value(req,"direccion"), value(req,"telefono"), value(req,"correo"), value(req,"ocupacion"),
                value(req,"contacto_emergencia"), value(req,"telefono_emergencia"), "ACTIVO");
            AuditLog.businessChange(current,"CREATE","PACIENTE",id);
            pe.odontosync.service.HeartTelemetry.outcome(req,true);
            res.setStatus(201); res.getWriter().print(id);
        } catch (IllegalArgumentException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            res.setStatus(400); res.getWriter().print(ex.getMessage());
        } catch (SQLException ex) {
            pe.odontosync.service.HeartTelemetry.outcome(req,false);
            AppLog.error("Fallo creando paciente desde agenda",ex);
            res.setStatus("23000".equals(ex.getSQLState()) ? 409 : 503);
            res.getWriter().print("No se pudo registrar el paciente. Verifica si el documento ya existe.");
        }
    }

    private User currentUser(HttpServletRequest req, HttpServletResponse res) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");
        if (user == null) {
            res.sendRedirect(req.getContextPath() + "/login");
            return null;
        }
        if (!user.role().allows("agenda")) {
            res.sendError(403, "No tienes permiso para acceder a la agenda.");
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

    private long parseId(String raw, String label) {
        try {
            long id = Long.parseLong(raw);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Identificador de " + label + " no válido.");
        }
    }
}
