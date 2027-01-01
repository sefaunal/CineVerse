package com.sefaunal.cineverse.support;

import org.assertj.core.api.Assertions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

public record Response(String request, int status, HttpHeaders headers, byte[] body) {

    private static final JsonMapper JSON = JsonMapper.shared();

    public String text() {
        return new String(body, StandardCharsets.UTF_8);
    }

    public JsonNode json() {
        return JSON.readTree(body);
    }

    public String header(String name) {
        return headers.firstValue(name).orElse("");
    }

    public List<String> setCookies() {
        return headers.allValues("Set-Cookie");
    }

    /** Raw Set-Cookie header that gives the named cookie a value (not one that clears it). */
    public String setCookie(String name) {
        return setCookies().stream()
                .filter(c -> c.startsWith(name + "=") && !c.startsWith(name + "=;"))
                .reduce((a, b) -> b)
                .orElseThrow(() -> new AssertionError(request + " did not set cookie " + name + ": " + setCookies()));
    }

    public Response expect(int expected) {
        assertThat(status).as("%s -> %s", request, describeBody()).isEqualTo(expected);
        return this;
    }

    /** Status plus the problem+json shape every error has to follow. */
    public Response problem(int expected) {
        expect(expected);
        assertThat(header("Content-Type")).as("%s content type", request).startsWith("application/problem+json");
        JsonNode json = json();
        assertThat(json.path("status").asInt()).as("%s problem.status", request).isEqualTo(expected);
        assertThat(json.path("title").asString()).as("%s problem.title", request).isNotBlank();
        assertThat(json.path("detail").asString()).as("%s problem.detail", request).isNotBlank();
        assertThat(text()).as("%s leaks internals", request)
                .doesNotContain("Exception", "com.sefaunal", "org.springframework", "java.lang", "\"trace\"", "E11000");
        return this;
    }

    /** A validation style problem that names the given fields. */
    public Response fieldErrors(int expected, String... fields) {
        problem(expected);
        for (String field : fields) {
            assertThat(json().path("errors").path(field).asString())
                    .as("%s errors.%s in %s", request, field, text()).isNotBlank();
        }
        return this;
    }

    /** Checks the page envelope and returns its items. */
    public List<JsonNode> items() {
        expect(200);
        JsonNode json = json();
        for (String field : List.of("page", "size", "totalItems", "totalPages")) {
            assertThat(json.path(field).isNumber()).as("%s page field %s", request, field).isTrue();
        }
        assertThat(json.path("items").isArray()).as("%s items", request).isTrue();
        return list(json.path("items"));
    }

    public List<JsonNode> array() {
        expect(200);
        JsonNode json = json();
        assertThat(json.isArray()).as("%s should be an array: %s", request, describeBody()).isTrue();
        return list(json);
    }

    public static List<JsonNode> list(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).toList();
    }

    public static List<String> strings(List<JsonNode> nodes, String field) {
        return nodes.stream().map(n -> n.path(field).asString()).toList();
    }

    void assertNoPasswordData() {
        String type = header("Content-Type");
        if (!type.contains("json")) {
            return;
        }
        Assertions.assertThat(text()).as("%s exposes a password hash", request)
                .doesNotContainPattern("\\$2[abxy]\\$\\d\\d");
        if (status < 400) {
            assertThat(text().toLowerCase()).as("%s exposes a password field", request).doesNotContain("password");
        }
    }

    private String describeBody() {
        String type = header("Content-Type");
        return type.startsWith("image/") ? type : text();
    }
}
