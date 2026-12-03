package pe.odontosync.model;

import pe.odontosync.Role;

/** Datos administrativos de una cuenta; nunca expone el hash de la contraseña. */
public record UsuarioDetalle(
    long id,
    String nombres,
    String apellidos,
    String correo,
    String telefono,
    Role role,
    String estado,
    String numeroColegiatura,
    String correoContacto,
    boolean correoVerificado
) {
    public UsuarioDetalle(long id,String nombres,String apellidos,String correo,String telefono,Role role,String estado,String numeroColegiatura) {
        this(id,nombres,apellidos,correo,telefono,role,estado,numeroColegiatura,null,false);
    }
    public String usuario() { return pe.odontosync.security.AccountIdentity.username(correo); }
}
