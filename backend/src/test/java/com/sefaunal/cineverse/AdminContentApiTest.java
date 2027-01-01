package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Movies, actors, genres and languages as the admin manages them. */
class AdminContentApiTest extends ApiTest {

    private static final String UNKNOWN = "65a000000000000000000001";

    // --- movies -------------------------------------------------------------------------------

    @Test
    void createReturnsTheDetailAndStoresThePoster() {
        JsonNode movie = createMovie("Film");
        assertThat(movie.path("actors").isArray()).isTrue();
        assertThat(movie.has("trailerUrl")).isTrue();
        assertThat(movie.path("trailerUrl").isNull()).isTrue();
        assertThat(anonymous.get("/movies/" + movie.path("id").asString()).expect(200).json()).isEqualTo(movie);
        assertThat(app.imageFiles()).containsExactly(app.imageFile(movie.path("posterUrl").asString()));
    }

    @Test
    void acceptsDataSentAsABrowserBlob() {
        // new FormData().append("data", new Blob([json], {type: "application/json"}))
        String json = "{\"name\":\"Blob\",\"gender\":\"OTHER\"}";
        admin.post("/admin/actors", new Multipart().part("data", "blob", "application/json", json.getBytes())).expect(201);
    }

    static Stream<Arguments> invalidMovieFields() {
        return Stream.of(
                arguments("title", ""), arguments("title", "   "), arguments("title", null),
                arguments("title", "x".repeat(201)),
                arguments("description", ""), arguments("description", null), arguments("description", "x".repeat(5001)),
                arguments("releaseDate", null), arguments("releaseDate", "2024-13-01"), arguments("releaseDate", "2023-02-30"),
                arguments("releaseDate", "dün"),
                arguments("rating", null), arguments("rating", -0.1), arguments("rating", 10.1), arguments("rating", "iyi"),
                arguments("trailerUrl", "javascript:alert(1)"), arguments("trailerUrl", "ftp://example.com/x"),
                arguments("trailerUrl", "data:text/html,x"), arguments("trailerUrl", "//example.com/x"),
                arguments("trailerUrl", "fragman"),
                arguments("genreIds", List.of()), arguments("genreIds", null), arguments("genreIds", List.of(UNKNOWN)),
                arguments("genreIds", List.of("bozuk")),
                arguments("languageIds", List.of()), arguments("languageIds", null),
                arguments("languageIds", List.of(UNKNOWN)),
                arguments("actorIds", List.of(UNKNOWN)));
    }

    @ParameterizedTest
    @MethodSource("invalidMovieFields")
    void invalidMovieDataIsRejectedOnCreateAndUpdate(String field, Object value) {
        Map<String, Object> valid = movieData("Film", genre("Dram"), language("Türkçe"));
        JsonNode existing = createMovie(valid);
        Map<String, Object> invalid = with(valid, "title", "Yeni", field, value);

        admin.post("/admin/movies", Multipart.data(invalid).withImage(Images.png(TEAL))).problem(400);
        admin.put("/admin/movies/" + existing.path("id").asString(),
                Multipart.data(invalid).withImage(Images.png(TEAL))).problem(400);

        List<JsonNode> movies = anonymous.get("/movies").items();
        assertThat(Response.strings(movies, "title")).containsExactly("Film");
        assertThat(app.imageFiles()).as("no orphaned uploads")
                .containsExactly(app.imageFile(existing.path("posterUrl").asString()));
    }

    @Test
    void validationErrorsNameTheField() {
        Map<String, Object> data = movieData("", "x", "y");
        admin.post("/admin/movies", Multipart.data(with(data, "rating", 11, "genreIds", List.of()))
                .withImage(Images.png(TEAL))).fieldErrors(400, "title", "rating", "genreIds");
    }

