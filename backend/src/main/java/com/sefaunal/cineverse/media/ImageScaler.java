package com.sefaunal.cineverse.media;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Scales an image down, turns it upright and re-encodes it: avatars and thumbnails. */
final class ImageScaler {

    private static final float JPEG_QUALITY = 0.86f;

    private ImageScaler() {
    }

    /** The largest size of the upright image. Smaller images are never enlarged. */
    record Bounds(int width, int height) {

        /** How many times larger than these bounds the source is; 1 or less when it fits. */
        double ratio(int sourceWidth, int sourceHeight, int orientation) {
            boolean sideways = isSideways(orientation);
            return Math.max((double) (sideways ? sourceHeight : sourceWidth) / width,
                    (double) (sideways ? sourceWidth : sourceHeight) / height);
        }
    }

    static CleanImage scale(BufferedImage source, int orientation, Bounds bounds) throws IOException {
        BufferedImage image = draw(source, orientation, bounds);
        // Transparency is kept when there is any; otherwise a poster from a PNG becomes a much smaller JPEG.
        boolean transparent = hasTransparentPixel(image);
        ImageFormat format = transparent ? ImageFormat.PNG : ImageFormat.JPEG;
        return new CleanImage(format, encode(transparent ? image : withoutAlpha(image), format), Exif.NORMAL);
    }

    private static byte[] encode(BufferedImage image, ImageFormat format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName(format.name()).next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (format == ImageFormat.JPEG) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static BufferedImage draw(BufferedImage source, int orientation, Bounds bounds) {
        BufferedImage current = source;
        // Shrinking a lot in one step skips pixels and leaves jagged edges, so halve it first.
        while (bounds.ratio(current.getWidth(), current.getHeight(), orientation) >= 2) {
            current = transform(current, Math.max(1, current.getWidth() / 2), Math.max(1, current.getHeight() / 2), Exif.NORMAL);
        }
        int width = current.getWidth();
        int height = current.getHeight();
        double scale = 1 / Math.max(1, bounds.ratio(width, height, orientation));
        boolean sideways = isSideways(orientation);
        int targetWidth = Math.max(1, (int) Math.round((sideways ? height : width) * scale));
        int targetHeight = Math.max(1, (int) Math.round((sideways ? width : height) * scale));
        return transform(current, targetWidth, targetHeight, orientation);
    }

    private static BufferedImage transform(BufferedImage source, int targetWidth, int targetHeight, int orientation) {
        int width = source.getWidth();
        int height = source.getHeight();
        boolean sideways = isSideways(orientation);
        BufferedImage target = new BufferedImage(targetWidth, targetHeight, source.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        AffineTransform transform = AffineTransform.getScaleInstance(
                targetWidth / (double) (sideways ? height : width), targetHeight / (double) (sideways ? width : height));
        transform.concatenate(upright(orientation, width, height));
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, transform, null);
        graphics.dispose();
        return target;
    }

    private static boolean hasTransparentPixel(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) {
            return false;
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                // Interpolation can leave values just below 255 even in an opaque image.
                if (image.getRGB(x, y) >>> 24 < 250) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BufferedImage withoutAlpha(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) {
            return image;
        }
        BufferedImage opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = opaque.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return opaque;
    }

    private static boolean isSideways(int orientation) {
        return orientation >= 5;
    }

    /** Applies the EXIF orientation: moves a source point (x, y) to its place in the upright image. */
    private static AffineTransform upright(int orientation, int w, int h) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
    }
}
