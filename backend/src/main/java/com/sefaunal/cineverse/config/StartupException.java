package com.sefaunal.cineverse.config;

/** Uygulamanın açılmasını engelleyen, kullanıcının düzeltebileceği durum. */
public class StartupException extends RuntimeException {

    private final String action;

    public StartupException(String description, String action) {
        super(description);
        this.action = action;
    }

    public StartupException(String description, String action, Throwable cause) {
        super(description, cause);
        this.action = action;
    }

    public String action() {
        return action;
    }
}
