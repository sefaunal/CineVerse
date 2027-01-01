package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.user.User;
import com.sefaunal.cineverse.user.UserRepository;
import com.sefaunal.cineverse.user.UserStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Reads the current state of the user on every request: the session of a banned or closed account, or of one whose
 * password was changed elsewhere, ends at once, and a new role applies without logging in again.
 */
class CurrentUserFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final UserSessions sessions;

    CurrentUserFilter(UserRepository users, UserSessions sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser session) {
            Optional<User> valid = users.findById(session.id()).filter(user -> user.status() == UserStatus.ACTIVE
                    && user.credentialsVersion() == session.credentialsVersion());
            if (valid.isPresent()) {
                sessions.authenticate(valid.get());
            } else {
                sessions.terminate(request, response);
            }
        }
        chain.doFilter(request, response);
    }
}
