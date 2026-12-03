package pe.odontosync.demo;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DemoConfigTest {
 @Test void separateDatabaseRequired(){
    assertThrows(IllegalStateException.class,()->DemoConfig.settings(Map.of("ODONTOSYNC_DB_URL","jdbc:mysql://localhost:3306/odontosync")));
    assertThrows(IllegalStateException.class,()->DemoConfig.settings(Map.of("ODONTOSYNC_DEMO_DB_URL","jdbc:mysql://localhost:3306/odontosync","ODONTOSYNC_DEMO_DB_USER","odemo_app","ODONTOSYNC_DEMO_DB_PASSWORD","test")));
 }
 @Test void safeDemoConfiguration(){
    var s=DemoConfig.settings(Map.of("ODONTOSYNC_DEMO_DB_URL","jdbc:mysql://db:3306/odemo_control","ODONTOSYNC_DEMO_DB_USER","odemo_app","ODONTOSYNC_DEMO_DB_PASSWORD","test"));
    assertTrue(s.url().contains("odemo_control?"));assertEquals("odemo_app",s.user());
 }
 @Test void rejectsRoot(){assertThrows(IllegalStateException.class,()->DemoConfig.settings(Map.of("ODONTOSYNC_DEMO_DB_URL","jdbc:mysql://db:3306/odemo_control","ODONTOSYNC_DEMO_DB_USER","root","ODONTOSYNC_DEMO_DB_PASSWORD","test")));}
 @Test void cloudCapacity(){
    assertEquals(6,DemoConfig.slots(Map.of()));
    assertEquals(3,DemoConfig.slots(Map.of("ODONTOSYNC_DEMO_SLOTS","3")));
    for(String invalid: new String[]{"0","7","-1","","three"})
        assertThrows(IllegalStateException.class,()->DemoConfig.slots(Map.of("ODONTOSYNC_DEMO_SLOTS",invalid)));
 }
 @Test void fixedSchemas(){assertTrue(DemoConfig.slotName("odemo_slot01"));assertTrue(DemoConfig.slotName("odemo_slot06"));assertFalse(DemoConfig.slotName("odontosync"));assertFalse(DemoConfig.slotName("odemo_slot07"));}
 @Test void restrictedRoutes(){assertTrue(DemoConfig.blocked("/modulo/saas","GET"));assertTrue(DemoConfig.blocked("/modulo/placas","POST"));assertTrue(DemoConfig.blocked("/modulo/placas/archivo","GET"));assertTrue(DemoConfig.blocked("/restablecer-password","POST"));assertFalse(DemoConfig.blocked("/agenda","POST"));}
}
