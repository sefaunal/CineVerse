package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AccountApiTest extends ApiTest {

    private static Map<String, Object> profile(String email) {
        return map("firstName", "New", "lastName", "Name", "email", email, "password", PASSWORD);
    }

    @Test
    void profileUpdateIsVisibleImmediately() {
        TestUser user = loggedIn("alice");

        JsonNode updated = user.client().put("/me", profile("new@example.com")).expect(200).json();

        assertThat(updated.path("id").asString()).isEqualTo(user.id());
        assertThat(updated.path("firstName").asString()).isEqualTo("New");
        assertThat(updated.path("lastName").asString()).isEqualTo("Name");
        assertThat(updated.path("email").asString()).isEqualTo("new@example.com");
        assertThat(user.client().get("/auth/me").json().path("user")).isEqualTo(updated);
    }

    @Test
    void profileUpdateNeedsTheCorrectPassword() {
        TestUser user = loggedIn("alice");
        user.client().put("/me", with(profile("new@example.com"), "password", "wrong-password"))
                .fieldErrors(400, "password");
        assertThat(user.client().get("/auth/me").json().path("user").path("email").asString()).isEqualTo(user.email());
    }

    @Test
    void profileUpdateCannotChangePrivilegedFields() {
        TestUser other = register("other");
        TestUser user = loggedIn("alice");

        Response response = user.client().put("/me", with(profile("new@example.com"), "id", other.id(),
                "username", "hacker", "role", "ADMIN", "status", "BANNED"));

        assertThat(response.status()).isIn(200, 400);
        JsonNode me = user.client().get("/auth/me").expect(200).json().path("user");
        assertThat(me.path("id").asString()).isEqualTo(user.id());
        assertThat(me.path("username").asString()).isEqualTo("alice");
        assertThat(me.path("role").asString()).isEqualTo("USER");
        other.client().login("other", PASSWORD).expect(200);
    }

    @Test
    void emailOfAnotherUserIsAConflict() {
        register("other");
        TestUser user = loggedIn("alice");
        user.client().put("/me", profile("OTHER@example.com")).fieldErrors(409, "email");
        user.client().put("/me", profile("ALICE@example.com")).expect(200);
    }

    @ParameterizedTest
    @CsvSource(value = {"firstName;''", "lastName;''", "email;broken"}, delimiter = ';')
    void profileUpdateIsValidated(String field, String value) {
        loggedIn("alice").client().put("/me", with(profile("new@example.com"), field, value)).fieldErrors(400, field);
    }

    @Test
    void passwordChangeReplacesTheOldPassword() {
        TestUser user = loggedIn("alice");

        user.client().put("/me/password", map("currentPassword", PASSWORD, "newPassword", "Another-Pass-1")).expect(204);

        newClient().login("alice", PASSWORD).problem(401);
        newClient().login("alice", "Another-Pass-1").expect(200);
    }

    @Test
    void passwordChangeEndsEveryOtherLogin() {
        TestUser user = loggedIn("alice");
        ApiClient otherSession = newClient();
        otherSession.login("alice", PASSWORD).expect(200);
        ApiClient rememberedSession = newClient();
        rememberedSession.login("alice", PASSWORD, true).expect(200);
        ApiClient rememberedOnly = newClient();
        rememberedOnly.login("alice", PASSWORD, true).expect(200);
        rememberedOnly.dropSessionCookies();
        ApiClient bystander = loggedIn("martin").client();

        user.client().put("/me/password", map("currentPassword", PASSWORD, "newPassword", "Another-Pass-1")).expect(204);

        otherSession.put("/me/password", map("currentPassword", PASSWORD, "newPassword", "Another-Pass-2")).problem(401);
        assertThat(otherSession.isLoggedIn()).as("other session").isFalse();
        assertThat(rememberedSession.isLoggedIn()).as("other session with remember-me").isFalse();
        assertThat(rememberedOnly.isLoggedIn()).as("remember-me cookie").isFalse();
        assertThat(user.client().isLoggedIn()).as("the session that made the change").isTrue();
        user.client().put("/me", with(profile("new@example.com"), "password", "Another-Pass-1")).expect(200);
        assertThat(user.client().isLoggedIn()).isTrue();
        assertThat(bystander.isLoggedIn()).as("another user").isTrue();
    }

    @Test
    void sessionsOpenedAfterAPasswordChangeWork() {
        TestUser user = loggedIn("alice");
        user.client().put("/me/password", map("currentPassword", PASSWORD, "newPassword", "Another-Pass-1")).expect(204);
        ApiClient fresh = newClient();
        fresh.login("alice", "Another-Pass-1", true).expect(200);
        assertThat(fresh.isLoggedIn()).isTrue();
        fresh.dropSessionCookies();
        assertThat(fresh.isLoggedIn()).as("new remember-me cookie").isTrue();
    }

    @Test
    void passwordChangeNeedsTheCurrentPassword() {
        TestUser user = loggedIn("alice");
        user.client().put("/me/password", map("currentPassword", "wrong-password", "newPassword", "Another-Pass-1"))
                .fieldErrors(400, "currentPassword");
        newClient().login("alice", PASSWORD).expect(200);
    }

    @Test
    void newPasswordFollowsThePasswordRule() {
        ApiClient client = loggedIn("alice").client();
        for (String invalid : List.of("1234567", "x".repeat(73), "é".repeat(37))) {
            client.put("/me/password", map("currentPassword", PASSWORD, "newPassword", invalid))
                    .fieldErrors(400, "newPassword");
        }
    }

    @Test
    void avatarIsServedAndTheOldFileIsDeleted() {
        ApiClient client = loggedIn("alice").client();

        String first = client.put("/me/avatar", Multipart.image(Images.png(TEAL))).expect(200)
                .json().path("avatarUrl").asString();
        anonymous.get(first).expect(200);
        assertThat(client.get("/auth/me").json().path("user").path("avatarUrl").asString()).isEqualTo(first);

        String second = client.put("/me/avatar", Multipart.image(Images.jpeg(TEAL))).expect(200)
                .json().path("avatarUrl").asString();
        assertThat(second).isNotEqualTo(first);
        assertThat(app.imageFiles()).containsExactly(app.imageFile(second));
        anonymous.get(first).expect(404);
    }

    @Test
    void brokenAvatarKeepsTheCurrentOne() {
        ApiClient client = loggedIn("alice").client();
        String url = client.put("/me/avatar", Multipart.image(Images.png(TEAL))).expect(200)
                .json().path("avatarUrl").asString();

        client.put("/me/avatar", Multipart.image("not an image".getBytes())).problem(415);

        assertThat(client.get("/auth/me").json().path("user").path("avatarUrl").asString()).isEqualTo(url);
        assertThat(app.imageFiles()).containsExactly(app.imageFile(url));
    }

    @Test
    void avatarImageIsRequired() {
        loggedIn("alice").client().put("/me/avatar",
                new Multipart().part("other", null, "text/plain", "x".getBytes())).problem(400);
    }

    @Test
    void deactivationClosesTheSessionAndTheAccount() {
        TestUser user = register("alice");
        user.client().login("alice", PASSWORD, true).expect(200);
        ApiClient secondDevice = newClient();
        secondDevice.login("alice", PASSWORD).expect(200);

        user.client().post("/me/deactivate", map("password", PASSWORD)).expect(204);

        assertThat(user.client().isLoggedIn()).isFalse();
        secondDevice.put("/me", profile("new@example.com")).problem(401);
        newClient().login("alice", PASSWORD).problem(401);
        assertThat(Response.strings(admin.get("/admin/users?q=alice").items(), "status")).containsExactly("DEACTIVATED");
    }

    @Test
    void deactivationNeedsThePassword() {
        TestUser user = loggedIn("alice");
        user.client().post("/me/deactivate", map("password", "wrong-password")).problem(400);
        assertThat(user.client().isLoggedIn()).isTrue();
    }

    @Test
    void theLastActiveAdminCannotDeactivate() {
        // A banned admin does not count as an active one.
        TestUser bannedAdmin = register("second");
        setRole(bannedAdmin, "ADMIN").expect(200);
        setStatus(bannedAdmin, "BANNED").expect(200);

        admin.post("/me/deactivate", map("password", TestApp.ADMIN_PASSWORD)).problem(409);
        assertThat(admin.isLoggedIn()).isTrue();

        setStatus(bannedAdmin, "ACTIVE").expect(200);
        admin.post("/me/deactivate", map("password", TestApp.ADMIN_PASSWORD)).expect(204);
        bannedAdmin.client().login("second", PASSWORD).expect(200);
        bannedAdmin.client().post("/me/deactivate", map("password", PASSWORD)).problem(409);
    }
}
