package pe.odontosync.demo;

import java.util.Map;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Separate runtime configuration; never falls back to the clinical JDBC settings. */
public final class DemoConfig {
    private DemoConfig() {}
    public static boolean enabled() { return "true".equalsIgnoreCase(System.getenv("ODONTOSYNC_DEMO_MODE")); }
    public record Settings(String url, String user, String password) {}
    public static Settings settings(Map<String,String> env) {
        String url=env.getOrDefault("ODONTOSYNC_DEMO_DB_URL", "");
        String user=env.getOrDefault("ODONTOSYNC_DEMO_DB_USER", "");
        String password=env.getOrDefault("ODONTOSYNC_DEMO_DB_PASSWORD", "");
        if (!url.matches("jdbc:mysql://[A-Za-z0-9.-]+:[0-9]{1,5}/odemo_control") || !"odemo_app".equals(user) || password.isBlank())
            throw new IllegalStateException("Configura la instancia MySQL exclusiva de demostración.");
        return new Settings(url+"?connectTimeout=5000&socketTimeout=15000&characterEncoding=UTF-8&allowPublicKeyRetrieval=false",user,password);
    }
    public static String publicUrl() { return System.getenv("ODONTOSYNC_DEMO_PUBLIC_URL"); }
    /** Keep the local default; the cloud image sets an explicit smaller limit. */
    public static int slots(Map<String,String> env) {
        String raw=env.getOrDefault("ODONTOSYNC_DEMO_SLOTS", "6");
        if (!raw.matches("[1-6]")) throw new IllegalStateException("La demo admite de 1 a 6 espacios.");
        return Integer.parseInt(raw);
    }
    // Opt-in for the cloud container; existing local demo keeps lazy preparation.
    public static boolean prewarm(Map<String,String> env) {
        return "true".equalsIgnoreCase(env.get("ODONTOSYNC_DEMO_PREWARM"));
    }
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    static boolean preparedToday(long preparedAt, long now) {
        if (preparedAt <= 0 || preparedAt > now) return false;
        Instant a = Instant.ofEpochMilli(preparedAt), b = Instant.ofEpochMilli(now);
        return a.atZone(ZoneOffset.UTC).toLocalDate().equals(b.atZone(ZoneOffset.UTC).toLocalDate())
            && a.atZone(LIMA).toLocalDate().equals(b.atZone(LIMA).toLocalDate());
    }
    public static boolean slotName(String name) { return name!=null && name.matches("odemo_slot0[1-6]"); }
    public static boolean staticPath(String path) { return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/brand/") || path.startsWith("/webjars/"); }
    public static boolean blocked(String path, String method) {
        return path.equals("/modulo/saas") || path.equals("/api/public/planes") || path.equals("/verificar-login")
            || path.equals("/olvide-password") || path.equals("/restablecer-password") || path.equals("/cambiar-password")
            || path.startsWith("/modulo/placas/") || (path.equals("/modulo/placas") && !"GET".equals(method));
    }
}
