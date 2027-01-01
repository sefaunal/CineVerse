package com.sefaunal.cineverse.media;

import java.awt.image.BufferedImage;

/**
 * Finds the dominant colour of a poster and derives readable page colours from it, one set for light and one for dark.
 * It does not average the poster, which would end up grey: pixels are grouped by hue and weighted by their chroma.
 */
public final class ThemeExtractor {

    private static final int HUE_BINS = 36;
    private static final int SAMPLES_PER_SIDE = 160;
    private static final double MIN_CHROMA = 0.04;
    /** Posters whose coloured pixels weigh less than this overall count as black and white. */
    private static final double MIN_COLORFULNESS = 0.006;
    private static final double TEXT_CONTRAST = 4.5;
    private static final double ACCENT_CONTRAST = 3.0;
    /** Above the minimum, so that body text stays comfortable on a coloured page. */
    private static final double BODY_CONTRAST = 6.0;
    private static final double LIGHT_MIN_LUMINANCE = 0.27;
    private static final double DARK_MAX_LUMINANCE = 0.05;

    private ThemeExtractor() {
    }

    public static Theme extract(BufferedImage image) {
        Hue[] bins = new Hue[HUE_BINS];
        for (int i = 0; i < HUE_BINS; i++) {
            bins[i] = new Hue();
        }
        long opaque = 0;
        int step = Math.max(1, Math.max(image.getWidth(), image.getHeight()) / SAMPLES_PER_SIDE);
        for (int y = 0; y < image.getHeight(); y += step) {
            for (int x = 0; x < image.getWidth(); x += step) {
                int argb = image.getRGB(x, y);
                if (argb >>> 24 < 128) {
                    continue;
                }
                opaque++;
                Oklch color = Oklch.ofRgb(argb);
                if (color.c() >= MIN_CHROMA) {
                    bins[(int) (color.h() / 360 * HUE_BINS) % HUE_BINS].add(color);
                }
            }
        }

        Hue[] clusters = new Hue[HUE_BINS];
        double total = 0;
        for (int i = 0; i < HUE_BINS; i++) {
            total += bins[i].weight;
            clusters[i] = bins[(i + HUE_BINS - 1) % HUE_BINS].plus(bins[i]).plus(bins[(i + 1) % HUE_BINS]);
        }
        if (opaque == 0 || total / opaque < MIN_COLORFULNESS) {
            return Theme.NEUTRAL;
        }

        Oklch dominant = heaviest(clusters, null, 0);
        Oklch second = heaviest(clusters, dominant, total * 0.05);
        return new Theme(light(dominant, second), dark(dominant, second));
    }

    /** @param away when given, only colours clearly different from it are considered */
    private static Oklch heaviest(Hue[] clusters, Oklch away, double minWeight) {
        Oklch best = null;
        double bestWeight = minWeight;
        for (Hue cluster : clusters) {
            if (cluster.weight > bestWeight) {
                Oklch color = cluster.average();
                if (away == null || hueDistance(color.h(), away.h()) >= 50) {
                    best = color;
                    bestWeight = cluster.weight;
                }
            }
        }
        return best;
    }

    /** The poster by day: its colour as a bright, saturated field with dark text. */
    private static Palette light(Oklch dominant, Oklch second) {
        // Dark colours hold little chroma; lifted into the light without more of it they would turn dusty.
        double vividness = dominant.l() < 0.5 ? 1.5 : 1.1;
        Oklch background = new Oklch(
                Math.clamp(dominant.l(), 0.7, 0.88), Math.clamp(dominant.c() * vividness, 0.09, 0.17), dominant.h());
        while (luminance(background.toRgb()) < LIGHT_MIN_LUMINANCE
                || contrast(background.toRgb(), ink(background, false)) < BODY_CONTRAST) {
            background = background.withLightness(background.l() + 0.01);
        }
        // On a light page the accent has to be deep, and deep orange or yellow looks muddy.
        Oklch accent = second == null || second.h() >= 40 && second.h() <= 115 && !isYellow(dominant.h())
                ? new Oklch(0.44, 0.15, isYellow(dominant.h()) ? dominant.h() + 45 : dominant.h())
                : new Oklch(0.46, Math.max(second.c(), 0.14), second.h());
        return palette(background, accent, false);
    }

