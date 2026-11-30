package pe.odontosync.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import pe.odontosync.model.RecetaMedicamento;

/** Decodifica el formulario sin mezclar datos de diferentes medicamentos. */
record RecetaFormData(List<RecetaMedicamento> items, String general) {
    static final int MAX_ITEMS = 30;
    private static final List<String> FIELDS = List.of(
        "med_nombre", "med_concentracion", "med_presentacion", "med_dosis",
        "med_via", "med_frecuencia", "med_duracion", "med_cantidad", "med_indicaciones"
    );

    static RecetaFormData parse(Function<String, String[]> parameters) {
        String[] names = parameters.apply(FIELDS.get(0));
        if (names == null || names.length == 0 || names.length > MAX_ITEMS) {
            throw new IllegalArgumentException("Registra entre 1 y 30 medicamentos.");
        }
        List<String[]> columns = new ArrayList<>();
        for (String field : FIELDS) {
            String[] values = parameters.apply(field);
            if (values == null || values.length != names.length) {
                throw new IllegalArgumentException("El detalle de medicamentos está incompleto. Revisa el formulario.");
            }
            columns.add(values);
        }
        String[] general = parameters.apply("indicaciones_generales");
        if (general != null && general.length != 1) {
            throw new IllegalArgumentException("Indicaciones generales no válidas.");
        }
        List<RecetaMedicamento> items = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            items.add(new RecetaMedicamento(columns.get(0)[i], columns.get(1)[i],
                columns.get(2)[i], columns.get(3)[i], columns.get(4)[i],
                columns.get(5)[i], columns.get(6)[i], columns.get(7)[i], columns.get(8)[i]));
        }
        return new RecetaFormData(List.copyOf(items), general == null ? "" : general[0]);
    }
}
