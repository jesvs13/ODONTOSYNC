package pe.odontosync.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Additional clinical analytics; old snapshot and report contracts remain intact. */
public record ClinicalDashboardDetails(List<Metric> metrics, List<Series> series,
                                       List<DashboardReport.Stock> stock) {
    public record Metric(String label, Object value, String note) { }
    public record Series(String title, String type, String unit, List<DashboardCategory> data) { }

    public static Object ratio(BigDecimal numerator, BigDecimal denominator, int multiplier) {
        return denominator.signum() == 0 ? "Sin datos" : numerator.multiply(BigDecimal.valueOf(multiplier))
            .divide(denominator, 2, RoundingMode.HALF_UP);
    }
    public static Object percent(long numerator, long denominator) {
        return ratio(BigDecimal.valueOf(numerator), BigDecimal.valueOf(denominator), 100);
    }
    public static Object growth(BigDecimal current, BigDecimal previous) {
        return ratio(current.subtract(previous), previous, 100);
    }
    public static String display(Object value, String unit) {
        return value instanceof Number n ? (unit.equals("S/ ") ? unit : "") +
            String.format(java.util.Locale.US, "%,.2f", n.doubleValue()).replaceAll("\\.00$", "") +
            (unit.equals("%") ? "%" : "") : String.valueOf(value);
    }
}
