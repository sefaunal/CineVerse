package com.sefaunal.cineverse.common;

import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;

/** İstemciye olduğu gibi gösterilebilecek, beklenen hata. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> errors;
    private final Duration retryAfter;

    private ApiException(HttpStatus status, String detail, Map<String, String> errors) {
        this(status, detail, errors, null);
    }

    private ApiException(HttpStatus status, String detail, Map<String, String> errors, Duration retryAfter) {
        super(detail);
        this.status = status;
        this.errors = errors;
        this.retryAfter = retryAfter;
    }

    public static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Gönderilen bilgiler geçersiz.", Map.of(field, message));
    }

    public static ApiException unauthorized(String detail) {
        return new ApiException(HttpStatus.UNAUTHORIZED, detail, Map.of());
    }

    public static ApiException forbidden(String detail) {
        return new ApiException(HttpStatus.FORBIDDEN, detail, Map.of());
    }

    public static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, detail, Map.of());
    }

    public static ApiException conflict(String detail) {
        return new ApiException(HttpStatus.CONFLICT, detail, Map.of());
    }

    public static ApiException conflict(String detail, Map<String, String> errors) {
        return new ApiException(HttpStatus.CONFLICT, detail, errors);
    }

    public static ApiException tooLarge(String detail) {
        return new ApiException(HttpStatus.CONTENT_TOO_LARGE, detail, Map.of());
    }

    public static ApiException unsupportedImage(String detail) {
        return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, detail, Map.of());
    }

    public static ApiException tooManyAttempts(Duration retryAfter) {
        long minutes = Math.ceilDiv(retryAfter.toSeconds() + 1, 60);
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "Çok fazla hatalı parola denemesi. " + minutes + " dakika sonra tekrar deneyin.", Map.of(), retryAfter);
    }

    public static ApiException busy(Duration retryAfter) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "Sunucu şu anda yoğun. Biraz sonra tekrar deneyin.", Map.of(), retryAfter);
    }

    public HttpStatus status() {
        return status;
    }

    public Map<String, String> errors() {
        return errors;
    }

    /** Yeniden denemeden önce beklenecek süre; yoksa null. */
    public Duration retryAfter() {
        return retryAfter;
    }
}
