package sn.santesn.api.modules.settings;

import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Paramètres")
@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    private final SettingsService service;

    public SettingsController(SettingsService service) {
        this.service = service;
    }

    @GetMapping("/public-site")
    public Map<String, Object> publicSite() {
        return ApiResponse.success(service.getPublicSiteSettings());
    }

    @RequireAuth
    @GetMapping("/app")
    public Map<String, Object> app() {
        return ApiResponse.success(service.getAdminSettings());
    }

    @RequireAuth
    @GetMapping("/me")
    public Map<String, Object> me() {
        return ApiResponse.success(service.getUserSettings(CurrentUser.get().id()));
    }

    @RequireAuth
    @PutMapping("/me")
    public Map<String, Object> updateMe(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(service.updateUserSettings(CurrentUser.get().id(), body), "Préférences mises à jour");
    }

    @RequireAuth(roles = {"admin"})
    @GetMapping("/admin")
    public Map<String, Object> admin() {
        return ApiResponse.success(service.getAdminSettings());
    }

    @RequireAuth(roles = {"admin"})
    @PutMapping("/admin")
    public Map<String, Object> updateAdmin(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(service.updateAdminSettings(body), "Paramètres admin mis à jour");
    }

    @RequireAuth(roles = {"admin"})
    @DeleteMapping("/admin")
    public Map<String, Object> resetAdmin() {
        return ApiResponse.success(service.resetAdminSettings(), "Paramètres admin réinitialisés");
    }
}
