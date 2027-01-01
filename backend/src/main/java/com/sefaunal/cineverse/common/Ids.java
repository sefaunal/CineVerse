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
 * Kimlik biçimi tek yerde denetlenir. MongoDB "ABC" ile "abc" kimliğini aynı kayda çevirir ama metin olarak
 * saklanan başvurular eşleşmez; büyük harfli kimlik "kullanımda mı" ve "kendisi mi" denetimlerini atlatırdı.
 */
public final class Ids {

    public static final String PATTERN = "[0-9a-f]{24}";

    private Ids() {
    }

    /** Sorgu süzgecindeki kimlik; boşsa null döner. */
    public static String filter(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!value.matches(PATTERN)) {
            throw ApiException.invalid(field, "Geçersiz kimlik.");
        }
        return value;
    }

    /** Yoldaki {id} ve {...Id} değişkenleri: biçimi bozuk kimliğin kaydı olamaz. */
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
                        throw ApiException.notFound("Aradığınız kayıt bulunamadı.");
                    }
                });
            }
            return true;
        }
    }
}
