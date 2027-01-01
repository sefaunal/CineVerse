package com.sefaunal.cineverse.common;

import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;

/** An expected error. Its messages are keys, translated into the language of the request when it is answered. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Message detail;
    private final Map<String, Message> errors;
    private final Duration retryAfter;

    private ApiException(HttpStatus status, Message detail, Map<String, Message> errors) {
        this(status, detail, errors, null);
    }

    private ApiException(HttpStatus status, Message detail, Map<String, Message> errors, Duration retryAfter) {
        super(detail.key());
        this.detail = detail;
        this.status = status;
        this.errors = errors;
        this.retryAfter = retryAfter;
    }

    public static ApiException invalid(String field, String key, Object... arguments) {
        return new ApiException(HttpStatus.BAD_REQUEST, Message.INVALID, Map.of(field, new Message(key, arguments)));
    }

    public static ApiException unauthorized(String key) {
        return new ApiException(HttpStatus.UNAUTHORIZED, new Message(key), Map.of());
    }

    public static ApiException forbidden(String key) {
        return new ApiException(HttpStatus.FORBIDDEN, new Message(key), Map.of());
    }

    public static ApiException notFound(String key) {
        return new ApiException(HttpStatus.NOT_FOUND, new Message(key), Map.of());
    }

    public static ApiException conflict(String key) {
        return new ApiException(HttpStatus.CONFLICT, new Message(key), Map.of());
    }

    public static ApiException conflict(String key, Map<String, Message> errors) {
        return new ApiException(HttpStatus.CONFLICT, new Message(key), errors);
    }

    public static ApiException tooLarge(String key) {
        return new ApiException(HttpStatus.CONTENT_TOO_LARGE, new Message(key), Map.of());
    }

    public static ApiException unsupportedImage(String key) {
        return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, new Message(key), Map.of());
    }

    /** @param key message that takes the remaining minutes */
    public static ApiException tooMany(String key, Duration retryAfter) {
        long minutes = Math.ceilDiv(retryAfter.toSeconds() + 1, 60);
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, new Message(key, minutes), Map.of(), retryAfter);
    }

    public static ApiException busy(Duration retryAfter) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, new Message("error.busy"), Map.of(), retryAfter);
    }

    public HttpStatus status() {
        return status;
    }

    public Message detail() {
        return detail;
    }

    public Map<String, Message> errors() {
        return errors;
    }

    /** How long to wait before trying again, or null. */
    public Duration retryAfter() {
        return retryAfter;
    }
}
