package sn.santesn.api.modules.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Objets d'entrée du module d'authentification (équivalents des schémas Zod). */
public final class AuthDtos {

    private AuthDtos() {}

    public static final String GMAIL_REGEX = "^\\s*[A-Za-z0-9._%+-]+@[Gg][Mm][Aa][Ii][Ll]\\.[Cc][Oo][Mm]\\s*$";
    public static final String GMAIL_MESSAGE = "Email invalide. Utilisez uniquement le format votrenom@gmail.com";

    public record AntecedentInput(
            @NotNull(message = "Le type d'antécédent est requis")
            @Pattern(regexp = "medical|chirurgical|familial|allergie", message = "Valeur invalide pour le champ \"type\". Valeurs autorisées: medical, chirurgical, familial, allergie")
            String type,
            @NotBlank(message = "La description de l'antécédent est requise") String description,
            String date,
            String traitement) {}

    public record RegisterPatientRequest(
            @NotBlank(message = "Le champ \"email\" est obligatoire") @Pattern(regexp = GMAIL_REGEX, message = GMAIL_MESSAGE) String email,
            @NotNull(message = "Le champ \"password\" est obligatoire") @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String password,
            @NotNull(message = "Le champ \"name\" est obligatoire") @Size(min = 2, message = "Le nom doit contenir au moins 2 caractères") String name,
            @NotNull(message = "Le champ \"role\" est obligatoire") @Pattern(regexp = "patient", message = "Seul le rôle patient peut s'inscrire") String role,
            @NotNull(message = "Le champ \"prenom\" est obligatoire") @Size(min = 2, message = "Le prénom doit contenir au moins 2 caractères") String prenom,
            @NotNull(message = "Le champ \"nom\" est obligatoire") @Size(min = 2, message = "Le nom doit contenir au moins 2 caractères") String nom,
            @NotNull(message = "Le champ \"telephone\" est obligatoire") @Size(min = 8, message = "Le numéro de téléphone est requis") String telephone,
            String date_naissance,
            String adresse,
            @Pattern(regexp = "A\\+|A-|B\\+|B-|AB\\+|AB-|O\\+|O-", message = "Valeur invalide pour le champ \"groupe_sanguin\". Valeurs autorisées: A+, A-, B+, B-, AB+, AB-, O+, O-") String groupe_sanguin,
            Boolean diabete,
            Boolean hypertension,
            Boolean hepatite,
            String autres_pathologies,
            List<String> allergies,
            List<@Valid AntecedentInput> antecedents) {}

    public record LoginRequest(
            @NotBlank(message = "Le champ \"email\" est obligatoire") @Pattern(regexp = GMAIL_REGEX, message = GMAIL_MESSAGE) String email,
            @NotBlank(message = "Le mot de passe est requis") String password) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Le champ \"email\" est obligatoire") @Pattern(regexp = GMAIL_REGEX, message = GMAIL_MESSAGE) String email) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Token requis") String token,
            @NotNull(message = "Le champ \"password\" est obligatoire") @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String password) {}

    public record RefreshTokenRequest(@NotBlank(message = "Refresh token requis") String refreshToken) {}

    public record UpdateMeRequest(
            String firstName,
            String lastName,
            String name,
            @Pattern(regexp = GMAIL_REGEX, message = GMAIL_MESSAGE) String email,
            @Size(max = 2_000_000, message = "Image trop volumineuse") String avatarUrl) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Mot de passe actuel requis") String currentPassword,
            @NotNull(message = "Le champ \"newPassword\" est obligatoire") @Size(min = 8, message = "Le nouveau mot de passe doit contenir au moins 8 caractères") String newPassword) {}
}
