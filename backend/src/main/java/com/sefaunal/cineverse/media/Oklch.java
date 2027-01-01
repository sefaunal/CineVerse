package com.sefaunal.cineverse.media;

/**
 * Perceptual colour space: the same lightness looks equally bright in every hue.
 *
 * @param l lightness, 0-1
 * @param c chroma, about 0-0.33 in sRGB
 * @param h hue in degrees
 */
record Oklch(double l, double c, double h) {

    static Oklch ofRgb(int rgb) {
        double r = toLinear(rgb >> 16 & 0xFF);
        double g = toLinear(rgb >> 8 & 0xFF);
        double b = toLinear(rgb & 0xFF);
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return ofLab(0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s);
    }

    static Oklch ofLab(double l, double a, double b) {
        return new Oklch(l, Math.hypot(a, b), (Math.toDegrees(Math.atan2(b, a)) + 360) % 360);
    }

    Oklch withLightness(double lightness) {
        return new Oklch(lightness, c, h);
    }

    double a() {
        return c * Math.cos(Math.toRadians(h));
    }

    double b() {
        return c * Math.sin(Math.toRadians(h));
    }

    /** For colours a screen cannot show, keeps lightness and hue and lowers the chroma. */
    int toRgb() {
        for (double chroma = c; chroma > 0; chroma -= 0.004) {
            double[] linear = new Oklch(l, chroma, h).toLinearRgb();
            if (inGamut(linear[0]) && inGamut(linear[1]) && inGamut(linear[2])) {
                return pack(linear);
            }
        }
        return pack(new Oklch(l, 0, h).toLinearRgb());
    }

    private double[] toLinearRgb() {
        double l3 = Math.pow(l + 0.3963377774 * a() + 0.2158037573 * b(), 3);
        double m3 = Math.pow(l - 0.1055613458 * a() - 0.0638541728 * b(), 3);
        double s3 = Math.pow(l - 0.0894841775 * a() - 1.2914855480 * b(), 3);
        return new double[]{
                4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3,
                -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3,
                -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3};
    }

    private static boolean inGamut(double value) {
        return value >= -0.0005 && value <= 1.0005;
    }

    private static int pack(double[] linear) {
        return toByte(linear[0]) << 16 | toByte(linear[1]) << 8 | toByte(linear[2]);
    }

    private static int toByte(double linear) {
        double value = Math.clamp(linear, 0.0, 1.0);
        double encoded = value <= 0.0031308 ? value * 12.92 : 1.055 * Math.pow(value, 1 / 2.4) - 0.055;
        return (int) Math.round(encoded * 255);
    }

    static double toLinear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
