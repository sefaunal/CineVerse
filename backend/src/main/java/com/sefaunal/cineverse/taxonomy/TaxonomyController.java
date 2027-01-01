package com.sefaunal.cineverse.taxonomy;

import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
class TaxonomyController {

    private final TaxonomyService taxonomies;

    TaxonomyController(TaxonomyService taxonomies) {
        this.taxonomies = taxonomies;
    }

    record NameRequest(@NotBlank(message = "{validation.name.required}") @Size(max = 75, message = "{validation.maxLength}")
                       String name) {
        NameRequest {
            name = Texts.strip(name);
        }
    }

    @GetMapping("/genres")
    List<TermResponse> genres() {
        return taxonomies.list(Taxonomy.GENRE).stream().map(TermResponse::of).toList();
    }

    @GetMapping("/languages")
    List<TermResponse> languages() {
        return taxonomies.list(Taxonomy.LANGUAGE).stream().map(TermResponse::of).toList();
    }

    @PostMapping("/admin/genres")
    @ResponseStatus(HttpStatus.CREATED)
    TermResponse createGenre(@Valid @RequestBody NameRequest request) {
        return TermResponse.of(taxonomies.create(Taxonomy.GENRE, request.name()));
    }

    @PostMapping("/admin/languages")
    @ResponseStatus(HttpStatus.CREATED)
    TermResponse createLanguage(@Valid @RequestBody NameRequest request) {
        return TermResponse.of(taxonomies.create(Taxonomy.LANGUAGE, request.name()));
    }

    @PutMapping("/admin/genres/{id}")
    TermResponse renameGenre(@PathVariable String id, @Valid @RequestBody NameRequest request) {
        return TermResponse.of(taxonomies.rename(Taxonomy.GENRE, id, request.name()));
    }

    @PutMapping("/admin/languages/{id}")
    TermResponse renameLanguage(@PathVariable String id, @Valid @RequestBody NameRequest request) {
        return TermResponse.of(taxonomies.rename(Taxonomy.LANGUAGE, id, request.name()));
    }

    @DeleteMapping("/admin/genres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteGenre(@PathVariable String id) {
        taxonomies.delete(Taxonomy.GENRE, id);
    }

    @DeleteMapping("/admin/languages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteLanguage(@PathVariable String id) {
        taxonomies.delete(Taxonomy.LANGUAGE, id);
    }
}
