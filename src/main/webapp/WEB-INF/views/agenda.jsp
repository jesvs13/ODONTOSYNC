<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List,java.util.Map,java.time.LocalDate,pe.odontosync.Role,pe.odontosync.model.*" %>
<%@ include file="layout-top.jspf" %>
<link rel="stylesheet" href="<%= Html.escape(base) %>/css/agenda-ui.css?v=20261130-p97">
<%
List<CitaDetalle> appointments = (List<CitaDetalle>) request.getAttribute("agenda");
List<PacienteOpcion> patients = (List<PacienteOpcion>) request.getAttribute("agendaPatients");
List<OdontologoOpcion> dentists = (List<OdontologoOpcion>) request.getAttribute("agendaDentists");
List<EspecialidadOpcion> specialties = (List<EspecialidadOpcion>) request.getAttribute("agendaSpecialties");
Map<Long,List<Long>> dentistSpecialtyIds = (Map<Long,List<Long>>) request.getAttribute("agendaDentistSpecialtyIds");
List<CitaEstadoOpcion> states = (List<CitaEstadoOpcion>) request.getAttribute("agendaStates");
CitaDetalle edit = (CitaDetalle) request.getAttribute("editAppointment");
Long preselectedPatientId = (Long) request.getAttribute("preselectedPatientId");
String success = (String) request.getAttribute("success");
String error = (String) request.getAttribute("error");
String filterFrom = (String) request.getAttribute("filterFrom");
String filterTo = (String) request.getAttribute("filterTo");
String filterStatus = (String) request.getAttribute("filterStatus");
String filterQuery = (String) request.getAttribute("filterQuery");
String filterDentist = (String) request.getAttribute("filterDentist");
List<pe.odontosync.dao.JdbcAgendaDAO.CalendarBlock> calendarBlocks = (List<pe.odontosync.dao.JdbcAgendaDAO.CalendarBlock>) request.getAttribute("calendarBlocks");
List<HorarioDetalle> calendarWork = (List<HorarioDetalle>) request.getAttribute("calendarWork");
List<CalendarFree> calendarFree = (List<CalendarFree>) request.getAttribute("calendarFree");
boolean canSchedule = Boolean.TRUE.equals(request.getAttribute("canScheduleAgenda"));
boolean editing = edit != null;
boolean autoOpenEditor = editing || preselectedPatientId != null;

int pending = 0, confirmed = 0, attended = 0, cancelled = 0;
if (appointments != null) for (CitaDetalle x : appointments) {
  if ("PENDIENTE".equals(x.estado())) pending++;
  else if ("CONFIRMADA".equals(x.estado())) confirmed++;
  else if ("ATENDIDA".equals(x.estado())) attended++;
  else if ("CANCELADA".equals(x.estado()) || "NO_ASISTIO".equals(x.estado())) cancelled++;
}
%>

<div class="page-heading agenda-page-heading">
  <div>
    <h1><%= user.role() == Role.ODONTOLOGO ? "Mis citas" : "Agenda" %></h1>
    <p><%= canSchedule ? "Programa, confirma, reprograma y controla las citas de la clínica." : "Consulta tus citas y registra el resultado de las atenciones confirmadas." %></p>
  </div>

  <% if (canSchedule) { %>
  <div class="agenda-heading-actions">
    <a class="btn secondary" href="<%= Html.escape(base) %>/horarios">Consultar horarios</a>
    <% if (editing) { %>
      <a class="btn primary" href="<%= Html.escape(base) %>/agenda">+ Nueva cita</a>
    <% } else { %>
      <button class="btn primary" type="button" data-open-agenda-editor>+ Nueva cita</button>
    <% } %>
  </div>
  <% } %>
</div>

<% if (success != null) { %><div class="alert success"><%= Html.escape(success) %></div><% } %>
<% if (error != null) { %><div class="alert danger"><%= Html.escape(error) %></div><% } %>

<section class="agenda-summary agenda-summary-compact">
  <div><span>Resultados</span><strong><%= appointments == null ? 0 : appointments.size() %></strong></div>
  <div><span>Pendientes</span><strong><%= pending %></strong></div>
  <div><span>Confirmadas</span><strong><%= confirmed %></strong></div>
  <div><span>Atendidas</span><strong><%= attended %></strong></div>
  <div><span>Cerradas</span><strong><%= cancelled %></strong></div>
