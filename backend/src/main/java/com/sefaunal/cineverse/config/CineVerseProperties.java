package com.sefaunal.cineverse.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties("cineverse")
public record CineVerseProperties(Path dataDir, String rememberMeKey, boolean cookieSecure, Admin admin) {

    public record Admin(String username, String email, String password) {
    }

    /** Anahtar ve parola yanlışlıkla loga düşmesin. */
    @Override
    public String toString() {
        return "CineVerseProperties[dataDir=" + dataDir + "]";
    }
}
