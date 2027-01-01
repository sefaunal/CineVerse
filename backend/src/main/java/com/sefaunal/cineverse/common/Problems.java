package com.sefaunal.cineverse.common;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Builds RFC 9457 bodies in the language of the request. */
@Component
class Problems {

    private static final URI BLANK = URI.create("about:blank");
    /** Statuses with texts of their own in messages.properties. */
    private static final Set<Integer> DESCRIBED = Set.of(400, 401, 403, 404, 405, 406, 409, 413, 415, 429, 503);

    private final MessageSource messages;

    Problems(MessageSource messages) {
        this.messages = messages;
    }

    ProblemDetail of(HttpStatusCode status) {
        return of(status, new Message(keyOf(status) + ".detail"), Map.of());
    }

    ProblemDetail of(HttpStatusCode status, Message detail, Map<String, Message> errors) {
        return build(status, translate(detail), errors.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, error -> translate(error.getValue()))));
    }

    /** @param errors already translated messages by field */
    ProblemDetail invalid(Map<String, String> errors) {
        return build(HttpStatus.BAD_REQUEST, translate(Message.INVALID), errors);
    }

    private ProblemDetail build(HttpStatusCode status, String detail, Map<String, String> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(BLANK);
        problem.setTitle(translate(new Message(keyOf(status) + ".title")));
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }

    private String translate(Message message) {
        Object[] arguments = message.arguments().length == 0 ? null : message.arguments();
        return messages.getMessage(message.key(), arguments, LocaleContextHolder.getLocale());
    }

    private static String keyOf(HttpStatusCode status) {
        if (DESCRIBED.contains(status.value())) {
            return "problem." + status.value();
        }
        return status.is5xxServerError() ? "problem.server" : "problem.client";
    }
}
