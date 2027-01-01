package com.sefaunal.cineverse.actor;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("actors")
public record Actor(@Id String id, String name, String nameKey, Gender gender, String photoImage,
                    String photoThumb, Instant createdAt) {
}
