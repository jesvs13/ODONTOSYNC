package pe.odontosync.model;

/** Cuenta activa destinataria de una solicitud de recuperacion. */
public record PasswordResetAccount(
    long userId,
    long clinicId,
    String email,
    String firstName,
    String clinicName,
    long credentialVersion
) {
    public PasswordResetAccount(long userId,long clinicId,String email,String firstName,String clinicName) {
        this(userId,clinicId,email,firstName,clinicName,0);
    }
}
