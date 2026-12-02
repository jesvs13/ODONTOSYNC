package pe.odontosync.service;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.io.ByteArrayInputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcClinicalDashboardDAO;
import pe.odontosync.model.*;
import static pe.odontosync.model.ClinicalDashboardDetails.*;

class ClinicalDashboardDetailsTest {
    @Test void tasasSinDenominadorNoInventanResultados() {
        assertEquals("Sin datos", percent(0,0));
        assertEquals("Sin datos", growth(BigDecimal.TEN,BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.00"),percent(0,5));
        assertEquals(new BigDecimal("11.11"),percent(10,90));
        assertEquals(new BigDecimal("66.67"),percent(2,3));
    }
    @Test void variacionAdmiteIncrementoCaidaYCero() {
        assertEquals(new BigDecimal("20.00"),growth(new BigDecimal("120"),new BigDecimal("100")));
        assertEquals(new BigDecimal("-25.00"),growth(new BigDecimal("75"),new BigDecimal("100")));
        assertEquals(new BigDecimal("-100.00"),growth(BigDecimal.ZERO,BigDecimal.TEN));
        assertEquals(new BigDecimal("0.00"),growth(BigDecimal.TEN,BigDecimal.TEN));
    }
    @Test void importesYPresentacion() {
        assertEquals(new BigDecimal("33.33"),ratio(BigDecimal.valueOf(100),BigDecimal.valueOf(3),1));
        assertEquals("S/ 1,234.50",display(new BigDecimal("1234.50"),"S/ "));
        assertEquals("0%",display(BigDecimal.ZERO,"%"));
        assertEquals("Sin datos",display("Sin datos","%"));
    }
    @Test void rechazaRolNoAutorizadoAntesDeConectar() {
        var dao=new JdbcClinicalDashboardDAO();
        var date=LocalDate.of(2026,12,1);
        for (var role:List.of(Role.ODONTOLOGO,Role.RECEPCIONISTA)) {
            var user=new User(1,1,"Prueba","Clínica",role);
            assertThrows(IllegalArgumentException.class,()->dao.load(user,date,date,null,"resumen",null,List.of()));
        }
        assertThrows(IllegalArgumentException.class,()->dao.load(null,date,date,null,"resumen",null,List.of()));
    }
    @Test void reporteConservaTablasYAnexaIndicadores() throws Exception {
        var report=new DashboardReport("Clínica","RUC","Resumen","Período","No aplica","Hoy",List.of(new DashboardReport.Table("Indicadores",List.of("Indicador","Valor"),List.of(List.<Object>of("Original",7)),false)));
        var details=new ClinicalDashboardDetails(List.of(new Metric("Variación (%)","Sin datos","Sin denominador"),new Metric("Promedio (S/)",new BigDecimal("25.50"),"Importe")),List.of(new Series("Serie adicional","bar","Cantidad",List.of(new DashboardCategory("A",BigDecimal.TEN)))),List.of());
        var extended=ClinicalDashboardReport.extend(report,details);
        assertEquals(report.tables().get(0),extended.tables().get(0));
        assertEquals(4,extended.tables().size());
        assertTrue(new String(new DashboardPdfService().generate(extended),java.nio.charset.StandardCharsets.ISO_8859_1).startsWith("%PDF-1.4"));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(new ReporteExcelService(null).exportDashboard(extended)))) {
            assertEquals(4,book.getNumberOfSheets());
            assertEquals("Sin datos",book.getSheetAt(1).getRow(8).getCell(1).getStringCellValue());
            assertEquals(25.5,book.getSheetAt(1).getRow(9).getCell(1).getNumericCellValue(),0.001);
        }
        assertEquals(report.tables().get(0),ClinicalDashboardReport.extend(report,null).tables().get(0));
    }
}
