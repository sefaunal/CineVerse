package com.sefaunal.cineverse.taxonomy;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import com.sefaunal.cineverse.common.TurkishOrder;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class TaxonomyService {

    private final MongoTemplate mongo;

    TaxonomyService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    List<Term> list(Taxonomy taxonomy) {
        Query query = new Query().with(Sort.by("name")).collation(TurkishOrder.COLLATION);
        return mongo.find(query, Term.class, taxonomy.collection);
    }

    public List<Term> findAll(Taxonomy taxonomy, Collection<String> ids) {
        return ids.isEmpty() ? List.of()
                : mongo.find(Query.query(Criteria.where("id").in(ids)), Term.class, taxonomy.collection);
    }

    public List<String> findIds(Taxonomy taxonomy, Pattern name) {
        return mongo.find(Query.query(Criteria.where("nameKey").regex(name)), Term.class, taxonomy.collection).stream()
                .map(Term::id).toList();
    }

    Term create(Taxonomy taxonomy, String name) {
        return mongo.insert(Term.named(name), taxonomy.collection);
    }

    Term rename(Taxonomy taxonomy, String id, String name) {
        Term renamed = mongo.findAndModify(byId(id), Update.update("name", name).set("nameKey", Keys.ofName(name)),
                FindAndModifyOptions.options().returnNew(true), Term.class, taxonomy.collection);
        if (renamed == null) {
            throw ApiException.notFound(taxonomy.notFound);
        }
        return renamed;
    }

    void delete(Taxonomy taxonomy, String id) {
        if (mongo.exists(Query.query(Criteria.where(taxonomy.movieField).is(id)), "movies")) {
            throw ApiException.conflict(taxonomy.inUse);
        }
        if (mongo.remove(byId(id), Term.class, taxonomy.collection).getDeletedCount() == 0) {
            throw ApiException.notFound(taxonomy.notFound);
        }
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("id").is(id));
    }
}
