package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiClient;
import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Jpegs;
import com.sefaunal.cineverse.support.Multipart;
import com.sefaunal.cineverse.support.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** What happens to the bytes of an accepted upload: privacy, orientation, size, and decoding limits. */
class UploadedImageTest extends ApiTest {

    private static final BufferedImage PICTURE = Images.quarters(160, 96);

    private Response uploadPhoto(byte[] image) {
        return admin.post("/admin/actors", Multipart.data(map("name", "Ada", "gender", "FEMALE")).withImage(image));
    }

    /** Uploads to the given place and returns the file as it is served. */
    private byte[] served(String place, byte[] image) {
        String url = switch (place) {
            case "avatar" -> loggedIn("alice").client().put("/me/avatar", Multipart.image(image)).expect(200)
                    .json().path("avatarUrl").asString();
            case "poster" -> admin.post("/admin/movies", Multipart.data(movieData("Film", genre("Drama"),
                    language("English"))).withImage(image)).expect(201).json().path("posterUrl").asString();
            default -> uploadPhoto(image).expect(201).json().path("photoUrl").asString();
        };
        return anonymous.get(url).expect(200).body();
    }

    private static void assertNoPrivateData(byte[] file) {
        assertThat(new String(file, StandardCharsets.ISO_8859_1)).doesNotContain(Jpegs.SECRET);
        assertThat(Jpegs.exifTags(file)).as("GPS and everything else but the orientation").isSubsetOf(0x0112);
    }

    /** Compares the middle of each quarter; compression and scaling only move colors slightly. */
    private static void assertSamePicture(BufferedImage actual, BufferedImage expected) {
        double ratio = (double) expected.getWidth() / expected.getHeight();
        assertThat((double) actual.getWidth() / actual.getHeight()).isCloseTo(ratio, within(ratio * 0.02));
        for (int q = 0; q < 4; q++) {
            int a = actual.getRGB(actual.getWidth() * (1 + 2 * (q % 2)) / 4, actual.getHeight() * (1 + 2 * (q / 2)) / 4);
            int e = expected.getRGB(expected.getWidth() * (1 + 2 * (q % 2)) / 4, expected.getHeight() * (1 + 2 * (q / 2)) / 4);
            for (int shift : List.of(0, 8, 16)) {
                assertThat(a >> shift & 0xff).as("quarter %d: %06x instead of %06x", q, a & 0xffffff, e & 0xffffff)
                        .isCloseTo(e >> shift & 0xff, within(16));
            }
        }
    }

