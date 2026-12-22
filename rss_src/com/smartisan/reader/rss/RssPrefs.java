package com.smartisan.reader.rss;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Window;

import java.util.WeakHashMap;

/**
 * Central preference helper for the RSS reader: app-level light/dark theme and the
 * reading/list font-size level (shared by the settings panel, the home list and the
 * article page).
 *
 * Theme is stored as an app preference ("light" / "dark"). Because the original app
 * has no AppCompat DayNight delegate, the theme is applied per activity by overriding
 * the Activity's configuration uiMode (so values-night / drawable-night resources
 * resolve correctly) and keeping the window background in sync.
 */
public final class RssPrefs {

    public static final String PREFS = "rss_prefs";
    public static final String KEY_THEME = "theme_mode";
    // v5.6.27: cached GitHub "latest release" result for the About card update hint.
    public static final String KEY_UPDATE_TAG = "update_latest_tag";
    public static final String KEY_UPDATE_URL = "update_latest_url";
    public static final String KEY_UPDATE_AT = "update_checked_at";
    /** Legacy shared size key (pre-v5.4). New installs store the list and article sizes separately. */
    public static final String KEY_FONT = "font_class";
    public static final String KEY_LIST_FONT = "list_font_class";
    /** v5.4: article page font size, independent from the home list size. */
    public static final String KEY_ARTICLE_FONT = "article_font_class";
    /** v6.0: article page font family ("system" / "sans" / "serif"). */
    public static final String KEY_ARTICLE_FONT_FAMILY = "article_font_family";
    /** v6.0: article body weight level index ("0".."3"). */
    public static final String KEY_ARTICLE_FONT_WEIGHT = "article_font_weight";

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    /** v4.3: follow the system day/night setting (same behaviour as "never chosen"). */
    public static final String THEME_SYSTEM = "system";

    // ---- AI summary (v4.2) ----
    public static final String KEY_AI_ENABLED = "ai_enabled";
    public static final String KEY_AI_URL = "ai_url";
    public static final String KEY_AI_KEY = "ai_key";
    public static final String KEY_AI_MODEL = "ai_model";
    public static final String KEY_AI_PROMPT = "ai_prompt";
    public static final String AI_DEFAULT_URL = "https://api.openai.com/v1";
    public static final String AI_DEFAULT_MODEL = "gpt-4o-mini";
    public static final String AI_DEFAULT_PROMPT =
            "请用简体中文总结下面这篇文章，输出 3 到 5 条要点，每条一行，以「- 」开头；"
            + "最后用一句话给出总体结论。不要输出标题，不要重复原文。";

    // v4.7: collapsible settings modules remember their expanded state
    public static final String KEY_UI_AI_EXPANDED = "ui_ai_expanded";

    // ---- AI translation (v5.4) ----
    /** v5.5.4: translation mode — "always" (translate every article on open) or "manual" (title-bar button). */
    public static final String KEY_AI_TR_MODE = "ai_tr_mode";
    // v5.6.46: "翻译常开" sub-option — also auto-translate content already in the system language.
    public static final String KEY_AI_TR_SAME_LANG = "ai_tr_same_lang";
    public static final String TR_MODE_ALWAYS = "always";
    public static final String TR_MODE_MANUAL = "manual";
    public static final String KEY_AI_TR_URL = "ai_tr_url";
    public static final String KEY_AI_TR_KEY = "ai_tr_key";
    public static final String KEY_AI_TR_MODEL = "ai_tr_model";
    public static final String KEY_AI_TR_PROMPT = "ai_tr_prompt";
    public static final String KEY_UI_AI_TR_EXPANDED = "ui_ai_tr_expanded";
    public static final String AI_TR_DEFAULT_PROMPT =
            "请将下面这段文字翻译成简体中文；如果原文已经是简体中文，则翻译成英文。"
            + "只输出译文本身，不要解释，不要加引号或任何前缀。";

    /** v5.4: five size levels, shared by the home list and the article page independently. */
    public static final String[] FONT_CLASSES = {"screen-xs", "screen-s", "", "screen-xl", "screen-xxl"};
    public static final String[] FONT_LABELS = {"特小", "小", "标准", "大", "特大"};

