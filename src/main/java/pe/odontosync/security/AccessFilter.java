package pe.odontosync.security;

import com.google.common.collect.ImmutableSet;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;
import java.sql.SQLException;
import java.util.Objects;
import pe.odontosync.dao.JdbcUsuarioDAO;
import pe.odontosync.model.LoginOtpChallenge;
import pe.odontosync.User;
import pe.odontosync.config.PerformanceLog;
import static pe.odontosync.config.PerformanceLog.Stage.*;
import pe.odontosync.Role;

/**
 * Comprueba sesión, permite activar HTTPS en producción y aplica cabeceras de seguridad.
 * Guava mantiene inmutables las rutas protegidas.
 */
@WebFilter("/*")
public final class AccessFilter implements Filter {
    @FunctionalInterface
    public interface CredentialCheck {
        boolean isCurrent(User user) throws SQLException;
    }

    private final CredentialCheck credentials;
    @FunctionalInterface public interface SubscriptionCheck { SubscriptionPolicy.Status load(long clinic) throws SQLException; }
    private final SubscriptionCheck subscriptions;

    public AccessFilter() { this(new JdbcUsuarioDAO()::isCredentialCurrent, pe.odontosync.dao.SubscriptionDAO::load); }

    public AccessFilter(CredentialCheck credentials) {
        this(credentials, clinic -> SubscriptionPolicy.LEGACY);
    }

    public AccessFilter(CredentialCheck credentials, SubscriptionCheck subscriptions) {
        this.credentials = Objects.requireNonNull(credentials);
        this.subscriptions = Objects.requireNonNull(subscriptions);
    }

    private static final Set<String> PRIVATE_EXACT = ImmutableSet.of(
        "/panel", "/modulo", "/usuarios", "/pacientes", "/odontologos",
        "/horarios", "/agenda", "/atencion", "/historias", "/logout",
        "/cambiar-password", "/reportes/exportar-citas.xlsx"
    );

