package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Keys;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** @param credentialsVersion grows with every password change; sessions carrying an older value are invalid */
@Document("users")
public record User(@Id String id, String firstName, String lastName, String username, String usernameKey,
                   String email, String emailKey, String searchKey, String passwordHash,
                   int credentialsVersion, Role role, UserStatus status,
                   String avatarImage, Instant createdAt) {

    /** For the search in the admin panel. The line breaks keep a query from matching across two fields. */
    static String searchKey(String firstName, String lastName, String username, String email) {
        return String.join("\n", Keys.ofName(firstName + " " + lastName), Keys.ofName(username), Keys.ofName(email));
    }

    /** Keeps the password hash and personal data out of the logs. */
    @Override
    public String toString() {
        return "User[id=" + id + "]";
    }
}
