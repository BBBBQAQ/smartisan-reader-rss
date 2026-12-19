package com.smartisan.reader.rss;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

/**
 * Color helper that resolves the current (light/dark) palette at runtime.
 * Night values are read from the matching resources so the RSS UI keeps the
 * original light look while following the system dark theme.
 */
public final class RssColors {

    private RssColors() {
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

    /** Title text (read). */
    public static int titleRead(Context ctx) {
        return color(ctx, 0x99000000, 0xff8c8c8c);
    }

    /** Summary text. */
    public static int summary(Context ctx) {
        return color(ctx, 0x66000000, 0xff9a9a9a);
    }

    /** Meta / author text. */
    public static int meta(Context ctx) {
        return color(ctx, 0x4d000000, 0xff757575);
    }

    /** Empty / hint text. */
    public static int hint(Context ctx) {
        return color(ctx, 0x66000000, 0xff8c8c8c);
    }

    /** Accent (unread dot, primary button). */
    public static int accent(Context ctx) {
        return color(ctx, 0xff4c75da, 0xff5b86e5);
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
        return color(ctx, 0xff4c75da, 0xff7fa3f0);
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
        return color(ctx, 0xff999999, 0xff808080);
    }

    /** State view primary line (large, faint). */
    public static int statePrimary(Context ctx) {
        return color(ctx, 0x33000000, 0x66ffffff);
    }

    /** State view secondary line. */
    public static int stateSecondary(Context ctx) {
        return color(ctx, 0x1f000000, 0x40ffffff);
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
}
