package com.sefaunal.cineverse.actor;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ActorRequest(
        @NotBlank(message = "Ad zorunlu.") @Size(max = 150, message = "Ad en çok 150 karakter olabilir.")
        String name,
        @NotNull(message = "Cinsiyet zorunlu.")
        Gender gender) {

    ActorRequest {
        name = Texts.strip(name);
    }
}
