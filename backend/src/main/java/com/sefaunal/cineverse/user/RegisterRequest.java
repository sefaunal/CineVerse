package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "{validation.firstName.required}") @Size(max = 75, message = "{validation.maxLength}")
        String firstName,
        @NotBlank(message = "{validation.lastName.required}") @Size(max = 75, message = "{validation.maxLength}")
        String lastName,
        @NotNull(message = "{validation.username.required}")
        @Pattern(regexp = "[A-Za-z0-9._-]{2,75}",
                message = "{validation.username.format}")
        String username,
        @NotBlank(message = "{validation.email.required}") @Email(message = "{validation.email.invalid}")
        @Size(max = 75, message = "{validation.maxLength}")
        String email,
        @PasswordLength
        String password) {

    public RegisterRequest {
        firstName = Texts.strip(firstName);
        lastName = Texts.strip(lastName);
        username = Texts.strip(username);
        email = Texts.strip(email);
    }
}
