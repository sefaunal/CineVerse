package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.media.ImageScaler.Bounds;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

final class ImageDecoder {

    static final String UNREADABLE = "Görsel okunamadı. JPEG ya da PNG dosyası yükleyin.";
    private static final long MAX_PIXELS = 40_000_000;

    private ImageDecoder() {
    }

    /**
     * Görseli, hedef ölçünün en az iki katı kalacak kadar satır ve sütun atlayarak çözer. Java belleği
     * böylece küçük kalır; ama aşamalı (progressive) JPEG'de yerel kütüphane bütün görselin katsayılarını Java
     * yığınının dışında tutar. Bu yüzden çağıran, aynı anda çözülen görsel sayısını sınırlamalıdır.
     */
    static BufferedImage decode(CleanImage image, Bounds target) {
        ImageReader reader = ImageIO.getImageReadersByFormatName(image.format().name()).next();
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(image.content()))) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > MAX_PIXELS) {
                throw ApiException.tooLarge("Görsel en çok 40 megapiksel olabilir.");
            }
            ImageReadParam param = reader.getDefaultReadParam();
            int step = Math.max(1, (int) (target.ratio(width, height, image.orientation()) / 2));
            // Kısa kenar adımdan küçükse de en az bir piksel okunur.
            param.setSourceSubsampling(Math.min(step, width), Math.min(step, height), 0, 0);
            return reader.read(0, param);
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // Bozuk dosyalarda ImageIO, IOException dışında denetimsiz istisnalar da fırlatabiliyor.
            throw ApiException.unsupportedImage(UNREADABLE);
        } finally {
            reader.dispose();
        }
    }
}
