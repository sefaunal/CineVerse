package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Texts;
import com.sefaunal.cineverse.user.RegisterRequest;
import com.sefaunal.cineverse.user.User;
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
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.atomic.AtomicReference;

/** Logout ({@code POST /auth/logout}) is defined in SecurityConfig. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private static final String WRONG_CREDENTIALS = "error.credentials.wrong";

    private final UserService users;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final UserSessions sessions;
    private final PasswordAttempts attempts;
    private final RegistrationLimit registrations;
    private final TokenBasedRememberMeServices rememberMe;

    AuthController(UserService users, AuthenticationManager authenticationManager,
                   SessionAuthenticationStrategy sessionStrategy, UserSessions sessions, PasswordAttempts attempts,
                   RegistrationLimit registrations, TokenBasedRememberMeServices rememberMe) {
        this.users = users;
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.sessions = sessions;
        this.attempts = attempts;
        this.registrations = registrations;
        this.rememberMe = rememberMe;
    }

    record LoginRequest(@NotBlank(message = "{validation.username.required}") String username,
                        @NotNull(message = "{validation.password.required}") String password,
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
    UserMe register(@Valid @RequestBody RegisterRequest registration, HttpServletRequest request) {
        return UserMe.of(registrations.register(request.getRemoteAddr(), () -> users.register(registration)));
    }

    @PostMapping("/login")
    UserMe login(@Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        User user = authenticate(login, request.getRemoteAddr());
        Authentication authentication = sessions.authenticate(user);
        sessionStrategy.onAuthentication(authentication, request, response);
        sessions.save(user, request, response);

        if (Boolean.TRUE.equals(login.rememberMe())) {
            rememberMe.loginSuccess(request, response, authentication);
        } else {
            // A cookie left by another account must not bring that account back when this session ends.
            rememberMe.logout(request, response, null);
        }
        return UserMe.of(user);
    }

    private User authenticate(LoginRequest login, String ip) {
        AtomicReference<CurrentUser> verified = new AtomicReference<>();
        boolean correct = attempts.verifyLogin(login.username(), ip, () -> {
            try {
                verified.set((CurrentUser) authenticationManager.authenticate(UsernamePasswordAuthenticationToken
                        .unauthenticated(login.username(), login.password())).getPrincipal());
                return true;
            } catch (BadCredentialsException | AccountStatusException e) {
                return false;
            }
        });
        if (!correct) {
            throw ApiException.unauthorized(WRONG_CREDENTIALS);
        }
        User user = users.get(verified.get().id());
        // The password may have changed after it was checked; the old one must not open a session of the new version.
        if (user.credentialsVersion() != verified.get().credentialsVersion()) {
            throw ApiException.unauthorized(WRONG_CREDENTIALS);
        }
        return user;
    }
}
