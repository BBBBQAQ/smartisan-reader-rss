package com.smartisan.reader.rss;

/**
 * v5.6.21: tiny motion helpers for the home tab strip.
 *
 * Deliberately restrained: a single monotonic ease-out curve, linear interpolation and
 * ARGB blending. No overshoot / spring curves, so the selection highlight settles exactly
 * on the tab instead of bouncing past it.
 *
 * Pure JVM (no Android imports) so the curves can be unit-tested.
 */
public final class RssMotion {

    private RssMotion() {
    }

    /** Clamps {@code v} into [0, 1]. */
    public static float clamp01(float v) {
        if (v < 0f) return 0f;
        if (v > 1f) return 1f;
        return v;
    }

    /** Cubic ease-out: fast start, soft landing, strictly monotonic on [0, 1]. */
    public static float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    /**
     * v5.6.45: cubic ease-in-out — gentle start, gentle landing, strictly monotonic on [0, 1].
     * Used by the theme dissolve so both ends of the light change stay quiet.
     */
    public static float easeInOutCubic(float t) {
        float x = clamp01(t);
        if (x < 0.5f) return 4f * x * x * x;
        float u = 1f - x;
        return 1f - 4f * u * u * u;
    }

    /**
     * v5.6.45: quintic ease-in-out (Perlin's smootherstep) — velocity AND acceleration are
     * zero at both ends, so the theme dissolve starts and lands without a visible jerk.
     * Peak speed is lower than the cubic curve, which reads as a softer, more even light
     * change. Strictly monotonic on [0, 1].
     */
    public static float smootherstep(float t) {
        float x = clamp01(t);
        return x * x * x * (x * (x * 6f - 15f) + 10f);
    }
    /** Linear interpolation, unclamped (callers clamp t when needed). */
    public static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    /**
     * Eased interpolation: {@code t} in [0, 1] is first shaped by {@link #easeOutCubic(float)}
     * and then used to lerp from {@code from} to {@code to}. Fast start, soft landing.
     */
    public static float easeLerp(float from, float to, float t) {
        return lerp(from, to, easeOutCubic(t));
    }

    /** Blends two ARGB colours channel by channel; {@code t} is clamped into [0, 1]. */
    public static int blendColor(int from, int to, float t) {
        float k = clamp01(t);
        int a = (int) (lerp((from >>> 24) & 0xff, (to >>> 24) & 0xff, k) + 0.5f);
        int r = (int) (lerp((from >>> 16) & 0xff, (to >>> 16) & 0xff, k) + 0.5f);
        int g = (int) (lerp((from >>> 8) & 0xff, (to >>> 8) & 0xff, k) + 0.5f);
        int b = (int) (lerp(from & 0xff, to & 0xff, k) + 0.5f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