    private static void assertSamePixels(byte[] actual, byte[] expected) {
        BufferedImage a = Images.decode(actual);
        BufferedImage e = Images.decode(expected);
        assertThat(List.of(a.getWidth(), a.getHeight())).isEqualTo(List.of(e.getWidth(), e.getHeight()));
        assertThat(a.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth()))
                .isEqualTo(e.getRGB(0, 0, e.getWidth(), e.getHeight(), null, 0, e.getWidth()));
    }

    // --- metadata and orientation -------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"poster,1", "poster,2", "poster,3", "poster,4", "poster,5", "poster,6", "poster,7", "poster,8",
            "photo,1", "photo,6", "photo,8",
            "avatar,1", "avatar,2", "avatar,3", "avatar,4", "avatar,5", "avatar,6", "avatar,7", "avatar,8"})
    void jpegLosesPrivateDataButKeepsItsOrientation(String place, int orientation) {
        byte[] original = Jpegs.withPrivateData(Images.encode(PICTURE, "jpg"), orientation);
        assertThat(Jpegs.orientation(original)).isEqualTo(orientation);

        byte[] file = served(place, original);

        assertNoPrivateData(file);
        assertSamePicture(Jpegs.asDisplayed(file), Jpegs.asDisplayed(original));
    }

    @ParameterizedTest
    @ValueSource(strings = {"poster", "photo", "avatar"})
    void pngLosesPrivateData(String place) {
        byte[] original = Jpegs.pngWithPrivateData(Images.encode(PICTURE, "png"));
        byte[] file = served(place, original);
        assertNoPrivateData(file);
        assertSamePicture(Jpegs.asDisplayed(file), PICTURE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"poster", "photo"})
    void cleaningDoesNotTouchThePixels(String place) {
        byte[] jpeg = Jpegs.withPrivateData(Images.encode(PICTURE, "jpg"), 1);
        assertSamePixels(served(place, jpeg), jpeg);
    }

    @Test
    void cleaningDoesNotTouchThePixelsOfProgressiveOrPngFiles() {
        byte[] progressive = Jpegs.withPrivateData(Jpegs.progressive(PICTURE), 1);
        assertSamePixels(served("photo", progressive), progressive);
        byte[] png = Jpegs.pngWithPrivateData(Images.encode(PICTURE, "png"));
        assertSamePixels(served("poster", png), png);
    }

    @Test
    void transparencySurvives() {
        BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(5, 5, 0x80ff0000);
        byte[] png = Images.encode(image, "png");
        assertSamePixels(served("photo", png), png);
    }

    @Test
    void colorInformationIsNotMistakenForPrivateData() {
        byte[] jpeg = Jpegs.rgbByAdobeMarker(Images.encode(PICTURE, "jpg"));
        assertThat(Images.decode(jpeg).getRGB(10, 10))
                .as("the marker matters").isNotEqualTo(Images.decode(Jpegs.withoutAdobeMarker(jpeg)).getRGB(10, 10));
        assertSamePixels(served("photo", jpeg), jpeg);
    }

    // --- avatar size --------------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"1600,900,512,288", "900,1600,288,512", "513,513,512,512", "512,512,512,512", "60,90,60,90"})
    void avatarsAreAtMost512PixelsAndNeverEnlarged(int width, int height, int expectedWidth, int expectedHeight) {
        for (String format : List.of("png", "jpg")) {
            ApiClient client = loggedIn("user-" + format).client();
            BufferedImage source = Images.quarters(width, height);
            String url = client.put("/me/avatar", Multipart.image(Images.encode(source, format))).expect(200)
                    .json().path("avatarUrl").asString();
            BufferedImage avatar = Jpegs.asDisplayed(anonymous.get(url).expect(200).body());
            assertThat(avatar.getWidth()).isCloseTo(expectedWidth, within(1)).isLessThanOrEqualTo(512);
            assertThat(avatar.getHeight()).isCloseTo(expectedHeight, within(1)).isLessThanOrEqualTo(512);
            assertSamePicture(avatar, source);
        }
    }

    @Test
    void extremelyNarrowAvatarsWork() {
        BufferedImage avatar = Images.decode(served("avatar", Images.encode(Images.solid(3000, 1, TEAL), "png")));
        assertThat(avatar.getWidth()).isLessThanOrEqualTo(512);
        assertThat(avatar.getHeight()).isEqualTo(1);
    }

    @Test
    void postersKeepTheirSize() {
        BufferedImage poster = Images.decode(served("poster", Images.encode(Images.quarters(1000, 1500), "jpg")));
        assertThat(List.of(poster.getWidth(), poster.getHeight())).containsExactly(1000, 1500);
    }

    // --- scans --------------------------------------------------------------------------------

    @Test
    void ordinaryProgressiveJpegsAreAccepted() {
        byte[] jpeg = Jpegs.progressive(PICTURE);
        assertThat(Jpegs.scanCount(jpeg)).isBetween(5, 15);
        uploadPhoto(jpeg).expect(201);
    }

    @ParameterizedTest
    @CsvSource({"21,0", "300,0", "25,1", "25,3"})
    void jpegsWithMoreThan20ScansAreRejected(int scans, int fillBytes) {
        byte[] jpeg = Jpegs.withScans(Jpegs.progressive(PICTURE), scans, fillBytes);
        uploadPhoto(jpeg).problem(415);
        loggedIn("alice").client().put("/me/avatar", Multipart.image(jpeg)).problem(415);
        assertThat(app.imageFiles()).isEmpty();
    }

    @Test
    void twentyScansAreStillAccepted() {
        byte[] jpeg = Jpegs.withScans(Jpegs.progressive(PICTURE), 20, 0);
        assertThat(Jpegs.scanCount(jpeg)).isEqualTo(20);
        uploadPhoto(jpeg).expect(201);
    }

    @Test
    void scanMarkersInsideMetadataAreNotCounted() {
        uploadPhoto(Jpegs.withScanMarkersInsideExif(Images.encode(PICTURE, "jpg"), 200)).expect(201);
    }

    // --- load ---------------------------------------------------------------------------------

    @Test
    void manyUploadsAtOnceEitherSucceedOrAskToRetry() throws Exception {
        byte[] image = Images.monochromePng(6000, 6000);
        List<Callable<Response>> uploads = range(16).stream().map(i -> {
            ApiClient client = loggedIn("user" + i).client();
            client.csrfToken();
            return (Callable<Response>) () -> client.put("/me/avatar", Multipart.image(image));
        }).toList();

        List<Response> responses = concurrently(uploads);

        assertThat(responses).filteredOn(r -> r.status() == 200).isNotEmpty();
        assertThat(responses).filteredOn(r -> r.status() != 200).allSatisfy(r -> {
            r.problem(503);
            assertThat(r.header("Retry-After")).matches("\\d+");
        });
        assertThat(app.imageFiles()).hasSize((int) responses.stream().filter(r -> r.status() == 200).count());
    }
}
