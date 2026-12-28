package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.WeakHashMap;

/**
 * v5.6.45: soft "lights on / lights off" theme switch.
 *
 * Switching the app theme used to swap the whole page in a single frame, which read as a
 * flash. Instead the outgoing page is frozen into a bitmap first, the new theme is applied
 * underneath it, and the frozen frame then dissolves away above the new page with a gentle
 * veil: switching to night fades the old frame through ink (the lamp going down), switching
 * to day lifts it through a faint warm light (the lamp coming up). The dissolve follows a
 * smootherstep curve (zero velocity and acceleration at both ends) over 620ms so the first
 * and last frames are quiet and the palette change feels soft; system-bar icons are flipped
 * only when the dissolve ends, so the status bar never changes ahead of the picture behind it.
 *
 * Pure view-layer effect: no Activity recreation, no theme attributes touched, the caller
 * simply supplies the in-place "apply new theme" runnable.
 *
 * v7.2ar: {@link #playPixel} is the same dissolve but grabs the outgoing frame with PixelCopy
 * (hardware composited output), used for the landscape home page whose article WebView does
 * not paint through a software {@code View.draw} snapshot.
 */
public final class RssThemeTransition {

    /**
     * Total dissolve time. v5.6.45: 480ms -> 620ms — with the segment pill already flipped
     * on tap, the palette itself can take its time and read as a slow dimmer.
     * v7.1s: 620ms -> 860ms with slightly lower veil peaks so the palette glides across
     * instead of stepping through the middle.
     */
    static final long DURATION_MS = 860L;
    /** Ink veil peak at mid-transition when the lights go off (light -> dark). */
    static final float DIM_PEAK = 0.12f;
    /** Warm light veil peak at mid-transition when the lights come on (dark -> light). */
    static final float WARM_PEAK = 0.08f;
    /** Lamp-warm white used for the "lights on" veil. */
    static final int WARM_COLOR = 0xfffff1d8;

    /** The dissolve currently running on an activity, so a rapid second switch can retire it. */
    private static final WeakHashMap<Activity, Veil> RUNNING = new WeakHashMap<Activity, Veil>();
    /** v7.2ar: generation of the latest dissolve request per activity (stale async grabs drop). */
    private static final WeakHashMap<Activity, Integer> GENS = new WeakHashMap<Activity, Integer>();

    private RssThemeTransition() {
    }

    /**
     * Freezes the current window, runs {@code applyNew} to re-theme the page underneath, then
     * dissolves the frozen frame above it. {@code onEnd} runs once when the dissolve finishes
     * (or immediately when no transition could be played) — used to flip the system-bar icons.
     */
    public static void play(final Activity activity, boolean toNight,
                            Runnable applyNew, Runnable onEnd) {
        if (activity == null || activity.isFinishing()) {
            if (applyNew != null) applyNew.run();
            if (onEnd != null) onEnd.run();
            return;
        }
        // a second tap mid-dissolve: retire the previous veil first (its onEnd runs now so
        // the bar state never gets lost), then start a fresh one from the current picture
        nextGen(activity);
        cancel(activity);
        Bitmap snap = snapshot(activity);
        if (applyNew != null) applyNew.run();
        if (snap == null) {
            if (onEnd != null) onEnd.run();
            return;
        }
        startVeil(activity, snap, toNight, onEnd);
    }

