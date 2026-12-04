package pe.odontosync.config;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Render the instant of a MySQL TIMESTAMP in the clinic's current market (Peru). */
public final class ClinicTime {
    private static final DateTimeFormatter PAYMENT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", java.util.Locale.ROOT)
        .withZone(ZoneId.of("America/Lima"));
    private ClinicTime() { }
    public static String paymentDate(long epochSeconds) {
        return PAYMENT.format(Instant.ofEpochSecond(epochSeconds));
    }
}
