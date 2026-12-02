package pe.odontosync.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Agregados por clínica; nunca expone respuestas individuales. */
public record UxSnapshot(long responses, long respondents, long satisfied, long promoters,
                         long detractors, long easeSum, long activeAccounts, long recentAccess,
                         List<DashboardCategory> satisfaction, List<DashboardPoint> trend) {
    public UxSnapshot { satisfaction = List.copyOf(satisfaction); trend = List.copyOf(trend); }
    public BigDecimal csat() { return percent(satisfied, responses); }
    public BigDecimal nps() { return percent(promoters - detractors, responses); }
    public BigDecimal ces() { return divide(easeSum, responses); }
    public BigDecimal accessRate() { return percent(recentAccess, activeAccounts); }
    public static BigDecimal percent(long part, long total) {
        return total == 0 ? null : BigDecimal.valueOf(part).multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }
    private static BigDecimal divide(long sum, long count) {
        return count == 0 ? null : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
    }
    public static String display(BigDecimal value, String unit) {
        return value == null ? "Sin datos" : value.toPlainString() + unit;
    }
    public record Rating(int satisfaction, int recommendation, int ease) {
        public Rating {
            if (satisfaction < 1 || satisfaction > 5 || recommendation < 0 || recommendation > 10 || ease < 1 || ease > 7)
                throw new IllegalArgumentException("Selecciona valores válidos en las tres preguntas.");
        }
    }
}