    /**
     * v7.2ar: like {@link #play} but the outgoing frame is grabbed with PixelCopy so content
     * composited by a WebView (hardware layer) is captured as it appears on screen. Falls back
     * to the software snapshot on API < 26 or when the copy fails.
     */
    public static void playPixel(final Activity activity, final boolean toNight,
                                 final Runnable applyNew, final Runnable onEnd) {
        if (activity == null || activity.isFinishing()) {
            if (applyNew != null) applyNew.run();
            if (onEnd != null) onEnd.run();
            return;
        }
        if (Build.VERSION.SDK_INT < 26 || activity.getWindow() == null) {
            play(activity, toNight, applyNew, onEnd);
            return;
        }
        final int gen = nextGen(activity);
        cancel(activity);
        View decor = null;
        int w = 0, h = 0;
        try {
            decor = activity.getWindow().getDecorView();
            if (decor != null) {
                w = decor.getWidth();
                h = decor.getHeight();
            }
        } catch (Throwable ignored) {
        }
        if (decor == null || w <= 0 || h <= 0) {
            play(activity, toNight, applyNew, onEnd);
            return;
        }
        final Bitmap bmp;
        try {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (Throwable t) {
            play(activity, toNight, applyNew, onEnd);
            return;
        }
        try {
            PixelCopy.request(activity.getWindow(), new Rect(0, 0, w, h), bmp,
                    new PixelCopy.OnPixelCopyFinishedListener() {
                        @Override
                        public void onPixelCopyFinished(int result) {
                            Integer cur = GENS.get(activity);
                            if (cur == null || cur.intValue() != gen) {
                                // superseded by a newer switch — drop this grab
                                recycle(bmp);
                                return;
                            }
                            if (activity.isFinishing()
                                    || (Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) {
                                recycle(bmp);
                                if (applyNew != null) applyNew.run();
                                if (onEnd != null) onEnd.run();
                                return;
                            }
                            if (result == PixelCopy.SUCCESS) {
                                if (applyNew != null) applyNew.run();
                                startVeil(activity, bmp, toNight, onEnd);
                            } else {
                                recycle(bmp);
                                if (applyNew != null) applyNew.run();
                                if (onEnd != null) onEnd.run();
                            }
                        }
                    }, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) {
            recycle(bmp);
            play(activity, toNight, applyNew, onEnd);
        }
    }

    private static int nextGen(Activity activity) {
        Integer g = GENS.get(activity);
        int n = (g == null ? 0 : g.intValue()) + 1;
        GENS.put(activity, n);
        return n;
    }

    private static void recycle(Bitmap b) {
        if (b == null) return;
        try {
            if (!b.isRecycled()) b.recycle();
        } catch (Throwable ignored) {
        }
    }

    /** v7.2ar: mounts the frozen frame + veil above the freshly themed page. */
    private static void startVeil(Activity activity, Bitmap snap, boolean toNight, Runnable onEnd) {
        ViewGroup content = null;
        try {
            View c = activity.findViewById(android.R.id.content);
            if (c instanceof ViewGroup) content = (ViewGroup) c;
        } catch (Throwable ignored) {
        }
        if (content == null) {
            recycle(snap);
            if (onEnd != null) onEnd.run();
            return;
        }
        final Veil veil = new Veil(content, snap, toNight, onEnd);
        RUNNING.put(activity, veil);
        veil.start(activity);
    }

    /** Retires any dissolve still running on {@code activity} (its onEnd runs once). */
    private static void cancel(Activity activity) {
        Veil old = RUNNING.remove(activity);
        if (old != null) old.finish();
    }

    /** Draws the whole decor (edge-to-edge content included) into a software bitmap. */
    private static Bitmap snapshot(Activity activity) {
        try {
            if (activity.getWindow() == null) return null;
            View decor = activity.getWindow().getDecorView();
            if (decor == null || decor.getWidth() <= 0 || decor.getHeight() <= 0) return null;
            Bitmap bmp = Bitmap.createBitmap(decor.getWidth(), decor.getHeight(),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            decor.draw(canvas);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    /** One dissolve: frozen frame + veil colour above the freshly themed page. */
    private static final class Veil {
        private final ViewGroup content;
        private final Bitmap snap;
        private final boolean toNight;
        private final Runnable onEnd;
        private final FrameLayout layer;
        private final ImageView frame;
        private final View glow;
        private Activity host;
        private ValueAnimator anim;
        private boolean done;

        Veil(ViewGroup content, Bitmap snap, boolean toNight, Runnable onEnd) {
            this.content = content;
            this.snap = snap;
            this.toNight = toNight;
            this.onEnd = onEnd;

            layer = new FrameLayout(content.getContext());
            // swallow touches while dissolving so a tap cannot land on the un-themed page
            layer.setClickable(true);
            layer.setFocusable(false);

            frame = new ImageView(content.getContext());
            frame.setScaleType(ImageView.ScaleType.FIT_XY);
            frame.setImageBitmap(snap);
            layer.addView(frame, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            glow = new View(content.getContext());
            glow.setBackgroundColor(toNight ? Color.BLACK : WARM_COLOR);
            glow.setAlpha(0f);
            layer.addView(glow, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        void start(Activity activity) {
            host = activity;
            try {
                content.addView(layer, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } catch (Throwable t) {
                finish();
                return;
            }
            final float peak = toNight ? DIM_PEAK : WARM_PEAK;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(DURATION_MS);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    float t = (Float) a.getAnimatedValue();
                    // eased dissolve: smootherstep gives a quiet start and a quiet landing
                    // (no velocity or acceleration step at either end) with a gentler peak
                    // speed, so the palette shifts softly instead of rushing through the middle
                    float p = RssMotion.smootherstep(t);
                    frame.setAlpha(1f - p);
                    // the veil rises and falls with a half-sine so the middle of the switch
                    // carries the lamp tone (ink going down / warm light coming up)
                    glow.setAlpha(peak * (float) Math.sin(Math.PI * t));
                }
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    finish();
                }
            });
            anim.start();
        }

        void finish() {
            if (done) return;
            done = true;
            try {
                if (anim != null) {
                    anim.removeAllUpdateListeners();
                    anim.removeAllListeners();
                    anim.cancel();
                }
            } catch (Throwable ignored) {
            }
            try {
                frame.setImageDrawable(null);
                content.removeView(layer);
            } catch (Throwable ignored) {
            }
            try {
                if (!snap.isRecycled()) snap.recycle();
            } catch (Throwable ignored) {
            }
            try {
                if (host != null && RUNNING.get(host) == this) RUNNING.remove(host);
            } catch (Throwable ignored) {
            }
            if (onEnd != null) onEnd.run();
        }
    }
}
