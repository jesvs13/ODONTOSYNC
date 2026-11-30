package pe.odontosync.dao;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pe.odontosync.model.RecetaMedicamento;
import pe.odontosync.model.RecetaResumen;

/** Verifica el protocolo JDBC con conexiones simuladas; no reemplaza MySQL real. */
class JdbcRecetaDAOTest {
    private static final RecetaMedicamento A = new RecetaMedicamento("A", "C A", "P A", "D A", "V A", "F A", "T A", "Q A", "I A");
    private static final RecetaMedicamento B = new RecetaMedicamento("B", "C B", "P B", "D B", "V B", "F B", "T B", "Q B", "I B");

    @Test
    void guardaCabeceraYDetallesEnLaMismaTransaccionYEnOrden() throws Exception {
        FakeJdbc db = new FakeJdbc();
        assertEquals(801L, db.dao().createStructured(5, 44, 31, 158, List.of(A, B), "General"));
        assertEquals(List.of("begin", "header", "detail", "detail", "commit", "close"), db.events);
        assertEquals(31L, db.header.get(1));
        assertEquals(11L, db.header.get(2));
        assertEquals("General", db.header.get(4));
        assertEquals(158L, db.header.get(5));
        assertEquals(List.of(801L, 1, "A", "C A", "P A", "D A", "V A", "F A", "T A", "Q A", "I A"), db.details.get(0));
        assertEquals(List.of(801L, 2, "B", "C B", "P B", "D B", "V B", "F B", "T B", "Q B", "I B"), db.details.get(1));
    }

    @Test
    void revierteTodoSiFallaElSegundoMedicamento() {
        FakeJdbc db = new FakeJdbc();
        db.failSecond = true;
        assertThrows(SQLException.class, () -> db.dao().createStructured(5, 44, 31, 158, List.of(A, B), ""));
        assertEquals(List.of("begin", "header", "detail", "detail", "rollback", "close"), db.events);
        assertEquals(0, db.details.size());
        assertEquals(0, db.header.size());
    }

    @Test
    void noEscribeSiPacienteNoAutorizado() {
        FakeJdbc db = new FakeJdbc();
        db.patientAllowed = false;
        assertThrows(IllegalStateException.class, () -> db.dao().createStructured(5, 44, 31, 158, List.of(A), ""));
        assertEquals(List.of("begin", "rollback", "close"), db.events);
    }

    @Test
    void consultaDetalleEnOrdenSoloParaCabeceraAutorizada() throws Exception {
        FakeJdbc db = new FakeJdbc();
        db.detailRows = List.of(detailRow(A), detailRow(B));
        RecetaResumen r = db.dao().findById(5, 44, 801);
        assertEquals(List.of(A, B), r.detalle());
        assertEquals("Autor de prueba", r.odontologoEmisor());
        assertEquals("COP-12345", r.colegiaturaEmisor());
        assertEquals(true, r.estructurada());
        assertEquals(List.of(801L), db.detailIds);
        assertEquals(true, db.orderedQuery);
    }

    @Test
    void conservaRecetaHistoricaYNoConsultaDetallesSiNoTienePermiso() throws Exception {
        FakeJdbc db = new FakeJdbc();
        RecetaResumen r = db.dao().findById(5, 44, 801);
        assertEquals(false, r.estructurada());
        assertEquals(0L, r.idCita());
        assertEquals("Texto previo", r.medicamentos());
        assertEquals("Indicaciones previas", r.indicaciones());
        db.visible = false;
        db.detailIds.clear();
        assertNull(db.dao().findById(5, 44, 801));
        assertEquals(List.of(), db.detailIds);
    }

    private static Map<String,Object> detailRow(RecetaMedicamento item) {
        return Map.of("id_receta", 801L, "nombre", item.nombre(), "concentracion", item.concentracion(),
            "presentacion", item.presentacion(), "dosis", item.dosis(), "via_administracion", item.viaAdministracion(),
            "frecuencia", item.frecuencia(), "duracion", item.duracion(), "cantidad_total", item.cantidadTotal(), "indicaciones", item.indicaciones());
    }

