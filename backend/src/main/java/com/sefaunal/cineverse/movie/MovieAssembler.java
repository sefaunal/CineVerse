package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.actor.Actor;
import com.sefaunal.cineverse.actor.ActorResponse;
import com.sefaunal.cineverse.actor.ActorService;
import com.sefaunal.cineverse.media.ImageUrls;
import com.sefaunal.cineverse.taxonomy.Taxonomy;
import com.sefaunal.cineverse.taxonomy.TaxonomyService;
import com.sefaunal.cineverse.taxonomy.Term;
import com.sefaunal.cineverse.taxonomy.TermResponse;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Turns ids into names, with one query for genres and one for languages however many movies there are. */
@Component
class MovieAssembler {

    private final TaxonomyService taxonomies;
    private final ActorService actors;

    MovieAssembler(TaxonomyService taxonomies, ActorService actors) {
        this.taxonomies = taxonomies;
        this.actors = actors;
    }

    List<MovieCard> cards(List<Movie> movies) {
        Map<String, Term> genres = terms(Taxonomy.GENRE, movies, Movie::genreIds);
        Map<String, Term> languages = terms(Taxonomy.LANGUAGE, movies, Movie::languageIds);
        return movies.stream()
                .map(movie -> new MovieCard(movie.id(), movie.title(), movie.description(), movie.releaseDate(),
                        movie.rating(), ImageUrls.of(movie.posterImage()), ImageUrls.of(movie.posterThumb()), movie.theme(),
                        resolve(movie.genreIds(), genres, TermResponse::of),
                        resolve(movie.languageIds(), languages, TermResponse::of)))
                .toList();
    }

    MovieDetail detail(Movie movie) {
        MovieCard card = cards(List.of(movie)).getFirst();
        Map<String, Actor> cast = byId(actors.findAll(movie.actorIds()), Actor::id);
        return new MovieDetail(card.id(), card.title(), card.description(), card.releaseDate(), card.rating(),
                card.posterUrl(), card.posterThumbUrl(), card.theme(), card.genres(), card.languages(), movie.trailerUrl(),
                resolve(movie.actorIds(), cast, ActorResponse::of));
    }

    private Map<String, Term> terms(Taxonomy taxonomy, List<Movie> movies, Function<Movie, List<String>> ids) {
        Set<String> all = movies.stream().flatMap(movie -> ids.apply(movie).stream()).collect(Collectors.toSet());
        return byId(taxonomies.findAll(taxonomy, all), Term::id);
    }

    private static <T> Map<String, T> byId(List<T> records, Function<T, String> id) {
        return records.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    /** Skips records deleted in the meantime. */
    private static <T, R> List<R> resolve(List<String> ids, Map<String, T> records, Function<T, R> mapper) {
        return ids.stream().map(records::get).filter(Objects::nonNull).map(mapper).toList();
    }
}
