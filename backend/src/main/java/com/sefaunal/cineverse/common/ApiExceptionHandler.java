package com.sefaunal.cineverse.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;

import java.util.Map;
import java.util.TreeMap;

/** Bütün hataları RFC 9457 biçiminde ve Türkçe döner; istisna ayrıntıları yalnızca loga yazılır. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String INVALID_VALUE = "Geçersiz değer.";

    @ExceptionHandler
    ResponseEntity<Object> handle(ApiException e) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(e.status());
        if (e.retryAfter() != null) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.retryAfter().toSeconds() + 1));
        }
        return response.body(Problems.of(e.status(), e.getMessage(), e.errors()));
    }

    /** İki eşzamanlı istek aynı adı yazarsa ikincisini benzersiz indeks durdurur. */
    @ExceptionHandler
    ResponseEntity<Object> handle(DuplicateKeyException e) {
        return respond(UniqueField.violatedBy(e.getMessage())
                .map(unique -> Problems.of(HttpStatus.CONFLICT, unique.message(),
                        Map.of(unique.field(), unique.message())))
                .orElseGet(() -> Problems.of(HttpStatus.CONFLICT)));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(AuthenticationException e) {
        if (e instanceof AuthenticationServiceException) {
            // Kimlik yanlış değil, denetlenemedi (ör. veritabanı yanıt vermiyor).
            return handle((Exception) e);
        }
        return respond(Problems.of(HttpStatus.UNAUTHORIZED));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(AccessDeniedException e) {
        return respond(Problems.of(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(MultipartException e) {
        return respond(Problems.of(HttpStatus.BAD_REQUEST, "İstek gövdesi multipart/form-data biçiminde olmalı.", Map.of()));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(MethodArgumentTypeMismatchException e) {
        return respond(Problems.invalid(Map.of(e.getName(), INVALID_VALUE)));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(Exception e) {
        LOG.error("Beklenmeyen hata", e);
        return respond(Problems.of(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            // "genreIds[0]" yerine "genreIds": form alanıyla eşleşsin.
            errors.putIfAbsent(error.getField().replaceFirst("\\[.*", ""), error.getDefaultMessage());
        }
        return respond(Problems.invalid(errors));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (e.getCause() instanceof JacksonException cause && !cause.getPath().isEmpty()
                && cause.getPath().getFirst().getPropertyName() != null) {
            return respond(Problems.invalid(Map.of(cause.getPath().getFirst().getPropertyName(), INVALID_VALUE)));
        }
        return respond(Problems.of(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı.", Map.of()));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
            MissingServletRequestPartException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(Problems.invalid(Map.of(e.getRequestPartName(), "Bu alan zorunlu.")));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(Problems.invalid(Map.of(e.getParameterName(), "Bu alan zorunlu.")));
    }

    /** Spring'in kendi istisnaları: İngilizce açıklama yerine durum koduna göre Türkçe metin. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            LOG.error("Beklenmeyen hata", e);
        }
        return createResponseEntity(Problems.of(status), headers, status, request);
    }

    private static ResponseEntity<Object> respond(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }
}
