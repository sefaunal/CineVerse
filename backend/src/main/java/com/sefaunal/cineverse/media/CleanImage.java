package com.sefaunal.cineverse.media;

import com.sefaunal.cineverse.common.ApiException;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Cleans a file without re-encoding its pixels: metadata such as the location, comments and anything appended to the
 * file are dropped; the colour profile and the orientation stay.
 */
record CleanImage(ImageFormat format, byte[] content, int orientation) {

    /** Every scan means decoding the whole image again; hundreds of them let a small file block the server. */
    private static final int MAX_JPEG_SCANS = 20;
    private static final byte[] EXIF_HEADER = {'E', 'x', 'i', 'f', 0, 0};
    private static final byte[] ICC_HEADER = "ICC_PROFILE\0".getBytes(StandardCharsets.US_ASCII);
    private static final int PNG_SIGNATURE_LENGTH = 8;
    /** The signature and the first chunk, IHDR (13 bytes of data, 12 of framing). */
    private static final int PNG_HEADER_END = PNG_SIGNATURE_LENGTH + 25;
    /** Chunks that define the picture and its colours; everything else is dropped. */
    private static final Set<String> PNG_CHUNKS = Set.of("IHDR", "PLTE", "IDAT", "tRNS", "gAMA", "cHRM", "sRGB", "iCCP",
            "sBIT", "cICP");

    static CleanImage of(byte[] content) {
        try {
            if (startsWith(content, 0, 0xFF, 0xD8, 0xFF)) {
                return jpeg(content);
            }
            if (startsWith(content, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
                return png(content);
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw ApiException.unsupportedImage(ImageDecoder.UNREADABLE);
        }
        throw ApiException.unsupportedImage("error.image.unsupported");
    }

    private static CleanImage jpeg(byte[] in) {
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        int orientation = Exif.NORMAL;
        int scans = 0;
        int position = 2;
        while (true) {
            while (position < in.length && (in[position] & 0xFF) != 0xFF) {
                position++;
            }
            while (position < in.length && (in[position] & 0xFF) == 0xFF) {
                position++;
            }
            if (position >= in.length || (in[position] & 0xFF) == 0xD9) {
                break;
            }
            int marker = in[position++] & 0xFF;
            if (marker == 0x00 || marker == 0x01 || marker >= 0xD0 && marker <= 0xD8) {
                continue;
            }
            int length = (in[position] & 0xFF) << 8 | in[position + 1] & 0xFF;
            int end = position + length;
            if (length < 2 || end > in.length) {
                throw new IllegalArgumentException("JPEG segment runs past the end of the file");
            }
            int data = position + 2;
            if (marker == 0xE1 && startsWith(in, data, EXIF_HEADER)) {
                orientation = Exif.orientation(ByteBuffer.wrap(in, data + EXIF_HEADER.length, end - data - EXIF_HEADER.length));
            }
            if (marker == 0xDA) {
                if (++scans > MAX_JPEG_SCANS) {
                    throw ApiException.unsupportedImage("error.image.tooManyScans");
                }
                end = endOfScan(in, end);
            }
            if (isJpegSegmentKept(marker, in, data)) {
                body.write(0xFF);
                body.write(marker);
                body.write(in, position, end - position);
            }
            position = end;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(body.size() + 64);
        out.write(0xFF);
        out.write(0xD8);
        if (orientation != Exif.NORMAL) {
            byte[] tiff = Exif.withOrientation(orientation);
            int length = 2 + EXIF_HEADER.length + tiff.length;
            out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length});
            out.writeBytes(EXIF_HEADER);
            out.writeBytes(tiff);
        }
        out.writeBytes(body.toByteArray());
        out.write(0xFF);
        out.write(0xD9);
        return new CleanImage(ImageFormat.JPEG, out.toByteArray(), orientation);
    }

    /** Drops comments and all application segments except APP0 (JFIF), the colour profile and APP14 (colour transform). */
    private static boolean isJpegSegmentKept(int marker, byte[] in, int data) {
        if (marker == 0xFE) {
            return false;
        }
        if (marker < 0xE0 || marker > 0xEF) {
            return true;
        }
        return marker == 0xE0 && startsWith(in, data, 'J', 'F', 'I', 'F', 0)
                || marker == 0xEE
                || marker == 0xE2 && startsWith(in, data, ICC_HEADER);
    }

    /** Inside compressed data, FF only appears as FF00 (escape) or FFD0-D7 (restart). */
    private static int endOfScan(byte[] in, int position) {
        for (int i = position; i + 1 < in.length; i++) {
            int next = in[i + 1] & 0xFF;
            if ((in[i] & 0xFF) == 0xFF && next != 0x00 && next != 0xFF && !(next >= 0xD0 && next <= 0xD7)) {
                return i;
            }
        }
        return in.length;
    }

    private static CleanImage png(byte[] in) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, PNG_SIGNATURE_LENGTH);
        ByteBuffer input = ByteBuffer.wrap(in);
        int orientation = Exif.NORMAL;
        int position = PNG_SIGNATURE_LENGTH;
        while (position < in.length) {
            int length = input.getInt(position);
            long end = position + 12L + length;
            if (length < 0 || end > in.length) {
                throw new IllegalArgumentException("PNG chunk runs past the end of the file");
            }
            String type = new String(in, position + 4, 4, StandardCharsets.ISO_8859_1);
            if (type.equals("IEND")) {
                break;
            }
            if (type.equals("eXIf")) {
                orientation = Exif.orientation(ByteBuffer.wrap(in, position + 8, length));
            } else if (PNG_CHUNKS.contains(type)) {
                out.write(in, position, (int) end - position);
            }
            position = (int) end;
        }
        writePngChunk(out, "IEND", new byte[0]);
        byte[] chunks = out.toByteArray();
        if (orientation == Exif.NORMAL || chunks.length < PNG_HEADER_END) {
            return new CleanImage(ImageFormat.PNG, chunks, orientation);
        }
        // Browsers only apply the orientation when it comes before the image data.
        ByteArrayOutputStream oriented = new ByteArrayOutputStream(chunks.length + 64);
        oriented.write(chunks, 0, PNG_HEADER_END);
        writePngChunk(oriented, "eXIf", Exif.withOrientation(orientation));
        oriented.write(chunks, PNG_HEADER_END, chunks.length - PNG_HEADER_END);
        return new CleanImage(ImageFormat.PNG, oriented.toByteArray(), orientation);
    }

    private static void writePngChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(name);
        out.writeBytes(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static boolean startsWith(byte[] in, int offset, byte[] signature) {
        return offset + signature.length <= in.length
                && Arrays.equals(in, offset, offset + signature.length, signature, 0, signature.length);
    }

    private static boolean startsWith(byte[] in, int offset, int... signature) {
        byte[] bytes = new byte[signature.length];
        for (int i = 0; i < signature.length; i++) {
            bytes[i] = (byte) signature[i];
        }
        return startsWith(in, offset, bytes);
    }
}
