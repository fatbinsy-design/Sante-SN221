package sn.santesn.api.modules.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.modules.auth.AuthDtos.*;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Auth", description = "Inscription, connexion, jetons et profil")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Inscription d'un patient")
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterPatientRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(authService.register(body), "Inscription réussie"));
    }

    @Operation(summary = "Connexion (retourne accessToken + refreshToken)")
    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest body) {
        return ApiResponse.success(authService.login(body.email(), body.password()), "Connexion réussie");
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(@Valid @RequestBody ForgotPasswordRequest body) {
        return ApiResponse.success(authService.forgotPassword(body.email()));
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@Valid @RequestBody ResetPasswordRequest body) {
        return ApiResponse.success(authService.resetPassword(body.token(), body.password()), "Mot de passe réinitialisé");
    }

    @PostMapping("/refresh-token")
    public Map<String, Object> refreshToken(@Valid @RequestBody RefreshTokenRequest body) {
        return ApiResponse.success(authService.refreshToken(body.refreshToken()), "Token rafraîchi");
    }

    @RequireAuth
    @GetMapping("/me")
    public Map<String, Object> me() {
        return ApiResponse.success(authService.currentUser(CurrentUser.get().id()));
    }

    @RequireAuth
    @PutMapping("/me")
    public Map<String, Object> updateMe(@Valid @RequestBody UpdateMeRequest body) {
        return ApiResponse.success(authService.updateMe(CurrentUser.get().id(), body), "Profil mis à jour");
    }

    @RequireAuth
    @PutMapping("/change-password")
    public Map<String, Object> changePassword(@Valid @RequestBody ChangePasswordRequest body) {
        authService.changePassword(CurrentUser.get().id(), body.currentPassword(), body.newPassword());
        return ApiResponse.success(null, "Mot de passe modifié");
    }

    @RequireAuth
    @PostMapping("/logout")
    public Map<String, Object> logout() {
        return ApiResponse.success(Map.of("message", "Déconnexion réussie"), "Déconnexion réussie");
    }
}
