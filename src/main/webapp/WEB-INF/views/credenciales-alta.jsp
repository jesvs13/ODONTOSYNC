<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="pe.odontosync.service.AccountInvitationService" %>
<%@ include file="layout-top.jspf" %>
<%
String createdUsername = (String) request.getAttribute("createdUsername");
AccountInvitationService.Delivery delivery = (AccountInvitationService.Delivery) request.getAttribute("delivery");
boolean reset = Boolean.TRUE.equals(request.getAttribute("credentialReset"));
%>
<div class="page-heading"><div><h1><%= reset ? "Restablecimiento de acceso" : "Cuenta registrada" %></h1></div></div>
<section class="crud-card">
  <div class="alert success"><%= reset ? "Las credenciales anteriores ya no son válidas." : "La cuenta se registró correctamente." %></div>
  <div class="alert <%= delivery.sent() ? "success" : "danger" %>" data-operation-alert="<%= delivery.sent() ? "success" : "warning" %>" data-operation-keep="true"><%= Html.escape(delivery.message()) %></div>
  <div class="crud-form"><label>Nombre de usuario<input type="text" readonly value="<%= Html.escape(createdUsername) %>" autocomplete="off"></label>
    <% if (!delivery.email().isBlank()) { %><label>Correo de destino<input type="text" readonly value="<%= Html.escape(delivery.email()) %>" autocomplete="off"></label><% } %>
  </div>
  <% if(delivery.sent()) { %><p>El titular deberá establecer su contraseña mediante el enlace e iniciar sesión con su código OTP.</p>
  <% } else { %><p>Para volver a enviar el enlace, verifica el correo y estado de la cuenta en Usuarios y selecciona Restablecer contraseña.</p><% } %>
  <a class="btn primary" href="<%= Html.escape(base) %>/<%= Html.escape(active) %>">Volver al listado</a>
</section>
<%@ include file="layout-bottom.jspf" %>
