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

/** Avatarı küçültüp yönünü düzelterek yeniden kodlar. */
final class AvatarEncoder {

    static final int MAX_SIZE = 512;
    private static final float JPEG_QUALITY = 0.88f;

    private AvatarEncoder() {
    }

    static CleanImage encode(BufferedImage source, int orientation) throws IOException {
        BufferedImage image = draw(source, orientation);
        ImageFormat format = image.getColorModel().hasAlpha() ? ImageFormat.PNG : ImageFormat.JPEG;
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
        return new CleanImage(format, out.toByteArray(), Exif.NORMAL);
    }

    private static BufferedImage draw(BufferedImage source, int orientation) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1, (double) MAX_SIZE / Math.max(width, height));
        boolean sideways = orientation >= 5;
        int targetWidth = Math.max(1, (int) Math.round((sideways ? height : width) * scale));
        int targetHeight = Math.max(1, (int) Math.round((sideways ? width : height) * scale));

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

    /** EXIF yönünü uygulayan dönüşüm: kaynak (x, y) noktasını dik görüntüdeki yerine taşır. */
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
