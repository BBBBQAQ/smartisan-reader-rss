package com.smartisan.reader.rss;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Minimal async image loader: memory LruCache + v5.5.6 disk cache + background threads + tag check. */
public class ImgLoader {

    private static final int TAG_KEY = 0x7e500001;
    private static final int RADIUS_KEY = 0x7e500002;
    /** v5.5.6: thumbnails survive process restarts in the app cache dir (bounded total size). */
    private static final long DISK_MAX_BYTES = 24L * 1024 * 1024;
    /** v5.6.12: article body images cache (separate folder, own budget). */
    private static final long ARTICLE_DISK_MAX_BYTES = 32L * 1024 * 1024;
    private static volatile ImgLoader sInstance;

    private final LruCache<String, Bitmap> cache;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    private ImgLoader() {
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 8);
        cache = new LruCache<String, Bitmap>(maxKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value == null ? 0 : value.getByteCount() / 1024;
            }
        };
    }

    public static ImgLoader get() {
        if (sInstance == null) {
            synchronized (ImgLoader.class) {
                if (sInstance == null) sInstance = new ImgLoader();
            }
        }
        return sInstance;
    }

    /**
     * v5.3.4: list thumbnails get rounded corners; v5.3.5 renders them with a real
     * round-rect clip + anti-aliased border instead of the plain path clip.
     */
    public static void round(final ImageView view, final int radiusPx) {
        if (view == null || radiusPx <= 0) return;
        view.setTag(RADIUS_KEY, radiusPx);
    }

    /**
     * v5.3.4: rounded placeholder background shown while a thumbnail is still loading
     * (same radius as the image so the loading state already has rounded corners).
     */
    public static void roundPlaceholder(ImageView view, int radiusPx, int color) {
        if (view == null) return;
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        view.setBackgroundDrawable(g);
    }

    /**
     * v5.3.5: rounded thumbnail drawable.
     *
     * v5.3.4 wrapped the BitmapDrawable and clipped it with clipPath in the drawable's
     * own (bitmap pixel) coordinate space; ImageView then applied its CENTER_CROP matrix
     * on top, which shrank the 10dp radius to a few pixels and left hard, aliased edges.
     *
     * Now the drawable ignores ImageView's scale type (intrinsic size = -1 so the view
     * hands us its full bounds), does its own CENTER_CROP through an anti-aliased
     * BitmapShader round-rect, and paints a hairline border so bright photos still read
     * as rounded.
     */
    private static final class RoundedDrawable extends Drawable {
        private final Bitmap bmp;
        private final float radius;
        private final float border;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.BitmapShader shader;
        private final Matrix matrix = new Matrix();
        private final RectF rect = new RectF();

        RoundedDrawable(Bitmap bmp, float radius, float border, int borderColor) {
            this.bmp = bmp;
            this.radius = radius;
            this.border = border;
            shader = new android.graphics.BitmapShader(bmp,
                    android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
            paint.setShader(shader);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(border);
            borderPaint.setColor(borderColor);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty() || bmp == null) return;
            rect.set(b.left + border / 2f, b.top + border / 2f,
                    b.right - border / 2f, b.bottom - border / 2f);
            float rw = rect.width();
            float rh = rect.height();
            float r = Math.min(radius, Math.min(rw, rh) / 2f);

            // CENTER_CROP inside the bounds, then paint an anti-aliased round rect.
            float bw = bmp.getWidth();
            float bh = bmp.getHeight();
            float scale = Math.max(rw / bw, rh / bh);
            matrix.reset();
            matrix.setScale(scale, scale);
            matrix.postTranslate((rw - bw * scale) / 2f + rect.left,
                    (rh - bh * scale) / 2f + rect.top);
            shader.setLocalMatrix(matrix);
            canvas.drawRoundRect(rect, r, r, paint);

            if (border > 0f) canvas.drawRoundRect(rect, r, r, borderPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            paint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }

        /** -1 so ImageView sets our bounds to the view bounds and skips its own matrix. */
        @Override
        public int getIntrinsicWidth() {
            return -1;
        }

        @Override
        public int getIntrinsicHeight() {
            return -1;
        }
    }

    public void clear() {
        cache.evictAll();
    }

    public void load(final ImageView view, final String url, final int reqW, final int reqH) {
        if (view == null) return;
        if (url == null || url.trim().length() == 0) {
            view.setTag(TAG_KEY, null);
            view.setImageDrawable(null);
            return;
        }
        final String key = url.trim();
        Bitmap cached = cache.get(key);
        if (cached != null) {
            view.setTag(TAG_KEY, key);
            setBitmap(view, cached);
            return;
        }
        view.setTag(TAG_KEY, key);
        view.setImageDrawable(null);
        final File diskDir = diskDir(view.getContext());
        final String diskKey = diskKey(key, reqW, reqH);
        pool.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bmp = decode(diskKey, key, reqW, reqH, diskDir);
                if (bmp != null) cache.put(key, bmp);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        Object tag = view.getTag(TAG_KEY);
                        if (key.equals(tag) && bmp != null) {
                            setBitmap(view, bmp);
                        }
                    }
                });
            }
        });
    }

    public static void setBitmap(ImageView view, Bitmap bmp) {
        if (view == null || bmp == null) return;
        Object r = view.getTag(RADIUS_KEY);
        if (r instanceof Integer && ((Integer) r) > 0) {
            float radius = (Integer) r;
            float d = view.getResources().getDisplayMetrics().density;
            // hairline border like article images, so bright photos still read as rounded
            int borderColor = RssColors.thumbBorder(view.getContext());
            RoundedDrawable rd = new RoundedDrawable(bmp, radius, Math.max(1f, d * 0.5f), borderColor);
            // the square placeholder background must not show behind the rounded corners
            view.setBackgroundDrawable(null);
            view.setImageDrawable(rd);
            return;
        }
        view.setImageDrawable(new android.graphics.drawable.BitmapDrawable(view.getResources(), bmp));
    }

    /** v5.5.6: per-process disk cache folder under the app cache dir (null when unavailable). */
    private static File diskDir(android.content.Context ctx) {
        if (ctx == null) return null;
        try {
            File dir = new File(ctx.getApplicationContext().getCacheDir(), "img_cache");
            if (!dir.exists()) dir.mkdirs();
            return dir.isDirectory() ? dir : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** v5.6.12: per-process folder for article body images. */
    private static File articleDiskDir(android.content.Context ctx) {
        if (ctx == null) return null;
        try {
            File dir = new File(ctx.getApplicationContext().getCacheDir(), "article_img_cache");
            if (!dir.exists()) dir.mkdirs();
            return dir.isDirectory() ? dir : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** v5.6.12: an article image read from the disk cache together with its MIME type. */
    public static final class ArticleImage {
        public final String mime;
        public final byte[] data;

        ArticleImage(String mime, byte[] data) {
            this.mime = mime;
            this.data = data;
        }
    }

    /** v5.6.12: reads a cached article image (MIME + raw bytes); null when absent or unreadable. */
    public static ArticleImage readArticleImage(android.content.Context ctx, String url) {
        File dir = articleDiskDir(ctx);
        String key = RssDiskCache.key("art|" + url);
        if (dir == null || key == null) return null;
        byte[] blob = RssDiskCache.read(dir, key);
        if (blob == null || blob.length < 8) return null;
        try {
            int nl = -1;
            int lim = Math.min(blob.length, 64);
            for (int i = 0; i < lim; i++) {
                if (blob[i] == '\n') {
                    nl = i;
                    break;
                }
            }
            if (nl <= 0) return null;
            String mime = new String(blob, 0, nl, "US-ASCII");
            if (!mime.startsWith("image/")) return null;
            byte[] data = java.util.Arrays.copyOfRange(blob, nl + 1, blob.length);
            if (data.length == 0) return null;
            return new ArticleImage(mime, data);
        } catch (Throwable t) {
            return null;
        }
    }

    /** v5.6.12: stores an article image (skipped when oversized or not an image). */
    public static void writeArticleImage(android.content.Context ctx, String url, String mime, byte[] data) {
        if (data == null || data.length == 0 || mime == null || !mime.startsWith("image/")) return;
        File dir = articleDiskDir(ctx);
        String key = RssDiskCache.key("art|" + url);
        if (dir == null || key == null) return;
        try {
            byte[] head = (mime + "\n").getBytes("US-ASCII");
            byte[] blob = new byte[head.length + data.length];
            System.arraycopy(head, 0, blob, 0, head.length);
            System.arraycopy(data, 0, blob, head.length, data.length);
            RssDiskCache.write(dir, key, blob, ARTICLE_DISK_MAX_BYTES);
        } catch (Throwable ignored) {
        }
    }

    /** v5.5.8: bytes currently occupied by the on-disk image cache (thumbnails + article images). */
    public static long diskCacheBytes(android.content.Context ctx) {
        return RssDiskCache.size(diskDir(ctx)) + RssDiskCache.size(articleDiskDir(ctx));
    }

    /**
     * v5.5.8: clears the in-memory bitmap cache and the on-disk image folders. Returns the
     * number of bytes freed on disk.
     */
    public static long clearCache(android.content.Context ctx) {
        try {
            synchronized (ImgLoader.class) {
                if (sInstance != null) sInstance.clear();
            }
        } catch (Throwable ignored) {
        }
        File dir = diskDir(ctx);
        File artDir = articleDiskDir(ctx);
        long before = RssDiskCache.size(dir) + RssDiskCache.size(artDir);
        RssDiskCache.clear(dir);
        RssDiskCache.clear(artDir);
        return before;
    }

    /** v5.5.6: cache key includes the requested decode size so different sizes do not collide. */
    static String diskKey(String url, int reqW, int reqH) {
        return RssDiskCache.key(url + "|" + reqW + "x" + reqH);
    }

    private Bitmap decode(String diskKey, String url, int reqW, int reqH, File diskDir) {
        try {
            byte[] data = null;
            if (diskDir != null && diskKey != null) {
                data = RssDiskCache.read(diskDir, diskKey);
            }
            if (data == null || data.length == 0) {
                data = RssFetcher.fetchBytes(url, 3 * 1024 * 1024);
                if (data == null || data.length == 0) return null;
                if (diskDir != null && diskKey != null) {
                    RssDiskCache.write(diskDir, diskKey, data, DISK_MAX_BYTES);
                }
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int w = bounds.outWidth;
            int h = bounds.outHeight;
            int sample = 1;
            if (reqW > 0 && reqH > 0 && w > 0 && h > 0) {
                while (w / (sample * 2) >= reqW && h / (sample * 2) >= reqH) sample *= 2;
            } else if (w > 1200) {
                while (w / (sample * 2) >= 800) sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Throwable t) {
            return null;
        }
    }
}
