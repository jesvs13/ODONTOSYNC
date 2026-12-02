package pe.odontosync.service;

import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import pe.odontosync.model.*;

class UxSnapshotTest {
    @Test void calculatesRealMetrics() {
        var ux = new UxSnapshot(5,4,4,3,1,30,10,8,List.of(),List.of());
        assertEquals(new BigDecimal("80.0"),ux.csat());
        assertEquals(new BigDecimal("40.0"),ux.nps());
        assertEquals(new BigDecimal("6.0"),ux.ces());
        assertEquals(new BigDecimal("80.0"),ux.accessRate());
    }
    @Test void noSampleIsDifferentFromZero() {
        var ux = new UxSnapshot(0,0,0,0,0,0,0,0,List.of(),List.of());
        assertNull(ux.csat()); assertNull(ux.nps()); assertNull(ux.ces()); assertNull(ux.accessRate());
        assertEquals("Sin datos",UxSnapshot.display(ux.csat(),"%"));
        var negative = new UxSnapshot(2,2,0,0,2,2,2,0,List.of(),List.of());
        assertEquals(new BigDecimal("0.0"),negative.csat());
        assertEquals(new BigDecimal("-100.0"),negative.nps());
        assertEquals(new BigDecimal("0.0"),negative.accessRate());
    }
    @Test void validatesSurveyScales() {
        assertDoesNotThrow(()->new UxSnapshot.Rating(1,0,1));
        assertDoesNotThrow(()->new UxSnapshot.Rating(5,10,7));
        assertThrows(IllegalArgumentException.class,()->new UxSnapshot.Rating(0,10,7));
        assertThrows(IllegalArgumentException.class,()->new UxSnapshot.Rating(5,11,7));
        assertThrows(IllegalArgumentException.class,()->new UxSnapshot.Rating(5,10,8));
    }
    @Test void reportUsesSameMetricsAndNoInventedData() {
        var ux = new UxSnapshot(0,0,0,0,0,0,0,0,List.of(),List.of());
        var clinic = new ClinicaResumen("Prueba","123", "", "", "ACTIVO");
        var empty = new ClinicalDashboardDetails(List.of(),List.of(),List.of());
        var report = SatisfactionReport.from(clinic,LocalDate.of(2026,12,1),LocalDate.of(2026,12,1),new SatisfactionService.Snapshot(empty,SatisfactionService.staff(ux)));
        assertEquals("Satisfacción", report.title());
        assertEquals("Sin datos", report.tables().get(2).rows().get(0).get(1));
        assertEquals("No aplica",report.dentist());
        assertEquals(6,report.tables().size());
    }
}
