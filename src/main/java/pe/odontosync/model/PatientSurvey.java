package pe.odontosync.model;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PatientSurvey {
    private static final SecureRandom RANDOM = new SecureRandom();
    private PatientSurvey() {}
    public record Rating(int attention,int waitTime,int courtesy,int organization,int satisfaction,int recommendation) {
        public Rating {
            for(int v : new int[]{attention,waitTime,courtesy,organization,satisfaction})
                if(v<1 || v>5) throw new IllegalArgumentException("Completa todas las preguntas.");
            if(recommendation<0 || recommendation>10) throw new IllegalArgumentException("Selecciona una recomendación válida.");
        }
    }
    public static String token() { byte[] b=new byte[32]; RANDOM.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    public static String hash(String token) {
        if(token==null || !token.matches("[A-Za-z0-9_-]{43}")) throw new IllegalArgumentException("Enlace no válido.");
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII))); }
        catch(java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    public static BigDecimal average(long sum,long count) { return count==0?null:BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count),1,RoundingMode.HALF_UP); }
}
