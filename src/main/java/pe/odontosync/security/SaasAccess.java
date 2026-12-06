package pe.odontosync.security;
import pe.odontosync.Role;
import pe.odontosync.User;
import java.util.Set;
/** Platform routes are a positive allowlist, independent of tenant navigation. */
public final class SaasAccess {
    private SaasAccess() {}
    public static boolean businessRoute(String path) { return "/modulo/saas".equals(path); }
    // Las rutas públicas de recuperación no conceden acceso clínico: los servlets
    // mantienen su validación de token, CSRF y vigencia de credenciales.
    public static boolean platformRoute(String path) {
        return path != null && (Set.of("/", "/index.jsp", "/login", "/verificar-login", "/olvide-password", "/restablecer-password", "/logout", "/cambiar-password", "/panel", "/modulo/saas", "/api/public/planes").contains(path)
            || path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/brand/") || path.startsWith("/webjars/"));
    }
    public static boolean allowed(User user) { return user != null && user.role() == Role.SUPERADMIN && !user.mustChangePassword(); }
}