</section>

<section class="agenda-filter-card agenda-filter-card-compact">
  <form class="agenda-filters <%= canSchedule ? "agenda-filters-dentist" : "" %>" action="<%= Html.escape(base) %>/agenda" method="get">
    <label>Desde
      <input type="date" name="desde" value="<%= Html.escape(filterFrom == null ? "" : filterFrom) %>">
    </label>
    <label>Hasta
      <input type="date" name="hasta" value="<%= Html.escape(filterTo == null ? "" : filterTo) %>">
    </label>
    <label>Estado
      <select name="estado">
        <option value="">Todos</option>
        <% if (states != null) for (CitaEstadoOpcion st : states) { %>
          <option value="<%= Html.escape(st.nombre()) %>" <%= st.nombre().equals(filterStatus) ? "selected" : "" %>>
            <%= Html.escape(st.nombre().replace('_',' ')) %>
          </option>
        <% } %>
      </select>
    </label>
    <% if (canSchedule) { %>
    <label>Odontólogo
      <select name="odontologo"><option value="">Todos</option>
        <% if (dentists != null) for (OdontologoOpcion d : dentists) { %>
        <option value="<%= d.idOdontologo() %>" <%= String.valueOf(d.idOdontologo()).equals(filterDentist) ? "selected" : "" %>><%= Html.escape(d.nombre()) %></option>
        <% } %>
      </select>
    </label>
    <% } %>
    <label class="agenda-query">Buscar
      <input name="q" maxlength="80"
             value="<%= Html.escape(filterQuery == null ? "" : filterQuery) %>"
             placeholder="Paciente, DNI, odontólogo o motivo">
    </label>
    <div class="agenda-filter-actions">
      <button class="btn primary" type="submit">Aplicar</button>
      <a class="btn secondary" href="<%= Html.escape(base) %>/agenda?desde=&hasta=&estado=&q=">Ver todo</a>
    </div>
  </form>
</section>

<section class="table-card agenda-calendar" data-calendar data-work-known="<%= calendarWork != null %>" data-personal="<%= user.role() == Role.ODONTOLOGO %>" data-today="<%= LocalDate.now() %>" data-from="<%= Html.escape(filterFrom) %>" data-to="<%= Html.escape(filterTo) %>" data-base="<%= Html.escape(base) %>">
  <div class="calendar-toolbar">
    <div class="calendar-nav"><button type="button" class="btn secondary" data-cal-prev aria-label="Período anterior">‹</button><button type="button" class="btn secondary" data-cal-today>Hoy</button><button type="button" class="btn secondary" data-cal-next aria-label="Período siguiente">›</button><strong data-cal-title></strong></div>
    <div class="calendar-views" aria-label="Vista del calendario">
      <button type="button" class="btn secondary" data-cal-view="day">Día</button><button type="button" class="btn secondary" data-cal-view="week">Semana</button><button type="button" class="btn secondary" data-cal-view="month">Mes</button><button type="button" class="btn secondary" data-cal-view="list">Lista</button>
    </div>
  </div>
  <p class="calendar-legend"><span class="appointment-status status-pendiente">Pendiente</span> <span class="appointment-status status-confirmada">Confirmada</span> <span class="appointment-status status-atendida">Atendida</span> <span class="appointment-status status-cancelada">Cancelada</span> <span class="appointment-status status-no_asistio">No asistió</span> <span class="appointment-status status-bloqueado">Bloqueado</span></p>
  <p data-cal-note class="table-secondary"></p>
  <div data-cal-grid></div>
  <% if(calendarWork != null) { %><div class="calendar-work-legend"><span class="work-free-key">Libre (intervalos de 15 min)</span><span class="work-active-key">Jornada activa</span><span class="work-off-key">Fuera de jornada</span></div><% } %>
  <div hidden data-calendar-work>
  <% if(calendarWork != null) for(var h:calendarWork) { %><span data-work-day="<%= h.diaSemana() %>" data-work-start="<%= h.horaInicio() %>" data-work-end="<%= h.horaFin() %>"></span><% } %>
  <% if(calendarFree != null) for(var f:calendarFree) { %><span data-free-date="<%= f.date() %>" data-free-start="<%= f.start() %>" data-free-end="<%= f.end() %>"></span><% } %>
  </div>
  <div hidden data-calendar-blocks>
  <% if (calendarBlocks != null) for (var b : calendarBlocks) { %>
    <span data-block-date="<%= b.date() %>" data-block-start="<%= b.start() == null ? "" : b.start() %>" data-block-end="<%= b.end() == null ? "" : b.end() %>" data-block-dentist="<%= Html.escape(b.dentist()) %>"></span>
  <% } %>
  </div>
