package com.sefaunal.cineverse.actor;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import com.sefaunal.cineverse.common.PageResponse;
import com.sefaunal.cineverse.common.Paging;
import com.sefaunal.cineverse.common.ReferenceLock;
import com.sefaunal.cineverse.common.TextSearch;
import com.sefaunal.cineverse.common.TurkishOrder;
import com.sefaunal.cineverse.media.ImageStorage;
import com.sefaunal.cineverse.media.ImageStorage.StoredImage;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ActorService {

    private final MongoTemplate mongo;
    private final ImageStorage images;
    private final ReferenceLock references;

    ActorService(MongoTemplate mongo, ImageStorage images, ReferenceLock references) {
        this.mongo = mongo;
        this.images = images;
        this.references = references;
    }

    PageResponse<Actor> search(String q, Paging paging) {
        Query query = new Query().with(Sort.by("name", "id")).collation(TurkishOrder.COLLATION);
        Pattern name = TextSearch.containing(q);
        if (name != null) {
            query.addCriteria(Criteria.where("nameKey").regex(name));
        }
        return paging.find(mongo, query, Actor.class);
    }

    Actor get(String id) {
        Actor actor = mongo.findById(id, Actor.class);
        if (actor == null) {
            throw actorNotFound();
        }
        return actor;
    }

    public List<Actor> findAll(Collection<String> ids) {
        return ids.isEmpty() ? List.of() : mongo.find(Query.query(Criteria.where("id").in(ids)), Actor.class);
    }

    public List<String> findIds(Pattern name) {
        Query query = Query.query(Criteria.where("nameKey").regex(name));
        query.fields().include("id");
        return mongo.find(query, Actor.class).stream().map(Actor::id).toList();
    }

    Actor create(ActorRequest request, MultipartFile file) {
        StoredImage image = ImageStorage.isMissing(file) ? null : images.store(file);
        return images.keepIfSaved(image, () -> mongo.insert(new Actor(null, request.name(), Keys.ofName(request.name()),
                request.gender(), image == null ? null : image.fileName(),
                image == null ? null : image.thumbName(), Instant.now().truncatedTo(ChronoUnit.MILLIS))));
    }

    Actor update(String id, ActorRequest request, MultipartFile file) {
        Update update = new Update()
                .set("name", request.name())
                .set("nameKey", Keys.ofName(request.name()))
                .set("gender", request.gender());
        StoredImage image = ImageStorage.isMissing(file) ? null : images.store(file);
        if (image != null) {
            update.set("photoImage", image.fileName()).set("photoThumb", image.thumbName());
        }
        Actor previous = images.keepIfSaved(image, () -> {
            Actor old = mongo.findAndModify(byId(id), update, Actor.class);
            if (old == null) {
                throw actorNotFound();
            }
            return old;
        });
        if (image != null) {
            images.delete(previous.photoImage(), previous.photoThumb());
        }
        return get(id);
    }

    void delete(String id) {
        Actor deleted = references.whileDeleting(() -> {
            if (mongo.exists(Query.query(Criteria.where("actorIds").is(id)), "movies")) {
                throw ApiException.conflict("Bu oyuncu en az bir filmde yer alıyor, silinemez.");
            }
            return mongo.findAndRemove(byId(id), Actor.class);
        });
        if (deleted == null) {
            throw actorNotFound();
        }
        images.delete(deleted.photoImage(), deleted.photoThumb());
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("id").is(id));
    }

    private static ApiException actorNotFound() {
        return ApiException.notFound("Oyuncu bulunamadı.");
    }
}
