package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Behaviour that depends on the environment variables, each time in a separate application and database. */
class StartupTest {

    private static final String DATABASE = "CineVerseStartup";

    @BeforeEach
    void emptyDatabase() {
        TestApp.database(DATABASE).drop();
    }

    private static Map<String, String> environment() {
        return TestApp.environment(DATABASE, TestApp.newDataDir());
    }

    @Test
    void refusesToStartWithoutARememberMeKey() {
        Map<String, String> env = environment();
        env.remove("CINEVERSE_REMEMBER_ME_KEY");
        assertThatThrownBy(() -> TestApp.start(env).close())
                .hasStackTraceContaining("CINEVERSE_REMEMBER_ME_KEY")
                .hasStackTraceContaining("32");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 31})
    void refusesToStartWithAShortRememberMeKey(int length) {
        Map<String, String> env = environment();
        env.put("CINEVERSE_REMEMBER_ME_KEY", "k".repeat(length));
        assertThatThrownBy(() -> TestApp.start(env).close())
                .hasStackTraceContaining("CINEVERSE_REMEMBER_ME_KEY")
                .hasStackTraceContaining("32");
    }

    @Test
    void bootstrapAdminIsCreatedOnlyWhileThereIsNoAdmin() {
        Map<String, String> env = environment();
        env.put("CINEVERSE_REMEMBER_ME_KEY", "k".repeat(32));
        try (TestApp app = TestApp.start(env)) {
            new ApiClient(app).login(TestApp.ADMIN_USERNAME, TestApp.ADMIN_PASSWORD).expect(200);
        }
        env.put("CINEVERSE_ADMIN_USERNAME", "intruder");
        env.put("CINEVERSE_ADMIN_EMAIL", "intruder@example.com");
        try (TestApp app = TestApp.start(env)) {
            new ApiClient(app).login("intruder", TestApp.ADMIN_PASSWORD).problem(401);
            ApiClient admin = new ApiClient(app);
            admin.login(TestApp.ADMIN_USERNAME, TestApp.ADMIN_PASSWORD).expect(200);
            assertThat(admin.get("/admin/users").items()).hasSize(1);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"CINEVERSE_ADMIN_USERNAME", "CINEVERSE_ADMIN_EMAIL", "CINEVERSE_ADMIN_PASSWORD"})
    void incompleteBootstrapSettingsCreateNobody(String blank) {
        Map<String, String> env = environment();
        env.put(blank, "");
        try (TestApp app = TestApp.start(env)) {
            new ApiClient(app).login(TestApp.ADMIN_USERNAME, TestApp.ADMIN_PASSWORD).problem(401);
            assertThat(TestApp.documentsContaining(TestApp.database(DATABASE), "$2")).as("stored password hashes").isEmpty();
        }
    }

    @Test
    void cookiesAreSecureBehindHttps() {
        Map<String, String> env = environment();
        env.put("CINEVERSE_COOKIE_SECURE", "true");
        try (TestApp app = TestApp.start(env)) {
            ApiClient client = new ApiClient(app);
            String csrfCookie = client.get("/auth/csrf").expect(204).setCookie("XSRF-TOKEN");
            assertThat(csrfCookie).containsIgnoringCase("; secure");

            // This test talks plain http, where a browser would withhold the cookie: hand it over explicitly.
            String token = csrfCookie.substring("XSRF-TOKEN=".length(), csrfCookie.indexOf(';'));
            ApiClient http = new ApiClient(app);
            http.plantCookie("XSRF-TOKEN", token);
            assertThat(http.sendJson("POST", "/auth/login", Map.of("username", TestApp.ADMIN_USERNAME,
                    "password", TestApp.ADMIN_PASSWORD, "rememberMe", true), token).expect(200).setCookies())
                    .filteredOn(c -> !c.matches("^[^=]+=;.*"))
                    .hasSizeGreaterThanOrEqualTo(2)
                    .allSatisfy(c -> assertThat(c).containsIgnoringCase("; secure"));
        }
    }
}
