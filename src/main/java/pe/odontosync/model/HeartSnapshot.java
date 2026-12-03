package pe.odontosync.model;
import java.time.LocalDate;
import java.util.*;

public record HeartSnapshot(long dau,long wau,long mau,long active,long newUsers,long activeClinics,
    Retention day7,Retention day30,List<Point> days,List<Module> modules,List<Point> roles,
    List<Clinic> clinics,List<Task> tasks) {
    public record Point(String label,long count){}
    public record Module(String label,long count,long firstUse){}
    public record Clinic(String name,long users,long newUsers){}
    public record Retention(long eligible,long returned){public String rate(){return percent(returned,eligible);}}
    public record Task(String name,long success,long error,long abandoned,long pending,long timed,double averageSeconds){
        public long closed(){return success+error+abandoned;}
        public String rate(){return percent(success,closed());}
        public String errorRate(){return percent(error,closed());}
        public String abandonmentRate(){return percent(abandoned,closed());}
        public String duration(){return timed==0?"Sin datos":String.format(Locale.ROOT,"%.1f s",averageSeconds);}
    }
    public static String percent(long n,long d){return d==0?"Sin datos":String.format(Locale.ROOT,"%.1f %%",100.0*n/d);}
    public static String taskLabel(String key){return switch(key){case "paciente"->"Registrar paciente";case "cita"->"Agendar cita";case "atencion"->"Guardar atención";case "pago"->"Registrar pago";case "usuario"->"Registrar usuario";default->key;};}
    public String frequency(){return active==0?"Sin datos":String.format(Locale.ROOT,"%.1f",(double)days.stream().mapToLong(Point::count).sum()/active);}
    public long recurring(){return Math.max(0,active-newUsers);}
    public Task total(){long success=0,error=0,abandoned=0,pending=0,timed=0;double seconds=0;
        for(Task t:tasks){success+=t.success;error+=t.error;abandoned+=t.abandoned;pending+=t.pending;timed+=t.timed;seconds+=t.timed*t.averageSeconds;}
        return new Task("Total",success,error,abandoned,pending,timed,timed==0?0:seconds/timed);
    }
}
