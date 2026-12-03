<%@ include file="layout-top.jspf" %>
<% int[] usage=(int[])request.getAttribute("usage");
String[] seatNames={"Administradores","Recepcionistas","Odontólogos"};
String[] seatSymbols={"A","R","O"};
int[] limits=subscription.rights()==null?new int[]{0,0,0}:new int[]{subscription.rights().admins(),subscription.rights().receptionists(),subscription.rights().dentists()};
boolean legacy=subscription.state()==pe.odontosync.security.SubscriptionPolicy.State.LEGACY;
boolean assigned=!legacy&&subscription.rights()!=null;
String[] names={"Inventario","Carga de archivos clínicos","Reportes PDF y Excel","Indicadores financieros avanzados","Encuestas de pacientes"};
java.time.format.DateTimeFormatter dayFormat=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
java.time.LocalDate todaySub=pe.odontosync.dao.SubscriptionDAO.today();
long days=subscription.end()==null?0:Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(todaySub,subscription.end()));
long totalUsed=0,totalLimits=0; boolean anyFull=false;
for(int i=0;i<3;i++){totalUsed+=usage[i];totalLimits+=limits[i];if(assigned&&usage[i]>=limits[i])anyFull=true;}
String chip;
switch (subscription.state()) {
    case ACTIVE:
        chip = "chip-active";
        break;
    case EXPIRING:
    case GRACE:
        chip = "chip-warning";
        break;
    case LEGACY:
        chip = "chip-neutral";
        break;
    default:
        chip = "chip-read";
        break;
}
%>
<section class="subscription-page">
  <header class="subscription-heading"><span>GESTIÓN DE LA CLÍNICA</span><h1>Mi suscripción</h1><p>Consulta las condiciones de acceso y los cupos de tu clínica.</p></header>
  <article class="subscription-card subscription-hero">
    <div class="subscription-hero-top"><div><span>PLAN CONTRATADO</span><h2><%=Html.escape(subscription.plan())%></h2></div><strong class="subscription-chip <%=chip%>"><%=Html.escape(subscription.label())%></strong></div>
    <div class="subscription-contract-grid">
      <div><span>IMPORTE MENSUAL PACTADO</span><strong><%=subscription.price()==null?"—":"S/ "+Html.escape(subscription.price().setScale(2).toPlainString())%></strong></div>
      <div><span>ÚLTIMO DÍA DE VIGENCIA</span><strong><%=subscription.end()==null?"—":subscription.end().minusDays(1).format(dayFormat)%></strong></div>
      <div><span><%=subscription.state()==pe.odontosync.security.SubscriptionPolicy.State.GRACE?"DÍAS DE GRACIA RESTANTES":"DÍAS DE VIGENCIA RESTANTES"%></span><strong><%=subscription.end()==null?"—":subscription.state()==pe.odontosync.security.SubscriptionPolicy.State.CANCELED?"No aplica":(subscription.state()==pe.odontosync.security.SubscriptionPolicy.State.GRACE?Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(todaySub,subscription.end().plusDays(7))):days)+" días"%></strong></div>
    </div>
  </article>
  <section class="subscription-card"><div class="subscription-section-head"><h2>Capacidad del equipo</h2><span><%=totalUsed%><%=assigned?" de "+totalLimits:""%> usuarios contabilizados</span></div><p>Los cupos se cuentan por perfil. Un odontólogo consume cupo si su cuenta o ficha profesional está activa.</p><div class="subscription-quota-grid">
  <% for(int i=0;i<3;i++){int max=limits[i],used=usage[i];boolean full=assigned&&used>=max; %>
  <article class="subscription-quota <%=full?"quota-full":""%>"><span class="subscription-seat-icon" aria-hidden="true"><%=seatSymbols[i]%></span><span><%=seatNames[i]%></span><strong><%=used%> <small>/ <%=legacy?"Sin límite":!assigned?"No asignado":String.valueOf(max)%></small></strong>
  <% if(assigned){ %><progress value="<%=max==0?1:Math.min(used,max)%>" max="<%=Math.max(1,max)%>" aria-label="<%=seatNames[i]%>"></progress><p><%=used>max?"Por encima del límite":used==max?"Límite alcanzado":(max-used)+" disponibles"%></p><% } %>
  </article><% } %></div>
  <% if(anyFull){ %><p class="subscription-capacity-note">Algún perfil alcanzó su límite. Para añadir una cuenta activa, libera un cupo de ese perfil o solicita una ampliación.</p><% } %></section>
  <div class="subscription-detail-grid">
    <section class="subscription-card"><h2>Funcionalidades del plan</h2><p>Pacientes, agenda, historia clínica, recetas y cobros básicos se conservan según el rol y el estado de acceso.</p><ul class="subscription-features"><% for(int i=0;i<names.length;i++){boolean included=subscription.has(1<<i);%><li><span><%=names[i]%></span><strong class="<%=included?"feature-included":"feature-excluded"%>"><span aria-hidden="true"><%=included?"✓":"—"%></span> <%=included?"Incluida":"No incluida"%></strong></li><%}%></ul></section>
    <section class="subscription-card subscription-renewal"><h2>Renovaciones y ampliaciones</h2><p>Contacta con la administración de OdontoSync para solicitar cambios en tu contrato. Los pagos y renovaciones se gestionan desde el panel empresarial.</p><div class="subscription-renewal-note"><strong>Tu información se conserva</strong><p>Si vence el contrato, tienes siete días de gracia. Después, el acceso pasa a consulta. Una cancelación puede restringir el acceso antes.</p></div><a class="subscription-action" href="<%=Html.escape(base)%>/usuarios">Gestionar cuentas</a> <a class="subscription-action subscription-secondary" href="<%=Html.escape(base)%>/odontologos">Gestionar odontólogos</a></section>
  </div>
</section>
<%@ include file="layout-bottom.jspf" %>
