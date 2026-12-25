package com.smartisan.reader.rss;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import com.smartisan.reader.R;

/**
 * v7.2: landscape (two-pane) helpers.
 *
 * Landscape home replaces the top bar with a left sidebar and shows the vertical category
 * tabs, the feed list and the article detail side by side. The subscription management and
 * settings pages are launched as a portrait-width panel pinned to the left edge that slides
 * in over the home page (the home content itself stays put), so the panel keeps its portrait
 * proportions instead of being stretched across the landscape screen.
 */
public final class RssLandscape {

    public static final String EXTRA_LEFT_PANEL = "rss_left_panel";
    public static final String EXTRA_LEFT_PANEL_WIDTH = "rss_left_panel_width";

    private RssLandscape() {
    }

    /** True when the device is currently in a landscape configuration. */
    public static boolean isLandscape(Context ctx) {
        if (ctx == null) return false;
        try {
            Configuration c = ctx.getResources().getConfiguration();
            if (c.orientation == Configuration.ORIENTATION_LANDSCAPE) return true;
            return c.screenWidthDp > c.screenHeightDp;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * v7.2d: adaptive width in px of the overlay panel. v7.2c's fixed 9:16 of the short edge
     * looked right on a 420dpi emulator but shrank to ~205dp on a 560dpi 20:9 phone (where it
     * also landed 144px from the edge because of the camera cutout). Now sized in dp per
     * device class, capped as a fraction of the landscape width so the home stays in view.
     */
    public static int panelWidth(Activity act) {
        if (act == null) return 0;
        try {
            if (isLeftPanel(act) && act.getIntent() != null) {
                int pw = act.getIntent().getIntExtra(EXTRA_LEFT_PANEL_WIDTH, 0);
                if (pw > 0) return pw;
            }
        } catch (Throwable ignored) {
        }
        try {
            DisplayMetrics dm = new DisplayMetrics();
            android.view.WindowManager wm =
                    (android.view.WindowManager) act.getSystemService(android.content.Context.WINDOW_SERVICE);
            if (wm != null) {
                wm.getDefaultDisplay().getRealMetrics(dm);
            } else {
                dm = act.getResources().getDisplayMetrics();
            }
            return computePanelWidthPx(dm.widthPixels, dm.heightPixels, dm.density);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** Pure width rule (px) shared by panel sizing and unit tests. */
    static int computePanelWidthPx(int widthPx, int heightPx, float density) {
        if (widthPx <= 0 || heightPx <= 0) return 0;
        float d = density > 0f ? density : 1f;
        int shortPx = Math.min(widthPx, heightPx);
        int longPx = Math.max(widthPx, heightPx);
        float shortDp = shortPx / d;
        float targetDp;
        float maxFrac;
        if (shortDp >= 600f) {
            // tablet / large landscape screen: comfortable 360-520dp side sheet, <=40% width
            targetDp = Math.max(360f, Math.min(520f, shortDp * 0.45f));
            maxFrac = 0.40f;
        } else {
            // phone: ~0.88 of the landscape short edge, clamped to 320-420dp, <=46% width
            targetDp = Math.max(320f, Math.min(420f, shortDp * 0.88f));
            maxFrac = 0.46f;
        }
        int w = Math.min(Math.round(targetDp * d), Math.round(longPx * maxFrac));
        return Math.min(shortPx, Math.max(1, w));
    }

    /** Panel width expressed in dp (uses the running panel's own width when inside it). */
    public static float panelWidthDp(Activity act) {
        int w = panelWidth(act);
        float d = 1f;
        try {
            d = act.getResources().getDisplayMetrics().density;
            if (d <= 0f) d = 1f;
        } catch (Throwable ignored) {
        }
        return w / d;
    }

    /** True when the panel is narrow enough (<330dp) to need compact paddings and fonts. */
    public static boolean isCompactPanel(Activity act) {
        return isLeftPanel(act) && panelWidthDp(act) < 330f;
    }

    /** True when the activity was started as a left-edge panel from the landscape home. */
    public static boolean isLeftPanel(Activity act) {
        if (act == null || act.getIntent() == null) return false;
        try {
            return act.getIntent().getBooleanExtra(EXTRA_LEFT_PANEL, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * v7.2b: starts {@code intent} as a left-edge panel that slides in from the left and
     * overlays the home page; the home content is no longer pushed to the right. Returns the
     * panel width (the screen's short edge, i.e. the portrait width).
     */
    public static int openLeftPanel(final Activity home, final View content, Intent intent) {
        if (home == null || intent == null) return 0;
        final int w = panelWidth(home);
        intent.putExtra(EXTRA_LEFT_PANEL, true);
        intent.putExtra(EXTRA_LEFT_PANEL_WIDTH, w);
        home.startActivity(intent);
        // only the incoming panel animates: the home page underneath stays still
        try {
            home.overridePendingTransition(R.anim.slide_in_from_left, 0);
        } catch (Throwable ignored) {
        }
        return w;
    }

    /**
     * Pins a phone-shaped panel activity to the left edge of the landscape screen. v7.2c: the
     * rest of the screen is dimmed by a dark scrim (FLAG_DIM_BEHIND) so the panel stands out;
     * touches outside the panel are swallowed (no FLAG_NOT_TOUCH_MODAL) and reported as
     * ACTION_OUTSIDE so the panel can close — the home page underneath is never touched.
     * Call after setContentView and after the activity's own system-bar setup.
     */
    public static void setupLeftPanel(Activity act) {
        if (act == null || !isLeftPanel(act)) return;
        try {
            int w = act.getIntent().getIntExtra(EXTRA_LEFT_PANEL_WIDTH, 0);
            if (w <= 0) w = panelWidth(act);
            Window win = act.getWindow();
            if (win == null || w <= 0) return;
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (Build.VERSION.SDK_INT >= 21) {
                // keep the panel surface translucent over the home page
                win.setFormat(PixelFormat.TRANSLUCENT);
            }
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = w;
            lp.height = WindowManager.LayoutParams.MATCH_PARENT;
            lp.gravity = Gravity.LEFT | Gravity.TOP;
            lp.x = 0;
            lp.y = 0;
            if (Build.VERSION.SDK_INT >= 28) {
                // v7.2d: draw into the left short-edge cutout zone instead of being pushed
                // 144px inward by the system display frame on hole-punch phones.
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
            boolean night = false;
            try {
                night = RssColors.isNight(act);
            } catch (Throwable ignored) {
            }
            lp.dimAmount = night ? 0.58f : 0.42f;
            win.setAttributes(lp);
        } catch (Throwable ignored) {
        }
    }

    /**
     * v7.2c: closes the panel when the dimmed area outside it is tapped. The panel window is
     * touch-modal (no FLAG_NOT_TOUCH_MODAL) so the home page underneath never receives the
     * stray tap; because the window only covers the panel bounds, taps on the dimmed area
     * still arrive at the activity as normal DOWN events with x >= panel width.
     */
    public static boolean handleOutsideTouch(Activity act, android.view.MotionEvent ev) {
        if (act == null || ev == null) return false;
        if (!isLeftPanel(act)) return false;
        int action = ev.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_OUTSIDE) {
            act.finish();
            return true;
        }
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            int w = 0;
            try {
                w = act.getIntent().getIntExtra(EXTRA_LEFT_PANEL_WIDTH, 0);
            } catch (Throwable ignored) {
            }
            if (w <= 0) w = panelWidth(act);
            if (w > 0 && ev.getX() >= w) {
                act.finish();
                return true;
            }
        }
        return false;
    }

    /**
     * v7.2e: icon rail width in dp from the landscape short-edge dp. Kept unchanged in
     * v7.2m — the rail itself is never narrowed or moved; the tag bar shifts left into
     * the rail's unused right-hand margin instead.
     */
    public static float sideRailWidthDp(float shortDp) {
        if (shortDp >= 600f) return 44f;
        return Math.max(40f, Math.min(46f, shortDp * 0.10f));
    }

    /** v7.2e: touch button size inside the icon rail in dp. */
    public static float sideButtonSizeDp(float shortDp) {
        return Math.min(46f, sideRailWidthDp(shortDp) - 2f);
    }

    /**
     * v7.2m: leftward shift (dp) of the whole category strip + list + detail relative to
     * the unchanged icon rail. The rail's icon is centred in its 36dp box, so its right
     * half leaves an obvious blank strip before the tags; pulling the tag column left by
     * this adaptive amount closes that gap without touching the rail or shrinking the
     * selected chip, while giving the reclaimed width to the article detail pane.
     */
    public static float tagShiftLeftDp(float shortDp) {
        // A 24dp stock glyph centred in the rail has its visual right edge at railW/2 + 12dp;
        // leave ~2dp breathing room before the tag column so the icon is never overlapped.
        return Math.max(4f, sideRailWidthDp(shortDp) * 0.5f - 14f);
    }

    /** v7.2p: idle delay before the on-demand article toolbar fades out again, in ms. */
    public static long menuAutoHideMs() {
        return 2800L;
    }

    /** v7.2e: adaptive vertical tag row height in dp. */
    public static float tabRowHeightDp(float shortDp) {
        if (shortDp >= 600f) return 48f;
        return Math.max(40f, Math.min(46f, shortDp * 0.12f));
    }

    /** v7.2j/v7.2q: compact toolbar button size in dp (34-38dp phone, 40dp tablet). */
    public static float menuButtonSizeDp(float shortDp) {
        if (shortDp >= 600f) return 40f;
        return Math.max(34f, Math.min(38f, shortDp * 0.10f));
    }

    /** v7.2m: horizontal label padding inside a vertical tag in dp (centred, symmetric). */
    public static int tabHorizontalPadDp(float shortDp) {
        return shortDp >= 600f ? 14 : 10;
    }

    /**
     * v7.2m: baseline outer width (dp) of the selected chip — the v7.2k size so the
     * selected box is never shrunk. Tablet 75dp, phone clamped to 58-68dp from the short
     * edge. Only grows when a longer / larger-font label actually needs more room.
     */
    public static float chipBaseWidthDp(float shortDp) {
        if (shortDp >= 600f) return 75f;
        return Math.max(58f, Math.min(68f, shortDp * 0.17f));
    }

    /**
     * v7.2m: symmetric gap (dp) between the chip outer frame and the tag column edge.
     * Kept tiny so the pill sits close to the left icon rail with no obvious blank strip,
     * while the chip itself keeps its full v7.2k width and stays perfectly centred.
     */
    public static float verticalChipSidePadDp(float shortDp) {
        return 1f;
    }

    /**
     * v7.2m: full-size chip width (dp) driven by the widest measured label, never smaller
     * than the v7.2k baseline so the selected box is not shrunk. Grows to fit the label plus
     * symmetric padding and a breathing margin, so large font scales (e.g. 1.15) never
     * ellipsize a tag such as "全部 (4)".
     */
    public static float chipWidthDp(float maxLabelWidthPx, float shortDp, float density) {
        float d = density > 0f ? density : 1f;
        float baseDp = chipBaseWidthDp(shortDp);
        float needDp = maxLabelWidthPx > 0f
                ? maxLabelWidthPx / d + 2f * tabHorizontalPadDp(shortDp) + 4f
                : baseDp;
        float maxDp = shortDp >= 600f ? 160f : 130f;
        return Math.max(baseDp, Math.min(maxDp, needDp));
    }

    /**
     * v7.2m: tag column width in px = full-size chip + two tiny side pads. The chip width
     * is decoupled from any left-whitespace squeeze, so removing the blank between the icon
     * rail and the tag bar never shrinks the selected box. Everything to the right of the
     * column shifts left, and the reclaimed width goes to the article detail pane.
     */
    public static int tagColumnWidthPx(float maxLabelWidthPx, float extraPadPx,
                                       float shortDp, float density) {
        float d = density > 0f ? density : 1f;
        float chipDp = chipWidthDp(maxLabelWidthPx, shortDp, density);
        return Math.round((chipDp + 2f * verticalChipSidePadDp(shortDp)) * d);
    }

    /**
     * v7.2l: article list weight — rebalanced so the divider, list and detail pane to the
     * right of the category strip lean left and waste less space; wide phone screens get a
     * slightly larger share than tablets, still driven by the measured aspect ratio.
     */
    public static float landListWeight(float shortDp, float longDp) {
        if (shortDp > 0f && shortDp < 600f && longDp / shortDp >= 1.95f) return 0.98f;
        return 0.88f;
    }

    /** v7.2l: article detail pane weight paired with {@link #landListWeight}. */
    public static float landArticleWeight(float shortDp, float longDp) {
        return (shortDp > 0f && shortDp < 600f && longDp / shortDp >= 1.95f) ? 1.02f : 1.12f;
    }

    /**
     * v7.2e: in landscape let the home window draw into the short-edge display cutout so
     * its left icon rail sits at physical x=0 (no 141px letterbox strip). Restored to
     * DEFAULT in portrait so status-bar layout is unchanged.
     */
    public static void setLandscapeCutout(Activity act, boolean landscape) {
        if (act == null || Build.VERSION.SDK_INT < 28) return;
        try {
            Window win = act.getWindow();
            if (win == null) return;
            WindowManager.LayoutParams lp = win.getAttributes();
            int target = landscape
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            if (lp.layoutInDisplayCutoutMode != target) {
                lp.layoutInDisplayCutoutMode = target;
                win.setAttributes(lp);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Slides a left panel back out to the left, revealing the untouched home page. */
    public static void finishLeftPanel(Activity act) {
        if (act == null || !isLeftPanel(act)) return;
        try {
            act.overridePendingTransition(0, R.anim.slide_out_to_left);
        } catch (Throwable ignored) {
        }
    }
}
