package pe.odontosync.controller;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import pe.odontosync.security.SaasAccess;
import static org.junit.jupiter.api.Assertions.*;
class PublicPlansServletTest {
    @Test void emptyCatalog() {
        assertEquals("{\"version\":1,\"currency\":\"PEN\",\"plans\":[]}",PublicPlansServlet.json(List.of()));
    }
    @Test void publicFieldsAndDecimal() {
        var p=new PublicPlansServlet.Plan(2,"Profesional",new BigDecimal("119.90"),5,"Clínicas");
        assertEquals("{\"version\":1,\"currency\":\"PEN\",\"plans\":[{\"id\":2,\"name\":\"Profesional\",\"price\":119.90,\"dentistLimit\":5,\"adminLimit\":1,\"receptionistLimit\":1,\"features\":31,\"description\":\"Clínicas\"}]}",PublicPlansServlet.json(List.of(p)));
    }
    @Test void escapesUntrustedDescription() {
        assertEquals("\"\\u003cscript\\u003e\\\"\\\\\\u000a\"",PublicPlansServlet.quote("<script>\"\\\n"));
    }
    @Test void publicRouteIsNotBusinessRoute() {
        assertTrue(SaasAccess.platformRoute("/api/public/planes"));
        assertFalse(SaasAccess.businessRoute("/api/public/planes"));
        assertFalse(SaasAccess.platformRoute("/api/public/planes/private"));
    }
}
