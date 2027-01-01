package com.sefaunal.cineverse.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.stereotype.Component;

@Component
public class SessionTerminator {

    private final TokenBasedRememberMeServices rememberMe;

    SessionTerminator(TokenBasedRememberMeServices rememberMe) {
        this.rememberMe = rememberMe;
    }

    /** Oturumu siler, beni-hatırla çerezini iptal eder; istek bundan sonra anonimdir. */
    public void terminate(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, null);
        rememberMe.logout(request, response, null);
    }
}
