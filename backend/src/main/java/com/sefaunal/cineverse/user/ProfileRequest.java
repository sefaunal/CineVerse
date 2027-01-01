package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ProfileRequest(
        @NotBlank(message = "Ad zorunlu.") @Size(max = 75, message = "Ad en çok 75 karakter olabilir.")
        String firstName,
        @NotBlank(message = "Soyad zorunlu.") @Size(max = 75, message = "Soyad en çok 75 karakter olabilir.")
        String lastName,
        @NotBlank(message = "E-posta zorunlu.") @Email(message = "Geçerli bir e-posta adresi girin.")
        @Size(max = 75, message = "E-posta en çok 75 karakter olabilir.")
        String email,
        @NotNull(message = "Parola zorunlu.")
        String password) {

    ProfileRequest {
        firstName = Texts.strip(firstName);
        lastName = Texts.strip(lastName);
        email = Texts.strip(email);
    }
}
