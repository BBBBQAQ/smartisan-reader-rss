package com.smartisan.reader.rss;

/**
 * v5.6.20: pure motion / colour math shared by the home category tabs.
 *
 * <p>Kept free of Android imports so the curves and colour blending can be verified on the
 * plain JVM by Unit50 (no framework stubs involved).</p>
 */
public final class RssMotion {

    private RssMotion() {
    }

    public static float clamp01(float t) {
        if (t < 0f) return 0f;
        if (t > 1f) return 1f;
        return t;
    }

    /** Cubic ease-out: fast start, gentle settle. */
    public static float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    /**
     * Ease-out curve with a small overshoot so a moving pill / pressed chip settles like a
     * light spring: back-out easing f(t) = 1 + (s + 1)(t - 1)^3 + s(t - 1)^2.
     */
    public static float easeOutBack(float t, float overshoot) {
        float x = clamp01(t) - 1f;
        float s = overshoot;
        return 1f + (s + 1f) * x * x * x + s * x * x;
    }

    /** Linear interpolation between two progress values (unclamped, used for overshoot). */
    public static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    /** Blends two ARGB colours (alpha included) by t in [0, 1]. */
    public static int blendColor(int from, int to, float t) {
        float k = clamp01(t);
        int a = blendChannel((from >>> 24) & 0xff, (to >>> 24) & 0xff, k);
        int r = blendChannel((from >>> 16) & 0xff, (to >>> 16) & 0xff, k);
        int g = blendChannel((from >>> 8) & 0xff, (to >>> 8) & 0xff, k);
        int b = blendChannel(from & 0xff, to & 0xff, k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int blendChannel(int from, int to, float k) {
        return Math.round(from + (to - from) * k);
    }
}
