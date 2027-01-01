package com.sefaunal.cineverse.config;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.sefaunal.cineverse.common.UniqueField;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
class DatabaseIndexes {

    private final MongoTemplate mongo;

    DatabaseIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    void create() {
        for (UniqueField unique : UniqueField.values()) {
            mongo.getCollection(unique.collection()).createIndex(Indexes.ascending(unique.keyField()),
                    new IndexOptions().name(unique.indexName()).unique(true));
        }
        MongoCollection<Document> movies = mongo.getCollection("movies");
        movies.createIndex(Indexes.descending("createdAt", "_id"));
        movies.createIndex(Indexes.descending("releaseDate", "_id"));
        movies.createIndex(Indexes.descending("rating", "_id"));
        movies.createIndex(Indexes.ascending("genreIds"));
        movies.createIndex(Indexes.ascending("languageIds"));
        movies.createIndex(Indexes.ascending("actorIds"));
        mongo.getCollection("comments").createIndex(
                Indexes.compoundIndex(Indexes.ascending("movieId"), Indexes.descending("createdAt", "_id")));
        mongo.getCollection("users").createIndex(Indexes.ascending("role", "status"));
    }
}
