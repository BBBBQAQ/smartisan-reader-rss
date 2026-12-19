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

/**
 * Edge-to-edge / system bar helper.
 *
 * Android 15 (targetSdk 35) forces edge-to-edge: the window extends behind the
 * status and navigation bars. This helper keeps the original layout intact by
 * adding top/bottom padding equal to the system bar insets, and switches the
 * status bar icon colour according to the day/night mode.
 */
public final class RssSystemBars {

    private static final String INSET_TAG = "rss_insets_applied";

    private RssSystemBars() {
    }

    /** Call after setContentView(). */
    public static void apply(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            if (Build.VERSION.SDK_INT >= 21) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                if (Build.VERSION.SDK_INT < 35) {
                    window.setStatusBarColor(getStatusBarColor(activity));
                    window.setNavigationBarColor(getNavBarColor(activity));
                } else {
                    // Android 15+ draws edge-to-edge; the status/navigation bar areas
                    // are transparent and show the window background behind the padding.
                    window.setStatusBarColor(0);
                    window.setNavigationBarColor(0);
                    window.setBackgroundDrawable(new ColorDrawable(getStatusBarColor(activity)));
                }
            }
            if (Build.VERSION.SDK_INT >= 23) {
                updateLightStatusBar(activity);
            }
            if (Build.VERSION.SDK_INT >= 35) {
                applyInsetsPadding(activity);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Replaces the legacy window background (BaseFragment.onAttach used
     * @color/black) so the window behind the content follows day/night mode.
     */
    public static void applyWindowBackground(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            if (Build.VERSION.SDK_INT >= 35) {
                // The status bar area is transparent and shows the window background.
                window.setBackgroundDrawable(new ColorDrawable(getStatusBarColor(activity)));
            } else {
                boolean night = RssColors.isNight(activity);
                window.setBackgroundDrawable(new ColorDrawable(night ? 0xff141414 : 0xff000000));
            }
        } catch (Throwable ignored) {
        }
    }

    private static int getStatusBarColor(Activity activity) {
        return RssColors.isNight(activity) ? 0xff1b1b1b : 0xffffffff;
    }

    private static int getNavBarColor(Activity activity) {
        if (RssColors.isNight(activity)) return 0xff1b1b1b;
        return 0xfff5f5f5;
    }

    /** Dark icons on light background; light icons on dark background. */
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
            } else if (Build.VERSION.SDK_INT >= 23) {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (night) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Add padding to the root content view so it does not draw under the system bars.
     */
    private static void applyInsetsPadding(final Activity activity) {
        try {
            final View content = activity.findViewById(android.R.id.content);
            if (content == null) return;
            if (INSET_TAG.equals(content.getTag())) return;
            content.setTag(INSET_TAG);
            content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int top = 0;
                    int bottom = 0;
                    int left = 0;
                    int right = 0;
                    if (Build.VERSION.SDK_INT >= 30) {
                        android.graphics.Insets bars = insets.getInsets(
                                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                        top = bars.top;
                        bottom = bars.bottom;
                        left = bars.left;
                        right = bars.right;
                    } else {
                        top = insets.getSystemWindowInsetTop();
                        bottom = insets.getSystemWindowInsetBottom();
                        left = insets.getSystemWindowInsetLeft();
                        right = insets.getSystemWindowInsetRight();
                    }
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
}
