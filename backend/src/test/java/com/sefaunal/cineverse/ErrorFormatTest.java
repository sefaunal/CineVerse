package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorFormatTest extends ApiTest {

    @Test
    void problemsCarryTypeTitleStatusAndDetail() {
        for (Response response : List.of(
                anonymous.get("/movies/65a000000000000000000001").problem(404),
                anonymous.get("/movies?page=-1").problem(400),
                anonymous.get("/admin/users").problem(401),
                loggedIn("ayse").client().get("/admin/users").problem(403))) {
            assertThat(response.json().path("type").asString()).as(response.request()).isNotBlank();
        }
    }

    @Test
    void validationMessagesAreTurkishEvenForEnglishBrowsers() {
        Response response = anonymous.post("/auth/register", map("firstName", "", "lastName", "", "username", "",
                "email", "x", "password", "")).fieldErrors(400, "firstName", "lastName", "username", "email", "password");
        response.json().path("errors").properties().forEach(error ->
                assertThat(error.getValue().asString()).as(error.getKey())
                        .doesNotContainIgnoringCase("must")
                        .doesNotContainIgnoringCase("size")
                        .doesNotContainIgnoringCase("valid")
                        .doesNotContain("{", "}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "", "[]", "null", "\"text\""})
    void unreadableJsonIsABadRequest(String body) {
        anonymous.send("POST", "/auth/register", "application/json", body.getBytes(StandardCharsets.UTF_8),
                anonymous.csrfToken()).problem(400);
    }

    @Test
    void unknownPathsAreNotFound() {
        admin.get("/no-such-thing").problem(404);
    }

    @Test
    void wrongMethodKeepsTheProblemShape() {
        admin.delete("/genres").problem(405);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/movies/%s", "/movies/%s/similar", "/movies/%s/comments", "/actors/%s"})
    void unknownAndMalformedIdsAreNotFound(String path) {
        anonymous.get(path.formatted("65a000000000000000000001")).problem(404);
        anonymous.get(path.formatted("not-an-object-id")).problem(404);
    }
}
