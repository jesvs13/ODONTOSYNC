package pe.odontosync.config;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClinicTimeTest {
    @Test void displaysPaymentInLima() {
        assertEquals("2026-12-03 16:42:00", ClinicTime.paymentDate(Instant.parse("2026-12-03T21:42:00Z").getEpochSecond()));
    }
    @Test void crossesMidnightCorrectly() {
        assertEquals("2026-12-02 23:30:00", ClinicTime.paymentDate(Instant.parse("2026-12-03T04:30:00Z").getEpochSecond()));
    }
}
