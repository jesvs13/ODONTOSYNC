package pe.odontosync.model;

/** Cuenta activa destinataria de una solicitud de recuperacion. */
public record PasswordResetAccount(
    long userId,
    long clinicId,
    String email,
    String firstName,
    String clinicName,
    long credentialVersion,
    String role
) {
    public PasswordResetAccount(long userId,long clinicId,String email,String firstName,String clinicName,long credentialVersion) {
        this(userId,clinicId,email,firstName,clinicName,credentialVersion,null);
    }
    public PasswordResetAccount(long userId,long clinicId,String email,String firstName,String clinicName) {
        this(userId,clinicId,email,firstName,clinicName,0);
    }
}