</section>
<dialog class="crud-card crud-dialog agenda-dialog calendar-detail-dialog" data-cal-detail aria-labelledby="cal-detail-title">
  <div class="crud-head"><h2 id="cal-detail-title">Detalle de cita</h2><button class="btn secondary" type="button" data-cal-close>Cerrar</button></div>
  <div data-cal-data></div><div class="calendar-detail-actions" data-cal-actions></div>
</dialog>
<section class="table-card crud-list agenda-list agenda-list-compact" data-cal-list>
  <div class="table-top agenda-table-top">
    <div>
      <h2><%= user.role() == Role.ODONTOLOGO ? "Agenda personal" : "Citas de la clínica" %></h2>
      <span><%= canSchedule ? "Programa y administra las citas sin perder de vista el listado." : "Solo se muestran las citas asociadas a tu cuenta de odontólogo." %></span>
    </div>
    <% if (canSchedule && !editing) { %>
      <button class="btn tiny primary" type="button" data-open-agenda-editor>+ Nueva cita</button>
    <% } %>
  </div>

  <div class="table-scroll agenda-table-scroll">
    <table class="agenda-table">
      <thead>
        <tr>
          <th>Fecha / hora</th>
          <th>Paciente</th>
          <% if (user.role() != Role.ODONTOLOGO) { %><th>Odontólogo</th><% } %>
          <th>Motivo</th>
          <th>Estado</th>
          <th>Acciones</th>
        </tr>
      </thead>
      <tbody>
      <% if (appointments != null) for (CitaDetalle c : appointments) { %>
        <tr data-cita="<%= c.idCita() %>" data-date="<%= c.fecha() %>" data-start="<%= c.horaInicio() %>" data-end="<%= c.horaFin() %>" data-patient="<%= Html.escape(c.paciente()) %>" data-dentist="<%= Html.escape(c.odontologo()) %>" data-patient-id="<%= c.idPaciente() %>" data-specialty="<%= Html.escape(c.especialidad()) %>" data-reason="<%= Html.escape(c.motivo()) %>" data-state="<%= Html.escape(c.estado()) %>">
          <td>
            <strong><%= c.fecha() %></strong><br>
            <small class="table-secondary"><%= c.horaInicio() %> - <%= c.horaFin() %></small>
          </td>
          <td>
            <strong><%= Html.escape(c.paciente()) %></strong><br>
            <small class="table-secondary"><%= Html.escape(c.documento()) %></small>
          </td>
          <% if (user.role() != Role.ODONTOLOGO) { %>
          <td>
            <%= Html.escape(c.odontologo()) %><br>
            <small class="table-secondary"><%= Html.escape(c.especialidad().isBlank() ? "Sin especialidad indicada" : c.especialidad()) %></small>
          </td>
          <% } %>
          <td><%= Html.escape(c.motivo().isBlank() ? "—" : c.motivo()) %></td>
          <td>
            <span class="appointment-status status-<%= c.estado().toLowerCase() %>">
              <%= Html.escape(c.estado().replace('_',' ')) %>
            </span>
          </td>
          <td>
            <div class="row-actions agenda-actions">
              <% if (canSchedule && ("PENDIENTE".equals(c.estado()) || "CONFIRMADA".equals(c.estado()))) { %>
                <a class="btn tiny secondary" href="<%= Html.escape(base) %>/agenda?editar=<%= c.idCita() %>">Editar</a>
              <% } %>

              <% if ("PENDIENTE".equals(c.estado()) && canSchedule) { %>
                <form action="<%= Html.escape(base) %>/agenda" method="post">
                  <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
                  <input type="hidden" name="accion" value="estado">
                  <input type="hidden" name="id_cita" value="<%= c.idCita() %>">
                  <input type="hidden" name="estado" value="CONFIRMADA">
                  <button class="btn tiny success-btn" type="submit">Confirmar</button>
                </form>
                <form action="<%= Html.escape(base) %>/agenda" method="post">
                  <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
                  <input type="hidden" name="accion" value="estado">
                  <input type="hidden" name="id_cita" value="<%= c.idCita() %>">
                  <input type="hidden" name="estado" value="CANCELADA">
                  <button class="btn tiny danger-btn" type="submit">Cancelar</button>
                </form>
              <% } %>

              <% if ("CONFIRMADA".equals(c.estado())) { %>
                <% if (user.role() == Role.ODONTOLOGO) { %>
                  <a class="btn tiny success-btn" href="<%= Html.escape(base) %>/atencion?id=<%= c.idCita() %>">Atender</a>
                <% } %>
                <form action="<%= Html.escape(base) %>/agenda" method="post">
                  <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
                  <input type="hidden" name="accion" value="estado">
                  <input type="hidden" name="id_cita" value="<%= c.idCita() %>">
                  <input type="hidden" name="estado" value="NO_ASISTIO">
                  <button class="btn tiny secondary" type="submit">No asistió</button>
                </form>
                <% if (canSchedule) { %>
                  <form action="<%= Html.escape(base) %>/agenda" method="post">
                    <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
                    <input type="hidden" name="accion" value="estado">
                    <input type="hidden" name="id_cita" value="<%= c.idCita() %>">
                    <input type="hidden" name="estado" value="CANCELADA">
                    <button class="btn tiny danger-btn" type="submit">Cancelar</button>
                  </form>
                <% } %>
              <% } %>

              <% if ("ATENDIDA".equals(c.estado()) && user.role() == Role.ODONTOLOGO) { %>
                <a class="btn tiny secondary" href="<%= Html.escape(base) %>/atencion?id=<%= c.idCita() %>">Ver atención</a>
                <a class="btn tiny secondary" href="<%= Html.escape(base) %>/historias?paciente=<%= c.idPaciente() %>">Historia clínica</a>
              <% } %>

              <% if ("CANCELADA".equals(c.estado()) || "NO_ASISTIO".equals(c.estado())) { %>
                <span class="closed-label">Cita cerrada</span>
              <% } %>
            </div>
          </td>
        </tr>
      <% } %>

      <% if (appointments == null || appointments.isEmpty()) { %>
        <tr>
          <td colspan="<%= user.role() == Role.ODONTOLOGO ? 5 : 6 %>" class="empty">
            No hay citas que coincidan con los filtros.
          </td>
        </tr>
      <% } %>
      </tbody>
    </table>
  </div>
