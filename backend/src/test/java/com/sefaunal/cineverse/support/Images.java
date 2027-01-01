package com.sefaunal.cineverse.support;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;

public final class Images {

    private Images() {
    }

    public static byte[] png(Color color) {
        return encode(solid(60, 90, color), "png");
    }

    public static byte[] jpeg(Color color) {
        return encode(solid(60, 90, color), "jpg");
    }

    public static BufferedImage solid(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    /** One bit per pixel, so even huge dimensions stay tiny on the wire and in memory. */
    public static byte[] monochromePng(int width, int height) {
        return encode(new BufferedImage(width, height, BufferedImage.TYPE_BYTE_BINARY), "png");
    }

    public static byte[] encode(BufferedImage image, String format) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalArgumentException("no writer for " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static BufferedImage decode(byte[] file) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(file));
            if (image == null) {
                throw new AssertionError("not a decodable image");
            }
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Four differently colored quarters, so that every flip and rotation is visible. */
    public static BufferedImage quarters(int width, int height) {
        BufferedImage image = solid(width, height, new Color(0xd02020));
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x20a020));
        g.fillRect(width / 2, 0, width, height / 2);
        g.setColor(new Color(0x2020d0));
        g.fillRect(0, height / 2, width / 2, height);
        g.setColor(new Color(0xe0e0e0));
        g.fillRect(width / 2, height / 2, width, height);
        g.dispose();
        return image;
    }

    /** Still a decodable image: readers ignore bytes after the end marker. */
    public static byte[] padded(byte[] image, int length) {
        return Arrays.copyOf(image, length);
    }

    public static boolean isPng(byte[] b) {
        return b.length > 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    public static boolean isJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8;
    }
}
