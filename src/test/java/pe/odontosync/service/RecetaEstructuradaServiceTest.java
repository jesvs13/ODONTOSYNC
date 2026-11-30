package pe.odontosync.service;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.RecetaCrudDAO;
import pe.odontosync.model.PacienteOpcion;
import pe.odontosync.model.RecetaMedicamento;
import pe.odontosync.model.RecetaResumen;

/** Contrato RED de emisión estructurada. Datos sintéticos, no prescripciones clínicas. */
class RecetaEstructuradaServiceTest {
    private final FakeRecetaDAO dao = new FakeRecetaDAO();
    private final RecetaService service = new RecetaService(dao);

    @Test
    void emiteUnaRecetaConVariosMedicamentosEnOrdenYSinMezclarIndicaciones() throws Exception {
        RecetaMedicamento a = medicamento("Medicamento A");
        RecetaMedicamento b = new RecetaMedicamento("Medicamento B", "Concentración B",
            "Presentación B", "Dosis B", "Vía B", "Frecuencia B", "Duración B",
            "Cantidad B", "Instrucción B");
        assertEquals(801L, service.createStructured(dentist(), 31, 158, List.of(a, b), "Indicaciones generales"));
        assertEquals(158L, dao.appointmentId);
        assertEquals(1, dao.calls);
        assertEquals(5L, dao.clinicId);
        assertEquals(44L, dao.dentistUserId);
        assertEquals(31L, dao.patientId);
        assertEquals(List.of(a, b), dao.items);
        assertEquals("Indicaciones generales", dao.general);
    }

    @Test
    void aceptaUnMedicamentoConIndicacionesAdicionalesOpcionales() throws Exception {
        RecetaMedicamento a = new RecetaMedicamento("Medicamento A", "Concentración A",
            "Presentación A", "Dosis A", "Vía A", "Frecuencia A", "Duración A", "Cantidad A", null);
        service.createStructured(dentist(), 31, 158, List.of(a), null);
        assertEquals(1, dao.items.size());
        assertEquals("", dao.items.get(0).indicaciones());
        assertEquals("", dao.general);
    }

    @Test
    void eliminaEspaciosExterioresSinCambiarContenidoPrescrito() throws Exception {
        RecetaMedicamento a = new RecetaMedicamento(" Medicamento A ", " Concentración A ",
            " Presentación A ", " Dosis A ", " Vía A ", " Frecuencia A ",
            " Duración A ", " Cantidad A ", " Instrucción A ");
        service.createStructured(dentist(), 31, 158, List.of(a), "  Indicaciones generales  ");
        assertEquals(List.of(medicamento("Medicamento A")), dao.items);
        assertEquals("Indicaciones generales", dao.general);
    }

