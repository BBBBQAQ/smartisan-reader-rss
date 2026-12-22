package com.smartisan.reader.rss;

/**
 * v7.1: pure-JVM helper for the frosted-glass backdrop of the collapsed AI summary panel.
 *
 * The article page renders the strip of the article behind the panel into a tiny bitmap
 * (1/8 size), blurs it with a few separable box-blur passes (a cheap gaussian
 * approximation), bakes the translucent veil and rounded top corners into its pixels and
 * hands it to the panel background, where it is scaled back up in a single blit. Kept free
 * of Android types so the blur can be unit tested on the JVM.
 */
public final class RssFrost {

    /** Number of box-blur passes; three passes approximate a gaussian closely. */
    public static final int PASSES = 3;

    private RssFrost() {
    }

    /**
     * In-place box blur of an ARGB pixel array ({@code w * h}, row-major). Alpha and the
     * three colour channels are averaged independently; edges clamp to the nearest pixel.
     * Radius is measured in pixels of the (already downscaled) snapshot.
     */
    public static void blur(int[] px, int w, int h, int radius, int passes) {
        if (px == null || w <= 0 || h <= 0 || radius <= 0 || passes <= 0) return;
        if (px.length < w * h) return;
        int[] tmp = new int[w * h];
        for (int p = 0; p < passes; p++) {
            blurH(px, tmp, w, h, radius);
            blurV(tmp, px, w, h, radius);
        }
    }

    private static void blurH(int[] src, int[] dst, int w, int h, int r) {
        int win = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[row + clamp(i, w)];
                a += (c >>> 24);
                rr += (c >> 16) & 0xff;
                gg += (c >> 8) & 0xff;
                bb += c & 0xff;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = ((a / win) << 24) | ((rr / win) << 16) | ((gg / win) << 8) | (bb / win);
                int out = src[row + clamp(x - r, w)];
                int in = src[row + clamp(x + r + 1, w)];
                a += (in >>> 24) - (out >>> 24);
                rr += ((in >> 16) & 0xff) - ((out >> 16) & 0xff);
                gg += ((in >> 8) & 0xff) - ((out >> 8) & 0xff);
                bb += (in & 0xff) - (out & 0xff);
            }
        }
    }

    private static void blurV(int[] src, int[] dst, int w, int h, int r) {
        int win = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[clamp(i, h) * w + x];
                a += (c >>> 24);
                rr += (c >> 16) & 0xff;
                gg += (c >> 8) & 0xff;
                bb += c & 0xff;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = ((a / win) << 24) | ((rr / win) << 16) | ((gg / win) << 8) | (bb / win);
                int out = src[clamp(y - r, h) * w + x];
                int in = src[clamp(y + r + 1, h) * w + x];
                a += (in >>> 24) - (out >>> 24);
                rr += ((in >> 16) & 0xff) - ((out >> 16) & 0xff);
                gg += ((in >> 8) & 0xff) - ((out >> 8) & 0xff);
                bb += (in & 0xff) - (out & 0xff);
            }
        }
    }

    private static int clamp(int i, int n) {
        if (i < 0) return 0;
        if (i >= n) return n - 1;
        return i;
    }
}