    private static final class FakeJdbc {
        final List<String> events = new ArrayList<>();
        final Map<Integer,Object> header = new HashMap<>();
        final List<List<Object>> details = new ArrayList<>();
        final List<Object> detailIds = new ArrayList<>();
        List<Map<String,Object>> detailRows = List.of();
        boolean patientAllowed = true, visible = true, failSecond, orderedQuery;
        JdbcRecetaDAO dao() { return new JdbcRecetaDAO(this::connection); }

        Connection connection() {
            return proxy(Connection.class, (o,m,a) -> switch (m.getName()) {
                case "setAutoCommit" -> { assertEquals(false, a[0]); events.add("begin"); yield null; }
                case "prepareStatement" -> statement((String) a[0]);
                case "commit" -> { events.add("commit"); yield null; }
                case "rollback" -> { events.add("rollback"); header.clear(); details.clear(); yield null; }
                case "close" -> { events.add("close"); yield null; }
                default -> throw new AssertionError(m.getName());
            });
        }

        PreparedStatement statement(String sql) {
            String q = sql.strip();
            Map<Integer,Object> params = new HashMap<>();
            return proxy(PreparedStatement.class, (o,m,a) -> switch (m.getName()) {
                case "setLong", "setInt", "setString" -> { params.put((Integer)a[0], a[1]); yield null; }
                case "setQueryTimeout", "close" -> null;
                case "getGeneratedKeys" -> rows(List.of(Map.of("1", 801L)));
                case "executeUpdate" -> {
                    if (q.startsWith("INSERT INTO recetas ")) {
                        events.add("header"); header.putAll(params);
                    } else if (q.startsWith("INSERT INTO receta_detalle")) {
                        events.add("detail");
                        if (failSecond && details.size() == 1) throw new SQLException("fallo simulado");
                        List<Object> row = new ArrayList<>();
                        for (int i=1; i<=11; i++) row.add(params.get(i));
                        details.add(row);
                    } else throw new AssertionError(q);
                    yield 1;
                }
                case "executeQuery" -> {
                    if (q.startsWith("SELECT id_odontologo")) {
                        assertEquals(Map.of(1,5L,2,44L), params);
                        yield rows(List.of(Map.of("id_odontologo",11L)));
                    }
                    if (q.startsWith("SELECT c.id_cita")) {
                        assertEquals(Map.of(1,158L,2,5L,3,31L,4,11L), params);
                        assertTrue(q.contains("ec.nombre='ATENDIDA'"));
                        assertTrue(q.contains("JOIN consultas co ON co.id_cita=c.id_cita AND co.id_odontologo=c.id_odontologo"));
                        assertTrue(q.contains("c.id_cita=? AND c.id_clinica=? AND c.id_paciente=? AND c.id_odontologo=?"));
                        yield rows(patientAllowed ? List.of(Map.of("id_paciente",31L)) : List.of());
                    }
                    if (q.startsWith("SELECT r.id_receta")) {
                        assertEquals(Map.of(1,801L,2,5L,3,44L), params);
                        yield rows(visible ? List.of(Map.of("id_receta",801L,"id_paciente",31L,"id_cita",0L,"fecha","2026-11-29","paciente","Paciente de prueba","medicamentos","Texto previo","indicaciones","Indicaciones previas","odontologo_emisor","Autor de prueba","colegiatura_emisor","COP-12345")) : List.of());
                    }
                    if (q.contains("FROM receta_detalle")) {
                        orderedQuery = q.endsWith("ORDER BY id_receta,orden");
                        detailIds.add(params.get(1));
                        yield rows(detailRows);
                    }
                    throw new AssertionError(q);
                }
                default -> throw new AssertionError(m.getName());
            });
        }
        ResultSet rows(List<Map<String,Object>> data) {
            int[] index = {-1};
            return proxy(ResultSet.class, (o,m,a) -> switch (m.getName()) {
                case "next" -> ++index[0] < data.size();
                case "getLong" -> ((Number)data.get(index[0]).get(a[0].toString())).longValue();
                case "getString" -> (String)data.get(index[0]).get(a[0].toString());
                case "close" -> null;
                default -> throw new AssertionError(m.getName());
            });
        }
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }
}
