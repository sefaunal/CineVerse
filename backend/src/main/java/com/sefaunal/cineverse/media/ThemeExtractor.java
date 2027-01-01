package com.sefaunal.cineverse.media;

import java.awt.image.BufferedImage;

/**
 * Afişin baskın rengini bulur ve ondan okunaklı bir sayfa teması türetir. Ortalama renk alınmaz (afişler
 * ortalamada griye döner); pikseller renk açısına göre kümelenir ve doygunlukları kadar söz hakkı alır.
 */
public final class ThemeExtractor {

    private static final int HUE_BINS = 36;
    private static final int SAMPLES_PER_SIDE = 160;
    private static final double MIN_CHROMA = 0.04;
    /** Renkli piksellerin görsel genelindeki ağırlığı bundan azsa afiş siyah-beyaz sayılır. */
    private static final double MIN_COLORFULNESS = 0.006;
    private static final double TEXT_CONTRAST = 4.5;
    private static final double ACCENT_CONTRAST = 3.0;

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
        return derive(dominant, second);
    }

    /** @param away verilirse yalnızca ondan belirgin biçimde farklı renkler aranır */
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

    private static Theme derive(Oklch dominant, Oklch second) {
        Oklch background = new Oklch(
                Math.clamp(dominant.l(), 0.26, 0.88), Math.clamp(dominant.c() * 1.1, 0.06, 0.17), dominant.h());
        // Orta açıklıktaki zeminlerde ne açık ne koyu yazı rahat okunur; yakın olan uca doğru kaydırılır.
        double direction = background.l() < 0.64 ? -0.02 : 0.02;
        while (contrast(background.toRgb(), inkOn(background.toRgb(), background.h())) < 6) {
            background = new Oklch(background.l() + direction, background.c(), background.h());
        }
        int bg = background.toRgb();
        int ink = inkOn(bg, background.h());

        double accentHue = second != null ? second.h() : companionHue(background.h());
        double accentChroma = second != null ? Math.max(second.c(), 0.14) : 0.15;
        boolean darkBackground = luminance(ink) > luminance(bg);
        if (!darkBackground && isYellow(accentHue) && !isYellow(background.h())) {
            // Açık zeminde vurgu koyulaşır; koyu sarı çamur rengine döner. Zeminin kendi koyu tonu daha temizdir.
            accentHue = background.h();
            accentChroma = 0.15;
        }
        Oklch accentColor = new Oklch(darkBackground ? 0.74 : 0.46, accentChroma, accentHue);
        while (contrast(bg, accentColor.toRgb()) < ACCENT_CONTRAST && accentColor.l() > 0.05 && accentColor.l() < 0.98) {
            accentColor = new Oklch(accentColor.l() + (darkBackground ? 0.02 : -0.02), accentColor.c(), accentHue);
        }
        int accent = accentColor.toRgb();
        return new Theme(hex(bg), hex(ink), hex(accent), hex(inkOn(accent, accentHue)));
    }

    /**
     * Zeminin renginden hafifçe pay alan açık ya da koyu yazı rengi. Siyah ve beyazdan en az biri her zeminde
     * 4.5:1'i geçtiği için döngüler eşiğe mutlaka ulaşır.
     */
    private static int inkOn(int background, double hue) {
        int light = new Oklch(0.96, 0.025, hue).toRgb();
        int dark = new Oklch(0.2, 0.045, hue).toRgb();
        boolean useLight = contrast(background, light) >= contrast(background, dark);
        int ink = useLight ? light : dark;
        for (double l = useLight ? 0.96 : 0.2; contrast(background, ink) < TEXT_CONTRAST && l > 0 && l < 1; ) {
            l += useLight ? 0.01 : -0.02;
            ink = new Oklch(Math.clamp(l, 0.0, 1.0), 0.01, hue).toRgb();
        }
        if (contrast(background, ink) < TEXT_CONTRAST) {
            return contrast(background, 0xFFFFFF) >= contrast(background, 0) ? 0xFFFFFF : 0;
        }
        return ink;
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
        return hue >= 60 && hue <= 115;
    }

    /** Tek renkli afişlerde vurgu: sıcak zemine komşu ton, soğuk zemine mercan. */
    private static double companionHue(double hue) {
        boolean warm = hue < 110 || hue >= 330;
        return warm ? (hue + 45) % 360 : 40;
    }

    private static double hueDistance(double first, double second) {
        double distance = Math.abs(first - second) % 360;
        return Math.min(distance, 360 - distance);
    }

    private static String hex(int rgb) {
        return String.format("#%06x", rgb);
    }

    /** Yakın renk açısındaki piksellerin doygunlukla ağırlıklı toplamı. */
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
