package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Keys;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** @param credentialsVersion parola her değiştiğinde artar; eski değeri taşıyan oturumlar geçersizdir */
@Document("users")
public record User(@Id String id, String firstName, String lastName, String username, String usernameKey,
                   String email, String emailKey, String searchKey, String passwordHash,
                   int credentialsVersion, Role role, UserStatus status,
                   String avatarImage, Instant createdAt) {

    /** Yönetim ekranındaki arama; alanlar arasındaki satır sonu, aramanın iki alana birden yayılmasını önler. */
    static String searchKey(String firstName, String lastName, String username, String email) {
        return String.join("\n", Keys.ofName(firstName + " " + lastName), Keys.ofName(username), Keys.ofName(email));
    }

    /** Parola özeti ve kişisel bilgiler yanlışlıkla loga düşmesin. */
    @Override
    public String toString() {
        return "User[id=" + id + "]";
    }
}
