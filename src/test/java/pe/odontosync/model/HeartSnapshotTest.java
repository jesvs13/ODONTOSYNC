package pe.odontosync.model;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeartSnapshotTest {
    @Test void noInventedRateWhenNoData(){assertEquals("Sin datos",HeartSnapshot.percent(0,0));}
    @Test void pendingAttemptsExcluded(){var t=new HeartSnapshot.Task("cita",8,1,1,5,4,20);assertEquals(10L,t.closed());assertEquals("80.0 %",t.rate());assertEquals("10.0 %",t.errorRate());assertEquals("10.0 %",t.abandonmentRate());}
    @Test void durationRequiresMeasuredSamples(){assertEquals("Sin datos",new HeartSnapshot.Task("cita",1,0,0,0,0,0).duration());}
    @Test void totalsUseWeightedDuration(){var h=new HeartSnapshot(0,0,0,0,0,0,new HeartSnapshot.Retention(0,0),new HeartSnapshot.Retention(0,0),List.of(),List.of(),List.of(),List.of(),List.of(new HeartSnapshot.Task("cita",2,0,0,0,2,10),new HeartSnapshot.Task("pago",1,1,0,0,1,40)));assertEquals("20.0 s",h.total().duration());assertEquals("75.0 %",h.total().rate());}
    @Test void retentionCountsOnlyEligible(){assertEquals("50.0 %",new HeartSnapshot.Retention(4,2).rate());}
}
