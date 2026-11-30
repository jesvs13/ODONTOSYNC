package pe.odontosync.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;
import pe.odontosync.model.RecetaMedicamento;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.PacienteOpcion;
import pe.odontosync.model.RecetaResumen;
import pe.odontosync.model.RecetaCitaOpcion;

/** Acceso JDBC a recetas con consulta y registro seguro por clínica y odontólogo. */
public final class JdbcRecetaDAO implements RecetaCrudDAO {
    private static final int QUERY_TIMEOUT_SECONDS = 8;
    private static final int MAX_SUMMARY_LENGTH = 5000;

    @FunctionalInterface
    interface ConnectionProvider {
        Connection open() throws SQLException;
    }

    private final ConnectionProvider connections;

    public JdbcRecetaDAO() {
        this(DatabaseConnection::getConnection);
    }

    JdbcRecetaDAO(ConnectionProvider connections) {
        this.connections = connections;
    }

    private static final String FIND_BY_DENTIST = """
        SELECT r.id_receta,
               r.id_paciente,
               COALESCE(r.id_cita,0) AS id_cita,
               DATE_FORMAT(r.fecha_emision,'%Y-%m-%d %H:%i') AS fecha,
               CONCAT(p.nombres,' ',p.apellidos) AS paciente,
               r.medicamentos,
               r.indicaciones,
               CONCAT(o.nombres,' ',o.apellidos) AS odontologo_emisor,
               o.numero_colegiatura AS colegiatura_emisor
        FROM recetas r
        JOIN pacientes p ON p.id_paciente=r.id_paciente
        JOIN odontologos o ON o.id_odontologo=r.id_odontologo
        WHERE p.id_clinica=? AND o.id_clinica=? AND o.id_usuario=?
        ORDER BY r.fecha_emision DESC
        LIMIT 100
        """;


    private static final String FIND_BY_ID = """
        SELECT r.id_receta,
               r.id_paciente,
               COALESCE(r.id_cita,0) AS id_cita,
               DATE_FORMAT(r.fecha_emision,'%Y-%m-%d %H:%i') AS fecha,
               CONCAT(p.nombres,' ',p.apellidos) AS paciente,
               r.medicamentos,
               r.indicaciones,
               CONCAT(autor.nombres,' ',autor.apellidos) AS odontologo_emisor,
               autor.numero_colegiatura AS colegiatura_emisor
        FROM recetas r
        JOIN pacientes p
          ON p.id_paciente=r.id_paciente
        JOIN odontologos autor
          ON autor.id_odontologo=r.id_odontologo
         AND autor.id_clinica=p.id_clinica
        WHERE r.id_receta=?
          AND p.id_clinica=?
          AND EXISTS (
              SELECT 1
              FROM citas c
              JOIN odontologos visor
                ON visor.id_odontologo=c.id_odontologo
               AND visor.id_clinica=c.id_clinica
              WHERE c.id_clinica=p.id_clinica
                AND c.id_paciente=p.id_paciente
                AND visor.id_usuario=?
                AND visor.estado='ACTIVO'
          )
        LIMIT 1
        """;


    private static final String FIND_BY_PATIENT = """
        SELECT r.id_receta,
               r.id_paciente,
               COALESCE(r.id_cita,0) AS id_cita,
               DATE_FORMAT(r.fecha_emision,'%Y-%m-%d %H:%i') AS fecha,
               CONCAT(p.nombres,' ',p.apellidos) AS paciente,
               r.medicamentos,
               r.indicaciones,
               CONCAT(autor.nombres,' ',autor.apellidos) AS odontologo_emisor,
               autor.numero_colegiatura AS colegiatura_emisor
        FROM recetas r
        JOIN pacientes p
          ON p.id_paciente=r.id_paciente
        JOIN odontologos autor
          ON autor.id_odontologo=r.id_odontologo
         AND autor.id_clinica=p.id_clinica
        WHERE p.id_clinica=?
          AND p.id_paciente=?
          AND EXISTS (
              SELECT 1
              FROM citas c
              JOIN odontologos visor
                ON visor.id_odontologo=c.id_odontologo
               AND visor.id_clinica=c.id_clinica
              WHERE c.id_clinica=p.id_clinica
                AND c.id_paciente=p.id_paciente
                AND visor.id_usuario=?
                AND visor.estado='ACTIVO'
          )
        ORDER BY r.fecha_emision DESC
        LIMIT 100
        """;

