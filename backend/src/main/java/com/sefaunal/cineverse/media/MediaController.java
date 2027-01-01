package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.time.Duration;

@RestController
class MediaController {

    private final ImageStorage images;

    MediaController(ImageStorage images) {
        this.images = images;
    }

    @GetMapping(ImageUrls.PATH + "{fileName}")
    ResponseEntity<Resource> image(@PathVariable String fileName) {
        Path file = images.find(fileName).orElseThrow(() -> ApiException.notFound("error.image.notFound"));
        return ResponseEntity.ok()
                .contentType(fileName.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(new FileSystemResource(file));
    }
}
