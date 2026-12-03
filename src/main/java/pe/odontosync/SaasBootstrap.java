package pe.odontosync;

import java.io.Console;
import java.sql.*;
import java.util.Arrays;
import pe.odontosync.security.PasswordPolicy;
import pe.odontosync.security.AccountIdentity;
import pe.odontosync.security.Passwords;

/** Offline provisioning only. Run with a DB administrator, never via HTTP. */
public final class SaasBootstrap {
    public static void main(String[] args) throws Exception {
        Console terminal=System.console();
        if(terminal==null) throw new IllegalStateException("Ejecuta desde una terminal interactiva.");
        String url=System.getenv().getOrDefault("ODONTOSYNC_DB_URL","jdbc:mysql://localhost:3306/odontosync?useUnicode=true&characterEncoding=UTF-8");
        String dbUser=terminal.readLine("Usuario administrador de MySQL: ").trim();
        char[] dbPass=terminal.readPassword("Contraseña MySQL: ");
        String email=AccountIdentity.contact(terminal.readLine("Correo personal de la cuenta empresarial (recibirá OTP): "));
        char[] pass=terminal.readPassword("Contraseña empresarial (12 caracteres como mínimo): ");
        char[] repeat=terminal.readPassword("Repetir contraseña: ");
        try {
            PasswordPolicy.validate(pass,true);
            if(pass.length<12||!Arrays.equals(pass,repeat)||!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||email.length()>150)throw new IllegalArgumentException("Correo o contraseña no válidos.");
            String hash=Passwords.hash(pass);
            try(Connection cn=DriverManager.getConnection(url,dbUser,new String(dbPass))){
                cn.setAutoCommit(false);
                try {
                    long clinic;
                    try(PreparedStatement ps=cn.prepareStatement("SELECT id_clinica FROM saas_organizacion WHERE id=1 FOR UPDATE");ResultSet rs=ps.executeQuery()){
                        clinic=rs.next()?rs.getLong(1):0;
                    }
                    if(clinic==0){
                        try(PreparedStatement ps=cn.prepareStatement("INSERT INTO clinicas(nombre) VALUES('OdontoSync Business')",Statement.RETURN_GENERATED_KEYS)){
                            ps.executeUpdate();try(ResultSet rs=ps.getGeneratedKeys()){if(!rs.next())throw new SQLException("No se creó la organización.");clinic=rs.getLong(1);}
                        }
                        try(PreparedStatement ps=cn.prepareStatement("INSERT INTO saas_organizacion(id,id_clinica) VALUES(1,?)")){ps.setLong(1,clinic);ps.executeUpdate();}
                    }
                    try(PreparedStatement ps=cn.prepareStatement("SELECT 1 FROM usuarios WHERE usuario_acceso='superadmin' OR correo_contacto=?")){ps.setString(1,email);try(ResultSet rs=ps.executeQuery()){if(rs.next())throw new IllegalArgumentException("El usuario superadmin o ese correo ya está registrado. No se modificó ninguna cuenta.");}}
                    try(PreparedStatement ps=cn.prepareStatement("INSERT INTO usuarios(id_clinica,id_rol,nombres,apellidos,correo,password_hash,correo_contacto,estado,debe_cambiar_password) SELECT ?,id_rol,'Administración','OdontoSync','superadmin@odontosync.pe',?,?,'ACTIVO',0 FROM roles WHERE nombre='SUPERADMIN'")){
                        ps.setLong(1,clinic);ps.setString(2,hash);ps.setString(3,email);if(ps.executeUpdate()!=1)throw new SQLException("Rol empresarial no encontrado.");
                    }
                    cn.commit();System.out.println("Cuenta empresarial creada. Usuario: superadmin. Inicia sesión con tu contraseña y OTP.");
                }catch(Exception ex){cn.rollback();throw ex;}
            }
        }finally{if(dbPass!=null)Arrays.fill(dbPass,'\0');if(pass!=null)Arrays.fill(pass,'\0');if(repeat!=null)Arrays.fill(repeat,'\0');}
    }
}
