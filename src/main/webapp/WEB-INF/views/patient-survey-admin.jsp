<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List,pe.odontosync.dao.JdbcPatientSurveyDAO.Appointment" %>
<%@ include file="layout-top.jspf" %>
<link rel="stylesheet" href="<%= Html.escape(base) %>/css/dashboard-analytics.css?v=20261202-f3">
<section class="analytics-heading"><div><h1>Encuestas de pacientes</h1><p>Genera una invitación para cada cita atendida.</p></div></section>
<% if(request.getAttribute("surveyError")!=null){ %><div class="analytics-alert" data-operation-alert="error" role="alert"><%= Html.escape((String)request.getAttribute("surveyError")) %></div><% } %>
<% if(request.getAttribute("surveyLink")!=null){ %>
<section class="survey-panel"><h2>Enlace de encuesta</h2><p>Comparte este enlace solo con el paciente. Válido por siete días y una respuesta.</p><label for="surveyLink">Enlace individual</label><input id="surveyLink" class="survey-link" readonly value="<%= Html.escape((String)request.getAttribute("surveyLink")) %>"><button class="analytics-filter-button" type="button" id="copySurvey">Copiar enlace</button><p id="copySurveyStatus" role="status"></p></section>
<% } %>
<form method="get" class="analytics-filters analytics-filters-simple" action="<%= Html.escape(base) %>/modulo/encuestas-pacientes"><label><span>Fecha de atención</span><input type="date" name="fecha" required value="<%= request.getAttribute("date")==null?java.time.LocalDate.now():request.getAttribute("date") %>"></label><button class="analytics-filter-button">Consultar</button></form>
<section class="survey-panel"><div class="clinical-stock-scroll"><table class="clinical-stock-table"><thead><tr><th>Cita</th><th>Paciente</th><th>Hora</th><th>Encuesta</th><th>Acción</th></tr></thead><tbody>
<% @SuppressWarnings("unchecked") List<Appointment> appointments=(List<Appointment>)request.getAttribute("appointments"); if(appointments==null || appointments.isEmpty()){ %><tr><td colspan="5">No hay citas atendidas para esta fecha.</td></tr><% } else for(var ap:appointments){ %>
<tr><td><%= ap.id() %></td><td><%= Html.escape(ap.patient()) %></td><td><%= Html.escape(ap.time()) %></td><td><%= Html.escape(ap.status()) %></td><td><% if(!"Respondida".equals(ap.status())){ %><form method="post" action="<%= Html.escape(base) %>/modulo/encuestas-pacientes"><input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>"><input type="hidden" name="cita" value="<%= ap.id() %>"><input type="hidden" name="fecha" value="<%= request.getAttribute("date") %>"><button class="analytics-filter-button" type="submit"><%= "Sin invitación".equals(ap.status())?"Generar enlace":"Renovar enlace" %></button></form><% } else { %>—<% } %></td></tr>
<% } %></tbody></table></div><p>Renovar un enlace invalida el anterior.</p></section>
<script src="<%= Html.escape(base) %>/js/patient-survey.js" defer></script>
<%@ include file="layout-bottom.jspf" %>
