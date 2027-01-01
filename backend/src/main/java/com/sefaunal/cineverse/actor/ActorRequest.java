package com.sefaunal.cineverse.actor;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ActorRequest(
        @NotBlank(message = "{validation.name.required}") @Size(max = 150, message = "{validation.maxLength}")
        String name,
        @NotNull(message = "{validation.gender.required}")
        Gender gender) {

    ActorRequest {
        name = Texts.strip(name);
    }
}
