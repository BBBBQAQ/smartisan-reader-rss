package com.smartisan.reader.rss;

/**
 * v5.6.30: pure gesture / preload rules for the article page's vertical "previous / next"
 * hand-off. Kept free of Android imports so the curves and thresholds can be unit-tested.
 *
 * Directions follow the reading list (newest first): PREV (-1) is the article above the
 * current one and is revealed by pulling down at the top; NEXT (+1) is below and is
 * revealed by pulling up at the bottom. Values are deliberately restrained: a 1:1 page
 * roll, a soft damped edge, and a monotonic ease-out settle — no overshoot or bounce.
 */
public final class RssArticleNav {

    public static final int DIR_PREV = -1;
    public static final int DIR_NEXT = 1;

    private RssArticleNav() {
    }

    /**
     * Damped edge travel (same sign as {@code raw}) used when no previous / next article
     * exists: the first pixels track the finger, then the travel eases towards {@code limit}.
     */
    public static float rubberBand(float raw, float limit) {
        if (limit <= 0f) return 0f;
        float a = Math.abs(raw);
        if (a <= 0f) return 0f;
        float v = limit * a / (a + limit);
        return raw < 0f ? -v : v;
    }

    /**
     * Whether releasing the current drag commits the hand-off. {@code offset} is the page
     * translation in pixels (positive for PREV, negative for NEXT); {@code velocityY} is the
     * finger's vertical velocity in px/s (positive = moving down).
     */
    public static boolean shouldCommit(int dir, float offset, float velocityY, int height) {
        if (height <= 0) return false;
        float dist = Math.abs(offset);
        float frac = dist / height;
        if (dir == DIR_PREV) {
            if (offset <= 0f) return false;
            if (frac >= 0.22f) return true;
            return frac >= 0.06f && velocityY > 650f;
        }
        if (dir == DIR_NEXT) {
            if (offset >= 0f) return false;
            if (frac >= 0.22f) return true;
            return frac >= 0.06f && velocityY < -650f;
        }
        return false;
    }

    /** Settle duration in ms: longer distance / stronger fling feels quicker, never abrupt. */
    public static long settleDuration(int dir, float offset, float velocityY, int height, boolean commit) {
        if (height <= 0) return 220L;
        float frac = Math.min(1f, Math.abs(offset) / height);
        float remaining = commit ? Math.max(0f, 1f - frac) : frac;
        long base = 150L + Math.round(170f * remaining);
        // a decisive fling finishes a little sooner, a cancel settles softly
        float speed = Math.abs(velocityY);
        if (commit && speed > 1200f) base -= 40L;
        if (base < 170L) base = 170L;
        if (base > 320L) base = 320L;
        return base;
    }

    /**
     * Chooses which neighbour a hidden preview should hold for the current scroll position.
     * Near the top the previous page is kept ready; near the bottom the next page is. In the
     * middle the existing side is kept to avoid reloading, with a top fallback.
     */
    public static int previewDirection(boolean known, int scrollY, int maxScroll, int viewportH,
                                       boolean hasPrev, boolean hasNext, int currentDir) {
        if (!hasPrev && !hasNext) return 0;
        int y = known ? Math.max(0, scrollY) : 0;
        int max = known ? Math.max(0, maxScroll) : 0;
        int h = viewportH > 0 ? viewportH : 1;
        boolean nearTop = y <= Math.max(1, Math.round(h * 0.30f));
        boolean nearBottom = max <= 0 || (max - y) <= Math.max(1, Math.round(h * 0.55f));
        if (nearTop && hasPrev) return DIR_PREV;
        if (nearBottom && hasNext) return DIR_NEXT;
        if (currentDir == DIR_PREV && hasPrev) return DIR_PREV;
        if (currentDir == DIR_NEXT && hasNext) return DIR_NEXT;
        if (hasPrev) return DIR_PREV;
        if (hasNext) return DIR_NEXT;
        return 0;
    }

    /** Linear interpolation clamped to [0, 1] for the edge hint's quiet fade. */
    public static float progress(float value, float max) {
        if (max <= 0f) return 0f;
        float p = value / max;
        if (p < 0f) return 0f;
        if (p > 1f) return 1f;
        return p;
    }

    /** v5.6.32: label shown on the hand-off capsule ("进入上一篇 / 进入下一篇"). */
    public static String hintLabel(int dir) {
        if (dir == DIR_PREV) return "进入上一篇";
        if (dir == DIR_NEXT) return "进入下一篇";
        return "";
    }

    /**
     * v5.6.32: the capsule fades in over the first {@code revealPx} of travel
     * (eased, monotonic 0 → 1) so it never pops in ahead of the page edge.
     */
    public static float hintAlpha(float offset, float revealPx) {
        if (revealPx <= 0f) return 0f;
        float p = Math.min(1f, Math.abs(offset) / revealPx);
        float inv = 1f - p;
        return 1f - inv * inv;
    }
}
