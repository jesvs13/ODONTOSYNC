<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="pe.odontosync.Html" %>
<%
String error = (String) request.getAttribute("error");
String success = (String) request.getAttribute("success");
String csrf = (String) request.getAttribute("csrf");
String base = request.getContextPath();
%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Recuperar contraseña | OdontoSync</title>
  <link rel="icon" type="image/svg+xml" href="<%= Html.escape(base) %>/brand/favicon.svg">
  <link rel="stylesheet" href="<%= Html.escape(base) %>/css/estilos.css?v=20261130-p100d">
  <link rel="stylesheet" href="<%= Html.escape(base) %>/css/login-premium.css?v=20261206-3">
<%@ include file="operation-alerts.jspf" %>
  <script src="<%= Html.escape(base) %>/js/auth-progress.js?v=20261205-1" defer></script>
</head>
<body>
  <main class="login-screen login-premium lp-recovery">
    <div class="lp-shell">
      <section class="lp-intro" aria-labelledby="lp-recovery-intro">
        <div class="lp-intro-content">
          <span class="lp-kicker"><span aria-hidden="true"></span> SEGURIDAD DE TU CUENTA</span>
          <div class="lp-otp-shield" aria-hidden="true"><svg viewBox="0 0 48 48"><rect x="9" y="21" width="30" height="22" rx="5"/><path d="M16 21v-6a8 8 0 0 1 16 0v6m-8 9v5"/></svg></div>
          <h2 id="lp-recovery-intro">Recupera tu acceso.</h2>
          <p class="lp-description">Solicita instrucciones para volver a ingresar a tu cuenta de OdontoSync.</p>
          <div class="lp-feature-grid"><div class="lp-feature"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 3l8 3v6c0 5-4 8-8 10-4-2-8-5-8-10V6z"/><path d="m8 12 3 3 5-6"/></svg><div><strong>Acceso protegido</strong><span>Enlaces personales de seguridad</span></div></div></div>
        </div>
        <div class="lp-intro-footer"><span class="lp-brand-dot" aria-hidden="true"></span> ODONTOSYNC <span class="lp-footer-rule" aria-hidden="true"></span> Plataforma clínica</div>
      </section>
      <section class="login-card lp-card" aria-labelledby="lp-recovery-title">
        <img class="brand-login" src="<%= Html.escape(base) %>/brand/logo-login.svg" alt="OdontoSync - Gestión Dental Digital" width="260" height="65">
        <div class="lp-login-heading"><p class="lp-eyebrow">PROTECCIÓN DE CUENTA</p><h1 id="lp-recovery-title">¿Olvidaste tu contraseña?</h1><p class="muted login-subtitle">Ingresa el correo registrado. Por seguridad, mostraremos el mismo resultado exista o no una cuenta.</p></div>

      <% if (error != null) { %><p class="alert danger" data-operation-alert="error" role="alert"><%= Html.escape(error) %></p><% } %>
      <% if (success != null) { %><p class="alert success" data-operation-alert="success" role="status"><%= Html.escape(success) %></p><% } %>

      <form action="<%= Html.escape(base) %>/olvide-password" method="post" data-auth-loading="Enviando instrucciones..." data-auth-message="Estamos procesando tu solicitud.">
        <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
        <label for="correo">Correo electrónico</label>
        <input id="correo" name="correo" type="email" autocomplete="email" required maxlength="150" placeholder="tu.correo@ejemplo.com">
        <button class="primary" type="submit">Enviar instrucciones</button>
      </form>

      <p class="lp-progress" data-auth-status role="status" aria-live="polite"></p>
      <p class="login-note reset-back"><a href="<%= Html.escape(base) %>/login">Volver a iniciar sesión</a></p>
        <div class="lp-security lp-otp-note"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg><span>No compartas tus enlaces ni tus contraseñas con terceros.</span></div>
      </section>
    </div>
  </main>
</body>
</html>
