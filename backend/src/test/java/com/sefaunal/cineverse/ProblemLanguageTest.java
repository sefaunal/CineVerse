package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import static org.assertj.core.api.Assertions.assertThat;

/** Title, detail and field messages follow Accept-Language; everything else stays the same. */
class ProblemLanguageTest extends ApiTest {

    /** One way to provoke each kind of error. */
    enum Problem {
        VALIDATION(400, (t, c) -> c.post("/auth/register", map("firstName", "", "lastName", "x".repeat(76),
                "username", "a b", "email", "x", "password", "short"))),
        MISSING_FIELDS(400, (t, c) -> c.post("/auth/register", map())),
        PAGING(400, (t, c) -> c.get("/movies?page=-1")),
        PAGING_TYPE(400, (t, c) -> c.get("/movies?size=x")),
        FILTER(400, (t, c) -> c.get("/movies?genreId=broken")),
        UNREADABLE(400, (t, c) -> c.send("POST", "/auth/login", "application/json", "{".getBytes(), c.csrfToken())),
        NO_SESSION(401, (t, c) -> c.get("/admin/users")),
        LOGIN(401, (t, c) -> c.login("nobody", "wrong-password")),
        MISSING_CSRF(403, (t, c) -> c.sendJson("POST", "/auth/logout", null, null)),
        NOT_ADMIN(403, (t, c) -> {
            register("plain");
            c.login("plain", PASSWORD).expect(200);
            return c.get("/admin/users");
        }),
        NO_MOVIE(404, (t, c) -> c.get("/movies/65a000000000000000000001")),
        NO_ACTOR(404, (t, c) -> c.get("/actors/65a000000000000000000001")),
        WRONG_METHOD(405, (t, c) -> c.delete("/auth/me")),
        NAME_TAKEN(409, (t, c) -> {
            register("taken");
            return c.post("/auth/register", registration("taken"));
        }),
        GENRE_IN_USE(409, (t, c) -> {
            String genreId = t.genre("Drama");
            t.createMovie(movieData("Film", genreId, t.language("English")));
            return asAdmin(c).delete("/admin/genres/" + genreId);
        }),
        TOO_LARGE(413, (t, c) -> uploadPhoto(c, Images.padded(Images.png(TEAL), 15 * 1024 * 1024 + 1))),
        NOT_AN_IMAGE(415, (t, c) -> uploadPhoto(c, "text".getBytes())),
        NOT_JSON(415, (t, c) -> c.send("POST", "/auth/login", "text/plain", "x".getBytes(), c.csrfToken())),
        TOO_MANY_ATTEMPTS(429, (t, c) -> {
            for (int i = 0; i < 10; i++) {
                c.login("nobody", "wrong-password").expect(401);
            }
            return c.login("nobody", "wrong-password");
        });

        private final int status;
        private final BiFunction<ProblemLanguageTest, ApiClient, Response> provoke;

        Problem(int status, BiFunction<ProblemLanguageTest, ApiClient, Response> provoke) {
            this.status = status;
            this.provoke = provoke;
        }

        private static ApiClient asAdmin(ApiClient client) {
            client.login(TestApp.ADMIN_USERNAME,
                    TestApp.ADMIN_PASSWORD).expect(200);
            return client;
        }

        private static Response uploadPhoto(ApiClient client, byte[] image) {
            return asAdmin(client).post("/admin/actors",
                    Multipart.data(map("name", "Ada", "gender", "FEMALE")).withImage(image));
        }
    }

    /** Every call gets a clean database, because most problems need records of their own. */
    private Response provoke(Problem problem, String acceptLanguage) throws Exception {
        resetState();
        return problem.provoke.apply(this, newClient().speaking(acceptLanguage)).problem(problem.status);
    }

    private static List<String> texts(JsonNode problem) {
        List<String> texts = new ArrayList<>(List.of(problem.path("title").asString(), problem.path("detail").asString()));
        problem.path("errors").properties().forEach(e -> texts.add(e.getValue().asString()));
        return texts;
    }

    @ParameterizedTest
    @EnumSource(Problem.class)
    void everyProblemIsTranslated(Problem problem) throws Exception {
        Response english = provoke(problem, "en");
        Response turkish = provoke(problem, "tr");

        assertThat(english.header("Content-Language")).isEqualTo("en");
        assertThat(turkish.header("Content-Language")).isEqualTo("tr");
        for (Response response : List.of(english, turkish)) {
            assertThat(String.join(",", response.headers().allValues("Vary"))).containsIgnoringCase("Accept-Language");
            // Neither message keys nor unfilled placeholders.
            assertThat(texts(response.json())).allSatisfy(text ->
                    assertThat(text).isNotBlank().doesNotContain("{", "}", "??").doesNotMatch("[a-z]+([.-][a-zA-Z]+)+"));
        }
        assertThat(texts(english.json())).allSatisfy(text -> assertThat(text).matches("\\p{ASCII}+"));
        assertThat(texts(turkish.json())).doesNotContainAnyElementsOf(texts(english.json()));
        // Turkish typed without its own letters would be a mistake as well.
        assertThat(String.join(" ", texts(turkish.json()))).containsPattern("[çğıöşüÇĞİÖŞÜ]");

        assertThat(turkish.json().path("type")).isEqualTo(english.json().path("type"));
        assertThat(turkish.json().path("errors").propertyNames()).isEqualTo(english.json().path("errors").propertyNames());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"de", "ja-JP,ja;q=0.9", "*", "en-GB,en;q=0.8", "x-broken;;q="})
    void everythingElseIsEnglish(String acceptLanguage) throws Exception {
        for (Problem problem : List.of(Problem.VALIDATION, Problem.NO_SESSION, Problem.NO_MOVIE)) {
            JsonNode english = provoke(problem, "en").json();
            Response other = provoke(problem, acceptLanguage);
            assertThat(other.json()).isEqualTo(english);
            assertThat(other.header("Content-Language")).isEqualTo("en");
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7|tr", "TR|tr", "en;q=0.5,tr;q=0.9|tr", "en-US,en;q=0.9,tr;q=0.8|en"})
    void browserHeadersArePickedByPreference(String acceptLanguage, String expected) {
        Response response = anonymous.speaking(acceptLanguage).get("/movies/65a000000000000000000001").problem(404);
        assertThat(response.header("Content-Language")).isEqualTo(expected);
    }

    @Test
    void theLanguageIsChosenPerRequestNotPerSession() {
        ApiClient client = loggedIn("alice").client();
        String english = client.speaking("en").get("/admin/users").problem(403).json().path("detail").asString();
        String turkish = client.speaking("tr").get("/admin/users").problem(403).json().path("detail").asString();
        assertThat(turkish).isNotEqualTo(english);
        assertThat(client.speaking("en").get("/admin/users").json().path("detail").asString()).isEqualTo(english);
    }

    @Test
    void dataDoesNotDependOnTheLanguage() {
        createMovie("Film");
        for (String path : List.of("/movies", "/genres", "/languages", "/actors")) {
            assertThat(newClient().speaking("tr").get(path).expect(200).json())
                    .isEqualTo(newClient().speaking("en").get(path).expect(200).json());
        }
    }
}
