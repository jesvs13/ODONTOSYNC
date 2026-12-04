package pe.odontosync.config;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static pe.odontosync.config.PerformanceLog.Stage.*;

final class StartupWarmupTest {
    @Test void disabledByDefault() {
        assertFalse(StartupWarmup.enabled(Map.of()));
    }

    @Test void explicitOptInOutsideDemo() {
        assertTrue(StartupWarmup.enabled(Map.of("ODONTOSYNC_APP_WARMUP", "true")));
        assertFalse(StartupWarmup.enabled(Map.of("ODONTOSYNC_APP_WARMUP", "true", "ODONTOSYNC_DEMO_MODE", "TRUE")));
    }

    @Test void brevoRequiresRealConfiguredDelivery() {
        Map<String, String> configured = Map.of(
            "ODONTOSYNC_APP_WARMUP", "true", "ODONTOSYNC_REAL_EMAIL", "true",
            "ODONTOSYNC_MAIL_PROVIDER", "brevo", "ODONTOSYNC_BREVO_API_KEY", "test-only",
            "ODONTOSYNC_BREVO_FROM", "sender@example.invalid");
        assertTrue(StartupWarmup.warmBrevo(configured));
        assertFalse(StartupWarmup.warmBrevo(Map.of("ODONTOSYNC_APP_WARMUP", "true")));
        var demo = new java.util.HashMap<>(configured);
        demo.put("ODONTOSYNC_DEMO_MODE", "true");
        assertFalse(StartupWarmup.warmBrevo(demo));
    }

    @Test void optionalFailureDoesNotPreventNextStep() {
        AtomicInteger count = new AtomicInteger();
        assertFalse(StartupWarmup.runStep(WARMUP_DB, () -> { throw new IOException("test"); }));
        assertTrue(StartupWarmup.runStep(WARMUP_CRYPTO, count::incrementAndGet));
        assertEquals(1, count.get());
    }

    @Test void cryptoWarmupUsesAvailableProvider() {
        assertDoesNotThrow(StartupWarmup::warmCrypto);
    }
}
