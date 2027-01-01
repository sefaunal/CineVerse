package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Requests that are each allowed on their own but must not both win. Delays shift the overlap from round to round. */
class ConcurrencyTest extends ApiTest {

    /** Large enough that decoding it leaves a real gap between checking the request and saving it. */
    private static final byte[] POSTER = Images.encode(Images.quarters(1200, 1800), "png");
    private static final int ROUNDS = 12;
    private static final long STEP_MICROS = 10_000;

    private ApiClient secondSession() {
        ApiClient client = newClient();
        client.login(TestApp.ADMIN_USERNAME, TestApp.ADMIN_PASSWORD).expect(200);
        client.csrfToken();
        return client;
    }

    @ParameterizedTest
    @ValueSource(strings = {"actors", "genres", "languages"})
    void creatingAMovieWhileItsPartsAreDeletedLeavesNoDanglingReference(String kind) throws Exception {
        ApiClient deleter = secondSession();
        admin.csrfToken();
        for (int round = 0; round < ROUNDS; round++) {
            String genreId = genre("Genre " + round);
            String languageId = language("Language " + round);
            String actorId = actor("Actor " + round);
            String victim = Map.of("actors", actorId, "genres", genreId, "languages", languageId).get(kind);
            Map<String, Object> data = with(movieData("Film " + round, genreId, languageId), "actorIds", List.of(actorId));
            long delay = round * STEP_MICROS;

            List<Response> responses = concurrently(List.of(
                    () -> admin.post("/admin/movies", Multipart.data(data).withImage(POSTER)),
                    () -> {
                        spinMicros(delay);
                        return deleter.delete("/admin/" + kind + "/" + victim);
                    }));

            assertOnlyOneWins(responses.get(0), 201, responses.get(1));
        }
        assertEveryReferenceResolves();
    }

    @ParameterizedTest
    @ValueSource(strings = {"actors", "genres", "languages"})
    void updatingAMovieWhileItsNewPartsAreDeletedLeavesNoDanglingReference(String kind) throws Exception {
        ApiClient deleter = secondSession();
        admin.csrfToken();
        Map<String, Object> original = movieData("Film", genre("Drama"), language("English"));
        String movieId = createMovie(original).path("id").asString();
        for (int round = 0; round < ROUNDS; round++) {
            String genreId = genre("Genre " + round);
            String languageId = language("Language " + round);
            String actorId = actor("Actor " + round);
            String victim = Map.of("actors", actorId, "genres", genreId, "languages", languageId).get(kind);
            Map<String, Object> data = with(movieData("Film", genreId, languageId), "actorIds", List.of(actorId));
            long delay = round * STEP_MICROS;

            List<Response> responses = concurrently(List.of(
                    () -> admin.put("/admin/movies/" + movieId, Multipart.data(data).withImage(POSTER)),
                    () -> {
                        spinMicros(delay);
                        return deleter.delete("/admin/" + kind + "/" + victim);
                    }));

            assertOnlyOneWins(responses.get(0), 200, responses.get(1));
            assertEveryReferenceResolves();
            admin.put("/admin/movies/" + movieId, Multipart.data(original)).expect(200);
        }
        JsonNode movie = anonymous.get("/movies/" + movieId).expect(200).json();
        assertThat(app.imageFiles()).as("only the files of the one movie").containsExactlyInAnyOrderElementsOf(
                Stream.of("posterUrl", "posterThumbUrl").map(f -> app.imageFile(movie.path(f).asString())).distinct().toList());
    }

    private static void assertOnlyOneWins(Response save, int saved, Response delete) {
        assertThat(save.status()).as(save.text()).isIn(saved, 400, 409);
        assertThat(delete.status()).as(delete.text()).isIn(204, 409);
        assertThat(save.status() == saved && delete.status() == 204)
                .as("saved with a part that was deleted: %s %s", save.status(), delete.status()).isFalse();
    }

    private void assertEveryReferenceResolves() {
        for (JsonNode card : anonymous.get("/movies?size=100").items()) {
            JsonNode movie = anonymous.get("/movies/" + card.path("id").asString()).expect(200).json();
            assertThat(movie.path("genres").size()).as("genres of %s", movie).isEqualTo(1);
            assertThat(movie.path("languages").size()).as("languages of %s", movie).isEqualTo(1);
            movie.path("actors").forEach(a -> anonymous.get("/actors/" + a.path("id").asString()).expect(200));
        }
    }

    @Test
    void deletingAMovieDuringAPosterUpdateLeavesNoFile() throws Exception {
        ApiClient deleter = secondSession();
        admin.csrfToken();
        String genreId = genre("Drama");
        String languageId = language("English");
        for (int round = 0; round < 2 * ROUNDS; round++) {
            Map<String, Object> data = movieData("Film", genreId, languageId);
            String id = createMovie(data).path("id").asString();
            long delay = round * STEP_MICROS;

            List<Response> responses = concurrently(List.of(
                    () -> admin.put("/admin/movies/" + id, Multipart.data(data).withImage(POSTER)),
                    () -> {
                        spinMicros(delay);
                        return deleter.delete("/admin/movies/" + id);
                    }));

            assertThat(responses.get(0).status()).as(responses.get(0).text()).isIn(200, 404);
            responses.get(1).expect(204);
            assertThat(app.imageFiles()).isEmpty();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"demote", "ban", "leave"})
    void twoAdminsGoingAtOnceLeaveAnActiveAdmin(String action) throws Exception {
        TestUser second = loggedIn("second");
        setRole(second, "ADMIN").expect(200);
        TestUser first = new TestUser(admin.get("/auth/me").json().path("user").path("id").asString(),
                TestApp.ADMIN_USERNAME, TestApp.ADMIN_EMAIL, admin);

        for (int round = 0; round < ROUNDS; round++) {
            admin.csrfToken();
            second.client().csrfToken();
            concurrently(List.of(
                    () -> remove(action, first, second, PASSWORD),
                    () -> remove(action, second, first, TestApp.ADMIN_PASSWORD)));

            boolean firstRemains = admin.get("/admin/users").status() == 200;
            boolean secondRemains = second.client().get("/admin/users").status() == 200;
            assertThat(firstRemains || secondRemains).as("an active admin remains in round %d", round).isTrue();

            if (!firstRemains) {
                restore(second, first, TestApp.ADMIN_PASSWORD);
            }
            if (!secondRemains) {
                restore(first, second, PASSWORD);
            }
        }
    }

    /** Takes the target's admin rights away: by the other admin, or by the target leaving on their own. */
    private static Response remove(String action, TestUser actor, TestUser target, String targetPassword) {
        return switch (action) {
            case "demote" -> actor.client().put("/admin/users/" + target.id() + "/role", map("role", "USER"));
            case "ban" -> actor.client().put("/admin/users/" + target.id() + "/status", map("status", "BANNED"));
            default -> target.client().post("/me/deactivate", map("password", targetPassword));
        };
    }

    private static void restore(TestUser actor, TestUser target, String targetPassword) {
        actor.client().put("/admin/users/" + target.id() + "/role", map("role", "ADMIN")).expect(200);
        actor.client().put("/admin/users/" + target.id() + "/status", map("status", "ACTIVE")).expect(200);
        target.client().login(target.username(), targetPassword).expect(200);
    }
}
