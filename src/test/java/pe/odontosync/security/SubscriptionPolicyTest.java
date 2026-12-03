package pe.odontosync.security;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
import static pe.odontosync.security.SubscriptionPolicy.*;
class SubscriptionPolicyTest {
    LocalDate end=LocalDate.of(2026,12,10);
    Rights basic=new Rights(1,1,2,0);
    Status active=new Status(State.ACTIVE,"Básico",end,basic);
    Status expired=new Status(State.EXPIRED,"Básico",end,basic);
    @Test void dates(){assertEquals(State.ACTIVE,state(end.minusDays(8),end,null));assertEquals(State.EXPIRING,state(end.minusDays(7),end,null));assertEquals(State.GRACE,state(end,end,null));assertEquals(State.GRACE,state(end.plusDays(6),end,null));assertEquals(State.EXPIRED,state(end.plusDays(7),end,null));}
    @Test void canceledImmediately(){assertEquals(State.CANCELED,state(end.minusDays(2),end,end.minusDays(2)));}
    @Test void independentLimits(){assertEquals(1,basic.limit("ADMINISTRADOR"));assertEquals(1,basic.limit("RECEPCIONISTA"));assertEquals(2,basic.limit("ODONTOLOGO"));}
    @Test void quotaIncrease(){assertThrows(IllegalArgumentException.class,()->checkIncrease(2,2,false));assertDoesNotThrow(()->checkIncrease(2,2,true));assertDoesNotThrow(()->checkIncrease(1,2,false));}
    @Test void basicKeepsClinicalCare(){assertTrue(allowed(active,"/atencion","POST",null,null));assertTrue(allowed(active,"/modulo/recetas/pdf","GET",null,null));assertTrue(allowed(active,"/modulo/placas/archivo","GET",null,null));}
    @Test void basicRestrictsPremium(){assertFalse(allowed(active,"/modulo/inventario","GET",null,null));assertFalse(allowed(active,"/modulo/placas","POST",null,null));assertFalse(allowed(active,"/modulo/dashboard","GET","finanzas",null));assertFalse(allowed(active,"/modulo/dashboard","GET"," finanzas ",null));assertFalse(allowed(active,"/modulo/dashboard","GET","resumen","pdf"));assertFalse(allowed(active,"/modulo/encuestas-pacientes","POST",null,null));}
    @Test void expiredReadOnly(){assertTrue(allowed(expired,"/historias","GET",null,null));assertTrue(allowed(expired,"/modulo/inventario","GET",null,null));assertFalse(allowed(expired,"/modulo/inventario","POST",null,null));assertFalse(allowed(expired,"/pacientes","POST",null,null));assertFalse(allowed(expired,"/atencion","POST",null,null));assertTrue(allowed(expired,"/logout","POST",null,null));assertTrue(allowed(expired,"/modulo/dashboard","GET","resumen","pdf"));}
    @Test void demoAndLegacy(){assertTrue(allowed(LEGACY,"/modulo/inventario","POST",null,null));assertTrue(allowed(LEGACY,"/modulo/dashboard","GET","finanzas","xlsx"));}
}
