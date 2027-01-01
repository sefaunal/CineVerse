package com.sefaunal.cineverse.actor;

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

@RestController
@RequestMapping("/api/v1")
class ActorController {

    private final ActorService actors;

    ActorController(ActorService actors) {
        this.actors = actors;
    }

    @GetMapping("/actors")
    PageResponse<ActorResponse> list(@RequestParam(required = false) String q,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return actors.search(q, new Paging(page, size)).map(ActorResponse::of);
    }

    @GetMapping("/actors/{id}")
    ActorResponse get(@PathVariable String id) {
        return ActorResponse.of(actors.get(id));
    }

    @PostMapping("/admin/actors")
    @ResponseStatus(HttpStatus.CREATED)
    ActorResponse create(@Valid @RequestPart("data") ActorRequest data,
                         @RequestPart(name = "image", required = false) MultipartFile image) {
        return ActorResponse.of(actors.create(data, image));
    }

    @PutMapping("/admin/actors/{id}")
    ActorResponse update(@PathVariable String id, @Valid @RequestPart("data") ActorRequest data,
                         @RequestPart(name = "image", required = false) MultipartFile image) {
        return ActorResponse.of(actors.update(id, data, image));
    }

    @DeleteMapping("/admin/actors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        actors.delete(id);
    }
}
