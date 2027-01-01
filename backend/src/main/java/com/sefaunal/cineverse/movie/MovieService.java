package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.actor.Actor;
import com.sefaunal.cineverse.actor.ActorService;
import com.sefaunal.cineverse.comment.CommentService;
import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import com.sefaunal.cineverse.common.ReferenceLock;
import com.sefaunal.cineverse.common.TextSearch;
import com.sefaunal.cineverse.common.TurkishOrder;
import com.sefaunal.cineverse.media.ImageStorage;
import com.sefaunal.cineverse.media.ImageStorage.StoredImage;
import com.sefaunal.cineverse.media.ThemeExtractor;
import com.sefaunal.cineverse.taxonomy.Taxonomy;
import com.sefaunal.cineverse.taxonomy.TaxonomyService;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Service
class MovieService {

    private static final int SIMILAR_LIMIT = 4;
    private static final LocalDate EARLIEST_RELEASE = LocalDate.of(1870, 1, 1);
    private static final LocalDate LATEST_RELEASE = LocalDate.of(2999, 12, 31);

    private final MongoTemplate mongo;
    private final ActorService actors;
    private final TaxonomyService taxonomies;
    private final CommentService comments;
    private final ImageStorage images;
    private final ReferenceLock references;

    MovieService(MongoTemplate mongo, ActorService actors, TaxonomyService taxonomies, CommentService comments,
                 ImageStorage images, ReferenceLock references) {
        this.mongo = mongo;
        this.actors = actors;
        this.taxonomies = taxonomies;
        this.comments = comments;
        this.images = images;
        this.references = references;
    }

    PageResponse<Movie> search(String q, String genreId, String actorId, MovieSort sort, Paging paging) {
        Query query = new Query().with(sort.order);
        if (sort == MovieSort.TITLE) {
            query.collation(TurkishOrder.COLLATION);
        }
        if (genreId != null) {
            query.addCriteria(Criteria.where("genreIds").is(genreId));
        }
        if (actorId != null) {
            query.addCriteria(Criteria.where("actorIds").is(actorId));
        }
        Pattern text = TextSearch.containing(q);
        if (text != null) {
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("titleKey").regex(text),
                    Criteria.where("actorIds").in(actors.findIds(text)),
                    Criteria.where("genreIds").in(taxonomies.findIds(Taxonomy.GENRE, text))));
        }
        return paging.find(mongo, query, Movie.class);
    }

    Movie get(String id) {
        Movie movie = mongo.findById(id, Movie.class);
        if (movie == null) {
            throw movieNotFound();
        }
        return movie;
    }

    Movie random(String exclude) {
        Movie movie = exclude != null ? sample(Criteria.where("id").ne(exclude)) : null;
        if (movie == null) {
            // Dışlanan film tek filmse yine o döner; 404 yalnızca katalog boşken.
            movie = sample(new Criteria());
        }
        if (movie == null) {
            throw movieNotFound();
        }
        return movie;
    }

    private Movie sample(Criteria criteria) {
        return mongo.aggregate(Aggregation.newAggregation(Movie.class, Aggregation.match(criteria), Aggregation.sample(1)),
                Movie.class).getUniqueMappedResult();
    }

    List<Movie> similar(String id) {
        Movie movie = get(id);
        return mongo.find(Query.query(Criteria.where("genreIds").in(movie.genreIds()).and("id").ne(id))
                .with(Sort.by(Sort.Direction.DESC, "rating", "id")).limit(SIMILAR_LIMIT), Movie.class);
    }

    Movie create(MovieRequest request, MultipartFile poster) {
        requireReleaseDate(request);
        StoredImage image = images.store(poster);
        return images.keepIfSaved(image, () -> saveReferencing(request, () -> mongo.insert(new Movie(null, request.title(), Keys.ofName(request.title()),
                request.description(), request.releaseDate(), request.rating().doubleValue(), request.trailerUrl(), image.fileName(),
                image.thumbName(), ThemeExtractor.extract(image.preview()), request.genreIds(), request.languageIds(), request.actorIds(),
                Instant.now().truncatedTo(ChronoUnit.MILLIS)))));
    }

    Movie update(String id, MovieRequest request, MultipartFile poster) {
        get(id);
        requireReleaseDate(request);
        Update update = new Update()
                .set("title", request.title())
                .set("titleKey", Keys.ofName(request.title()))
                .set("description", request.description())
                .set("releaseDate", request.releaseDate())
                .set("rating", request.rating().doubleValue())
                .set("trailerUrl", request.trailerUrl())
                .set("genreIds", request.genreIds())
                .set("languageIds", request.languageIds())
                .set("actorIds", request.actorIds());
        StoredImage image = ImageStorage.isMissing(poster) ? null : images.store(poster);
        Movie previous = images.keepIfSaved(image, () -> {
            if (image != null) {
                update.set("posterImage", image.fileName())
                        .set("posterThumb", image.thumbName())
                        .set("theme", ThemeExtractor.extract(image.preview()));
            }
            Movie old = saveReferencing(request, () -> mongo.findAndModify(byId(id), update, Movie.class));
            if (old == null) {
                throw movieNotFound();
            }
            return old;
        });
        if (image != null) {
            images.delete(previous.posterImage(), previous.posterThumb());
        }
        return get(id);
    }

    void delete(String id) {
        Movie deleted = mongo.findAndRemove(byId(id), Movie.class);
        if (deleted == null) {
            throw movieNotFound();
        }
        comments.deleteByMovie(id);
        images.delete(deleted.posterImage(), deleted.posterThumb());
    }

    private <T> T saveReferencing(MovieRequest request, Supplier<T> save) {
        return references.whileReferencing(() -> {
            requireReferences(request);
            return save.get();
        });
    }

    private static void requireReleaseDate(MovieRequest request) {
        if (request.releaseDate().isBefore(EARLIEST_RELEASE) || request.releaseDate().isAfter(LATEST_RELEASE)) {
            throw ApiException.invalid("releaseDate", "Geçerli bir yayın tarihi girin.");
        }
    }

    private void requireReferences(MovieRequest request) {
        if (taxonomies.findAll(Taxonomy.GENRE, request.genreIds()).size() != request.genreIds().size()) {
            throw ApiException.invalid("genreIds", "Seçilen türlerden biri bulunamadı.");
        }
        if (taxonomies.findAll(Taxonomy.LANGUAGE, request.languageIds()).size() != request.languageIds().size()) {
            throw ApiException.invalid("languageIds", "Seçilen dillerden biri bulunamadı.");
        }
        List<Actor> cast = actors.findAll(request.actorIds());
        if (cast.size() != request.actorIds().size()) {
            throw ApiException.invalid("actorIds", "Seçilen oyunculardan biri bulunamadı.");
        }
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("id").is(id));
    }

    private static ApiException movieNotFound() {
        return ApiException.notFound("Film bulunamadı.");
    }
}
