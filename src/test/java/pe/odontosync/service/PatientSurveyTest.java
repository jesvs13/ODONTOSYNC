package pe.odontosync.service;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import pe.odontosync.model.PatientSurvey;
import java.math.BigDecimal;
class PatientSurveyTest {
    @Test void tokenFormatAndHash(){String a=PatientSurvey.token(),b=PatientSurvey.token();assertEquals(43,a.length());assertNotEquals(a,b);assertEquals(64,PatientSurvey.hash(a).length());assertEquals(PatientSurvey.hash(a),PatientSurvey.hash(a));assertNotEquals(PatientSurvey.hash(a),PatientSurvey.hash(b));assertThrows(IllegalArgumentException.class,()->PatientSurvey.hash("bad"));}
    @Test void ratingsAndEmpty(){assertDoesNotThrow(()->new PatientSurvey.Rating(1,5,3,4,5,0));assertThrows(IllegalArgumentException.class,()->new PatientSurvey.Rating(0,5,3,4,5,10));assertThrows(IllegalArgumentException.class,()->new PatientSurvey.Rating(1,5,3,4,5,11));assertNull(PatientSurvey.average(0,0));assertEquals(new BigDecimal("4.5"),PatientSurvey.average(9,2));}
}
