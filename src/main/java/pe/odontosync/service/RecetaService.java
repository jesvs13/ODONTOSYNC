package pe.odontosync.service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.RecetaCrudDAO;
import pe.odontosync.model.PacienteOpcion;
import pe.odontosync.model.RecetaResumen;
import pe.odontosync.model.RecetaCitaOpcion;
import pe.odontosync.model.RecetaMedicamento;

/** Reglas de negocio para emitir y consultar recetas médicas. */
public final class RecetaService {
    private static final int MAX_MEDICATIONS = 5000;
    private static final int MAX_INDICATIONS = 5000;
    private static final int MAX_ITEM_FIELD = 200;

    private final RecetaCrudDAO dao;

    public RecetaService(RecetaCrudDAO dao) {
        this.dao = dao;
    }

    public boolean canCreate(Role role) {
        return role == Role.ODONTOLOGO;
    }

    public List<RecetaResumen> history(User current) throws SQLException {
        requireDentist(current);
        return dao.findByDentist(current.clinicId(), current.id());
    }

    public RecetaResumen detail(User current, long recipeId) throws SQLException {
        requireDentist(current);
        requirePositiveId(recipeId, "Selecciona una receta válida.");

        RecetaResumen recipe = dao.findById(current.clinicId(), current.id(), recipeId);
        if (recipe == null) {
            throw new IllegalArgumentException(
                "La receta no existe o no está disponible para este odontólogo."
            );
        }
        return recipe;
    }

    public List<PacienteOpcion> patients(User current) throws SQLException {
        requireDentist(current);
        return dao.findPatientsByDentist(current.clinicId(), current.id());
    }

    public List<RecetaResumen> historyForPatient(User current, long patientId) throws SQLException {
        requireDentist(current);
        requirePositiveId(patientId, "Selecciona un paciente válido.");
        return dao.findByPatient(current.clinicId(), current.id(), patientId);
    }

    public List<RecetaResumen> historyForAppointment(User current, long patientId, long appointmentId) throws SQLException {
        requireDentist(current);
        requirePositiveId(patientId, "Selecciona un paciente válido.");
        requirePositiveId(appointmentId, "Selecciona una cita válida.");
        return dao.findByAppointment(current.clinicId(), current.id(), patientId, appointmentId);
    }

    public List<RecetaCitaOpcion> eligibleAppointments(User current, long patientId) throws SQLException {
        requireDentist(current);
        requirePositiveId(patientId, "Selecciona un paciente válido.");
        return dao.findEligibleAppointments(current.clinicId(), current.id(), patientId);
    }

    public long create(
        User current,
        long patientId,
        long appointmentId,
        String medicationsRaw,
        String indicationsRaw
    ) throws SQLException {
        requireDentist(current);
        requirePositiveId(patientId, "Selecciona un paciente válido.");
        requirePositiveId(appointmentId, "Selecciona una cita atendida.");

        String medications = required(
            medicationsRaw, MAX_MEDICATIONS, "Los medicamentos"
        );
        String indications = required(
            indicationsRaw, MAX_INDICATIONS, "Las indicaciones"
        );

        try {
            return dao.create(
                current.clinicId(),
                current.id(),
                patientId,
                appointmentId,
                medications,
                indications
            );
        } catch (IllegalStateException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }

    public long createStructured(
        User current,
        long patientId,
        long appointmentId,
        List<RecetaMedicamento> items,
        String generalRaw
    ) throws SQLException {
        requireDentist(current);
        requirePositiveId(patientId, "Selecciona un paciente válido.");
        requirePositiveId(appointmentId, "Selecciona una cita atendida.");
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Registra al menos un medicamento.");
        }

        List<RecetaMedicamento> validated = new ArrayList<>(items.size());
        for (RecetaMedicamento item : items) {
            if (item == null) {
                throw new IllegalArgumentException("El detalle del medicamento no puede estar vacío.");
            }
            validated.add(new RecetaMedicamento(
                requiredItem(item.nombre(), "Nombre del medicamento"),
                requiredItem(item.concentracion(), "Concentración"),
                requiredItem(item.presentacion(), "Presentación"),
                requiredItem(item.dosis(), "Dosis"),
                requiredItem(item.viaAdministracion(), "Vía de administración"),
                requiredItem(item.frecuencia(), "Frecuencia"),
                requiredItem(item.duracion(), "Duración"),
                requiredItem(item.cantidadTotal(), "Cantidad total"),
                boundedText(item.indicaciones(), MAX_INDICATIONS, "Indicaciones del medicamento")
            ));
        }
        String general = boundedText(generalRaw, MAX_INDICATIONS, "Indicaciones generales");

        try {
            return dao.createStructured(current.clinicId(), current.id(), patientId, appointmentId,
                List.copyOf(validated), general);
        } catch (IllegalStateException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }

    private String requiredItem(String raw, String label) {
        String value = boundedText(raw, MAX_ITEM_FIELD, label);
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + ": campo obligatorio.");
        }
        return value;
    }

    private String boundedText(String raw, int max, String label) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > max) {
            throw new IllegalArgumentException(label + ": máximo de " + max + " caracteres.");
        }
        return value;
    }

    private void requireDentist(User current) {
        if (current == null || current.role() != Role.ODONTOLOGO
            || !current.role().allows("recetas")) {
            throw new IllegalArgumentException(
                "Solo un odontólogo autorizado puede acceder a Recetas."
            );
        }
    }

    private void requirePositiveId(long id, String message) {
        if (id <= 0) {
            throw new IllegalArgumentException(message);
        }
    }

    private String required(String raw, int max, String label) {
        String value = StringUtils.trimToEmpty(raw);
        if (value.length() < 3) {
            throw new IllegalArgumentException(
                label + " deben contener al menos 3 caracteres."
            );
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(
                label + " superan el máximo de " + max + " caracteres."
            );
        }
        return value;
    }
}
