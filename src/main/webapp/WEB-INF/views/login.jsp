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
<link rel="stylesheet" href="<%= Html.escape(base) %>/css/login-premium.css?v=20261205-2">
<%@ include file="operation-alerts.jspf" %>
  <script src="<%= Html.escape(base) %>/js/auth-progress.js?v=20261205-1" defer></script>
</head>
<body>
  <main class="login-screen login-premium">
    <div class="lp-shell">
      <section class="lp-intro" aria-labelledby="lp-title">
        <div class="lp-intro-content">
          <span class="lp-kicker"><span aria-hidden="true"></span> GESTIÓN DENTAL DIGITAL</span>
          <h2 id="lp-title">Tu clínica,<br> <em>mejor conectada.</em></h2>
          <p class="lp-description">Organiza tu atención odontológica y administra tu clínica desde una sola plataforma.</p>
          <div class="lp-feature-grid">
            <div class="lp-feature"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="5" width="18" height="16" rx="3"/><path d="M7 3v4m10-4v4M3 10h18m-13 5 3 3 5-5"/></svg><div><strong>Agenda clínica</strong><span>Organiza tus citas</span></div></div>
            <div class="lp-feature"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 3h8l4 4v14H6zM14 3v5h4M9 12h6m-6 4h6"/></svg><div><strong>Historias clínicas</strong><span>Información centralizada</span></div></div>
            <div class="lp-feature"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3"/><path d="M7 16v-3m5 3V8m5 8v-5"/></svg><div><strong>Gestión administrativa</strong><span>Control de tu operación</span></div></div>
          </div>
        </div>
        <div class="lp-intro-footer"><span class="lp-brand-dot" aria-hidden="true"></span> ODONTOSYNC <span class="lp-footer-rule" aria-hidden="true"></span> Plataforma clínica</div>
      </section>
      <section class="login-card lp-card" aria-labelledby="lp-login-title">
      <img class="brand-login" src="<%= Html.escape(base) %>/brand/logo-login.svg" alt="OdontoSync - Gestión Dental Digital" width="260" height="65">
      <div class="lp-login-heading">
        <p class="lp-eyebrow">PORTAL DE ACCESO</p>
        <h1 id="lp-login-title">Bienvenido a OdontoSync</h1>
        <p class="muted login-subtitle">Inicia sesión para acceder a tu espacio de trabajo.</p>
      </div>
      <% if (error != null) { %><p class="alert danger" data-operation-alert="error" role="alert"><%= Html.escape(error) %></p><% } %>
      <% if (passwordResetDone) { %><p class="alert success" data-operation-alert="success" role="status">Contraseña restablecida correctamente. Ya puedes iniciar sesión.</p><% } %>
      <% if ("expirada".equals(verification)) { %><p class="alert danger" data-operation-alert="error" role="alert">El código de seguridad venció. Inicia sesión nuevamente.</p><% } %>
      <% if ("bloqueada".equals(verification)) { %><p class="alert danger" data-operation-alert="error" role="alert">La verificación fue bloqueada por demasiados códigos incorrectos. Inicia sesión nuevamente.</p><% } %>
      <form action="<%= Html.escape(base) %>/login" method="post" data-auth-loading="Validando credenciales..." data-auth-message="Estamos procesando tu acceso. Si corresponde, enviaremos un código de seguridad a tu correo.">
        <label for="usuario">Nombre de usuario</label>
        <input id="usuario" name="usuario" type="text" autocomplete="username" autocapitalize="none" spellcheck="false" required maxlength="150" placeholder="Ingresa tu usuario">
        <label for="clave">Contraseña</label>
        <input id="clave" name="clave" type="password" autocomplete="current-password" required placeholder="Ingresa tu contraseña">
        <button class="primary" type="submit">Ingresar <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg></button>
      </form>
      <p class="lp-progress" data-auth-status role="status" aria-live="polite" aria-atomic="true"></p>
      <p class="forgot-password-link"><a href="<%= Html.escape(base) %>/olvide-password">¿Olvidaste tu contraseña?</a></p>
      <div class="lp-security"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3m-4 4v3"/></svg> Acceso con verificación de seguridad</div>
      </section>
    </div>
  </main>
</body>
</html>
