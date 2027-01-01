package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

/** Ten wrong passwords in 15 minutes, counted per user name and client address. Every test uses fresh addresses. */
class PasswordAttemptLimitTest extends ApiTest {

    private static final String WRONG = "wrong-password";

    private static void fail(String ip, String username, int times) {
        ApiClient client = new ApiClient(app, ip);
        for (int i = 0; i < times; i++) {
            client.login(username, WRONG).problem(401);
        }
    }

    private static JsonNode assertLimited(Response response) {
        response.problem(429);
        assertThat(response.header("Retry-After")).as("Retry-After in seconds").matches("\\d+");
        assertThat(Integer.parseInt(response.header("Retry-After"))).isBetween(1, 15 * 60);
        return response.json();
    }

    @Test
    void theEleventhAttemptIsRefusedEvenWithTheRightPassword() {
        register("ayse");
        String ip = ApiClient.nextIp();
        fail(ip, "ayse", 10);

        assertLimited(new ApiClient(app, ip).login("ayse", WRONG));
        ApiClient client = new ApiClient(app, ip);
        assertLimited(client.login("ayse", PASSWORD));
        assertThat(client.isLoggedIn()).isFalse();
    }

    @Test
    void theOwnerCanStillLogInFromAnotherAddress() {
        register("ayse");
        String attacker = ApiClient.nextIp();
        fail(attacker, "ayse", 10);
        assertLimited(new ApiClient(app, attacker).login("ayse", WRONG));

        new ApiClient(app, ApiClient.nextIp()).login("ayse", PASSWORD).expect(200);
        assertLimited(new ApiClient(app, attacker).login("ayse", PASSWORD));
    }

    @Test
    void otherUsersBehindTheSameAddressAreNotAffected() {
        register("ayse");
        register("mehmet");
        String ip = ApiClient.nextIp();
        fail(ip, "ayse", 10);
        new ApiClient(app, ip).login("mehmet", PASSWORD).expect(200);
    }

    @Test
    void unknownAndBannedAccountsAreCountedTheSameWay() {
        register("ayse");
        setStatus(register("banned"), "BANNED").expect(200);
        List<JsonNode> answers = new ArrayList<>();
        for (String username : List.of("ayse", "nobody", "banned")) {
            String ip = ApiClient.nextIp();
            fail(ip, username, 10);
            answers.add(assertLimited(new ApiClient(app, ip).login(username, PASSWORD)));
        }
        assertThat(answers).extracting(a -> a.path("title").asString()).containsOnly(answers.getFirst().path("title").asString());
        assertThat(answers).extracting(a -> a.propertyNames().toString())
                .containsOnly(answers.getFirst().propertyNames().toString());
    }

    @Test
    void aSuccessfulLoginResetsTheCounter() {
        register("ayse");
        String ip = ApiClient.nextIp();
        for (int round = 0; round < 2; round++) {
            fail(ip, "ayse", 9);
            new ApiClient(app, ip).login("ayse", PASSWORD).expect(200);
        }
        fail(ip, "ayse", 10);
        assertLimited(new ApiClient(app, ip).login("ayse", PASSWORD));
    }

    @Test
    void spellingTheNameDifferentlyGivesNoExtraAttempts() {
        register("ayse");
        boolean caseIgnoredAtLogin = newClient().login("AYSE", PASSWORD).status() == 200;
        String ip = ApiClient.nextIp();
        fail(ip, "ayse", 10);
        // Either the other spelling is not a way into the account at all, or it shares the counter.
        assertThat(new ApiClient(app, ip).login("AYSE", PASSWORD).status()).isEqualTo(caseIgnoredAtLogin ? 429 : 401);
    }

    @Test
    void parallelGuessesDoNotSlipThrough() throws Exception {
        register("ayse");
        String ip = ApiClient.nextIp();
        List<Callable<Response>> guesses = range(30).stream().map(i -> {
            ApiClient client = new ApiClient(app, ip);
            client.csrfToken();
            return (Callable<Response>) () -> client.login("ayse", WRONG);
        }).toList();

        List<Response> responses = concurrently(guesses);

        assertThat(responses).extracting(Response::status).containsOnly(401, 429);
        assertThat(responses).filteredOn(r -> r.status() == 401).hasSizeLessThanOrEqualTo(10);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/me", "/me/password", "/me/deactivate"})
    void passwordChecksOfTheAccountAreLimited(String path) {
        TestUser user = loggedIn("ayse");
        for (int i = 0; i < 10; i++) {
            check(user.client(), path, WRONG).problem(400);
        }
        assertLimited(check(user.client(), path, WRONG));
        assertLimited(check(user.client(), path, PASSWORD));
        // Nothing was changed and the session itself goes on.
        assertThat(user.client().isLoggedIn()).isTrue();
        newClient().login("ayse", PASSWORD).expect(200);
    }

    @Test
    void accountChecksAreCountedPerUserAcrossEndpointsAndAddresses() {
        TestUser user = loggedIn("ayse");
        ApiClient elsewhere = newClient();
        elsewhere.login("ayse", PASSWORD).expect(200);
        ApiClient other = loggedIn("mehmet").client();
        for (int i = 0; i < 10; i++) {
            check(i % 2 == 0 ? user.client() : elsewhere, List.of("/me", "/me/password", "/me/deactivate").get(i % 3), WRONG)
                    .problem(400);
        }
        assertLimited(check(user.client(), "/me/password", WRONG));
        assertLimited(check(elsewhere, "/me", WRONG));
        check(other, "/me", WRONG).problem(400);
    }

    private static Response check(ApiClient client, String path, String password) {
        return switch (path) {
            case "/me" -> client.put(path, map("firstName", "Yeni", "lastName", "Ad", "email", "new@example.com",
                    "password", password));
            case "/me/password" -> client.put(path, map("currentPassword", password, "newPassword", "Another-Pass-1"));
            default -> client.post(path, map("password", password));
        };
    }
}
