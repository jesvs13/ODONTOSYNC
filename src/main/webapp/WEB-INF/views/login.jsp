<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="pe.odontosync.Html" %>
<%
String error = (String) request.getAttribute("error");
String base = request.getContextPath();
boolean passwordResetDone = "1".equals(request.getParameter("restablecida"));
String verification = request.getParameter("verificacion");
%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Iniciar sesión | OdontoSync</title>
  <link rel="icon" type="image/svg+xml" href="<%= Html.escape(base) %>/brand/favicon.svg">
  <link rel="icon" type="image/png" sizes="32x32" href="<%= Html.escape(base) %>/brand/icon-32.png">
  <link rel="icon" type="image/png" sizes="16x16" href="<%= Html.escape(base) %>/brand/icon-16.png">
  <link rel="stylesheet" href="<%= Html.escape(base) %>/css/estilos.css?v=20261130-p100d">
<%@ include file="operation-alerts.jspf" %>
</head>
<body>
  <main class="login-screen">
    <section class="login-card">
      <img class="brand-login" src="<%= Html.escape(base) %>/brand/logo-login.svg" alt="OdontoSync - Gestión Dental Digital" width="260" height="65">
      <p class="muted login-subtitle">Sistema de gestión para clínicas odontológicas</p>
      <div class="divider"></div>
      <h1>Iniciar sesión</h1>
      <% if (error != null) { %><p class="alert danger" data-operation-alert="error" role="alert"><%= Html.escape(error) %></p><% } %>
      <% if (passwordResetDone) { %><p class="alert success" data-operation-alert="success" role="status">Contraseña restablecida correctamente. Ya puedes iniciar sesión.</p><% } %>
      <% if ("expirada".equals(verification)) { %><p class="alert danger" data-operation-alert="error" role="alert">El código de seguridad venció. Inicia sesión nuevamente.</p><% } %>
      <% if ("bloqueada".equals(verification)) { %><p class="alert danger" data-operation-alert="error" role="alert">La verificación fue bloqueada por demasiados códigos incorrectos. Inicia sesión nuevamente.</p><% } %>
      <form action="<%= Html.escape(base) %>/login" method="post">
        <label for="usuario">Nombre de usuario</label>
        <input id="usuario" name="usuario" type="text" autocomplete="username" autocapitalize="none" spellcheck="false" required maxlength="150" placeholder="Ingresa tu usuario">
        <label for="clave">Contraseña</label>
        <input id="clave" name="clave" type="password" autocomplete="current-password" required>
        <button class="primary" type="submit">Ingresar</button>
      </form>
      <p class="forgot-password-link"><a href="<%= Html.escape(base) %>/olvide-password">¿Olvidaste tu contraseña?</a></p>
    </section>
  </main>
</body>
</html>