    private static final String FIND_BY_APPOINTMENT = """
        SELECT r.id_receta, r.id_paciente, r.id_cita,
               DATE_FORMAT(r.fecha_emision,'%Y-%m-%d %H:%i') AS fecha,
               CONCAT(p.nombres,' ',p.apellidos) AS paciente,
               r.medicamentos, r.indicaciones,
               CONCAT(o.nombres,' ',o.apellidos) AS odontologo_emisor,
               o.numero_colegiatura AS colegiatura_emisor
        FROM recetas r
        JOIN citas c ON c.id_cita=r.id_cita AND c.id_paciente=r.id_paciente AND c.id_odontologo=r.id_odontologo
        JOIN pacientes p ON p.id_paciente=r.id_paciente AND p.id_clinica=c.id_clinica
        JOIN odontologos o ON o.id_odontologo=r.id_odontologo AND o.id_clinica=c.id_clinica
        WHERE c.id_clinica=? AND o.id_usuario=? AND r.id_paciente=? AND r.id_cita=?
          AND o.estado='ACTIVO'
        ORDER BY r.fecha_emision DESC, r.id_receta DESC
        """;

    private static final String FIND_PATIENTS = """
        SELECT DISTINCT p.id_paciente,
               CONCAT(p.nombres,' ',p.apellidos) AS nombre,
               p.numero_documento AS documento,
               p.estado
        FROM pacientes p
        JOIN citas c
          ON c.id_paciente=p.id_paciente
         AND c.id_clinica=p.id_clinica
        JOIN odontologos o
          ON o.id_odontologo=c.id_odontologo
         AND o.id_clinica=c.id_clinica
        JOIN estados_cita ec ON ec.id_estado_cita=c.id_estado_cita
        WHERE p.id_clinica=?
          AND c.id_clinica=?
          AND o.id_clinica=?
          AND o.id_usuario=?
          AND p.estado='ACTIVO'
          AND o.estado='ACTIVO'
          AND ec.nombre IN ('CONFIRMADA','ATENDIDA')
        ORDER BY nombre
        LIMIT 100
        """;

    private static final String FIND_DENTIST = """
        SELECT id_odontologo
        FROM odontologos
        WHERE id_clinica=? AND id_usuario=? AND estado='ACTIVO'
        LIMIT 1
        """;

    private static final String ELIGIBLE_APPOINTMENTS = """
        SELECT c.id_cita, DATE_FORMAT(c.fecha,'%d/%m/%Y') AS fecha,
               COALESCE(e.nombre,'Sin especificar') AS especialidad
        FROM citas c
        JOIN pacientes p ON p.id_paciente=c.id_paciente AND p.id_clinica=c.id_clinica
        JOIN odontologos o ON o.id_odontologo=c.id_odontologo AND o.id_clinica=c.id_clinica
        JOIN estados_cita ec ON ec.id_estado_cita=c.id_estado_cita
        JOIN consultas co ON co.id_cita=c.id_cita AND co.id_odontologo=c.id_odontologo
        LEFT JOIN especialidades e ON e.id_especialidad=c.id_especialidad
        WHERE c.id_clinica=? AND o.id_usuario=? AND c.id_paciente=?
          AND ec.nombre='ATENDIDA' AND p.estado='ACTIVO' AND o.estado='ACTIVO'
        ORDER BY c.fecha DESC, c.hora_inicio DESC, c.id_cita DESC
        """;

    private static final String VALIDATE_APPOINTMENT = """
        SELECT c.id_cita
        FROM citas c
        JOIN pacientes p ON p.id_paciente=c.id_paciente AND p.id_clinica=c.id_clinica
        JOIN odontologos o ON o.id_odontologo=c.id_odontologo AND o.id_clinica=c.id_clinica
        JOIN estados_cita ec ON ec.id_estado_cita=c.id_estado_cita
        JOIN consultas co ON co.id_cita=c.id_cita AND co.id_odontologo=c.id_odontologo
        WHERE c.id_cita=? AND c.id_clinica=? AND c.id_paciente=? AND c.id_odontologo=?
          AND ec.nombre='ATENDIDA' AND p.estado='ACTIVO' AND o.estado='ACTIVO'
        FOR UPDATE OF c
        """;

    private static final String INSERT_RECIPE = """
        INSERT INTO recetas (id_paciente,id_odontologo,medicamentos,indicaciones,id_cita)
        VALUES (?,?,?,?,?)
        """;

