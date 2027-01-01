package com.sefaunal.cineverse.support;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.sefaunal.cineverse.CineVerseApplication;
import org.bson.Document;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.testcontainers.containers.GenericContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Starts the real application the way a deployment does: configured only through the environment
 * variables documented in docs/api.md, on a random port, against a real MongoDB.
 */
public final class TestApp implements AutoCloseable {

    public static final String ADMIN_USERNAME = "bootadmin";
    public static final String ADMIN_EMAIL = "bootadmin@example.com";
    public static final String ADMIN_PASSWORD = "Boot-Admin-Pass-1";
    public static final String REMEMBER_ME_KEY = "test-only-remember-me-key-0123456789abcdef";

    private static final class Mongo {
        static final MongoClient CLIENT;
        static final String ADDRESS;

        static {
            // Stopped by Testcontainers' reaper when the JVM exits.
            @SuppressWarnings("resource")
            GenericContainer<?> container = new GenericContainer<>("mongo:8.0").withExposedPorts(27017);
            container.start();
            ADDRESS = "mongodb://" + container.getHost() + ":" + container.getMappedPort(27017);
            CLIENT = MongoClients.create(ADDRESS);
        }
    }

    private static final class Shared {
        static final TestApp APP = start(environment("CineVerse", newDataDir()));
    }

    private final ConfigurableApplicationContext context;
    private final Path dataDir;

    private TestApp(ConfigurableApplicationContext context, Path dataDir) {
        this.context = context;
        this.dataDir = dataDir;
    }

    /** The one application instance used by every ordinary API test. */
    public static TestApp shared() {
        return Shared.APP;
    }

    public static MongoDatabase database(String name) {
        return Mongo.CLIENT.getDatabase(name);
    }

    public static List<String> collectionNames(MongoDatabase db) {
        return db.listCollectionNames().into(new ArrayList<>()).stream().filter(n -> !n.startsWith("system.")).toList();
    }

    /** All stored documents whose JSON contains the text, whatever the collection is called. */
    public static List<Document> documentsContaining(MongoDatabase db, String text) {
        return collectionNames(db).stream()
                .flatMap(name -> db.getCollection(name).find().into(new ArrayList<>()).stream())
                .filter(doc -> doc.toJson().contains(text))
                .toList();
    }

    public static Path newDataDir() {
        try {
            Path dir = Files.createTempDirectory("cineverse-test-data");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteRecursively(dir)));
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Map<String, String> environment(String database, Path dataDir) {
        Map<String, String> env = new HashMap<>();
        env.put("SERVER_PORT", "0");
        env.put("SPRING_MONGODB_URI", Mongo.ADDRESS + "/" + database);
        env.put("CINEVERSE_DATA_DIR", dataDir.toString());
        env.put("CINEVERSE_REMEMBER_ME_KEY", REMEMBER_ME_KEY);
        env.put("CINEVERSE_ADMIN_USERNAME", ADMIN_USERNAME);
        env.put("CINEVERSE_ADMIN_EMAIL", ADMIN_EMAIL);
        env.put("CINEVERSE_ADMIN_PASSWORD", ADMIN_PASSWORD);
        return env;
    }

    public static TestApp start(Map<String, String> env) {
        // The name suffix makes Spring Boot treat the map exactly like real environment variables.
        ApplicationContextInitializer<ConfigurableApplicationContext> initializer = ctx ->
                ctx.getEnvironment().getPropertySources().addFirst(
                        new SystemEnvironmentPropertySource("test-systemEnvironment", new HashMap<>(env)));
        ConfigurableApplicationContext context = new SpringApplicationBuilder(CineVerseApplication.class)
                .initializers(initializer)
                .run();
        return new TestApp(context, Path.of(env.get("CINEVERSE_DATA_DIR")));
    }

    public String baseUrl() {
        return "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
    }

    public Path dataDir() {
        return dataDir;
    }

    /** Every regular file below the image root, including leftovers such as temporary files. */
    public List<Path> imageFiles() {
        Path images = dataDir.resolve("images");
        if (!Files.exists(images)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(images)) {
            return files.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Path imageFile(String mediaUrl) {
        return dataDir.resolve("images").resolve(mediaUrl.substring("/media/images/".length()));
    }

    @Override
    public void close() {
        context.close();
    }

    private static void deleteRecursively(Path dir) {
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // best effort cleanup of a temp dir
        }
    }
}
