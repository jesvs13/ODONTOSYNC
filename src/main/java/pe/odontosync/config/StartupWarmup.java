package pe.odontosync.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pe.odontosync.mail.BrevoMailer;
import pe.odontosync.security.Passwords;
import static pe.odontosync.config.PerformanceLog.Stage.*;

/** Optional, one-time startup warmup. No login, session, email, or business-data write. */
@WebListener
public final class StartupWarmup implements ServletContextListener {
    private static final Logger LOG = LoggerFactory.getLogger(StartupWarmup.class);

    static boolean enabled(Map<String, String> env) {
        return "true".equalsIgnoreCase(env.get("ODONTOSYNC_APP_WARMUP"))
            && !"true".equalsIgnoreCase(env.get("ODONTOSYNC_DEMO_MODE"));
    }

    static boolean warmBrevo(Map<String, String> env) {
        return enabled(env) && "true".equalsIgnoreCase(env.get("ODONTOSYNC_REAL_EMAIL"))
            && "brevo".equalsIgnoreCase(env.getOrDefault("ODONTOSYNC_MAIL_PROVIDER", "").trim())
            && BrevoMailer.configured(env);
    }

    @Override
    public void contextInitialized(ServletContextEvent event) {
        Map<String, String> env = System.getenv();
        if (!enabled(env)) return;
        runStep(WARMUP_DB, StartupWarmup::warmDatabase);
        runStep(WARMUP_CRYPTO, StartupWarmup::warmCrypto);
        if (warmBrevo(env)) runStep(WARMUP_BREVO_CLIENT, BrevoMailer::warmUpClient);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        DatabaseConnection.closePool();
    }

    private static void warmDatabase() throws Exception {
        try (Connection connection = DatabaseConnection.openWarmupConnection();
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(3);
            try (ResultSet rs = statement.executeQuery("SELECT 1")) {
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new IllegalStateException("Respuesta de calentamiento inesperada.");
                }
            }
        }
    }

    static void warmCrypto() {
        // Synthetic value only; the normal password hashing algorithm remains unchanged.
        char[] sample = "odontosync-startup-warmup-not-a-credential".toCharArray();
        try {
            Passwords.hash(sample);
        } finally {
            Arrays.fill(sample, '\0');
        }
    }

    @FunctionalInterface
    interface Step { void run() throws Exception; }

    /** Each optional step is independent. Never log secrets, URLs or exception messages. */
    static boolean runStep(PerformanceLog.Stage stage, Step step) {
        long start = PerformanceLog.start();
        try {
            step.run();
            LOG.info("WARMUP stage={} result=OK", stage);
            return true;
        } catch (Exception | LinkageError ex) {
            LOG.warn("WARMUP stage={} result=FAILED error_type={}", stage, ex.getClass().getSimpleName());
            return false;
        } finally {
            PerformanceLog.end(stage, start);
        }
    }
}
