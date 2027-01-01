package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.common.Ids;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
class MovieController {

    private final MovieService movies;
    private final MovieAssembler assembler;

    MovieController(MovieService movies, MovieAssembler assembler) {
        this.movies = movies;
        this.assembler = assembler;
    }

    @GetMapping("/movies")
    PageResponse<MovieCard> list(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) String genreId,
                                 @RequestParam(required = false) String actorId,
                                 @RequestParam(defaultValue = "newest") String sort,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        PageResponse<Movie> found = movies.search(q, Ids.filter("genreId", genreId),
                Ids.filter("actorId", actorId), MovieSort.of(sort), new Paging(page, size));
        return new PageResponse<>(assembler.cards(found.items()), found.page(), found.size(), found.totalItems(),
                found.totalPages());
    }

    @GetMapping("/movies/random")
    MovieCard random(@RequestParam(required = false) String exclude) {
        return assembler.cards(List.of(movies.random(Ids.filter("exclude", exclude)))).getFirst();
    }

    @GetMapping("/movies/{id}")
    MovieDetail get(@PathVariable String id) {
        return assembler.detail(movies.get(id));
    }

    @GetMapping("/movies/{id}/similar")
    List<MovieCard> similar(@PathVariable String id) {
        return assembler.cards(movies.similar(id));
    }

    @PostMapping("/admin/movies")
    @ResponseStatus(HttpStatus.CREATED)
    MovieDetail create(@Valid @RequestPart("data") MovieRequest data,
                       @RequestPart(name = "image", required = false) MultipartFile image) {
        return assembler.detail(movies.create(data, image));
    }

    @PutMapping("/admin/movies/{id}")
    MovieDetail update(@PathVariable String id, @Valid @RequestPart("data") MovieRequest data,
                       @RequestPart(name = "image", required = false) MultipartFile image) {
        return assembler.detail(movies.update(id, data, image));
    }

    @DeleteMapping("/admin/movies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        movies.delete(id);
    }
}
