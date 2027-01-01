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

    static final String UNREADABLE = "error.image.unreadable";
    private static final long MAX_PIXELS = 40_000_000;

    private ImageDecoder() {
    }

    /**
     * Decodes the image, skipping rows and columns while keeping at least twice the target size. That keeps the Java
     * heap small, but for a progressive JPEG the native library still holds the coefficients of the whole image
     * outside the heap. Callers must therefore limit how many images are decoded at once.
     */
    static BufferedImage decode(CleanImage image, Bounds target) {
        ImageReader reader = ImageIO.getImageReadersByFormatName(image.format().name()).next();
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(image.content()))) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > MAX_PIXELS) {
                throw ApiException.tooLarge("error.image.tooManyPixels");
            }
            ImageReadParam param = reader.getDefaultReadParam();
            int step = Math.max(1, (int) (target.ratio(width, height, image.orientation()) / 2));
            // Reads at least one pixel even when the short side is smaller than the step.
            param.setSourceSubsampling(Math.min(step, width), Math.min(step, height), 0, 0);
            return reader.read(0, param);
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // On broken files ImageIO also throws unchecked exceptions, not only IOException.
            throw ApiException.unsupportedImage(UNREADABLE);
        } finally {
            reader.dispose();
        }
    }
}
