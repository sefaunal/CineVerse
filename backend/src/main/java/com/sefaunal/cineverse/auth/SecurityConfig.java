package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.Keys;
import com.sefaunal.cineverse.config.CineVerseProperties;
import com.sefaunal.cineverse.config.StartupException;
import com.sefaunal.cineverse.user.Role;
import com.sefaunal.cineverse.user.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.RememberMeAuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.time.Duration;

@Configuration
class SecurityConfig {

    private static final String[] CATALOG = {
            "/api/v1/movies/**", "/api/v1/actors/**", "/api/v1/genres", "/api/v1/languages"};
    private static final int MIN_KEY_LENGTH = 32;
    private static final Duration REMEMBER_ME = Duration.ofDays(7);

    /** Images are cached for a long time, so their responses must not carry session or CSRF cookies. */
    @Bean
    @Order(1)
    SecurityFilterChain publicResources(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/media/**", "/actuator/health/**")
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain api(HttpSecurity http, AuthenticationManager authenticationManager,
                            SecurityContextRepository securityContextRepository,
                            CookieCsrfTokenRepository csrfTokenRepository,
                            TokenBasedRememberMeServices rememberMe, UserRepository users, UserSessions sessions,
                            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.GET, CATALOG).permitAll()
                        .requestMatchers(HttpMethod.HEAD, CATALOG).permitAll()
                        .anyRequest().authenticated())
                .authenticationManager(authenticationManager)
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                .rememberMe(remember -> remember.key(rememberMe.getKey()).rememberMeServices(rememberMe))
                .logout(logout -> logout
                        .logoutUrl("/api/v1/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) -> errors.resolveException(request, response, null, e))
                        .accessDeniedHandler((request, response, e) -> errors.resolveException(request, response, null, e)))
                .addFilterAfter(new CurrentUserFilter(users, sessions), RememberMeAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new LimitedPasswordEncoder(new BCryptPasswordEncoder());
    }

    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return username -> users.findByUsernameKey(Keys.ofAccount(username)).map(CurrentUser::of)
                .orElseThrow(() -> UsernameNotFoundException.fromUsername(username));
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder,
                                                TokenBasedRememberMeServices rememberMe) {
        DaoAuthenticationProvider password = new DaoAuthenticationProvider(userDetailsService);
        password.setPasswordEncoder(passwordEncoder);
        // The account status is checked after the password; a banned account would give itself away by answering faster.
        password.setPreAuthenticationChecks(user -> { });
        password.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        return new ProviderManager(password, new RememberMeAuthenticationProvider(rememberMe.getKey()));
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy() {
        return new ChangeSessionIdAuthenticationStrategy();
    }

    @Bean
    CookieCsrfTokenRepository csrfTokenRepository(CineVerseProperties properties) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie.secure(properties.cookieSecure()).sameSite("Lax"));
        return repository;
    }

    /** AbstractRememberMeServices checks the account status and rejects the cookie of a banned or closed account. */
    @Bean
    TokenBasedRememberMeServices rememberMeServices(CineVerseProperties properties, UserDetailsService userDetailsService) {
        String key = properties.rememberMeKey();
        if (key == null || key.length() < MIN_KEY_LENGTH) {
            throw new StartupException("CINEVERSE_REMEMBER_ME_KEY is missing or shorter than " + MIN_KEY_LENGTH + " characters.",
                    "Generate a random key and set it, for example: openssl rand -hex 32");
        }
        TokenBasedRememberMeServices services = new TokenBasedRememberMeServices(key, userDetailsService);
        // The controller calls this only when the user asked to be remembered.
        services.setAlwaysRemember(true);
        services.setTokenValiditySeconds((int) REMEMBER_ME.toSeconds());
        services.setUseSecureCookie(properties.cookieSecure());
        services.setCookieCustomizer(cookie -> cookie.setAttribute("SameSite", "Lax"));
        return services;
    }
}
