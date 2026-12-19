package com.smartisan.reader.rss;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

/**
 * Color helper that resolves the current (light/dark) palette at runtime.
 * Night values are read from the matching resources so the RSS UI keeps the
 * original light look while following the system dark theme.
 *
 * v5.6.17: secondary / tertiary text and the accent colour were recalculated against the
 * WCAG 2.1 contrast formula so every text token reaches at least 4.5:1 (AA) on every
 * surface it is drawn on (white / #F2F3F5 settings page / #F1F2F4 inset panel / #F0F1F4
 * segment track in light; #121212 / #232323 / #2F2F2F / #333333 in dark).
 */
public final class RssColors {

    // ---- v5.6.17: accessible palette tokens (solid sRGB, exposed for contrast tests) ----
    /** Light secondary text (#5C5C5C: 6.69:1 on white, 6.02:1 on the settings page). */
    public static final int LIGHT_SUMMARY = 0xff5c5c5c;
    /** Light tertiary / meta text (#6B6B6B: 5.33:1 on white, 4.80:1 on the settings page). */
    public static final int LIGHT_META = 0xff6b6b6b;
    /** Light accent fill / accent text (#4067CC: 5.21:1 with white, 4.69:1 on the settings page). */
    public static final int LIGHT_ACCENT = 0xff4067cc;
    /** Night secondary text (#A6A6A6: 6.46:1 on cards, 5.19:1 on the segment track). */
    public static final int DARK_SUMMARY = 0xffa6a6a6;
    /** Night tertiary / meta text (#A0A0A0: 6.01:1 on cards, 4.83:1 on the segment track). */
    public static final int DARK_META = 0xffa0a0a0;
    /** Night accent fill (#4470D4: 4.65:1 with white text, 3.38:1 against cards). */
    public static final int DARK_ACCENT = 0xff4470d4;
    /** Night accent text (#7FA3F0: 6.29:1 on cards, 5.05:1 on the segment track). */
    public static final int DARK_ACCENT_TEXT = 0xff7fa3f0;
    /** v5.6.19: pressed state of the light accent fill (#3559B8: white text 6.42:1). */
    public static final int LIGHT_ACCENT_PRESSED = 0xff3559b8;
    /** v5.6.19: pressed state of the night accent fill (#3D66C8: white text 5.34:1). */
    public static final int DARK_ACCENT_PRESSED = 0xff3d66c8;

    // ---- v5.6.20: home category bar & tactile capsule tokens ----
    /** Category strip surface: a soft vertical gradient with a hairline bottom edge. */
    public static final int TAB_BAR_TOP_LIGHT = 0xffffffff;
    public static final int TAB_BAR_BOTTOM_LIGHT = 0xfff4f6f9;
    public static final int TAB_BAR_LINE_LIGHT = 0xffdde1e8;
    public static final int TAB_BAR_TOP_DARK = 0xff212121;
    public static final int TAB_BAR_BOTTOM_DARK = 0xff161616;
    public static final int TAB_BAR_LINE_DARK = 0xff2e2e2e;

    /** Raised selected pill: glossy top, slightly cooler bottom, hairline bevel border. */
    public static final int TAB_PILL_TOP_LIGHT = 0xffffffff;
    public static final int TAB_PILL_BOTTOM_LIGHT = 0xffecf0f5;
    public static final int TAB_PILL_BORDER_LIGHT = 0xffc2cad6;
    public static final int TAB_PILL_TOP_DARK = 0xff303030;
    public static final int TAB_PILL_BOTTOM_DARK = 0xff242424;
    public static final int TAB_PILL_BORDER_DARK = 0xff454545;

    /** Pressed pill: recessed shading (darker top edge, lighter body) with a softer border. */
    public static final int TAB_PILL_PRESS_TOP_LIGHT = 0xffdfe4ec;
    public static final int TAB_PILL_PRESS_BOTTOM_LIGHT = 0xffeaeef4;
    public static final int TAB_PILL_PRESS_BORDER_LIGHT = 0xffb8c1cf;
    public static final int TAB_PILL_PRESS_TOP_DARK = 0xff242424;
    public static final int TAB_PILL_PRESS_BOTTOM_DARK = 0xff2c2c2c;
    public static final int TAB_PILL_PRESS_BORDER_DARK = 0xff3a3a3a;

    /** Inner top highlight of the raised pill (light pill is already white, so no-op there). */
    public static final int TAB_PILL_HIGHLIGHT_LIGHT = 0x00ffffff;
    public static final int TAB_PILL_HIGHLIGHT_DARK = 0x24ffffff;

    /** Soft drop shadow under the raised pill. */
    public static final int TAB_SHADOW_LIGHT = 0x26000000;
    public static final int TAB_SHADOW_DARK = 0x80000000;

    private RssColors() {
    }

