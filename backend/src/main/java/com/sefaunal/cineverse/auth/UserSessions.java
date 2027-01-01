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

    /** Kullanıcıyı bu isteğin oturumuna yazar. */
    public void save(User user, HttpServletRequest request, HttpServletResponse response) {
        authenticate(user);
        contexts.saveContext(SecurityContextHolder.getContext(), request, response);
    }

    /** Kullanıcıyı yalnızca bu istek için tanıtır. */
    Authentication authenticate(User user) {
        CurrentUser current = CurrentUser.of(user).withoutPassword();
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(current, null, current.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        return authentication;
    }

    /** Oturumu siler, beni-hatırla çerezini iptal eder; istek bundan sonra anonimdir. */
    public void terminate(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, null);
        rememberMe.logout(request, response, null);
    }
}
