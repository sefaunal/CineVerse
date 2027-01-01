package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;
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
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Görselleri makinedeki klasörde saklar. */
@Component
public class ImageStorage {

    private static final Logger LOG = LoggerFactory.getLogger(ImageStorage.class);
    private static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png)");

    private final Path root;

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

    public StoredImage store(MultipartFile file) {
        if (isMissing(file)) {
            throw ApiException.invalid("image", "Görsel zorunlu.");
        }
        try {
            return store(file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public StoredImage store(byte[] content) {
        ImageDecoder.Decoded decoded = ImageDecoder.decode(content);
        String fileName = UUID.randomUUID() + "." + decoded.format().extension();
        Path temporary = root.resolve(fileName + ".tmp");
        try {
            Files.write(temporary, content);
            Files.move(temporary, root.resolve(fileName), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            deleteQuietly(temporary);
            throw new UncheckedIOException(e);
        }
        return new StoredImage(fileName, decoded.preview());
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
