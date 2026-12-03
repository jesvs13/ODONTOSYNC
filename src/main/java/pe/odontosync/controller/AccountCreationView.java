package pe.odontosync.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.UUID;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import pe.odontosync.User;
import pe.odontosync.service.CreatedAccount;
import pe.odontosync.service.AccountInvitationService;
import pe.odontosync.security.AccountIdentity;

/** Confirma el alta y la entrega del enlace, sin exponer la contraseña temporal. */
final class AccountCreationView {
    private AccountCreationView() { }

    static void prepare(HttpServletRequest req, String module) {
        String token = UUID.randomUUID().toString();
        req.getSession().setAttribute("altaNonce:" + module, token);
        req.setAttribute("altaNonce", token);
    }

    static void consume(HttpServletRequest req, String module) {
        HttpSession session = req.getSession(false);
        if (session == null) throw new IllegalArgumentException("La sesión ha expirado.");
        synchronized (session) {
            String key = "altaNonce:" + module;
            Object expected = session.getAttribute(key);
            if (!(expected instanceof String token) || !token.equals(req.getParameter("alta_nonce"))) {
                throw new IllegalArgumentException("El formulario ya fue utilizado o caducó. Abre uno nuevo.");
            }
            session.removeAttribute(key);
        }
    }

    static boolean isModalCreation(HttpServletRequest req) {
        return "crear".equals(req.getParameter("accion")) && "modal".equals(req.getParameter("respuesta"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static void modalHeaders(HttpServletResponse res) {
        res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        res.setHeader("Pragma", "no-cache");
        res.setHeader("X-OdontoSync-Create", "1");
        res.setContentType("text/plain; charset=UTF-8");
    }

    static void modalError(HttpServletResponse res, int status, String message) throws IOException {
        modalHeaders(res);
        res.setStatus(status);
        res.getWriter().write("error=" + encode(message));
    }

    static void show(HttpServletRequest req, HttpServletResponse res, User user, String module,
        CreatedAccount created) throws ServletException, IOException {
        show(req,res,user,module,created,new AccountInvitationService().send(user.clinicId(),AccountIdentity.username(created.correo()),false));
    }

    static void show(HttpServletRequest req, HttpServletResponse res, User user, String module, CreatedAccount created, AccountInvitationService.Delivery delivery) throws ServletException, IOException {
        if (isModalCreation(req)) {
            modalHeaders(res);
            res.getWriter().write("usuario=" + encode(AccountIdentity.username(created.correo()))
                + "&enviado=" + (delivery.sent() ? "1" : "0")
                + "&destinatario=" + encode(delivery.email())
                + "&mensaje=" + encode(delivery.message()));
            return;
        }
        res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        res.setHeader("Pragma", "no-cache");
        req.setAttribute("user", user);
        req.setAttribute("active", module);
        req.setAttribute("createdUsername", AccountIdentity.username(created.correo()));
        req.setAttribute("delivery", delivery);
        try {
            req.getRequestDispatcher("/WEB-INF/views/credenciales-alta.jsp").forward(req, res);
        } finally {
            req.removeAttribute("createdUsername");
            req.removeAttribute("delivery");
        }
    }
}
