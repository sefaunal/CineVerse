package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Gate;
import com.sefaunal.cineverse.config.CineVerseProperties;
import com.sefaunal.cineverse.config.StartupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

/** Görselleri makinedeki klasörde saklar. */
@Component
public class ImageStorage {

    private static final Logger LOG = LoggerFactory.getLogger(ImageStorage.class);
    private static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png)");

    /** Renk çıkarmak için yeterli. */
    private static final int PREVIEW_SIZE = 160;
    private static final int MAX_CONCURRENT_DECODES = 2;

    private final Path root;
    private final Gate decoding = new Gate(MAX_CONCURRENT_DECODES, Duration.ofSeconds(10));

    /** @param preview küçültülmüş görsel, renk çıkarmak için */
    public record StoredImage(String fileName, BufferedImage preview) {
    }

    ImageStorage(CineVerseProperties properties) {
        this.root = properties.dataDir().resolve("images").toAbsolutePath().normalize();
        requireWritable();
    }

    private void requireWritable() {
        try {
            Files.createDirectories(root);
            Files.delete(Files.createTempFile(root, ".yazma-denemesi", null));
        } catch (IOException e) {
            throw new StartupException("Görsel klasörüne yazılamıyor: " + root + " (" + e.getClass().getSimpleName() + ")",
                    "Klasörün var olduğundan ve uygulamayı çalıştıran kullanıcının yazma izni olduğundan emin olun. "
                            + "Docker'da makinedeki klasörün sahibi deploy/.env içindeki CINEVERSE_UID:CINEVERSE_GID olmalı, örneğin: "
                            + "sudo chown -R 1000:1000 data/images", e);
        }
    }

    public static boolean isMissing(MultipartFile file) {
        return file == null || file.isEmpty();
    }

    /** Afiş ve oyuncu fotoğrafı: pikseller olduğu gibi kalır, üst veriler atılır. */
    public StoredImage store(MultipartFile file) {
        requirePresent(file);
        try (Gate turn = decoding.enter()) {
            CleanImage image = CleanImage.of(file.getBytes());
            BufferedImage preview = ImageDecoder.decode(image, PREVIEW_SIZE);
            return new StoredImage(write(image), preview);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public StoredImage storeAvatar(MultipartFile file) {
        requirePresent(file);
        try (Gate turn = decoding.enter()) {
            CleanImage image = CleanImage.of(file.getBytes());
            BufferedImage picture = ImageDecoder.decode(image, AvatarEncoder.MAX_SIZE);
            return new StoredImage(write(AvatarEncoder.encode(picture, image.orientation())), picture);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void requirePresent(MultipartFile file) {
        if (isMissing(file)) {
            throw ApiException.invalid("image", "Görsel zorunlu.");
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

    /** Veritabanı yazımı başarısız olursa az önce kaydedilen dosyayı geri alır. */
    public <T> T keepIfSaved(StoredImage image, Supplier<T> databaseWrite) {
        try {
            return databaseWrite.get();
        } catch (RuntimeException e) {
            if (image != null) {
                delete(image.fileName());
            }
            throw e;
        }
    }

    /** Dosya silinemezse istek başarısız sayılmaz; kayıt zaten güncellenmiştir. */
    public void delete(String fileName) {
        if (fileName != null && FILE_NAME.matcher(fileName).matches()) {
            deleteQuietly(root.resolve(fileName));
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
            LOG.warn("Görsel dosyası silinemedi: {}", file, e);
        }
    }
}
