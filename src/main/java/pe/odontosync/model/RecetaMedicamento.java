package pe.odontosync.model;

/** Datos de un medicamento prescrito; no calcula ni modifica la posología. */
public record RecetaMedicamento(
    String nombre,
    String concentracion,
    String presentacion,
    String dosis,
    String viaAdministracion,
    String frecuencia,
    String duracion,
    String cantidadTotal,
    String indicaciones
) { }
