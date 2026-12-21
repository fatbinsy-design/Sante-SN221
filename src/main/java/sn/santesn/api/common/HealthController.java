package sn.santesn.api.common;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vérification simple de disponibilité (en plus de /actuator/health). */
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, Object> health() {
        return J.of("status", "OK", "message", "API Santé SN est en ligne");
    }
}
