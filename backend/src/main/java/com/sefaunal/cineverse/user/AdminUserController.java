package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.auth.CurrentUser;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
class AdminUserController {

    private final UserService users;

    AdminUserController(UserService users) {
        this.users = users;
    }

    record RoleChange(@NotNull(message = "{validation.role.required}") Role role) {
    }

    record StatusChange(@NotNull(message = "{validation.status.required}") AssignableStatus status) {
    }

    /** Only the owner can close an account; administrators cannot assign DEACTIVATED. */
    enum AssignableStatus {
        ACTIVE, BANNED
    }

    @GetMapping
    PageResponse<AdminUser> list(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) Role role,
                                 @RequestParam(required = false) UserStatus status,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        return users.search(q, role, status, new Paging(page, size)).map(AdminUser::of);
    }

    @PutMapping("/{id}/role")
    AdminUser changeRole(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                         @Valid @RequestBody RoleChange change) {
        return AdminUser.of(users.changeRole(me.id(), id, change.role()));
    }

    @PutMapping("/{id}/status")
    AdminUser changeStatus(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                           @Valid @RequestBody StatusChange change) {
        return AdminUser.of(users.changeStatus(me.id(), id, UserStatus.valueOf(change.status().name())));
    }
}
