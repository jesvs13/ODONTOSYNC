package pe.odontosync.dao;

import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.List;
import pe.odontosync.model.PacienteOpcion;
import pe.odontosync.model.RecetaResumen;
import pe.odontosync.model.RecetaCitaOpcion;
import pe.odontosync.model.RecetaMedicamento;

/** Operaciones funcionales del módulo Recetas. */
public interface RecetaCrudDAO extends RecetaDAO {
    RecetaResumen findById(long clinicId, long dentistUserId, long recipeId) throws SQLException;

    List<RecetaResumen> findByPatient(long clinicId, long dentistUserId, long patientId) throws SQLException;

    List<PacienteOpcion> findPatientsByDentist(long clinicId, long dentistUserId) throws SQLException;

    default List<RecetaResumen> findByAppointment(long clinicId, long dentistUserId, long patientId, long appointmentId) throws SQLException {
        throw new SQLFeatureNotSupportedException("Consulta de recetas por cita no implementada.");
    }

    default List<RecetaCitaOpcion> findEligibleAppointments(long clinicId, long dentistUserId, long patientId) throws SQLException {
        throw new SQLFeatureNotSupportedException("Consulta de citas no implementada.");
    }

    long create(
        long clinicId,
        long dentistUserId,
        long patientId,
        long appointmentId,
        String medications,
        String indications
    ) throws SQLException;
    /** Debe guardar cabecera y todos los detalles en una sola transacción. */
    default long createStructured(
        long clinicId,
        long dentistUserId,
        long patientId,
        long appointmentId,
        List<RecetaMedicamento> items,
        String general
    ) throws SQLException {
        // No degradar una receta estructurada al formato histórico de texto.
        throw new SQLFeatureNotSupportedException("Persistencia de recetas estructuradas no implementada.");
    }
}
