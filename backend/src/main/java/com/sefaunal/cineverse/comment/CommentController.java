package com.sefaunal.cineverse.comment;

import com.sefaunal.cineverse.auth.CurrentUser;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import com.sefaunal.cineverse.common.Texts;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CommentController {

    private final CommentService comments;

    CommentController(CommentService comments) {
        this.comments = comments;
    }

    record CommentRequest(@NotBlank(message = "Yorum boş olamaz.")
                          @Size(max = 1200, message = "Yorum en çok 1200 karakter olabilir.") String text) {
        CommentRequest {
            text = Texts.strip(text);
        }
    }

    @GetMapping("/movies/{movieId}/comments")
    PageResponse<CommentResponse> list(@PathVariable String movieId,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return comments.list(movieId, new Paging(page, size));
    }

    @PostMapping("/movies/{movieId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse add(@PathVariable String movieId, @AuthenticationPrincipal CurrentUser me,
                        @Valid @RequestBody CommentRequest request) {
        return comments.add(movieId, me, request.text());
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @AuthenticationPrincipal CurrentUser me) {
        comments.delete(id, me);
    }
}
