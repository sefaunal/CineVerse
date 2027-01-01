package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

/** At most 20 new accounts per client address in 15 minutes. */
class RegistrationLimitTest extends ApiTest {

    private static void assertLimited(Response response) {
        response.problem(429);
        assertThat(response.header("Retry-After")).matches("\\d+");
        assertThat(Integer.parseInt(response.header("Retry-After"))).isBetween(1, 15 * 60);
    }

    @Test
    void theTwentyFirstAccountFromOneAddressIsRefused() {
        String ip = ApiClient.nextIp();
        ApiClient client = new ApiClient(app, ip);
        register("existing");
        for (int i = 0; i < 20; i++) {
            // Refused registrations do not count.
            client.post("/auth/register", registration("existing")).problem(409);
            client.post("/auth/register", with(registration("bad" + i), "email", "broken")).problem(400);
            client.post("/auth/register", registration("new" + i)).expect(201);
        }

        assertLimited(client.post("/auth/register", registration("new20")));
        assertLimited(new ApiClient(app, ip).post("/auth/register", registration("new21")));
        assertThat(storedDocumentsContaining("new20@example.com")).isEmpty();
        newClient().post("/auth/register", registration("elsewhere")).expect(201);
        client.login("new0", PASSWORD).expect(200);
    }

    @Test
    void parallelRegistrationsDoNotSlipThrough() throws Exception {
        String ip = ApiClient.nextIp();
        List<Callable<Response>> calls = range(30).stream().map(i -> {
            ApiClient client = new ApiClient(app, ip);
            client.csrfToken();
            return (Callable<Response>) () -> retryWhileBusy(() -> client.post("/auth/register", registration("swarm" + i)));
        }).toList();

        List<Response> responses = concurrently(calls);

        assertThat(responses).extracting(Response::status).containsOnly(201, 429);
        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(20);
        assertThat(admin.get("/admin/users?q=swarm").items()).hasSize(20);
    }
}
