package com.sefaunal.cineverse.media;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Reads only the orientation tag (1-8) from EXIF data, and writes back nothing else. */
final class Exif {

    static final int NORMAL = 1;
    private static final int ORIENTATION_TAG = 0x0112;

    private Exif() {
    }

    /** @param tiff data starting with a TIFF header ("II" or "MM"); broken data counts as normal orientation */
    static int orientation(ByteBuffer tiff) {
        try {
            ByteBuffer data = tiff.slice();
            data.order(data.getShort(0) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            int directory = data.getInt(4);
            int entries = data.getShort(directory) & 0xFFFF;
            for (int i = 0; i < entries; i++) {
                int entry = directory + 2 + i * 12;
                if ((data.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
                    int value = data.getShort(entry + 8);
                    return value >= 1 && value <= 8 ? value : NORMAL;
                }
            }
        } catch (IndexOutOfBoundsException | BufferUnderflowException e) {
            return NORMAL;
        }
        return NORMAL;
    }

    static byte[] withOrientation(int orientation) {
        return ByteBuffer.allocate(26)
                .put(new byte[]{'M', 'M', 0, 42}).putInt(8)
                .putShort((short) 1)
                .putShort((short) ORIENTATION_TAG).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0)
                .putInt(0)
                .array();
    }
}
