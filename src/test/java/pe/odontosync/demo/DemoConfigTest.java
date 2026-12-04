package pe.odontosync.demo;
import java.util.Map;
import java.time.Instant;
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
 @Test void prewarmIsOptIn(){
    assertFalse(DemoConfig.prewarm(Map.of()));
    assertFalse(DemoConfig.prewarm(Map.of("ODONTOSYNC_DEMO_PREWARM","false")));
    assertTrue(DemoConfig.prewarm(Map.of("ODONTOSYNC_DEMO_PREWARM","true")));
 }
 @Test void preparedSchemasMustBeFresh(){
    long start=Instant.parse("2026-12-03T22:00:00Z").toEpochMilli();
    assertTrue(DemoConfig.preparedToday(start, start+1000));
    assertFalse(DemoConfig.preparedToday(0,start));
    assertFalse(DemoConfig.preparedToday(start,start-1));
    assertFalse(DemoConfig.preparedToday(start,Instant.parse("2026-12-04T00:00:00Z").toEpochMilli()));
    long beforeLimaMidnight=Instant.parse("2026-12-04T04:59:00Z").toEpochMilli();
    assertFalse(DemoConfig.preparedToday(beforeLimaMidnight,Instant.parse("2026-12-04T05:00:00Z").toEpochMilli()));
 }
 @Test void fixedSchemas(){assertTrue(DemoConfig.slotName("odemo_slot01"));assertTrue(DemoConfig.slotName("odemo_slot06"));assertFalse(DemoConfig.slotName("odontosync"));assertFalse(DemoConfig.slotName("odemo_slot07"));}
 @Test void restrictedRoutes(){assertTrue(DemoConfig.blocked("/modulo/saas","GET"));assertTrue(DemoConfig.blocked("/modulo/placas","POST"));assertTrue(DemoConfig.blocked("/modulo/placas/archivo","GET"));assertTrue(DemoConfig.blocked("/restablecer-password","POST"));assertFalse(DemoConfig.blocked("/agenda","POST"));}
}
