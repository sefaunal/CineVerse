package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

@Component
public class UserSessions {

    private final TokenBasedRememberMeServices rememberMe;
    private final SecurityContextRepository contexts;

    UserSessions(TokenBasedRememberMeServices rememberMe, SecurityContextRepository contexts) {
        this.rememberMe = rememberMe;
        this.contexts = contexts;
    }

    /** Stores the user in the session of this request. */
    public void save(User user, HttpServletRequest request, HttpServletResponse response) {
        authenticate(user);
        contexts.saveContext(SecurityContextHolder.getContext(), request, response);
    }

    /** Identifies the user for this request only. */
    Authentication authenticate(User user) {
        CurrentUser current = CurrentUser.of(user).withoutPassword();
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(current, null, current.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        return authentication;
    }

    /** Ends the session and cancels the remember-me cookie; the rest of the request is anonymous. */
    public void terminate(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, null);
        rememberMe.logout(request, response, null);
    }
}
