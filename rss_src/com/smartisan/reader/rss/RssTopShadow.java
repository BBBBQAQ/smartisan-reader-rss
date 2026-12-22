package com.smartisan.reader.rss;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Soft drop shadow under fixed top bars (home category bar, subscription manager, settings).
 *
 * <p>v7.1t: the plain 8-bit alpha gradient of v7.1s collapsed into two or three one-level
 * luminance steps on the dark night palette (peak density is only ~2.4/255), so the bottom of
 * the band read as a hard clipped edge. The shadow is now rendered from a tiny pre-dithered
 * tile (8 x height, Bayer 8x8) blitted with a repeating {@link BitmapShader}: every row
 * darkens the page by the exact continuous target (peak * base * fall^2) using ordered
 * dithering, so the fade runs all the way to the bottom of the band without visible steps.
 * The palette is still switched in place via {@link #setNight(boolean)}.</p>
 */
public class RssTopShadow extends Drawable {

    /** Peak alpha for the day palette (matches the original 14/255 bitmap). */
    static final float DAY_PEAK = 0.055f;
    /** Peak alpha for the night palette — restrained so dark pages do not get a black band. */
    static final float NIGHT_PEAK = 0.085f;
    /** Page luminance the dither targets are calibrated against (day page / night page). */
    private static final float DAY_BASE = 242f;
    private static final float NIGHT_BASE = 27.5f;
    /** Tile width: one period of the ordered dither matrix (Bayer 8x8). */
    private static final int TILE_W = 8;
    /** Ordered dither thresholds, 0..63. */
    private static final int[] BAYER = {
            0, 32, 8, 40, 2, 34, 10, 42,
            48, 16, 56, 24, 50, 18, 58, 26,
            12, 44, 4, 36, 14, 46, 6, 38,
            60, 28, 52, 20, 62, 30, 54, 22,
            3, 35, 11, 43, 1, 33, 9, 41,
            51, 19, 59, 27, 49, 17, 57, 25,
            15, 47, 7, 39, 13, 45, 5, 37,
            63, 31, 55, 23, 61, 29, 53, 21
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap tile;
    private int tileH;
    private boolean night;

    public RssTopShadow(boolean night) {
        this.night = night;
        paint.setStyle(Paint.Style.FILL);
        paint.setFilterBitmap(false);
        paint.setDither(false);
    }

    /** Switches the palette without re-allocating (used when the theme changes in place). */
    public void setNight(boolean night) {
        if (this.night == night) return;
        this.night = night;
        invalidateTile();
        invalidateSelf();
    }

    public boolean isNight() {
        return night;
    }

    private void invalidateTile() {
        tile = null;
        tileH = 0;
        paint.setShader(null);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        invalidateTile();
    }

    /** Builds the dithered tile once per height / palette. */
    private void ensureTile(Rect bounds) {
        int h = bounds.height();
        if (h <= 0) {
            paint.setShader(null);
            return;
        }
        if (tile != null && tileH == h) return;
        float peak = night ? NIGHT_PEAK : DAY_PEAK;
        float base = night ? NIGHT_BASE : DAY_BASE;
        int[] px = new int[TILE_W * h];
        for (int y = 0; y < h; y++) {
            float t = (y + 0.5f) / (float) h;
            float fall = 1f - t;
            // Continuous target luminance after the shadow darkens the page.
            float target = base - peak * base * fall * fall;
            int lo = (int) Math.floor(target);
            float frac = target - lo;
            for (int x = 0; x < TILE_W; x++) {
                float threshold = (BAYER[(y & 7) * TILE_W + (x & 7)] + 0.5f) / 64f;
                int out = lo + (frac > threshold ? 1 : 0);
                // Convert the desired output level back into a black overlay alpha.
                int alpha = Math.round((base - out) * 255f / base);
                if (alpha < 0) alpha = 0;
                if (alpha > 255) alpha = 255;
                px[y * TILE_W + x] = alpha == 0 ? 0 : Color.argb(alpha, 0, 0, 0);
            }
        }
        Bitmap bmp = Bitmap.createBitmap(TILE_W, h, Bitmap.Config.ARGB_8888);
        bmp.setPixels(px, 0, TILE_W, 0, 0, TILE_W, h);
        BitmapShader shader = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setTranslate(bounds.left, bounds.top);
        shader.setLocalMatrix(m);
        tile = bmp;
        tileH = h;
        paint.setShader(shader);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        ensureTile(b);
        if (paint.getShader() == null) return;
        canvas.drawRect(b, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return paint.getAlpha();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
