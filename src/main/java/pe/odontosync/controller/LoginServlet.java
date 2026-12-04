package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Arrays;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pe.odontosync.User;
import pe.odontosync.config.PerformanceLog;
import static pe.odontosync.config.PerformanceLog.Stage.*;
import pe.odontosync.security.AccountIdentity;
import pe.odontosync.dao.JdbcUsuarioDAO;
import pe.odontosync.mail.SmtpLoginOtpMailer;
import pe.odontosync.security.AuditLog;
import pe.odontosync.security.LoginAttemptGuard;
import pe.odontosync.security.LoginSessions;
import pe.odontosync.service.AuthService;
import pe.odontosync.service.LoginOtpDeliveryException;
import pe.odontosync.service.LoginOtpService;

/** Primer factor del inicio de sesión: nombre de usuario y contraseña. */
@WebServlet("/login")
public final class LoginServlet extends HttpServlet {
    private static final Logger LOG = LoggerFactory.getLogger(LoginServlet.class);
    private static final LoginAttemptGuard ATTEMPTS = new LoginAttemptGuard();

    private final AuthService authService = new AuthService(new JdbcUsuarioDAO());
    private final JdbcUsuarioDAO identities = new JdbcUsuarioDAO();
    private final LoginOtpService otpService =
        new LoginOtpService(new SmtpLoginOtpMailer());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("user") instanceof User user) {
            res.sendRedirect(req.getContextPath() + LoginSessions.destination(user));
            return;
        }
        if (LoginSessions.pending(session) != null) {
            res.sendRedirect(req.getContextPath() + "/verificar-login");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, res);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
        throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String email = StringUtils.trimToEmpty(req.getParameter("usuario")).toLowerCase(java.util.Locale.ROOT);
        String submitted = req.getParameter("clave");

        if (invalidCredentialsInput(email, submitted)) {
            AuditLog.loginFailure(email, req.getRemoteAddr());
            error(req, res, 400, "Ingresa un usuario y contraseña válidos.");
            return;
        }

        String attemptKey = attemptKey(req, res, email);
        if (attemptKey == null) return;

        char[] password = submitted.toCharArray();
        try {
            long stage = PerformanceLog.start();
            User user;
            try { user = authService.verifyFirstFactor(email, password); }
            finally { PerformanceLog.end(LOGIN_FIRST_FACTOR, stage); }
            if (user == null) {
                ATTEMPTS.recordFailure(attemptKey);
                AuditLog.loginFailure(email, req.getRemoteAddr());
                error(
                    req,
                    res,
                    401,
                    "Usuario o contraseña incorrectos, o cuenta inactiva."
                );
                return;
            }

            stage = PerformanceLog.start();
            String recipient;
            try { recipient = identities.otpRecipient(user); }
            finally { PerformanceLog.end(LOGIN_RECIPIENT, stage); }
            if(recipient==null) {
                error(req,res,403,"Tu cuenta necesita un correo de seguridad registrado. Contacta al administrador.");
                return;
            }
            stage = PerformanceLog.start();
            pe.odontosync.model.LoginOtpChallenge challenge;
            try { challenge = otpService.issue(user, recipient); }
            finally { PerformanceLog.end(LOGIN_MAIL, stage); }
            ATTEMPTS.recordSuccess(attemptKey);
            LoginSessions.beginSecondFactor(req, challenge);

            AuditLog.loginSecondFactorIssued(user, req.getRemoteAddr());
            res.sendRedirect(req.getContextPath() + "/verificar-login");
        } catch (LoginOtpDeliveryException ex) {
            LOG.error("No se pudo entregar el segundo factor por correo", ex);
            error(
                req,
                res,
                503,
                "No se pudo enviar el código de seguridad. Inténtalo nuevamente."
            );
        } catch (Exception ex) {
            LOG.error("Fallo consultando MySQL durante el login", ex);
            error(req, res, 503, "No se pudo consultar MySQL. Revisa la conexión.");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private String attemptKey(
        HttpServletRequest req,
        HttpServletResponse res,
        String email
    ) throws ServletException, IOException {
        String key;
        try {
            key = ATTEMPTS.key(email, req.getRemoteAddr());
        } catch (IllegalArgumentException ex) {
            AuditLog.loginFailure(email, req.getRemoteAddr());
            error(req, res, 400, "Datos de acceso no válidos.");
            return null;
        }

        if (!ATTEMPTS.isAllowed(key)) {
            AuditLog.loginBlocked(email, req.getRemoteAddr());
            res.setHeader("Retry-After", "300");
            error(
                req,
                res,
                429,
                "Demasiados intentos fallidos. Espera unos minutos antes de volver a intentar."
            );
            return null;
        }
        return key;
    }

    private boolean invalidCredentialsInput(String email, String password) {
        return !AccountIdentity.validUsername(email)
            || StringUtils.isEmpty(password)
            || password.length() > 1000;
    }

    private void error(
        HttpServletRequest req,
        HttpServletResponse res,
        int status,
        String message
    ) throws ServletException, IOException {
        req.setAttribute("error", message);
        res.setStatus(status);
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, res);
    }
}