    /** The same poster by night: its colour deep and rich, with light text. */
    private static Palette dark(Oklch dominant, Oklch second) {
        // Dark yellow looks olive; a few degrees towards orange make it a warm brown.
        double hue = isYellow(dominant.h()) ? dominant.h() - 12 : dominant.h();
        Oklch background = new Oklch(
                Math.clamp(dominant.l(), 0.25, 0.33), Math.clamp(dominant.c(), 0.065, 0.12), hue);
        while (luminance(background.toRgb()) > DARK_MAX_LUMINANCE) {
            background = background.withLightness(background.l() - 0.01);
        }
        Oklch accent = second == null
                ? new Oklch(0.76, 0.15, companionHue(dominant.h()))
                : new Oklch(0.76, Math.max(second.c(), 0.13), second.h());
        return palette(background, accent, true);
    }

    private static Palette palette(Oklch background, Oklch accent, boolean dark) {
        int bg = background.toRgb();
        // Black reaches the contrast on every light page and white on every dark one, so this always ends in time.
        while (contrast(bg, accent.toRgb()) < ACCENT_CONTRAST) {
            accent = accent.withLightness(accent.l() + (dark ? 0.01 : -0.01));
        }
        boolean lightText = contrast(accent.toRgb(), ink(accent, true)) >= contrast(accent.toRgb(), ink(accent, false));
        return new Palette(hex(bg), hex(ink(background, dark)), hex(accent.toRgb()), hex(ink(accent, lightText)));
    }

    /** Light or dark text with a hint of the colour it stands on, moved towards white or black until it is readable. */
    private static int ink(Oklch surface, boolean light) {
        Oklch ink = light ? new Oklch(0.96, 0.025, surface.h()) : new Oklch(0.2, 0.045, surface.h());
        while (contrast(surface.toRgb(), ink.toRgb()) < TEXT_CONTRAST && ink.l() > 0 && ink.l() < 1) {
            ink = ink.withLightness(Math.clamp(ink.l() + (light ? 0.01 : -0.02), 0.0, 1.0));
        }
        return ink.toRgb();
    }

    static double contrast(int first, int second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(int rgb) {
        return 0.2126 * Oklch.toLinear(rgb >> 16 & 0xFF)
                + 0.7152 * Oklch.toLinear(rgb >> 8 & 0xFF)
                + 0.0722 * Oklch.toLinear(rgb & 0xFF);
    }

    private static boolean isYellow(double hue) {
        return hue >= 75 && hue <= 115;
    }

    /** Accent for dark pages of a single-coloured poster: green on yellow, gold on warm hues, coral on cool ones. */
    private static double companionHue(double hue) {
        if (isYellow(hue)) {
            return 140;
        }
        return hue < 60 || hue >= 330 ? 80 : 40;
    }

    private static double hueDistance(double first, double second) {
        double distance = Math.abs(first - second) % 360;
        return Math.min(distance, 360 - distance);
    }

    private static String hex(int rgb) {
        return String.format("#%06x", rgb);
    }

    /** Sum of pixels with a similar hue, weighted by chroma. */
    private static final class Hue {

        private double weight;
        private double l;
        private double a;
        private double b;

        void add(Oklch color) {
            double w = color.c();
            weight += w;
            l += color.l() * w;
            a += color.a() * w;
            b += color.b() * w;
        }

        Hue plus(Hue other) {
            Hue sum = new Hue();
            sum.weight = weight + other.weight;
            sum.l = l + other.l;
            sum.a = a + other.a;
            sum.b = b + other.b;
            return sum;
        }

        Oklch average() {
            return Oklch.ofLab(l / weight, a / weight, b / weight);
        }
    }
}