    @Test
    void rechazaRecetaSinMedicamentos() {
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158, List.of(), ""));
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158, null, ""));
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaDetalleNulo() {
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158,
            Arrays.asList(medicamento("Medicamento A"), null), ""));
        assertEquals(0, dao.calls);
    }

    @Test
    void exigeTodosLosCamposEstructuradosDeCadaMedicamento() {
        String[] values = {"Medicamento A", "Concentración A", "Presentación A", "Dosis A", "Vía A",
            "Frecuencia A", "Duración A", "Cantidad A"};
        for (int i = 0; i < values.length; i++) {
            String[] copy = values.clone();
            copy[i] = "   ";
            RecetaMedicamento invalid = new RecetaMedicamento(copy[0], copy[1], copy[2], copy[3],
                copy[4], copy[5], copy[6], copy[7], "");
            assertThrows(IllegalArgumentException.class,
                () -> service.createStructured(dentist(), 31, 158, List.of(invalid), ""), "Campo requerido " + i);
        }
        assertEquals(0, dao.calls);
    }

    @Test
    void noGuardaCabeceraSiSegundoMedicamentoEsInvalido() {
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158,
            List.of(medicamento("Medicamento A"), medicamento("")), ""));
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaNombreExcesivamenteLargo() {
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158,
            List.of(medicamento("A".repeat(10000))), ""));
        assertEquals(0, dao.calls);
    }

    @Test
    void conservaLimiteDe5000CaracteresEnIndicacionesGenerales() {
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, 158,
            List.of(medicamento("Medicamento A")), "A".repeat(5001)));
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaAdministradorRecepcionistaYSesionAusente() {
        for (User actor : Arrays.asList(new User(1, 5, "Admin", "Clínica", Role.ADMINISTRADOR),
            new User(2, 5, "Recepción", "Clínica", Role.RECEPCIONISTA), null)) {
            assertThrows(IllegalArgumentException.class, () -> service.createStructured(actor, 31, 158,
                List.of(medicamento("Medicamento A")), ""));
        }
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaPacienteSinIdentificadorValido() {
        for (long id : new long[] {0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), id, 158,
                List.of(medicamento("Medicamento A")), ""));
        }
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaPacienteNoAutorizadoPorPersistencia() {
        dao.denied = true;
        assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 99, 158,
            List.of(medicamento("Medicamento A")), ""));
        assertEquals(1, dao.calls);
        assertNull(dao.items);
    }

    @Test
    void propagaErrorSqlSinReintentarNiGuardarComoRecetaDeTexto() {
        dao.failure = new SQLException("Error simulado al guardar el detalle");
        SQLException actual = assertThrows(SQLException.class, () -> service.createStructured(dentist(), 31, 158,
            List.of(medicamento("Medicamento A")), ""));
        assertSame(dao.failure, actual);
        assertEquals(1, dao.calls);
        assertNull(dao.items);
    }

    @Test
    void conservaConsultaDeRecetaHistoricaSinDetalleEstructurado() throws Exception {
        RecetaResumen result = service.detail(dentist(), 700);
        assertEquals(700L, result.idReceta());
        assertEquals("Texto histórico de medicamentos", result.medicamentos());
        assertEquals("Texto histórico de indicaciones", result.indicaciones());
        assertEquals(0, dao.calls);
    }

    @Test
    void rechazaCitaSinIdentificadorAntesDePersistir() {
        for (long id : new long[] {0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> service.createStructured(dentist(), 31, id,
                List.of(medicamento("Medicamento A")), ""));
        }
        assertEquals(0, dao.calls);
    }

    private static User dentist() {
        return new User(44, 5, "Odontólogo de prueba", "Clínica", Role.ODONTOLOGO);
    }

    private static RecetaMedicamento medicamento(String nombre) {
        return new RecetaMedicamento(nombre, "Concentración A", "Presentación A", "Dosis A",
            "Vía A", "Frecuencia A", "Duración A", "Cantidad A", "Instrucción A");
    }

    private static final class FakeRecetaDAO implements RecetaCrudDAO {
        int calls;
        long clinicId, dentistUserId, patientId, appointmentId;
        List<RecetaMedicamento> items;
        String general;
        boolean denied;
        SQLException failure;

        // Nuevo contrato: una sola operación de persistencia para cabecera y detalle.
        @Override
        public long createStructured(long clinicId, long dentistUserId, long patientId,
            long appointmentId,
                                     List<RecetaMedicamento> items, String general) throws SQLException {
            calls++;
            if (denied) throw new IllegalStateException("Paciente no autorizado para esta clínica y odontólogo.");
            if (failure != null) throw failure;
            this.clinicId = clinicId;
            this.dentistUserId = dentistUserId;
            this.patientId = patientId;
            this.appointmentId = appointmentId;
            this.items = List.copyOf(items);
            this.general = general;
            return 801;
        }

        @Override
        public long create(long clinicId, long dentistUserId, long patientId, long appointmentId, String medications, String indications) {
            throw new AssertionError("La emisión estructurada no debe usar el alta histórica de texto.");
        }

        @Override
        public RecetaResumen findById(long clinicId, long dentistUserId, long recipeId) {
            assertEquals(5L, clinicId);
            assertEquals(44L, dentistUserId);
            assertEquals(700L, recipeId);
            return new RecetaResumen(700, 31, "2026-11-19 20:00", "Paciente de prueba",
                "Texto histórico de medicamentos", "Texto histórico de indicaciones");
        }

        @Override public List<RecetaResumen> findByDentist(long clinicId, long dentistUserId) { return List.of(); }
        @Override public List<RecetaResumen> findByPatient(long clinicId, long dentistUserId, long patientId) { return List.of(); }
        @Override public List<PacienteOpcion> findPatientsByDentist(long clinicId, long dentistUserId) { return List.of(); }
    }
}
