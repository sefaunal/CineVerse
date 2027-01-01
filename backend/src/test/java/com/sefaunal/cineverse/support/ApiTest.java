package com.sefaunal.cineverse.support;

import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

import java.awt.Color;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

/** Base of the API tests: an empty database holding only the bootstrap admin, and seeding through the API. */
public abstract class ApiTest {

    public static final String PASSWORD = "Secret-Pass-1";
    protected static final Color TEAL = new Color(0x1f6f78);

    private static final Map<String, List<Document>> INITIAL = new LinkedHashMap<>();

    protected static TestApp app;
    protected ApiClient admin;
    protected ApiClient anonymous;

    public record TestUser(String id, String username, String email, ApiClient client) {
    }

    @BeforeEach
    protected void resetState() throws IOException {
        app = TestApp.shared();
        MongoDatabase db = database();
        if (INITIAL.isEmpty()) {
            TestApp.collectionNames(db).forEach(name ->
                    INITIAL.put(name, db.getCollection(name).find().into(new ArrayList<>())));
        }
        for (String name : TestApp.collectionNames(db)) {
            // Documents only: the unique indexes created at startup have to survive.
            db.getCollection(name).deleteMany(new Document());
            List<Document> initial = INITIAL.getOrDefault(name, List.of());
            if (!initial.isEmpty()) {
                db.getCollection(name).insertMany(initial);
            }
        }
        for (Path file : app.imageFiles()) {
            Files.delete(file);
        }
        anonymous = new ApiClient(app);
        admin = new ApiClient(app);
        admin.login(TestApp.ADMIN_USERNAME, TestApp.ADMIN_PASSWORD).expect(200);
    }

    protected static MongoDatabase database() {
        return TestApp.database("CineVerse");
    }

    /** All stored documents whose JSON contains the text, whatever the collection is called. */
    protected static List<Document> storedDocumentsContaining(String text) {
        return TestApp.documentsContaining(database(), text);
    }

    /** A 503 only says that all image slots are taken; clients are told to try again. */
    protected static Response retryWhileBusy(Callable<Response> call) throws Exception {
        Response response = call.call();
        for (int i = 0; response.status() == 503 && i < 500; i++) {
            response = call.call();
        }
        return response;
    }

    protected static void spinMicros(long micros) {
        long end = System.nanoTime() + micros * 1000;
        while (System.nanoTime() < end) {
            Thread.onSpinWait();
        }
    }

    protected static ApiClient newClient() {
        return new ApiClient(app);
    }

    protected static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    protected static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    protected static Map<String, Object> with(Map<String, Object> original, Object... changes) {
        Map<String, Object> copy = new LinkedHashMap<>(original);
        copy.putAll(map(changes));
        return copy;
    }

    protected static Map<String, Object> registration(String username) {
        return map("firstName", "Alice", "lastName", "Smith", "username", username,
                "email", username + "@example.com", "password", PASSWORD);
    }

    /** Registered but not logged in. */
    protected static TestUser register(String username) {
        JsonNode me = newClient().post("/auth/register", registration(username)).expect(201).json();
        return new TestUser(me.path("id").asString(), username, username + "@example.com", newClient());
    }

    protected static TestUser loggedIn(String username) {
        TestUser user = register(username);
        user.client().login(username, PASSWORD).expect(200);
        return user;
    }

    protected Response setRole(TestUser user, String role) {
        return admin.put("/admin/users/" + user.id() + "/role", map("role", role));
    }

    protected Response setStatus(TestUser user, String status) {
        return admin.put("/admin/users/" + user.id() + "/status", map("status", status));
    }

    protected String genre(String name) {
        return admin.post("/admin/genres", map("name", name)).expect(201).json().path("id").asString();
    }

    protected String language(String name) {
        return admin.post("/admin/languages", map("name", name)).expect(201).json().path("id").asString();
    }

    protected String actor(String name) {
        return admin.post("/admin/actors", Multipart.data(map("name", name, "gender", "FEMALE")))
                .expect(201).json().path("id").asString();
    }

    protected static Map<String, Object> movieData(String title, String genreId, String languageId) {
        return map("title", title, "description", "Description", "releaseDate", "2020-05-17", "rating", 7.5,
                "trailerUrl", null, "genreIds", List.of(genreId), "languageIds", List.of(languageId),
                "actorIds", List.of());
    }

    protected JsonNode createMovie(Map<String, Object> data) {
        return admin.post("/admin/movies", Multipart.data(data).withImage(Images.png(TEAL))).expect(201).json();
    }

    /** Creates a movie with its own genre and language. */
    protected JsonNode createMovie(String title) {
        return createMovie(movieData(title, genre("Genre " + title), language("Language " + title)));
    }

    /** Creation times are stored in milliseconds: makes sure the next record is strictly newer. */
    protected static void nextMillisecond() {
        long now = Instant.now().toEpochMilli();
        while (Instant.now().toEpochMilli() <= now + 1) {
            Thread.onSpinWait();
        }
    }

    protected static List<Response> concurrently(List<Callable<Response>> calls) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(calls.size());
        try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
            List<Future<Response>> futures = calls.stream().map(call -> pool.submit(() -> {
                barrier.await();
                return call.call();
            })).toList();
            List<Response> responses = new ArrayList<>();
            for (Future<Response> future : futures) {
                responses.add(future.get());
            }
            return responses;
        }
    }

    protected static List<Integer> range(int endExclusive) {
        return IntStream.range(0, endExclusive).boxed().toList();
    }
}
