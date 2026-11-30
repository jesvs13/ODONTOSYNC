package pe.odontosync.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecetaFormDataTest {
    private static final List<String> FIELDS = List.of("med_nombre", "med_concentracion",
        "med_presentacion", "med_dosis", "med_via", "med_frecuencia", "med_duracion",
        "med_cantidad", "med_indicaciones");

    @Test void conservaOrdenYDatosIndependientes() {
        var form = sample();
        form.put("indicaciones_generales", new String[]{"Control posterior"});
        var draft = RecetaFormData.parse(form::get);
        assertEquals(2, draft.items().size());
        assertEquals("med_nombre A", draft.items().get(0).nombre());
        assertEquals("med_dosis A", draft.items().get(0).dosis());
        assertEquals("med_nombre B", draft.items().get(1).nombre());
        assertEquals("med_frecuencia B", draft.items().get(1).frecuencia());
        assertEquals("med_indicaciones B", draft.items().get(1).indicaciones());
        assertEquals("Control posterior", draft.general());
    }

    @Test void aceptaIndicacionesOpcionalesVacias() {
        var form = sample();
        form.put("med_indicaciones", new String[]{"", ""});
        var draft = RecetaFormData.parse(form::get);
        assertEquals("", draft.general());
        assertEquals("", draft.items().get(0).indicaciones());
    }

    @Test void rechazaColumnasDesalineadasOAusentes() {
        var form = sample();
        form.put("med_dosis", new String[]{"A"});
        assertThrows(IllegalArgumentException.class, () -> RecetaFormData.parse(form::get));
        form.remove("med_dosis");
        assertThrows(IllegalArgumentException.class, () -> RecetaFormData.parse(form::get));
    }

    @Test void rechazaFormularioAntiguoYExcesoDeMedicamentos() {
        Map<String, String[]> form = new HashMap<>();
        form.put("medicamentos", new String[]{"Texto anterior"});
        assertThrows(IllegalArgumentException.class, () -> RecetaFormData.parse(form::get));
        form.put("med_nombre", new String[31]);
        assertThrows(IllegalArgumentException.class, () -> RecetaFormData.parse(form::get));
    }

    @Test void rechazaIndicacionesGeneralesDuplicadas() {
        var form = sample();
        form.put("indicaciones_generales", new String[]{"A", "B"});
        assertThrows(IllegalArgumentException.class, () -> RecetaFormData.parse(form::get));
    }

    private Map<String, String[]> sample() {
        Map<String, String[]> result = new HashMap<>();
        for (String field : FIELDS) result.put(field, new String[]{field + " A", field + " B"});
        return result;
    }
}
