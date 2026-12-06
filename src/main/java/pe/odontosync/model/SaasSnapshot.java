package pe.odontosync.model;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

public final class SaasSnapshot {
    public record Clinic(long id,String name,String ruc,String email,boolean customer,LocalDate joined,long users,long activeUsers,String address) {}
    public record ClinicChange(long id,String oldName,String newName,String oldRuc,String newRuc,String oldEmail,String newEmail,long actorId,String actorName,String reason,java.time.LocalDateTime changedAt) {}
    public record Plan(long id,String name,BigDecimal price,int limit,String description,boolean active,int admins,int receptionists,int features) {
        public Plan(long id,String name,BigDecimal price,int limit,String description,boolean active){this(id,name,price,limit,description,active,1,1,31);}
    }
    public record Term(long id,long clinic,String clinicName,long plan,String planName,BigDecimal price,LocalDate start,LocalDate end,LocalDate canceled,BigDecimal paid,int admins,int receptionists,int dentists,int features) {
        public Term(long id,long clinic,String clinicName,long plan,String planName,BigDecimal price,LocalDate start,LocalDate end,LocalDate canceled,BigDecimal paid){this(id,clinic,clinicName,plan,planName,price,start,end,canceled,paid,1,1,1,31);}
        public boolean active(LocalDate date){return !date.isBefore(start)&&date.isBefore(end)&&(canceled==null||date.isBefore(canceled));}
        public String status(LocalDate date){return canceled!=null&&!date.isBefore(canceled)?"Cancelada":date.isBefore(start)?"Programada":pe.odontosync.security.SubscriptionPolicy.state(date,end,canceled)==pe.odontosync.security.SubscriptionPolicy.State.GRACE?"Período de gracia":active(date)?(end.isAfter(date.plusDays(7))?"Activa":"Próxima a vencer"):"Vencida";}
        public BigDecimal balance(){return price.subtract(paid);}
    }
    public record Payment(long id,long term,String clinic,LocalDate date,BigDecimal amount,String method,String reference) {}
    public record Metric(String name,Object value,String hint) {}
    public record Point(String label,BigDecimal value) {}
    public record Ux(long responses,long people,long satisfied,long promoters,long detractors,long ease) {
        public Object csat(){return percent(satisfied,responses);}
        public Object nps(){return percent(promoters-detractors,responses);}
        public Object ces(){return ratio(BigDecimal.valueOf(ease),responses);}
    }
    public final List<Clinic> clinics; public final List<Plan> plans; public final List<Term> terms; public final List<Payment> payments;
    public final LocalDate from,to,today; public final Ux ux;
    public SaasSnapshot(List<Clinic> clinics,List<Plan> plans,List<Term> terms,List<Payment> payments,LocalDate from,LocalDate to,LocalDate today,Ux ux){
        this.clinics=List.copyOf(clinics);this.plans=List.copyOf(plans);this.terms=List.copyOf(terms);this.payments=List.copyOf(payments);this.from=from;this.to=to;this.today=today;this.ux=ux;
    }
    public static Object ratio(BigDecimal n,long d){return d==0?"Sin datos":n.divide(BigDecimal.valueOf(d),2,RoundingMode.HALF_UP);}
    public static Object percent(long n,long d){return ratio(BigDecimal.valueOf(n).multiply(BigDecimal.valueOf(100)),d);}
    public Set<Long> active(LocalDate day){return terms.stream().filter(t->t.active(day)).map(Term::clinic).collect(Collectors.toSet());}
    public BigDecimal mrr(LocalDate day){return terms.stream().filter(t->t.active(day)).map(Term::price).reduce(BigDecimal.ZERO,BigDecimal::add);}
    public List<Metric> metrics(){
        Set<Long> opening=active(from.minusDays(1)), closing=active(to);
        long lost=opening.stream().filter(x->!closing.contains(x)).count(), retained=opening.size()-lost;
        long added=terms.stream().filter(t->t.canceled()==null||t.canceled().isAfter(t.start())).collect(Collectors.groupingBy(Term::clinic,Collectors.minBy(Comparator.comparing(Term::start)))) .values().stream().flatMap(Optional::stream).filter(t->!t.start().isBefore(from)&&!t.start().isAfter(to)&&(t.canceled()==null||t.canceled().isAfter(t.start()))).count();
        BigDecimal mrr=mrr(to), cash=payments.stream().filter(p->!p.date().isBefore(from)&&!p.date().isAfter(to)).map(Payment::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
        long renew=terms.stream().filter(t->t.active(to)&&!t.end().isAfter(to.plusDays(7))&&terms.stream().noneMatch(n->n.clinic()==t.clinic()&&n.active(t.end()))).count();
        long users=clinics.stream().mapToLong(Clinic::users).sum(), activeUsers=clinics.stream().mapToLong(Clinic::activeUsers).sum();
        long canceled=terms.stream().filter(t->t.canceled()!=null&&!t.canceled().isBefore(from)&&!t.canceled().isAfter(to)).count();
        long expired=terms.stream().filter(t->t.canceled()==null&&!t.end().isAfter(to)&&!t.end().isBefore(from)).count();
        return List.of(new Metric("Clínicas suscritas",closing.size(),"Al cierre del período"),new Metric("MRR (S/)",mrr,"Ingresos recurrentes contratados al cierre"),new Metric("ARR (S/)",mrr.multiply(BigDecimal.valueOf(12)),"MRR anualizado, no ingresos cobrados"),new Metric("ARPA (S/)",ratio(mrr,closing.size()),"MRR por clínica suscrita"),new Metric("Cobros recibidos (S/)",cash,"Pagos registrados durante el período"),new Metric("Nuevas clínicas suscritas",added,"Primera suscripción en el período"),new Metric("Crecimiento de clientes (%)",percent(closing.size()-opening.size(),opening.size()),"Respecto al inicio"),new Metric("Churn de clientes (%)",percent(lost,opening.size()),"Clientes iniciales sin suscripción al cierre"),new Metric("Retención (%)",percent(retained,opening.size()),"Clientes iniciales que siguen suscritos"),new Metric("Renovaciones próximas",renew,"Vencen en 7 días sin renovación programada"),new Metric("Contratos cancelados",canceled,"En el período"),new Metric("Contratos vencidos",expired,"En el período"),new Metric("Usuarios registrados",users,"Cuentas de clínicas clientes, total actual"),new Metric("Cuentas activas",activeUsers,"Estado actual, no MAU"),new Metric("Satisfacción CSAT (%)",ux.csat(),"Valoraciones del personal"),new Metric("NPS",ux.nps(),"Recomendación del software"),new Metric("Facilidad CES (/7)",ux.ces(),"Promedio de valoraciones"),new Metric("Valoraciones recibidas",ux.responses(),"Respuestas del personal"),new Metric("Personas participantes",ux.people(),"Usuarios distintos"));
    }
    public List<Point> planDistribution(){return plans.stream().map(p->new Point(p.name(),BigDecimal.valueOf(terms.stream().filter(t->t.plan()==p.id()&&t.active(to)).count()))).toList();}
    public List<Point> planRevenue(){return plans.stream().map(p->new Point(p.name(),terms.stream().filter(t->t.plan()==p.id()&&t.active(to)).map(Term::price).reduce(BigDecimal.ZERO,BigDecimal::add))).toList();}
    public List<Point> trend(boolean revenue){List<Point> out=new ArrayList<>();YearMonth first=YearMonth.from(from), last=YearMonth.from(to);for(YearMonth m=first;!m.isAfter(last);m=m.plusMonths(1)){LocalDate date=m.equals(last)?to:m.atEndOfMonth();out.add(new Point(m.toString(),revenue?mrr(date):BigDecimal.valueOf(active(date).size())));}return List.copyOf(out);}
}
