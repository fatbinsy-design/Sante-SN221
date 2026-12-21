package sn.santesn.api.common;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Gestion centralisée des erreurs (équivalent du errorMiddleware Node).
 * Toutes les erreurs sont renvoyées au format { success:false, message, errors? }.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Value("${app.env:development}")
    private String appEnv;

    @ExceptionHandler(AppException.class)
    public ResponseEntity<Map<String, Object>> handleApp(AppException ex) {
        if (ex.getStatus().is5xxServerError()) {
            log.error("Erreur applicative", ex);
        }
        return ResponseEntity.status(ex.getStatus()).body(ApiResponse.error(ex.getMessage(), ex.getErrors()));
    }

    /** Erreurs de validation Bean Validation (@Valid sur les DTO). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, Object>> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(validationError(fe.getField(), fe.getDefaultMessage(), fe.getCode()));
        }
        ex.getBindingResult().getGlobalErrors().forEach(ge ->
                errors.add(validationError(ge.getObjectName(), ge.getDefaultMessage(), ge.getCode())));
        return ResponseEntity.badRequest().body(ApiResponse.error("Validation échouée", errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraint(ConstraintViolationException ex) {
        List<Map<String, Object>> errors = new ArrayList<>();
        ex.getConstraintViolations().forEach(v -> {
            String path = v.getPropertyPath().toString();
            String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
            String annotation = v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
            errors.add(validationError(field, v.getMessage(), annotation));
        });
        return ResponseEntity.badRequest().body(ApiResponse.error("Validation échouée", errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("Corps de requête invalide (JSON mal formé ou type incorrect)", null));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> handleParam(Exception ex) {
        String field = ex instanceof MethodArgumentTypeMismatchException m ? m.getName()
                : ((MissingServletRequestParameterException) ex).getParameterName();
        List<Map<String, Object>> errors = List.of(validationError(field, "Paramètre \"" + field + "\" invalide ou manquant", "INVALID_TYPE"));
        return ResponseEntity.badRequest().body(ApiResponse.error("Validation échouée", errors));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrity(DataIntegrityViolationException ex) {
        String msg = String.valueOf(ex.getMostSpecificCause().getMessage());
        if (msg.contains("duplicate key") || msg.contains("unique")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Une ressource avec ces identifiants existe déjà",
                            List.of(Map.of("message", "Valeur dupliquée"))));
        }
        log.error("Violation d'intégrité", ex);
        return ResponseEntity.badRequest().body(ApiResponse.error("Opération refusée : contrainte de données non respectée", null));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(EntityNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Ressource non trouvée", null));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Accès refusé", null));
    }

    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<Map<String, Object>> handleNoRoute(Exception ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Route non trouvée", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleOther(Exception ex) {
        log.error("Erreur interne", ex);
        String message = "development".equalsIgnoreCase(appEnv) ? ex.getMessage() : "Erreur interne du serveur";
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.error(message, null));
    }

    private static Map<String, Object> validationError(String field, String message, String annotation) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("field", field);
        e.put("message", message);
        e.put("code", mapCode(field, annotation));
        return e;
    }

    /** Traduit l'annotation de validation en code d'erreur (mêmes codes que l'API Node). */
    private static String mapCode(String field, String annotation) {
        if (annotation == null) return "INVALID_FORMAT";
        String f = field == null ? "" : field.toLowerCase();
        return switch (annotation) {
            case "NotNull", "NotBlank", "NotEmpty" -> "REQUIRED_FIELD";
            case "Size", "Length" -> "TOO_SHORT";
            case "Min", "Max", "Positive", "PositiveOrZero", "DecimalMin", "DecimalMax" -> "INVALID_NUMBER";
            case "Email" -> "INVALID_EMAIL";
            case "Pattern" -> f.contains("email") ? "INVALID_EMAIL"
                    : f.contains("telephone") || f.contains("phone") ? "INVALID_PHONE"
                    : f.contains("password") ? "INVALID_PASSWORD"
                    : "INVALID_FORMAT";
            case "OneOf" -> "INVALID_ENUM";
            default -> "INVALID_FORMAT";
        };
    }
}
