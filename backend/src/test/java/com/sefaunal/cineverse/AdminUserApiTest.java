package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Response;
import com.sefaunal.cineverse.support.TestApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AdminUserApiTest extends ApiTest {

    private List<String> usernames(String query) {
        return Response.strings(admin.get("/admin/users?" + query).items(), "username");
    }

    private String adminId() {
        return admin.get("/auth/me").json().path("user").path("id").asString();
    }

    @Test
    void listShowsStatusAndNoPassword() {
        TestUser user = register("alice");
        JsonNode listed = admin.get("/admin/users?q=alice").items().getFirst();
        assertThat(listed.propertyNames()).containsExactlyInAnyOrder("id", "firstName", "lastName", "username",
                "email", "role", "avatarUrl", "createdAt", "status");
        assertThat(listed.path("id").asString()).isEqualTo(user.id());
        assertThat(listed.path("status").asString()).isEqualTo("ACTIVE");
        assertThat(listed.path("role").asString()).isEqualTo("USER");
    }

    @Test
    void searchIsPartialAndIgnoresCase() {
        register("alice");
        register("martin");
        assertThat(usernames("q=MART")).containsExactly("martin");
        assertThat(usernames("")).containsExactlyInAnyOrder(TestApp.ADMIN_USERNAME, "alice", "martin");
    }

    @Test
    void roleAndStatusFiltersCombine() {
        TestUser secondAdmin = register("manager");
        setRole(secondAdmin, "ADMIN").expect(200);
        setStatus(register("blocked"), "BANNED").expect(200);
        TestUser closed = loggedIn("retired");
        closed.client().post("/me/deactivate", map("password", PASSWORD)).expect(204);
        register("normal");

        assertThat(usernames("role=ADMIN")).containsExactlyInAnyOrder(TestApp.ADMIN_USERNAME, "manager");
        assertThat(usernames("role=USER")).containsExactlyInAnyOrder("blocked", "retired", "normal");
        assertThat(usernames("status=BANNED")).containsExactly("blocked");
        assertThat(usernames("status=DEACTIVATED")).containsExactly("retired");
        assertThat(usernames("role=USER&status=ACTIVE")).containsExactly("normal");
        assertThat(usernames("role=ADMIN&status=ACTIVE&q=mana")).containsExactly("manager");
        assertThat(usernames("role=ADMIN&status=BANNED")).isEmpty();
    }

    @Test
    void usersArePaged() {
        List.of("a1", "a2", "a3").forEach(ApiTest::register);
        Response first = admin.get("/admin/users?size=2");
        assertThat(first.items()).hasSize(2);
        assertThat(first.json().path("totalItems").asInt()).isEqualTo(4);
        assertThat(first.json().path("totalPages").asInt()).isEqualTo(2);
        assertThat(Response.strings(admin.get("/admin/users?size=2&page=1").items(), "id"))
                .hasSize(2).doesNotContainAnyElementsOf(Response.strings(first.items(), "id"));
    }

    @Test
    void unknownFilterValuesAreBadRequests() {
        admin.get("/admin/users?role=ROOT").problem(400);
        admin.get("/admin/users?status=GONE").problem(400);
    }

    @Test
    void roleAndStatusChangesReturnTheUser() {
        TestUser user = register("alice");
        JsonNode promoted = setRole(user, "ADMIN").expect(200).json();
        assertThat(promoted.path("id").asString()).isEqualTo(user.id());
        assertThat(promoted.path("role").asString()).isEqualTo("ADMIN");
        assertThat(promoted.path("status").asString()).isEqualTo("ACTIVE");

        JsonNode banned = setStatus(user, "BANNED").expect(200).json();
        assertThat(banned.path("status").asString()).isEqualTo("BANNED");
        assertThat(banned.path("role").asString()).as("a ban does not touch the role").isEqualTo("ADMIN");
        assertThat(setStatus(user, "ACTIVE").expect(200).json().path("status").asString()).isEqualTo("ACTIVE");
    }

    @Test
    void adminsCannotChangeTheirOwnRoleOrStatus() {
        // With a second admin around, so the "last admin" rule cannot be the reason.
        setRole(register("second"), "ADMIN").expect(200);
        String id = adminId();
        for (String role : List.of("USER", "ADMIN")) {
            admin.put("/admin/users/" + id + "/role", map("role", role)).problem(409);
        }
        for (String status : List.of("BANNED", "ACTIVE")) {
            admin.put("/admin/users/" + id + "/status", map("status", status)).problem(409);
        }
        JsonNode me = admin.get("/admin/users?q=" + TestApp.ADMIN_USERNAME).items().getFirst();
        assertThat(me.path("role").asString()).isEqualTo("ADMIN");
        assertThat(me.path("status").asString()).isEqualTo("ACTIVE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROOT", "", "BANNED", "admin "})
    void invalidRolesAreRejected(String role) {
        TestUser user = register("alice");
        setRole(user, role).problem(400);
        assertThat(usernames("role=USER&status=ACTIVE")).containsExactly("alice");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEACTIVATED", "GONE", ""})
    void invalidStatusesAreRejected(String status) {
        TestUser user = register("alice");
        setStatus(user, status).problem(400);
        assertThat(usernames("status=ACTIVE&q=alice")).containsExactly("alice");
    }

    @Test
    void missingValuesAreRejected() {
        TestUser user = register("alice");
        admin.put("/admin/users/" + user.id() + "/role", map()).problem(400);
        admin.put("/admin/users/" + user.id() + "/status", map()).problem(400);
    }

    @Test
    void unknownUsersAreNotFound() {
        admin.put("/admin/users/65a000000000000000000001/role", map("role", "ADMIN")).problem(404);
        admin.put("/admin/users/65a000000000000000000001/status", map("status", "BANNED")).problem(404);
    }
}
