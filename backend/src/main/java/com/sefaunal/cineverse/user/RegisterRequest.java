package com.sefaunal.cineverse.user;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Ad zorunlu.") @Size(max = 75, message = "Ad en çok 75 karakter olabilir.")
        String firstName,
        @NotBlank(message = "Soyad zorunlu.") @Size(max = 75, message = "Soyad en çok 75 karakter olabilir.")
        String lastName,
        @NotNull(message = "Kullanıcı adı zorunlu.")
        @Pattern(regexp = "[A-Za-z0-9._-]{2,75}",
                message = "Kullanıcı adı 2-75 karakter olmalı; yalnızca harf (Türkçe karaktersiz), rakam, nokta, tire ve alt çizgi içerebilir.")
        String username,
        @NotBlank(message = "E-posta zorunlu.") @Email(message = "Geçerli bir e-posta adresi girin.")
        @Size(max = 75, message = "E-posta en çok 75 karakter olabilir.")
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