    /** WCAG 2.1 relative luminance of an opaque ARGB colour (alpha ignored). */
    public static double luminance(int color) {
        return 0.2126 * channel((color >> 16) & 0xff)
                + 0.7152 * channel((color >> 8) & 0xff)
                + 0.0722 * channel(color & 0xff);
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG 2.1 contrast ratio between two opaque ARGB colours (1.0 – 21.0). */
    public static double contrastRatio(int fg, int bg) {
        double a = luminance(fg);
        double b = luminance(bg);
        double hi = Math.max(a, b);
        double lo = Math.min(a, b);
        return (hi + 0.05) / (lo + 0.05);
    }

    public static boolean isNight(Context ctx) {
        if (ctx == null) return false;
        // App-level theme override (settings panel) takes precedence over the system uiMode.
        try {
            String mode = RssPrefs.themeMode(ctx);
            if (RssPrefs.THEME_DARK.equals(mode)) return true;
            if (RssPrefs.THEME_LIGHT.equals(mode)) return false;
        } catch (Throwable ignored) {
        }
        try {
            int mode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mode == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }

    private static int color(Context ctx, int light, int dark) {
        return isNight(ctx) ? dark : light;
    }

    /** TitleBar background (TitleBar.b() hardcodes white). */
    public static int titleBarBg(android.view.View v) {
        if (v == null) return 0xffffffff;
        return color(v.getContext(), 0xffffffff, 0xff1b1b1b);
    }

    /** v5.6.17: title bar surface as a plain colour (used to extend the header behind the status bar). */
    public static int titleBarBg(Context ctx) {
        return color(ctx, 0xffffffff, 0xff1b1b1b);
    }

    /** Page / list background. */
    public static int pageBg(Context ctx) {
        return color(ctx, 0xffffffff, 0xff1b1b1b);
    }

    /** Pressed row background. */
    public static int pressedBg(Context ctx) {
        return color(ctx, 0xfff5f5f5, 0xff262626);
    }

    /** Title text (unread). */
    public static int title(Context ctx) {
        return color(ctx, 0xcc000000, 0xfff2f2f2);
    }

    /** Title text (read). Light 0x99000000 -> #666666 (5.74:1 on white); night #B3B3B3 (6.03:1 on the track). */
    public static int titleRead(Context ctx) {
        return color(ctx, 0x99000000, 0xffb3b3b3);
    }

    /** Summary text. */
    public static int summary(Context ctx) {
        return color(ctx, LIGHT_SUMMARY, DARK_SUMMARY);
    }

    /** Meta / author text. */
    public static int meta(Context ctx) {
        return color(ctx, LIGHT_META, DARK_META);
    }

    /** Empty / hint text. */
    public static int hint(Context ctx) {
        return color(ctx, LIGHT_META, DARK_META);
    }

    /** Accent fill (selected chip, unread dot, primary button) — white text on it stays ≥ 4.5:1. */
    public static int accent(Context ctx) {
        return color(ctx, LIGHT_ACCENT, DARK_ACCENT);
    }

    /** Accent foreground text (links, dialog actions): the light fill works on white; the night
     *  fill is too dark for text on dark surfaces, so a lighter blue is used instead. */
    public static int accentText(Context ctx) {
        return color(ctx, LIGHT_ACCENT, DARK_ACCENT_TEXT);
    }

    /** v5.6.19: pressed state of an accent-filled button (white label stays ≥ 4.5:1). */
    public static int accentPressed(Context ctx) {
        return color(ctx, LIGHT_ACCENT_PRESSED, DARK_ACCENT_PRESSED);
    }

    /** Danger action text (delete / destructive confirm). */
    public static int danger(Context ctx) {
        return color(ctx, 0xffe54b4b, 0xffff6b6b);
    }

    /** Error text. */
    public static int error(Context ctx) {
        return color(ctx, 0xffc0392b, 0xffe57373);
    }

    /** White-on-accent text (button labels). */
    public static int onAccent(Context ctx) {
        return 0xffffffff;
    }

    /** Dialog surface. */
    public static int dialogBg(Context ctx) {
        return color(ctx, 0xffffffff, 0xff242424);
    }

    /** Dialog divider. */
    public static int dialogDivider(Context ctx) {
        return color(ctx, 0xffebebeb, 0xff333333);
    }

    /** Dialog title. */
    public static int dialogTitle(Context ctx) {
        return color(ctx, 0xff222222, 0xfff2f2f2);
    }

    /** Dialog body text. */
    public static int dialogMessage(Context ctx) {
        return color(ctx, 0xff505050, 0xffb8b8b8);
    }

    /** Dialog action (accent). */
    public static int dialogAction(Context ctx) {
        return color(ctx, LIGHT_ACCENT, DARK_ACCENT_TEXT);
    }

    /** Dialog pressed item background. */
    public static int dialogItemPressed(Context ctx) {
        return color(ctx, 0xfff5f5f5, 0xff333333);
    }

    /** Dialog input background. */
    public static int dialogInputBg(Context ctx) {
        return color(ctx, 0xfff5f5f5, 0xff2f2f2f);
    }

    /** Dialog input text. */
    public static int dialogInputText(Context ctx) {
        return color(ctx, 0xff222222, 0xfff2f2f2);
    }

    /** Dialog input hint. */
    public static int dialogInputHint(Context ctx) {
        return color(ctx, LIGHT_META, DARK_META);
    }

    /** State view primary line — v5.6.19: readable (≥ 5.7:1) instead of the old 20% black. */
    public static int statePrimary(Context ctx) {
        return titleRead(ctx);
    }

    /** State view secondary line — v5.6.19: readable (≥ 5.3:1) instead of the old 12% black. */
    public static int stateSecondary(Context ctx) {
        return meta(ctx);
    }

    /** Settings page background: a light gray so the white setting cards stand out. */
    public static int settingsBg(Context ctx) {
        return color(ctx, 0xfff2f3f5, 0xff121212);
    }

    /** Settings card surface. */
    public static int cardBg(Context ctx) {
        return color(ctx, 0xffffffff, 0xff232323);
    }

    /** Hairline divider inside a settings card. */
    public static int divider(Context ctx) {
        return color(ctx, 0xffececec, 0xff333333);
    }

    /** Segmented control track (inside a white settings card). */
    public static int segmentBg(Context ctx) {
        return color(ctx, 0xfff0f1f4, 0xff333333);
    }

    /** v5.6.17: inset preview panel inside a settings card (a touch deeper than dialogInputBg). */
    public static int panelBg(Context ctx) {
        return color(ctx, 0xfff1f2f4, 0xff2f2f2f);
    }

    /** List thumbnail placeholder while the image loads. */
    public static int thumbPlaceholder(Context ctx) {
        return color(ctx, 0xffe5e5e5, 0xff333333);
    }

    /** Hairline border drawn around rounded list thumbnails (keeps bright photos readable). */
    public static int thumbBorder(Context ctx) {
        return color(ctx, 0x14000000, 0x1affffff);
    }

    /** Loading overlay background. */
    public static int loadingBg(Context ctx) {
        return color(ctx, 0xffffffff, 0xff1b1b1b);
    }

    // ---- v5.6.20: home category strip / tactile capsule palette ----

    public static int tabBarTop(Context ctx) {
        return color(ctx, TAB_BAR_TOP_LIGHT, TAB_BAR_TOP_DARK);
    }

    public static int tabBarBottom(Context ctx) {
        return color(ctx, TAB_BAR_BOTTOM_LIGHT, TAB_BAR_BOTTOM_DARK);
    }

    public static int tabBarLine(Context ctx) {
        return color(ctx, TAB_BAR_LINE_LIGHT, TAB_BAR_LINE_DARK);
    }

    /** Thin top highlight line of the bar (dark only; the light bar already starts at white). */
    public static int tabBarHighlight(Context ctx) {
        return color(ctx, 0x00ffffff, 0x0fffffff);
    }

    public static int tabPillTop(Context ctx) {
        return color(ctx, TAB_PILL_TOP_LIGHT, TAB_PILL_TOP_DARK);
    }

    public static int tabPillBottom(Context ctx) {
        return color(ctx, TAB_PILL_BOTTOM_LIGHT, TAB_PILL_BOTTOM_DARK);
    }

    public static int tabPillBorder(Context ctx) {
        return color(ctx, TAB_PILL_BORDER_LIGHT, TAB_PILL_BORDER_DARK);
    }

    public static int tabPillPressTop(Context ctx) {
        return color(ctx, TAB_PILL_PRESS_TOP_LIGHT, TAB_PILL_PRESS_TOP_DARK);
    }

    public static int tabPillPressBottom(Context ctx) {
        return color(ctx, TAB_PILL_PRESS_BOTTOM_LIGHT, TAB_PILL_PRESS_BOTTOM_DARK);
    }

    public static int tabPillPressBorder(Context ctx) {
        return color(ctx, TAB_PILL_PRESS_BORDER_LIGHT, TAB_PILL_PRESS_BORDER_DARK);
    }

    public static int tabPillHighlight(Context ctx) {
        return color(ctx, TAB_PILL_HIGHLIGHT_LIGHT, TAB_PILL_HIGHLIGHT_DARK);
    }

    public static int tabShadow(Context ctx) {
        return color(ctx, TAB_SHADOW_LIGHT, TAB_SHADOW_DARK);
    }

    /** Unselected category label (titleRead: 5.4:1 on the light bar, 8.5:1 on the night bar). */
    public static int tabText(Context ctx) {
        return titleRead(ctx);
    }

    /** Selected category label on the raised pill (light #4067CC 4.73:1; night #7FA3F0 5.28:1). */
    public static int tabSelectedText(Context ctx) {
        return accentText(ctx);
    }
}
