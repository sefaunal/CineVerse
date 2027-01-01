package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.media.ImageUrls;

import java.time.Instant;

public record UserMe(String id, String firstName, String lastName, String username, String email, Role role,
                     String avatarUrl, Instant createdAt) {

    public static UserMe of(User user) {
        return new UserMe(user.id(), user.firstName(), user.lastName(), user.username(), user.email(), user.role(),
                ImageUrls.of(user.avatarImage()), user.createdAt());
    }
}
