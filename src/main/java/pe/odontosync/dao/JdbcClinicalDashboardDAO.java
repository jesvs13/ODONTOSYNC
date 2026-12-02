package pe.odontosync.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.*;
import pe.odontosync.model.ClinicalDashboardDetails.Metric;
import pe.odontosync.model.ClinicalDashboardDetails.Series;
import static pe.odontosync.model.ClinicalDashboardDetails.*;

/** Read-only extension of the existing dashboard. No clinical content is selected. */
public final class JdbcClinicalDashboardDAO {
    private static final String APPT = " FROM citas c JOIN odontologos o ON o.id_odontologo=c.id_odontologo AND o.id_clinica=c.id_clinica JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita WHERE c.id_clinica=? AND c.fecha BETWEEN ? AND ? ";
    private static final String PAY = " FROM pagos p JOIN citas c ON c.id_cita=p.id_cita JOIN odontologos o ON o.id_odontologo=c.id_odontologo AND o.id_clinica=c.id_clinica WHERE c.id_clinica=? AND DATE(p.fecha_pago) BETWEEN ? AND ? ";
    private static final String PATIENTS = " FROM pacientes p WHERE p.id_clinica=? AND DATE(p.fecha_registro) BETWEEN ? AND ? ";
    private static final String STOCK = " FROM insumos i WHERE i.id_clinica=? AND i.estado='ACTIVO' ";

