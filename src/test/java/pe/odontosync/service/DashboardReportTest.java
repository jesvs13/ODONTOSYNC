package pe.odontosync.service;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import pe.odontosync.Role;
import pe.odontosync.model.*;

class DashboardReportTest {
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1), TO = LocalDate.of(2026, 11, 29);
    private static final ClinicaResumen CLINIC = new ClinicaResumen("Clínica San José", "20123456789", "", "", "ACTIVA");
    private static DashboardAnalyticsSnapshot snapshot() {
        return new DashboardAnalyticsSnapshot(new DashboardSummary(20,8,new BigDecimal("135.50"),75),
            List.of(new DashboardPoint("01/11/2026",BigDecimal.valueOf(8))),
            List.of(new DashboardCategory("Atendida",BigDecimal.valueOf(6))),
            List.of(new DashboardPoint("01/11/2026",new BigDecimal("135.50"))),
            List.of(new DashboardPoint("01/11/2026",BigDecimal.ONE)),
            List.of(new DashboardCategory("Dra. Ana",BigDecimal.valueOf(6))),
            List.of(new DashboardCategory("Stock bajo",BigDecimal.ONE)),
            List.of(new DashboardCategory("Efectivo",new BigDecimal("135.50"))));
    }
    @Test void generaLasCincoSeccionesEnAmbosFormatos() throws Exception {
        for (String section : List.of("resumen","citas","pacientes","finanzas","inventario")) {
            var report=DashboardReport.from(CLINIC,section,FROM,TO,"Dra. Ana",snapshot(),List.of());
            var pdf=new DashboardPdfService().generate(report);
            assertTrue(new String(pdf,StandardCharsets.ISO_8859_1).startsWith("%PDF-1.4"));
            try(var book=new XSSFWorkbook(new ByteArrayInputStream(new ReporteExcelService(null).exportDashboard(report)))) {
                assertEquals(report.tables().size(),book.getNumberOfSheets());
                assertEquals(CLINIC.nombre(),book.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
                assertEquals(CellType.NUMERIC,book.getSheetAt(0).getRow(8).getCell(1).getCellType());
            }
        }
    }
    @Test void inventarioIgnoraPeriodoEIncluyeExistenciasNumericas() throws Exception {
        var report=DashboardReport.from(CLINIC,"inventario",FROM,TO,"Dra. Ana",snapshot(),
            List.of(new DashboardReport.Stock("Guantes","Caja",new BigDecimal("1.50"),new BigDecimal("4"))));
        assertEquals("Stock vigente al generar",report.period());
        assertEquals("No aplica",report.dentist());
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(new ReporteExcelService(null).exportDashboard(report)))) {
            var row=book.getSheetAt(2).getRow(8);
            assertEquals("Guantes",row.getCell(0).getStringCellValue());
            assertEquals(1.5,row.getCell(2).getNumericCellValue(),0.0001);
        }
    }
    @Test void ocultarReportesNoEliminaPermisosPrevios() {
        assertTrue(Role.ADMINISTRADOR.allows("reportes"));
        assertFalse(Role.ADMINISTRADOR.modules().contains("reportes"));
        assertFalse(Role.RECEPCIONISTA.allows("reportes"));
        assertFalse(Role.ODONTOLOGO.allows("dashboard"));
    }
    @Test void pdfPaginaListasLargas() {
        var stock=java.util.stream.IntStream.range(0,100).mapToObj(i->new DashboardReport.Stock("Insumo "+i,"Unidad",BigDecimal.ZERO,BigDecimal.ONE)).toList();
        var report=DashboardReport.from(CLINIC,"inventario",FROM,TO,"",snapshot(),stock);
        var pdf=new String(new DashboardPdfService().generate(report),StandardCharsets.ISO_8859_1);
        assertTrue(pdf.contains("Insumo 99"));
        assertTrue(pdf.contains("Página 2"));
    }
}
