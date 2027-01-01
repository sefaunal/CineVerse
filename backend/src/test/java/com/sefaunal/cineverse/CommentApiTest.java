package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommentApiTest extends ApiTest {

    private String movieId;
    private String comments;
    private TestUser author;

    @BeforeEach
    void movieAndAuthor() {
        movieId = createMovie("Film").path("id").asString();
        comments = "/movies/" + movieId + "/comments";
        author = loggedIn("alice");
    }

    private String comment(TestUser user, String text) {
        return user.client().post(comments, map("text", text)).expect(201).json().path("id").asString();
    }

    @Test
    void createdCommentIsReturnedAndListed() {
        JsonNode created = author.client().post(comments, map("text", "Very good")).expect(201).json();

        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "text", "createdAt", "author");
        assertThat(created.path("text").asString()).isEqualTo("Very good");
        assertThat(Instant.parse(created.path("createdAt").asString()))
                .isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(5));
        JsonNode by = created.path("author");
        assertThat(by.propertyNames()).containsExactlyInAnyOrder("id", "username", "avatarUrl");
        assertThat(by.path("id").asString()).isEqualTo(author.id());
        assertThat(by.path("username").asString()).isEqualTo("alice");
        assertThat(by.path("avatarUrl").isNull()).isTrue();

        List<JsonNode> listed = anonymous.get(comments).items();
        assertThat(Response.strings(listed, "id")).containsExactly(created.path("id").asString());
        assertThat(listed.getFirst().path("author")).isEqualTo(by);
    }

    @Test
    void textIsTrimmedBeforeItIsMeasured() {
        assertThat(author.client().post(comments, map("text", " \n  hello world \t ")).expect(201)
                .json().path("text").asString()).isEqualTo("hello world");
        String longest = "x".repeat(1200);
        assertThat(author.client().post(comments, map("text", "  " + longest + "  ")).expect(201)
                .json().path("text").asString()).isEqualTo(longest);
        author.client().post(comments, map("text", "x")).expect(201);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", " \n\t "})
    void blankTextIsRejected(String text) {
        author.client().post(comments, map("text", text)).fieldErrors(400, "text");
    }

    @Test
    void missingAndOverlongTextIsRejected() {
        author.client().post(comments, map()).fieldErrors(400, "text");
        author.client().post(comments, map("text", "x".repeat(1201))).fieldErrors(400, "text");
        assertThat(anonymous.get(comments).items()).isEmpty();
    }

    @Test
    void clientsCannotForgeTheAuthorOrTheMovie() {
        TestUser other = register("other");
        String otherMovie = createMovie("Other").path("id").asString();
        Response response = author.client().post(comments, map("text", "forged", "movieId", otherMovie,
                "movieID", otherMovie, "userId", other.id(), "authorId", other.id(), "author", map("id", other.id()),
                "createdAt", "2001-01-01T00:00:00Z"));
        assertThat(response.status()).isIn(201, 400);
        assertThat(anonymous.get("/movies/" + otherMovie + "/comments").items()).isEmpty();
        assertThat(anonymous.get(comments).items()).allSatisfy(c -> {
            assertThat(c.path("author").path("id").asString()).isEqualTo(author.id());
            assertThat(c.path("createdAt").asString()).doesNotStartWith("2001");
        });
    }

    @Test
    void storedCommentHoldsNoAuthorData() {
        comment(author, "distinctive-comment-text");

        List<Document> stored = storedDocumentsContaining("distinctive-comment-text");

        assertThat(stored).hasSize(1);
        assertThat(stored.getFirst().toJson()).contains(author.id()).contains(movieId)
                .doesNotContain("alice", "Alice", "Smith", "example.com", "$2a$", "$2b$", "$2y$", "password");
        assertThat(stored.getFirst().values()).noneMatch(Document.class::isInstance);
    }

    @Test
    void authorChangesShowUpOnOldComments() {
        comment(author, "old");
        String avatar = author.client().put("/me/avatar", Multipart.image(Images.png(TEAL))).expect(200)
                .json().path("avatarUrl").asString();
        assertThat(anonymous.get(comments).items().getFirst().path("author").path("avatarUrl").asString())
                .isEqualTo(avatar);
    }

    @Test
    void commentsOfAClosedAccountKeepTheirAuthor() {
        comment(author, "farewell");
        author.client().post("/me/deactivate", map("password", PASSWORD)).expect(204);
        JsonNode listed = anonymous.get(comments).items().getFirst();
        assertThat(listed.path("text").asString()).isEqualTo("farewell");
        assertThat(listed.path("author").path("username").asString()).isEqualTo("alice");
    }

    @Test
    void newestCommentsComeFirstAcrossPages() {
        for (String text : List.of("1", "2", "3", "4", "5")) {
            comment(author, text);
            nextMillisecond();
        }
        Response first = anonymous.get(comments + "?size=2");
        assertThat(Response.strings(first.items(), "text")).containsExactly("5", "4");
        assertThat(first.json().path("totalItems").asInt()).isEqualTo(5);
        assertThat(first.json().path("totalPages").asInt()).isEqualTo(3);
        assertThat(Response.strings(anonymous.get(comments + "?size=2&page=2").items(), "text")).containsExactly("1");
    }

    @Test
    void commentsBelongToOneMovie() {
        comment(author, "here");
        String other = createMovie("Other").path("id").asString();
        assertThat(anonymous.get("/movies/" + other + "/comments").items()).isEmpty();
    }

    @Test
    void commentingOnAnUnknownMovieIsNotFound() {
        author.client().post("/movies/65a000000000000000000001/comments", map("text", "x")).problem(404);
    }

    @Test
    void authorCanDeleteOwnComment() {
        String id = comment(author, "remove");
        author.client().delete("/comments/" + id).expect(204);
        assertThat(anonymous.get(comments).items()).isEmpty();
        author.client().delete("/comments/" + id).problem(404);
    }

    @Test
    void anotherUserCannotDeleteTheComment() {
        String id = comment(author, "keep");
        loggedIn("other").client().delete("/comments/" + id).problem(403);
        anonymous.delete("/comments/" + id).problem(401);
        assertThat(Response.strings(anonymous.get(comments).items(), "id")).containsExactly(id);
    }

    @Test
    void adminCanDeleteAnyComment() {
        String id = comment(author, "offensive");
        admin.delete("/comments/" + id).expect(204);
        assertThat(anonymous.get(comments).items()).isEmpty();
    }
}
