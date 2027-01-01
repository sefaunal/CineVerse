package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.user.User;
import com.sefaunal.cineverse.user.UserRepository;
import com.sefaunal.cineverse.user.UserStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Her istekte kullanıcının güncel durumunu okur: engellenen ya da kapatılan hesabın oturumu hemen düşer,
 * rol değişikliği yeniden giriş beklemeden geçerli olur.
 */
class CurrentUserFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final SessionTerminator sessions;

    CurrentUserFilter(UserRepository users, SessionTerminator sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser session) {
            Optional<User> active = users.findById(session.id()).filter(user -> user.status() == UserStatus.ACTIVE);
            if (active.isPresent()) {
                authenticate(CurrentUser.of(active.get()).withoutPassword());
            } else {
                sessions.terminate(request, response);
            }
        }
        chain.doFilter(request, response);
    }

    private static void authenticate(CurrentUser user) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        SecurityContextHolder.setContext(context);
    }
}
