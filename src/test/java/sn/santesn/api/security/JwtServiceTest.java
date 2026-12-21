package sn.santesn.api.security;

import static org.junit.jupiter.api.Assertions.*;

import com.auth0.jwt.exceptions.JWTVerificationException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Génération / vérification des jetons (nécessite la vraie librairie java-jwt : exécuté par Maven). */
class JwtServiceTest {

    private final JwtService jwt = new JwtService("secret-de-test-assez-long-pour-hs256", "refresh-de-test", "1d", "7d");

    @Test
    void allerRetourJetonAcces() {
        Map<String, Object> tokens = jwt.generateTokens(new AuthUser(7, "p@gmail.com", "patient", 3, null, null));
        AuthUser u = jwt.verifyAccessToken((String) tokens.get("accessToken"));
        assertEquals(7, u.id());
        assertEquals("patient", u.role());
        assertEquals(3, u.patientId());
        assertNull(u.medecinId());
        assertEquals(7, jwt.verifyRefreshToken((String) tokens.get("refreshToken")));
    }

    @Test
    void jetonFalsifieRefuse() {
        assertThrows(JWTVerificationException.class, () -> jwt.verifyAccessToken("abc.def.ghi"));
    }

    @Test
    void lectureDesDurees() {
        assertEquals(Duration.ofDays(1), JwtService.parseDuration("1d", Duration.ZERO));
        assertEquals(Duration.ofMinutes(15), JwtService.parseDuration("15m", Duration.ZERO));
        assertEquals(Duration.ofSeconds(3600), JwtService.parseDuration("3600", Duration.ZERO));
    }
}
