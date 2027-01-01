package com.sefaunal.cineverse.comment;

import java.time.Instant;

record CommentResponse(String id, String text, Instant createdAt, Author author) {

    record Author(String id, String username, String avatarUrl) {
    }
}
