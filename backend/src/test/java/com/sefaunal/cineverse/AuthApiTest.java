package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.TestApp;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

class AuthApiTest extends ApiTest {

    /** Name of the session cookie, taken from a real login so the test does not assume one. */
    private static String sessionCookieName(Response login) {
        return login.setCookies().stream()
                .filter(c -> !c.startsWith("XSRF-TOKEN") && !c.matches("^[^=]+=;.*"))
                .filter(c -> !c.toLowerCase().contains("max-age") && !c.toLowerCase().contains("expires"))
                .map(c -> c.substring(0, c.indexOf('=')))
                .findFirst()
                .orElseThrow(() -> new AssertionError("login set no session cookie: " + login.setCookies()));
    }

    private static String persistentCookie(Response login) {
        return login.setCookies().stream()
                .filter(c -> c.toLowerCase().contains("max-age=604800"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no 7 day cookie: " + login.setCookies()));
    }

    // --- register -----------------------------------------------------------------------------

    @Test
    void registerReturnsTheUserWithoutLoggingIn() {
        Instant before = Instant.now().minusSeconds(5);

        JsonNode me = anonymous.post("/auth/register", registration("alice")).expect(201).json();

        assertThat(me.path("id").asString()).isNotBlank();
        assertThat(me.path("firstName").asString()).isEqualTo("Alice");
        assertThat(me.path("lastName").asString()).isEqualTo("Smith");
        assertThat(me.path("username").asString()).isEqualTo("alice");
        assertThat(me.path("email").asString()).isEqualTo("alice@example.com");
        assertThat(me.path("role").asString()).isEqualTo("USER");
        assertThat(me.has("avatarUrl")).isTrue();
        assertThat(me.path("avatarUrl").isNull()).isTrue();
        assertThat(Instant.parse(me.path("createdAt").asString())).isBetween(before, Instant.now().plusSeconds(5));
        assertThat(me.propertyNames()).containsExactlyInAnyOrder(
                "id", "firstName", "lastName", "username", "email", "role", "avatarUrl", "createdAt");
        assertThat(anonymous.isLoggedIn()).isFalse();
    }

    @Test
    void passwordIsStoredOnlyAsBcryptHash() {
        register("alice");

        List<Document> stored = storedDocumentsContaining("alice@example.com");

        assertThat(stored).hasSize(1);
        assertThat(stored.getFirst().toJson()).doesNotContain(PASSWORD).containsPattern("\\$2[aby]\\$\\d\\d\\$");
    }

    @ParameterizedTest
    @CsvSource({
            "firstName,0", "firstName,76", "lastName,0", "lastName,76",
            "username,1", "username,76", "password,7", "password,73"})
    void registerRejectsTextOutsideTheLengthLimits(String field, int length) {
        anonymous.post("/auth/register", with(registration("alice"), field, "a".repeat(length)))
                .fieldErrors(400, field);
        assertThat(storedDocumentsContaining("alice@example.com")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "firstName,1", "firstName,75", "lastName,1", "lastName,75",
            "username,2", "username,75", "password,8", "password,72"})
    void registerAcceptsTextAtTheLengthLimits(String field, int length) {
        Map<String, Object> request = with(registration("alice"), field, "a".repeat(length));
        anonymous.post("/auth/register", request).expect(201);
        anonymous.login((String) request.get("username"), (String) request.get("password")).expect(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"firstName", "lastName", "username", "email", "password"})
    void registerRequiresEveryField(String field) {
        Map<String, Object> request = registration("alice");
        request.remove(field);
        anonymous.post("/auth/register", request).fieldErrors(400, field);
    }

    @ParameterizedTest
    @ValueSource(strings = {"has space", "josé", "a/b", "a<b>", "a$b", "a@b"})
    void registerRejectsUsernamesOutsideTheAllowedCharacters(String username) {
        anonymous.post("/auth/register", with(registration("alice"), "username", username)).fieldErrors(400, "username");
    }

    @Test
    void registerAcceptsEveryAllowedUsernameCharacterClass() {
        anonymous.post("/auth/register", with(registration("alice"), "username", "Az09._-")).expect(201);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-at-sign", "@example.com", "a@", "a b@example.com"})
    void registerRejectsInvalidEmail(String email) {
        anonymous.post("/auth/register", with(registration("alice"), "email", email)).fieldErrors(400, "email");
    }

    @Test
    void emailIsLimitedTo75Characters() {
        String domain = "@" + "d".repeat(30) + ".example.com";
        String tooLong = "a".repeat(76 - domain.length()) + domain;
        anonymous.post("/auth/register", with(registration("alice"), "email", tooLong)).fieldErrors(400, "email");
        anonymous.post("/auth/register", with(registration("alice"), "email", tooLong.substring(1))).expect(201);
    }

    @Test
    void passwordLimitCountsBytesNotCharacters() {
        // "é" is two bytes; bcrypt would silently ignore everything after byte 72.
        anonymous.post("/auth/register", with(registration("alice"), "password", "é".repeat(37)))
                .fieldErrors(400, "password");
        anonymous.post("/auth/register", with(registration("alice"), "password", "é".repeat(36))).expect(201);
        anonymous.login("alice", "é".repeat(36)).expect(200);
    }

    @Test
    void usernameIsUniqueIgnoringCase() {
        register("alice");
        Response response = anonymous.post("/auth/register",
                with(registration("other"), "username", "AlIcE")).fieldErrors(409, "username");
        assertThat(response.json().path("errors").has("email")).isFalse();
    }

    @Test
    void emailIsUniqueIgnoringCase() {
        register("alice");
        Response response = anonymous.post("/auth/register",
                with(registration("other"), "email", "ALICE@Example.com")).fieldErrors(409, "email");
        assertThat(response.json().path("errors").has("username")).isFalse();
    }

    @Test
    void concurrentRegistrationsOfOneUsernameCreateExactlyOneUser() throws Exception {
        assertExactlyOneWins(range(8).stream().map(i -> with(registration("race" + i),
                "username", i % 2 == 0 ? "racer" : "RACER")).toList(), "username");
        assertThat(admin.get("/admin/users?q=racer").items()).hasSize(1);
    }

    @Test
    void concurrentRegistrationsOfOneEmailCreateExactlyOneUser() throws Exception {
        assertExactlyOneWins(range(8).stream().map(i -> with(registration("race" + i),
                "email", i % 2 == 0 ? "racer@example.com" : "Racer@Example.com")).toList(), "email");
        assertThat(admin.get("/admin/users?q=race").items()).hasSize(1);
    }

    private void assertExactlyOneWins(List<Map<String, Object>> requests, String conflictingField) throws Exception {
        List<Callable<Response>> calls = requests.stream().map(request -> {
            ApiClient client = newClient();
            client.csrfToken();
            return (Callable<Response>) () -> client.post("/auth/register", request);
        }).toList();

        List<Response> responses = concurrently(calls);

        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() != 201).hasSize(requests.size() - 1)
                .allSatisfy(r -> r.fieldErrors(409, conflictingField));
    }

    @Test
    void registerIgnoresPrivilegedFieldsAndCannotOverwriteAnExistingUser() {
        TestUser victim = register("victim");
        Map<String, Object> request = with(registration("mallory"),
                "id", victim.id(), "_id", victim.id(), "ID", victim.id(), "role", "ADMIN", "status", "BANNED",
                "avatarUrl", "/media/images/x.png", "createdAt", "2001-01-01T00:00:00Z");

        Response response = anonymous.post("/auth/register", request);

        assertThat(response.status()).isIn(201, 400);
        if (response.status() == 201) {
            JsonNode me = response.json();
            assertThat(me.path("id").asString()).isNotEqualTo(victim.id());
            assertThat(me.path("role").asString()).isEqualTo("USER");
            assertThat(me.path("avatarUrl").isNull()).isTrue();
            assertThat(me.path("createdAt").asString()).doesNotStartWith("2001");
            // BANNED was not applied either, and there is no admin access.
            anonymous.login("mallory", PASSWORD).expect(200);
            anonymous.get("/admin/users").problem(403);
        }
        JsonNode stillVictim = victim.client().login("victim", PASSWORD).expect(200).json();
        assertThat(stillVictim.path("id").asString()).isEqualTo(victim.id());
        assertThat(stillVictim.path("email").asString()).isEqualTo("victim@example.com");
    }

    // --- login --------------------------------------------------------------------------------

    @Test
    void loginReturnsTheUserAndOpensASession() {
        TestUser user = register("alice");

        JsonNode me = user.client().login("alice", PASSWORD).expect(200).json();

        assertThat(me.path("id").asString()).isEqualTo(user.id());
        assertThat(me.path("role").asString()).isEqualTo("USER");
        JsonNode current = user.client().get("/auth/me").expect(200).json().path("user");
        assertThat(current).isEqualTo(me);
    }

    @Test
    void meIsNullForAnonymousVisitors() {
        JsonNode body = anonymous.get("/auth/me").expect(200).json();
        assertThat(body.has("user")).isTrue();
        assertThat(body.path("user").isNull()).isTrue();
    }

    @Test
    void everyFailedLoginLooksTheSame() {
        register("alice");
        setStatus(register("banned"), "BANNED").expect(200);
        TestUser closed = loggedIn("closed");
        closed.client().post("/me/deactivate", map("password", PASSWORD)).expect(204);

        Response unknown = newClient().login("nobody", PASSWORD).problem(401);
        Response wrong = newClient().login("alice", PASSWORD + "x").problem(401);
        Response banned = newClient().login("banned", PASSWORD).problem(401);
        Response deactivated = newClient().login("closed", PASSWORD).problem(401);

        assertThat(List.of(wrong, banned, deactivated)).allSatisfy(response -> {
            assertThat(response.json()).isEqualTo(unknown.json());
            assertThat(response.headers().map().keySet()).isEqualTo(unknown.headers().map().keySet());
        });
    }

    @Test
    void failedLoginDoesNotOpenASession() {
        TestUser user = register("alice");
        user.client().login("alice", "wrong-password").problem(401);
        assertThat(user.client().isLoggedIn()).isFalse();
    }

    @Test
    void loginWithAnOverlongPasswordIsAnOrdinaryFailure() {
        register("alice");
        assertThat(anonymous.login("alice", "x".repeat(5000)).status()).isIn(400, 401);
    }

    @Test
    void loginTreatsOperatorObjectsAsInvalidInput() {
        Response response = anonymous.post("/auth/login",
                map("username", map("$ne", ""), "password", map("$ne", "")));
        response.problem(400);
        assertThat(anonymous.isLoggedIn()).isFalse();
    }

    @Test
    void sessionCookieIsHttpOnlyAndSameSiteLax() {
        register("alice");
        Response login = anonymous.login("alice", PASSWORD).expect(200);
        assertThat(login.setCookie(sessionCookieName(login)).toLowerCase())
                .contains("httponly").contains("samesite=lax").doesNotContain("secure");
    }

    @Test
    void loginIssuesAFreshSessionId() {
        register("alice");
        Response first = anonymous.login("alice", PASSWORD).expect(200);
        String cookie = sessionCookieName(first);
        String firstId = anonymous.cookie(cookie).orElseThrow().getValue();

        anonymous.login("alice", PASSWORD).expect(200);
        assertThat(anonymous.cookie(cookie).orElseThrow().getValue()).isNotEqualTo(firstId);

        // The id known before the login must not have become an authenticated one.
        ApiClient attacker = newClient();
        attacker.plantCookie(cookie, firstId);
        assertThat(attacker.isLoggedIn()).isFalse();
    }

    @Test
    void loginDoesNotAdoptASessionIdPlantedByAnAttacker() {
        register("alice");
        Response probe = newClient().login("alice", PASSWORD).expect(200);
        String cookie = sessionCookieName(probe);
        ApiClient victim = newClient();
        victim.plantCookie(cookie, "0123456789ABCDEF0123456789ABCDEF");
        victim.login("alice", PASSWORD).expect(200);

        ApiClient attacker = newClient();
        attacker.plantCookie(cookie, "0123456789ABCDEF0123456789ABCDEF");
        assertThat(attacker.isLoggedIn()).isFalse();
    }

    // --- remember me --------------------------------------------------------------------------

    @Test
    void rememberMeSurvivesClosingTheBrowser() {
        TestUser user = register("alice");
        Response login = user.client().login("alice", PASSWORD, true).expect(200);
        assertThat(persistentCookie(login).toLowerCase()).contains("httponly");

        user.client().dropSessionCookies();

        assertThat(user.client().get("/auth/me").expect(200).json().path("user").path("id").asString())
                .isEqualTo(user.id());
    }

    @Test
    void withoutRememberMeClosingTheBrowserEndsTheLogin() {
        TestUser user = loggedIn("alice");
        assertThat(user.client().isLoggedIn()).isTrue();
        user.client().dropSessionCookies();
        assertThat(user.client().isLoggedIn()).isFalse();
    }

    @Test
    void tamperedRememberMeCookieIsRejected() {
        register("alice");
        String cookie = persistentCookie(anonymous.login("alice", PASSWORD, true).expect(200));
        String name = cookie.substring(0, cookie.indexOf('='));
        String value = cookie.substring(name.length() + 1, cookie.indexOf(';'));
        ApiClient forged = newClient();
        int middle = value.length() / 2;
        forged.plantCookie(name, value.substring(0, middle)
                + (value.charAt(middle) == 'A' ? 'B' : 'A') + value.substring(middle + 1));
        assertThat(forged.isLoggedIn()).isFalse();
    }

    @Test
    void banEndsRememberMe() {
        TestUser user = register("alice");
        user.client().login("alice", PASSWORD, true).expect(200);
        setStatus(user, "BANNED").expect(200);
        user.client().dropSessionCookies();

        user.client().put("/me/password", map("currentPassword", PASSWORD, "newPassword", "Another-Pass-1"))
                .problem(401);
        assertThat(user.client().isLoggedIn()).isFalse();
    }

    // --- logout -------------------------------------------------------------------------------

    @Test
    void logoutEndsSessionAndRememberMe() {
        TestUser user = register("alice");
        user.client().login("alice", PASSWORD, true).expect(200);

        user.client().post("/auth/logout").expect(204);

        assertThat(user.client().isLoggedIn()).isFalse();
    }

    @Test
    void logoutInvalidatesTheSessionOnTheServer() {
        register("alice");
        Response login = anonymous.login("alice", PASSWORD).expect(200);
        String cookie = sessionCookieName(login);
        String id = anonymous.cookie(cookie).orElseThrow().getValue();
        anonymous.post("/auth/logout").expect(204);

        ApiClient thief = newClient();
        thief.plantCookie(cookie, id);
        assertThat(thief.isLoggedIn()).isFalse();
    }

    @Test
    void logoutIsAllowedForAnonymousVisitors() {
        anonymous.post("/auth/logout").expect(204);
    }

    // --- changes to a user with an open session -----------------------------------------------

    @Test
    void banEndsAnOpenSessionOnTheNextRequest() {
        TestUser user = loggedIn("alice");
        String movieId = createMovie("Film").path("id").asString();
        user.client().post("/movies/" + movieId + "/comments", map("text", "before")).expect(201);

        setStatus(user, "BANNED").expect(200);

        user.client().post("/movies/" + movieId + "/comments", map("text", "after")).problem(401);
        assertThat(user.client().isLoggedIn()).isFalse();
        // The session was dropped, not merely suspended.
        setStatus(user, "ACTIVE").expect(200);
        assertThat(user.client().isLoggedIn()).isFalse();
        user.client().login("alice", PASSWORD).expect(200);
    }

    @Test
    void roleChangesApplyToAnOpenSession() {
        TestUser user = loggedIn("alice");
        user.client().get("/admin/users").problem(403);

        setRole(user, "ADMIN").expect(200);
        user.client().get("/admin/users").expect(200);
        assertThat(user.client().get("/auth/me").json().path("user").path("role").asString()).isEqualTo("ADMIN");

        setRole(user, "USER").expect(200);
        user.client().get("/admin/users").problem(403);
    }

    @Test
    void bootstrapAdminIsAnAdmin() {
        JsonNode me = admin.get("/auth/me").expect(200).json().path("user");
        assertThat(me.path("username").asString()).isEqualTo(TestApp.ADMIN_USERNAME);
        assertThat(me.path("email").asString()).isEqualTo(TestApp.ADMIN_EMAIL);
        assertThat(me.path("role").asString()).isEqualTo("ADMIN");
    }
}
