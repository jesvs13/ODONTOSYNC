package pe.odontosync.dao;

import java.sql.*;
import java.time.Instant;
import java.util.Optional;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.PasswordResetAccount;

/** Emisión acotada a la clínica y a una cuenta pendiente de establecer su contraseña. */
public final class JdbcAccountInvitationDAO {
    public Optional<PasswordResetAccount> issue(long clinicId, String username, boolean business,
        String hash, Instant now, Instant expires, boolean testOnly) throws SQLException {
        String select = """
            SELECT u.id_usuario,u.id_clinica,u.correo_contacto,u.nombres,c.nombre AS clinica_nombre,u.version_credencial,r.nombre AS rol
            FROM usuarios u JOIN clinicas c ON c.id_clinica=u.id_clinica JOIN roles r ON r.id_rol=u.id_rol
            WHERE u.id_clinica=? AND u.usuario_acceso=? AND u.estado='ACTIVO' AND c.estado='ACTIVA'
              AND u.debe_cambiar_password=1 AND u.correo_contacto IS NOT NULL AND r.nombre<>'SUPERADMIN'
            """ + (business ? " AND r.nombre='ADMINISTRADOR' AND EXISTS (SELECT 1 FROM saas_clientes s WHERE s.id_clinica=u.id_clinica)" : "")
            + " FOR UPDATE OF u";
        try (Connection cn = DatabaseConnection.getConnection()) {
            boolean previous = cn.getAutoCommit();
            cn.setAutoCommit(false);
            try {
                PasswordResetAccount account;
                try (PreparedStatement ps = cn.prepareStatement(select)) {
                    ps.setQueryTimeout(8); ps.setLong(1, clinicId); ps.setString(2, username);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) { cn.rollback(); return Optional.empty(); }
                        account = new PasswordResetAccount(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getLong(6), rs.getString(7));
                    }
                }
                try (PreparedStatement ps = cn.prepareStatement("UPDATE password_reset_tokens SET usado_en=? WHERE id_usuario=? AND id_clinica=? AND usado_en IS NULL")) {
                    ps.setQueryTimeout(8); ps.setTimestamp(1,Timestamp.from(now)); ps.setLong(2,account.userId()); ps.setLong(3,clinicId); ps.executeUpdate();
                }
                try (PreparedStatement ps = cn.prepareStatement("INSERT INTO password_reset_tokens(id_usuario,id_clinica,token_hash,expira_en,version_credencial,solo_prueba,activacion) VALUES(?,?,?,?,?,?,TRUE)")) {
                    ps.setQueryTimeout(8); ps.setLong(1,account.userId()); ps.setLong(2,clinicId); ps.setString(3,hash);
                    ps.setTimestamp(4,Timestamp.from(expires)); ps.setLong(5,account.credentialVersion()); ps.setBoolean(6,testOnly);
                    if (ps.executeUpdate()!=1) throw new SQLException("No se pudo emitir la invitación.");
                }
                cn.commit(); return Optional.of(account);
            } catch (SQLException | RuntimeException ex) {
                try { cn.rollback(); } catch (SQLException rollback) { ex.addSuppressed(rollback); }
                throw ex;
            } finally { cn.setAutoCommit(previous); }
        }
    }
}
