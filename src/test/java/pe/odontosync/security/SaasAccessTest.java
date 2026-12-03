package pe.odontosync.security;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.time.LocalDate;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcSaasDAO;
class SaasAccessTest {
    private User user(Role r,boolean pending){return new User(1,2,"Prueba","Clínica",r,pending);}
    @Test void soloSuperadministradorActivado(){for(Role r:List.of(Role.ADMINISTRADOR,Role.RECEPCIONISTA,Role.ODONTOLOGO))assertFalse(SaasAccess.allowed(user(r,false)));assertFalse(SaasAccess.allowed(null));assertFalse(SaasAccess.allowed(user(Role.SUPERADMIN,true)));assertTrue(SaasAccess.allowed(user(Role.SUPERADMIN,false)));}
    @Test void separacionDeRutas(){for(String p:List.of("/pacientes","/historias","/usuarios","/modulo/dashboard","/modulo/recetas/pdf","/reportes/exportar-citas.xlsx","/encuesta","/modulo/ux-feedback"))assertFalse(SaasAccess.platformRoute(p));for(String p:List.of("/panel","/modulo/saas","/login","/cambiar-password","/logout","/webjars/chart.js/4.6.1/dist/chart.umd.min.js"))assertTrue(SaasAccess.platformRoute(p));assertTrue(Role.SUPERADMIN.modules().isEmpty());assertFalse(Role.SUPERADMIN.allows("historias"));}
    @Test void daoRechazaCuentaClinicaAntesDeConsultar(){LocalDate today=LocalDate.now();assertThrows(SecurityException.class,()->new JdbcSaasDAO().load(user(Role.ADMINISTRADOR,false),today,today,today));}
}
