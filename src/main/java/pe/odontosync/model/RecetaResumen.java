package pe.odontosync.model;

import java.util.List;

/** Resumen de una receta emitida. */
public record RecetaResumen(
    long idReceta,
    long idPaciente,
    String fecha,
    String paciente,
    String medicamentos,
    String indicaciones,
    List<RecetaMedicamento> detalle,
    String odontologoEmisor,
    String colegiaturaEmisor,
    long idCita
) {
    public RecetaResumen {
        detalle = List.copyOf(detalle);
    }

    public RecetaResumen(long idReceta, long idPaciente, String fecha, String paciente,
                         String medicamentos, String indicaciones, List<RecetaMedicamento> detalle,
                         String odontologoEmisor, String colegiaturaEmisor) {
        this(idReceta, idPaciente, fecha, paciente, medicamentos, indicaciones, detalle,
            odontologoEmisor, colegiaturaEmisor, 0L);
    }

    public RecetaResumen(long idReceta, long idPaciente, String fecha, String paciente,
                         String medicamentos, String indicaciones, List<RecetaMedicamento> detalle) {
        this(idReceta, idPaciente, fecha, paciente, medicamentos, indicaciones, detalle, "", "");
    }

    public RecetaResumen(long idReceta, long idPaciente, String fecha, String paciente,
                         String medicamentos, String indicaciones) {
        this(idReceta, idPaciente, fecha, paciente, medicamentos, indicaciones, List.of());
    }

    public boolean estructurada() {
        return !detalle.isEmpty();
    }

    /** Compatibilidad con usos previos que todavía no requieren idPaciente. */
    public RecetaResumen(
        long idReceta,
        String fecha,
        String paciente,
        String medicamentos,
        String indicaciones
    ) {
        this(idReceta, 0L, fecha, paciente, medicamentos, indicaciones);
    }

    /** Compatibilidad histórica con resúmenes sin identificadores. */
    public RecetaResumen(
        String fecha,
        String paciente,
        String medicamentos,
        String indicaciones
    ) {
        this(0L, 0L, fecha, paciente, medicamentos, indicaciones);
    }
}
