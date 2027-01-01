package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

final class ImageDecoder {

    private static final long MAX_PIXELS = 40_000_000;
    /** Renk çıkarmak için yeterli; tam boyutlu görsel belleğe hiç açılmaz. */
    private static final int PREVIEW_SIZE = 160;
    private static final String UNREADABLE = "Görsel okunamadı. JPEG ya da PNG dosyası yükleyin.";

    private ImageDecoder() {
    }

    enum Format {
        JPEG("jpg"), PNG("png");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        String extension() {
            return extension;
        }
    }

    record Decoded(Format format, BufferedImage preview) {
    }

    static Decoded decode(byte[] content) {
        Format format = detect(content);
        ImageReader reader = ImageIO.getImageReadersByFormatName(format.name()).next();
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > MAX_PIXELS) {
                throw ApiException.tooLarge("Görsel en çok 40 megapiksel olabilir.");
            }
            ImageReadParam param = reader.getDefaultReadParam();
            int step = Math.max(1, Math.ceilDiv(Math.max(width, height), PREVIEW_SIZE));
            // Kısa kenar adımdan küçükse de en az bir piksel okunur.
            param.setSourceSubsampling(Math.min(step, width), Math.min(step, height), 0, 0);
            return new Decoded(format, reader.read(0, param));
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException known) {
                throw known;
            }
            // Bozuk dosyalarda ImageIO, IOException dışında denetimsiz istisnalar da fırlatabiliyor.
            throw ApiException.unsupportedImage(UNREADABLE);
        } finally {
            reader.dispose();
        }
    }

    private static Format detect(byte[] content) {
        if (startsWith(content, 0xFF, 0xD8, 0xFF)) {
            return Format.JPEG;
        }
        if (startsWith(content, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Format.PNG;
        }
        throw ApiException.unsupportedImage("Yalnızca JPEG ve PNG görseller destekleniyor.");
    }

    private static boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((content[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
