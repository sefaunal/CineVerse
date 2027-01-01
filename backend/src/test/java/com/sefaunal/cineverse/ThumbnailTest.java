package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Jpegs;
import com.sefaunal.cineverse.support.Multipart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The small version of posters and actor photos that lists use. */
class ThumbnailTest extends ApiTest {

    private static final Map<String, Object> ACTOR = map("name", "Ada", "gender", "FEMALE");

    private JsonNode actorWith(byte[] photo) {
        return admin.post("/admin/actors", Multipart.data(ACTOR).withImage(photo)).expect(201).json();
    }

    private BufferedImage shown(String url) {
        return Jpegs.asDisplayed(anonymous.get(url).expect(200).body());
    }

    private static void assertQuartersLike(BufferedImage actual, BufferedImage expected) {
        for (int q = 0; q < 4; q++) {
            Color a = new Color(actual.getRGB(actual.getWidth() * (1 + 2 * (q % 2)) / 4, actual.getHeight() * (1 + 2 * (q / 2)) / 4));
            Color e = new Color(expected.getRGB(expected.getWidth() * (1 + 2 * (q % 2)) / 4, expected.getHeight() * (1 + 2 * (q / 2)) / 4));
            assertThat(List.of(a.getRed() - e.getRed(), a.getGreen() - e.getGreen(), a.getBlue() - e.getBlue()))
                    .as("quarter %d: %s instead of %s", q, a, e).allSatisfy(difference -> assertThat(difference).isBetween(-16, 16));
        }
    }

