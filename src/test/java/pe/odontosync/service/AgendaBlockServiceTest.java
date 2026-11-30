package pe.odontosync.service;

import org.junit.jupiter.api.Test;
import pe.odontosync.Role;
import pe.odontosync.User;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class AgendaBlockServiceTest {
    private final LocalDate today=LocalDate.of(2026,11,30);
    @Test void partialBlockValidatesTimesAndReason(){
        var block=AgendaBlockService.validate("2026-12-01",false,"08:00","09:00","  Reunión  ",today);
        assertEquals(LocalTime.of(8,0),block.start());assertEquals(LocalTime.of(9,0),block.end());assertEquals("Reunión",block.reason());
    }
    @Test void fullDayHasNoTimes(){
        var block=AgendaBlockService.validate("2026-12-01",true,"","","Permiso",today);
        assertTrue(block.start()==null&&block.end()==null);
    }
    @Test void rejectsPastDate(){assertThrows(IllegalArgumentException.class,()->AgendaBlockService.validate("2026-11-29",true,"","","Permiso",today));}
    @Test void rejectsInvalidTimes(){
        assertThrows(IllegalArgumentException.class,()->AgendaBlockService.validate("2026-12-01",false,"09:00","08:00","Permiso",today));
        assertThrows(IllegalArgumentException.class,()->AgendaBlockService.validate("2026-12-01",false,"","","Permiso",today));
    }
    @Test void rejectsMissingOrOversizedReason(){
        assertThrows(IllegalArgumentException.class,()->AgendaBlockService.validate("2026-12-01",true,"",""," ",today));
        assertThrows(IllegalArgumentException.class,()->AgendaBlockService.validate("2026-12-01",true,"","","a".repeat(256),today));
    }
    @Test void nonAdminCannotCreateOrCancel(){
        var service=new AgendaBlockService(null);
        for(var role:ListRoles.roles){
            var user=new User(1,1,"Prueba","Clínica",role);
            assertThrows(IllegalArgumentException.class,()->service.create(user,1,"2026-12-01",true,"","","Permiso"));
            assertThrows(IllegalArgumentException.class,()->service.cancel(user,1));
        }
    }
    private static final class ListRoles {static final Role[] roles={Role.RECEPCIONISTA,Role.ODONTOLOGO};}
}
