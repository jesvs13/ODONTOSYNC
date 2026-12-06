package pe.odontosync.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import pe.odontosync.User;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.SaasSnapshot;
import pe.odontosync.model.SaasSnapshot.*;
import pe.odontosync.security.SaasAccess;

/** Commercial data only: no patient, appointment, medical or clinical payment queries. */
public final class JdbcSaasDAO {
    @FunctionalInterface private interface Work<T>{T run(Connection cn)throws SQLException;}
    @FunctionalInterface private interface Mapper<T>{T map(ResultSet rs)throws SQLException;}
    private static PreparedStatement stmt(Connection cn,String sql,Object... args)throws SQLException{
        PreparedStatement ps=cn.prepareStatement(sql);
        try{ps.setQueryTimeout(10);for(int i=0;i<args.length;i++){Object a=args[i];if(a instanceof LocalDate d)ps.setDate(i+1,java.sql.Date.valueOf(d));else ps.setObject(i+1,a);}return ps;}catch(SQLException ex){ps.close();throw ex;}
    }
    private static <T> List<T> query(Connection cn,String sql,Mapper<T> map,Object... args)throws SQLException{
        try(PreparedStatement ps=stmt(cn,sql,args);ResultSet rs=ps.executeQuery()){List<T> rows=new ArrayList<>();while(rs.next())rows.add(map.map(rs));return rows;}
    }
    private static int change(Connection cn,String sql,Object... args)throws SQLException{try(PreparedStatement ps=stmt(cn,sql,args)){return ps.executeUpdate();}}
    private static long insert(Connection cn,String sql,Object... args)throws SQLException{
        try(PreparedStatement ps=cn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){ps.setQueryTimeout(10);for(int i=0;i<args.length;i++){Object a=args[i];if(a instanceof LocalDate d)ps.setDate(i+1,java.sql.Date.valueOf(d));else ps.setObject(i+1,a);}if(ps.executeUpdate()!=1)throw new SQLException("Registro no creado.");try(ResultSet rs=ps.getGeneratedKeys()){if(!rs.next())throw new SQLException("Identificador no generado.");return rs.getLong(1);}}
    }
    private static LocalDate date(ResultSet rs,int i)throws SQLException{java.sql.Date d=rs.getDate(i);return d==null?null:d.toLocalDate();}
    private static void requireOwner(Connection cn,User user)throws SQLException{
        if(!SaasAccess.allowed(user))throw new SecurityException("Acceso restringido.");
        if(query(cn,"""
            SELECT 1 FROM saas_organizacion b JOIN usuarios u ON u.id_clinica=b.id_clinica
            JOIN roles r ON r.id_rol=u.id_rol JOIN clinicas c ON c.id_clinica=b.id_clinica
            WHERE b.id=1 AND u.id_clinica=? AND u.id_usuario=? AND u.version_credencial=?
            AND r.nombre='SUPERADMIN' AND u.estado='ACTIVO' AND c.estado='ACTIVA' AND u.debe_cambiar_password=0
            """,rs->1,user.clinicId(),user.id(),user.credentialVersion()).isEmpty())throw new SecurityException("Acceso restringido.");
    }
    private <T> T transaction(User user,boolean read,Work<T> work)throws SQLException{
        if(!SaasAccess.allowed(user))throw new SecurityException("Acceso restringido.");
        try(Connection cn=DatabaseConnection.getConnection()){
            cn.setTransactionIsolation(read?Connection.TRANSACTION_REPEATABLE_READ:Connection.TRANSACTION_READ_COMMITTED);
            cn.setReadOnly(read);cn.setAutoCommit(false);
            try{requireOwner(cn,user);T result=work.run(cn);cn.commit();return result;}
            catch(SQLException|RuntimeException ex){try{cn.rollback();}catch(SQLException rollback){ex.addSuppressed(rollback);}throw ex;}
        }
    }
    public void verifyOwner(User actor)throws SQLException{transaction(actor,true,cn->null);}
    public SaasSnapshot load(User actor,LocalDate from,LocalDate to,LocalDate today)throws SQLException{
        return transaction(actor,true,cn->{
            List<Clinic> clinics=query(cn,"""
                SELECT c.id_clinica,c.nombre,c.ruc,c.correo,s.id_clinica IS NOT NULL,s.incorporada,
                (SELECT COUNT(*) FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE u.id_clinica=c.id_clinica AND r.nombre<>'SUPERADMIN'),
                (SELECT COUNT(*) FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE u.id_clinica=c.id_clinica AND r.nombre<>'SUPERADMIN' AND u.estado='ACTIVO'),c.direccion
                FROM clinicas c LEFT JOIN saas_clientes s ON s.id_clinica=c.id_clinica
                WHERE NOT EXISTS(SELECT 1 FROM saas_organizacion b WHERE b.id_clinica=c.id_clinica) ORDER BY c.nombre,c.id_clinica
                """,rs->new Clinic(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5),date(rs,6),rs.getBoolean(5)?rs.getLong(7):0,rs.getBoolean(5)?rs.getLong(8):0,rs.getString(9)));
            List<Plan> plans=query(cn,"SELECT id,nombre,precio,limite_odontologos,descripcion,activo,limite_administradores,limite_recepcionistas,prestaciones FROM saas_planes ORDER BY precio,id",rs->new Plan(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3),rs.getInt(4),rs.getString(5),rs.getBoolean(6),rs.getInt(7),rs.getInt(8),rs.getInt(9)));
            List<Term> terms=query(cn,"""
                SELECT s.id,s.id_clinica,c.nombre,s.id_plan,p.nombre,s.precio,s.inicio,s.fin,s.cancelada,
                COALESCE((SELECT SUM(b.monto) FROM saas_pagos b WHERE b.id_suscripcion=s.id),0),s.limite_administradores,s.limite_recepcionistas,s.limite_odontologos,s.prestaciones
                FROM saas_suscripciones s JOIN clinicas c ON c.id_clinica=s.id_clinica JOIN saas_planes p ON p.id=s.id_plan
                ORDER BY s.inicio DESC,s.id DESC
                """,rs->new Term(rs.getLong(1),rs.getLong(2),rs.getString(3),rs.getLong(4),rs.getString(5),rs.getBigDecimal(6),date(rs,7),date(rs,8),date(rs,9),rs.getBigDecimal(10),rs.getInt(11),rs.getInt(12),rs.getInt(13),rs.getInt(14)));
            List<Payment> payments=query(cn,"""
                SELECT b.id,b.id_suscripcion,c.nombre,b.fecha,b.monto,b.metodo,b.referencia FROM saas_pagos b
                JOIN saas_suscripciones s ON s.id=b.id_suscripcion JOIN clinicas c ON c.id_clinica=s.id_clinica
                WHERE b.fecha BETWEEN ? AND ? ORDER BY b.fecha DESC,b.id DESC
                """,rs->new Payment(rs.getLong(1),rs.getLong(2),rs.getString(3),date(rs,4),rs.getBigDecimal(5),rs.getString(6),rs.getString(7)),from,to);
            Ux ux=query(cn,"""
                SELECT COUNT(*),COUNT(DISTINCT e.id_usuario),COALESCE(SUM(e.satisfaccion>=4),0),
                  COALESCE(SUM(e.recomendacion>=9),0),COALESCE(SUM(e.recomendacion<=6),0),COALESCE(SUM(e.facilidad),0)
                FROM ux_encuestas e JOIN saas_clientes s ON s.id_clinica=e.id_clinica
                WHERE e.fecha BETWEEN ? AND ? AND e.fecha>=s.incorporada
                """,rs->new Ux(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getLong(4),rs.getLong(5),rs.getLong(6)),from,to).get(0);
            return new SaasSnapshot(clinics,plans,terms,payments,from,to,today,ux);
        });
    }
    public long enroll(User actor,long clinic,LocalDate today)throws SQLException{return transaction(actor,false,cn->{
        if(change(cn,"INSERT INTO saas_clientes(id_clinica,incorporada) SELECT c.id_clinica,? FROM clinicas c WHERE c.id_clinica=? AND NOT EXISTS(SELECT 1 FROM saas_organizacion o WHERE o.id_clinica=c.id_clinica)",today,clinic)!=1)throw new IllegalArgumentException("Clínica no disponible.");return clinic;});}
    public long createClinic(User actor,String name,String ruc,String email,String phone,String address,String first,String last,String alias,String adminEmail,String hash,String dni,LocalDate today)throws SQLException{return transaction(actor,false,cn->{
        if(!query(cn,"SELECT 1 FROM usuarios WHERE correo_contacto=?",rs->1,adminEmail).isEmpty())throw new IllegalArgumentException("El correo del administrador ya existe.");
        long clinic=insert(cn,"INSERT INTO clinicas(nombre,ruc,correo,telefono,direccion) VALUES(?,?,?,?,?)",name,ruc,email,phone,address);
        if(change(cn,"INSERT INTO usuarios(id_clinica,id_rol,nombres,apellidos,correo,password_hash,correo_contacto,dni,estado,debe_cambiar_password) SELECT ?,id_rol,?,?,?,?,?,?,'ACTIVO',1 FROM roles WHERE nombre='ADMINISTRADOR'",clinic,first,last,alias,hash,adminEmail,dni)!=1)throw new SQLException("No se creó la cuenta clínica.");
        change(cn,"INSERT INTO saas_clientes(id_clinica,incorporada) VALUES(?,?)",clinic,today);return clinic;
    });}
    private record ClinicIdentity(String name,String ruc,String email) {}
    private ClinicIdentity customerIdentity(Connection cn,long clinic,boolean lock)throws SQLException{
        if(lock)lockCustomer(cn,clinic);
        List<ClinicIdentity> rows=query(cn,"""
            SELECT c.nombre,c.ruc,c.correo FROM clinicas c JOIN saas_clientes sc ON sc.id_clinica=c.id_clinica
            WHERE c.id_clinica=? AND NOT EXISTS(SELECT 1 FROM saas_organizacion o WHERE o.id_clinica=c.id_clinica)
            """+(lock?" FOR UPDATE":""),rs->new ClinicIdentity(rs.getString(1),rs.getString(2),rs.getString(3)),clinic);
        if(rows.isEmpty())throw new IllegalArgumentException("Clínica cliente no disponible.");
        return rows.get(0);
    }
    public long updateClinic(User actor,long clinic,String name,String ruc,String email,String expectedName,String expectedRuc,String expectedEmail,String reason)throws SQLException{
        return transaction(actor,false,cn->{
            ClinicIdentity old=customerIdentity(cn,clinic,true);
            if(!Objects.equals(Objects.toString(old.name(),""),expectedName)||!Objects.equals(Objects.toString(old.ruc(),""),expectedRuc)||!Objects.equals(Objects.toString(old.email(),""),expectedEmail))
                throw new IllegalArgumentException("Los datos cambiaron desde que abriste el formulario. Vuelve a abrir la edición.");
            if(old.equals(new ClinicIdentity(name,ruc,email)))throw new IllegalArgumentException("No hay cambios para guardar.");
            // No DDL here: both writes must commit or roll back together.
            if(change(cn,"UPDATE clinicas SET nombre=?,ruc=?,correo=? WHERE id_clinica=?",name,ruc,email,clinic)!=1)throw new SQLException("No se pudo actualizar la clínica.");
            if(change(cn,"""
                INSERT INTO saas_clinica_cambios(id_clinica,nombre_anterior,nombre_nuevo,ruc_anterior,ruc_nuevo,correo_anterior,correo_nuevo,actor_id,actor_nombre,motivo,cambiado_utc)
                VALUES(?,?,?,?,?,?,?,?,?,?,UTC_TIMESTAMP(6))
                """,clinic,old.name(),name,old.ruc(),ruc,old.email(),email,actor.id(),actor.name(),reason)!=1)throw new SQLException("No se pudo registrar el historial.");
            return clinic;
        });
    }
    public List<ClinicChange> clinicHistory(User actor,long clinic,long before)throws SQLException{
        return transaction(actor,true,cn->{
            customerIdentity(cn,clinic,false);
            String sql="""
                SELECT id,nombre_anterior,nombre_nuevo,ruc_anterior,ruc_nuevo,correo_anterior,correo_nuevo,actor_id,actor_nombre,motivo,cambiado_utc
                FROM saas_clinica_cambios WHERE id_clinica=?
                """+(before>0?" AND id<?":"")+" ORDER BY id DESC LIMIT 51";
            Mapper<ClinicChange> mapper=rs->new ClinicChange(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7),rs.getLong(8),rs.getString(9),rs.getString(10),rs.getObject(11,java.time.LocalDateTime.class).atZone(java.time.ZoneOffset.UTC).withZoneSameInstant(java.time.ZoneId.of("America/Lima")).toLocalDateTime());
            return before>0?query(cn,sql,mapper,clinic,before):query(cn,sql,mapper,clinic);
        });
    }
    public long plan(User actor,long id,String name,BigDecimal price,int limit,String description,boolean active,int admins,int receptionists,int features)throws SQLException{return transaction(actor,false,cn->{
        if(id==0)return insert(cn,"INSERT INTO saas_planes(nombre,precio,limite_odontologos,descripcion,activo,limite_administradores,limite_recepcionistas,prestaciones) VALUES(?,?,?,?,?,?,?,?)",name,price,limit,description,active,admins,receptionists,features);
        if(change(cn,"UPDATE saas_planes SET precio=?,limite_odontologos=?,descripcion=?,activo=?,limite_administradores=?,limite_recepcionistas=?,prestaciones=? WHERE id=?",price,limit,description,active,admins,receptionists,features,id)!=1)throw new IllegalArgumentException("Plan no encontrado.");return id;
    });}
    private void lockCustomer(Connection cn,long clinic)throws SQLException{if(query(cn,"SELECT id_clinica FROM saas_clientes WHERE id_clinica=? FOR UPDATE",rs->rs.getLong(1),clinic).isEmpty())throw new IllegalArgumentException("Vincula primero la clínica como cliente.");}
    public long subscribe(User actor,long clinic,long plan,boolean renewal,LocalDate today)throws SQLException{return transaction(actor,false,cn->{
        lockCustomer(cn,clinic);
        List<Plan> prices=query(cn,"SELECT precio,limite_odontologos,limite_administradores,limite_recepcionistas,prestaciones FROM saas_planes WHERE id=? AND activo=1 FOR UPDATE",rs->new Plan(plan,"",rs.getBigDecimal(1),rs.getInt(2),"",true,rs.getInt(3),rs.getInt(4),rs.getInt(5)),plan);
        if(prices.isEmpty())throw new IllegalArgumentException("El plan no está disponible.");
        // A single queued renewal is allowed; all changes serialize on the customer row.
        List<LocalDate> ends=query(cn,"SELECT fin FROM saas_suscripciones WHERE id_clinica=? AND cancelada IS NULL AND inicio>?",rs->date(rs,1),clinic,today);
        if(!ends.isEmpty())throw new IllegalArgumentException("Ya existe una renovación programada.");
        Optional<LocalDate> activeEnd=query(cn,"SELECT fin FROM saas_suscripciones WHERE id_clinica=? AND cancelada IS NULL AND inicio<=? AND fin>? ORDER BY fin DESC LIMIT 1",rs->date(rs,1),clinic,today,today).stream().findFirst();
        if(activeEnd.isPresent()&&!renewal)throw new IllegalArgumentException("Ya existe un contrato vigente. Selecciona renovación.");
        if(renewal&&activeEnd.isEmpty()&&query(cn,"SELECT id FROM saas_suscripciones WHERE id_clinica=? AND inicio<=? LIMIT 1",rs->rs.getLong(1),clinic,today).isEmpty())throw new IllegalArgumentException("No hay contrato previo. Selecciona contratación.");
        Plan selected=prices.get(0);
        if(SubscriptionDAO.used(cn,clinic,"ADMINISTRADOR")>selected.admins()||SubscriptionDAO.used(cn,clinic,"RECEPCIONISTA")>selected.receptionists()||SubscriptionDAO.used(cn,clinic,"ODONTOLOGO")>selected.limit())throw new IllegalArgumentException("La clínica supera los cupos del plan. Ajusta las cuentas activas antes de contratar o renovar.");
        LocalDate start=activeEnd.orElse(today);
        return insert(cn,"INSERT INTO saas_suscripciones(id_clinica,id_plan,precio,inicio,fin,creada_por,limite_administradores,limite_recepcionistas,limite_odontologos,prestaciones) VALUES(?,?,?,?,?,?,?,?,?,?)",clinic,plan,selected.price(),start,start.plusMonths(1),actor.id(),selected.admins(),selected.receptionists(),selected.limit(),selected.features());
    });}
    public long cancel(User actor,long clinic,LocalDate today)throws SQLException{return transaction(actor,false,cn->{
        lockCustomer(cn,clinic);if(change(cn,"UPDATE saas_suscripciones SET cancelada=? WHERE id_clinica=? AND cancelada IS NULL AND fin>?",today,clinic,today)==0)throw new IllegalArgumentException("No hay una suscripción vigente o programada.");return clinic;
    });}
    public long pay(User actor,long term,LocalDate when,BigDecimal amount,String method,String ref,LocalDate today)throws SQLException{return transaction(actor,false,cn->{
        List<Long> ids=query(cn,"SELECT id_clinica FROM saas_suscripciones WHERE id=?",rs->rs.getLong(1),term);if(ids.isEmpty())throw new IllegalArgumentException("Suscripción no encontrada.");
        lockCustomer(cn,ids.get(0));
        List<BigDecimal> balances=query(cn,"""
            SELECT s.precio-COALESCE((SELECT SUM(monto) FROM saas_pagos WHERE id_suscripcion=s.id),0)
            FROM saas_suscripciones s JOIN saas_clientes c ON c.id_clinica=s.id_clinica
            WHERE s.id=? AND s.cancelada IS NULL AND c.incorporada<=?
            """,rs->rs.getBigDecimal(1),term,when);
        if(when.isAfter(today)||balances.isEmpty()||amount.compareTo(balances.get(0))>0)throw new IllegalArgumentException("Fecha, estado o monto de pago no válido.");
        return insert(cn,"INSERT INTO saas_pagos(id_suscripcion,fecha,monto,metodo,referencia,registrado_por) VALUES(?,?,?,?,?,?)",term,when,amount,method,ref,actor.id());
    });}
}
