package pe.odontosync.security;

import java.time.LocalDate;

/** Pure entitlement rules. Dates are exclusive at the end, in America/Lima. */
public final class SubscriptionPolicy {
    private SubscriptionPolicy() {}
    public static final int INVENTORY=1, FILES=2, EXPORTS=4, FINANCE=8, SURVEYS=16, ALL=31;
    public enum State { LEGACY, ACTIVE, EXPIRING, GRACE, EXPIRED, CANCELED, NO_CONTRACT }
    public record Rights(int admins,int receptionists,int dentists,int features) {
        public Rights { if(admins<1||receptionists<0||dentists<1||features<0||features>ALL)throw new IllegalArgumentException("Condiciones del plan no válidas."); }
        public int limit(String role){return switch(role){case "ADMINISTRADOR"->admins;case "RECEPCIONISTA"->receptionists;case "ODONTOLOGO"->dentists;default->throw new IllegalArgumentException("Perfil no válido.");};}
        public boolean has(int f){return (features&f)==f;}
    }
    public record Status(State state,String plan,LocalDate end,Rights rights,java.math.BigDecimal price) {
        public Status(State state,String plan,LocalDate end,Rights rights){this(state,plan,end,rights,null);}
        public boolean writable(){return switch(state){case LEGACY,ACTIVE,EXPIRING,GRACE->true;default->false;};}
        public boolean has(int f){return rights!=null&&rights.has(f);}
        public boolean canRead(int f){return has(f)||(!writable()&&rights!=null);}
        public String label(){return switch(state){case LEGACY->"Sin vinculación comercial";case ACTIVE->"Activa";case EXPIRING->"Próxima a vencer";case GRACE->"Período de gracia";case EXPIRED->"Vencida";case CANCELED->"Cancelada";case NO_CONTRACT->"Sin contrato vigente";};}
    }
    public static final Status LEGACY=new Status(State.LEGACY,"Sin vinculación",null,new Rights(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,ALL));
    public static State state(LocalDate today,LocalDate end,LocalDate canceled){
        if(canceled!=null&&!today.isBefore(canceled))return State.CANCELED;
        if(today.isBefore(end))return end.isAfter(today.plusDays(7))?State.ACTIVE:State.EXPIRING;
        return today.isBefore(end.plusDays(7))?State.GRACE:State.EXPIRED;
    }
    public static boolean allowed(Status s,String path,String method,String section,String export){
        boolean read="GET".equals(method)||"HEAD".equals(method);
        section=section==null?"":section.trim();
        export=export==null?"":export.trim();
        if(!read&&!s.writable()&&!path.equals("/logout")&&!path.equals("/cambiar-password"))return false;
        if(path.equals("/modulo/inventario")&&!(read?s.canRead(INVENTORY):s.has(INVENTORY)))return false;
        if(path.equals("/modulo/placas")&&!read&&!s.has(FILES))return false;
        if(path.equals("/modulo/encuestas-pacientes")&&!(read?s.canRead(SURVEYS):s.has(SURVEYS)))return false;
        if(path.startsWith("/reportes/")&&!s.has(EXPORTS)&&s.writable())return false;
        if(path.equals("/modulo/dashboard")){
            if(export!=null&&!export.isBlank()&&!s.has(EXPORTS)&&s.writable())return false;
            if("finanzas".equals(section)&&!s.canRead(FINANCE))return false;
            if("inventario".equals(section)&&!s.canRead(INVENTORY))return false;
            if("satisfaccion".equals(section)&&!s.canRead(SURVEYS))return false;
        }
        return true;
    }
    public static void checkIncrease(int used,int limit,boolean alreadyCounted){if(!alreadyCounted&&used>=limit)throw new IllegalArgumentException("Cupo del plan alcanzado. Desactiva una cuenta o solicita una ampliación.");}
}
