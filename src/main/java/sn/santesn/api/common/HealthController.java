package sn.santesn.api.common;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vérification simple de disponibilité (en plus de /actuator/health). */
@RestController
public class HealthController {

    /** Page d'accueil légère pour indiquer que le service API est disponible. */
    @GetMapping("/")
    public Map<String, Object> home() {
        return J.of(
                "name", "API Santé SN",
                "status", "OK",
                "message", "API en ligne",
                "health", "/health",
                "docs", "/api-docs");
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return J.of("status", "OK", "message", "API Santé SN est en ligne");
    }
}
