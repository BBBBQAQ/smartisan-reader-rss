package com.smartisan.reader.rss;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import com.smartisan.reader.R;

import java.lang.reflect.Field;
import java.lang.ref.WeakReference;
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
     * v5.6.45: the home page currently in the back stack, remembered on every resume so a
     * theme switch made in the settings page can re-theme it at once — the user then returns
     * to a page that is already in the new palette instead of watching it change.
     */
    private static WeakReference<Activity> sHomeRef;

    /** v5.6.45: remembers {@code activity} when it is the home page (has the normal title bar). */
    public static void noteHome(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        try {
            if (activity.findViewById(R.id.title_bar_normal) != null) {
                sHomeRef = new WeakReference<Activity>(activity);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * v5.6.45: re-themes the backgrounded home page right now (light views, no rebuild) and
     * marks it as up to date, so returning from the settings page shows the new palette on
     * the first frame and syncTheme() has nothing left to do.
     */
    public static void rethemeBackgroundHome() {
        try {
            final Activity home = sHomeRef != null ? sHomeRef.get() : null;
            if (home == null || home.isFinishing()) return;
            if (android.os.Build.VERSION.SDK_INT >= 17 && home.isDestroyed()) return;
            if (home.findViewById(R.id.title_bar_normal) == null) return;
            final RssFragment frag = findHomeFragment(home);
            if (frag != null && frag.isLandscapeShellActive()) {
                // v7.2ar: landscape settings is a left overlay panel above the home page, so
                // the home page (list + article pane) stays visible beside the panel. Dissolve
                // the home page through the new palette in lockstep with the panel instead of
                // swapping it in a single frame; the article WebView restyles itself in place.
                RssThemeTransition.playPixel(home, RssColors.isNight(home), new Runnable() {
                    @Override
                    public void run() {
                        refreshHome(home, false);
                        RssPrefs.noteThemeApplied(home);
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        RssSystemBars.apply(home);
                    }
                });
                return;
            }
            refreshHome(home, true);
            RssPrefs.noteThemeApplied(home);
        } catch (Throwable ignored) {
        }
    }

    /**
     * v7.2ar: tells the home page that the article typography preferences (size / family /
     * weight) changed. In landscape the settings page is a left panel over the home page and
     * the article pane beside it stays visible, so the open article must be restyled at once
     * instead of waiting for a reopen.
     */
    public static void notifyArticleStyleChanged() {
        try {
            Activity home = sHomeRef != null ? sHomeRef.get() : null;
            if (home == null || home.isFinishing()) return;
            if (android.os.Build.VERSION.SDK_INT >= 17 && home.isDestroyed()) return;
            RssFragment f = findHomeFragment(home);
            if (f != null) f.applyArticleStyleLive();
        } catch (Throwable ignored) {
        }
    }

    private static RssFragment findHomeFragment(Activity activity) {
        try {
            if (activity instanceof android.support.v4.app.FragmentActivity) {
                android.support.v4.app.Fragment f =
                        ((android.support.v4.app.FragmentActivity) activity)
                                .getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                if (f instanceof RssFragment) return (RssFragment) f;
            }
        } catch (Throwable ignored) {
        }
        return null;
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
            ((RssSettingsActivity) activity).rebuildPageWithThemeTransition();
            return true;
        }
        if (activity.findViewById(R.id.title_bar_normal) != null) {
            // v5.6.45: the palette change was already shown on the settings page; the home
            // page underneath is normally re-themed the moment the theme is switched
            // (rethemeBackgroundHome), so this only runs as a fallback. Apply it straight
            // away, synchronously: onResume runs before the page is drawn, so the home page
            // simply appears in the new theme with no second transition to sit through.
            refreshHome(activity, true);
            RssPrefs.noteThemeApplied(activity);
            return true;
        }
        return false;
    }

    /** Refreshes the home shell (title bar + window bars) and the hosted list in place. */
    public static void refreshHome(Activity activity) {
        refreshHome(activity, true);
    }

    private static void refreshHome(Activity activity, boolean applyBars) {
        if (activity == null) return;
        if (applyBars) {
            try {
                RssSystemBars.apply(activity);
            } catch (Throwable ignored) {
            }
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
