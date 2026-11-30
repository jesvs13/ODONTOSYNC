<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List,java.time.LocalDate,java.time.format.DateTimeFormatter,java.util.Locale,pe.odontosync.Role,pe.odontosync.model.HorarioDetalle,pe.odontosync.model.OdontologoOpcion" %>
<%@ include file="layout-top.jspf" %>
<link rel="stylesheet" href="<%= Html.escape(base) %>/css/horarios-dialog.css?v=20261130-p97">
<%
List<HorarioDetalle> schedules = (List<HorarioDetalle>) request.getAttribute("horarios");
List<OdontologoOpcion> dentists = (List<OdontologoOpcion>) request.getAttribute("odontologosHorario");
HorarioDetalle edit = (HorarioDetalle) request.getAttribute("editSchedule");
String success = (String) request.getAttribute("success");
String error = (String) request.getAttribute("error");
boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManageSchedules"));
boolean editing = edit != null;
Long selectedDentist = (Long) request.getAttribute("selectedDentist");
LocalDate weekStart = (LocalDate) request.getAttribute("weekStart");
List<pe.odontosync.model.AgendaBlock> agendaBlocks = (List<pe.odontosync.model.AgendaBlock>) request.getAttribute("agendaBlocks");
boolean personal = user.role() == Role.ODONTOLOGO;
String returnQuery = "?semana=" + weekStart + (selectedDentist == null ? "" : "&amp;odontologo=" + selectedDentist);
DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", new Locale("es","PE"));
%>
<div class="page-heading">
  <div>
    <h1><%= user.role() == Role.ODONTOLOGO ? "Mis horarios" : "Horarios" %></h1>
    <p><%= user.role() == Role.ODONTOLOGO ? "Consulta tu disponibilidad semanal registrada." : "Disponibilidad semanal del equipo odontológico." %></p>
  </div>

  <div class="schedule-heading-actions">

    <% if (canManage) { %>
      <button class="btn secondary" type="button" data-open-block-dialog>+ Nuevo bloqueo</button>
      <button class="btn primary" type="button" data-open-schedule-dialog>
        + Nuevo horario
      </button>
    <% } %>
  </div>
</div>

<% if (success != null) { %><div class="alert success"><%= Html.escape(success) %></div><% } %>
<% if (error != null) { %><div class="alert danger"><%= Html.escape(error) %></div><% } %>

<% if (canManage) { %>
<dialog class="crud-card crud-dialog schedule-dialog"
        data-schedule-dialog
        data-auto-open="<%= editing %>">
  <div class="crud-head">
    <div>
      <h2><%= editing ? "Editar bloque horario" : "Agregar bloque horario" %></h2>
      <p>Los bloques activos de un mismo odontólogo no pueden cruzarse.</p>
    </div>
    <a class="btn secondary" href="<%= Html.escape(base) %>/horarios<%= returnQuery %>">Cancelar</a>
  </div>

  <form class="crud-form schedule-form" action="<%= Html.escape(base) %>/horarios" method="post">
    <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
    <input type="hidden" name="volver_odontologo" value="<%= selectedDentist == null ? "" : selectedDentist %>">
    <input type="hidden" name="volver_semana" value="<%= weekStart %>">
    <input type="hidden" name="accion" value="<%= editing ? "actualizar" : "crear" %>">
    <% if (editing) { %><input type="hidden" name="id_horario" value="<%= edit.idHorario() %>"><% } %>

    <label>Odontólogo
      <select name="id_odontologo" required>
        <option value="">Selecciona un odontólogo</option>
        <% if (dentists != null) for (OdontologoOpcion d : dentists) { boolean selected = editing ? edit.idOdontologo() == d.idOdontologo() : selectedDentist != null && selectedDentist == d.idOdontologo(); %>
          <option value="<%= d.idOdontologo() %>" <%= selected ? "selected" : "" %> <%= !selected && "INACTIVO".equals(d.estado()) ? "disabled" : "" %>><%= Html.escape(d.nombre()) %><%= "INACTIVO".equals(d.estado()) ? " · INACTIVO" : "" %></option>
        <% } %>
      </select>
    </label>
    <label>Día
      <% int selectedDay = editing ? edit.diaSemana() : 1; %>
      <select name="dia_semana" required>
        <% String[] dayNames = {"","Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo"};
           for (int d=1; d<=7; d++) { %>
          <option value="<%= d %>" <%= selectedDay == d ? "selected" : "" %>><%= dayNames[d] %></option>
        <% } %>
      </select>
    </label>
    <label>Hora de inicio
      <input type="time" name="hora_inicio" required value="<%= editing ? edit.horaInicio() : "08:00" %>">
    </label>
    <label>Hora de fin
      <input type="time" name="hora_fin" required value="<%= editing ? edit.horaFin() : "12:00" %>">
    </label>
    <label>Estado
      <% String selectedStatus = editing ? edit.estado() : "ACTIVO"; %>
      <select name="estado" required>
        <option value="ACTIVO" <%= "ACTIVO".equals(selectedStatus) ? "selected" : "" %>>ACTIVO</option>
        <option value="INACTIVO" <%= "INACTIVO".equals(selectedStatus) ? "selected" : "" %>>INACTIVO</option>
      </select>
    </label>
    <div class="schedule-tip"><strong>Validación automática</strong><span>OdontoSync impide registrar dos bloques activos que se superpongan el mismo día para el mismo profesional.</span></div>

    <div class="form-actions">
      <button class="btn primary" type="submit"><%= editing ? "Guardar cambios" : "Agregar horario" %></button>
    </div>
   </form>
</dialog>
<% } %>

