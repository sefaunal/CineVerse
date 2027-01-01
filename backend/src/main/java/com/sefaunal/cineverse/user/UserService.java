package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.auth.PasswordAttempts;
import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import com.sefaunal.cineverse.common.TextSearch;
import com.sefaunal.cineverse.common.UniqueField;
import com.sefaunal.cineverse.media.ImageStorage;
import com.sefaunal.cineverse.media.ImageStorage.StoredImage;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Güncellemeler belgenin tamamını değil yalnızca değişen alanları yazar. Aksi halde profilini kaydeden kullanıcı,
 * o sırada uygulanan bir engellemeyi eski değerle ezebilirdi.
 */
@Service
public class UserService {

    private final UserRepository users;
    private final MongoTemplate mongo;
    private final PasswordEncoder passwordEncoder;
    private final PasswordAttempts attempts;
    private final ImageStorage images;

    UserService(UserRepository users, MongoTemplate mongo, PasswordEncoder passwordEncoder, PasswordAttempts attempts,
                ImageStorage images) {
        this.users = users;
        this.mongo = mongo;
        this.passwordEncoder = passwordEncoder;
        this.attempts = attempts;
        this.images = images;
    }

    public User register(RegisterRequest request) {
        Map<String, String> taken = new LinkedHashMap<>();
        if (users.existsByUsernameKey(Keys.ofAccount(request.username()))) {
            taken.put("username", UniqueField.USER_USERNAME.message());
        }
        if (users.existsByEmailKey(Keys.ofAccount(request.email()))) {
            taken.put("email", UniqueField.USER_EMAIL.message());
        }
        if (!taken.isEmpty()) {
            throw ApiException.conflict("Kullanıcı adı ya da e-posta kullanılıyor.", taken);
        }
        return create(request, Role.USER);
    }

    User create(RegisterRequest request, Role role) {
        return users.insert(new User(null, request.firstName(), request.lastName(), request.username(),
                Keys.ofAccount(request.username()), request.email(), Keys.ofAccount(request.email()),
                User.searchKey(request.firstName(), request.lastName(), request.username(), request.email()),
                passwordEncoder.encode(request.password()), 0, role, UserStatus.ACTIVE, null,
                Instant.now().truncatedTo(ChronoUnit.MILLIS)));
    }

    public User get(String id) {
        return users.findById(id).orElseThrow(UserService::userNotFound);
    }

    User updateProfile(String id, ProfileRequest request) {
        User user = requirePassword(id, request.password(), "password");
        return update(id, new Update()
                .set("firstName", request.firstName())
                .set("lastName", request.lastName())
                .set("email", request.email())
                .set("emailKey", Keys.ofAccount(request.email()))
                .set("searchKey", User.searchKey(request.firstName(), request.lastName(), user.username(), request.email())));
    }

    User changePassword(String id, String currentPassword, String newPassword) {
        requirePassword(id, currentPassword, "currentPassword");
        return update(id, Update.update("passwordHash", passwordEncoder.encode(newPassword)).inc("credentialsVersion"));
    }

    User changeAvatar(String id, MultipartFile file) {
        StoredImage image = images.storeAvatar(file);
        User previous = images.keepIfSaved(image, () -> {
            User old = mongo.findAndModify(byId(id), Update.update("avatarImage", image.fileName()), User.class);
            if (old == null) {
                throw userNotFound();
            }
            return old;
        });
        if (previous.avatarImage() != null) {
            images.delete(previous.avatarImage());
        }
        return get(id);
    }

    /** Yönetici sayısını etkileyen işlemler sırayla çalışır; yoksa iki yönetici aynı anda ayrılıp sistemi yöneticisiz bırakabilir. */
    synchronized void deactivate(String id, String password) {
        requireAnotherActiveAdmin(requirePassword(id, password, "password"));
        update(id, Update.update("status", UserStatus.DEACTIVATED));
    }

    synchronized User changeRole(String adminId, String id, Role role) {
        User user = requireManageable(adminId, id);
        if (role != Role.ADMIN) {
            requireAnotherActiveAdmin(user);
        }
        return update(id, Update.update("role", role));
    }

    synchronized User changeStatus(String adminId, String id, UserStatus status) {
        User user = requireManageable(adminId, id);
        if (status != UserStatus.ACTIVE) {
            requireAnotherActiveAdmin(user);
        }
        return update(id, Update.update("status", status));
    }

    PageResponse<User> search(String q, Role role, UserStatus status, Paging paging) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        if (role != null) {
            query.addCriteria(Criteria.where("role").is(role));
        }
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status));
        }
        Pattern text = TextSearch.containing(q);
        if (text != null) {
            query.addCriteria(Criteria.where("searchKey").regex(text));
        }
        return paging.find(mongo, query, User.class);
    }

    private User requireManageable(String adminId, String id) {
        if (adminId.equals(id)) {
            throw ApiException.conflict("Kendi rolünüzü ya da durumunuzu değiştiremezsiniz.");
        }
        return get(id);
    }

    private void requireAnotherActiveAdmin(User user) {
        if (user.role() == Role.ADMIN && user.status() == UserStatus.ACTIVE
                && !users.existsByRoleAndStatusAndIdNot(Role.ADMIN, UserStatus.ACTIVE, user.id())) {
            throw ApiException.conflict("Son etkin yönetici hesabı kapatılamaz.");
        }
    }

    private User requirePassword(String id, String password, String field) {
        User user = get(id);
        if (!attempts.verifyOwn(id, () -> passwordEncoder.matches(password, user.passwordHash()))) {
            throw ApiException.invalid(field, "Parola yanlış.");
        }
        return user;
    }

    private User update(String id, Update update) {
        User updated = mongo.findAndModify(byId(id), update, FindAndModifyOptions.options().returnNew(true), User.class);
        if (updated == null) {
            throw userNotFound();
        }
        return updated;
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("id").is(id));
    }

    private static ApiException userNotFound() {
        return ApiException.notFound("Kullanıcı bulunamadı.");
    }
}
