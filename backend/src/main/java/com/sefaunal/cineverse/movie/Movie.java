package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.media.Theme;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Document("movies")
public record Movie(@Id String id, String title, String titleKey, String description, LocalDate releaseDate, double rating,
                    String trailerUrl, String posterImage, String posterThumb, Theme theme, List<String> genreIds,
                    List<String> languageIds, List<String> actorIds, Instant createdAt) {
}
