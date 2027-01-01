package com.sefaunal.cineverse.comment;

import com.sefaunal.cineverse.auth.CurrentUser;
import com.sefaunal.cineverse.comment.CommentResponse.Author;
import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import com.sefaunal.cineverse.media.ImageUrls;
import com.sefaunal.cineverse.user.User;
import com.sefaunal.cineverse.user.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CommentService {

    private final MongoTemplate mongo;
    private final UserRepository users;

    CommentService(MongoTemplate mongo, UserRepository users) {
        this.mongo = mongo;
        this.users = users;
    }

    PageResponse<CommentResponse> list(String movieId, Paging paging) {
        requireMovie(movieId);
        Query query = Query.query(Criteria.where("movieId").is(movieId))
                .with(Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        PageResponse<Comment> comments = paging.find(mongo, query, Comment.class);
        Map<String, Author> authors = authorsOf(comments.items());
        return comments.map(comment -> respond(comment, authors));
    }

    CommentResponse add(String movieId, CurrentUser author, String text) {
        requireMovie(movieId);
        Comment comment = mongo.insert(new Comment(null, text, Instant.now().truncatedTo(ChronoUnit.MILLIS),
                movieId, author.id()));
        return respond(comment, authorsOf(List.of(comment)));
    }

    void delete(String id, CurrentUser user) {
        Comment comment = mongo.findById(id, Comment.class);
        if (comment == null) {
            throw ApiException.notFound("Yorum bulunamadı.");
        }
        if (!user.isAdmin() && !user.id().equals(comment.userId())) {
            throw ApiException.forbidden("Yalnızca kendi yorumunuzu silebilirsiniz.");
        }
        mongo.remove(comment);
    }

    public void deleteByMovie(String movieId) {
        mongo.remove(Query.query(Criteria.where("movieId").is(movieId)), Comment.class);
    }

    private void requireMovie(String movieId) {
        // Film paketi yorumlara bağlı olduğundan ters bağımlılık kurmamak için koleksiyona doğrudan bakılır.
        if (!mongo.exists(Query.query(Criteria.where("id").is(movieId)), Comment.class, "movies")) {
            throw ApiException.notFound("Film bulunamadı.");
        }
    }

    private Map<String, Author> authorsOf(List<Comment> comments) {
        Set<String> ids = comments.stream().map(Comment::userId).collect(Collectors.toSet());
        return users.findAllById(ids).stream()
                .collect(Collectors.toMap(User::id, user -> new Author(user.id(), user.username(), ImageUrls.of(user.avatarImage()))));
    }

    private static CommentResponse respond(Comment comment, Map<String, Author> authors) {
        return new CommentResponse(comment.id(), comment.text(), comment.createdAt(), authors.get(comment.userId()));
    }
}
