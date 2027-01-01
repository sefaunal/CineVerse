package com.sefaunal.cineverse.comment;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("comments")
record Comment(@Id String id, String text, Instant createdAt, String movieId, String userId) {
}
