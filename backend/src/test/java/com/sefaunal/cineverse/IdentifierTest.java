package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MongoDB reads an upper case id as the same record, while comparisons in code do not.
 * Only the canonical form may be accepted, otherwise every "is it in use / is it me" rule can be bypassed.
 */
class IdentifierTest extends ApiTest {

    private String genreId;
    private String languageId;
    private String actorId;
    private JsonNode movie;
    private String movieId;
    private Map<String, Object> data;

    @BeforeEach
    void movieInUse() {
        genreId = genre("Drama");
        languageId = language("English");
        actorId = actor("Ada");
        data = with(movieData("Film", genreId, languageId), "actorIds", List.of(actorId));
        movie = createMovie(data);
        movieId = movie.path("id").asString();
    }

    /** Other spellings of an existing id. */
    private static List<String> variants(String id) {
        assertThat(id).matches("[0-9a-f]{24}").isNotEqualTo(id.toUpperCase());
        return List.of(id.toUpperCase(), id.substring(1), id + "0", "%20" + id, "x".repeat(24), "broken");
    }

    @Test
    void readingByAnotherSpellingIsNotFound() {
        for (String id : variants(movieId)) {
            anonymous.get("/movies/" + id).problem(404);
            anonymous.get("/movies/" + id + "/similar").problem(404);
            anonymous.get("/movies/" + id + "/comments").problem(404);
        }
        variants(actorId).forEach(id -> anonymous.get("/actors/" + id).problem(404));
    }

    @Test
    void recordsInUseCannotBeDeletedThroughAnotherSpelling() {
        variants(actorId).forEach(id -> admin.delete("/admin/actors/" + id).problem(404));
        variants(genreId).forEach(id -> admin.delete("/admin/genres/" + id).problem(404));
        variants(languageId).forEach(id -> admin.delete("/admin/languages/" + id).problem(404));
        assertThat(anonymous.get("/movies/" + movieId).expect(200).json()).isEqualTo(movie);
    }

    @Test
    void contentCannotBeChangedThroughAnotherSpelling() {
        for (String id : variants(movieId)) {
            admin.put("/admin/movies/" + id, Multipart.data(with(data, "title", "New"))).problem(404);
            admin.delete("/admin/movies/" + id).problem(404);
        }
        variants(actorId).forEach(id -> admin.put("/admin/actors/" + id,
                Multipart.data(map("name", "New", "gender", "MALE"))).problem(404));
        variants(genreId).forEach(id -> admin.put("/admin/genres/" + id, map("name", "New")).problem(404));
        variants(languageId).forEach(id -> admin.put("/admin/languages/" + id, map("name", "New")).problem(404));
        assertThat(anonymous.get("/movies/" + movieId).expect(200).json()).isEqualTo(movie);
    }

    @Test
    void ownRoleAndStatusCannotBeChangedThroughAnotherSpelling() {
        setRole(register("second"), "ADMIN").expect(200);
        String self = admin.get("/auth/me").json().path("user").path("id").asString();
        for (String id : variants(self)) {
            admin.put("/admin/users/" + id + "/role", map("role", "USER")).problem(404);
            admin.put("/admin/users/" + id + "/status", map("status", "BANNED")).problem(404);
        }
        admin.get("/admin/users").expect(200);
    }

    @Test
    void commentsCannotBeAddedOrDeletedThroughAnotherSpelling() {
        TestUser user = loggedIn("alice");
        String commentId = user.client().post("/movies/" + movieId + "/comments", map("text", "original"))
                .expect(201).json().path("id").asString();
        variants(movieId).forEach(id ->
                user.client().post("/movies/" + id + "/comments", map("text", "lost")).problem(404));
        for (String id : variants(commentId)) {
            user.client().delete("/comments/" + id).problem(404);
            admin.delete("/comments/" + id).problem(404);
        }
        assertThat(Response.strings(anonymous.get("/movies/" + movieId + "/comments").items(), "id"))
                .containsExactly(commentId);
        assertThat(storedDocumentsContaining("lost")).isEmpty();
    }

    @Test
    void idsInsideTheBodyMustBeCanonical() {
        Map<String, String> ids = Map.of("genreIds", genreId, "languageIds", languageId, "actorIds", actorId);
        ids.forEach((field, id) -> variants(id).forEach(variant -> {
            Map<String, Object> invalid = with(data, "title", "New", field, List.of(variant));
            admin.post("/admin/movies", Multipart.data(invalid).withImage(Images.png(TEAL))).problem(400);
            admin.put("/admin/movies/" + movieId, Multipart.data(invalid)).problem(400);
        }));
        assertThat(anonymous.get("/movies").items()).hasSize(1);
    }

    @Test
    void filterIdsMustBeCanonical() {
        variants(genreId).forEach(id -> anonymous.get("/movies?genreId=" + id).problem(400));
        variants(actorId).forEach(id -> anonymous.get("/movies?actorId=" + id).problem(400));
        assertThat(anonymous.get("/movies?genreId=" + genreId + "&actorId=" + actorId).items()).hasSize(1);
    }
}
