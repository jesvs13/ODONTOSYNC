package pe.odontosync.security;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import pe.odontosync.mail.BrevoMailer;

/** Identidad de acceso separada de la dirección de entrega de correo. */
public final class AccountIdentity {
    private static final Pattern USER = Pattern.compile("[a-z0-9][a-z0-9._+\\-]{0,149}");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+");
    private AccountIdentity() { }
    public static String username(String alias) {
        if (alias == null) return "";
        int at = alias.indexOf('@');
        return (at < 0 ? alias : alias.substring(0, at)).trim().toLowerCase(Locale.ROOT);
    }
    public static boolean validUsername(String value) { return value != null && USER.matcher(value).matches(); }
    public static String contact(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (value.length() > 150 || !EMAIL.matcher(value).matches() || value.startsWith(".") || value.contains("..") || value.contains(".@"))
            throw new IllegalArgumentException("Ingresa un correo electrónico válido.");
        return value;
    }
    public static boolean loopbackSmtp() {
        String host=System.getenv().getOrDefault("ODONTOSYNC_SMTP_HOST", "");
        return "localhost".equalsIgnoreCase(host)||"127.0.0.1".equals(host);
    }
    /** Solo se habilita tras validar la entrega real de correo en producción. */
    public static boolean realDelivery() {
        if (pe.odontosync.demo.DemoConfig.enabled() || !"true".equalsIgnoreCase(System.getenv("ODONTOSYNC_REAL_EMAIL"))) return false;
        try {
            if (BrevoMailer.selected()) return BrevoMailer.configured(System.getenv());
        } catch (IllegalArgumentException ex) { return false; }
        return !loopbackSmtp() && !localMailpit() && !System.getenv().getOrDefault("ODONTOSYNC_SMTP_HOST", "").isBlank();
    }
    public static boolean localMailpit() { return localMailpit(System.getenv()); }
    public static boolean localMailpit(Map<String,String> env) {
        String host=env.getOrDefault("ODONTOSYNC_SMTP_HOST", "");
        String url=env.getOrDefault("ODONTOSYNC_PUBLIC_URL", "http://localhost");
        try {
            String publicHost=java.net.URI.create(url).getHost();
            return "true".equalsIgnoreCase(env.getOrDefault("ODONTOSYNC_LEGACY_MAILPIT", "false"))
                && ("localhost".equalsIgnoreCase(host)||"127.0.0.1".equals(host))
                && "1025".equals(env.getOrDefault("ODONTOSYNC_SMTP_PORT", "1025"))
                && !"true".equalsIgnoreCase(env.getOrDefault("ODONTOSYNC_SMTP_AUTH", "false"))
                && ("localhost".equalsIgnoreCase(publicHost)||"127.0.0.1".equals(publicHost));
        } catch(IllegalArgumentException ex) { return false; }
    }
}
