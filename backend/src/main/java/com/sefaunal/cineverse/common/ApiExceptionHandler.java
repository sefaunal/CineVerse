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

/** Answers every error as RFC 9457 in the language of the request; exception details only go to the log. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final Problems problems;

    ApiExceptionHandler(Problems problems) {
        this.problems = problems;
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(ApiException e) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(e.status());
        if (e.retryAfter() != null) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.retryAfter().toSeconds() + 1));
        }
        return response.body(problems.of(e.status(), e.detail(), e.errors()));
    }

    /** When two requests write the same name at once, the unique index stops the second. */
    @ExceptionHandler
    ResponseEntity<Object> handle(DuplicateKeyException e) {
        return respond(UniqueField.violatedBy(e.getMessage())
                .map(unique -> problems.of(HttpStatus.CONFLICT, unique.message(),
                        Map.of(unique.field(), unique.message())))
                .orElseGet(() -> problems.of(HttpStatus.CONFLICT)));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(AuthenticationException e) {
        if (e instanceof AuthenticationServiceException) {
            // The credentials are not wrong, they could not be checked (for example, the database is down).
            return handle((Exception) e);
        }
        return respond(problems.of(HttpStatus.UNAUTHORIZED));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(AccessDeniedException e) {
        return respond(problems.of(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(MultipartException e) {
        return respond(problems.of(HttpStatus.BAD_REQUEST, new Message("error.multipart.required"), Map.of()));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(MethodArgumentTypeMismatchException e) {
        return respond(problems.of(HttpStatus.BAD_REQUEST, Message.INVALID, Map.of(e.getName(), Message.INVALID_VALUE)));
    }

    @ExceptionHandler
    ResponseEntity<Object> handle(Exception e) {
        LOG.error("Unexpected error", e);
        return respond(problems.of(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            // "genreIds" instead of "genreIds[0]", to match the form field.
            errors.putIfAbsent(error.getField().replaceFirst("\\[.*", ""), error.getDefaultMessage());
        }
        return respond(problems.invalid(errors));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (e.getCause() instanceof JacksonException cause && !cause.getPath().isEmpty()
                && cause.getPath().getFirst().getPropertyName() != null) {
            return respond(problems.of(HttpStatus.BAD_REQUEST, Message.INVALID, Map.of(cause.getPath().getFirst().getPropertyName(), Message.INVALID_VALUE)));
        }
        return respond(problems.of(HttpStatus.BAD_REQUEST, new Message("error.body.unreadable"), Map.of()));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
            MissingServletRequestPartException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(problems.of(HttpStatus.BAD_REQUEST, Message.INVALID, Map.of(e.getRequestPartName(), Message.REQUIRED)));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(problems.of(HttpStatus.BAD_REQUEST, Message.INVALID, Map.of(e.getParameterName(), Message.REQUIRED)));
    }

    /** Spring's own exceptions: our text for the status instead of their English description. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            LOG.error("Unexpected error", e);
        }
        return createResponseEntity(problems.of(status), headers, status, request);
    }

    private static ResponseEntity<Object> respond(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }
}