    @ParameterizedTest
    @CsvSource({"1000,1500,480,720", "1500,1000,480,320", "481,1000,480,998", "3000,20,480,3"})
    void largeImagesGetASmallVersionWithTheSameShape(int width, int height, int expectedWidth, int expectedHeight) {
        for (String format : List.of("jpg", "png")) {
            JsonNode actor = admin.post("/admin/actors", Multipart.data(with(ACTOR, "name", "Ada " + format))
                    .withImage(Images.encode(Images.quarters(width, height), format))).expect(201).json();
            String thumbUrl = actor.path("photoThumbUrl").asString();
            assertThat(thumbUrl).startsWith("/media/images/").isNotEqualTo(actor.path("photoUrl").asString());

            BufferedImage thumb = shown(thumbUrl);
            assertThat(thumb.getWidth()).isEqualTo(expectedWidth);
            assertThat(thumb.getHeight()).isCloseTo(expectedHeight, within(1));
            assertThat(shown(actor.path("photoUrl").asString()).getWidth()).as("original").isEqualTo(width);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void theSmallVersionIsUprightAndCarriesNoPrivateData(int orientation) {
        byte[] original = Jpegs.withPrivateData(Images.encode(Images.quarters(1200, 800), "jpg"), orientation);

        String url = actorWith(original).path("photoThumbUrl").asString();

        byte[] file = anonymous.get(url).expect(200).body();
        assertThat(new String(file, StandardCharsets.ISO_8859_1)).doesNotContain(Jpegs.SECRET);
        BufferedImage expected = Jpegs.asDisplayed(original);
        BufferedImage thumb = Jpegs.asDisplayed(file);
        assertThat(thumb.getWidth()).isEqualTo(480);
        assertThat(thumb.getHeight()).isCloseTo(480 * expected.getHeight() / expected.getWidth(), within(1));
        assertQuartersLike(thumb, expected);
    }

    @ParameterizedTest
    @CsvSource({"480,720", "80,120", "300,900", "1,1"})
    void smallImagesAreNotEnlarged(int width, int height) {
        JsonNode actor = actorWith(Images.encode(Images.quarters(width, height), "png"));
        BufferedImage thumb = shown(actor.path("photoThumbUrl").asString());
        assertThat(List.of(thumb.getWidth(), thumb.getHeight())).containsExactly(width, height);
    }

    @Test
    void transparencySurvivesInTheSmallVersion() {
        BufferedImage image = new BufferedImage(1000, 1000, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 500; y++) {
            for (int x = 0; x < 1000; x++) {
                image.setRGB(x, y, 0xff1f6f78);
            }
        }
        BufferedImage thumb = Images.decode(anonymous.get(
                actorWith(Images.encode(image, "png")).path("photoThumbUrl").asString()).expect(200).body());
        assertThat(thumb.getRGB(240, 100) >>> 24).as("opaque half").isEqualTo(255);
        assertThat(thumb.getRGB(240, 400) >>> 24).as("transparent half").isZero();
    }

    @Test
    void theSmallVersionIsServedLikeEveryImage() {
        String url = actorWith(Images.encode(Images.quarters(1000, 1500), "png")).path("photoThumbUrl").asString();
        var response = anonymous.get(url).expect(200);
        assertThat(response.header("Cache-Control")).contains("immutable");
        assertThat(response.header("Content-Type")).isEqualTo(Images.isPng(response.body()) ? "image/png" : "image/jpeg");
    }

    @Test
    void bothFilesFollowTheMovie() {
        byte[] large = Images.encode(Images.quarters(1000, 1500), "jpg");
        Map<String, Object> data = movieData("Film", genre("Drama"), language("English"));
        JsonNode first = admin.post("/admin/movies", Multipart.data(data).withImage(large)).expect(201).json();
        String id = first.path("id").asString();
        assertFiles(first, "posterUrl", "posterThumbUrl");
        assertThat(anonymous.get("/movies").items().getFirst().path("posterThumbUrl")).isEqualTo(first.path("posterThumbUrl"));

        JsonNode renamed = admin.put("/admin/movies/" + id, Multipart.data(with(data, "title", "New"))).expect(200).json();
        assertThat(renamed.path("posterThumbUrl")).isEqualTo(first.path("posterThumbUrl"));
        assertFiles(first, "posterUrl", "posterThumbUrl");

        JsonNode replaced = admin.put("/admin/movies/" + id, Multipart.data(data).withImage(large)).expect(200).json();
        assertThat(replaced.path("posterThumbUrl")).isNotEqualTo(first.path("posterThumbUrl"));
        assertFiles(replaced, "posterUrl", "posterThumbUrl");
        anonymous.get(first.path("posterThumbUrl").asString()).expect(404);

        createMovie(with(data, "title", "Taken"));
        int files = app.imageFiles().size();
        admin.put("/admin/movies/" + id, Multipart.data(with(data, "title", "Taken")).withImage(large)).problem(409);
        assertThat(app.imageFiles()).as("a refused update leaves nothing behind").hasSize(files);

        admin.delete("/admin/movies/" + id).expect(204);
        anonymous.get(replaced.path("posterUrl").asString()).expect(404);
        anonymous.get(replaced.path("posterThumbUrl").asString()).expect(404);
    }

    @Test
    void bothFilesFollowTheActor() {
        byte[] large = Images.encode(Images.quarters(1000, 1250), "png");
        JsonNode first = actorWith(large);
        String path = "/admin/actors/" + first.path("id").asString();
        JsonNode renamed = admin.put(path, Multipart.data(with(ACTOR, "name", "Ben"))).expect(200).json();
        assertThat(renamed.path("photoThumbUrl")).isEqualTo(first.path("photoThumbUrl"));

        JsonNode replaced = admin.put(path, Multipart.data(ACTOR).withImage(Images.png(TEAL))).expect(200).json();
        // A small photo may serve as its own small version.
        assertFiles(replaced, "photoUrl", "photoThumbUrl");

        admin.put(path, Multipart.data(ACTOR).withImage(large)).expect(200);
        admin.delete(path).expect(204);
        assertThat(app.imageFiles()).isEmpty();
    }

    /** Exactly the files the record refers to exist. */
    private static void assertFiles(JsonNode record, String... fields) {
        assertThat(app.imageFiles()).containsExactlyInAnyOrderElementsOf(List.of(fields).stream()
                .map(field -> app.imageFile(record.path(field).asString())).distinct().toList());
    }
}
