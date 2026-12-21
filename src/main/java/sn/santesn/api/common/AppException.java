package sn.santesn.api.common;

import org.springframework.http.HttpStatus;

/** Erreur métier avec code HTTP (équivalent de la classe AppError Node). */
public class AppException extends RuntimeException {

    private final HttpStatus status;
    private final transient Object errors;

    public AppException(String message, HttpStatus status) {
        this(message, status, null);
    }

    public AppException(String message, HttpStatus status, Object errors) {
        super(message);
        this.status = status;
        this.errors = errors;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Object getErrors() {
        return errors;
    }

    public static AppException badRequest(String message) {
        return new AppException(message, HttpStatus.BAD_REQUEST);
    }

    public static AppException badRequest(String message, Object errors) {
        return new AppException(message, HttpStatus.BAD_REQUEST, errors);
    }

    public static AppException unauthorized(String message) {
        return new AppException(message, HttpStatus.UNAUTHORIZED);
    }

    public static AppException forbidden(String message) {
        return new AppException(message, HttpStatus.FORBIDDEN);
    }

    public static AppException notFound(String message) {
        return new AppException(message, HttpStatus.NOT_FOUND);
    }

    public static AppException conflict(String message) {
        return new AppException(message, HttpStatus.CONFLICT);
    }

    public static AppException internal(String message) {
        return new AppException(message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public static AppException of(int status, String message) {
        return new AppException(message, HttpStatus.valueOf(status));
    }
}
