package sn.santesn.api.modules.medecin;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.modules.auth.AuthDtos;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Médecins")
@RestController
@RequestMapping("/api/v1/medecins")
public class MedecinController {

    public record UpdateMedecinRequest(
            @Size(min = 2, message = "Le prénom doit contenir au moins 2 caractères") String prenom,
            @Size(min = 2, message = "Le nom doit contenir au moins 2 caractères") String nom,
            @Size(min = 2, message = "La spécialite est requise") String specialite,
            @Size(min = 8, message = "Le numéro de téléphone est requis") String telephone,
            String adresse,
            Double tarif_consultation,
            @Pattern(regexp = AuthDtos.GMAIL_REGEX, message = AuthDtos.GMAIL_MESSAGE) String email,
            @Size(max = 2_000_000, message = "Image trop volumineuse") String avatarUrl) {}

    private final MedecinService service;

    public MedecinController(MedecinService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> index(@RequestParam(required = false) Integer page,
                                     @RequestParam(required = false) Integer limit,
                                     @RequestParam(required = false) String specialite) {
        int p = page != null && page > 0 ? page : 1;
        int l = limit != null && limit > 0 ? Math.min(limit, 100) : 15;
        Page<Map<String, Object>> r = service.findAll(p, l, specialite);
        return ApiResponse.paginated(r.getContent(), r.getTotalElements(), p, l);
    }

    @GetMapping("/public/catalog")
    public Map<String, Object> publicCatalog() {
        return ApiResponse.success(service.getPublicCatalog());
    }

    @GetMapping("/specialites")
    public Map<String, Object> specialites() {
        return ApiResponse.success(service.getSpecialites());
    }

    @GetMapping("/specialite/{specialite}")
    public Map<String, Object> bySpecialite(@PathVariable String specialite) {
        return ApiResponse.success(service.findBySpecialite(specialite));
    }

    @RequireAuth(roles = {"medecin"})
    @GetMapping("/profile/me")
    public Map<String, Object> profile() {
        return ApiResponse.success(service.findByUserId(CurrentUser.get().id()));
    }

    @GetMapping("/{id}")
    public Map<String, Object> show(@PathVariable Integer id) {
        return ApiResponse.success(service.findById(id));
    }

    /** Un médecin ne peut modifier que son propre profil ; l'administrateur peut modifier tous les profils. */
    @RequireAuth(roles = {"medecin", "admin"})
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody UpdateMedecinRequest b) {
        AuthUser user = CurrentUser.get();
        if (user.isMedecin() && (user.medecinId() == null || !user.medecinId().equals(id))) {
            throw AppException.forbidden("Vous ne pouvez modifier que votre propre profil");
        }
        return ApiResponse.success(service.update(id, new MedecinService.UpdateMedecinCommand(
                b.prenom(), b.nom(), b.specialite(), b.telephone(), b.adresse(), b.tarif_consultation(),
                b.email(), b.avatarUrl())), "Profil mis à jour");
    }
}
