<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="pe.odontosync.Html" %>
<%
String error = (String) request.getAttribute("error");
String success = (String) request.getAttribute("success");
String csrf = (String) request.getAttribute("csrf");
String maskedEmail = (String) request.getAttribute("maskedEmail");
String base = request.getContextPath();
%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Verificar inicio de sesión | OdontoSync</title>
  <link rel="icon" type="image/svg+xml" href="<%= Html.escape(base) %>/brand/favicon.svg">
  <link rel="icon" type="image/png" sizes="32x32" href="<%= Html.escape(base) %>/brand/icon-32.png">
  <link rel="icon" type="image/png" sizes="16x16" href="<%= Html.escape(base) %>/brand/icon-16.png">
  <link rel="stylesheet" href="<%= Html.escape(base) %>/css/estilos.css?v=20261130-p100d">
  <link rel="stylesheet" href="<%= Html.escape(base) %>/css/login-premium.css?v=20261205-2">
<%@ include file="operation-alerts.jspf" %>
  <script src="<%= Html.escape(base) %>/js/auth-progress.js?v=20261205-1" defer></script>
</head>
<body>
  <main class="login-screen login-premium lp-otp">
    <div class="lp-shell">
      <section class="lp-intro" aria-labelledby="lp-otp-intro">
        <div class="lp-intro-content">
          <span class="lp-kicker"><span aria-hidden="true"></span> PROTECCIÓN DE TU CUENTA</span>
          <div class="lp-otp-shield" aria-hidden="true"><svg viewBox="0 0 48 48"><path d="M24 4 40 10v13c0 10-7 17-16 21C15 40 8 33 8 23V10z"/><path d="m16 24 5 5 11-12"/></svg></div>
          <h2 id="lp-otp-intro">Un paso más,<br> <em>un acceso seguro.</em></h2>
          <p class="lp-description">Confirma tu identidad con el código enviado a tu correo de seguridad.</p>
          <ol class="lp-steps" aria-label="Progreso del inicio de sesión">
            <li class="lp-step-complete"><span class="lp-step-index" aria-hidden="true">✓</span><div><strong>Credenciales validadas</strong><span>Primer paso completado</span></div></li>
            <li class="lp-step-current" aria-current="step"><span class="lp-step-index" aria-hidden="true">2</span><div><strong>Verificación de seguridad</strong><span>Confirma tu código de acceso</span></div></li>
          </ol>
        </div>
        <div class="lp-intro-footer"><span class="lp-brand-dot" aria-hidden="true"></span> ODONTOSYNC <span class="lp-footer-rule" aria-hidden="true"></span> Plataforma clínica</div>
      </section>
      <section class="login-card lp-card" aria-labelledby="lp-otp-title">
        <img class="brand-login" src="<%= Html.escape(base) %>/brand/logo-login.svg" alt="OdontoSync - Gestión Dental Digital" width="260" height="65">
        <div class="lp-login-heading">
          <p class="lp-eyebrow">PASO 2 DE 2 · VERIFICACIÓN</p>
          <h1 id="lp-otp-title">Ingresa tu código</h1>
          <p class="muted login-subtitle">Enviamos un código de 6 dígitos a <strong><%= Html.escape(maskedEmail) %></strong>.</p>
        </div>
        <div class="lp-expiry"><svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg> El código vence en 5 minutos desde su emisión.</div>
      <% if (error != null) { %>
        <p class="alert danger" data-operation-alert="error" role="alert"><%= Html.escape(error) %></p>
      <% } %>
      <% if (success != null) { %>
        <p class="alert success" data-operation-alert="success" role="status"><%= Html.escape(success) %></p>
      <% } %>

      <form action="<%= Html.escape(base) %>/verificar-login" method="post" data-auth-loading="Verificando código..." data-auth-message="Estamos comprobando tu código de seguridad.">
        <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">

        <label for="codigo">Código de seguridad</label>
        <input id="codigo"
               name="codigo"
               type="text"
               inputmode="numeric"
               autocomplete="one-time-code"
               pattern="[0-9]{6}"
               minlength="6"
               maxlength="6"
               required
               autofocus
               placeholder="000000">

        <button class="primary" type="submit">Verificar e ingresar <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg></button>
      </form>

      <form action="<%= Html.escape(base) %>/verificar-login" method="post" data-auth-loading="Reenviando código..." data-auth-message="Estamos solicitando un nuevo código para tu correo.">
        <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
        <input type="hidden" name="accion" value="reenviar">
        <button class="btn secondary" type="submit"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 11a8 8 0 1 0-2 6M20 4v7h-7"/></svg> Reenviar código</button>
      </form>

        <p class="lp-progress" data-auth-status role="status" aria-live="polite" aria-atomic="true"></p>
        <div class="lp-security lp-otp-note"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3m-4 4v3"/></svg><span>Nunca compartas este código. OdontoSync no te lo solicitará por teléfono.</span></div>
      </section>
    </div>
  </main>
</body>
</html>
