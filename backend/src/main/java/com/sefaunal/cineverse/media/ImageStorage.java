package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Gate;
import com.sefaunal.cineverse.config.CineVerseProperties;
import com.sefaunal.cineverse.config.StartupException;
import com.sefaunal.cineverse.media.ImageScaler.Bounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Keeps the images in a folder on the host. */
@Component
public class ImageStorage {

    private static final Logger LOG = LoggerFactory.getLogger(ImageStorage.class);
    private static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png)");

    private static final Bounds AVATAR = new Bounds(512, 512);
    /** The height only matters for very long, strip-like images. */
    private static final Bounds THUMBNAIL = new Bounds(480, 1440);
    private static final int MAX_CONCURRENT_DECODES = 2;
    private static final int USER_GATES = 64;
    private static final Duration MAX_WAIT = Duration.ofSeconds(10);

    private final Path root;
    private final Gate decoding = new Gate(MAX_CONCURRENT_DECODES, 20, MAX_WAIT);
    /** One job per user, so nobody can fill the whole queue. Users are spread over a fixed number of gates. */
    private final Gate[] userGates = Stream.generate(() -> new Gate(1, 2, MAX_WAIT)).limit(USER_GATES).toArray(Gate[]::new);

    /**
     * @param thumbName file of the small version; null for avatars, which are small themselves
     * @param preview   scaled-down image for extracting the colours
     */
    public record StoredImage(String fileName, String thumbName, BufferedImage preview) {
    }

    ImageStorage(CineVerseProperties properties) {
        this.root = properties.dataDir().resolve("images").toAbsolutePath().normalize();
        requireWritable();
    }

    private void requireWritable() {
        try {
            Files.createDirectories(root);
            Files.delete(Files.createTempFile(root, ".write-test", null));
        } catch (IOException e) {
            throw new StartupException("The image folder is not writable: " + root + " (" + e.getClass().getSimpleName() + ")",
                    "Make sure the folder exists and the user running the application may write to it. "
                            + "With Docker, the host folder must belong to CINEVERSE_UID:CINEVERSE_GID from deploy/.env, for example: "
                            + "sudo chown -R 1000:1000 data/images", e);
        }
    }

    public static boolean isMissing(MultipartFile file) {
        return file == null || file.isEmpty();
    }

    /** Poster or actor photo: keeps the pixels, drops the metadata and adds a small version. */
    public StoredImage store(MultipartFile file) {
        requirePresent(file);
        try (Gate own = userGate().enter(); Gate turn = decoding.enter()) {
            CleanImage image = CleanImage.of(file.getBytes());
            BufferedImage preview = ImageDecoder.decode(image, THUMBNAIL);
            if (THUMBNAIL.ratio(preview.getWidth(), preview.getHeight(), image.orientation()) <= 1) {
                // Already small: one file serves as both. Deleting it twice does no harm.
                String fileName = write(image);
                return new StoredImage(fileName, fileName, preview);
            }
            CleanImage thumbnail = ImageScaler.scale(preview, image.orientation(), THUMBNAIL);
            String fileName = write(image);
            try {
                return new StoredImage(fileName, write(thumbnail), preview);
            } catch (IOException e) {
                delete(fileName);
                throw e;
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public StoredImage storeAvatar(MultipartFile file) {
        requirePresent(file);
        try (Gate own = userGate().enter(); Gate turn = decoding.enter()) {
            CleanImage image = CleanImage.of(file.getBytes());
            BufferedImage picture = ImageDecoder.decode(image, AVATAR);
            return new StoredImage(write(ImageScaler.scale(picture, image.orientation(), AVATAR)), null, picture);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Gate userGate() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userGates[Math.floorMod(username.hashCode(), USER_GATES)];
    }

    private static void requirePresent(MultipartFile file) {
        if (isMissing(file)) {
            throw ApiException.invalid("image", "error.image.required");
        }
    }

    private String write(CleanImage image) throws IOException {
        String fileName = UUID.randomUUID() + "." + image.format().extension();
        Path temporary = root.resolve(fileName + ".tmp");
        try {
            Files.write(temporary, image.content());
            Files.move(temporary, root.resolve(fileName), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            deleteQuietly(temporary);
            throw e;
        }
        return fileName;
    }

    /** Removes the file that was just stored if the database write fails. */
    public <T> T keepIfSaved(StoredImage image, Supplier<T> databaseWrite) {
        try {
            return databaseWrite.get();
        } catch (RuntimeException e) {
            if (image != null) {
                delete(image.fileName(), image.thumbName());
            }
            throw e;
        }
    }

    /** A file that cannot be deleted does not fail the request; the record is already updated. */
    public void delete(String... fileNames) {
        for (String fileName : fileNames) {
            if (fileName != null && FILE_NAME.matcher(fileName).matches()) {
                deleteQuietly(root.resolve(fileName));
            }
        }
    }

    Optional<Path> find(String fileName) {
        return Optional.of(fileName)
                .filter(name -> FILE_NAME.matcher(name).matches())
                .map(root::resolve)
                .filter(Files::isRegularFile);
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOG.warn("Could not delete image file {}", file, e);
        }
    }
}