    // ---- v6.0: article page font family / weight ----
    public static final String FONT_FAMILY_SYSTEM = "system";
    public static final String FONT_FAMILY_SANS = "sans";
    public static final String FONT_FAMILY_SERIF = "serif";
    public static final String[] FONT_FAMILY_KEYS = {FONT_FAMILY_SYSTEM, FONT_FAMILY_SANS, FONT_FAMILY_SERIF};
    public static final String[] FONT_FAMILY_LABELS = {"跟随系统", "思源黑体", "思源宋体"};
    public static final String[] FONT_WEIGHT_KEYS = {"light", "regular", "medium", "bold"};
    public static final String[] FONT_WEIGHT_LABELS = {"细体", "标准", "中等", "粗体"};

    private RssPrefs() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- theme ----

    /** Saved app theme mode: "light" / "dark", {@link #THEME_SYSTEM} when chosen explicitly, or null when unset. */
    public static String themeMode(Context ctx) {
        if (ctx == null) return null;
        try {
            String v = sp(ctx).getString(KEY_THEME, null);
            if (THEME_DARK.equals(v) || THEME_LIGHT.equals(v) || THEME_SYSTEM.equals(v)) return v;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** True when the theme is set to follow the system (explicitly or never chosen). */
    public static boolean isSystemTheme(Context ctx) {
        String mode = themeMode(ctx);
        return mode == null || THEME_SYSTEM.equals(mode);
    }

    public static boolean isDark(Context ctx) {
        String mode = themeMode(ctx);
        if (THEME_DARK.equals(mode)) return true;
        if (THEME_LIGHT.equals(mode)) return false;
        if (ctx == null) return false;
        try {
            int ui = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return ui == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setTheme(Context ctx, boolean dark) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_THEME, dark ? THEME_DARK : THEME_LIGHT).commit();
    }

    /** v4.3: saves the theme mode explicitly (light / dark / system). */
    public static void setThemeMode(Context ctx, String mode) {
        if (ctx == null) return;
        String v = THEME_DARK.equals(mode) ? THEME_DARK
                : (THEME_LIGHT.equals(mode) ? THEME_LIGHT : THEME_SYSTEM);
        // v5.6.45: apply() keeps the in-memory value synchronous for the rebuild that follows
        // while moving the disk write off the UI thread (commit() stalled the tap frame).
        sp(ctx).edit().putString(KEY_THEME, v).apply();
    }

    // ---- v5.6.27: cached latest-release info for the update hint ----

    public static String updateLatestTag(Context ctx) {
        if (ctx == null) return null;
        try {
            return sp(ctx).getString(KEY_UPDATE_TAG, null);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String updateLatestUrl(Context ctx) {
        if (ctx == null) return null;
        try {
            return sp(ctx).getString(KEY_UPDATE_URL, null);
        } catch (Throwable t) {
            return null;
        }
    }

    public static long updateCheckedAt(Context ctx) {
        if (ctx == null) return 0L;
        try {
            return sp(ctx).getLong(KEY_UPDATE_AT, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }

    public static void setUpdateInfo(Context ctx, String tag, String url, long checkedAt) {
        if (ctx == null) return;
        sp(ctx).edit()
                .putString(KEY_UPDATE_TAG, tag)
                .putString(KEY_UPDATE_URL, url)
                .putLong(KEY_UPDATE_AT, checkedAt)
                .commit();
    }

    // ---- AI summary settings ----

    /** Whether the AI summary card is shown on the article page (default: on). */
    public static boolean aiEnabled(Context ctx) {
        if (ctx == null) return true;
        try {
            return sp(ctx).getBoolean(KEY_AI_ENABLED, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setAiEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        sp(ctx).edit().putBoolean(KEY_AI_ENABLED, enabled).commit();
    }

    /** OpenAI-compatible base URL (e.g. https://api.openai.com/v1). */
    public static String aiUrl(Context ctx) {
        if (ctx == null) return AI_DEFAULT_URL;
        try {
            String v = sp(ctx).getString(KEY_AI_URL, null);
            if (v != null && v.trim().length() > 0) return v.trim();
        } catch (Throwable ignored) {
        }
        return AI_DEFAULT_URL;
    }

    public static void setAiUrl(Context ctx, String url) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_URL, url == null ? "" : url.trim()).commit();
    }

    public static String aiKey(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_AI_KEY, "");
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setAiKey(Context ctx, String key) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_KEY, key == null ? "" : key.trim()).commit();
    }

    public static String aiModel(Context ctx) {
        if (ctx == null) return AI_DEFAULT_MODEL;
        try {
            String v = sp(ctx).getString(KEY_AI_MODEL, null);
            if (v != null && v.trim().length() > 0) return v.trim();
        } catch (Throwable ignored) {
        }
        return AI_DEFAULT_MODEL;
    }

    public static void setAiModel(Context ctx, String model) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_MODEL, model == null ? "" : model.trim()).commit();
    }

    /** v4.3: system prompt (user-editable) for the AI summary; falls back to the default text. */
    public static String aiPrompt(Context ctx) {
        if (ctx == null) return AI_DEFAULT_PROMPT;
        try {
            String v = sp(ctx).getString(KEY_AI_PROMPT, null);
            if (v != null && v.trim().length() > 0) return v.trim();
        } catch (Throwable ignored) {
        }
        return AI_DEFAULT_PROMPT;
    }

    /** Saves the custom prompt; null / blank restores the built-in default. */
    public static void setAiPrompt(Context ctx, String prompt) {
        if (ctx == null) return;
        String v = prompt == null ? "" : prompt.trim();
        if (v.length() == 0 || v.equals(AI_DEFAULT_PROMPT)) {
            sp(ctx).edit().remove(KEY_AI_PROMPT).commit();
        } else {
            sp(ctx).edit().putString(KEY_AI_PROMPT, v).commit();
        }
    }

    // ---- v4.7: collapsible settings sections ----

    public static boolean uiAiExpanded(Context ctx) {
        if (ctx == null) return false;
        try {
            return sp(ctx).getBoolean(KEY_UI_AI_EXPANDED, false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setUiAiExpanded(Context ctx, boolean v) {
        if (ctx == null) return;
        sp(ctx).edit().putBoolean(KEY_UI_AI_EXPANDED, v).commit();
    }

    // ---- v5.4: AI translation settings ----
    // v5.5.6: the legacy boolean switch KEY_AI_TR_ENABLED / aiTrEnabled() was removed; the
    // translation mode ("always" / "manual") replaced it in v5.5.4.

    /** v5.5.4: AI translation mode, "manual" by default (keeps the old off-by-default behaviour). */
    public static String aiTrMode(Context ctx) {
        if (ctx == null) return TR_MODE_MANUAL;
        try {
            String v = sp(ctx).getString(KEY_AI_TR_MODE, TR_MODE_MANUAL);
            return TR_MODE_ALWAYS.equals(v) ? TR_MODE_ALWAYS : TR_MODE_MANUAL;
        } catch (Throwable t) {
            return TR_MODE_MANUAL;
        }
    }

    public static void setAiTrMode(Context ctx, String mode) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_TR_MODE,
                TR_MODE_ALWAYS.equals(mode) ? TR_MODE_ALWAYS : TR_MODE_MANUAL).commit();
    }

    /** True when AI translation should switch itself on for every article. */
    public static boolean aiTrAlwaysOn(Context ctx) {
        return TR_MODE_ALWAYS.equals(aiTrMode(ctx));
    }

    /**
     * v5.6.46: "翻译常开" sub-option. True (default, keeps the old behaviour) = auto-translate
     * articles written in the system language too; false = leave those articles in the
     * original text and only auto-translate content in another language.
     */
    public static boolean aiTrSameLang(Context ctx) {
        if (ctx == null) return true;
        try {
            return !"0".equals(sp(ctx).getString(KEY_AI_TR_SAME_LANG, "1"));
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setAiTrSameLang(Context ctx, boolean on) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_TR_SAME_LANG, on ? "1" : "0").apply();
    }

    /** Raw stored translation endpoint ("" when the module follows the AI summary endpoint). */
    public static String aiTrUrlOwn(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_AI_TR_URL, "");
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Effective translation endpoint: its own value, or the AI summary endpoint when unset. */
    public static String aiTrUrl(Context ctx) {
        String own = aiTrUrlOwn(ctx);
        return own.length() > 0 ? own : aiUrl(ctx);
    }

    public static void setAiTrUrl(Context ctx, String url) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_TR_URL, url == null ? "" : url.trim()).commit();
    }

    /** Raw stored translation API key ("" when the module follows the AI summary key). */
    public static String aiTrKeyOwn(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_AI_TR_KEY, "");
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Effective translation API key: its own value, or the AI summary key when unset. */
    public static String aiTrKey(Context ctx) {
        String own = aiTrKeyOwn(ctx);
        return own.length() > 0 ? own : aiKey(ctx);
    }

    public static void setAiTrKey(Context ctx, String key) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_TR_KEY, key == null ? "" : key.trim()).commit();
    }

    /** Raw stored translation model ("" when the module follows the AI summary model). */
    public static String aiTrModelOwn(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_AI_TR_MODEL, "");
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Effective translation model: its own value, or the AI summary model when unset. */
    public static String aiTrModel(Context ctx) {
        String own = aiTrModelOwn(ctx);
        return own.length() > 0 ? own : aiModel(ctx);
    }

    public static void setAiTrModel(Context ctx, String model) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_AI_TR_MODEL, model == null ? "" : model.trim()).commit();
    }

    /** Translation instruction (user-editable), falling back to the built-in default text. */
    public static String aiTrPrompt(Context ctx) {
        if (ctx == null) return AI_TR_DEFAULT_PROMPT;
        try {
            String v = sp(ctx).getString(KEY_AI_TR_PROMPT, null);
            if (v != null && v.trim().length() > 0) return v.trim();
        } catch (Throwable ignored) {
        }
        return AI_TR_DEFAULT_PROMPT;
    }

    /** Saves the custom translation prompt; null / blank / default restores the built-in default. */
    public static void setAiTrPrompt(Context ctx, String prompt) {
        if (ctx == null) return;
        String v = prompt == null ? "" : prompt.trim();
        if (v.length() == 0 || v.equals(AI_TR_DEFAULT_PROMPT)) {
            sp(ctx).edit().remove(KEY_AI_TR_PROMPT).commit();
        } else {
            sp(ctx).edit().putString(KEY_AI_TR_PROMPT, v).commit();
        }
    }

    public static boolean uiAiTrExpanded(Context ctx) {
        if (ctx == null) return false;
        try {
            return sp(ctx).getBoolean(KEY_UI_AI_TR_EXPANDED, false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setUiAiTrExpanded(Context ctx, boolean v) {
        if (ctx == null) return;
        sp(ctx).edit().putBoolean(KEY_UI_AI_TR_EXPANDED, v).commit();
    }

    // ---- fonts ----

    /** Normalizes a stored font class to one of {@link #FONT_CLASSES} (unknown -> standard ""). */
    public static String normalizeFontClass(String cls) {
        if (cls == null) return "";
        for (String c : FONT_CLASSES) {
            if (c.equals(cls)) return c;
        }
        return "";
    }

    /**
     * v5.4: the article page and the home list keep separate font sizes. Legacy installs that
     * only stored the shared value are migrated on read (article key first, then legacy key).
     */
    public static String articleFontClass(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_ARTICLE_FONT, null);
            if (v != null) return normalizeFontClass(v);
            String legacy = sp(ctx).getString(KEY_FONT, null);
            if (legacy != null) return normalizeFontClass(legacy);
            String list = sp(ctx).getString(KEY_LIST_FONT, null);
            if (list != null) return normalizeFontClass(list);
            return "";
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setArticleFontClass(Context ctx, String cls) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_ARTICLE_FONT, normalizeFontClass(cls)).commit();
    }

    /** Home list font class: independent of the article font size since v5.4. */
    public static String listFontClass(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_LIST_FONT, null);
            if (v != null) return normalizeFontClass(v);
            String legacy = sp(ctx).getString(KEY_FONT, null);
            if (legacy != null) return normalizeFontClass(legacy);
            return "";
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setListFontClass(Context ctx, String cls) {
        if (ctx == null) return;
        sp(ctx).edit().putString(KEY_LIST_FONT, normalizeFontClass(cls)).commit();
    }

    /** Legacy alias kept for older call sites; maps to the article size. */
    public static String fontClass(Context ctx) {
        return articleFontClass(ctx);
    }

    /** Legacy alias kept for older call sites; maps to the article size. */
    public static void setFontClass(Context ctx, String cls) {
        setArticleFontClass(ctx, cls);
    }

    /** Index 0..4 of a font class in {@link #FONT_CLASSES}. */
    public static int fontIndex(String cls) {
        if (cls == null) return 2;
        for (int i = 0; i < FONT_CLASSES.length; i++) {
            if (FONT_CLASSES[i].equals(cls)) return i;
        }
        return 2;
    }

    public static String fontClassAt(int index) {
        if (index < 0) index = 0;
        if (index >= FONT_CLASSES.length) index = FONT_CLASSES.length - 1;
        return FONT_CLASSES[index];
    }

    /** Scale factor applied to the list typography for a font class (aligned with the reader CSS). */
    public static float listFontScale(String cls) {
        if ("screen-xs".equals(cls)) return 0.8125f;
        if ("screen-s".equals(cls)) return 0.875f;
        if ("screen-xl".equals(cls)) return 1.125f;
        if ("screen-xxl".equals(cls)) return 1.25f;
        return 1.0f;
    }

    // ---- v6.0: article page font family / weight ----

    /** Article font family key: "system" (default), "sans" (思源黑体), "serif" (思源宋体). */
    public static String articleFontFamily(Context ctx) {
        if (ctx == null) return FONT_FAMILY_SYSTEM;
        try {
            String v = sp(ctx).getString(KEY_ARTICLE_FONT_FAMILY, FONT_FAMILY_SYSTEM);
            if (FONT_FAMILY_SANS.equals(v) || FONT_FAMILY_SERIF.equals(v)) return v;
        } catch (Throwable ignored) {
        }
        return FONT_FAMILY_SYSTEM;
    }

    public static void setArticleFontFamily(Context ctx, String family) {
        if (ctx == null) return;
        if (!FONT_FAMILY_SANS.equals(family) && !FONT_FAMILY_SERIF.equals(family)) family = FONT_FAMILY_SYSTEM;
        sp(ctx).edit().putString(KEY_ARTICLE_FONT_FAMILY, family).commit();
    }

    public static int fontFamilyIndex(String key) {
        for (int i = 0; i < FONT_FAMILY_KEYS.length; i++) {
            if (FONT_FAMILY_KEYS[i].equals(key)) return i;
        }
        return 0;
    }

    public static String fontFamilyAt(int index) {
        if (index < 0) index = 0;
        if (index >= FONT_FAMILY_KEYS.length) index = FONT_FAMILY_KEYS.length - 1;
        return FONT_FAMILY_KEYS[index];
    }

    /** CSS font-family stack for the article body ("" = the built-in system stack). */
    public static String articleFontFamilyCss(Context ctx) {
        String f = articleFontFamily(ctx);
        if (FONT_FAMILY_SANS.equals(f)) {
            return "\"RssSans\",\"Source Han Sans SC\",\"Source Han Sans CN\",\"Noto Sans CJK SC\",\"Noto Sans SC\",\"HarmonyOS Sans SC\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif";
        }
        if (FONT_FAMILY_SERIF.equals(f)) {
            return "\"RssSerif\",\"Source Han Serif SC\",\"Source Han Serif CN\",\"Noto Serif CJK SC\",\"Noto Serif SC\",\"Songti SC\",\"STSong\",SimSun,serif";
        }
        return "";
    }

    /**
     * v5.4: @font-face declarations for the bundled Source Han fonts. WebView cannot rely on
     * system fonts named "Source Han Sans / Serif" (most phones do not ship them), so the
     * package carries a GB2312 subset of each weight and loads it from assets.
     */
    public static String articleFontFaceCss(Context ctx) {
        String f = articleFontFamily(ctx);
        String fam;
        String filePrefix;
        if (FONT_FAMILY_SANS.equals(f)) {
            fam = "RssSans";
            filePrefix = "SourceHanSansCN";
        } else if (FONT_FAMILY_SERIF.equals(f)) {
            fam = "RssSerif";
            filePrefix = "SourceHanSerifCN";
        } else {
            return "";
        }
        String[] names = {"Light", "Regular", "Medium", "Bold"};
        int[] weights = {300, 400, 500, 700};
        StringBuilder sb = new StringBuilder(512);
        for (int i = 0; i < names.length; i++) {
            sb.append("@font-face{font-family:'").append(fam)
                    .append("';src:url('file:///android_asset/fonts/").append(filePrefix).append("-")
                    .append(names[i]).append(".otf') format('opentype');font-weight:").append(weights[i])
                    .append(";font-style:normal;font-display:swap;}");
        }
        return sb.toString();
    }

    /** Asset path of the bundled typeface for the chosen family/weight (null = follow system). */
    public static String articleFontAsset(String family, String weight) {
        String prefix;
        if (FONT_FAMILY_SANS.equals(family)) prefix = "fonts/SourceHanSansCN-";
        else if (FONT_FAMILY_SERIF.equals(family)) prefix = "fonts/SourceHanSerifCN-";
        else return null;
        String suffix;
        if ("light".equals(weight)) suffix = "Light.otf";
        else if ("medium".equals(weight)) suffix = "Medium.otf";
        else if ("bold".equals(weight)) suffix = "Bold.otf";
        else suffix = "Regular.otf";
        return prefix + suffix;
    }

    /** Article body weight key: "light" / "regular" (default) / "medium" / "bold". */
    public static String articleFontWeight(Context ctx) {
        if (ctx == null) return "regular";
        try {
            String v = sp(ctx).getString(KEY_ARTICLE_FONT_WEIGHT, "regular");
            for (String k : FONT_WEIGHT_KEYS) {
                if (k.equals(v)) return v;
            }
        } catch (Throwable ignored) {
        }
        return "regular";
    }

    /** v6.0: removes preference keys left over from the removed AI relayout module. */
    // ---- v5.5.7: background auto refresh ----
    public static final String KEY_AUTO_REFRESH_MINUTES = "auto_refresh_minutes";
    public static final String KEY_LAST_AUTO_REFRESH = "last_auto_refresh";
    public static final String KEY_LAST_AUTO_REFRESH_SUMMARY = "last_auto_refresh_summary";

    /** Returns the saved background refresh interval in minutes (0 = off). */
    public static int autoRefreshMinutes(Context ctx) {
        if (ctx == null) return 0;
        try {
            int v = sp(ctx).getInt(KEY_AUTO_REFRESH_MINUTES, 0);
            return v < 0 ? 0 : v;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void setAutoRefreshMinutes(Context ctx, int minutes) {
        if (ctx == null) return;
        try {
            sp(ctx).edit().putInt(KEY_AUTO_REFRESH_MINUTES, minutes < 0 ? 0 : minutes).commit();
        } catch (Throwable ignored) {
        }
    }

    /** v7.1r: last read-state filter chosen on the home page (0 全部 / 1 未读 / 2 已读). */
    public static final String KEY_HOME_READ_FILTER = "home_read_filter";

    public static int homeReadFilter(Context ctx) {
        if (ctx == null) return 0;
        try {
            int v = sp(ctx).getInt(KEY_HOME_READ_FILTER, 0);
            return v < 0 || v > 2 ? 0 : v;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void setHomeReadFilter(Context ctx, int filter) {
        if (ctx == null) return;
        try {
            sp(ctx).edit().putInt(KEY_HOME_READ_FILTER, filter < 0 || filter > 2 ? 0 : filter).apply();
        } catch (Throwable ignored) {
        }
    }

    /** Timestamp of the last completed background refresh (0 = never). */
    public static long lastAutoRefresh(Context ctx) {
        if (ctx == null) return 0L;
        try {
            return sp(ctx).getLong(KEY_LAST_AUTO_REFRESH, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }

    public static void setLastAutoRefresh(Context ctx, long time) {
        if (ctx == null) return;
        try {
            sp(ctx).edit().putLong(KEY_LAST_AUTO_REFRESH, time).commit();
        } catch (Throwable ignored) {
        }
    }

    /** Short outcome line of the last background refresh ("更新 2 篇"). */
    public static String lastAutoRefreshSummary(Context ctx) {
        if (ctx == null) return "";
        try {
            String v = sp(ctx).getString(KEY_LAST_AUTO_REFRESH_SUMMARY, "");
            return v == null ? "" : v;
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setLastAutoRefreshSummary(Context ctx, String summary) {
        if (ctx == null) return;
        try {
            sp(ctx).edit().putString(KEY_LAST_AUTO_REFRESH_SUMMARY, summary == null ? "" : summary).commit();
        } catch (Throwable ignored) {
        }
    }

    public static void cleanupLegacy(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences p = sp(ctx);
            SharedPreferences.Editor ed = p.edit();
            boolean changed = false;
            for (String k : p.getAll().keySet()) {
                // v5.5.6: also drop the superseded translation boolean (replaced by ai_tr_mode)
                if (k != null && (k.startsWith("ai_rf") || k.startsWith("ui_rf")
                        || "ai_tr_enabled".equals(k))) {
                    ed.remove(k);
                    changed = true;
                }
            }
            if (changed) ed.commit();
        } catch (Throwable ignored) {
        }
    }

    public static void setArticleFontWeight(Context ctx, String weight) {
        if (ctx == null) return;
        boolean ok = false;
        for (String k : FONT_WEIGHT_KEYS) {
            if (k.equals(weight)) { ok = true; break; }
        }
        sp(ctx).edit().putString(KEY_ARTICLE_FONT_WEIGHT, ok ? weight : "regular").commit();
    }

    public static int fontWeightIndex(String key) {
        for (int i = 0; i < FONT_WEIGHT_KEYS.length; i++) {
            if (FONT_WEIGHT_KEYS[i].equals(key)) return i;
        }
        return 1;
    }

    public static String fontWeightAt(int index) {
        if (index < 0) index = 0;
        if (index >= FONT_WEIGHT_KEYS.length) index = FONT_WEIGHT_KEYS.length - 1;
        return FONT_WEIGHT_KEYS[index];
    }

    /** Numeric CSS font-weight value for a weight key (300 / 400 / 500 / 700). */
    public static int fontWeightCss(String weight) {
        if ("light".equals(weight)) return 300;
        if ("medium".equals(weight)) return 500;
        if ("bold".equals(weight)) return 700;
        return 400;
    }

    /** v4.3: the raw system night mode (ignores the in-app theme override). */
    public static boolean systemNight() {
        try {
            int ui = Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return ui == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Desired night flag for a given saved theme mode (null / system follows the system). */
    private static boolean wantNight(String mode) {
        if (THEME_DARK.equals(mode)) return true;
        if (THEME_LIGHT.equals(mode)) return false;
        return systemNight();
    }

    /**
     * Wraps the base context with the app theme's uiMode so night-qualified resources
     * (values-night, drawable-night, layout-night) resolve according to the in-app
     * setting instead of only the system setting. Called from BaseActivity.attachBaseContext.
     */
    public static Context wrapContext(Context base) {
        if (base == null) return null;
        try {
            String mode = themeMode(base);
            if (mode == null || THEME_SYSTEM.equals(mode)) return base;
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            int want = THEME_DARK.equals(mode) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            int cur = cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (cur == want) return base;
            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | want;
            return base.createConfigurationContext(cfg);
        } catch (Throwable t) {
            return base;
        }
    }

    /**
     * v5.6.27: a Context whose Resources match the current in-app theme. Unlike
     * {@link #wrapContext(Context)} (which only runs at attachBaseContext time), this also
     * works after the theme changed in place — the Activity's own Resources still carry the
     * configuration it was created with, so it returns a fresh configuration context when
     * they disagree. With no mismatch it returns {@code base} unchanged.
     */
    public static Context themedContext(Context base) {
        if (base == null) return null;
        try {
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            boolean night = wantNight(themeMode(base));
            int want = night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            int cur = cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (cur == want) return base;
            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | want;
            return base.createConfigurationContext(cfg);
        } catch (Throwable t) {
            return base;
        }
    }

    /**
     * Per-activity theme snapshot taken the first time the activity resumes. syncTheme compares
     * it with the current preference instead of the activity's Resources configuration: the old
     * implementation flipped the process-wide Resources with updateConfiguration(), which made
     * every other activity in the stack believe its theme was already up to date and skip the
     * recreate — leaving a dark page with freshly inflated light tabs (or vice versa).
     */
    private static final WeakHashMap<Activity, Boolean> sThemeSnapshot = new WeakHashMap<Activity, Boolean>();

    /** v5.6.27: records that {@code activity} already displays the current theme (in-place refresh). */
    public static void noteThemeApplied(Activity activity) {
        if (activity == null) return;
        try {
            sThemeSnapshot.put(activity, Boolean.valueOf(wantNight(themeMode(activity))));
        } catch (Throwable ignored) {
        }
    }

    // v4.7: theme-switch debounce. The previous static boolean was reset from the OLD decor
    // view's postDelayed callback, which never runs once the activity is recreated, leaving the
    // flag stuck at true and silently swallowing every later theme tap. A timestamped guard
    // only suppresses duplicate recreate() calls from the same tap burst and always recovers.
    private static Activity sLastRecreatedActivity;
    private static long sLastRecreateAt;

    /** Called from BaseActivity.onResume: recreates the page when the app theme changed elsewhere. */
    public static void syncTheme(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        try {
            // v5.6.45: keep track of the home page so a theme switch in the settings page can
            // re-theme it immediately (no old palette visible when coming back).
            RssTheme.noteHome(activity);
            String mode = themeMode(activity);
            boolean want = wantNight(mode);
            Boolean seen = sThemeSnapshot.get(activity);
            if (seen == null) {
                // first resume of this instance: remember the theme it was created with
                sThemeSnapshot.put(activity, Boolean.valueOf(want));
                return;
            }
            if (seen.booleanValue() == want) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (activity == sLastRecreatedActivity && now - sLastRecreateAt < 450L) return;
            sThemeSnapshot.put(activity, Boolean.valueOf(want));
            // v5.6.27: refresh the RSS pages in place instead of recreating the Activity
            // (recreate produced a black frame and, on the home page, an old-theme flash).
            if (RssTheme.refreshInPlace(activity)) return;
            recreateForTheme(activity);
        } catch (Throwable ignored) {
        }
    }

    /**
     * v5.1: no longer mutates Resources.updateConfiguration() (that polluted the whole process
     * and defeated syncTheme). Resources are resolved per activity by wrapContext() from the
     * stored theme at attachBaseContext time, so a recreate() is all that is needed.
     */
    public static void applyTheme(Activity activity) {
        // intentionally empty: kept for binary/source compatibility with older call sites
    }

    /**
     * Recreates an activity once after a theme switch, keeping the window background in sync.
     * v4.7: the guard is a short timestamp window tied to the same Activity instance, so a
     * recreated page (a new Activity object) is never blocked and a missed callback can never
     * leave the theme switch permanently unresponsive.
     */
    public static void recreateForTheme(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (activity == sLastRecreatedActivity && now - sLastRecreateAt < 450L) return;
        sLastRecreatedActivity = activity;
        sLastRecreateAt = now;
        try {
            applyTheme(activity);
            applyWindowBg(activity);
            try {
                activity.overridePendingTransition(0, 0);
            } catch (Throwable ignored2) {
            }
            activity.recreate();
        } catch (Throwable ignored) {
        }
    }

    /** Window background so edge-to-edge / status bar area matches the app theme. */
    public static void applyWindowBg(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            // v5.6.47: the settings page now shares the home page's tiled stripe texture, so the
            // window behind it matches the texture base colour on both pages.
            window.setBackgroundDrawable(new ColorDrawable(RssColors.pageBg(activity)));
        } catch (Throwable ignored) {
        }
    }
}
