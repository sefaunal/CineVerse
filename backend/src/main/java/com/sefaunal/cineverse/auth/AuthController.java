package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Texts;
import com.sefaunal.cineverse.user.RegisterRequest;
import com.sefaunal.cineverse.user.UserMe;
import com.sefaunal.cineverse.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Çıkış ({@code POST /auth/logout}) SecurityConfig'de tanımlıdır. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final UserService users;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final TokenBasedRememberMeServices rememberMe;

    AuthController(UserService users, AuthenticationManager authenticationManager,
                   SessionAuthenticationStrategy sessionStrategy, SecurityContextRepository securityContextRepository,
                   TokenBasedRememberMeServices rememberMe) {
        this.users = users;
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.securityContextRepository = securityContextRepository;
        this.rememberMe = rememberMe;
    }

    record LoginRequest(@NotBlank(message = "Kullanıcı adı zorunlu.") String username,
                        @NotNull(message = "Parola zorunlu.") String password,
                        Boolean rememberMe) {
        LoginRequest {
            username = Texts.strip(username);
        }

        @Override
        public String toString() {
            return "LoginRequest";
        }
    }

    record Me(UserMe user) {
    }

    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }

    @GetMapping("/me")
    Me me(@AuthenticationPrincipal CurrentUser me) {
        return new Me(me == null ? null : UserMe.of(users.get(me.id())));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserMe register(@Valid @RequestBody RegisterRequest request) {
        return UserMe.of(users.register(request));
    }

    @PostMapping("/login")
    UserMe login(@Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        CurrentUser user = authenticate(login);
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());

        sessionStrategy.onAuthentication(authentication, request, response);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        if (Boolean.TRUE.equals(login.rememberMe())) {
            rememberMe.loginSuccess(request, response, authentication);
        } else {
            // Önceki hesaptan kalmış bir çerez, bu oturum bitince o hesabı geri getirmesin.
            rememberMe.logout(request, response, null);
        }
        return UserMe.of(users.get(user.id()));
    }

    private CurrentUser authenticate(LoginRequest login) {
        try {
            Authentication verified = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(login.username(), login.password()));
            return ((CurrentUser) verified.getPrincipal()).withoutPassword();
        } catch (BadCredentialsException | AccountStatusException e) {
            throw ApiException.unauthorized("Kullanıcı adı ya da parola hatalı.");
        }
    }
}
