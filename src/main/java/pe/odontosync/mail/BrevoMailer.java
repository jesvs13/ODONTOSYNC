package pe.odontosync.mail;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Locale;

/** Transactional email over HTTPS. No SMTP fallback or secret/body logging. */
public final class BrevoMailer {
    private static final URI ENDPOINT = URI.create("https://api.brevo.com/v3/smtp/email");
    private BrevoMailer() {}

    public static boolean selected() {
        return selected(System.getenv());
    }

    public static boolean selected(Map<String, String> env) {
        String provider = env.getOrDefault("ODONTOSYNC_MAIL_PROVIDER", "smtp").trim().toLowerCase(Locale.ROOT);
        if (!provider.equals("smtp") && !provider.equals("brevo")) {
            throw new IllegalArgumentException("Proveedor de correo no válido.");
        }
        return provider.equals("brevo");
    }

    public static boolean configured(Map<String, String> env) {
        return !env.getOrDefault("ODONTOSYNC_BREVO_API_KEY", "").isBlank()
            && !env.getOrDefault("ODONTOSYNC_BREVO_FROM", "").isBlank();
    }

    private static class ClientHolder {
        private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    /** Initialize the shared HTTP/TLS client locally. Does not contact Brevo or send email. */
    public static void warmUpClient() {
        ClientHolder.CLIENT.sslContext();
    }

    public static void send(String recipient, String subject, String plain, String html) throws IOException {
        Map<String, String> env = System.getenv();
        if (!selected(env) || !configured(env)
            || !"true".equalsIgnoreCase(env.get("ODONTOSYNC_REAL_EMAIL"))
            || "true".equalsIgnoreCase(env.get("ODONTOSYNC_DEMO_MODE"))) {
            throw new IOException("El envío real por Brevo no está habilitado o configurado.");
        }
        String payload = payload(env.get("ODONTOSYNC_BREVO_FROM").trim(), recipient, subject, plain, html);
        try {
            HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(15))
                .header("api-key", env.get("ODONTOSYNC_BREVO_API_KEY").trim())
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8)).build();
            int status = ClientHolder.CLIENT.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status != 201) throw new IOException("Brevo rechazó el envío (HTTP " + status + ").");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Envío por Brevo interrumpido.");
        } catch (IllegalArgumentException ex) {
            throw new IOException("Configuración de Brevo no válida.");
        }
    }

    static String payload(String from, String to, String subject, String plain, String html) {
        return "{\"sender\":{\"name\":\"OdontoSync\",\"email\":" + json(from)
            + "},\"to\":[{\"email\":" + json(to) + "}],\"subject\":" + json(subject)
            + ",\"textContent\":" + json(plain)
            + (html == null ? "" : ",\"htmlContent\":" + json(html)) + "}";
    }

    static String json(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (c < 32 || Character.isSurrogate(c)) result.append(String.format(Locale.ROOT, "\\u%04x", (int)c));
                    else result.append(c);
                }
            }
        }
        return result.append('"').toString();
    }
}
