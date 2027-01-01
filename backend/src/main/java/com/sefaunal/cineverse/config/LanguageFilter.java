package com.sefaunal.cineverse.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.LocaleResolver;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Settles the language before any other filter runs, so that errors raised by the security filters are translated the
 * same way as those of the controllers.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
class LanguageFilter extends OncePerRequestFilter {

    private final LocaleResolver localeResolver;

    LanguageFilter(LocaleResolver localeResolver) {
        this.localeResolver = localeResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Locale locale = localeResolver.resolveLocale(request);
        // Images are the same in every language and cached for a year; a Vary header would only split that cache.
        if (!request.getRequestURI().startsWith("/media/")) {
            response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
            response.setHeader(HttpHeaders.VARY, HttpHeaders.ACCEPT_LANGUAGE);
        }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public Locale getLocale() {
                return locale;
            }

            @Override
            public Enumeration<Locale> getLocales() {
                return Collections.enumeration(List.of(locale));
            }
        }, response);
    }

    /**
     * Picks the supported language the client prefers, or English. Reads the header itself because the servlet API
     * answers with the locale of the JVM when the header is missing or unreadable.
     */
    @Component("localeResolver")
    static class AcceptLanguageResolver implements LocaleResolver {

        private static final List<Locale> SUPPORTED = List.of(Locale.ENGLISH, Locale.of("tr"));

        @Override
        public Locale resolveLocale(HttpServletRequest request) {
            String header = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
            if (header == null) {
                return Locale.ENGLISH;
            }
            try {
                List<Locale.LanguageRange> accepted = Locale.LanguageRange.parse(header).stream()
                        .filter(range -> range.getWeight() > 0).toList();
                return Objects.requireNonNullElse(Locale.lookup(accepted, SUPPORTED), Locale.ENGLISH);
            } catch (IllegalArgumentException e) {
                return Locale.ENGLISH;
            }
        }

        @Override
        public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
            throw new UnsupportedOperationException("The language comes from the Accept-Language header");
        }
    }
}
