package com.smartisan.reader.rss;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import com.smartisan.reader.R;

/**
 * Edge-to-edge / system bar helper.
 *
 * v5.6.17: true edge-to-edge on every supported API level. The window background and the
 * page content extend behind both system bars (transparent status bar from API 21, transparent
 * navigation bar from API 29); each RSS page listens for the bar insets and pads its own
 * header / scrolling content instead of leaving opaque strips at the top or bottom.
 */
public final class RssSystemBars {

    private RssSystemBars() {
    }

    private static final String INSET_TAG = "rss_insets_applied";

    /** Callback reporting the system bar insets (px) a page has to handle itself. */
    public interface InsetsListener {
        void onInsets(int left, int top, int right, int bottom);
    }

    /**
     * Entry point called from the patched {@code BaseActivity.setContentView(int)}.
     *
     * v5.6.18: the home shell ({@code activity_main}: {@code title_bar_normal} +
     * {@code line_above_titlebar} + {@code fragment_container}) now uses the same true
     * edge-to-edge treatment as the RSS pages: transparent status / navigation bars, the
     * title bar surface extends behind the status bar, and the list runs under the
     * navigation bar (its inset is consumed as list bottom padding in {@code RssFragment}).
     * Other legacy activities keep the opaque bar tinting.
     */
    public static void apply(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            View titleBar = null;
            try {
                titleBar = activity.findViewById(R.id.title_bar_normal);
            } catch (Throwable ignored) {
            }
            if (titleBar != null) {
                applyShell(activity, titleBar);
                return;
            }
        } catch (Throwable ignored) {
        }
        legacyApply(activity);
    }

    /**
     * v5.6.18: edge-to-edge for the home shell. The window background and the root view use
     * the title bar surface colour so the status bar area reads as one continuous header;
     * the legacy hairline above the title bar is removed and the title bar is offset by the
     * status bar inset. The bottom inset is handled by the hosted fragment (list padding).
     */
    private static void applyShell(final Activity activity, final View titleBar) {
        final int pageBg = RssColors.pageBg(activity);
        apply(activity, pageBg);
        final View fakeBar = activity.findViewById(R.id.fake_radiogroup);
        View aboveLine = activity.findViewById(R.id.line_above_titlebar);
        if (aboveLine != null) aboveLine.setVisibility(View.GONE);
        final View content = activity.findViewById(android.R.id.content);
        if (content instanceof ViewGroup) {
            View root = ((ViewGroup) content).getChildAt(0);
            if (root != null) root.setBackgroundColor(RssColors.titleBarBg(activity));
        }
        listen(content, new InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) titleBar.getLayoutParams();
                if (lp != null && (lp.topMargin != top || lp.leftMargin != left || lp.rightMargin != right)) {
                    lp.topMargin = top;
                    lp.leftMargin = left;
                    lp.rightMargin = right;
                    titleBar.setLayoutParams(lp);
                }
                if (fakeBar != null) {
                    ViewGroup.MarginLayoutParams flp = (ViewGroup.MarginLayoutParams) fakeBar.getLayoutParams();
                    if (flp != null && (flp.topMargin != top || flp.leftMargin != left || flp.rightMargin != right)) {
                        flp.topMargin = top;
                        flp.leftMargin = left;
                        flp.rightMargin = right;
                        fakeBar.setLayoutParams(flp);
                    }
                }
            }
        });
    }

    /**
     * Legacy bar tinting kept for the remaining original-shell activities that do not use
     * the home layout: opaque status / navigation bar colours and, on Android 15+, content
     * padding so they stay clear of the system bars.
     */
    private static void legacyApply(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            if (Build.VERSION.SDK_INT >= 21) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                if (Build.VERSION.SDK_INT < 35) {
                    window.setStatusBarColor(legacyStatusBarColor(activity));
                    window.setNavigationBarColor(legacyNavBarColor(activity));
                } else {
                    // Android 15+ draws edge-to-edge; the status/navigation bar areas
                    // are transparent and show the window background behind the padding.
                    window.setStatusBarColor(0);
                    window.setNavigationBarColor(0);
                    window.setBackgroundDrawable(new ColorDrawable(legacyStatusBarColor(activity)));
                }
            }
            if (Build.VERSION.SDK_INT >= 23) {
                updateLightStatusBar(activity);
            }
            if (Build.VERSION.SDK_INT >= 35) {
                applyDisplayCutoutMode(window);
                applyInsetsPadding(activity);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Replaces the legacy window background (BaseFragment.onAttach used @color/black)
     * so the window behind the content follows day/night mode.
     * v5.6.18: always the page colour — with edge-to-edge the window background is what
     * shows behind the transparent system bars on the home page, so it must match the
     * header / list surface instead of painting a black strip.
     */
    public static void applyWindowBackground(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            window.setBackgroundDrawable(new ColorDrawable(RssColors.pageBg(activity)));
        } catch (Throwable ignored) {
        }
    }

    private static int legacyStatusBarColor(Activity activity) {
        return RssColors.isNight(activity) ? 0xff1b1b1b : 0xffffffff;
    }

    private static int legacyNavBarColor(Activity activity) {
        if (RssColors.isNight(activity)) return 0xff1b1b1b;
        return 0xfff5f5f5;
    }

    /** Legacy Android 15 padding for the original shell: offsets content by the bar insets. */
    private static void applyInsetsPadding(final Activity activity) {
        try {
            final View content = activity.findViewById(android.R.id.content);
            if (content == null) return;
            if (INSET_TAG.equals(content.getTag())) return;
            content.setTag(INSET_TAG);
            content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int[] b = extractBarInsets(insets, true);
                    int left = b[0], top = b[1], right = b[2], bottom = b[3];
                    if (v.getPaddingLeft() != left || v.getPaddingTop() != top
                            || v.getPaddingRight() != right || v.getPaddingBottom() != bottom) {
                        v.setPadding(left, top, right, bottom);
                    }
                    return insets;
                }
            });
            content.requestApplyInsets();
        } catch (Throwable ignored) {
        }
    }

    /** True when the content is drawn behind a transparent status bar (API 21+). */
    public static boolean statusBarOverlays() {
        return Build.VERSION.SDK_INT >= 21;
    }

    /** True when the content is drawn behind a transparent navigation bar (API 29+). */
    public static boolean navBarOverlays() {
        return Build.VERSION.SDK_INT >= 29;
    }

    /**
     * Allows edge-to-edge content to extend into the display cutout (notch / punch-hole)
     * area on Android 9+ instead of leaving a black letterbox strip.
     */
    private static void applyDisplayCutoutMode(Window window) {
        if (window == null || Build.VERSION.SDK_INT < 28) return;
        try {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp == null) return;
            int mode = Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            if (lp.layoutInDisplayCutoutMode != mode) {
                lp.layoutInDisplayCutoutMode = mode;
                window.setAttributes(lp);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Extracts {@code [left, top, right, bottom]} safe insets for system bars + display cutout.
     * On API 30+ uses {@link WindowInsets#getInsets(int)} so soft-keyboard (IME) height is
     * never mixed into the navigation bar inset; on API 21-29 falls back to legacy getters
     * merged with {@link android.view.DisplayCutout}.
     */
    @SuppressWarnings("deprecation")
    private static int[] extractBarInsets(WindowInsets insets, boolean includeBottom) {
        if (insets == null || Build.VERSION.SDK_INT < 21) {
            return new int[]{0, 0, 0, 0};
        }
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{
                    bars.left,
                    bars.top,
                    bars.right,
                    includeBottom ? bars.bottom : 0
            };
        }
        int left = insets.getSystemWindowInsetLeft();
        int top = insets.getSystemWindowInsetTop();
        int right = insets.getSystemWindowInsetRight();
        int bottom = includeBottom ? insets.getSystemWindowInsetBottom() : 0;
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                android.view.DisplayCutout cut = insets.getDisplayCutout();
                if (cut != null) {
                    top = Math.max(top, cut.getSafeInsetTop());
                    left = Math.max(left, cut.getSafeInsetLeft());
                    right = Math.max(right, cut.getSafeInsetRight());
                    if (includeBottom) {
                        bottom = Math.max(bottom, cut.getSafeInsetBottom());
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return new int[]{left, top, right, bottom};
    }

    /**
     * Returns the current live system-bar + cutout insets {@code [left, top, right, bottom]}
     * from the activity's decor view, or {@code null} when not yet attached / API &lt; 23.
     */
    public static int[] getCurrentBarInsets(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 23) return null;
        try {
            Window w = activity.getWindow();
            if (w == null) return null;
            View decor = w.getDecorView();
            if (decor == null) return null;
            WindowInsets insets = decor.getRootWindowInsets();
            if (insets == null) return null;
            return extractBarInsets(insets, true);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Makes the window edge-to-edge and tints the system bar icons for the current theme.
     *
     * @param pageBg background colour painted behind the system bars (page background)
     */
    public static void apply(Activity activity, int pageBg) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            // The window background is what shows behind translucent system bars / overscroll.
            window.setBackgroundDrawable(new ColorDrawable(pageBg));
            if (Build.VERSION.SDK_INT >= 21) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                        | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                window.setStatusBarColor(Color.TRANSPARENT);
                applyDisplayCutoutMode(window);
                if (Build.VERSION.SDK_INT >= 30) {
                    // Android 11+: let the framework dispatch the bar insets to the content.
                    window.setDecorFitsSystemWindows(false);
                    window.setNavigationBarColor(Color.TRANSPARENT);
                    if (Build.VERSION.SDK_INT >= 29) window.setNavigationBarContrastEnforced(false);
                } else if (Build.VERSION.SDK_INT >= 29) {
                    // Android 10: transparent bars through the legacy systemUiVisibility flags.
                    window.setNavigationBarColor(Color.TRANSPARENT);
                    window.setNavigationBarContrastEnforced(false);
                    setDecorFlags(window, View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
                } else {
                    // Android 5-9: status bar is transparent; the navigation bar stays an opaque
                    // strip tinted with the page colour so the icons remain readable.
                    window.setNavigationBarColor(pageBg);
                    setDecorFlags(window, View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                }
            }
            if (Build.VERSION.SDK_INT >= 23) {
                updateLightStatusBar(activity);
            }
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private static void setDecorFlags(Window window, int flags) {
        try {
            View decor = window.getDecorView();
            if (decor == null) return;
            decor.setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
    }

    /** Dark icons on light background; light icons on dark background (status + navigation bars). */
    public static void updateLightStatusBar(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            boolean night = RssColors.isNight(activity);
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = window.getInsetsController();
                if (c != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(night ? 0 : mask, mask);
                }
            }
            if (Build.VERSION.SDK_INT >= 23) {
                // v5.6.27: keep the legacy decor flags in sync with the controller. The theme's
                // windowLightStatusBar left LIGHT_STATUS_BAR set on the decor, so clearing the
                // appearance alone still produced dark-on-dark status bar icons in dark mode.
                View decor = window.getDecorView();
                if (decor == null) return;
                int flags = decor.getSystemUiVisibility();
                if (night) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    if (night) {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * v5.6.17+: reports the system bar + display cutout insets to {@code cb}. {@code top}
     * always includes the status bar / display cutout; {@code bottom} is the navigation bar
     * inset only when the content is drawn behind a transparent navigation bar
     * ({@link #navBarOverlays()}), excluding soft-keyboard (IME) insets on API 30+.
     */
    public static void listen(final View anchor, final InsetsListener cb) {
        if (anchor == null || cb == null) return;
        if (Build.VERSION.SDK_INT < 20) return;
        try {
            anchor.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int[] b = extractBarInsets(insets, navBarOverlays());
                    cb.onInsets(b[0], b[1], b[2], b[3]);
                    return insets;
                }
            });
            anchor.requestApplyInsets();
        } catch (Throwable ignored) {
        }
    }
}
