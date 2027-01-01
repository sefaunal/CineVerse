package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.common.Ids;
import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

record MovieRequest(
        @NotBlank(message = "{validation.title.required}") @Size(max = 200, message = "{validation.maxLength}")
        String title,
        @NotBlank(message = "{validation.description.required}") @Size(max = 5000, message = "{validation.maxLength}")
        String description,
        @NotNull(message = "{validation.releaseDate.required}")
        LocalDate releaseDate,
        @NotNull(message = "{validation.rating.required}")
        @DecimalMin(value = "0", message = "{validation.rating.range}")
        @DecimalMax(value = "10", message = "{validation.rating.range}")
        BigDecimal rating,
        @Pattern(regexp = "(?i)https?://[^\\s/]\\S*", message = "{validation.trailerUrl.format}")
        String trailerUrl,
        @NotEmpty(message = "{validation.genres.required}")
        List<@Pattern(regexp = Ids.PATTERN, message = "{error.id.invalid}") String> genreIds,
        @NotEmpty(message = "{validation.languages.required}")
        List<@Pattern(regexp = Ids.PATTERN, message = "{error.id.invalid}") String> languageIds,
        List<@Pattern(regexp = Ids.PATTERN, message = "{error.id.invalid}") String> actorIds) {

    MovieRequest {
        title = Texts.strip(title);
        description = Texts.strip(description);
        trailerUrl = Texts.stripToNull(trailerUrl);
        genreIds = distinct(genreIds);
        languageIds = distinct(languageIds);
        actorIds = distinct(actorIds);
    }

    private static List<String> distinct(List<String> ids) {
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
    }
}
