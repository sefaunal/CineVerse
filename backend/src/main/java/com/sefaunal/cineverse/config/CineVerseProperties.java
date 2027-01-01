package com.sefaunal.cineverse.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties("cineverse")
public record CineVerseProperties(Path dataDir, String rememberMeKey, boolean cookieSecure, Admin admin) {

    public record Admin(String username, String email, String password) {
    }

    /** Keeps the key and the password out of the logs. */
    @Override
    public String toString() {
        return "CineVerseProperties[dataDir=" + dataDir + "]";
    }
}
