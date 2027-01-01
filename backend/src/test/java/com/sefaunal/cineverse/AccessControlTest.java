package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Who may call what, and CSRF on every endpoint that changes something. */
class AccessControlTest extends ApiTest {

    private static final String ID = "65a000000000000000000001";

    private static Response call(ApiClient client, String method, String path, boolean multipart, String csrf) {
        String target = path.replace("{id}", ID);
        if (multipart) {
            // Built by hand so that the CSRF header stays under the test's control.
            byte[] body = ("--b\r\nContent-Disposition: form-data; name=\"data\"\r\nContent-Type: application/json\r\n\r\n"
                    + "{\"name\":\"X\",\"gender\":\"MALE\"}\r\n--b--\r\n").getBytes();
            return client.send(method, target, "multipart/form-data; boundary=b", body, csrf);
        }
        return client.sendJson(method, target, "POST".equals(method) || "PUT".equals(method) ? Map.of() : null, csrf);
    }

    @ParameterizedTest
    @CsvSource({
            "POST,/auth/register,false", "POST,/auth/login,false", "POST,/auth/logout,false",
            "PUT,/me,false", "PUT,/me/password,false", "PUT,/me/avatar,true", "POST,/me/deactivate,false",
            "POST,/movies/{id}/comments,false", "DELETE,/comments/{id},false",
            "POST,/admin/movies,true", "PUT,/admin/movies/{id},true", "DELETE,/admin/movies/{id},false",
            "POST,/admin/actors,true", "PUT,/admin/actors/{id},true", "DELETE,/admin/actors/{id},false",
            "POST,/admin/genres,false", "PUT,/admin/genres/{id},false", "DELETE,/admin/genres/{id},false",
            "POST,/admin/languages,false", "PUT,/admin/languages/{id},false", "DELETE,/admin/languages/{id},false",
            "PUT,/admin/users/{id}/role,false", "PUT,/admin/users/{id}/status,false"})
    void everyChangingEndpointNeedsACsrfToken(String method, String path, boolean multipart) {
        call(admin, method, path, multipart, null).problem(403);
        call(admin, method, path, multipart, "00000000-0000-0000-0000-000000000000").problem(403);
        assertThat(admin.isLoggedIn()).isTrue();
    }

    @Test
    void correctCredentialsWithoutCsrfTokenDoNotLogIn() {
        register("alice");
        ApiClient client = newClient();
        client.sendJson("POST", "/auth/login", map("username", "alice", "password", PASSWORD), null).problem(403);
        assertThat(client.isLoggedIn()).isFalse();
    }

    @Test
    void registrationWithoutCsrfTokenCreatesNothing() {
        newClient().sendJson("POST", "/auth/register", registration("alice"), null).problem(403);
        assertThat(storedDocumentsContaining("alice@example.com")).isEmpty();
    }

    @Test
    void csrfEndpointLeavesACookieScriptsCanRead() {
        Response response = anonymous.get("/auth/csrf").expect(204);
        assertThat(response.setCookie("XSRF-TOKEN").toLowerCase()).doesNotContain("httponly").contains("path=/");
    }

    @ParameterizedTest
    @CsvSource({
            "GET,/admin/users,false", "PUT,/admin/users/{id}/role,false", "PUT,/admin/users/{id}/status,false",
            "POST,/admin/movies,true", "PUT,/admin/movies/{id},true", "DELETE,/admin/movies/{id},false",
            "POST,/admin/actors,true", "PUT,/admin/actors/{id},true", "DELETE,/admin/actors/{id},false",
            "POST,/admin/genres,false", "PUT,/admin/genres/{id},false", "DELETE,/admin/genres/{id},false",
            "POST,/admin/languages,false", "PUT,/admin/languages/{id},false", "DELETE,/admin/languages/{id},false"})
    void adminEndpointsRejectEveryoneElse(String method, String path, boolean multipart) {
        call(anonymous, method, path, multipart, anonymous.csrfToken()).problem(401);
        ApiClient user = loggedIn("alice").client();
        call(user, method, path, multipart, user.csrfToken()).problem(403);
    }

    @ParameterizedTest
    @CsvSource({
            "PUT,/me,false", "PUT,/me/password,false", "PUT,/me/avatar,true", "POST,/me/deactivate,false",
            "POST,/movies/{id}/comments,false", "DELETE,/comments/{id},false"})
    void accountEndpointsNeedASession(String method, String path, boolean multipart) {
        call(anonymous, method, path, multipart, anonymous.csrfToken()).problem(401);
    }

    @Test
    void aNormalUserCannotCreateContent() {
        ApiClient user = loggedIn("alice").client();
        String genreId = genre("Drama");
        String languageId = language("English");

        user.post("/admin/genres", map("name", "Intrusion")).problem(403);
        user.post("/admin/movies", Multipart.data(movieData("Intrusion", genreId, languageId))
                .withImage(Images.png(TEAL))).problem(403);

        assertThat(Response.strings(anonymous.get("/genres").array(), "name")).containsExactly("Drama");
        assertThat(anonymous.get("/movies").items()).isEmpty();
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void theCatalogueIsPublic() {
        String id = createMovie("Film").path("id").asString();
        for (String path : List.of("/movies", "/movies/random", "/movies/" + id, "/movies/" + id + "/similar",
                "/movies/" + id + "/comments", "/actors", "/genres", "/languages")) {
            anonymous.get(path).expect(200);
        }
    }

    @Test
    void publicEndpointsAnswerHead() {
        JsonNode movie = createMovie("Film");
        String id = movie.path("id").asString();
        String actorId = actor("Ada");
        for (String path : List.of("/movies", "/movies?q=film&size=5", "/movies/random", "/movies/" + id,
                "/movies/" + id + "/similar", "/movies/" + id + "/comments", "/actors", "/actors/" + actorId,
                "/genres", "/languages", "/auth/me", movie.path("posterUrl").asString(), "/actuator/health")) {
            Response head = anonymous.head(path).expect(200);
            assertThat(head.body()).as(path).isEmpty();
            assertThat(head.header("Content-Type")).as(path).isEqualTo(anonymous.get(path).header("Content-Type"));
        }
        assertThat(anonymous.head("/movies/65a000000000000000000001").status()).isEqualTo(404);
        assertThat(anonymous.head("/admin/users").status()).isEqualTo(401);
    }

    @Test
    void healthIsTheOnlyActuatorEndpoint() {
        anonymous.get("/actuator/health").expect(200);
        for (String name : List.of("env", "beans", "info", "metrics", "mappings", "configprops", "heapdump",
                "threaddump", "loggers", "shutdown")) {
            assertThat(anonymous.get("/actuator/" + name).status()).as(name).isIn(401, 403, 404);
            assertThat(admin.get("/actuator/" + name).status()).as("%s as admin", name).isIn(403, 404);
        }
    }

    @Test
    void healthDoesNotExposeDetails() {
        assertThat(anonymous.get("/actuator/health").text()).doesNotContain("mongo", "diskSpace", "version");
    }

    @Test
    void corsStaysClosed() {
        assertThat(anonymous.get("/movies").headers().map().keySet())
                .noneMatch(h -> h.toLowerCase().startsWith("access-control-"));
    }
}
