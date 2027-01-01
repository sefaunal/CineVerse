package com.sefaunal.cineverse;

import com.sefaunal.cineverse.support.ApiTest;
import com.sefaunal.cineverse.support.Images;
import com.sefaunal.cineverse.support.Multipart;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PosterThemeTest extends ApiTest {

    static Stream<Arguments> posters() {
        Stream<Arguments> solids = Stream.of(0xffffff, 0x000000, 0x808080, 0x777777, 0x757575, 0x5a5a5a, 0xa0a0a0,
                        0xff0000, 0x00ff00, 0x0000ff, 0xffff00, 0x00ffff, 0xff00ff, 0xff8800, 0xc8324b, 0x1f6f78, 0x010101, 0xfefefe)
                .map(rgb -> arguments("solid #%06x".formatted(rgb), Images.solid(60, 90, new Color(rgb))));
        return Stream.concat(solids, Stream.of(
                arguments("white and black halves", halves(Color.WHITE, Color.BLACK)),
                arguments("red and green halves", halves(Color.RED, Color.GREEN)),
                arguments("yellow and white halves", halves(Color.YELLOW, Color.WHITE)),
                arguments("navy and orange halves", halves(new Color(0x10204a), Color.ORANGE)),
                arguments("gradient", gradient()),
                arguments("noise", noise(1)),
                arguments("other noise", noise(2)),
                arguments("fully transparent", new BufferedImage(60, 90, BufferedImage.TYPE_INT_ARGB)),
                arguments("grayscale", new BufferedImage(60, 90, BufferedImage.TYPE_BYTE_GRAY)),
                arguments("single pixel", Images.solid(1, 1, TEAL)),
                arguments("very wide", Images.solid(2000, 1, Color.PINK))));
    }

    private static BufferedImage halves(Color top, Color bottom) {
        BufferedImage image = Images.solid(60, 90, top);
        Graphics2D g = image.createGraphics();
        g.setColor(bottom);
        g.fillRect(0, 45, 60, 45);
        g.dispose();
        return image;
    }

    private static BufferedImage gradient() {
        BufferedImage image = new BufferedImage(60, 90, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(0x3b0a45), 60, 90, new Color(0xffd27f)));
        g.fillRect(0, 0, 60, 90);
        g.dispose();
        return image;
    }

    private static BufferedImage noise(long seed) {
        Random random = new Random(seed);
        BufferedImage image = new BufferedImage(60, 90, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 90; y++) {
            for (int x = 0; x < 60; x++) {
                image.setRGB(x, y, random.nextInt(0x1000000));
            }
        }
        return image;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("posters")
    void everyPosterGetsAReadableTheme(String description, BufferedImage poster) {
        JsonNode theme = admin.post("/admin/movies",
                        Multipart.data(movieData("Film", genre("Drama"), language("English")))
                                .withImage(Images.encode(poster, "png")))
                .expect(201).json().path("theme");

        assertThat(theme.propertyNames()).containsExactlyInAnyOrder("light", "dark");
        for (String mode : List.of("light", "dark")) {
            JsonNode palette = theme.path(mode);
            assertThat(palette.propertyNames()).as(mode).containsExactlyInAnyOrder("bg", "ink", "accent", "accentInk");
            palette.properties().forEach(color ->
                    assertThat(color.getValue().asString()).as("%s.%s", mode, color.getKey()).matches("#[0-9a-f]{6}"));
            assertThat(contrast(palette, "ink", "bg")).as("%s ink/bg in %s", mode, palette).isGreaterThanOrEqualTo(4.5);
            assertThat(contrast(palette, "accentInk", "accent")).as("%s accentInk/accent in %s", mode, palette)
                    .isGreaterThanOrEqualTo(4.5);
            assertThat(contrast(palette, "accent", "bg")).as("%s accent/bg in %s", mode, palette).isGreaterThanOrEqualTo(3);
        }
        assertThat(luminance(color(theme, "light", "bg"))).as("light.bg in %s", theme).isGreaterThanOrEqualTo(0.25);
        assertThat(luminance(color(theme, "dark", "bg"))).as("dark.bg in %s", theme).isLessThanOrEqualTo(0.06);
    }

    @ParameterizedTest
    @ValueSource(ints = {0xc81e1e, 0xe07000, 0xc8a000, 0x1e8c32, 0x1f6f78, 0x1e46c8, 0x6e28b4, 0xc81e8c})
    void bothPalettesKeepTheHueOfThePoster(int rgb) {
        Color poster = new Color(rgb);
        JsonNode theme = admin.post("/admin/movies",
                        Multipart.data(movieData("Film", genre("Drama"), language("English"))).withImage(Images.png(poster)))
                .expect(201).json().path("theme");
        for (String mode : List.of("light", "dark")) {
            Color background = color(theme, mode, "bg");
            double distance = Math.abs(hue(background) - hue(poster));
            assertThat(Math.min(distance, 1 - distance) * 360).as("hue of %s.bg in %s", mode, theme).isLessThanOrEqualTo(40);
            assertThat(background.getRed() == background.getGreen() && background.getGreen() == background.getBlue())
                    .as("%s.bg is gray in %s", mode, theme).isFalse();
        }
    }

    private static double hue(Color color) {
        return Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null)[0];
    }

    private static Color color(JsonNode theme, String mode, String name) {
        return Color.decode(theme.path(mode).path(name).asString());
    }

    /** WCAG 2 contrast ratio. */
    private static double contrast(JsonNode palette, String first, String second) {
        double a = luminance(Color.decode(palette.path(first).asString()));
        double b = luminance(Color.decode(palette.path(second).asString()));
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
