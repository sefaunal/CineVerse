package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.auth.CurrentUser;
import com.sefaunal.cineverse.auth.SessionTerminator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/me")
class AccountController {

    private final UserService users;
    private final SessionTerminator sessions;

    AccountController(UserService users, SessionTerminator sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    record PasswordChange(@NotNull(message = "Mevcut parola zorunlu.") String currentPassword,
                          @PasswordLength String newPassword) {
    }

    record PasswordConfirmation(@NotNull(message = "Parola zorunlu.") String password) {
    }

    @PutMapping
    UserMe updateProfile(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody ProfileRequest request) {
        return UserMe.of(users.updateProfile(me.id(), request));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody PasswordChange request) {
        users.changePassword(me.id(), request.currentPassword(), request.newPassword());
    }

    @PutMapping("/avatar")
    UserMe changeAvatar(@AuthenticationPrincipal CurrentUser me, @RequestPart("image") MultipartFile image) {
        return UserMe.of(users.changeAvatar(me.id(), image));
    }

    @PostMapping("/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody PasswordConfirmation confirmation,
                    HttpServletRequest request, HttpServletResponse response) {
        users.deactivate(me.id(), confirmation.password());
        sessions.terminate(request, response);
    }
}