</section>

<% if (canSchedule) { %>
<dialog class="crud-card crud-dialog agenda-dialog"
        data-agenda-dialog aria-labelledby="agenda-editor-title"
        data-auto-open="<%= autoOpenEditor %>">
  <div class="crud-head agenda-dialog-head">
    <div>
      <span class="agenda-dialog-eyebrow">AGENDA</span>
      <h2 id="agenda-editor-title"><%= editing ? "Reprogramar / editar cita" : "Registrar nueva cita" %></h2>
      <p>OdontoSync valida horario del odontólogo, bloqueos y cruces con otras citas.</p>
    </div>
    <div class="crud-head-actions">
      <a class="btn secondary" href="<%= Html.escape(base) %>/horarios" data-editor-schedules target="_blank" rel="noopener" title="Consultar horarios en otra pestaña sin cerrar la cita">Horarios</a>
      <a class="btn secondary" href="<%= Html.escape(base) %>/agenda">Cerrar</a>
    </div>
  </div>

  <form class="crud-form agenda-form" action="<%= Html.escape(base) %>/agenda" method="post" autocomplete="off">
    <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
    <input type="hidden" name="accion" value="<%= editing ? "actualizar" : "crear" %>">
    <% if (editing) { %><input type="hidden" name="id_cita" value="<%= edit.idCita() %>"><% } %>

    <div class="agenda-editor-body">
    <section class="agenda-editor-section span-2 patient-section">
      <div class="agenda-section-heading"><div><h3>1. Paciente existente</h3><p>Busca y selecciona la ficha del paciente.</p></div>
      <% if (!editing) { %><button type="button" class="btn secondary" data-open-new-patient>+ Nuevo paciente</button><% } %></div>
      <div class="agenda-fields">
    <label>Buscar por nombre o documento
      <input id="agenda-patient-search" type="search" placeholder="Nombre o DNI" autocomplete="off">
    </label>
    <label>Paciente
      <select id="agenda-patient" name="id_paciente" required>
        <option value="">Selecciona un paciente</option>
        <% if (patients != null) for (PacienteOpcion p : patients) {
             boolean selected = editing ? edit.idPaciente() == p.idPaciente() : preselectedPatientId != null && preselectedPatientId == p.idPaciente(); %>
          <option value="<%= p.idPaciente() %>" <%= selected ? "selected" : "" %>>
            <%= Html.escape(p.nombre()) %> · <%= Html.escape(p.documento()) %>
          </option>
        <% } %>
      </select>
    </label>
      </div>
      <% if (!editing) { %><small data-patient-feedback role="status"></small><% } %>
    </section>
    <section class="agenda-editor-section span-2">
      <div class="agenda-section-heading"><div><h3>2. Profesional y fecha</h3><p>Selecciona el odontólogo, la fecha y la duración.</p></div></div>
      <div class="agenda-fields">
    <label>Odontólogo
      <select id="agenda-dentist" name="id_odontologo" required>
        <option value="">Selecciona un odontólogo</option>
        <% if (dentists != null) for (OdontologoOpcion d : dentists) {
             boolean selected = editing && edit.idOdontologo() == d.idOdontologo();
             List<Long> assignedIds = dentistSpecialtyIds == null ? null : dentistSpecialtyIds.get(d.idOdontologo());
             StringBuilder specialtyIds = new StringBuilder();
             if (assignedIds != null) for (Long sid : assignedIds) {
               if (specialtyIds.length() > 0) specialtyIds.append(",");
               specialtyIds.append(sid);
             }
        %>
          <option value="<%= d.idOdontologo() %>"
                  data-specialties="<%= specialtyIds %>"
                  <%= selected ? "selected" : "" %>>
            <%= Html.escape(d.nombre()) %>
          </option>
        <% } %>
      </select>
    </label>

    <label>Especialidad <small>(opcional)</small>
      <select id="agenda-specialty" name="id_especialidad"
              data-original-patient="<%= editing ? edit.idPaciente() : "" %>"
              data-original-dentist="<%= editing ? edit.idOdontologo() : "" %>"
              data-original-specialty="<%= editing && edit.idEspecialidad() != null ? edit.idEspecialidad() : "" %>"
              data-original-label="<%= Html.escape(editing ? edit.especialidad() : "") %>">
        <option value="">Sin especificar</option>
        <% if (specialties != null) for (EspecialidadOpcion sp : specialties) {
             boolean selected = editing && edit.idEspecialidad() != null && edit.idEspecialidad() == sp.id(); %>
          <option value="<%= sp.id() %>" <%= selected ? "selected" : "" %>>
            <%= Html.escape(sp.nombre()) %>
          </option>
        <% }
           if (editing && edit.idEspecialidad() != null && (specialties == null || specialties.stream().noneMatch(sp -> edit.idEspecialidad().equals(sp.id())))) { %>
          <option value="<%= edit.idEspecialidad() %>" data-retained="true" selected><%= Html.escape(edit.especialidad()) %> · Asignación anterior</option>
        <% } %>
      </select>
      <small id="agenda-specialty-help">Primero selecciona un odontólogo. Solo se mostrarán sus especialidades activas en esta clínica.</small>
    </label>

    <label>Fecha
      <input type="date" name="fecha" min="<%= LocalDate.now() %>" required
             value="<%= editing ? edit.fecha() : LocalDate.now() %>">
    </label>

    <label>Duración (minutos)
      <input type="number" min="15" max="240" step="1" required value="<%= editing ? java.time.Duration.between(edit.horaInicio(), edit.horaFin()).toMinutes() : 45 %>" data-slot-duration>
    </label>
      </div>
    </section>
    <section class="agenda-availability span-2" data-availability>
      <div class="agenda-section-heading"><div><h3>3. Disponibilidad del odontólogo</h3><p>Elige un horario libre o introduce las horas manualmente.</p></div><button type="button" class="btn secondary" data-slots-refresh>Actualizar</button></div>
      <p class="table-secondary" data-slots-status role="status">Selecciona odontólogo y fecha.</p>
      <div class="slot-legend"><span class="slot-key slot-free">Disponible</span><span class="slot-key slot-busy">Ocupado</span><span class="slot-key slot-block">Bloqueado</span><span class="slot-key slot-patient">Paciente ocupado</span></div>
      <div class="slot-grid" data-slots></div>
      <div class="agenda-fields agenda-time-fields">
    <label>Hora de inicio
      <input type="time" name="hora_inicio" required
             value="<%= editing ? edit.horaInicio() : "09:00" %>">
    </label>

    <label>Hora de fin
      <input type="time" name="hora_fin" required
             value="<%= editing ? edit.horaFin() : "09:45" %>">
    </label>

      </div>
      <small data-slot-selection role="status"></small>
      <small>La disponibilidad se valida nuevamente al guardar.</small>
    </section>
    <section class="agenda-editor-section span-2">
      <div class="agenda-section-heading"><div><h3>4. Datos de la cita</h3></div></div>
      <div class="agenda-fields">
    <label class="span-2">Motivo de la cita
      <input name="motivo" maxlength="255" required
             value="<%= Html.escape(editing ? edit.motivo() : "") %>"
             placeholder="Ej. Consulta general, control, evaluación">
    </label>

    <label class="span-2">Observaciones
      <textarea name="observaciones" maxlength="2000" rows="3"
                placeholder="Información adicional para coordinar la atención"><%= Html.escape(editing ? edit.observaciones() : "") %></textarea>
    </label>

      </div>
    </section>
    <div class="agenda-validation-tip span-2">
      <strong>Validación automática</strong>
      <span>La cita debe estar dentro de un bloque horario ACTIVO del odontólogo. También se revisan bloqueos de agenda, cruces del profesional y cruces del paciente.</span>
    </div>

    </div>
    <div class="form-actions agenda-editor-footer">
      <a class="btn secondary" href="<%= Html.escape(base) %>/agenda">Cancelar</a>
      <button class="btn primary" type="submit">
        <%= editing ? "Guardar reprogramación" : "Registrar cita" %>
      </button>
    </div>
  </form>
</dialog>
<% if (!editing) { %>
<dialog class="crud-card crud-dialog agenda-dialog" data-new-patient-dialog>
  <div class="crud-head"><div><h2>Nuevo paciente</h2><p>Registra al paciente sin salir de la cita.</p></div><button type="button" class="btn secondary" data-close-new-patient>Cerrar</button></div>
  <form class="crud-form" data-new-patient-form action="<%= Html.escape(base) %>/agenda" method="post">
    <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>"><input type="hidden" name="accion" value="crear_paciente">
    <label>Tipo de documento<select name="tipo_documento"><option>DNI</option><option>CE</option><option>PASAPORTE</option><option>OTRO</option></select></label>
    <label>Número de documento<input name="numero_documento" required maxlength="20"></label>
    <label>Nombres<input name="nombres" required maxlength="100"></label><label>Apellidos<input name="apellidos" required maxlength="100"></label>
    <label>Fecha de nacimiento<input type="date" name="fecha_nacimiento" required max="<%= LocalDate.now() %>"></label>
    <label>Sexo<select name="sexo"><option value="">No especificado</option><option value="F">Femenino</option><option value="M">Masculino</option><option value="OTRO">Otro</option></select></label>
    <label>Teléfono<input name="telefono" maxlength="20"></label><label>Correo<input type="email" name="correo" maxlength="150"></label>
    <label>Dirección<input name="direccion" maxlength="255"></label><label>Ocupación<input name="ocupacion" maxlength="100"></label>
    <label>Contacto de emergencia<input name="contacto_emergencia" maxlength="150"></label><label>Teléfono de emergencia<input name="telefono_emergencia" maxlength="20"></label>
    <p class="span-2" data-new-patient-status role="alert"></p><div class="form-actions"><button type="submit" class="btn primary">Registrar y seleccionar paciente</button></div>
  </form>
</dialog>
<% } %>
<% } %>

<p class="read-only agenda-scope-note">
  <%= canSchedule
      ? "Las citas no se eliminan físicamente: se cancelan para conservar la trazabilidad. Una cita cancelada o marcada como no asistió libera nuevamente el horario."
      : "Odontología registra la atención clínica de las citas confirmadas; al guardar la consulta, OdontoSync cambia automáticamente la cita a ATENDIDA." %>
</p>

<script src="<%= Html.escape(base) %>/js/agenda.js?v=20261130-p97" defer></script>
<script src="<%= Html.escape(base) %>/js/agenda-calendar.js?v=20261130-p97" defer></script>
<%@ include file="layout-bottom.jspf" %>
