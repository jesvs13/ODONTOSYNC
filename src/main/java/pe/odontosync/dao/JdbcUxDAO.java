package pe.odontosync.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.*;

public final class JdbcUxDAO {
    public void save(long clinic, long user, UxSnapshot.Rating rating) throws SQLException {
        // La clínica y el usuario provienen de la sesión, no del formulario.
        String sql = """
            INSERT INTO ux_encuestas (id_clinica,id_usuario,fecha,satisfaccion,recomendacion,facilidad)
            SELECT id_clinica,id_usuario,CURRENT_DATE,?,?,? FROM usuarios
            WHERE id_clinica=? AND id_usuario=? AND estado='ACTIVO'
            ON DUPLICATE KEY UPDATE satisfaccion=?,recomendacion=?,facilidad=?
            """;
        try (Connection cn = DatabaseConnection.getConnection(); PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setQueryTimeout(8);
            ps.setInt(1,rating.satisfaction()); ps.setInt(2,rating.recommendation()); ps.setInt(3,rating.ease());
            ps.setLong(4,clinic); ps.setLong(5,user);
            ps.setInt(6,rating.satisfaction()); ps.setInt(7,rating.recommendation()); ps.setInt(8,rating.ease());
            ps.executeUpdate(); // 0 también es válido al repetir exactamente la misma respuesta.
        }
    }
    public UxSnapshot load(long clinic, LocalDate from, LocalDate to) throws SQLException {
        long count, users, satisfied, promoters, detractors, ease, active, recent;
        List<DashboardCategory> distribution = new ArrayList<>();
        List<DashboardPoint> trend = new ArrayList<>();
        try (Connection cn = DatabaseConnection.getConnection()) {
            // Una instantánea consistente para todas las tarjetas y gráficos.
            cn.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            cn.setReadOnly(true); cn.setAutoCommit(false);
            try (PreparedStatement ps = range(cn, """
                SELECT COUNT(*),COUNT(DISTINCT id_usuario),COALESCE(SUM(satisfaccion>=4),0),
                       COALESCE(SUM(recomendacion>=9),0),COALESCE(SUM(recomendacion<=6),0),COALESCE(SUM(facilidad),0)
                FROM ux_encuestas WHERE id_clinica=? AND fecha BETWEEN ? AND ?
                """, clinic, from, to); ResultSet rs = ps.executeQuery()) {
                rs.next(); count=rs.getLong(1); users=rs.getLong(2); satisfied=rs.getLong(3);
                promoters=rs.getLong(4); detractors=rs.getLong(5); ease=rs.getLong(6);
            }
            try (PreparedStatement ps = cn.prepareStatement("""
                SELECT COUNT(*),COALESCE(SUM(ultimo_acceso>=? AND ultimo_acceso<?),0)
                FROM usuarios WHERE id_clinica=? AND estado='ACTIVO'
                """)) {
                ps.setQueryTimeout(8); ps.setDate(1,Date.valueOf(from)); ps.setDate(2,Date.valueOf(to.plusDays(1))); ps.setLong(3,clinic);
                try (ResultSet rs=ps.executeQuery()) { rs.next(); active=rs.getLong(1); recent=rs.getLong(2); }
            }
            long[] counts=new long[5];
            try (PreparedStatement ps=range(cn,"""
                SELECT satisfaccion,COUNT(*) FROM ux_encuestas WHERE id_clinica=? AND fecha BETWEEN ? AND ? GROUP BY satisfaccion
                """,clinic,from,to); ResultSet rs=ps.executeQuery()) {
                while(rs.next()) counts[rs.getInt(1)-1]=rs.getLong(2);
            }
            String[] labels={"Muy insatisfecho","Insatisfecho","Neutral","Satisfecho","Muy satisfecho"};
            if (count>0) for(int i=0;i<5;i++) distribution.add(new DashboardCategory(labels[i],BigDecimal.valueOf(counts[i])));
            try (PreparedStatement ps=range(cn,"""
                SELECT fecha,COUNT(*),SUM(satisfaccion>=4) FROM ux_encuestas
                WHERE id_clinica=? AND fecha BETWEEN ? AND ? GROUP BY fecha ORDER BY fecha
                """,clinic,from,to); ResultSet rs=ps.executeQuery()) {
                while(rs.next()) trend.add(new DashboardPoint(rs.getDate(1).toLocalDate().toString(),UxSnapshot.percent(rs.getLong(3),rs.getLong(2))));
            }
            cn.commit();
        }
        return new UxSnapshot(count,users,satisfied,promoters,detractors,ease,active,recent,distribution,trend);
    }
    private PreparedStatement range(Connection cn,String sql,long clinic,LocalDate from,LocalDate to) throws SQLException {
        PreparedStatement ps=cn.prepareStatement(sql);
        try { ps.setQueryTimeout(8); ps.setLong(1,clinic); ps.setDate(2,Date.valueOf(from)); ps.setDate(3,Date.valueOf(to)); return ps; }
        catch(SQLException ex) { ps.close(); throw ex; }
    }
}
