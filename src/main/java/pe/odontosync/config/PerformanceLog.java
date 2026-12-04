package pe.odontosync.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Opt-in diagnostic timings; fixed labels only, never user or request data. */
public final class PerformanceLog {
    private static final Logger LOG = LoggerFactory.getLogger(PerformanceLog.class);
    private static final boolean ENABLED = "true".equalsIgnoreCase(System.getenv("ODONTOSYNC_PERF_LOG"));
    public enum Stage { DB_ACQUIRE, DB_DEDICATED, ACCESS_CREDENTIAL, ACCESS_SUBSCRIPTION, PROTECTED_CONTROLLER, HEART_TELEMETRY, LOGIN_FIRST_FACTOR, LOGIN_RECIPIENT, LOGIN_MAIL, LOGIN_OTP_CHECK, LOGIN_OTP_COMPLETE, SAAS_DATA, SAAS_VIEW, DEMO_ENTER, DEMO_PREPARE, WARMUP_DB, WARMUP_CRYPTO, WARMUP_BREVO_CLIENT }
    private PerformanceLog() { }
    public static long start() { return System.nanoTime(); }
    public static void end(Stage stage, long start) {
        if (ENABLED) LOG.info("PERF stage={} duration_ms={}", stage, (System.nanoTime() - start) / 1_000_000L);
    }
}
