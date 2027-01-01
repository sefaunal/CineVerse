package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.Gate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

/** bcrypt is slow on purpose; a flood of logins must not use up every CPU core and stall the site. */
class LimitedPasswordEncoder implements PasswordEncoder {

    private final PasswordEncoder delegate;
    private final Gate gate = new Gate(Math.max(2, Runtime.getRuntime().availableProcessors() - 1), 20, Duration.ofSeconds(5));

    LimitedPasswordEncoder(PasswordEncoder delegate) {
        this.delegate = delegate;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        try (Gate turn = gate.enter()) {
            return delegate.encode(rawPassword);
        }
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        try (Gate turn = gate.enter()) {
            return delegate.matches(rawPassword, encodedPassword);
        }
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return delegate.upgradeEncoding(encodedPassword);
    }
}
