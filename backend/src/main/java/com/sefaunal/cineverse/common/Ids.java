package com.sefaunal.cineverse.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Map;

/**
 * The single place that checks the form of an id. MongoDB resolves "ABC" and "abc" to the same record, but references
 * stored as text do not match; an upper-case id would slip past the "in use" and "is it yourself" checks.
 */
public final class Ids {

    public static final String PATTERN = "[0-9a-f]{24}";

    private Ids() {
    }

    /** Id from a query filter; null when blank. */
    public static String filter(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!value.matches(PATTERN)) {
            throw ApiException.invalid(field, "error.id.invalid");
        }
        return value;
    }

    /** Path variables named {id} or {...Id}: a malformed id cannot belong to any record. */
    @Configuration
    static class PathCheck implements WebMvcConfigurer, HandlerInterceptor {

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(this);
        }

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables) {
                variables.forEach((name, value) -> {
                    boolean id = name.equals("id") || name.toString().endsWith("Id");
                    if (id && !value.toString().matches(PATTERN)) {
                        throw ApiException.notFound("problem.404.detail");
                    }
                });
            }
            return true;
        }
    }
}
