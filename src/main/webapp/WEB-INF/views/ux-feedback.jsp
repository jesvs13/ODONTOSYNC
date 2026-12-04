<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="layout-top.jspf" %>
<link rel="stylesheet" href="<%= Html.escape(base) %>/css/dashboard-analytics.css?v=20261202-f3">
<section class="analytics-heading"><div><span class="analytics-eyebrow">TU OPINIÓN IMPORTA</span><h1>Valorar OdontoSync</h1><p>Ayúdanos a mejorar el software que utilizas en tu trabajo diario.</p></div></section>
<% if ("1".equals(request.getParameter("saved"))) { %><div class="analytics-context-note" data-operation-alert="success" role="status"><strong>Valoración registrada. Gracias por tu aporte.</strong></div><% } %>
<% if (request.getAttribute("uxError") != null) { %><div class="analytics-alert" data-operation-alert="error" role="alert"><%= Html.escape((String)request.getAttribute("uxError")) %></div><% } %>
<form class="ux-form" method="post" action="<%= Html.escape(base) %>/modulo/ux-feedback">
  <input type="hidden" name="csrf" value="<%= Html.escape(csrf) %>">
  <p class="ux-privacy">Participar es voluntario. Puedes actualizar tu valoración una vez al día. Los resultados se presentan de forma agregada.</p>
  <% String[] names={"csat","nps","ces"}; String[] questions={"¿Qué tan satisfecho estás con OdontoSync?","¿Qué tan probable es que recomiendes OdontoSync a otro profesional?","¿Qué tan fácil te resulta completar tus tareas en OdontoSync?"}; String[] low={"Muy insatisfecho","Nada probable","Muy difícil"}; String[] high={"Muy satisfecho","Muy probable","Muy fácil"}; int[] start={1,0,1}; int[] end={5,10,7};
  for(int q=0;q<3;q++){ %>
    <fieldset class="ux-question"><legend><%= q+1 %>. <%= questions[q] %></legend>
      <div class="ux-scale"><% for(int v=start[q];v<=end[q];v++){ %><label><input type="radio" name="<%= names[q] %>" value="<%= v %>" required><span><%= v %></span></label><% } %></div>
      <div class="ux-scale-ends"><span><%= low[q] %></span><span><%= high[q] %></span></div>
    </fieldset>
  <% } %>
  <div class="ux-actions"><button class="analytics-filter-button" type="submit">Enviar valoración</button><a href="<%= Html.escape(base) %>/panel">Volver al inicio</a></div>
</form>
<%@ include file="layout-bottom.jspf" %>
