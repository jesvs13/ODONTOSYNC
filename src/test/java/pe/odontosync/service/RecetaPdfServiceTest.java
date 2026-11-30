package pe.odontosync.service;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import pe.odontosync.model.RecetaMedicamento;
import org.junit.jupiter.api.Test;
import pe.odontosync.model.ClinicaResumen;
import pe.odontosync.model.RecetaResumen;

class RecetaPdfServiceTest {

    @Test
    void generaPdfValidoConIdentidadDeLaClinica() {
        RecetaResumen receta = receta();
        ClinicaResumen clinica = clinica();

        RecetaPdfService service = new RecetaPdfService();

        byte[] pdf = service.generate(receta, clinica);

        assertNotNull(pdf);
        assertTrue(pdf.length > 100, "El PDF no debe estar vacío");

        String firma = new String(pdf, 0, 5, StandardCharsets.ISO_8859_1);
        assertEquals("%PDF-", firma, "Debe generarse un archivo PDF real");

        String contenido = new String(pdf, StandardCharsets.ISO_8859_1);
        assertTrue(
            contenido.contains("Clinica Odontologica Sonrisa Salud"),
            "El PDF debe identificar a la clínica emisora"
        );
        assertTrue(
            contenido.contains("20601234567"),
            "El PDF debe incluir el RUC de la clínica cuando está registrado"
        );
        assertFalse(
            contenido.contains("ODONTOSYNC - RECETA MEDICA"),
            "OdontoSync no debe presentarse como nombre de la clínica"
        );
    }

    @Test
    void rechazaRecetaNula() {
        RecetaPdfService service = new RecetaPdfService();

        assertThrows(
            IllegalArgumentException.class,
            () -> service.generate(null, clinica())
        );
    }

    @Test
    void rechazaClinicaNula() {
        RecetaPdfService service = new RecetaPdfService();

        assertThrows(
            IllegalArgumentException.class,
            () -> service.generate(receta(), null)
        );
    }

    @Test
    void muestraTodosLosCamposYElEmisorRealSinDuplicarResumen() {
        RecetaResumen r = structured(List.of(med("Producto A", "Nota específica A"), med("Producto B", "Nota específica B")), "Nota general");
        String pdf = content(r);
        for (String expected : List.of("MEDICAMENTO 1", "MEDICAMENTO 2", "Producto A", "Producto B",
                "Concentración: Concentración A", "Presentación: Forma A", "Dosis: Dosis A", "Vía de administración: Vía A",
                "Frecuencia: Frecuencia A", "Duración: Duración A", "Cantidad total: Cantidad A",
                "Nota específica A", "Nota específica B", "Nota general", "Profesional emisor", "COP-12345")) {
            assertTrue(pdf.contains(expected), "Falta: " + expected);
        }
        assertTrue(pdf.indexOf("Producto A") < pdf.indexOf("Producto B"));
        assertFalse(pdf.contains("RESUMEN NO PRESCRIPTIVO"));
    }

    @Test
    void paginaRecetasExtensasSinPerderElUltimoMedicamentoNiLasIndicaciones() {
        var details = java.util.stream.IntStream.rangeClosed(1, 12)
            .mapToObj(i -> med("Producto " + i, "Texto extenso ".repeat(200) + " FIN_DETALLE_" + i)).toList();
        String pdf = content(structured(details, "Texto general ".repeat(200) + " FIN_GENERAL"));
        assertFalse(pdf.contains("/Count 1 >>"));
        assertTrue(pdf.contains("MEDICAMENTO 12"));
        assertTrue(pdf.contains("FIN_DETALLE_12"));
        assertTrue(pdf.contains("FIN_GENERAL"));
        assertTrue(pdf.contains("continuación"));
    }

    @Test
    void conservaElTextoHistoricoSinInventarCampos() {
        String pdf = content(receta());
        assertTrue(pdf.contains("DICLOFENACO 20G X 7 DIAS CADA 8HRS"));
        assertTrue(pdf.contains("COMER ANTES DE CADA TOMA"));
        assertFalse(pdf.contains("MEDICAMENTO 1"));
        assertFalse(pdf.contains("Dosis:"));
    }

    @Test
    void escapaCaracteresEspecialesDelFormatoPdf() {
        String pdf = content(structured(List.of(med("Producto (A) \\ B", "Nota")), ""));
        assertTrue(pdf.contains("Producto \\(A\\) \\\\ B"));
    }

    @Test
    void conservaSimbolosUnicodeSinSustituirLaUnidad() {
        String pdf = content(structured(List.of(med("Producto μ", "Nota")), ""));
        String hex = java.util.HexFormat.of().formatHex("Nombre: Producto μ".getBytes(StandardCharsets.UTF_16BE));
        assertTrue(pdf.contains("/ActualText <FEFF" + hex + ">"));
        assertFalse(pdf.contains("Producto ?"));
    }

    private static String content(RecetaResumen r) {
        return new String(new RecetaPdfService().generate(r, clinica()), StandardCharsets.ISO_8859_1);
    }

    private static RecetaResumen structured(List<RecetaMedicamento> items, String general) {
        return new RecetaResumen(15, 31, "2026-11-29 10:00", "Paciente de prueba", "RESUMEN NO PRESCRIPTIVO",
            general, items, "Profesional emisor", "COP-12345");
    }

    private static RecetaMedicamento med(String nombre, String indicaciones) {
        return new RecetaMedicamento(nombre, "Concentración A", "Forma A", "Dosis A", "Vía A", "Frecuencia A",
            "Duración A", "Cantidad A", indicaciones);
    }

    private static RecetaResumen receta() {
        return new RecetaResumen(
            2L,
            31L,
            "2026-11-20 00:48",
            "Ana Garcia Silva",
            "DICLOFENACO 20G X 7 DIAS CADA 8HRS",
            "COMER ANTES DE CADA TOMA"
        );
    }

    private static ClinicaResumen clinica() {
        return new ClinicaResumen(
            "Clinica Odontologica Sonrisa Salud",
            "20601234567",
            "Jr. Principal 245, Bagua",
            "999111222",
            "ACTIVA"
        );
    }
}
