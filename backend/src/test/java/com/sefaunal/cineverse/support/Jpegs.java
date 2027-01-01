package com.sefaunal.cineverse.support;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.CRC32;

/** Builds and inspects JPEG (and PNG) files at marker level: scans, metadata, EXIF orientation. */
public final class Jpegs {

    /** Every piece of private data planted in a file starts with this. */
    public static final String SECRET = "GIZL";
    private static final int SOS = 0xDA;

    private Jpegs() {
    }

    /** A marker with everything up to the next one; for SOS that includes the compressed data. */
    private record Segment(int marker, byte[] bytes) {
    }

    private static List<Segment> segments(byte[] jpeg) {
        List<Segment> segments = new ArrayList<>();
        int pos = 2;
        while (pos < jpeg.length) {
            int marker = jpeg[pos + 1] & 0xff;
            if (marker == 0xD9) {
                segments.add(new Segment(marker, Arrays.copyOfRange(jpeg, pos, pos + 2)));
                return segments;
            }
            int end = pos + 2 + ((jpeg[pos + 2] & 0xff) << 8 | jpeg[pos + 3] & 0xff);
            if (marker == SOS) {
                while (!((jpeg[end] & 0xff) == 0xff && jpeg[end + 1] != 0 && (jpeg[end + 1] & 0xf8) != 0xd0)) {
                    end++;
                }
            }
            segments.add(new Segment(marker, Arrays.copyOfRange(jpeg, pos, end)));
            pos = end;
        }
        throw new IllegalArgumentException("no end marker");
    }

