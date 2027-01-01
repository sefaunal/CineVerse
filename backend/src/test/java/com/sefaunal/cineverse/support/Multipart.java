package com.sefaunal.cineverse.support;

import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Minimal multipart/form-data body, with full control over the headers a client may forge. */
public final class Multipart {

    private static final String BOUNDARY = "----cineverse-test-boundary-7d93b1";
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    public static Multipart data(Object json) {
        return new Multipart().part("data", null, "application/json", JsonMapper.shared().writeValueAsBytes(json));
    }

    public static Multipart image(byte[] content) {
        return new Multipart().withImage(content);
    }

    public Multipart withImage(byte[] content) {
        return part("image", "poster.png", "image/png", content);
    }

    public Multipart part(String name, String filename, String contentType, byte[] content) {
        String head = "--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"" + name + "\""
                + (filename == null ? "" : "; filename=\"" + filename + "\"") + "\r\n"
                + (contentType == null ? "" : "Content-Type: " + contentType + "\r\n") + "\r\n";
        out.writeBytes(head.getBytes(StandardCharsets.UTF_8));
        out.writeBytes(content);
        out.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        return this;
    }

    String contentType() {
        return "multipart/form-data; boundary=" + BOUNDARY;
    }

    byte[] toBytes() {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        all.writeBytes(out.toByteArray());
        all.writeBytes(("--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return all.toByteArray();
    }
}
