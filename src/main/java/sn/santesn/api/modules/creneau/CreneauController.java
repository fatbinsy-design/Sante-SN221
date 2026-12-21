package sn.santesn.api.modules.creneau;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Créneaux")
@RestController
@RequestMapping("/api/v1/creneaux")
public class CreneauController {

    static final String HEURE_REGEX = "^([01]\\d|2[0-3]):([0-5]\\d)$";

    public record CreateCreneauRequest(@NotNull @Positive Integer medecinId,
                                       @NotNull @Min(0) @Max(6) Integer jour,
                                       @NotNull @Pattern(regexp = HEURE_REGEX, message = "Format heure invalide (HH:mm requis)") String heure,
                                       Boolean actif) {}

    public record CreneauItem(@NotNull @Min(0) @Max(6) Integer jour,
                              @NotNull @Pattern(regexp = HEURE_REGEX, message = "Format heure invalide (HH:mm requis)") String heure,
                              Boolean actif) {}

    public record CreateMultipleRequest(@NotNull @Positive Integer medecinId, @NotEmpty List<@Valid CreneauItem> creneaux) {}

    public record UpdateCreneauRequest(@Min(0) @Max(6) Integer jour,
                                       @Pattern(regexp = HEURE_REGEX, message = "Format heure invalide (HH:mm requis)") String heure,
                                       Boolean actif) {}

    private final CreneauService service;

    public CreneauController(CreneauService service) {
        this.service = service;
    }

    @RequireAuth(roles = {"admin", "secretaire"})
    @GetMapping
    public Map<String, Object> getAll() {
        return ApiResponse.success(service.findAll(), "Créneaux récupérés avec succès");
    }

    @RequireAuth
    @GetMapping("/medecin/{medecinId}")
    public Map<String, Object> getByMedecin(@PathVariable Integer medecinId,
                                            @RequestParam(required = false) String includeInactive) {
        boolean inactive = "true".equalsIgnoreCase(includeInactive);
        return ApiResponse.success(service.findByMedecinId(medecinId, inactive), "Créneaux du médecin récupérés avec succès");
    }

    @RequireAuth
    @GetMapping("/medecin/{medecinId}/jour/{jour}")
    public Map<String, Object> getByMedecinAndDay(@PathVariable Integer medecinId, @PathVariable Integer jour) {
        if (jour < 0 || jour > 6) throw AppException.badRequest("Jour invalide (0 à 6)");
        return ApiResponse.success(service.findByMedecinIdAndDay(medecinId, jour), "Créneaux récupérés avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateCreneauRequest b) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.create(b.medecinId(), b.jour(), b.heure(), b.actif()), "Créneau créé avec succès"));
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PostMapping("/multiple")
    public ResponseEntity<Map<String, Object>> createMultiple(@Valid @RequestBody CreateMultipleRequest b) {
        List<CreneauService.CreneauInput> items = b.creneaux().stream()
                .map(c -> new CreneauService.CreneauInput(c.jour(), c.heure(), c.actif())).toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.createMultiple(b.medecinId(), items), "Créneaux créés avec succès"));
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody UpdateCreneauRequest b) {
        return ApiResponse.success(service.update(id, b.jour(), b.heure(), b.actif()), "Créneau mis à jour avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PutMapping("/{id}/toggle")
    public Map<String, Object> toggle(@PathVariable Integer id) {
        Map<String, Object> c = service.toggleActive(id);
        return ApiResponse.success(c, Boolean.TRUE.equals(c.get("actif")) ? "Créneau activé" : "Créneau désactivé");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        service.delete(id);
        return ApiResponse.success(null, "Créneau archivé avec succès");
    }
}