<section class="table-card schedule-week-panel">
  <div class="schedule-week-toolbar">
    <div><h2>Horario semanal</h2><p class="table-secondary">Jornada habitual y excepciones de la semana seleccionada.</p></div>
    <a class="btn secondary" href="<%= Html.escape(base) %>/agenda?vista=week&amp;dia=<%= weekStart %>&amp;desde=<%= weekStart %>&amp;hasta=<%= weekStart.plusDays(6) %><%= selectedDentist == null ? "" : "&amp;odontologo="+selectedDentist %>"><%= personal ? "Ver mis citas" : "Ver agenda real" %></a>
  </div>
  <form class="schedule-week-filter" method="get" action="<%= Html.escape(base) %>/horarios">
    <% if (!personal) { %><label>Odontólogo<select name="odontologo" required>
      <% for (OdontologoOpcion d : dentists) { %><option value="<%= d.idOdontologo() %>" <%= selectedDentist != null && selectedDentist == d.idOdontologo() ? "selected" : "" %>><%= Html.escape(d.nombre()) %><%= "INACTIVO".equals(d.estado()) ? " · Inactivo" : "" %></option><% } %>
    </select></label><% } %>
    <label>Semana de <input type="date" name="semana" value="<%= weekStart %>" required></label>
    <button class="btn primary" type="submit">Consultar</button>
  </form>
  <div class="schedule-week-nav">
    <a class="btn secondary" aria-label="Semana anterior" href="<%= Html.escape(base) %>/horarios?semana=<%= weekStart.minusWeeks(1) %><%= selectedDentist == null ? "" : "&amp;odontologo="+selectedDentist %>">‹</a>
    <a class="btn secondary" href="<%= Html.escape(base) %>/horarios<%= selectedDentist == null ? "" : "?odontologo="+selectedDentist %>">Hoy</a>
    <a class="btn secondary" aria-label="Semana siguiente" href="<%= Html.escape(base) %>/horarios?semana=<%= weekStart.plusWeeks(1) %><%= selectedDentist == null ? "" : "&amp;odontologo="+selectedDentist %>">›</a>
    <strong><%= weekStart.format(dayFormat) %> – <%= weekStart.plusDays(6).format(dayFormat) %> · <%= weekStart.plusDays(6).getYear() %></strong>
  </div>
  <div class="schedule-legend"><span class="swatch-work">Jornada activa</span><span class="swatch-block">Bloqueo</span><span class="swatch-off">Fuera de jornada</span></div>
  <div class="schedule-week-scroll"><div class="schedule-week-grid" data-week-grid>
    <div class="schedule-week-head">Hora</div>
    <% for(int day=1;day<=7;day++) { LocalDate date=weekStart.plusDays(day-1); %><div class="schedule-week-head <%= date.equals(LocalDate.now()) ? "is-today" : "" %>"><%= Html.escape(date.format(dayFormat)) %></div><% } %>
    <div class="schedule-axis" data-schedule-axis></div>
    <% for(int day=1;day<=7;day++) { LocalDate date=weekStart.plusDays(day-1); %>
      <div class="schedule-track" data-schedule-track>
        <% for(HorarioDetalle h:schedules) if(h.diaSemana()==day && "ACTIVO".equals(h.estado())) { %>
          <div class="schedule-band schedule-work" data-start="<%= h.horaInicio() %>" data-end="<%= h.horaFin() %>"><strong><%= h.horaInicio() %> – <%= h.horaFin() %></strong><small>Jornada activa</small></div>
        <% } %>
        <% for(var b:agendaBlocks) if(b.date().equals(date)&&"ACTIVO".equals(b.status())) { %>
          <div class="schedule-band schedule-block" data-start="<%= b.allDay()?"00:00":b.start() %>" data-end="<%= b.allDay()?"24:00":b.end() %>" data-all-day="<%= b.allDay() %>" title="<%= Html.escape(b.reason()) %>"><strong><%= b.allDay()?"Todo el día":b.start()+" – "+b.end() %></strong><small>Bloqueado</small></div>
        <% } %>
      </div>
    <% } %>
  </div></div>
  <p class="table-secondary">La jornada muestra horas de trabajo, no disponibilidad de citas. Consulta Agenda para ver ocupaciones y espacios libres.</p>