    public ClinicalDashboardDetails load(User current, LocalDate from, LocalDate to, Long dentist, String section,
                                         DashboardAnalyticsSnapshot existing, List<DashboardReport.Stock> stock) throws SQLException {
        if (current == null || current.role() != Role.ADMINISTRADOR || current.clinicId() <= 0)
            throw new IllegalArgumentException("Solo Administración puede consultar los indicadores clínicos.");
        if (from == null || to == null || from.isAfter(to)) throw new IllegalArgumentException("Rango inválido.");
        if (!List.of("resumen","citas","pacientes","finanzas","inventario").contains(section))
            throw new IllegalArgumentException("Sección no válida.");
        if (dentist != null && (dentist <= 0 || !List.of("citas","finanzas").contains(section)))
            throw new IllegalArgumentException("Filtro no válido.");
        long clinic = current.clinicId();
        long days = ChronoUnit.DAYS.between(from,to)+1;
        LocalDate prevFrom = from.minusDays(days), prevTo = from.minusDays(1);
        Object[] params = range(clinic,from,to,dentist), previous = range(clinic,prevFrom,prevTo,dentist);
        String filter = dentist == null ? "" : " AND o.id_usuario=? ";
        List<Metric> m = new ArrayList<>(); List<Series> s = new ArrayList<>();
        try (Connection cn = DatabaseConnection.getConnection()) {
            if (dentist != null && scalar(cn,"SELECT COUNT(*) FROM odontologos WHERE id_clinica=? AND id_usuario=? AND estado='ACTIVO'",clinic,dentist).signum()==0)
                throw new IllegalArgumentException("El odontólogo no pertenece a tu clínica.");
            if (section.equals("resumen") || section.equals("citas")) {
                Map<String,Long> status = new HashMap<>();
                for (var row : rows(cn,"SELECT e.nombre,COUNT(*)"+APPT+filter+" GROUP BY e.nombre",params))
                    status.put(row.label(),row.value().longValueExact());
                long total = status.values().stream().mapToLong(Long::longValue).sum();
                long attended=status.getOrDefault("ATENDIDA",0L), missed=status.getOrDefault("NO_ASISTIO",0L), canceled=status.getOrDefault("CANCELADA",0L);
                long pending=status.getOrDefault("PENDIENTE",0L)+status.getOrDefault("CONFIRMADA",0L);
                BigDecimal prior = scalar(cn,"SELECT COUNT(*)"+APPT+filter,previous);
                add(m,"Citas período anterior",prior,prevFrom+" a "+prevTo);
                add(m,"Variación de citas (%)",growth(BigDecimal.valueOf(total),prior),"Frente al período anterior de igual duración");
                add(m,"Citas atendidas",attended,"Citas con atención registrada");
                add(m,"Pendientes y confirmadas",pending,"Pendientes de atención");
                add(m,"Canceladas",canceled,"Citas canceladas");
                add(m,"No asistieron",missed,"Pacientes que no acudieron");
                add(m,"Cancelación (%)",percent(canceled,total),"Canceladas / todas las citas");
                add(m,"Inasistencia (%)",percent(missed,attended+missed),"No asistió / citas atendidas y no asistidas");
                if(section.equals("citas")) {
                    String[] names={"Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo"};
                    var weekdays=rows(cn,"SELECT WEEKDAY(c.fecha),COUNT(*)"+APPT+filter+" GROUP BY WEEKDAY(c.fecha) ORDER BY WEEKDAY(c.fecha)",params);
                    var mapped=new ArrayList<DashboardCategory>();
                    for(var row:weekdays) mapped.add(new DashboardCategory(names[Integer.parseInt(row.label())],row.value()));
                    s.add(new Series("Demanda por día de semana","bar","Cantidad",mapped));
                    var hours = rows(cn,"SELECT HOUR(c.hora_inicio),COUNT(*)"+APPT+filter+" GROUP BY HOUR(c.hora_inicio) ORDER BY HOUR(c.hora_inicio)",params);
                    s.add(new Series("Demanda por hora de inicio","bar","Cantidad",hours.stream().map(row -> new DashboardCategory(String.format(Locale.ROOT,"%02d:00",Integer.parseInt(row.label())),row.value())).toList()));
                } else {
                    chart(s,cn,"Evolución de citas","line","Cantidad","SELECT DATE_FORMAT(c.fecha,'%d/%m/%Y'),COUNT(*)"+APPT+" GROUP BY c.fecha ORDER BY c.fecha",params);
                }
            }
            if(section.equals("resumen") || section.equals("pacientes")) {
                BigDecimal newPatients=scalar(cn,"SELECT COUNT(*)"+PATIENTS,params);
                BigDecimal previousNew=scalar(cn,"SELECT COUNT(*)"+PATIENTS,previous);
                add(m,"Nuevos registros",newPatients,"Registros del período");
                add(m,"Variación de nuevos registros (%)",growth(newPatients,previousNew),"Período anterior de igual duración");
                // The first attended appointment is determined across the complete clinical history.
                String cohort="SELECT COUNT(*), COALESCE(SUM(first_date < ?),0) FROM (SELECT c.id_paciente, MIN(c.fecha) AS first_date FROM citas c JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita JOIN pacientes p ON p.id_paciente=c.id_paciente AND p.id_clinica=c.id_clinica WHERE c.id_clinica=? AND e.nombre='ATENDIDA' AND c.fecha<=? GROUP BY c.id_paciente HAVING MAX(c.fecha)>=?) cohort";
                BigDecimal[] counts = pair(cn,cohort,from,clinic,to,from);
                add(m,"Pacientes atendidos distintos",counts[0],"Una vez por paciente en el período");
                add(m,"Pacientes recurrentes",counts[1],"Atendidos en el período y antes de su inicio");
                add(m,"Primera atención",counts[0].subtract(counts[1]),"Primera cita atendida dentro del período");
                add(m,"Proporción de recurrentes (%)",ratio(counts[1],counts[0],100),"Recurrentes / pacientes atendidos");
                if(section.equals("pacientes")) {
                    s.add(new Series("Pacientes atendidos: primera vez y recurrentes","donut","Cantidad",List.of(new DashboardCategory("Primera atención",counts[0].subtract(counts[1])),new DashboardCategory("Recurrentes",counts[1]))));
                    chart(s,cn,"Atenciones por especialidad","horizontal","Cantidad","SELECT COALESCE(es.nombre,'Sin especialidad'), COUNT(*) FROM citas c JOIN estados_cita e ON e.id_estado_cita=c.id_estado_cita LEFT JOIN especialidades es ON es.id_especialidad=c.id_especialidad AND (es.id_clinica IS NULL OR es.id_clinica=c.id_clinica) WHERE c.id_clinica=? AND c.fecha BETWEEN ? AND ? AND e.nombre='ATENDIDA' GROUP BY COALESCE(es.nombre,'Sin especialidad') ORDER BY COUNT(*) DESC,1",params);
                }
            }
            if(section.equals("resumen") || section.equals("finanzas")) {
                BigDecimal prior=scalar(cn,"SELECT COALESCE(SUM(p.monto),0)"+PAY+filter,previous);
                BigDecimal count=scalar(cn,"SELECT COUNT(*)"+PAY+filter,params);
                BigDecimal income=existing.summary().income();
                add(m,"Ingresos anteriores (S/)",prior,prevFrom+" a "+prevTo);
                add(m,"Variación de ingresos (%)",growth(income,prior),"Período anterior de igual duración");
                add(m,"Pagos registrados",count,"Cantidad de cobros, no de citas");
                add(m,"Importe promedio por pago (S/)",ratio(income,count,1),"Ingresos / cantidad de pagos");
                add(m,"Ingreso por día del período (S/)",ratio(income,BigDecimal.valueOf(days),1),"Incluye días sin cobros");
                if(section.equals("finanzas")) chart(s,cn,"Ingresos por odontólogo","horizontal","S/","SELECT CONCAT(o.nombres,' ',o.apellidos),SUM(p.monto)"+PAY+filter+" GROUP BY o.id_odontologo,o.nombres,o.apellidos ORDER BY SUM(p.monto) DESC,o.id_odontologo",params);
                else {
                    var trend = new ArrayList<DashboardCategory>();
                    for(var row:rows(cn,"SELECT DATE(p.fecha_pago),SUM(p.monto)"+PAY+" GROUP BY DATE(p.fecha_pago) ORDER BY DATE(p.fecha_pago)",params))
                        trend.add(new DashboardCategory(LocalDate.parse(row.label()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),row.value()));
                    s.add(new Series("Evolución de ingresos","line","S/",trend));
                }
            }
            if(section.equals("resumen") || section.equals("inventario")) {
                BigDecimal total=scalar(cn,"SELECT COUNT(*)"+STOCK,clinic);
                BigDecimal available=scalar(cn,"SELECT COUNT(*)"+STOCK+" AND i.stock_actual>0",clinic);
                BigDecimal low=scalar(cn,"SELECT COUNT(*)"+STOCK+" AND i.stock_actual<=i.stock_minimo",clinic);
                add(m,"Insumos por reponer",low,"Stock actual: incluye agotados");
                add(m,"Disponibilidad de insumos (%)",ratio(available,total,100),"Insumos activos con stock positivo / activos");
                if(section.equals("inventario")) {
                    add(m,"Stock normal",total.subtract(low),"Stock superior al mínimo");
                    add(m,"Valor referencial con precio (S/)",scalar(cn,"SELECT COALESCE(SUM(i.stock_actual*i.precio_referencial),0)"+STOCK+" AND i.precio_referencial IS NOT NULL",clinic),"Solo insumos con precio registrado");
                    add(m,"Insumos sin precio",scalar(cn,"SELECT COUNT(*)"+STOCK+" AND i.precio_referencial IS NULL",clinic),"Sin precio referencial");
                    chart(s,cn,"Insumos activos por categoría","horizontal","Cantidad","SELECT ca.nombre,COUNT(*) FROM insumos i JOIN categorias_insumos ca ON ca.id_categoria=i.id_categoria WHERE i.id_clinica=? AND i.estado='ACTIVO' GROUP BY ca.id_categoria,ca.nombre ORDER BY COUNT(*) DESC,ca.nombre",clinic);
                    LocalDate recent=to.minusDays(29);
                    String movement=" FROM movimientos_inventario m JOIN insumos i ON i.id_insumo=m.id_insumo WHERE i.id_clinica=? AND DATE(m.fecha_movimiento) BETWEEN ? AND ? ";
                    chart(s,cn,"Movimientos últimos 30 días por tipo","bar","Movimientos","SELECT m.tipo,COUNT(*)"+movement+" GROUP BY m.tipo ORDER BY m.tipo",clinic,recent,to);
                    chart(s,cn,"Insumos con más salidas (30 días)","horizontal","Movimientos","SELECT i.nombre,COUNT(*)"+movement+" AND m.tipo='SALIDA' GROUP BY i.id_insumo,i.nombre ORDER BY COUNT(*) DESC,i.nombre LIMIT 10",clinic,recent,to);
                }
            }
        }
        if(section.equals("resumen")) {
            Set<String> executive = Set.of("Variación de citas (%)", "No asistieron", "Canceladas", "Nuevos registros", "Pacientes recurrentes", "Variación de ingresos (%)", "Insumos por reponer", "Disponibilidad de insumos (%)");
            m.removeIf(metric -> !executive.contains(metric.label()));
        }
        return new ClinicalDashboardDetails(List.copyOf(m),List.copyOf(s),List.copyOf(stock));
    }
    private static Object[] range(long clinic,LocalDate from,LocalDate to,Long dentist) { return dentist==null?new Object[]{clinic,from,to}:new Object[]{clinic,from,to,dentist}; }
    private static void add(List<Metric> list,String label,Object value,String note) { list.add(new Metric(label,value,note)); }
    private static void chart(List<Series> s,Connection cn,String title,String type,String unit,String sql,Object... params)throws SQLException { s.add(new Series(title,type,unit,rows(cn,sql,params))); }
    private static PreparedStatement statement(Connection cn,String sql,Object... params)throws SQLException {
        PreparedStatement st=cn.prepareStatement(sql);
        try { st.setQueryTimeout(8); for(int i=0;i<params.length;i++) { Object value=params[i]; st.setObject(i+1,value instanceof LocalDate d?java.sql.Date.valueOf(d):value); } return st; }
        catch(SQLException | RuntimeException e) { st.close(); throw e; }
    }
    private static BigDecimal scalar(Connection cn,String sql,Object... params)throws SQLException { try(var st=statement(cn,sql,params);var rs=st.executeQuery()){rs.next();return rs.getBigDecimal(1);} }
    private static BigDecimal[] pair(Connection cn,String sql,Object... params)throws SQLException { try(var st=statement(cn,sql,params);var rs=st.executeQuery()){rs.next();return new BigDecimal[]{rs.getBigDecimal(1),rs.getBigDecimal(2)};} }
    private static List<DashboardCategory> rows(Connection cn,String sql,Object... params)throws SQLException { var out=new ArrayList<DashboardCategory>();try(var st=statement(cn,sql,params);var rs=st.executeQuery()){while(rs.next())out.add(new DashboardCategory(rs.getString(1),rs.getBigDecimal(2)));}return List.copyOf(out); }
}
