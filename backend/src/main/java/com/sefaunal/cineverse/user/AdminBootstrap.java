package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.config.CineVerseProperties;
import com.sefaunal.cineverse.config.StartupException;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Hiç yönetici yoksa ortam değişkenlerinden ilk yöneticiyi oluşturur. */
@Component
public class AdminBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final String ACTION = "CINEVERSE_ADMIN_USERNAME, CINEVERSE_ADMIN_EMAIL ve CINEVERSE_ADMIN_PASSWORD değerlerini düzeltin.";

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
            LOG.warn("Hiç yönetici yok. İlk yöneticiyi oluşturmak için CINEVERSE_ADMIN_USERNAME, CINEVERSE_ADMIN_EMAIL "
                    + "ve CINEVERSE_ADMIN_PASSWORD değerlerinin üçünü de doldurup uygulamayı yeniden başlatın.");
            return;
        }
        RegisterRequest request = new RegisterRequest("CineVerse", "Yönetici", admin.username(), admin.email(), admin.password());
        String problems = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted().collect(Collectors.joining("\n"));
        if (!problems.isEmpty()) {
            throw new StartupException("İlk yönetici bilgileri geçersiz:\n" + problems, ACTION);
        }
        try {
            userService.create(request, Role.ADMIN);
        } catch (DuplicateKeyException e) {
            throw new StartupException("İlk yönetici oluşturulamadı: kullanıcı adı ya da e-posta başka bir hesapta kullanılıyor.", ACTION, e);
        }
        LOG.info("İlk yönetici hesabı oluşturuldu.");
    }
}
