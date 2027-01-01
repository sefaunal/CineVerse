package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ProfileRequest(
        @NotBlank(message = "{validation.firstName.required}") @Size(max = 75, message = "{validation.maxLength}")
        String firstName,
        @NotBlank(message = "{validation.lastName.required}") @Size(max = 75, message = "{validation.maxLength}")
        String lastName,
        @NotBlank(message = "{validation.email.required}") @Email(message = "{validation.email.invalid}")
        @Size(max = 75, message = "{validation.maxLength}")
        String email,
        @NotNull(message = "{validation.password.required}")
        String password) {

    ProfileRequest {
        firstName = Texts.strip(firstName);
        lastName = Texts.strip(lastName);
        email = Texts.strip(email);
    }
}
