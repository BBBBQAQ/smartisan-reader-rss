package com.smartisan.reader.rss;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import com.smartisan.reader.R;

import java.lang.reflect.Field;
import java.util.List;

import smartisan.widget.TitleBar;

/**
 * v5.6.27: in-place theme application.
 *
 * Switching the app theme used to call Activity.recreate(): the window was torn down and
 * rebuilt, which showed a black frame, dropped the settings scroll position to the top for a
 * frame, and — on returning to the home page — slid the old theme in only to recreate it
 * again. Both RSS pages now re-theme themselves inside the existing Activity (no window
 * recreation, no transition animation), keeping every view instance and scroll offset.
 */
public final class RssTheme {

    private RssTheme() {
    }

    /**
     * Resolves a theme-qualified drawable with the current app theme, independent of the
     * Activity's (possibly stale) Resources configuration.
     */
    public static Drawable drawable(Context ctx, int resId) {
        if (ctx == null) return null;
        try {
            return RssPrefs.themedContext(ctx).getResources().getDrawable(resId);
        } catch (Throwable t) {
            try {
                return ctx.getResources().getDrawable(resId);
            } catch (Throwable t2) {
                return null;
            }
        }
    }

    /**
     * Re-applies the current theme to {@code activity} without recreating it. Returns true
     * when the activity is one of the RSS pages handled here; false means the caller should
     * fall back to recreateForTheme().
     */
    public static boolean refreshInPlace(Activity activity) {
        if (activity == null || activity.isFinishing()) return false;
        if (activity instanceof RssSettingsActivity) {
            ((RssSettingsActivity) activity).rebuildPageKeepingScroll();
            return true;
        }
        if (activity.findViewById(R.id.title_bar_normal) != null) {
            refreshHome(activity);
            RssPrefs.noteThemeApplied(activity);
            return true;
        }
        return false;
    }

    /** Refreshes the home shell (title bar + window bars) and the hosted list in place. */
    public static void refreshHome(Activity activity) {
        if (activity == null) return;
        try {
            RssSystemBars.apply(activity);
        } catch (Throwable ignored) {
        }
        try {
            View fake = activity.findViewById(R.id.fake_radiogroup);
            if (fake != null) fake.setBackgroundColor(RssColors.titleBarBg(activity));
        } catch (Throwable ignored) {
        }
        try {
            View tbView = activity.findViewById(R.id.title_bar_normal);
            if (tbView instanceof TitleBar) rethemeTitleBar((TitleBar) tbView, activity);
        } catch (Throwable ignored) {
        }
        try {
            if (activity instanceof android.support.v4.app.FragmentActivity) {
                android.support.v4.app.Fragment f =
                        ((android.support.v4.app.FragmentActivity) activity)
                                .getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                if (f instanceof RssFragment) ((RssFragment) f).applyTheme();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Home title bar: background, center title colour and the three button icons. */
    private static void rethemeTitleBar(TitleBar tb, Activity activity) {
        tb.setBackgroundColor(RssColors.titleBarBg(activity));
        try {
            tb.setCenterTextColor(RssColors.titleBarText(activity));
        } catch (Throwable ignored) {
        }
        // Right button slots: 0 = customize (settings), 1 = search.
        try {
            setIcon(tb.c(0), activity, R.drawable.home_customize);
        } catch (Throwable ignored) {
        }
        try {
            setIcon(tb.c(1), activity, R.drawable.home_search);
        } catch (Throwable ignored) {
        }
        // Left button (account / subscription management) lives in the private left list.
        try {
            Field f = TitleBar.class.getDeclaredField("m");
            f.setAccessible(true);
            Object v = f.get(tb);
            if (v instanceof List) {
                List<?> left = (List<?>) v;
                if (!left.isEmpty()) setIcon(left.get(0), activity, R.drawable.home_account);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setIcon(Object view, Activity activity, int resId) {
        if (!(view instanceof ImageView)) return;
        Drawable d = drawable(activity, resId);
        if (d != null) ((ImageView) view).setImageDrawable(d);
    }
}