    @Override
    public List<RecetaCitaOpcion> findEligibleAppointments(long clinicId, long dentistUserId, long patientId)
        throws SQLException {
        List<RecetaCitaOpcion> items = new ArrayList<>();
        try (Connection cn = connections.open(); PreparedStatement ps = cn.prepareStatement(ELIGIBLE_APPOINTMENTS)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, dentistUserId);
            ps.setLong(3, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(new RecetaCitaOpcion(rs.getLong("id_cita"),
                    rs.getString("fecha"), rs.getString("especialidad")));
            }
        }
        return items;
    }

    private static final String INSERT_DETAIL = """
        INSERT INTO receta_detalle
          (id_receta,orden,nombre,concentracion,presentacion,dosis,via_administracion,
           frecuencia,duracion,cantidad_total,indicaciones)
        VALUES (?,?,?,?,?,?,?,?,?,?,?)
        """;

    @Override
    public List<RecetaResumen> findByDentist(long clinicId, long dentistUserId) throws SQLException {
        List<RecetaResumen> items = new ArrayList<>();
        try (Connection cn = connections.open();
             PreparedStatement ps = cn.prepareStatement(FIND_BY_DENTIST)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, clinicId);
            ps.setLong(3, dentistUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRecipe(rs));
                }
            }
            return withDetails(cn, items);
        }
    }


    @Override
    public RecetaResumen findById(long clinicId, long dentistUserId, long recipeId)
        throws SQLException {
        try (Connection cn = connections.open();
             PreparedStatement ps = cn.prepareStatement(FIND_BY_ID)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, recipeId);
            ps.setLong(2, clinicId);
            ps.setLong(3, dentistUserId);
            RecetaResumen header;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                header = mapRecipe(rs);
            }
            return withDetails(cn, List.of(header)).get(0);
        }
    }


    @Override
    public List<RecetaResumen> findByPatient(long clinicId, long dentistUserId, long patientId)
        throws SQLException {
        List<RecetaResumen> items = new ArrayList<>();
        try (Connection cn = connections.open();
             PreparedStatement ps = cn.prepareStatement(FIND_BY_PATIENT)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, patientId);
            ps.setLong(3, dentistUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRecipe(rs));
                }
            }
            return withDetails(cn, items);
        }
    }

    @Override
    public List<RecetaResumen> findByAppointment(long clinicId, long dentistUserId, long patientId, long appointmentId)
        throws SQLException {
        List<RecetaResumen> items = new ArrayList<>();
        try (Connection cn = connections.open(); PreparedStatement ps = cn.prepareStatement(FIND_BY_APPOINTMENT)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, dentistUserId);
            ps.setLong(3, patientId);
            ps.setLong(4, appointmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(mapRecipe(rs));
            }
            return withDetails(cn, items);
        }
    }

    @Override
    public List<PacienteOpcion> findPatientsByDentist(long clinicId, long dentistUserId)
        throws SQLException {
        List<PacienteOpcion> items = new ArrayList<>();
        try (Connection cn = connections.open();
             PreparedStatement ps = cn.prepareStatement(FIND_PATIENTS)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, clinicId);
            ps.setLong(3, clinicId);
            ps.setLong(4, dentistUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new PacienteOpcion(
                        rs.getLong("id_paciente"),
                        rs.getString("nombre"),
                        rs.getString("documento"),
                        rs.getString("estado")
                    ));
                }
            }
        }
        return items;
    }

    @Override
    public long create(
        long clinicId,
        long dentistUserId,
        long patientId,
        long appointmentId,
        String medications,
        String indications
    ) throws SQLException {
        return persist(clinicId, dentistUserId, patientId, appointmentId, medications, indications, List.of());
    }

    @Override
    public long createStructured(long clinicId, long dentistUserId, long patientId, long appointmentId,
                                 List<RecetaMedicamento> items, String general) throws SQLException {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Registra al menos un medicamento.");
        }
        List<RecetaMedicamento> details = List.copyOf(items);
        return persist(clinicId, dentistUserId, patientId, appointmentId, summary(details), general, details);
    }

    /** La cabecera y todos los detalles se confirman o revierten juntos. */
    private long persist(long clinicId, long dentistUserId, long patientId, long appointmentId,
                         String medications, String indications,
                         List<RecetaMedicamento> details) throws SQLException {
        try (Connection cn = connections.open()) {
            cn.setAutoCommit(false);
            try {
                long dentistId = findDentistId(cn, clinicId, dentistUserId);
                validateAppointment(cn, clinicId, patientId, dentistId, appointmentId);
                long recipeId = insertHeader(cn, patientId, dentistId, appointmentId, medications, indications);
                if (!details.isEmpty()) {
                    insertDetails(cn, recipeId, details);
                }
                cn.commit();
                return recipeId;
            } catch (SQLException | RuntimeException ex) {
                try {
                    cn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }
    }

    private long insertHeader(Connection cn, long patientId, long dentistId, long appointmentId,
                              String medications, String indications) throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement(INSERT_RECIPE, Statement.RETURN_GENERATED_KEYS)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, patientId);
            ps.setLong(2, dentistId);
            ps.setString(3, medications);
            ps.setString(4, indications);
            ps.setLong(5, appointmentId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("No se pudo insertar la cabecera de la receta.");
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("MySQL no devolvió el identificador de la receta.");
                }
                long id = keys.getLong(1);
                if (id <= 0) throw new SQLException("Identificador de receta inválido.");
                return id;
            }
        }
    }

    private void insertDetails(Connection cn, long recipeId, List<RecetaMedicamento> details)
        throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement(INSERT_DETAIL)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            int order = 1;
            for (RecetaMedicamento item : details) {
                ps.setLong(1, recipeId);
                ps.setInt(2, order++);
                ps.setString(3, item.nombre());
                ps.setString(4, item.concentracion());
                ps.setString(5, item.presentacion());
                ps.setString(6, item.dosis());
                ps.setString(7, item.viaAdministracion());
                ps.setString(8, item.frecuencia());
                ps.setString(9, item.duracion());
                ps.setString(10, item.cantidadTotal());
                ps.setString(11, item.indicaciones());
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("No se pudo insertar un medicamento de la receta.");
                }
            }
        }
    }

    /** Resumen para listados antiguos, nunca una sustitución de la prescripción completa. */
    private String summary(List<RecetaMedicamento> items) {
        String prefix = "Receta estructurada (consultar detalle): ";
        StringBuilder value = new StringBuilder(prefix);
        for (RecetaMedicamento item : items) {
            String part = (value.length() == prefix.length() ? "" : "; ") + item.nombre();
            if (value.length() + part.length() > MAX_SUMMARY_LENGTH - 3) {
                value.append("...");
                break;
            }
            value.append(part);
        }
        return value.toString();
    }

    /** Solo consulta detalles de cabeceras previamente autorizadas por las consultas existentes. */
    private List<RecetaResumen> withDetails(Connection cn, List<RecetaResumen> headers)
        throws SQLException {
        if (headers.isEmpty()) return headers;
        String placeholders = String.join(",", Collections.nCopies(headers.size(), "?"));
        String sql = """
            SELECT id_receta,nombre,concentracion,presentacion,dosis,via_administracion,
                   frecuencia,duracion,cantidad_total,indicaciones
            FROM receta_detalle WHERE id_receta IN (
            """ + placeholders + ") ORDER BY id_receta,orden";
        Map<Long, List<RecetaMedicamento>> details = new HashMap<>();
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            for (int i = 0; i < headers.size(); i++) {
                ps.setLong(i + 1, headers.get(i).idReceta());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    details.computeIfAbsent(rs.getLong("id_receta"), id -> new ArrayList<>())
                        .add(new RecetaMedicamento(rs.getString("nombre"), rs.getString("concentracion"),
                            rs.getString("presentacion"), rs.getString("dosis"),
                            rs.getString("via_administracion"), rs.getString("frecuencia"),
                            rs.getString("duracion"), rs.getString("cantidad_total"),
                            rs.getString("indicaciones")));
                }
            }
        }
        List<RecetaResumen> result = new ArrayList<>(headers.size());
        for (RecetaResumen h : headers) {
            result.add(new RecetaResumen(h.idReceta(), h.idPaciente(), h.fecha(), h.paciente(),
                h.medicamentos(), h.indicaciones(), details.getOrDefault(h.idReceta(), List.of()),
                h.odontologoEmisor(), h.colegiaturaEmisor(), h.idCita()));
        }
        return result;
    }

    private RecetaResumen mapRecipe(ResultSet rs) throws SQLException {
        return new RecetaResumen(
            rs.getLong("id_receta"),
            rs.getLong("id_paciente"),
            rs.getString("fecha"),
            rs.getString("paciente"),
            rs.getString("medicamentos"),
            rs.getString("indicaciones"), List.of(),
            rs.getString("odontologo_emisor"), rs.getString("colegiatura_emisor"), rs.getLong("id_cita")
        );
    }

    private long findDentistId(Connection cn, long clinicId, long dentistUserId)
        throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement(FIND_DENTIST)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, clinicId);
            ps.setLong(2, dentistUserId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException(
                        "Tu cuenta no tiene un odontólogo activo asociado en esta clínica."
                    );
                }
                return rs.getLong("id_odontologo");
            }
        }
    }

    private void validateAppointment(Connection cn, long clinicId, long patientId, long dentistId, long appointmentId)
        throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement(VALIDATE_APPOINTMENT)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            ps.setLong(1, appointmentId);
            ps.setLong(2, clinicId);
            ps.setLong(3, patientId);
            ps.setLong(4, dentistId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException(
                        "La cita debe estar atendida, con consulta clínica, y corresponder al paciente, odontólogo y clínica."
                    );
                }
            }
        }
    }
}
