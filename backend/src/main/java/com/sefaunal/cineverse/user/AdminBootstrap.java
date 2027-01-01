package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.config.CineVerseProperties;
import com.sefaunal.cineverse.config.StartupException;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Creates the first administrator from the environment variables when there is none. */
@Component
public class AdminBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final String ACTION = "Correct CINEVERSE_ADMIN_USERNAME, CINEVERSE_ADMIN_EMAIL and CINEVERSE_ADMIN_PASSWORD.";

    private final CineVerseProperties.Admin admin;
    private final UserRepository users;
    private final UserService userService;
    private final Validator validator;

    AdminBootstrap(CineVerseProperties properties, UserRepository users, UserService userService, Validator validator) {
        this.admin = properties.admin();
        this.users = users;
        this.userService = userService;
        this.validator = validator;
    }

    public void run() {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        long filled = Stream.of(admin.username(), admin.email(), admin.password()).filter(StringUtils::hasText).count();
        if (filled < 3) {
            LOG.warn("There is no administrator. To create the first one, set CINEVERSE_ADMIN_USERNAME, CINEVERSE_ADMIN_EMAIL "
                    + "and CINEVERSE_ADMIN_PASSWORD, then restart the application.");
            return;
        }
        RegisterRequest request = new RegisterRequest("CineVerse", "Admin", admin.username(), admin.email(), admin.password());
        // Bean validation follows the thread's locale, which outside a request is the one of the machine.
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        String problems = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted().collect(Collectors.joining("\n"));
        LocaleContextHolder.resetLocaleContext();
        if (!problems.isEmpty()) {
            throw new StartupException("The details of the first administrator are invalid:\n" + problems, ACTION);
        }
        try {
            userService.create(request, Role.ADMIN);
        } catch (DuplicateKeyException e) {
            throw new StartupException("The first administrator could not be created: another account uses the same user name or email.", ACTION, e);
        }
        LOG.info("Created the first administrator.");
    }
}