</section>

<% if(canManage) { %>
<dialog class="crud-card crud-dialog schedule-dialog" data-block-dialog>
  <div class="crud-head"><div><h2>Nuevo bloqueo de agenda</h2><p>Registra una ausencia o excepción sin cambiar la jornada habitual.</p></div><button class="btn secondary" type="button" data-close-block-dialog>Cerrar</button></div>
  <form class="crud-form schedule-form" action="<%= Html.escape(base) %>/horarios" method="post" data-block-form>
    <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
    <input type="hidden" name="accion" value="bloquear">
    <input type="hidden" name="volver_odontologo" value="<%= selectedDentist == null ? "" : selectedDentist %>">
    <input type="hidden" name="volver_semana" value="<%= weekStart %>">
    <label>Odontólogo<select name="id_odontologo" required><option value="">Selecciona un odontólogo</option><% for(OdontologoOpcion d:dentists) if("ACTIVO".equals(d.estado())) { %><option value="<%= d.idOdontologo() %>" <%= selectedDentist != null && selectedDentist == d.idOdontologo() ? "selected" : "" %>><%= Html.escape(d.nombre()) %></option><% } %></select></label>
    <label>Fecha<input type="date" name="fecha" min="<%= LocalDate.now() %>" value="<%= weekStart.isAfter(LocalDate.now()) ? weekStart : LocalDate.now() %>" required></label>
    <label>Tipo de bloqueo<select name="tipo" data-block-type><option value="parcial">Intervalo horario</option><option value="dia">Todo el día</option></select></label>
    <label data-block-time>Inicio<input type="time" name="hora_inicio" value="08:00" required></label>
    <label data-block-time>Fin<input type="time" name="hora_fin" value="12:00" required></label>
    <label class="block-reason-field">Motivo<textarea name="motivo" maxlength="255" required rows="3" placeholder="Permiso, reunión, ausencia..."></textarea></label>
    <div class="schedule-tip"><strong>Protección de citas</strong><span>No se permite bloquear un intervalo que ya tenga citas vigentes. No se cancelarán citas automáticamente.</span></div>
    <div class="form-actions"><button class="btn primary" type="submit">Registrar bloqueo</button></div>
  </form>
</dialog>
<% } %>
<section class="table-card crud-list schedule-list block-list">
  <div class="table-top"><div><h2>Bloqueos de la semana</h2><span>Excepciones registradas para el período seleccionado.</span></div></div>
  <div class="table-scroll"><table><thead><tr><th>Fecha</th><th>Horario</th><th>Motivo</th><th>Estado</th><% if(canManage) { %><th>Acciones</th><% } %></tr></thead><tbody>
  <% for(var b:agendaBlocks) { %><tr><td><%= b.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) %></td><td><%= b.allDay()?"Todo el día":b.start()+" – "+b.end() %></td><td><%= Html.escape(b.reason()) %></td><td><span class="status-pill <%= "CANCELADO".equals(b.status())?"status-inactive":"" %>"><%= Html.escape(b.status()) %></span></td>
    <% if(canManage) { %><td><% if("ACTIVO".equals(b.status())) { %><form method="post" action="<%= Html.escape(base) %>/horarios" data-cancel-block><input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>"><input type="hidden" name="accion" value="cancelar_bloqueo"><input type="hidden" name="id_bloqueo" value="<%= b.id() %>"><input type="hidden" name="volver_odontologo" value="<%= selectedDentist %>"><input type="hidden" name="volver_semana" value="<%= weekStart %>"><button class="btn tiny danger-btn" type="submit">Cancelar bloqueo</button></form><% } %></td><% } %>
  </tr><% } %>
  <% if(agendaBlocks.isEmpty()) { %><tr><td colspan="<%= canManage?5:4 %>" class="empty">No hay bloqueos registrados en esta semana.</td></tr><% } %>
  </tbody></table></div>
</section>
<section class="schedule-summary">
  <% int activeCount = 0; if (schedules != null) for (HorarioDetalle h : schedules) if ("ACTIVO".equals(h.estado())) activeCount++; %>
  <div><span>Bloques registrados</span><strong><%= schedules == null ? 0 : schedules.size() %></strong></div>
  <div><span>Bloques activos</span><strong><%= activeCount %></strong></div>
  <div><span>Vista</span><strong class="summary-word"><%= user.role() == Role.ODONTOLOGO ? "Personal" : "Clínica" %></strong></div>
</section>

<section class="table-card crud-list schedule-list">
  <div class="table-top">
    <div><h2>Disponibilidad semanal</h2><span><%= canManage ? "Administración puede editar, desactivar o reactivar bloques." : "Vista de consulta según tu perfil." %></span></div>
  </div>
  <div class="table-scroll">
    <table>
      <thead><tr><% if (user.role() != Role.ODONTOLOGO) { %><th>Odontólogo</th><% } %><th>Día</th><th>Inicio</th><th>Fin</th><th>Estado</th><% if (canManage) { %><th>Acciones</th><% } %></tr></thead>
      <tbody>
      <% if (schedules != null) for (HorarioDetalle h : schedules) { %>
        <tr>
          <% if (user.role() != Role.ODONTOLOGO) { %><td><strong><%= Html.escape(h.odontologo()) %></strong></td><% } %>
          <td><span class="day-chip"><%= Html.escape(h.diaNombre()) %></span></td>
          <td><%= h.horaInicio() %></td>
          <td><%= h.horaFin() %></td>
          <td><span class="status-pill <%= "INACTIVO".equals(h.estado()) ? "status-inactive" : "" %>"><%= Html.escape(h.estado()) %></span></td>
          <% if (canManage) { %><td><div class="row-actions">
            <a class="btn tiny secondary" href="<%= Html.escape(base) %>/horarios?editar=<%= h.idHorario() %>&amp;semana=<%= weekStart %>">Editar</a>
            <form action="<%= Html.escape(base) %>/horarios" method="post">
              <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
    <input type="hidden" name="volver_odontologo" value="<%= selectedDentist == null ? "" : selectedDentist %>">
    <input type="hidden" name="volver_semana" value="<%= weekStart %>">
              <input type="hidden" name="accion" value="estado">
              <input type="hidden" name="id_horario" value="<%= h.idHorario() %>">
              <input type="hidden" name="estado" value="<%= "ACTIVO".equals(h.estado()) ? "INACTIVO" : "ACTIVO" %>">
              <button class="btn tiny <%= "ACTIVO".equals(h.estado()) ? "danger-btn" : "success-btn" %>" type="submit"><%= "ACTIVO".equals(h.estado()) ? "Desactivar" : "Activar" %></button>
            </form>
          </div></td><% } %>
        </tr>
      <% } %>
      <% if (schedules == null || schedules.isEmpty()) { %><tr><td colspan="<%= canManage ? (user.role()!=Role.ODONTOLOGO ? 6 : 5) : (user.role()!=Role.ODONTOLOGO ? 5 : 4) %>" class="empty">No hay horarios registrados para esta vista.</td></tr><% } %>
      </tbody>
    </table>
  </div>
</section>

<p class="read-only"><%= canManage ? "Al inactivar un odontólogo, sus bloques horarios activos también pasan a INACTIVO para evitar disponibilidad incorrecta." : user.role() == Role.ODONTOLOGO ? "Los cambios de disponibilidad son gestionados por Administración." : "Recepción consulta la disponibilidad para coordinar citas; la configuración corresponde a Administración." %></p>
<script src="<%= Html.escape(base) %>/js/horarios-dialog.js?v=20261130-p97" defer></script>
<%@ include file="layout-bottom.jspf" %>