    private static final Set<String> PRIVATE_PREFIXES = ImmutableSet.of(
        "/modulo/", "/reportes/"
    );

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        if (pe.odontosync.demo.DemoConfig.enabled()) {
            pe.odontosync.demo.DemoRuntime.wrap(req,res,()->normalFilter(req,res,chain));
            return;
        }
        normalFilter(req,res,chain);
    }

    private void normalFilter(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
        throws IOException,ServletException {

        if (SecurityConfig.requireHttps() && !req.isSecure()) {
            int port = SecurityConfig.httpsPort();
            StringBuilder target = new StringBuilder("https://")
                .append(req.getServerName());
            if (port != 443) target.append(':').append(port);
            target.append(req.getRequestURI());
            if (req.getQueryString() != null && !req.getQueryString().isBlank()) {
                target.append('?').append(req.getQueryString());
            }
            res.setStatus(HttpServletResponse.SC_TEMPORARY_REDIRECT); // 307 conserva POST/GET.
            res.setHeader("Location", target.toString());
            return;
        }

        // Defensa frente a XSS, clickjacking, MIME sniffing y exposición de contexto.
        SecurityHeaders.values().forEach(res::setHeader);

        if (req.isSecure()) {
            res.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }

        // La ruta del servlet ya fue normalizada por el contenedor (sin parámetros de matriz).
        String path = req.getServletPath();
        if (path == null || path.isEmpty()) {
            path = req.getRequestURI().substring(req.getContextPath().length())
                .replaceAll(";[^/]*", "");
        } else if (req.getPathInfo() != null) {
            path += req.getPathInfo();
        }
        boolean privateRoute = PRIVATE_EXACT.contains(path)
            || PRIVATE_PREFIXES.stream().anyMatch(path::startsWith);

        boolean sensitivePublicRoute = "/login".equals(path)
            || "/olvide-password".equals(path)
            || "/restablecer-password".equals(path)
            || "/verificar-login".equals(path);

        if (privateRoute || sensitivePublicRoute) {
            res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            res.setHeader("Pragma", "no-cache");
        }

        HttpSession session = (privateRoute || sensitivePublicRoute) ? req.getSession(false) : null;
        if (session != null && !"/logout".equals(path)) {
            User principal = session.getAttribute("user") instanceof User user ? user : null;
            if (principal == null) {
                LoginOtpChallenge challenge = LoginSessions.pending(session);
                if (challenge != null) principal = challenge.user();
            }
            if (principal != null) {
                long credentialStarted = PerformanceLog.start();
                try {
                    if (!credentials.isCurrent(principal)) {
                        session.invalidate();
                        res.sendRedirect(req.getContextPath() + "/login");
                        return;
                    }
                } catch (SQLException ex) {
                    AppLog.error("No se pudo comprobar la vigencia de la credencial", ex);
                    res.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "No se pudo verificar la sesión.");
                    return;
                } finally { PerformanceLog.end(ACCESS_CREDENTIAL, credentialStarted); }
            }
        }

        if (privateRoute) {
            if (session == null || !(session.getAttribute("user") instanceof User user)) {
                AuditLog.sessionRequired(path, req.getRemoteAddr());
                res.sendRedirect(req.getContextPath() + "/login");
                return;
            }
            if (user.mustChangePassword() && !"/cambiar-password".equals(path)
                && !"/logout".equals(path)) {
                AuditLog.accessDenied(user, path);
                res.sendRedirect(req.getContextPath() + "/cambiar-password");
                return;
            }
        }
        // A platform principal is never a clinical principal, even on routes not listed above.
        HttpSession currentSession = req.getSession(false);
        User current = currentSession != null && currentSession.getAttribute("user") instanceof User u ? u : null;
        if (current != null && current.role() == Role.SUPERADMIN && !SaasAccess.platformRoute(path)) {
            AuditLog.accessDenied(current, path); res.sendError(403); return;
        }
        if (SaasAccess.businessRoute(path) && (current == null || current.role() != Role.SUPERADMIN)) {
            AuditLog.accessDenied(current, path); res.sendError(403); return;
        }
        if (privateRoute && current != null && current.role()!=Role.SUPERADMIN && !"/logout".equals(path) && !"/cambiar-password".equals(path)) {
            long subscriptionStarted = PerformanceLog.start();
            try {
                var subscription = subscriptions.load(current.clinicId());
                req.setAttribute("subscriptionStatus", subscription);
                String section = "/modulo/dashboard".equals(path) ? req.getParameter("section") : null;
                String export = "/modulo/dashboard".equals(path) ? req.getParameter("export") : null;
                if (!SubscriptionPolicy.allowed(subscription,path,req.getMethod(),section,export)) {
                    AuditLog.accessDenied(current,path);
                    if ("GET".equals(req.getMethod())) {
                        req.setAttribute("user",current); req.setAttribute("active","suscripcion");
                        req.setAttribute("subscriptionDenied",true); res.setStatus(403);
                        req.getRequestDispatcher("/WEB-INF/views/subscription-denied.jsp").forward(req,res);
                    } else res.sendError(403,"Esta operación no está incluida o la suscripción no permite cambios.");
                    return;
                }
            } catch (SQLException ex) {
                AppLog.error("No se pudo verificar la suscripción",ex);
                res.sendError(503,"No se pudo verificar la suscripción."); return;
            } finally { PerformanceLog.end(ACCESS_SUBSCRIPTION, subscriptionStarted); }
        }
        if (privateRoute) {
            long controllerStarted = PerformanceLog.start();
            try { chain.doFilter(req, res); }
            finally { PerformanceLog.end(PROTECTED_CONTROLLER, controllerStarted); }
        } else { chain.doFilter(req, res); }
        // Telemetry runs only after existing session checks and authorized controllers.
        if (pe.odontosync.service.HeartTelemetry.clinical(current)) {
            long telemetryStarted = PerformanceLog.start();
            try {
                if ("GET".equals(req.getMethod()) && res.getStatus()==200)
                    pe.odontosync.service.HeartTelemetry.activity(req,current,path);
                if ("POST".equals(req.getMethod()))
                    pe.odontosync.service.HeartTelemetry.finish(req,current,path);
            } catch (RuntimeException ex) { AppLog.warn("No se pudo registrar actividad HEART."); }
            finally { if (privateRoute) PerformanceLog.end(HEART_TELEMETRY, telemetryStarted); }
        }
    }
}
