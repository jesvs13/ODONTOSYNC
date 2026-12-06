package pe.odontosync.service;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.sql.SQLException;
import java.util.*;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcSaasDAO;
import pe.odontosync.model.SaasSnapshot;
import pe.odontosync.model.DashboardReport;
import pe.odontosync.security.*;

public final class SaasService {
    private final JdbcSaasDAO dao=new JdbcSaasDAO();
    public static LocalDate today(){return LocalDate.now(ZoneId.of("America/Lima"));}
    public SaasSnapshot load(User u,LocalDate from,LocalDate to)throws SQLException{
        if(from==null||to==null||from.isAfter(to)||to.isAfter(today())||ChronoUnit.DAYS.between(from,to)>366)throw new IllegalArgumentException("Selecciona un período válido de hasta 367 días.");
        return dao.load(u,from,to,today());
    }
    public void verifyOwner(User u)throws SQLException{dao.verifyOwner(u);}
    public long enroll(User u,long clinic)throws SQLException{return dao.enroll(u,clinic,today());}
    public CreatedAccount createClinic(User u,String name,String ruc,String email,String phone,String address,String first,String last,String secondLast,String adminEmail,String dni)throws SQLException{
        if(!SaasAccess.allowed(u))throw new SecurityException("Acceso restringido.");
        String tax=optional(ruc,11);if(tax!=null&&!tax.matches("[0-9]{11}"))throw new IllegalArgumentException("El RUC debe tener 11 dígitos.");
        String names=text(first,100),firstSurname=text(last,100),second=optional(secondLast,100);
        String surnames=text(firstSurname+(second==null?"":" "+second),100);
        String normalizedDni=DniPolicy.normalize(dni);
        String clinicName=text(name,150),clinicEmail=email(email,false),clinicPhone=optional(phone,20),clinicAddress=optional(address,255),contact=AccountIdentity.contact(adminEmail);
        var generator=new CorreoInstitucionalService(new pe.odontosync.dao.JdbcUsuarioDAO()::emailExistsGlobally);
        return new TemporaryAccountCredentials().create(generator,names,firstSurname,second,
            (alias,hash)->dao.createClinic(u,clinicName,tax,clinicEmail,clinicPhone,clinicAddress,names,surnames,alias,contact,hash,normalizedDni,today()));
    }
    public long updateClinic(User u,long clinic,String name,String ruc,String email,String expectedName,String expectedRuc,String expectedEmail,String reason)throws SQLException{
        String tax=optional(ruc,11);
        if(tax!=null&&!tax.matches("[0-9]{11}"))throw new IllegalArgumentException("El RUC debe tener 11 dígitos.");
        return dao.updateClinic(u,clinic,text(name,150),tax,email(email,false),expectedName,expectedRuc,expectedEmail,text(reason,250));
    }
    public List<SaasSnapshot.ClinicChange> clinicHistory(User u,long clinic,long before)throws SQLException{return dao.clinicHistory(u,clinic,before);}
    public long plan(User u,long id,String name,String price,int limit,String description,boolean active,int admins,int receptionists,int features)throws SQLException{
        if(limit<1||limit>1000)throw new IllegalArgumentException("Límite de odontólogos no válido.");
        if(admins<1||admins>1000||receptionists<0||receptionists>1000||features<0||features>31)throw new IllegalArgumentException("Cupos o prestaciones no válidos.");
        return dao.plan(u,id,id==0?text(name,80):"",money(price,true),limit,text(description,255),active,admins,receptionists,features);
    }
    public long subscribe(User u,long clinic,long plan,boolean renewal)throws SQLException{return dao.subscribe(u,clinic,plan,renewal,today());}
    public long cancel(User u,long clinic)throws SQLException{return dao.cancel(u,clinic,today());}
    public long pay(User u,long term,LocalDate date,String amount,String method,String ref)throws SQLException{
        if(!List.of("Transferencia","Efectivo","Tarjeta","Yape","Plin","Otro").contains(method))throw new IllegalArgumentException("Método no válido.");
        return dao.pay(u,term,date,money(amount,false),method,text(ref,100),today());
    }
    private static String text(String s,int max){s=s==null?"":s.trim();if(s.isEmpty()||s.length()>max||s.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Completa los campos con valores válidos.");return s;}
    private static String optional(String s,int max){return s==null||s.isBlank()?null:text(s,max);}
    private static String email(String s,boolean required){String v=required?text(s,150):optional(s,150);if(v!=null&&!v.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw new IllegalArgumentException("Correo no válido.");return v==null?null:v.toLowerCase(Locale.ROOT);}
    public static BigDecimal money(String raw,boolean allowZero){if(raw==null||!raw.matches("[0-9]{1,8}(\\.[0-9]{1,2})?"))throw new IllegalArgumentException("Importe no válido.");BigDecimal v=new BigDecimal(raw).setScale(2);if(!allowZero&&v.signum()==0)throw new IllegalArgumentException("El importe debe ser mayor que cero.");return v;}
    public DashboardReport report(SaasSnapshot s){
        List<DashboardReport.Table> tables=new ArrayList<>();
        tables.add(new DashboardReport.Table("Indicadores SaaS",List.of("Indicador","Valor"),s.metrics().stream().map(m->List.of((Object)m.name(),m.value())).toList(),false));
        tables.add(points("Evolución MRR","Importe (S/)",s.trend(true)));tables.add(points("Evolución clientes","Clínicas",s.trend(false)));
        tables.add(points("Clientes por plan","Clínicas",s.planDistribution()));tables.add(points("MRR por plan","Importe (S/)",s.planRevenue()));
        tables.add(new DashboardReport.Table("Cobros del período",List.of("Clínica","Fecha","Importe (S/)","Método"),s.payments.stream().map(p->List.<Object>of(p.clinic(),p.date().toString(),p.amount(),p.method())).toList(),false));
        return new DashboardReport("OdontoSync Business","—","Dashboard SaaS",s.from+" – "+s.to,"No aplica",LocalDateTime.now(ZoneId.of("America/Lima")).toString(),List.copyOf(tables));
    }
    private DashboardReport.Table points(String name,String unit,List<SaasSnapshot.Point> points){return new DashboardReport.Table(name,List.of("Concepto",unit),points.stream().map(p->List.<Object>of(p.label(),p.value())).toList(),true);}
}
