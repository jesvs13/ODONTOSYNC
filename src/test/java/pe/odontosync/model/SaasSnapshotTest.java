package pe.odontosync.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import pe.odontosync.model.SaasSnapshot.*;
import pe.odontosync.service.SaasService;

class SaasSnapshotTest {
    private LocalDate date(String x){return LocalDate.parse(x);}
    private BigDecimal money(String x){return new BigDecimal(x);}
    private Term term(long id,long clinic,String price,String from,String to,String cancel){return new Term(id,clinic,"Clínica",1,"Plan",money(price),date(from),date(to),cancel==null?null:date(cancel),BigDecimal.ZERO);}
    private SaasSnapshot sample(){return new SaasSnapshot(List.of(),List.of(new Plan(1,"Plan",money("99"),5,"Plan mensual",true)),List.of(
        term(1,1,"49","2026-10-15","2026-11-15",null),term(2,1,"99","2026-11-15","2026-12-15",null),
        term(3,2,"49","2026-10-20","2026-11-20","2026-11-10"),term(4,3,"99","2026-11-15","2026-12-15",null)),
        List.of(new Payment(1,2,"Clínica",date("2026-11-15"),money("80"),"Efectivo","ref")),date("2026-11-01"),date("2026-11-30"),date("2026-11-30"),new Ux(10,5,8,6,2,60));}
    private Object metric(SaasSnapshot s,String name){return s.metrics().stream().filter(m->m.name().equals(name)).findFirst().orElseThrow().value();}
    private void numeric(String expected,Object actual){assertInstanceOf(BigDecimal.class,actual);assertEquals(0,money(expected).compareTo((BigDecimal)actual));}
    @Test void contratosRenovadosNoDuplicanClientes(){var s=sample();assertEquals(2,s.active(s.to).size());numeric("198",s.mrr(s.to));numeric("2376",metric(s,"ARR (S/)"));numeric("99",metric(s,"ARPA (S/)"));}
    @Test void retencionYChurnUsanCohorteInicial(){var s=sample();numeric("50",metric(s,"Churn de clientes (%)"));numeric("50",metric(s,"Retención (%)"));numeric("0",metric(s,"Crecimiento de clientes (%)"));assertEquals(1L,metric(s,"Nuevas clínicas suscritas"));}
    @Test void cobrosSonDistintosDeMrr(){var s=sample();numeric("80",metric(s,"Cobros recibidos (S/)"));numeric("198",s.planRevenue().get(0).value());}
    @Test void fechasDeVigenciaYCancelacion(){var s=sample();assertTrue(s.terms.get(0).active(date("2026-11-14")));assertFalse(s.terms.get(0).active(date("2026-11-15")));assertFalse(s.terms.get(2).active(date("2026-11-10")));}
    @Test void encuestasYAusenciaDeDatos(){var s=sample();numeric("80",s.ux.csat());numeric("40",s.ux.nps());numeric("6",s.ux.ces());assertEquals("Sin datos",SaasSnapshot.percent(0,0));numeric("0",SaasSnapshot.percent(0,1));numeric("-100",SaasSnapshot.percent(-1,1));}
    @Test void importesMonetariosValidos(){numeric("99.50",SaasService.money("99.50",false));for(String x:List.of("0","-1","1.111","1e3"))assertThrows(IllegalArgumentException.class,()->SaasService.money(x,false));}
    @Test void reporteUsaMismoSnapshot(){assertEquals(6,new SaasService().report(sample()).tables().size());}
}