    private static byte[] join(List<Segment> segments) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[]{(byte) 0xff, (byte) 0xd8});
        segments.forEach(s -> out.writeBytes(s.bytes()));
        return out.toByteArray();
    }

    public static byte[] progressive(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    public static int scanCount(byte[] jpeg) {
        return (int) segments(jpeg).stream().filter(s -> s.marker() == SOS).count();
    }

    /**
     * Repeats the last scan until there are {@code scans} of them.
     *
     * @param fill legal 0xFF padding bytes in front of each added marker
     */
    public static byte[] withScans(byte[] progressive, int scans, int fill) {
        List<Segment> segments = new ArrayList<>(segments(progressive));
        Segment last = segments.stream().filter(s -> s.marker() == SOS).reduce((a, b) -> b).orElseThrow();
        byte[] padded = new byte[fill + last.bytes().length];
        Arrays.fill(padded, 0, fill, (byte) 0xff);
        System.arraycopy(last.bytes(), 0, padded, fill, last.bytes().length);
        for (int missing = scans - scanCount(progressive); missing > 0; missing--) {
            segments.add(segments.size() - 1, new Segment(SOS, padded));
        }
        return join(segments);
    }

    private static byte[] insert(byte[] jpeg, int marker, byte[] payload) {
        ByteBuffer segment = ByteBuffer.allocate(payload.length + 4)
                .put((byte) 0xff).put((byte) marker).putShort((short) (payload.length + 2)).put(payload);
        List<Segment> segments = new ArrayList<>(segments(jpeg));
        segments.addFirst(new Segment(marker, segment.array()));
        return join(segments);
    }

    /** An EXIF block whose embedded "thumbnail" is full of start-of-scan markers. */
    public static byte[] withScanMarkersInsideExif(byte[] jpeg, int count) {
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        payload.writeBytes(concat("Exif\0\0", exif(1)));
        for (int i = 0; i < count; i++) {
            payload.writeBytes(new byte[]{(byte) 0xff, (byte) SOS, 0, 2, 0, 0});
        }
        return insert(jpeg, 0xE1, payload.toByteArray());
    }

    /** EXIF with GPS and the given orientation, XMP, IPTC, a comment, and data after the end of the image. */
    public static byte[] withPrivateData(byte[] jpeg, int orientation) {
        byte[] result = insert(jpeg, 0xFE, bytes(SECRET + " comment"));
        result = insert(result, 0xED, bytes("Photoshop 3.0\0" + SECRET + " iptc"));
        result = insert(result, 0xE1, bytes("http://ns.adobe.com/xap/1.0/\0<x>" + SECRET + "</x>"));
        result = insert(result, 0xE1, concat("Exif\0\0", exif(orientation)));
        return concat(result, bytes(SECRET + " appended file"));
    }

    /** The color model is only declared by the Adobe marker: losing it changes every color. */
    public static byte[] rgbByAdobeMarker(byte[] jpeg) {
        List<Segment> segments = new ArrayList<>(segments(jpeg));
        segments.removeIf(s -> s.marker() == 0xE0);
        return insert(join(segments), 0xEE, concat(bytes("Adobe"), new byte[]{0, 100, 0, 0, 0, 0, 0}));
    }

    public static byte[] withoutAdobeMarker(byte[] jpeg) {
        List<Segment> segments = new ArrayList<>(segments(jpeg));
        segments.removeIf(s -> s.marker() == 0xEE);
        return join(segments);
    }

    private static byte[] exif(int orientation) {
        // IFD0 with three entries at 8, description at 50, GPS IFD with two entries at 64, latitude at 94.
        ByteBuffer b = ByteBuffer.allocate(118).order(ByteOrder.LITTLE_ENDIAN);
        b.put(bytes("II")).putShort((short) 42).putInt(8);
        b.putShort((short) 3);
        entry(b, 0x010E, 2, 14, 50);
        entry(b, 0x0112, 3, 1, orientation);
        entry(b, 0x8825, 4, 1, 64);
        b.putInt(0);
        b.put(bytes(SECRET + " caption.."), 0, 14);
        b.putShort((short) 2);
        entry(b, 1, 2, 2, 'N');
        entry(b, 2, 5, 3, 94);
        b.putInt(0);
        for (int i = 0; i < 3; i++) {
            b.put(bytes(SECRET)).putInt(1);
        }
        return b.array();
    }

    private static void entry(ByteBuffer b, int tag, int type, int count, int value) {
        b.putShort((short) tag).putShort((short) type).putInt(count).putInt(value);
    }

    /** Orientation a viewer would apply; 1 when the file has none. */
    public static int orientation(byte[] image) {
        ByteBuffer tiff = tiff(image);
        if (tiff == null) {
            return 1;
        }
        int ifd = tiff.getInt(4);
        for (int i = 0; i < tiff.getShort(ifd); i++) {
            int entry = ifd + 2 + i * 12;
            if ((tiff.getShort(entry) & 0xffff) == 0x0112) {
                return tiff.getShort(entry + 8);
            }
        }
        return 1;
    }

    public static Set<Integer> exifTags(byte[] image) {
        Set<Integer> tags = new TreeSet<>();
        ByteBuffer tiff = tiff(image);
        if (tiff != null) {
            int ifd = tiff.getInt(4);
            for (int i = 0; i < tiff.getShort(ifd); i++) {
                tags.add(tiff.getShort(ifd + 2 + i * 12) & 0xffff);
            }
        }
        return tags;
    }

    private static ByteBuffer tiff(byte[] image) {
        if (!Images.isJpeg(image)) {
            return null;
        }
        for (Segment s : segments(image)) {
            if (s.marker() == 0xE1 && new String(s.bytes(), 4, 6, StandardCharsets.ISO_8859_1).equals("Exif\0\0")) {
                ByteBuffer tiff = ByteBuffer.wrap(Arrays.copyOfRange(s.bytes(), 10, s.bytes().length));
                return tiff.order(tiff.get(0) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            }
        }
        return null;
    }

    /** The picture as a browser shows it, with the EXIF orientation applied. */
    public static BufferedImage asDisplayed(byte[] file) {
        BufferedImage src = Images.decode(file);
        int orientation = orientation(file);
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage out = new BufferedImage(orientation > 4 ? h : w, orientation > 4 ? w : h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < out.getHeight(); y++) {
            for (int x = 0; x < out.getWidth(); x++) {
                out.setRGB(x, y, switch (orientation) {
                    case 2 -> src.getRGB(w - 1 - x, y);
                    case 3 -> src.getRGB(w - 1 - x, h - 1 - y);
                    case 4 -> src.getRGB(x, h - 1 - y);
                    case 5 -> src.getRGB(y, x);
                    case 6 -> src.getRGB(y, h - 1 - x);
                    case 7 -> src.getRGB(w - 1 - y, h - 1 - x);
                    case 8 -> src.getRGB(w - 1 - y, x);
                    default -> src.getRGB(x, y);
                });
            }
        }
        return out;
    }

    // --- PNG ----------------------------------------------------------------------------------

    /** Text and EXIF chunks plus data after the end of the image. */
    public static byte[] pngWithPrivateData(byte[] png) {
        int afterHeader = 33;
        return concat(Arrays.copyOf(png, afterHeader),
                chunk("tEXt", bytes("Comment\0" + SECRET + " text")),
                chunk("eXIf", exif(1)),
                Arrays.copyOfRange(png, afterHeader, png.length),
                bytes(SECRET + " appended file"));
    }

    private static byte[] chunk(String type, byte[] data) {
        byte[] body = concat(bytes(type), data);
        CRC32 crc = new CRC32();
        crc.update(body);
        return concat(ByteBuffer.allocate(4).putInt(data.length).array(), body,
                ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] concat(String first, byte[] second) {
        return concat(bytes(first), second);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
