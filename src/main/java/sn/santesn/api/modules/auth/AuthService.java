package sn.santesn.api.modules.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.common.J;
import sn.santesn.api.common.mail.MailerService;
import sn.santesn.api.domain.entity.Medecin;
import sn.santesn.api.domain.entity.Patient;
import sn.santesn.api.domain.entity.Secretaire;
import sn.santesn.api.domain.entity.User;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.repository.MedecinRepository;
import sn.santesn.api.domain.repository.PatientRepository;
import sn.santesn.api.domain.repository.SecretaireRepository;
import sn.santesn.api.domain.repository.UserRepository;
import sn.santesn.api.modules.auth.AuthDtos.AntecedentInput;
import sn.santesn.api.modules.auth.AuthDtos.RegisterPatientRequest;
import sn.santesn.api.modules.auth.AuthDtos.UpdateMeRequest;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.JwtService;

/**
 * Cas d'utilisation de l'authentification : inscription, connexion, jetons,
 * mot de passe oublié, profil. Reprend la logique des AuthUseCases de l'API Node.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern AVATAR_DATA_URL = Pattern.compile("^data:image/(png|jpeg|jpg|webp|gif);base64,", Pattern.CASE_INSENSITIVE);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailerService mailer;
    private final AppEnv env;

    public AuthService(UserRepository users, PatientRepository patients, MedecinRepository medecins,
                       SecretaireRepository secretaires, PasswordEncoder passwordEncoder, JwtService jwtService,
                       MailerService mailer, AppEnv env) {
        this.users = users;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailer = mailer;
        this.env = env;
    }

    // ==================== INSCRIPTION ====================

    @Transactional
    public Map<String, Object> register(RegisterPatientRequest in) {
        String email = in.email().trim().toLowerCase();
        if (users.findActiveByEmail(email).isPresent() || users.findByEmail(email).isPresent()) {
            throw AppException.badRequest("Un utilisateur avec cet email existe déjà");
        }
        String name = in.name() != null && !in.name().isBlank() ? in.name()
                : ((in.prenom() == null ? "" : in.prenom()) + " " + (in.nom() == null ? "" : in.nom())).trim();

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(in.password()));
        user.setName(name);
        user.setRole(Role.patient);
        user = users.save(user);

        if (in.prenom() != null && in.nom() != null && in.telephone() != null) {
            Patient p = new Patient();
            p.setUserId(user.getId());
            p.setPrenom(in.prenom());
            p.setNom(in.nom());
            p.setTelephone(in.telephone());
            if (in.date_naissance() != null && !in.date_naissance().isBlank()) {
                p.setDateNaissance(Dates.parseRequired(in.date_naissance(), "Format date_naissance invalide"));
            }
            p.setAdresse(trimToNull(in.adresse()));
            p.setGroupeSanguin(trimToNull(in.groupe_sanguin()));
            p.setDiabete(Boolean.TRUE.equals(in.diabete()));
            p.setHypertension(Boolean.TRUE.equals(in.hypertension()));
            p.setHepatite(Boolean.TRUE.equals(in.hepatite()));
            p.setAutresPathologies(buildAutresPathologies(in));
            patients.save(p);
        }

        AuthUser payload = new AuthUser(user.getId(), user.getEmail(), user.getRole().name(), null, null, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", J.of("id", user.getId(), "email", user.getEmail(), "name", user.getName(),
                "role", user.getRole(), "avatarUrl", user.getAvatarUrl()));
        result.putAll(jwtService.generateTokens(payload));
        return result;
    }

    /** Regroupe allergies et antécédents dans le champ texte autres_pathologies (comme l'API Node). */
    static String buildAutresPathologies(RegisterPatientRequest in) {
        List<String> lines = new ArrayList<>();
        String explicit = trimToNull(in.autres_pathologies());
        if (explicit != null) lines.add(explicit);

        if (in.allergies() != null) {
            List<String> allergies = in.allergies().stream().filter(Objects::nonNull).map(String::trim)
                    .filter(s -> !s.isEmpty()).toList();
            if (!allergies.isEmpty()) lines.add("Allergies: " + String.join(", ", allergies));
        }
        if (in.antecedents() != null) {
            List<String> summaries = new ArrayList<>();
            for (AntecedentInput a : in.antecedents()) {
                String description = a.description() == null ? null : a.description().trim();
                if (description == null || description.isEmpty()) continue;
                String type = a.type() != null ? "[" + a.type() + "] " : "";
                String date = a.date() != null && !a.date().isBlank() ? " | Date: " + a.date().trim() : "";
                String traitement = a.traitement() != null && !a.traitement().isBlank() ? " | Traitement: " + a.traitement().trim() : "";
                summaries.add(type + description + date + traitement);
            }
            if (!summaries.isEmpty()) lines.add("Antécédents: " + String.join(" ; ", summaries));
        }
        return lines.isEmpty() ? null : String.join("\n", lines);
    }

    // ==================== CONNEXION ====================

    @Transactional(readOnly = true)
    public Map<String, Object> login(String rawEmail, String password) {
        String email = rawEmail.trim().toLowerCase();
        User user = users.findActiveByEmail(email)
                .orElseThrow(() -> AppException.unauthorized("Email ou mot de passe incorrect"));
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw AppException.unauthorized("Email ou mot de passe incorrect");
        }
        AuthUser payload = buildAuthUser(user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", userSummary(user, payload));
        result.putAll(jwtService.generateTokens(payload));
        return result;
    }

    /** Ajoute au jeton l'identifiant métier (patientId / medecinId / secretaireId). */
    public AuthUser buildAuthUser(User user) {
        Integer patientId = patients.findByUserId(user.getId()).map(Patient::getId).orElse(null);
        Integer medecinId = medecins.findByUserId(user.getId()).map(Medecin::getId).orElse(null);
        Integer secretaireId = secretaires.findByUserId(user.getId()).map(Secretaire::getId).orElse(null);
        return new AuthUser(user.getId(), user.getEmail(), user.getRole().name(), patientId, medecinId, secretaireId);
    }

    private Map<String, Object> userSummary(User user, AuthUser payload) {
        Map<String, Object> m = J.of("id", user.getId(), "email", user.getEmail(), "name", user.getName(),
                "role", user.getRole(), "avatarUrl", user.getAvatarUrl());
        m.putAll(J.compact("patientId", payload.patientId(), "medecinId", payload.medecinId(),
                "secretaireId", payload.secretaireId()));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> currentUser(Integer userId) {
        User user = users.findByIdAndIsArchivedFalse(userId)
                .orElseThrow(() -> AppException.unauthorized("Utilisateur non trouvé"));
        return userSummary(user, buildAuthUser(user));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> refreshToken(String refreshToken) {
        Integer id;
        try {
            id = jwtService.verifyRefreshToken(refreshToken);
        } catch (Exception e) {
            throw AppException.unauthorized("Token de refresh invalide");
        }
        User user = users.findByIdAndIsArchivedFalse(id)
                .orElseThrow(() -> AppException.unauthorized("Token de refresh invalide"));
        // Comme l'API Node : le jeton rafraîchi contient id, email et role.
        return jwtService.generateTokens(new AuthUser(user.getId(), user.getEmail(), user.getRole().name(), null, null, null));
    }

    // ==================== MOT DE PASSE OUBLIÉ ====================

    @Transactional
    public Map<String, Object> forgotPassword(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        boolean debug = env.isTrue("LOG_RESET_TOKEN") || !env.isProduction();
        String generic = "Si cet email existe, un lien de réinitialisation sera envoyé";

        var userOpt = users.findActiveByEmail(email);
        if (userOpt.isEmpty()) {
            if (debug) {
                log.info("[Auth] Forgot-password requested for unknown email: {}", email);
                return J.of("message", generic, "debugStatus", "USER_NOT_FOUND");
            }
            return J.of("message", generic);
        }
        User user = userOpt.get();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        int ttl = resetTtlMinutes();
        long expiresAt = Instant.now().plusSeconds(ttl * 60L).toEpochMilli();
        user.setRememberToken(sha256(token) + ":" + expiresAt);
        users.save(user);

        String baseUrl = env.get("FRONTEND_URL", "").replaceAll("/$", "");
        String resetLink = baseUrl + "/auth/reset-password?token=" + token;
        MailerService.MailSendResult sent = mailer.sendPasswordResetEmail(user.getEmail(), resetLink, ttl);

        if (debug || (!sent.sent() && env.isDevelopment())) {
            log.info("[Auth] Password reset link for {}: {}", user.getEmail(), resetLink);
        }
        if (!sent.sent()) {
            log.warn("[Auth] Password reset email not sent: {}", sent.reason());
        }
        if (debug) {
            return J.of("message", generic, "debugResetLink", resetLink,
                    "debugStatus", sent.sent() ? "EMAIL_SENT" : sent.reason());
        }
        return J.of("message", generic);
    }

    @Transactional
    public Map<String, Object> resetPassword(String token, String newPassword) {
        if (newPassword.length() < 8) {
            throw AppException.badRequest("Le mot de passe doit contenir au moins 8 caractères");
        }
        String hash = sha256(token);
        User user = users.findFirstByRememberTokenStartingWithAndIsArchivedFalse(hash + ":")
                .orElseThrow(() -> AppException.badRequest("Token invalide ou expiré"));
        String[] parts = user.getRememberToken().split(":");
        long expiresAt;
        try {
            expiresAt = Long.parseLong(parts[1]);
        } catch (Exception e) {
            throw AppException.badRequest("Token invalide ou expiré");
        }
        if (expiresAt <= System.currentTimeMillis()) {
            throw AppException.badRequest("Token invalide ou expiré");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setRememberToken(null);
        users.save(user);
        return J.of("message", "Mot de passe réinitialisé avec succès");
    }

    private int resetTtlMinutes() {
        String raw = env.get("RESET_PASSWORD_TOKEN_TTL_MINUTES");
        if (raw == null || raw.isEmpty()) return 30;
        try {
            double v = Double.parseDouble(raw);
            if (v <= 0) throw new IllegalStateException();
            return (int) Math.floor(v);
        } catch (Exception e) {
            throw new IllegalStateException("[ENV] RESET_PASSWORD_TOKEN_TTL_MINUTES must be a positive number");
        }
    }

    // ==================== PROFIL ====================

    @Transactional
    public Map<String, Object> updateMe(Integer userId, UpdateMeRequest in) {
        String nextName = in.name() != null && !in.name().isEmpty() ? in.name()
                : ((in.firstName() == null ? "" : in.firstName()) + " " + (in.lastName() == null ? "" : in.lastName())).trim();
        if (nextName.isEmpty()) throw AppException.badRequest("Nom requis");
        if (in.email() == null || in.email().isBlank()) throw AppException.badRequest("Email requis");
        String email = in.email().trim().toLowerCase();

        if (!users.findOtherActiveByEmail(email, userId).isEmpty()) {
            throw AppException.badRequest("Cet email est déjà utilisé");
        }
        User user = users.findById(userId).orElseThrow(() -> AppException.notFound("Utilisateur non trouvé"));
        user.setName(nextName);
        user.setEmail(email);
        if (in.avatarUrl() != null) {
            String avatar = in.avatarUrl().trim();
            if (!avatar.isEmpty() && !isValidAvatar(avatar)) {
                throw AppException.badRequest("Photo invalide. Utilisez une URL HTTP(S) ou importez une image PNG, JPG, WEBP ou GIF.");
            }
            user.setAvatarUrl(avatar.isEmpty() ? null : avatar);
        }
        users.save(user);
        return J.of("id", user.getId(), "email", user.getEmail(), "name", user.getName(),
                "role", user.getRole(), "avatarUrl", user.getAvatarUrl());
    }

    public static boolean isValidAvatar(String value) {
        if (AVATAR_DATA_URL.matcher(value).find()) return true;
        return value.startsWith("http://") || value.startsWith("https://");
    }

    @Transactional
    public void changePassword(Integer userId, String currentPassword, String newPassword) {
        User user = users.findByIdAndIsArchivedFalse(userId)
                .orElseThrow(() -> AppException.notFound("Utilisateur non trouvé"));
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw AppException.badRequest("Mot de passe actuel incorrect");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        users.save(user);
    }

    // ==================== OUTILS ====================

    static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
