package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.actor.ActorResponse;
import com.sefaunal.cineverse.media.Theme;
import com.sefaunal.cineverse.taxonomy.TermResponse;

import java.time.LocalDate;
import java.util.List;

record MovieDetail(String id, String title, String description, LocalDate releaseDate, double rating, String posterUrl,
                   String posterThumbUrl, Theme theme, List<TermResponse> genres, List<TermResponse> languages, String trailerUrl,
                   List<ActorResponse> actors) {
}
