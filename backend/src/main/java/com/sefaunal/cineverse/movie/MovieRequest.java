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
        @NotBlank(message = "Film adı zorunlu.") @Size(max = 200, message = "Film adı en çok 200 karakter olabilir.")
        String title,
        @NotBlank(message = "Açıklama zorunlu.") @Size(max = 5000, message = "Açıklama en çok 5000 karakter olabilir.")
        String description,
        @NotNull(message = "Yayın tarihi zorunlu.")
        LocalDate releaseDate,
        @NotNull(message = "Puan zorunlu.")
        @DecimalMin(value = "0", message = "Puan 0 ile 10 arasında olmalı.")
        @DecimalMax(value = "10", message = "Puan 0 ile 10 arasında olmalı.")
        BigDecimal rating,
        @Pattern(regexp = "(?i)https?://[^\\s/]\\S*", message = "Fragman adresi http:// ya da https:// ile başlamalı.")
        String trailerUrl,
        @NotEmpty(message = "En az bir tür seçin.")
        List<@Pattern(regexp = Ids.PATTERN, message = "Geçersiz kimlik.") String> genreIds,
        @NotEmpty(message = "En az bir dil seçin.")
        List<@Pattern(regexp = Ids.PATTERN, message = "Geçersiz kimlik.") String> languageIds,
        List<@Pattern(regexp = Ids.PATTERN, message = "Geçersiz kimlik.") String> actorIds) {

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