    @Test
    void limitsAreInclusive() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        createMovie(with(data, "title", "x".repeat(200), "description", "x".repeat(5000), "rating", 10,
                "trailerUrl", "http://example.com/a"));
        createMovie(with(data, "title", "y", "description", "x", "rating", 0));
    }

    @Test
    void posterAndDataAreRequiredOnCreate() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        admin.post("/admin/movies", Multipart.data(data)).problem(400);
        admin.post("/admin/movies", Multipart.image(Images.png(TEAL))).problem(400);
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void updateWithoutImageKeepsPosterAndTheme() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        JsonNode before = createMovie(data);
        String id = before.path("id").asString();

        JsonNode after = admin.put("/admin/movies/" + id, Multipart.data(with(data, "title", "Yeni Ad", "rating", 3.5,
                "releaseDate", "2001-02-03", "description", "Yeni"))).expect(200).json();

        assertThat(after.path("id").asString()).isEqualTo(id);
        assertThat(after.path("title").asString()).isEqualTo("Yeni Ad");
        assertThat(after.path("rating").asDouble()).isEqualTo(3.5);
        assertThat(after.path("releaseDate").asString()).isEqualTo("2001-02-03");
        assertThat(after.path("posterUrl")).isEqualTo(before.path("posterUrl"));
        assertThat(after.path("theme")).isEqualTo(before.path("theme"));
        anonymous.get(after.path("posterUrl").asString()).expect(200);
        assertThat(anonymous.get("/movies/" + id).json()).isEqualTo(after);
    }

    @Test
    void updateKeepsThePlaceInTheNewestOrder() {
        Map<String, Object> data = movieData("Eski", genre("Dram"), language("Türkçe"));
        String old = createMovie(data).path("id").asString();
        nextMillisecond();
        createMovie(with(data, "title", "Yeni"));
        admin.put("/admin/movies/" + old, Multipart.data(with(data, "rating", 1))).expect(200);
        assertThat(Response.strings(anonymous.get("/movies").items(), "title")).containsExactly("Yeni", "Eski");
    }

    @Test
    void replacingThePosterDeletesTheOldFileAndUpdatesTheTheme() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        JsonNode before = admin.post("/admin/movies",
                Multipart.data(data).withImage(Images.png(new Color(200, 20, 20)))).expect(201).json();

        JsonNode after = admin.put("/admin/movies/" + before.path("id").asString(),
                Multipart.data(data).withImage(Images.png(new Color(20, 40, 200)))).expect(200).json();

        assertThat(after.path("posterUrl")).isNotEqualTo(before.path("posterUrl"));
        assertThat(after.path("theme")).isNotEqualTo(before.path("theme"));
        assertThat(app.imageFiles()).containsExactly(app.imageFile(after.path("posterUrl").asString()));
        anonymous.get(before.path("posterUrl").asString()).expect(404);
    }

    @Test
    void movieTitleConflictLeavesNoFileBehind() {
        Map<String, Object> data = movieData("Gökyüzü", genre("Dram"), language("Türkçe"));
        JsonNode first = createMovie(data);
        JsonNode second = createMovie(with(data, "title", "Güneş"));

        admin.post("/admin/movies", Multipart.data(with(data, "title", "GÖKYÜZÜ")).withImage(Images.png(TEAL))).problem(409);
        admin.post("/admin/movies", Multipart.data(with(data, "title", "güneş")).withImage(Images.png(TEAL))).problem(409);
        admin.put("/admin/movies/" + second.path("id").asString(),
                Multipart.data(data).withImage(Images.png(TEAL))).problem(409);

        assertThat(app.imageFiles()).containsExactlyInAnyOrder(
                app.imageFile(first.path("posterUrl").asString()), app.imageFile(second.path("posterUrl").asString()));
        assertThat(anonymous.get("/movies/" + second.path("id").asString()).json()).isEqualTo(second);
    }

    @Test
    void concurrentMoviesWithOneTitleLeaveOneMovieAndOneFile() throws Exception {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        List<Callable<Response>> calls = range(6).stream().map(i -> adminCall(client ->
                client.post("/admin/movies", Multipart.data(data).withImage(Images.png(TEAL))))).toList();

        List<Response> responses = concurrently(calls);

        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() != 201).allSatisfy(r -> r.problem(409));
        assertThat(anonymous.get("/movies").items()).hasSize(1);
        assertThat(app.imageFiles()).hasSize(1);
    }

    private Callable<Response> adminCall(Function<ApiClient, Response> call) {
        ApiClient client = newClient();
        client.login(TestApp.ADMIN_USERNAME,
                TestApp.ADMIN_PASSWORD).expect(200);
        client.csrfToken();
        return () -> retryWhileBusy(() -> call.apply(client));
    }

    @Test
    void clientsCannotChooseIdPosterOrTheme() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        JsonNode existing = createMovie(data);
        Response response = admin.post("/admin/movies", Multipart.data(with(data, "title", "Diğer",
                "id", existing.path("id").asString(), "posterUrl", "https://evil.example/x.png",
                "theme", map("bg", "red"))).withImage(Images.png(TEAL)));
        assertThat(response.status()).isIn(201, 400);
        if (response.status() == 201) {
            assertThat(response.json().path("id")).isNotEqualTo(existing.path("id"));
            assertThat(response.json().path("posterUrl").asString()).startsWith("/media/images/");
            assertThat(response.json().path("theme").path("bg").asString()).startsWith("#");
        }
        assertThat(anonymous.get("/movies/" + existing.path("id").asString()).json()).isEqualTo(existing);
    }

    @Test
    void deletingAMovieRemovesItsCommentsAndPoster() {
        Map<String, Object> data = movieData("Silinecek", genre("Dram"), language("Türkçe"));
        JsonNode doomed = createMovie(data);
        JsonNode kept = createMovie(with(data, "title", "Kalacak"));
        TestUser user = loggedIn("ayse");
        String id = doomed.path("id").asString();
        String commentId = user.client().post("/movies/" + id + "/comments", map("text", "silinecek-yorum"))
                .expect(201).json().path("id").asString();
        user.client().post("/movies/" + kept.path("id").asString() + "/comments", map("text", "kalacak-yorum")).expect(201);

        admin.delete("/admin/movies/" + id).expect(204);

        anonymous.get("/movies/" + id).problem(404);
        anonymous.get("/movies/" + id + "/comments").problem(404);
        user.client().delete("/comments/" + commentId).problem(404);
        assertThat(storedDocumentsContaining("silinecek-yorum")).isEmpty();
        assertThat(storedDocumentsContaining("kalacak-yorum")).hasSize(1);
        assertThat(app.imageFiles()).containsExactly(app.imageFile(kept.path("posterUrl").asString()));
        anonymous.get(doomed.path("posterUrl").asString()).expect(404);
    }

    @Test
    void unknownMoviesAreNotFound() {
        Map<String, Object> data = movieData("Film", genre("Dram"), language("Türkçe"));
        admin.put("/admin/movies/" + UNKNOWN, Multipart.data(data).withImage(Images.png(TEAL))).problem(404);
        admin.delete("/admin/movies/" + UNKNOWN).problem(404);
        assertThat(app.imageFiles()).isEmpty();
    }

    // --- actors -------------------------------------------------------------------------------

    @Test
    void actorCanBeCreatedWithAndWithoutPhoto() {
        JsonNode plain = admin.post("/admin/actors", Multipart.data(map("name", "Ada", "gender", "FEMALE")))
                .expect(201).json();
        assertThat(plain.propertyNames()).containsExactlyInAnyOrder("id", "name", "gender", "photoUrl",
                "photoThumbUrl");
        assertThat(plain.path("photoUrl").isNull()).isTrue();
        assertThat(plain.path("photoThumbUrl").isNull()).isTrue();

        JsonNode withPhoto = admin.post("/admin/actors", Multipart.data(map("name", "Can", "gender", "MALE"))
                .withImage(Images.jpeg(TEAL))).expect(201).json();
        assertThat(withPhoto.path("gender").asString()).isEqualTo("MALE");
        anonymous.get(withPhoto.path("photoUrl").asString()).expect(200);
        assertThat(anonymous.get("/actors/" + withPhoto.path("id").asString()).expect(200).json()).isEqualTo(withPhoto);
    }

    @Test
    void updatingAnActorWithoutImageKeepsThePhoto() {
        JsonNode before = admin.post("/admin/actors", Multipart.data(map("name", "Ada", "gender", "FEMALE"))
                .withImage(Images.png(TEAL))).expect(201).json();

        JsonNode after = admin.put("/admin/actors/" + before.path("id").asString(),
                Multipart.data(map("name", "Ada Yeni", "gender", "OTHER"))).expect(200).json();

        assertThat(after.path("name").asString()).isEqualTo("Ada Yeni");
        assertThat(after.path("gender").asString()).isEqualTo("OTHER");
        assertThat(after.path("photoUrl")).isEqualTo(before.path("photoUrl"));
        anonymous.get(after.path("photoUrl").asString()).expect(200);
    }

    @Test
    void replacingAndDeletingAnActorCleansUpPhotos() {
        Map<String, Object> data = map("name", "Ada", "gender", "FEMALE");
        JsonNode before = admin.post("/admin/actors", Multipart.data(data).withImage(Images.png(TEAL))).expect(201).json();
        String id = before.path("id").asString();

        JsonNode after = admin.put("/admin/actors/" + id, Multipart.data(data).withImage(Images.png(TEAL)))
                .expect(200).json();
        assertThat(app.imageFiles()).containsExactly(app.imageFile(after.path("photoUrl").asString()));
        assertThat(after.path("photoUrl")).isNotEqualTo(before.path("photoUrl"));

        admin.delete("/admin/actors/" + id).expect(204);
        assertThat(app.imageFiles()).isEmpty();
        anonymous.get("/actors/" + id).problem(404);
    }

    @Test
    void invalidActorsAreRejected() {
        for (Map<String, Object> data : Arrays.asList(
                map("name", "", "gender", "MALE"), map("name", "  ", "gender", "MALE"), map("gender", "MALE"),
                map("name", "Ada"), map("name", "Ada", "gender", "Female?"))) {
            admin.post("/admin/actors", Multipart.data(data).withImage(Images.png(TEAL))).problem(400);
        }
        assertThat(anonymous.get("/actors").items()).isEmpty();
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void actorNamesAreUniqueIgnoringCase() {
        actor("Şener Ünlü");
        String other = actor("Ada");
        admin.post("/admin/actors", Multipart.data(map("name", "şener ünlü", "gender", "MALE"))
                .withImage(Images.png(TEAL))).problem(409);
        admin.put("/admin/actors/" + other, Multipart.data(map("name", "ŞENER ÜNLÜ", "gender", "MALE"))).problem(409);
        admin.put("/admin/actors/" + other, Multipart.data(map("name", "ADA", "gender", "MALE"))).expect(200);
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void anActorInAMovieCannotBeDeleted() {
        String actorId = actor("Ada");
        Map<String, Object> data = with(movieData("Film", genre("Dram"), language("Türkçe")), "actorIds", List.of(actorId));
        String movieId = createMovie(data).path("id").asString();

        admin.delete("/admin/actors/" + actorId).problem(409);
        anonymous.get("/actors/" + actorId).expect(200);

        admin.delete("/admin/movies/" + movieId).expect(204);
        admin.delete("/admin/actors/" + actorId).expect(204);
    }

    @Test
    void unknownActorsAreNotFound() {
        admin.put("/admin/actors/" + UNKNOWN, Multipart.data(map("name", "X", "gender", "MALE"))).problem(404);
        admin.delete("/admin/actors/" + UNKNOWN).problem(404);
    }

    // --- genres and languages -----------------------------------------------------------------

    private List<String> names(String kind) {
        return Response.strings(anonymous.get("/" + kind).array(), "name");
    }

    @ParameterizedTest
    @ValueSource(strings = {"genres", "languages"})
    void lifecycleOfANamedRecord(String kind) {
        String path = "/admin/" + kind;
        JsonNode created = admin.post(path, map("name", "Birinci")).expect(201).json();
        assertThat(created.propertyNames()).containsExactlyInAnyOrder("id", "name");
        String id = created.path("id").asString();

        assertThat(admin.put(path + "/" + id, map("name", "İkinci")).expect(200).json().path("name").asString())
                .isEqualTo("İkinci");
        assertThat(names(kind)).containsExactly("İkinci");

        admin.delete(path + "/" + id).expect(204);
        assertThat(names(kind)).isEmpty();
        admin.delete(path + "/" + id).problem(404);
        admin.put(path + "/" + id, map("name", "X")).problem(404);
    }

    @ParameterizedTest
    @ValueSource(strings = {"genres", "languages"})
    void namesAreValidated(String kind) {
        String path = "/admin/" + kind;
        for (Object invalid : Arrays.asList("", "   ", null, "x".repeat(76))) {
            admin.post(path, map("name", invalid)).fieldErrors(400, "name");
        }
        admin.post(path, map("name", "x".repeat(75))).expect(201);
        admin.post(path, map("name", "y")).expect(201);
    }

    @ParameterizedTest
    @ValueSource(strings = {"genres", "languages"})
    void namesAreUniqueIgnoringCase(String kind) {
        String path = "/admin/" + kind;
        String first = admin.post(path, map("name", "Çizgi")).expect(201).json().path("id").asString();
        String second = admin.post(path, map("name", "Other")).expect(201).json().path("id").asString();

        admin.post(path, map("name", "çizgi")).problem(409);
        admin.post(path, map("name", "OTHER")).problem(409);
        admin.put(path + "/" + second, map("name", "çizgi")).problem(409);
        admin.put(path + "/" + first, map("name", "çizgi")).expect(200);
        assertThat(names(kind)).containsExactlyInAnyOrder("çizgi", "Other");
    }

    /** I/ı and İ/i are the same letter in two cases, in search and therefore in uniqueness too. */
    @ParameterizedTest
    @CsvSource({"Yıldız,YILDIZ", "İstanbul,istanbul"})
    void uniquenessTreatsDottedAndDotlessITheTurkishWay(String name, String sameName) {
        String genreId = genre(name);
        String languageId = language(name);
        actor(name);
        createMovie(movieData(name, genreId, languageId));

        List<Response> duplicates = List.of(
                admin.post("/admin/genres", map("name", sameName)),
                admin.post("/admin/languages", map("name", sameName)),
                admin.post("/admin/actors", Multipart.data(map("name", sameName, "gender", "MALE"))),
                admin.post("/admin/movies", Multipart.data(movieData(sameName, genreId, languageId))
                        .withImage(Images.png(TEAL))));

        assertThat(duplicates).extracting(Response::status).containsExactly(409, 409, 409, 409);
    }

    @ParameterizedTest
    @ValueSource(strings = {"genres", "languages"})
    void concurrentDuplicatesCreateOneRecord(String kind) throws Exception {
        List<Response> responses = concurrently(range(6).stream().map(i -> adminCall(client ->
                client.post("/admin/" + kind, map("name", i % 2 == 0 ? "Dram" : "DRAM")))).toList());
        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() != 201).allSatisfy(r -> r.problem(409));
        assertThat(names(kind)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"genres", "languages"})
    void recordsInUseCannotBeDeleted(String kind) {
        String genreId = genre("Dram");
        String languageId = language("Türkçe");
        String movieId = createMovie(movieData("Film", genreId, languageId)).path("id").asString();
        String target = "/admin/" + kind + "/" + (kind.equals("genres") ? genreId : languageId);

        admin.delete(target).problem(409);
        assertThat(names(kind)).hasSize(1);

        admin.delete("/admin/movies/" + movieId).expect(204);
        admin.delete(target).expect(204);
    }
}
