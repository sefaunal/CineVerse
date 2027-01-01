package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Upload and delivery rules, exercised through the actor photo (the simplest multipart endpoint). */
class ImageApiTest extends ApiTest {

    private static final String UUID_NAME =
            "/media/images/[0-9a-f]{8}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{12}\\.";

    private Response upload(String filename, String contentType, byte[] content) {
        return admin.post("/admin/actors", Multipart.data(map("name", "Ada", "gender", "FEMALE"))
                .part("image", filename, contentType, content));
    }

    private static String photoUrl(Response response) {
        return response.expect(201).json().path("photoUrl").asString();
    }

    private void assertRejected(Response response, int status) {
        response.problem(status);
        assertThat(anonymous.get("/actors").items()).isEmpty();
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void pngIsStoredUnderAServerGeneratedName() {
        String url = photoUrl(upload("holiday.png", "image/png", Images.png(TEAL)));
        assertThat(url).matches(UUID_NAME + "png");
        Response served = anonymous.get(url).expect(200);
        assertThat(served.header("Content-Type")).isEqualTo("image/png");
        assertThat(Images.isPng(served.body())).isTrue();
        assertThat(app.imageFiles()).containsExactly(app.imageFile(url));
    }

    @Test
    void jpegIsAccepted() {
        String url = photoUrl(upload("holiday.jpg", "image/jpeg", Images.jpeg(TEAL)));
        assertThat(url).matches(UUID_NAME + "jpe?g");
        Response served = anonymous.get(url).expect(200);
        assertThat(served.header("Content-Type")).isEqualTo("image/jpeg");
        assertThat(Images.isJpeg(served.body())).isTrue();
    }

    @Test
    void typeComesFromTheContentNotFromTheClient() {
        String url = photoUrl(upload("page.html", "text/html", Images.jpeg(TEAL)));
        assertThat(url).matches(UUID_NAME + "jpe?g");
        assertThat(anonymous.get(url).expect(200).header("Content-Type")).isEqualTo("image/jpeg");
    }

    @Test
    void missingContentTypeIsFine() {
        photoUrl(upload("x", null, Images.png(TEAL)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../evil.png", "/etc/evil.png", "..\\\\evil.png", "evil.jsp", "evil.png%00.html"})
    void clientFileNameIsNeverUsed(String filename) {
        String url = photoUrl(upload(filename, "image/png", Images.png(TEAL)));
        assertThat(url).matches(UUID_NAME + "png");
        assertThat(app.imageFiles()).containsExactly(app.imageFile(url));
        assertThat(app.dataDir().resolve("evil.png")).doesNotExist();
    }

    static Stream<Arguments> unsupportedFiles() {
        byte[] png = Images.png(TEAL);
        byte[] jpeg = Images.jpeg(TEAL);
        return Stream.of(
                arguments("text renamed to png", "just text, not a picture".getBytes(StandardCharsets.UTF_8)),
                arguments("html", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)),
                arguments("svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8)),
                arguments("gif", Images.encode(Images.solid(10, 10, TEAL), "gif")),
                arguments("bmp", Images.encode(Images.solid(10, 10, TEAL), "bmp")),
                arguments("png signature only", Arrays.copyOf(png, 8)),
                arguments("png header only", Arrays.copyOf(png, 33)),
                arguments("jpeg signature with garbage", new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1, 2, 3, 4, 5}),
                arguments("jpeg headers only", Arrays.copyOf(jpeg, 40)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsupportedFiles")
    void undecodableOrUnsupportedFilesAreRejected(String description, byte[] content) {
        assertRejected(upload("photo.png", "image/png", content), 415);
    }

    @Test
    void invalidPosterIsRejectedToo() {
        admin.post("/admin/movies", Multipart.data(movieData("Film", genre("Drama"), language("English")))
                .withImage("text".getBytes())).problem(415);
        assertThat(anonymous.get("/movies").items()).isEmpty();
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void filesOver15MegabytesAreTooLarge() {
        assertRejected(upload("big.png", "image/png", Images.padded(Images.png(TEAL), 15 * 1024 * 1024 + 1)), 413);
    }

    @Test
    void muchLargerFilesStillGetAProperAnswer() {
        assertRejected(upload("big.png", "image/png", Images.padded(Images.png(TEAL), 25 * 1024 * 1024)), 413);
    }

    @Test
    void filesJustBelowTheLimitAreAccepted() {
        photoUrl(upload("big.png", "image/png", Images.padded(Images.png(TEAL), 14_900_000)));
    }

    @Test
    void imagesOver40MegapixelsAreRejectedEvenWhenTheFileIsTiny() {
        byte[] bomb = Images.monochromePng(8000, 5001);
        assertThat(bomb.length).isLessThan(1_000_000);
        Response response = upload("bomb.png", "image/png", bomb);
        // The contract sets the limit but not which of the two codes applies.
        assertThat(response.status()).isIn(413, 415);
        assertRejected(response, response.status());
    }

    @Test
    void exactly40MegapixelsAreAccepted() {
        photoUrl(upload("large.png", "image/png", Images.monochromePng(8000, 5000)));
    }

    // --- delivery -----------------------------------------------------------------------------

    @Test
    void imagesAreCachedForeverAndNotSniffed() {
        Response served = anonymous.get(photoUrl(upload("a.png", "image/png", Images.png(TEAL)))).expect(200);
        assertThat(served.headers().allValues("Cache-Control")).hasSize(1);
        assertThat(served.header("Cache-Control").split("\\s*,\\s*"))
                .containsExactlyInAnyOrder("public", "max-age=31536000", "immutable");
        assertThat(served.headers().allValues("X-Content-Type-Options")).containsExactly("nosniff");
        assertThat(served.headers().firstValue("Pragma")).isEmpty();
        assertThat(served.setCookies()).as("a shared cache must not store a session").isEmpty();
    }

    @Test
    void missingImagesAreNotCachedForever() {
        Response missing = anonymous.get("/media/images/00000000-0000-0000-0000-000000000000.png").expect(404);
        assertThat(missing.header("Cache-Control")).doesNotContain("immutable", "31536000");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../secret.txt", "..%2Fsecret.txt", "%2e%2e/secret.txt", "%2e%2e%2fsecret.txt", "%252e%252e%252fsecret.txt",
            "..%5Csecret.txt", "./../secret.txt", "x/../../secret.txt", "..;/secret.txt", "%2Fetc%2Fpasswd",
            "../../../../../../../../etc/passwd", "..%00/secret.txt", "", "."})
    void filesOutsideTheImageFolderAreUnreachable(String path) throws IOException {
        // Creates the images folder and proves it is being served.
        anonymous.get(photoUrl(upload("a.png", "image/png", Images.png(TEAL)))).expect(200);
        Files.writeString(app.dataDir().resolve("secret.txt"), "TOP-SECRET");

        Response response = anonymous.get("/media/images/" + path);

        assertThat(response.status()).isBetween(400, 499);
        assertThat(response.text()).doesNotContain("TOP-SECRET", "root:");
    }
}
