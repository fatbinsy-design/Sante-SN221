package sn.santesn.api.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTCreator;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.TokenExpiredException;
import com.auth0.jwt.interfaces.Claim;
import com.auth0.jwt.interfaces.DecodedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Génération et vérification des jetons JWT (HS256).
 * Le format est identique à l'ancienne API Node : les jetons restent compatibles.
 */
@Service
public class JwtService {

    private final Algorithm accessAlgo;
    private final Algorithm refreshAlgo;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.refresh-secret}") String refreshSecret,
                      @Value("${app.jwt.expires-in:1d}") String expiresIn,
                      @Value("${app.jwt.refresh-expires-in:7d}") String refreshExpiresIn) {
        if (secret == null || secret.isBlank() || refreshSecret == null || refreshSecret.isBlank()) {
            throw new IllegalStateException("[ENV] JWT_SECRET et JWT_REFRESH_SECRET sont obligatoires");
        }
        this.accessAlgo = Algorithm.HMAC256(secret);
        this.refreshAlgo = Algorithm.HMAC256(refreshSecret);
        this.accessTtl = parseDuration(expiresIn, Duration.ofDays(1));
        this.refreshTtl = parseDuration(refreshExpiresIn, Duration.ofDays(7));
    }

    public Map<String, Object> generateTokens(AuthUser user) {
        Instant now = Instant.now();
        JWTCreator.Builder access = JWT.create()
                .withClaim("id", user.id())
                .withClaim("email", user.email())
                .withClaim("role", user.role())
                .withIssuedAt(now)
                .withExpiresAt(now.plus(accessTtl));
        if (user.patientId() != null) access.withClaim("patientId", user.patientId());
        if (user.medecinId() != null) access.withClaim("medecinId", user.medecinId());
        if (user.secretaireId() != null) access.withClaim("secretaireId", user.secretaireId());

        String refresh = JWT.create()
                .withClaim("id", user.id())
                .withIssuedAt(now)
                .withExpiresAt(now.plus(refreshTtl))
                .sign(refreshAlgo);

        Map<String, Object> tokens = new LinkedHashMap<>();
        tokens.put("accessToken", access.sign(accessAlgo));
        tokens.put("refreshToken", refresh);
        return tokens;
    }

    /** @throws TokenExpiredException si le jeton a expiré, JWTVerificationException s'il est invalide. */
    public AuthUser verifyAccessToken(String token) {
        DecodedJWT jwt = JWT.require(accessAlgo).build().verify(token);
        return new AuthUser(intClaim(jwt, "id"), strClaim(jwt, "email"), strClaim(jwt, "role"),
                intClaim(jwt, "patientId"), intClaim(jwt, "medecinId"), intClaim(jwt, "secretaireId"));
    }

    public Integer verifyRefreshToken(String token) {
        DecodedJWT jwt = JWT.require(refreshAlgo).build().verify(token);
        return intClaim(jwt, "id");
    }

    private static Integer intClaim(DecodedJWT jwt, String name) {
        Claim c = jwt.getClaim(name);
        if (c == null || c.isNull() || c.isMissing()) return null;
        Double d = c.asDouble();
        return d == null ? null : d.intValue();
    }

    private static String strClaim(DecodedJWT jwt, String name) {
        Claim c = jwt.getClaim(name);
        return c == null || c.isNull() || c.isMissing() ? null : c.asString();
    }

    /** Interprète les durées au format de la librairie Node "ms" : 1d, 12h, 15m, 30s ou un nombre de secondes. */
    static Duration parseDuration(String raw, Duration def) {
        if (raw == null || raw.isBlank()) return def;
        Matcher m = Pattern.compile("^\\s*(\\d+)\\s*([smhdw]?)\\s*$", Pattern.CASE_INSENSITIVE).matcher(raw);
        if (!m.matches()) return def;
        long n = Long.parseLong(m.group(1));
        return switch (m.group(2).toLowerCase()) {
            case "m" -> Duration.ofMinutes(n);
            case "h" -> Duration.ofHours(n);
            case "d" -> Duration.ofDays(n);
            case "w" -> Duration.ofDays(7 * n);
            default -> Duration.ofSeconds(n);
        };
    }
}
