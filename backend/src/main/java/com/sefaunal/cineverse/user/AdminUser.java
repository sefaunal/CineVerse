package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.media.ImageUrls;

import java.time.Instant;

public record AdminUser(String id, String firstName, String lastName, String username, String email, Role role,
                        String avatarUrl, Instant createdAt, UserStatus status) {

    static AdminUser of(User user) {
        return new AdminUser(user.id(), user.firstName(), user.lastName(), user.username(), user.email(), user.role(),
                ImageUrls.of(user.avatarImage()), user.createdAt(), user.status());
    }
}
