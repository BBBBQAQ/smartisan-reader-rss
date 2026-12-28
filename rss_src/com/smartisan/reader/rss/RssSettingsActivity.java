package com.smartisan.reader.rss;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.smartisan.reader.R;
import com.smartisan.reader.activities.BaseActivity;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import smartisan.widget.TitleBar;

/**
 * Smartisan-style settings page (v4.2). Opened from the home gear button; it slides in
 * from the right edge to the left, sharing the exact title bar style/height/shadow of the
 * subscription management page. v4.3: theme modes (follow system / light / dark), list
 * font size, and the AI summary configuration (visibility, endpoint, API key with
 * automatic model discovery, model picker, system prompt).
 *
 * v5.4: the page is organised as grouped cards on a light gray canvas — section title
 * (accent bar + bold) > setting label > control / value, with hairline dividers inside a
 * card so every level reads clearly at a glance.
 */
public class RssSettingsActivity extends BaseActivity {

    public static void open(Context ctx) {
        if (ctx == null) return;
        Intent i = new Intent(ctx, RssSettingsActivity.class);
        if (!(ctx instanceof android.app.Activity)) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        } else {
            // Reverse transition on return: settings slides out to the right, home slides in from the left.
            i.putExtra("smartisanos.intent.extra.ANIM_RESOURCE_ID",
                    new int[]{R.anim.slide_in_from_left, R.anim.slide_out_to_right});
        }
        ctx.startActivity(i);
        if (ctx instanceof android.app.Activity) {
            try {
                // Enter from the right edge to the left: settings comes in from the right, home steps out to the left.
                ((android.app.Activity) ctx).overridePendingTransition(
                        R.anim.slide_in_from_right, R.anim.slide_out_to_left);
            } catch (Throwable ignored) {
            }
        }
    }

    // ---- v4.3: model list state survives activity recreation (config change / theme switch) ----
    private static String sModelsKey = null;
    private static List<String> sModels = null;
    private static String sModelsError = null;
    private static boolean sModelsLoading = false;

    private TextView aiModelVal;
    private TextView aiKeyVal;
    private TextView aiUrlVal;
    private String lastAiState = "";

    // ---- v5.4: AI translation module state (separate model cache from AI summary) ----
    private static String sTrModelsKey = null;
    private static List<String> sTrModels = null;
    private static String sTrModelsError = null;
    private static boolean sTrModelsLoading = false;
    private static String sTrLastState = "";
    private TextView trModelVal;
    private LinearLayout trHeaderRef;
    private LinearLayout trCardRef;
    private TextView trHintRef;
    private TextView trKeyVal;
    private TextView trUrlVal;

    // v5.5.4: AI summary section refs + expanded state, toggled in place (no recreate).
    private LinearLayout aiHeaderRef;
    private LinearLayout aiCardRef;
    private TextView aiHintRef;
    private boolean aiSectionExpanded;
    private boolean trSectionExpanded;
    /** v5.6.45: true while a tap on the version line is waiting for GitHub. */
    private boolean versionCheckBusy;
    /** v5.6.46: the "check now" action, restored after an inline update hint is cleared. */
    private Runnable versionCheckAction;
    /** v5.6.45: true while the theme dissolve is waiting for the pill-flip frame to draw. */
    private boolean themeTransitionPending;

    // v5.5.3: scroll offset kept across rebuilds so toggling a collapsible section or
    // switching the theme leaves the page at the same place instead of jumping to the top.
    // v5.6.27: rebuilds happen in place (no Activity.recreate), so no static hand-off is needed.
    private ScrollView scrollRef;

    // v5.6.17: unified design tokens — one radius scale + one card shadow for the page.
    // v5.6.23: one padding value for all four card sides (12dp) and a soft, even ambient
    // shadow painted by the card itself instead of the harsh 1dp platform elevation.
    // v5.6.24: the 12dp is measured from the text ink to the card edge on all four sides:
    // row-based cards carry no vertical body padding, each row pads itself 12dp top/bottom
    // (a 48dp min-height row centred the text, leaving ~31dp above/below vs 12dp at the sides).
    private static final float RADIUS_CARD = 14f;    // cards, launcher icon
    private static final float RADIUS_PANEL = 10f;   // inset preview panels, segment track
    private static final float RADIUS_CONTROL = 8f;  // selected segment pill, thumbnails
    private static final float CARD_PAD = 12f;       // inner padding on all four card sides
    private static final float CARD_ROW_PAD_V = 12f; // row vertical padding, same 12dp as the card
    // v5.6.47: 14dp blur keeps the whole halo inside the 16dp page gutter (at the screen
    // edge the tail is below half an 8-bit level), so the halo fades out completely before
    // any boundary and is never clipped — not by the wrapper, the bitmap or the screen edge.
    private static final float CARD_SHADOW_RADIUS = 14f;  // soft halo spread around each card
    private static final float CARD_SHADOW_DY = 3f;       // slight downward bias
    private static final float CARD_SHADOW_PAD = 12f;     // dp reserved inside the card wrapper for the halo
    private static final float CARD_SHADOW_BLEED = 20f;   // extra bitmap margin outside the wrapper
    private static final int CARD_SHADOW_LIGHT = 0x0f000000;  // light theme halo (6% black)
    private static final int CARD_SHADOW_DARK = 0x40000000;   // night theme halo (25% black)

    // v5.6.25: one vertical rhythm for the whole page. Every section title shares the same
    // top/bottom padding and single-line height (the collapsible headers no longer carry a
    // 30dp min-height that pushed AI 总结/AI 翻译 lower than the plain titles), every hint is
    // laid out by hintLp() with the same gap above and below, the first title no longer uses
    // a smaller top than the rest, and the font card's labels use one gap (SPACE_GROUP) with
    // one label->control gap (SPACE_LABEL_CONTROL). Because each CardBox reserves 12dp for
    // its halo inside its own bounds, the surface-to-hint gap is SPACE_HINT_TOP plus that
    // reserve, while hint-to-title is SPACE_HINT_BOTTOM + SPACE_SECTION_TOP; both chains end
    // up at the same module gap as card-to-title.
    // v5.6.26: the whole scale is tightened (~30%) so the eight modules fit more compactly
    // while keeping the same proportions: title->card and card->hint stay the tight pairs,
    // card/hint->next title stays the loose pair, and in-card groups shrink with them.
    // Ink-to-ink rhythm this produces (density-independent):
    //   title bar -> first title       ~32dp  (SPACE_FIRST_TOP 14 + bar shadow gap + ink)
    //   title -> its card surface      ~23dp  (SPACE_SECTION_BOTTOM 8 + 12 halo + ink)
    //   card surface -> its hint       ~22dp  (SPACE_HINT_TOP 6 + 12 halo + ink)
    //   card / hint -> next title      ~31dp  (SPACE_SECTION_TOP 16 + halo or hint margin)
    private static final float SPACE_FIRST_TOP = 14f;       // title bar -> first section title
    private static final float SPACE_SECTION_TOP = 16f;     // previous module -> section title
    private static final float SPACE_SECTION_BOTTOM = 8f;   // section title -> its card surface
    private static final float SPACE_HINT_TOP = 6f;         // card surface -> hint text
    private static final float SPACE_HINT_BOTTOM = 8f;      // hint text -> next section title
    private static final float SPACE_PAGE_BOTTOM = 20f;     // last card -> end of the page
    private static final float SPACE_GROUP = 12f;           // control/preview -> next label, divider top
    private static final float SPACE_LABEL_CONTROL = 6f;    // label -> its segment control
    private static final float SPACE_GROUP_AFTER_DIVIDER = 10f; // divider -> label below it

    // v5.5.7: OPML file pickers (Storage Access Framework)
    private static final int REQ_EXPORT_OPML = 0x5501;
    private static final int REQ_IMPORT_OPML = 0x5502;
    private static final int MAX_OPML_BYTES = 5 * 1024 * 1024;


    private int dp(float v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RssPrefs.cleanupLegacy(this);
        RssAutoRefresh.schedule(this);
        showPage(0);
        refreshAsyncLabels();
    }

    /** v5.6.27: builds the page for the current theme and installs it in the existing window. */
    private void showPage(int restoreY) {
        showPage(restoreY, true);
    }

    /**
     * v5.6.45: {@code applyBars} = false leaves the window / system-bar state alone so the
     * caller can flip it when the theme dissolve ends (the bar icons then change together
     * with the picture instead of jumping ahead of it).
     */
    private void showPage(int restoreY, boolean applyBars) {
        View built = buildPage(restoreY);
        setContentView(built);
        if (applyBars) RssSystemBars.apply(this, RssColors.pageBg(this));
        RssLandscape.setupLeftPanel(this);
    }

    @Override
    public void finish() {
        boolean panel = RssLandscape.isLeftPanel(this);
        super.finish();
        if (panel) RssLandscape.finishLeftPanel(this);
    }

    /** v7.2c: a tap on the dimmed area outside the overlay panel closes it. */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (RssLandscape.handleOutsideTouch(this, ev)) return true;
        return super.dispatchTouchEvent(ev);
    }

    /**
     * v5.6.27: re-themes the page in place — no Activity.recreate(), so there is no black
     * frame and the scroll offset is restored before the first draw. Used by same-theme
     * rebuilds (prompt saves); a real theme change goes through
     * {@link #rebuildPageWithThemeTransition()} instead.
     */
    void rebuildPageKeepingScroll() {
        int y = scrollRef != null ? scrollRef.getScrollY() : 0;
        showPage(y);
        RssPrefs.noteThemeApplied(this);
        refreshAsyncLabels();
    }

    /**
     * v5.6.45: re-themes the page in place under a soft "lights on / lights off" dissolve —
     * the old palette stays frozen on top while the new one is installed underneath, then
     * dissolves away (ink going down for night, warm light coming up for day). The system-bar
     * icons switch when the dissolve ends, so nothing flashes ahead of the picture.
     */
    void rebuildPageWithThemeTransition() {
        final int y = scrollRef != null ? scrollRef.getScrollY() : 0;
        final boolean toNight = RssColors.isNight(this);
        RssThemeTransition.play(this, toNight, new Runnable() {
            @Override
            public void run() {
                showPage(y, false);
                // v5.6.45: the home page behind this one is re-themed at the same moment, so
                // returning to it never shows the old palette (or a second transition).
                RssTheme.rethemeBackgroundHome();
                RssPrefs.noteThemeApplied(RssSettingsActivity.this);
                refreshAsyncLabels();
            }
        }, new Runnable() {
            @Override
            public void run() {
                RssSystemBars.apply(RssSettingsActivity.this, RssColors.pageBg(RssSettingsActivity.this));
            }
        });
    }

    /**
     * v5.6.45: lets the frame with the freshly flipped theme segment reach the screen before
     * the snapshot + page rebuild run. The work is posted from an OnPreDrawListener, i.e.
     * right after the next draw, with a short delayed fallback in case no draw comes; the
     * pending flag makes the two paths run at most once.
     */
    private void scheduleThemeTransition() {
        if (themeTransitionPending) return;
        themeTransitionPending = true;
        final View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor == null) {
            themeTransitionPending = false;
            rebuildPageWithThemeTransition();
            return;
        }
        final Runnable work = new Runnable() {
            @Override
            public void run() {
                if (!themeTransitionPending) return;
                themeTransitionPending = false;
                if (isFinishing()) return;
                rebuildPageWithThemeTransition();
            }
        };
        try {
            decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    try {
                        decor.getViewTreeObserver().removeOnPreDrawListener(this);
                    } catch (Throwable ignored) {
                    }
                    decor.post(work);
                    return true;
                }
            });
            decor.postDelayed(work, 64L);
        } catch (Throwable t) {
            work.run();
        }
    }

    /** Reflects background model fetches after a (re)build. */
    private void refreshAsyncLabels() {
        refreshModelLabel();
        if (sModelsLoading) fetchModels(false, false);
        refreshTrModelLabel();
        if (sTrModelsLoading) fetchTrModels(false, false);
    }

    private View buildPage(final int restoreY) {
        final RelativeLayout root = new RelativeLayout(this);
        // v5.6.47: the settings canvas carries the same tiled stripe texture as the home page.
        Drawable pageTexture = RssTheme.drawable(this, R.drawable.activity_content_background);
        if (pageTexture != null) root.setBackgroundDrawable(pageTexture);
        else root.setBackgroundColor(RssColors.settingsBg(this));
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // v5.6.17: edge-to-edge — a backdrop view paints the title bar surface behind the
        // status bar so the header reads as one continuous surface from the top of the screen.
        final View statusBg = new View(this);
        statusBg.setBackgroundColor(RssColors.titleBarBg(this));
        RelativeLayout.LayoutParams lpStatusBg = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        lpStatusBg.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(statusBg, lpStatusBg);

        // Same title bar layout as the subscription management page (height, style, shadow).
        // v5.6.27: inflate with the current theme context so the title colour and back icon
        // resolve to the night/day resources even after an in-place theme switch.
        final Context ui = RssPrefs.themedContext(this);
        final View titleRoot = LayoutInflater.from(ui).inflate(R.layout.titlebar, root, false);
        titleRoot.setId(0x7e500103);
        root.addView(titleRoot);
        // v5.6.17: the legacy hairline above the title bar would draw a stray line between the
        // status bar and the title bar once the header is edge-to-edge; hide it.
        View aboveLine = titleRoot.findViewById(R.id.line_above_titlebar);
        if (aboveLine != null) aboveLine.setVisibility(View.GONE);
        // v5.6.29: the layout's shadow placeholder must not reserve an opaque strip beneath the
        // title bar. Remove it from titleRoot so the page starts right under the bar, then
        // re-add the same shadow (and hairline) as overlays above the scrolling content: cards
        // scroll under the translucent shadow instead of being clipped by a solid band.
        ((ViewGroup) titleRoot).setClipChildren(false);
        View shadowSlot = titleRoot.findViewById(R.id.title_bar_shadow);
        if (shadowSlot != null && shadowSlot.getParent() instanceof ViewGroup) {
            ((ViewGroup) shadowSlot.getParent()).removeView(shadowSlot);
        }
        TitleBar tb = (TitleBar) titleRoot.findViewById(R.id.title_bar);
        // v7.1af: solid bar surface; the 2px hairline is drawn again as a top overlay
        // (after the soft shadow) so the bar edge keeps the same line as the home title bar.
        tb.setBackgroundColor(RssColors.titleBarBg(this));
        View tbHairline = tb.findViewById(com.smartisan.reader.R.id.shadow_divider);
        if (tbHairline != null) tbHairline.setVisibility(View.GONE);
        tb.setCenterText("设置");
        tb.setCenterTextColor(RssColors.titleBarText(this));
        tb.setShadowVisible(false);
        ImageView back = tb.a(R.drawable.back);
        Drawable backDrawable = RssTheme.drawable(this, R.drawable.back);
        if (backDrawable != null) back.setImageDrawable(backDrawable);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        final RssScrollView scroll = new RssScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        // v5.6.17: let the page background run under the transparent navigation bar; the
        // bottom inset is consumed as padding so the last card still clears the gesture bar.
        scroll.setClipToPadding(false);
        // v5.6.47: card halos are drawn past their wrapper bounds (CARD_SHADOW_BLEED) so the
        // blur tail fades to zero; let the scrolling content spill into that margin too.
        scroll.setClipChildren(false);
        // v5.6.47: transparent so the fixed stripe texture on root shows through while cards scroll.
        scroll.setBackgroundColor(0x00000000);
        // v5.6.29: the shadow overlay now sits above the page, so reserve its height as top
        // padding (content still draws into it while scrolling thanks to clipToPadding=false).
        final int shadowH = getResources().getDimensionPixelSize(R.dimen.title_bar_shadow_height);
        scroll.setPadding(0, shadowH, 0, 0);
        scrollRef = scroll;
        RelativeLayout.LayoutParams lpScroll = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lpScroll.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(scroll, lpScroll);

        // v5.6.29: shadow drawn on top of the scrolling page (same position as the removed
        // placeholder). v7.1s: programmatic soft shadow instead of the night bitmap.
        View topShadow = new View(this);
        topShadow.setBackground(new RssTopShadow(RssColors.isNight(this)));
        topShadow.setClickable(false);
        topShadow.setFocusable(false);
        RelativeLayout.LayoutParams lpTopShadow = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, shadowH);
        lpTopShadow.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topShadow, lpTopShadow);
        // v7.1af: 2px hairline over the shadow at the top bar bottom edge.
        View topDivider = new View(this);
        Drawable dividerDrawable = RssTheme.drawable(this, R.drawable.divider_bg);
        if (dividerDrawable != null) topDivider.setBackgroundDrawable(dividerDrawable);
        else topDivider.setBackgroundResource(R.drawable.divider_bg);
        topDivider.setClickable(false);
        topDivider.setFocusable(false);
        RelativeLayout.LayoutParams lpTopDivider = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.bar_divider_height));
        lpTopDivider.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topDivider, lpTopDivider);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(0x00000000);
        content.setClipChildren(false);   // v5.6.47: card halo bleed is drawn outside the wrapper
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // v7.2c: the overlay panel is a phone-shaped column (~232dp); tighten the page gutter
        // so cards keep a usable text width.
        int padH = dp(RssLandscape.isCompactPanel(this) ? 12 : 16);

        // ---- theme (v4.3: follow system / light / dark) ----
        content.addView(sectionHeader("主题", padH, dp(SPACE_FIRST_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout themeCard = card();
        final LinearLayout themeSeg = segment();
        LinearLayout themeBody = cardBody(themeCard);
        themeBody.setPadding(dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD));
        themeBody.addView(themeSeg, matchWrap(0));
        content.addView(themeCard, cardLp(padH, 0));

        final String curMode = RssPrefs.themeMode(this);
        final String selected = (curMode == null || RssPrefs.THEME_SYSTEM.equals(curMode))
                ? RssPrefs.THEME_SYSTEM : curMode;
        final String[] themeModes = {RssPrefs.THEME_SYSTEM, RssPrefs.THEME_LIGHT, RssPrefs.THEME_DARK};
        final String[] themeLabels = {"跟随系统", "浅色", "深色"};
        final TextView[] themeOpts = new TextView[3];
        for (int i = 0; i < 3; i++) {
            themeOpts[i] = segOption(themeLabels[i]);
            styleOption(themeOpts[i], themeModes[i].equals(selected));
            addSegmentOption(themeSeg, themeOpts[i]);
            final int idx = i;
            themeOpts[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String cur = RssPrefs.themeMode(RssSettingsActivity.this);
                    String curSel = (cur == null || RssPrefs.THEME_SYSTEM.equals(cur))
                            ? RssPrefs.THEME_SYSTEM : cur;
                    if (themeModes[idx].equals(curSel)) return;
                    boolean wasNight = RssColors.isNight(RssSettingsActivity.this);
                    // v5.6.45: flip the segment pill right now, while the old palette is still
                    // on screen, so the tap gets an immediate response. The snapshot taken a
                    // frame later already carries the new selection, so the pill stays put for
                    // the whole dissolve and only the palette changes around it.
                    for (int j = 0; j < themeOpts.length; j++) {
                        styleOption(themeOpts[j], j == idx);
                    }
                    RssPrefs.setThemeMode(RssSettingsActivity.this, themeModes[idx]);
                    boolean nowNight = RssColors.isNight(RssSettingsActivity.this);
                    if (wasNight == nowNight) {
                        // e.g. light -> follow-system while the system is light: only the
                        // selected segment style changes, the palette stays the same.
                        RssPrefs.noteThemeApplied(RssSettingsActivity.this);
                        return;
                    }
                    // v5.6.27: rebuild in place instead of Activity.recreate() — no black
                    // frame, scroll position kept. v5.6.45: dissolve through the new palette
                    // like a dimmer instead of swapping the page in one frame; the snapshot and
                    // rebuild wait for the next draw so the pill flip is painted first and the
                    // button never lags behind the tap.
                    scheduleThemeTransition();
                }
            });
        }

        // ---- v5.4: 字体设置 — 主页列表字号 / 文章页面字号 · 字体 · 字重 ----
        content.addView(sectionHeader("字体设置", padH, dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout fontCard = card();
        content.addView(fontCard, cardLp(padH, 0));
        LinearLayout fontBody = cardBody(fontCard);
        fontBody.setPadding(dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD));

        // 1) home list font size (5 levels, live preview in the real list-row style)
        fontBody.addView(subLabel("主页列表字号"));
        final LinearLayout listFontSeg = segment();
        fontBody.addView(listFontSeg, matchWrap(dp(SPACE_LABEL_CONTROL)));
        final String curListFont = RssPrefs.listFontClass(this);
        final int curListIdx = RssPrefs.fontIndex(curListFont);
        final TextView[] listFontOpts = new TextView[RssPrefs.FONT_LABELS.length];
        for (int i = 0; i < listFontOpts.length; i++) {
            listFontOpts[i] = segOption(RssPrefs.FONT_LABELS[i]);
            styleOption(listFontOpts[i], i == curListIdx);
            addSegmentOption(listFontSeg, listFontOpts[i]);
        }
        // live preview: a real home-list row (thumbnail on the right, title / summary / meta on the left)
        final ListPreview listPreview = buildListPreview();
        fontBody.addView(listPreview.row, matchWrap(dp(SPACE_GROUP)));
        applyListPreview(listPreview, curListFont);
        for (int i = 0; i < listFontOpts.length; i++) {
            final int idx = i;
            listFontOpts[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String cls = RssPrefs.fontClassAt(idx);
                    RssPrefs.setListFontClass(RssSettingsActivity.this, cls);
                    for (int j = 0; j < listFontOpts.length; j++) {
                        styleOption(listFontOpts[j], j == idx);
                    }
                    applyListPreview(listPreview, cls);
                    RssBus.notifyArticlesChanged();
                }
            });
        }

        fontBody.addView(divider(), dividerLp(dp(SPACE_GROUP)));

        // 2) article page font size (same 5-level ladder, independent value, live preview)
        fontBody.addView(subLabelTop("文章页面字号", dp(SPACE_GROUP_AFTER_DIVIDER)));
        final LinearLayout artFontSeg = segment();
        fontBody.addView(artFontSeg, matchWrap(dp(SPACE_LABEL_CONTROL)));
        final String curArtFont = RssPrefs.articleFontClass(this);
        final int curArtIdx = RssPrefs.fontIndex(curArtFont);
        final TextView[] artFontOpts = new TextView[RssPrefs.FONT_LABELS.length];
        for (int i = 0; i < artFontOpts.length; i++) {
            artFontOpts[i] = segOption(RssPrefs.FONT_LABELS[i]);
            styleOption(artFontOpts[i], i == curArtIdx);
            addSegmentOption(artFontSeg, artFontOpts[i]);
        }

        // 3) font family / weight (article page only) — no divider above 文章字体
        fontBody.addView(subLabelTop("文章字体", dp(SPACE_GROUP)));
        final LinearLayout familySeg = segment();
        fontBody.addView(familySeg, matchWrap(dp(SPACE_LABEL_CONTROL)));
        final String curFamily = RssPrefs.articleFontFamily(this);
        final int curFamilyIdx = RssPrefs.fontFamilyIndex(curFamily);
        final TextView[] familyOpts = new TextView[RssPrefs.FONT_FAMILY_LABELS.length];
        for (int i = 0; i < familyOpts.length; i++) {
            familyOpts[i] = segOption(RssPrefs.FONT_FAMILY_LABELS[i]);
            styleOption(familyOpts[i], i == curFamilyIdx);
            addSegmentOption(familySeg, familyOpts[i]);
        }

        fontBody.addView(subLabelTop("文章字重", dp(SPACE_GROUP)));
        final LinearLayout weightSeg = segment();
        fontBody.addView(weightSeg, matchWrap(dp(SPACE_LABEL_CONTROL)));
        final String curWeight = RssPrefs.articleFontWeight(this);
        final int curWeightIdx = RssPrefs.fontWeightIndex(curWeight);
        final TextView[] weightOpts = new TextView[RssPrefs.FONT_WEIGHT_LABELS.length];
        for (int i = 0; i < weightOpts.length; i++) {
            weightOpts[i] = segOption(RssPrefs.FONT_WEIGHT_LABELS[i]);
            styleOption(weightOpts[i], i == curWeightIdx);
            addSegmentOption(weightSeg, weightOpts[i]);
        }

        // article live preview (real bundled Source Han fonts via assets, sample = Smartisan T1 launch)
        final ArticlePreview preview = buildArticlePreview();
        fontBody.addView(preview.panel, matchWrap(dp(SPACE_GROUP)));

        final String[] state = new String[]{curArtFont, curFamily, curWeight};
        applyPreview(preview, state[0], state[1], state[2]);
        preview.panel.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol) applyPreview(preview, state[0], state[1], state[2]);
            }
        });

        for (int i = 0; i < artFontOpts.length; i++) {
            final int idx = i;
            artFontOpts[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String cls = RssPrefs.fontClassAt(idx);
                    RssPrefs.setArticleFontClass(RssSettingsActivity.this, cls);
                    state[0] = cls;
                    for (int j = 0; j < artFontOpts.length; j++) {
                        styleOption(artFontOpts[j], j == idx);
                    }
                    applyPreview(preview, state[0], state[1], state[2]);
                    RssTheme.notifyArticleStyleChanged();
                }
            });
        }
        for (int i = 0; i < familyOpts.length; i++) {
            final int idx = i;
            familyOpts[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String family = RssPrefs.fontFamilyAt(idx);
                    RssPrefs.setArticleFontFamily(RssSettingsActivity.this, family);
                    state[1] = family;
                    for (int j = 0; j < familyOpts.length; j++) {
                        styleOption(familyOpts[j], j == idx);
                    }
                    applyPreview(preview, state[0], state[1], state[2]);
                    RssTheme.notifyArticleStyleChanged();
                }
            });
        }
        for (int i = 0; i < weightOpts.length; i++) {
            final int idx = i;
            weightOpts[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String weight = RssPrefs.fontWeightAt(idx);
                    RssPrefs.setArticleFontWeight(RssSettingsActivity.this, weight);
                    state[2] = weight;
                    for (int j = 0; j < weightOpts.length; j++) {
                        styleOption(weightOpts[j], j == idx);
                    }
                    applyPreview(preview, state[0], state[1], state[2]);
                    RssTheme.notifyArticleStyleChanged();
                }
            });
        }

        // ---- AI summary section (v4.7: collapsible, collapsed by default) ----
        // v5.5.4: the body is always built and toggled with setVisibility; the page is no
        // longer recreated on expand/collapse, which removes the visible flash.
        aiSectionExpanded = RssPrefs.uiAiExpanded(this);
        final LinearLayout aiHeader = collapsibleHeader("AI 总结", aiSummaryText(), aiSectionExpanded, padH,
                dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        aiSectionExpanded = !aiSectionExpanded;
                        RssPrefs.setUiAiExpanded(RssSettingsActivity.this, aiSectionExpanded);
                        applyCollapsible(aiHeaderRef, aiCardRef, aiHintRef, aiSectionExpanded);
                    }
                });
        content.addView(aiHeader);
        aiHeaderRef = aiHeader;
        final boolean aiShow = aiSectionExpanded;

        {
            LinearLayout aiCard = card();
            content.addView(aiCard, cardLp(padH, 0));
            aiCardRef = aiCard;
            aiCard.setVisibility(aiShow ? View.VISIBLE : View.GONE);
            LinearLayout aiBody = cardBody(aiCard);

            // 1) show/hide switch
            final LinearLayout aiSwitchRow = settingRow("在文章页显示 AI 总结卡片", null);
            final TextView aiSwitchVal = (TextView) aiSwitchRow.getTag();
            updateSwitchLabel(aiSwitchVal, RssPrefs.aiEnabled(this));
            aiSwitchRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean next = !RssPrefs.aiEnabled(RssSettingsActivity.this);
                    RssPrefs.setAiEnabled(RssSettingsActivity.this, next);
                    updateSwitchLabel(aiSwitchVal, next);
                }
            });
            aiBody.addView(aiSwitchRow, matchWrap(0));

            // 2) endpoint
            aiBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout aiUrlRow = settingRow("接口地址", RssPrefs.aiUrl(this));
            aiUrlVal = (TextView) aiUrlRow.getTag();
            aiUrlRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showInput(RssSettingsActivity.this, "AI 接口地址",
                            "例如 https://api.openai.com/v1", RssPrefs.aiUrl(RssSettingsActivity.this),
                            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                            "确定", null, new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiUrl(RssSettingsActivity.this, text);
                                    aiUrlVal.setText(RssPrefs.aiUrl(RssSettingsActivity.this));
                                    invalidateModels();
                                    if (RssPrefs.aiKey(RssSettingsActivity.this).length() > 0) {
                                        fetchModels(false, false);
                                    }
                                }

                                @Override
                                public void onNeutral() {
                                }
                            });
                }
            });
            aiBody.addView(aiUrlRow, matchWrap(0));

            // 3) API key
            aiBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout aiKeyRow = settingRow("API Key", maskKey(RssPrefs.aiKey(this)));
            aiKeyVal = (TextView) aiKeyRow.getTag();
            aiKeyRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showInput(RssSettingsActivity.this, "AI API Key",
                            "输入 API Key（仅保存在本机）", "", InputType.TYPE_CLASS_TEXT,
                            "确定", null, new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiKey(RssSettingsActivity.this, text);
                                    aiKeyVal.setText(maskKey(RssPrefs.aiKey(RssSettingsActivity.this)));
                                    invalidateModels();
                                    if (RssPrefs.aiKey(RssSettingsActivity.this).length() > 0) {
                                        // v4.3: once the key is saved, refresh the model list automatically.
                                        fetchModels(true, false);
                                    } else {
                                        refreshModelLabel();
                                    }
                                }

                                @Override
                                public void onNeutral() {
                                }
                            });
                }
            });
            aiBody.addView(aiKeyRow, matchWrap(0));

            // 4) model (v4.3: chosen from the model list fetched from the endpoint)
            aiBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout aiModelRow = settingRow("模型", RssPrefs.aiModel(this));
            aiModelVal = (TextView) aiModelRow.getTag();
            aiModelRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onModelRowClicked();
                }
            });
            aiBody.addView(aiModelRow, matchWrap(0));

            // 5) system prompt (v4.3, user editable, defaults filled in)
            aiBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout aiPromptRow = settingRow("总结提示词", RssPrefs.aiPrompt(this));
            aiPromptRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showLongInput(RssSettingsActivity.this, "总结提示词",
                            "输入给 AI 的总结要求（标题和正文会自动附在后面）",
                            RssPrefs.aiPrompt(RssSettingsActivity.this), "确定", "恢复默认",
                            new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiPrompt(RssSettingsActivity.this, text);
                                    rememberScrollAndRecreate();
                                }

                                @Override
                                public void onNeutral() {
                                    // restore the built-in default prompt
                                    RssPrefs.setAiPrompt(RssSettingsActivity.this, RssPrefs.AI_DEFAULT_PROMPT);
                                    rememberScrollAndRecreate();
                                }
                            });
                }
            });
            aiBody.addView(aiPromptRow, matchWrap(0));
        }

        TextView aiHint = new TextView(this);
        aiHint.setText("支持 OpenAI 兼容的 /chat/completions 接口。API Key 仅保存在本机偏好设置中。");
        aiHint.setTextSize(12f);
        aiHint.setTextColor(RssColors.meta(this));
        aiHint.setLineSpacing(dp(3), 1f);
        aiHint.setIncludeFontPadding(false);   // v5.6.25: tight box so SPACE_HINT_* is the real gap
        LinearLayout.LayoutParams lpAiHint = hintLp(padH);
        aiHintRef = aiHint;
        content.addView(aiHint, lpAiHint);
        aiHint.setVisibility(aiShow ? View.VISIBLE : View.GONE);

        // ---- v5.4: AI translation section (collapsible, collapsed by default) ----
        // v5.5.4: same in-place expand/collapse (no recreate, no flash).
        trSectionExpanded = RssPrefs.uiAiTrExpanded(this);
        final LinearLayout trHeader = collapsibleHeader("AI 翻译", aiTrSummaryText(), trSectionExpanded, padH,
                dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        trSectionExpanded = !trSectionExpanded;
                        RssPrefs.setUiAiTrExpanded(RssSettingsActivity.this, trSectionExpanded);
                        applyCollapsible(trHeaderRef, trCardRef, trHintRef, trSectionExpanded);
                    }
                });
        content.addView(trHeader);
        trHeaderRef = trHeader;
        final boolean trShow = trSectionExpanded;

        {
            LinearLayout trCard = card();
            content.addView(trCard, cardLp(padH, 0));
            trCardRef = trCard;
            trCard.setVisibility(trShow ? View.VISIBLE : View.GONE);
            LinearLayout trBody = cardBody(trCard);
            // v5.6.24: first child is the 翻译模式 label (no padding of its own) -> 12dp top;
            // the last child is a settingRow that already pads 12dp bottom.
            trBody.setPadding(dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD), 0);

            // 1) v5.5.4: translation mode — "翻译常开" (auto translate every article on open)
            //    or "手动启用" (default; the reader taps the title-bar button on the article page).
            trBody.addView(subLabel("翻译模式"));
            final LinearLayout trModeSeg = segment();
            trBody.addView(trModeSeg, matchWrap(dp(SPACE_LABEL_CONTROL)));
            // v5.6.46: mode note sits directly under the segmented control (above the sub-option),
            // so it reads as an explanation of 翻译模式 rather than of the sub-option row.
            TextView trModeHint = new TextView(this);
            trModeHint.setText("翻译常开：打开文章即自动翻译全文；手动启用：默认关闭，在文章页点击右上角翻译按钮启用。");
            trModeHint.setTextSize(12f);
            trModeHint.setTextColor(RssColors.meta(this));
            trModeHint.setLineSpacing(dp(2), 1f);
            trBody.addView(trModeHint, matchWrap(dp(SPACE_LABEL_CONTROL)));
            final String[] trModes = {RssPrefs.TR_MODE_ALWAYS, RssPrefs.TR_MODE_MANUAL};
            final String[] trModeLabels = {"翻译常开", "手动启用"};
            final TextView[] trModeOpts = new TextView[2];
            final String curTrMode = RssPrefs.aiTrMode(this);
            // v5.6.46: sub-option shown only under "翻译常开": 「忽略系统语言」开启 / 关闭.
            // 开启 = ignore content already in the system language (skip it, keep the original);
            // 关闭 (default) = translate everything, including the system language.
            // Standard setting row with its own hairline above, so its height and rhythm match
            // the rows below; the divider hides together with the row in 手动启用.
            final View trSameDiv = divider();
            final LinearLayout trSameRow = settingRow("忽略系统语言", RssPrefs.aiTrSameLang(this) ? "关闭" : "开启");
            final TextView trSameVal = (TextView) trSameRow.getTag();
            // hairline above 接口地址: tight under the 忽略系统语言 row (the row already carries
            // 12dp bottom padding), falling back to SPACE_GROUP when that row is hidden.
            final View trUrlDiv = divider();
            final LinearLayout.LayoutParams trUrlDivLp = dividerLp(dp(SPACE_GROUP));
            trSameRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean translate = !RssPrefs.aiTrSameLang(RssSettingsActivity.this);
                    RssPrefs.setAiTrSameLang(RssSettingsActivity.this, translate);
                    trSameVal.setText(translate ? "关闭" : "开启");
                }
            });
            for (int i = 0; i < 2; i++) {
                trModeOpts[i] = segOption(trModeLabels[i]);
                styleOption(trModeOpts[i], trModes[i].equals(curTrMode));
                addSegmentOption(trModeSeg, trModeOpts[i]);
                final int idx = i;
                trModeOpts[i].setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (trModes[idx].equals(RssPrefs.aiTrMode(RssSettingsActivity.this))) return;
                        RssPrefs.setAiTrMode(RssSettingsActivity.this, trModes[idx]);
                        for (int j = 0; j < trModeOpts.length; j++) {
                            styleOption(trModeOpts[j], j == idx);
                        }
                        boolean showSame = RssPrefs.TR_MODE_ALWAYS.equals(trModes[idx]);
                        trSameDiv.setVisibility(showSame ? View.VISIBLE : View.GONE);
                        trSameRow.setVisibility(showSame ? View.VISIBLE : View.GONE);
                        trUrlDivLp.topMargin = dp(showSame ? 0 : SPACE_GROUP);
                        trUrlDiv.setLayoutParams(trUrlDivLp);
                        setCollapsibleSummary(trHeaderRef, aiTrSummaryText());
                    }
                });
            }
            boolean showSame = RssPrefs.TR_MODE_ALWAYS.equals(curTrMode);
            trSameDiv.setVisibility(showSame ? View.VISIBLE : View.GONE);
            trSameRow.setVisibility(showSame ? View.VISIBLE : View.GONE);
            trBody.addView(trSameDiv, dividerLp(dp(SPACE_GROUP)));
            trBody.addView(trSameRow, matchWrap(0));

            // 2) endpoint (blank follows the AI summary endpoint)
            trUrlDivLp.topMargin = dp(showSame ? 0 : SPACE_GROUP);
            trBody.addView(trUrlDiv, trUrlDivLp);
            final LinearLayout trUrlRow = settingRow("接口地址", trUrlLabel());
            trUrlVal = (TextView) trUrlRow.getTag();
            trUrlRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showInput(RssSettingsActivity.this, "AI 翻译接口地址",
                            "留空则沿用「AI 总结」的接口地址", RssPrefs.aiTrUrlOwn(RssSettingsActivity.this),
                            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                            "确定", null, new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiTrUrl(RssSettingsActivity.this, text);
                                    trUrlVal.setText(trUrlLabel());
                                    invalidateTrModels();
                                    if (RssPrefs.aiTrKey(RssSettingsActivity.this).length() > 0) {
                                        fetchTrModels(false, false);
                                    }
                                }

                                @Override
                                public void onNeutral() {
                                }
                            });
                }
            });
            trBody.addView(trUrlRow, matchWrap(0));

            // 3) API key (blank follows the AI summary key)
            trBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout trKeyRow = settingRow("API Key", trKeyLabel());
            trKeyVal = (TextView) trKeyRow.getTag();
            trKeyRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showInput(RssSettingsActivity.this, "AI 翻译 API Key",
                            "留空则沿用「AI 总结」的 API Key（仅保存在本机）", RssPrefs.aiTrKeyOwn(RssSettingsActivity.this),
                            InputType.TYPE_CLASS_TEXT, "确定", null, new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiTrKey(RssSettingsActivity.this, text);
                                    trKeyVal.setText(trKeyLabel());
                                    invalidateTrModels();
                                    if (RssPrefs.aiTrKey(RssSettingsActivity.this).length() > 0) {
                                        fetchTrModels(true, false);
                                    } else {
                                        refreshTrModelLabel();
                                    }
                                }

                                @Override
                                public void onNeutral() {
                                }
                            });
                }
            });
            trBody.addView(trKeyRow, matchWrap(0));

            // 4) model
            trBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout trModelRow = settingRow("模型", trModelLabel());
            trModelVal = (TextView) trModelRow.getTag();
            trModelRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTrModelRowClicked();
                }
            });
            trBody.addView(trModelRow, matchWrap(0));

            // 5) translation prompt
            trBody.addView(divider(), dividerLp(dp(2)));
            final LinearLayout trPromptRow = settingRow("翻译提示词", RssPrefs.aiTrPrompt(this));
            trPromptRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialog.showLongInput(RssSettingsActivity.this, "翻译提示词",
                            "输入给 AI 的翻译要求（每段原文会自动附在后面）",
                            RssPrefs.aiTrPrompt(RssSettingsActivity.this), "确定", "恢复默认",
                            new RssDialog.OnInput() {
                                @Override
                                public void onPositive(String text) {
                                    RssPrefs.setAiTrPrompt(RssSettingsActivity.this, text);
                                    rememberScrollAndRecreate();
                                }

                                @Override
                                public void onNeutral() {
                                    RssPrefs.setAiTrPrompt(RssSettingsActivity.this, RssPrefs.AI_TR_DEFAULT_PROMPT);
                                    rememberScrollAndRecreate();
                                }
                            });
                }
            });
            trBody.addView(trPromptRow, matchWrap(0));
        }

        TextView trHint = new TextView(this);
        trHint.setText("逐段翻译文章内容，在每段原文下方显示译文。翻译模式可选「翻译常开」或「手动启用」；"
                + "接口、API Key、模型留空时自动使用「AI 总结」的配置；支持 OpenAI 兼容的 /chat/completions 接口，"
                + "API Key 仅保存在本机偏好设置中。");
        trHint.setTextSize(12f);
        trHint.setTextColor(RssColors.meta(this));
        trHint.setLineSpacing(dp(3), 1f);
        trHint.setIncludeFontPadding(false);   // v5.6.25: same tight box as the other hints
        LinearLayout.LayoutParams lpTrHint = hintLp(padH);
        trHintRef = trHint;
        content.addView(trHint, lpTrHint);
        trHint.setVisibility(trShow ? View.VISIBLE : View.GONE);

        // ---- v5.5.7: 订阅数据（OPML 导出 / 导入） ----
        content.addView(sectionHeader("订阅数据", padH, dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout opmlCard = card();
        LinearLayout opmlBody = cardBody(opmlCard);
        LinearLayout exportRow = settingRow("导出订阅", "全部订阅与分类 → OPML");
        exportRow.setContentDescription("导出订阅");
        exportRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("text/x-opml");
                    String name = "rss-subscriptions-"
                            + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".opml";
                    i.putExtra(Intent.EXTRA_TITLE, name);
                    startActivityForResult(i, REQ_EXPORT_OPML);
                } catch (Throwable t) {
                    Toast.makeText(RssSettingsActivity.this, "无法打开文件保存界面", Toast.LENGTH_SHORT).show();
                }
            }
        });
        opmlBody.addView(exportRow, matchWrap(0));
        opmlBody.addView(divider(), dividerLp(dp(2)));
        LinearLayout importRow = settingRow("导入订阅", "从 .opml 文件恢复订阅");
        importRow.setContentDescription("导入订阅");
        importRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, REQ_IMPORT_OPML);
                } catch (Throwable t) {
                    Toast.makeText(RssSettingsActivity.this, "无法打开文件选择界面", Toast.LENGTH_SHORT).show();
                }
            }
        });
        opmlBody.addView(importRow, matchWrap(0));
        content.addView(opmlCard, cardLp(padH, 0));

        TextView opmlHint = new TextView(this);
        opmlHint.setText("导出文件包含全部订阅地址与分类；导入时已存在的订阅会自动跳过，新导入的订阅随后自动刷新。");
        opmlHint.setTextSize(12f);
        opmlHint.setTextColor(RssColors.meta(this));
        opmlHint.setLineSpacing(dp(3), 1f);
        opmlHint.setIncludeFontPadding(false);   // v5.6.25: same tight box as the other hints
        LinearLayout.LayoutParams lpOpmlHint = hintLp(padH);
        content.addView(opmlHint, lpOpmlHint);

        // ---- v5.5.8: 存储管理（图片缓存体积 / 已读文章清理） ----
        content.addView(sectionHeader("存储管理", padH, dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout storageCard = card();
        LinearLayout storageBody = cardBody(storageCard);
        LinearLayout imgCacheRow = settingRow("图片缓存", "…");
        final TextView imgCacheVal = (TextView) imgCacheRow.getTag();
        imgCacheRow.setContentDescription("图片缓存");
        imgCacheRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Context app = getApplicationContext();
                long bytes = ImgLoader.diskCacheBytes(app);
                if (bytes <= 0) {
                    Toast.makeText(RssSettingsActivity.this, "暂无图片缓存", Toast.LENGTH_SHORT).show();
                    return;
                }
                RssDialog.showConfirm(RssSettingsActivity.this, "清空图片缓存",
                        "将删除 " + RssDiskCache.formatSize(bytes) + " 图片缓存（缩略图与文章图片），再次浏览时会重新下载。",
                        getString(R.string.confirm), getString(R.string.cancel), true,
                        new RssDialog.OnConfirm() {
                            @Override
                            public void onConfirm() {
                                new Thread(new Runnable() {
                                    @Override
                                    public void run() {
                                        final long freed = ImgLoader.clearCache(app);
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                if (isFinishing()) return;
                                                imgCacheVal.setText(RssDiskCache.formatSize(ImgLoader.diskCacheBytes(app)));
                                                Toast.makeText(RssSettingsActivity.this,
                                                        "已清空图片缓存（" + RssDiskCache.formatSize(freed) + "）",
                                                        Toast.LENGTH_SHORT).show();
                                            }
                                        });
                                    }
                                }).start();
                            }
                        });
            }
        });
        storageBody.addView(imgCacheRow, matchWrap(0));
        storageBody.addView(divider(), dividerLp(dp(2)));
        LinearLayout readCleanRow = settingRow("清理已读文章", "…");
        final TextView readCleanVal = (TextView) readCleanRow.getTag();
        readCleanRow.setContentDescription("清理已读文章");
        readCleanRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Context app = getApplicationContext();
                int count = RssStore.get(app).countReadArticles();
                if (count <= 0) {
                    Toast.makeText(RssSettingsActivity.this, "没有已读文章", Toast.LENGTH_SHORT).show();
                    return;
                }
                RssDialog.showConfirm(RssSettingsActivity.this, "清理已读文章",
                        "将删除 " + count + " 篇已读文章（未读文章不受影响），此操作不可恢复。",
                        getString(R.string.confirm), getString(R.string.cancel), true,
                        new RssDialog.OnConfirm() {
                            @Override
                            public void onConfirm() {
                                new Thread(new Runnable() {
                                    @Override
                                    public void run() {
                                        final int deleted = RssStore.get(app).deleteReadArticles();
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                if (isFinishing()) return;
                                                int left = RssStore.get(app).countReadArticles();
                                                readCleanVal.setText(left > 0 ? left + " 篇" : "无");
                                                Toast.makeText(RssSettingsActivity.this,
                                                        deleted > 0 ? ("已清理 " + deleted + " 篇已读文章") : "没有可清理的已读文章",
                                                        Toast.LENGTH_SHORT).show();
                                                RssBus.notifyArticlesChanged();
                                            }
                                        });
                                    }
                                }).start();
                            }
                        });
            }
        });
        storageBody.addView(readCleanRow, matchWrap(0));
        content.addView(storageCard, cardLp(padH, 0));

        // storage stats are read off the UI thread (disk walk + DB count)
        final Context statsCtx = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long imgBytes = ImgLoader.diskCacheBytes(statsCtx);
                final int readCount = RssStore.get(statsCtx).countReadArticles();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        imgCacheVal.setText(RssDiskCache.formatSize(imgBytes));
                        readCleanVal.setText(readCount > 0 ? readCount + " 篇" : "无");
                    }
                });
            }
        }).start();

        TextView storageHint = new TextView(this);
        storageHint.setText("图片缓存包括缩略图（上限 24 MB）与文章图片（上限 32 MB），清空后再次浏览会重新下载；清理已读文章只删除已读内容，未读文章不受影响，操作不可恢复。");
        storageHint.setTextSize(12f);
        storageHint.setTextColor(RssColors.meta(this));
        storageHint.setLineSpacing(dp(3), 1f);
        storageHint.setIncludeFontPadding(false);   // v5.6.25: same tight box as the other hints
        LinearLayout.LayoutParams lpStorageHint = hintLp(padH);
        content.addView(storageHint, lpStorageHint);

        // ---- v5.5.7: 后台刷新（定时自动检查更新） ----
        content.addView(sectionHeader("后台刷新", padH, dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout autoCard = card();
        LinearLayout autoBody = cardBody(autoCard);
        LinearLayout autoRow = settingRow("后台定时刷新",
                RssAutoRefresh.labelForMinutes(RssPrefs.autoRefreshMinutes(this)));
        final TextView autoVal = (TextView) autoRow.getTag();
        autoRow.setContentDescription("后台定时刷新");
        autoRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int cur = RssAutoRefresh.intervalIndex(RssPrefs.autoRefreshMinutes(RssSettingsActivity.this));
                RssDialog.showMenuChecked(RssSettingsActivity.this, "后台定时刷新",
                        RssAutoRefresh.LABELS, cur, new RssDialog.OnMenu() {
                            @Override
                            public void onItem(int which) {
                                if (which < 0 || which >= RssAutoRefresh.INTERVALS_MIN.length) return;
                                int minutes = RssAutoRefresh.INTERVALS_MIN[which];
                                RssPrefs.setAutoRefreshMinutes(RssSettingsActivity.this, minutes);
                                RssAutoRefresh.schedule(RssSettingsActivity.this);
                                autoVal.setText(RssAutoRefresh.LABELS[which]);
                                Toast.makeText(RssSettingsActivity.this,
                                        minutes > 0 ? ("已开启后台定时刷新：" + RssAutoRefresh.LABELS[which])
                                                : "已关闭后台定时刷新",
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });
        autoBody.addView(autoRow, matchWrap(0));
        content.addView(autoCard, cardLp(padH, 0));

        TextView autoHint = new TextView(this);
        autoHint.setText(autoRefreshHint(this));
        autoHint.setTextSize(12f);
        autoHint.setTextColor(RssColors.meta(this));
        autoHint.setLineSpacing(dp(3), 1f);
        autoHint.setIncludeFontPadding(false);   // v5.6.25: same tight box as the other hints
        LinearLayout.LayoutParams lpAutoHint = hintLp(padH);
        content.addView(autoHint, lpAutoHint);

        // ---- v5.6.0: 关于（产品图标 / 产品名 / slogan） ----
        content.addView(sectionHeader("关于", padH, dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)));
        LinearLayout aboutCard = card();
        LinearLayout aboutBox = new LinearLayout(this);
        aboutBox.setOrientation(LinearLayout.VERTICAL);
        aboutBox.setGravity(Gravity.CENTER_HORIZONTAL);
        // v5.6.24: the about card body pads itself 12dp on all four sides; the box adds none.
        aboutBox.setPadding(0, 0, 0, 0);

        int iconSize = dp(64);
        ImageView aboutIcon = new ImageView(this);
        aboutIcon.setImageBitmap(roundedLauncherIcon(iconSize, dp(RADIUS_CARD)));
        aboutIcon.setContentDescription("锤子阅读图标");
        LinearLayout.LayoutParams lpIcon = new LinearLayout.LayoutParams(iconSize, iconSize);
        aboutBox.addView(aboutIcon, lpIcon);

        // ---- v5.6.4: 产品名 / 版本号独立成行 / slogan / 仓库地址 ----
        TextView aboutName = new TextView(this);
        aboutName.setText("锤子阅读 · RSS 版");
        aboutName.setTextSize(17f);
        aboutName.setTextColor(RssColors.title(this));
        aboutName.getPaint().setFakeBoldText(true);
        aboutName.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lpName = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpName.topMargin = dp(12);
        aboutBox.addView(aboutName, lpName);

        final TextView aboutVersion = new TextView(this);
        aboutVersion.setText("版本 6.0.1");
        aboutVersion.setTextSize(12.5f);
        // v5.6.45: tapping the version line checks for updates; a pressed-state colour gives
        // quiet tactile feedback without adding a button outline to the About card.
        aboutVersion.setTextColor(versionLineColors(false));
        aboutVersion.setGravity(Gravity.CENTER);
        aboutVersion.setPadding(dp(10), dp(4), dp(10), dp(4));
        aboutVersion.setClickable(true);
        aboutVersion.setFocusable(true);
        aboutVersion.setContentDescription("版本 6.0.1，点击检查更新");
        LinearLayout.LayoutParams lpVersion = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpVersion.topMargin = dp(2);
        aboutBox.addView(aboutVersion, lpVersion);

        // v5.6.45: tapping the version line runs an on-demand release check and reports the
        // outcome (new version / already up to date / offline) via toast + the inline hint.
        final Runnable checkAction = new Runnable() {
            @Override
            public void run() {
                if (versionCheckBusy) return;
                versionCheckBusy = true;
                aboutVersion.setText("版本 6.0.1 · 检查中…");
                aboutVersion.setContentDescription("正在检查更新");
                RssUpdate.checkNow(RssSettingsActivity.this, new RssUpdate.CheckCallback() {
                    @Override
                    public void onResult(boolean ok, boolean hasUpdate, final String tag, final String url) {
                        versionCheckBusy = false;
                        if (isFinishing()) return;
                        clearUpdateHint(aboutVersion);
                        if (!ok) {
                            Toast.makeText(RssSettingsActivity.this, "检查更新失败，请检查网络连接",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (hasUpdate && tag != null && url != null) {
                            applyUpdateHint(aboutVersion, tag, url);
                            Toast.makeText(RssSettingsActivity.this, "发现新版本 " + tag,
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(RssSettingsActivity.this, "已是最新版本",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        };
        versionCheckAction = checkAction;
        aboutVersion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkAction.run();
            }
        });


        RssUpdate.check(this, new RssUpdate.Callback() {
            @Override
            public void onUpdate(boolean hasUpdate, final String tag, final String url) {
                if (versionCheckBusy) return;
                if (!hasUpdate || tag == null || url == null) {
                    clearUpdateHint(aboutVersion);
                    return;
                }
                applyUpdateHint(aboutVersion, tag, url);
            }
        });

        TextView aboutSlogan = new TextView(this);
        aboutSlogan.setText("优雅阅读永不过时");
        aboutSlogan.setTextSize(13f);
        aboutSlogan.setTextColor(RssColors.meta(this));
        aboutSlogan.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lpSlogan = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSlogan.topMargin = dp(8);
        aboutBox.addView(aboutSlogan, lpSlogan);

        TextView aboutRepo = new TextView(this);
        aboutRepo.setText("github.com/BBBBQAQ/smartisan-reader-rss");
        aboutRepo.setTextSize(12f);
        aboutRepo.setTextColor(RssColors.accentText(this));
        aboutRepo.setGravity(Gravity.CENTER);
        aboutRepo.setPadding(dp(4), dp(4), dp(4), dp(4));
        aboutRepo.setContentDescription("打开项目仓库");
        aboutRepo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/BBBBQAQ/smartisan-reader-rss")));
                } catch (Exception ignored) {
                }
            }
        });
        LinearLayout.LayoutParams lpRepo = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRepo.topMargin = dp(4);
        aboutBox.addView(aboutRepo, lpRepo);

        LinearLayout aboutBody = cardBody(aboutCard);
        aboutBody.setPadding(dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD), dp(CARD_PAD));
        aboutBody.addView(aboutBox, matchWrap(0));
        LinearLayout.LayoutParams lpAboutCard = cardLp(padH, 0);
        lpAboutCard.bottomMargin = dp(SPACE_PAGE_BOTTOM);
        content.addView(aboutCard, lpAboutCard);

        RssSystemBars.listen(root, new RssSystemBars.InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                ViewGroup.LayoutParams slp = statusBg.getLayoutParams();
                if (slp.height != top) {
                    slp.height = top;
                    statusBg.setLayoutParams(slp);
                }
                statusBg.setVisibility(top > 0 ? View.VISIBLE : View.GONE);
                RelativeLayout.LayoutParams tlp = (RelativeLayout.LayoutParams) titleRoot.getLayoutParams();
                if (tlp != null && tlp.topMargin != top) {
                    tlp.topMargin = top;
                    titleRoot.setLayoutParams(tlp);
                }
                if (scroll.getPaddingLeft() != left || scroll.getPaddingRight() != right
                        || scroll.getPaddingTop() != shadowH
                        || scroll.getPaddingBottom() != bottom) {
                    scroll.setPadding(left, shadowH, right, bottom);
                }
            }
        });
        // v5.6.27: restore the scroll offset in the ScrollView's first layout pass (before
        // the first frame is drawn) so a rebuilt page never flashes at the top.
        if (restoreY > 0) scroll.restoreScrollY(restoreY);
        return root;
    }

    /**
     * v5.6.46: turns the version line itself into the "new version" hint
     * ("版本 6.0.1 · 发现新版本 vX.Y.Z", accent coloured) and wires a tap to the release
     * page. Shared by the cached background check and the manual version-line check.
     */
    private void applyUpdateHint(final TextView aboutVersion, final String tag, final String url) {
        if (aboutVersion == null || tag == null || url == null) return;
        aboutVersion.setText("版本 6.0.1 · 发现新版本 " + tag);
        aboutVersion.setTextColor(versionLineColors(true));
        aboutVersion.setContentDescription("发现新版本 " + tag + "，点击查看");
        aboutVersion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /** v5.6.46: restores the plain version line and its "check now" tap action. */
    private void clearUpdateHint(final TextView aboutVersion) {
        if (aboutVersion == null) return;
        aboutVersion.setText("版本 6.0.1");
        aboutVersion.setTextColor(versionLineColors(false));
        aboutVersion.setContentDescription("版本 6.0.1，点击检查更新");
        final Runnable action = versionCheckAction;
        aboutVersion.setOnClickListener(action == null ? null : new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    /** v5.6.46: quiet meta colour normally, accent when the line carries an update hint. */
    private ColorStateList versionLineColors(boolean hint) {
        if (hint) {
            return new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_pressed}, new int[]{}},
                    new int[]{RssColors.accent(this), RssColors.accentText(this)});
        }
        return new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_pressed}, new int[]{}},
                new int[]{RssColors.accentText(this), RssColors.meta(this)});
    }

    // ---- v5.5.3: keep scroll position across page rebuilds ----

    /**
     * v5.6.27: prompt saves used to call recreate() (black frame + scroll jump). The page is
     * now rebuilt in place inside the same Activity and keeps its scroll offset.
     */
    private void rememberScrollAndRecreate() {
        rebuildPageKeepingScroll();
    }

    // ---- v4.3: model list fetch ----

    private static String modelsKey() {
        return "";
    }

    private String credentialsKey() {
        return RssPrefs.aiUrl(this) + "\n" + RssPrefs.aiKey(this);
    }

    private void invalidateModels() {
        sModels = null;
        sModelsError = null;
        sModelsLoading = false;
        sModelsKey = credentialsKey();
    }

    /**
     * Fetches GET {base}/models for the saved endpoint + key. When {@code openPicker} is
     * true the model menu opens automatically once the list arrives (used right after the
     * API key or endpoint is saved).
     */
    private void fetchModels(final boolean openPicker, final boolean force) {
        final String key = credentialsKey();
        if (RssPrefs.aiKey(this).length() == 0) {
            refreshModelLabel();
            return;
        }
        if (!force && sModels != null && key.equals(sModelsKey)) {
            refreshModelLabel();
            if (openPicker) showModelMenu();
            return;
        }
        if (!force && sModelsLoading && key.equals(sModelsKey)) {
            lastAiState = openPicker ? "open" : "";
            refreshModelLabel();
            return;
        }
        sModelsKey = key;
        sModels = null;
        sModelsError = null;
        sModelsLoading = true;
        lastAiState = openPicker ? "open" : "";
        refreshModelLabel();
        RssAi.listModels(this, new RssAi.ModelsCallback() {
            @Override
            public void onResult(List<String> models, String error) {
                if (isFinishing() || isDestroyed()) {
                    // still store for the next settings visit
                    sModelsLoading = false;
                    if (error == null && models != null) {
                        sModels = models;
                        sModelsError = null;
                    } else {
                        sModelsError = error == null ? "获取失败" : error;
                    }
                    return;
                }
                if (!key.equals(credentialsKey())) return; // stale response
                sModelsLoading = false;
                if (error == null && models != null && !models.isEmpty()) {
                    sModels = models;
                    sModelsError = null;
                    // keep the current model if it exists in the list; otherwise pick a sensible default
                    if (!models.contains(RssPrefs.aiModel(RssSettingsActivity.this))) {
                        String pick = pickDefaultModel(models);
                        RssPrefs.setAiModel(RssSettingsActivity.this, pick);
                    }
                    refreshModelLabel();
                    if (openPicker || "open".equals(lastAiState)) {
                        lastAiState = "";
                        showModelMenu();
                    }
                } else {
                    sModels = null;
                    sModelsError = error == null ? "未获取到模型" : error;
                    refreshModelLabel();
                    if (openPicker) {
                        Toast.makeText(RssSettingsActivity.this, sModelsError, Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }

    private static String pickDefaultModel(List<String> models) {
        for (String m : models) {
            if ("gpt-4o-mini".equals(m)) return m;
        }
        for (String m : models) {
            if (m.startsWith("gpt-4o") || m.startsWith("gpt-4.1") || m.startsWith("deepseek-chat")) return m;
        }
        return models.get(0);
    }

    private void onModelRowClicked() {
        if (RssPrefs.aiKey(this).length() == 0) {
            Toast.makeText(this, "请先填写 API Key", Toast.LENGTH_SHORT).show();
            editModelManually();
            return;
        }
        if (sModels != null && !sModels.isEmpty() && credentialsKey().equals(sModelsKey)) {
            showModelMenu();
        } else {
            fetchModels(true, false);
        }
    }

    private void showModelMenu() {
        if (sModels == null || sModels.isEmpty()) {
            editModelManually();
            return;
        }
        final List<String> items = new ArrayList<String>(sModels);
        // "手动输入" last so users can still type a model id that the endpoint hides
        final String[] labels = new String[items.size() + 1];
        for (int i = 0; i < items.size(); i++) labels[i] = items.get(i);
        labels[items.size()] = "手动输入模型…";
        RssDialog.showMenu(this, "选择模型", labels, -1, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                if (which == items.size()) {
                    editModelManually();
                    return;
                }
                RssPrefs.setAiModel(RssSettingsActivity.this, items.get(which));
                refreshModelLabel();
            }
        });
    }

    private void editModelManually() {
        RssDialog.showInput(this, "AI 模型", "例如 gpt-4o-mini / deepseek-chat",
                RssPrefs.aiModel(this), InputType.TYPE_CLASS_TEXT, "确定", null, new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String text) {
                        if (text != null && text.trim().length() > 0) {
                            RssPrefs.setAiModel(RssSettingsActivity.this, text);
                        }
                        refreshModelLabel();
                    }

                    @Override
                    public void onNeutral() {
                    }
                });
    }

    private void refreshModelLabel() {
        if (aiModelVal == null) return;
        if (sModelsLoading) {
            aiModelVal.setText("正在获取…");
        } else {
            aiModelVal.setText(RssPrefs.aiModel(this));
        }
    }

    // ---- v5.4: AI translation model list (independent cache from AI summary) ----

    private String trCredentialsKey() {
        return RssPrefs.aiTrUrl(this) + "\n" + RssPrefs.aiTrKey(this);
    }

    private void invalidateTrModels() {
        sTrModels = null;
        sTrModelsError = null;
        sTrModelsLoading = false;
        sTrModelsKey = trCredentialsKey();
    }

    /** Endpoint row label: own value, or the inherited AI summary endpoint (shown as-is). */
    private String trUrlLabel() {
        String own = RssPrefs.aiTrUrlOwn(this);
        return own.length() > 0 ? own : RssPrefs.aiUrl(this);
    }

    /** API key row label: own value (masked), or the inherited AI summary key (shown as-is). */
    private String trKeyLabel() {
        String own = RssPrefs.aiTrKeyOwn(this);
        return own.length() > 0 ? maskKey(own) : maskKey(RssPrefs.aiKey(this));
    }

    /** Model row label: own value, or the inherited AI summary model (shown as-is). */
    private String trModelLabel() {
        String own = RssPrefs.aiTrModelOwn(this);
        return own.length() > 0 ? own : RssPrefs.aiModel(this);
    }

    /** v5.5.4: flips a collapsible section in place — toggles the body/hint visibility and the chevron. */
    private void applyCollapsible(LinearLayout header, View body, View hint, boolean expanded) {
        if (body != null) body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (hint != null) hint.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (header != null) {
            View line = header.getChildAt(0);
            if (line instanceof LinearLayout) {
                LinearLayout row = (LinearLayout) line;
                for (int i = 0; i < row.getChildCount(); i++) {
                    View c = row.getChildAt(i);
                    if (c instanceof TextView && "rss_header_arrow".equals(c.getTag())) {
                        ((TextView) c).setText(expanded ? "\u25BE" : "\u25B8");
                        return;
                    }
                }
            }
        }
    }

    private String aiTrSummaryText() {
        String model = RssPrefs.aiTrModel(this);
        if (model == null || model.length() == 0) model = "未选择模型";
        String mode = RssPrefs.aiTrAlwaysOn(this) ? "翻译常开" : "手动启用";
        return mode + " · " + model;
    }

    private void fetchTrModels(final boolean openPicker, final boolean force) {
        final String key = trCredentialsKey();
        if (RssPrefs.aiTrKey(this).length() == 0) {
            refreshTrModelLabel();
            return;
        }
        if (!force && sTrModels != null && key.equals(sTrModelsKey)) {
            refreshTrModelLabel();
            if (openPicker) showTrModelMenu();
            return;
        }
        if (!force && sTrModelsLoading && key.equals(sTrModelsKey)) {
            sTrLastState = openPicker ? "open" : "";
            refreshTrModelLabel();
            return;
        }
        sTrModelsKey = key;
        sTrModels = null;
        sTrModelsError = null;
        sTrModelsLoading = true;
        sTrLastState = openPicker ? "open" : "";
        refreshTrModelLabel();
        RssAi.listModels(this, RssPrefs.aiTrUrl(this), RssPrefs.aiTrKey(this), new RssAi.ModelsCallback() {
            @Override
            public void onResult(List<String> models, String error) {
                if (isFinishing() || isDestroyed()) {
                    sTrModelsLoading = false;
                    if (error == null && models != null) {
                        sTrModels = models;
                        sTrModelsError = null;
                    } else {
                        sTrModelsError = error == null ? "获取失败" : error;
                    }
                    return;
                }
                if (!key.equals(trCredentialsKey())) return;
                sTrModelsLoading = false;
                if (error == null && models != null && !models.isEmpty()) {
                    sTrModels = models;
                    sTrModelsError = null;
                    if (RssPrefs.aiTrModelOwn(RssSettingsActivity.this).length() > 0
                            && !models.contains(RssPrefs.aiTrModelOwn(RssSettingsActivity.this))) {
                        RssPrefs.setAiTrModel(RssSettingsActivity.this, pickDefaultModel(models));
                    }
                    refreshTrModelLabel();
                    if (openPicker || "open".equals(sTrLastState)) {
                        sTrLastState = "";
                        showTrModelMenu();
                    }
                } else {
                    sTrModels = null;
                    sTrModelsError = error == null ? "未获取到模型" : error;
                    refreshTrModelLabel();
                    if (openPicker) {
                        Toast.makeText(RssSettingsActivity.this, sTrModelsError, Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }

    private void onTrModelRowClicked() {
        if (RssPrefs.aiTrKey(this).length() == 0) {
            Toast.makeText(this, "请先填写 API Key（或配置「AI 总结」）", Toast.LENGTH_SHORT).show();
            editTrModelManually();
            return;
        }
        if (sTrModels != null && !sTrModels.isEmpty() && trCredentialsKey().equals(sTrModelsKey)) {
            showTrModelMenu();
        } else {
            fetchTrModels(true, false);
        }
    }

    private void showTrModelMenu() {
        if (sTrModels == null || sTrModels.isEmpty()) {
            editTrModelManually();
            return;
        }
        final List<String> items = new ArrayList<String>(sTrModels);
        final String[] labels = new String[items.size() + 2];
        labels[0] = "沿用 AI 总结（" + RssPrefs.aiModel(this) + "）";
        for (int i = 0; i < items.size(); i++) labels[i + 1] = items.get(i);
        labels[items.size() + 1] = "手动输入模型…";
        RssDialog.showMenu(this, "选择翻译模型", labels, -1, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                if (which == 0) {
                    RssPrefs.setAiTrModel(RssSettingsActivity.this, "");
                    refreshTrModelLabel();
                    return;
                }
                if (which == items.size() + 1) {
                    editTrModelManually();
                    return;
                }
                RssPrefs.setAiTrModel(RssSettingsActivity.this, items.get(which - 1));
                refreshTrModelLabel();
            }
        });
    }

    private void editTrModelManually() {
        RssDialog.showInput(this, "翻译模型", "留空则沿用「AI 总结」的模型",
                RssPrefs.aiTrModelOwn(this), InputType.TYPE_CLASS_TEXT, "确定", null, new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String text) {
                        RssPrefs.setAiTrModel(RssSettingsActivity.this, text);
                        refreshTrModelLabel();
                    }

                    @Override
                    public void onNeutral() {
                    }
                });
    }

    private void refreshTrModelLabel() {
        if (trModelVal == null) return;
        if (sTrModelsLoading) {
            trModelVal.setText("正在获取…");
        } else {
            trModelVal.setText(trModelLabel());
        }
        setCollapsibleSummary(trHeaderRef, aiTrSummaryText());
    }

    // ---- helpers ----

    private static void updateSwitchLabel(TextView tv, boolean enabled) {
        if (tv == null) return;
        tv.setText(enabled ? "已开启" : "已关闭");
    }

    private static String maskKey(String key) {
        if (key == null || key.length() == 0) return "未设置";
        if (key.length() <= 8) return "已设置";
        return key.substring(0, 3) + "…" + key.substring(key.length() - 4);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** Vertical params: match width, wrap height, optional top margin. */
    private LinearLayout.LayoutParams matchWrap(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    private LinearLayout.LayoutParams cardLp(int padH, int topMargin) {
        // v5.6.23: the card surface keeps the page's 16dp gutter; the soft halo is drawn
        // outside the card rect (clipping disabled) and fades out into that gutter and
        // into the gap below each card.
        int inset = Math.max(0, padH - dp(CARD_SHADOW_PAD));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = inset;
        lp.rightMargin = inset;
        lp.topMargin = topMargin;
        return lp;
    }

    /** v5.4: white rounded card that groups the controls of one section.
     *  v5.6.17: every card shares the same 14dp radius and shadow.
     *  v5.6.23: one 12dp inner padding on all four sides; the card surface paints a soft
     *  ambient halo itself (blurred, no hard edge) instead of platform elevation.
     *  v5.6.24: the card body only pads left/right (12dp); vertical 12dp is carried by the
     *  first/last child (a row pads itself top/bottom, panels get a 12dp margin) so the
     *  text ink sits 12dp from the card edge on all four sides instead of ~31dp top/bottom. */
    private LinearLayout card() {
        CardBox box = new CardBox(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int sp = dp(CARD_SHADOW_PAD);
        box.setPadding(sp, sp, sp, sp);          // room for the halo inside the wrapper
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(CARD_PAD);
        inner.setPadding(pad, 0, pad, 0);        // left/right 12dp; vertical is per-child
        box.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setTag(inner);
        return box;
    }

    /** v5.6.23: wrapper that paints the card surface plus a soft, even halo.
     *  v5.6.24: the halo is rendered once into a half-resolution bitmap (software canvas
     *  where setShadowLayer works) and drawn scaled on the hardware canvas. The old
     *  full-view software layer dropped any card taller than one screen — the font
     *  settings card needs ~12.7 MB of layer pixels while the limit is ~9.3 MB — so the
     *  card disappeared entirely. A bitmap has no such limit and the blurred halo loses
     *  nothing at half resolution.
     *  v5.6.47: the bitmap extends CARD_SHADOW_BLEED outside the wrapper so the shadow's
     *  Gaussian tail reaches zero before the bitmap edge (no hard halo cut-off); the page
     *  draws with clipChildren=false so that bleed is not clipped by the parent either.
     *  v5.6.47: the halo is evaluated analytically at full resolution (float alpha from the
     *  signed distance to the rounded rect) and ordered-dithered (8x8 Bayer, amplitude =
     *  one output level) before quantising, so the 1/255 steps no longer show as
     *  concentric bands (断层) on the flat night background; the dithered bitmap is drawn
     *  1:1 (no resampling) so the dither survives. */
    private final class CardBox extends LinearLayout {
        private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radius;
        private final float inset;
        private final float bleed;
        private final int bleedPx;
        private final int surfaceColor;
        private final int shadowColor;
        private final float blur;
        private final float drop;
        private final float dither;   // alpha span of half an 8-bit output level
        private Bitmap haloCache;
        private int cacheW, cacheH;

        CardBox(Context ctx) {
            super(ctx);
            radius = dp(RADIUS_CARD);
            inset = dp(CARD_SHADOW_PAD);
            bleed = dp(CARD_SHADOW_BLEED);
            bleedPx = Math.round(bleed);
            surfaceColor = RssColors.cardBg(ctx);
            surfacePaint.setColor(surfaceColor);
            shadowColor = RssColors.isNight(ctx) ? CARD_SHADOW_DARK : CARD_SHADOW_LIGHT;
            blur = dp(CARD_SHADOW_RADIUS);
            drop = dp(CARD_SHADOW_DY);
            // v5.6.47: banding is an 8-bit output effect — over the night page (#1b1b1b) one
            // output level is ~9.4 alpha steps, over the light page it is ~1. The dither
            // span is exactly one such output level, so neighbouring pixels trade whole
            // 1/255 steps and the eye integrates the missing intermediate tones.
            int pbg = RssColors.pageBg(ctx);
            float luma = (((pbg >> 16) & 0xff) + ((pbg >> 8) & 0xff) + (pbg & 0xff)) / 3f;
            dither = luma > 1f ? (255f / luma) : 2f;
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
        }

        // v5.6.47: ordered 8x8 Bayer thresholds (0..63) for dithering the halo alpha.
        private final int[] bayer = {
                0, 32, 8, 40, 2, 34, 10, 42,
                48, 16, 56, 24, 50, 18, 58, 26,
                12, 44, 4, 36, 14, 46, 6, 38,
                60, 28, 52, 20, 62, 30, 54, 22,
                3, 35, 11, 43, 1, 33, 9, 41,
                51, 19, 59, 27, 49, 17, 57, 25,
                15, 47, 7, 39, 13, 45, 5, 37,
                63, 31, 55, 23, 61, 29, 53, 21};

        /** v5.6.47: complementary error function, Abramowitz & Stegun 7.1.26 (|err| < 1.5e-7). */
        private float erfc(float x) {
            float ax = x < 0f ? -x : x;
            float t = 1f / (1f + 0.3275911f * ax);
            float poly = t * (0.254829592f + t * (-0.284496736f + t * (1.421413741f
                    + t * (-1.453152027f + t * 1.061405429f))));
            float e = poly * (float) Math.exp(-ax * ax);
            return x < 0f ? 2f - e : e;
        }

        private Bitmap buildHalo(int w, int h) {
            // v5.6.47: analytic soft shadow of the rounded card rect at full resolution.
            // setShadowLayer only produces 8-bit levels, so on the near-black night
            // background the halo showed visible stepped rings (断层). Here the shadow
            // alpha is evaluated in float from the signed distance to the rounded rect
            // (half-plane Gaussian tail, sigma from the blur radius) and ordered-dithered
            // (8x8 Bayer, amplitude = one output level) before quantising, so neighbouring
            // pixels trade whole 1/255 steps. The bitmap is bleed px larger than the
            // wrapper on every side and is drawn 1:1 at (-bleedPx, -bleedPx) so neither
            // resampling nor a boundary can clip or soften the dither away.
            int m = bleedPx;
            int bw = w + m * 2, bh = h + m * 2;
            float cx = w * 0.5f, cy = h * 0.5f;
            float hx = cx - inset, hy = cy - inset;
            float sigma = 0.57735f * blur + 0.5f;   // Skia radius -> gaussian sigma
            float inv = 1f / (sigma * 1.41421356f);
            float maxA = (shadowColor >>> 24) & 0xff;
            float cut = sigma * 3f;
            int[] px = new int[bw * bh];
            for (int y = 0; y < bh; y++) {
                float vy = (y + 0.5f) - m - drop;
                float qy = Math.abs(vy - cy) - (hy - radius);
                int rowBase = (y & 7) << 3;
                for (int x = 0; x < bw; x++) {
                    float vx = (x + 0.5f) - m;
                    float qx = Math.abs(vx - cx) - (hx - radius);
                    float ax = qx > 0f ? qx : 0f;
                    float ay = qy > 0f ? qy : 0f;
                    float d = (float) Math.sqrt(ax * ax + ay * ay)
                            + Math.min(qx > qy ? qx : qy, 0f) - radius;
                    float a;
                    if (d >= cut) a = 0f;
                    else if (d <= -cut) a = maxA;
                    else a = maxA * 0.5f * erfc(d * inv);
                    int th = bayer[rowBase | (x & 7)];
                    float u = ((th + 0.5f) / 64f - 0.5f) * dither;
                    int ai = (int) Math.floor(a + u + 0.5f);
                    if (ai < 0) ai = 0;
                    else if (ai > 255) ai = 255;
                    px[y * bw + x] = ai << 24;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            bmp.setPixels(px, 0, bw, 0, 0, bw, bh);
            return bmp;
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (haloCache != null) {
                haloCache.recycle();
                haloCache = null;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (haloCache == null || cacheW != w || cacheH != h) {
                if (haloCache != null) haloCache.recycle();
                haloCache = buildHalo(w, h);
                cacheW = w;
                cacheH = h;
            }
            c.drawBitmap(haloCache, -bleedPx, -bleedPx, haloPaint);
            rect.set(inset, inset, w - inset, h - inset);
            c.drawRoundRect(rect, radius, radius, surfacePaint);
        }
    }

    /** v5.6.23: the inner surface of a card (tagged in {@link #card()}); all card children are
     *  added here so they share the same 12dp inner padding on all four sides. */
    private LinearLayout cardBody(LinearLayout card) {
        return (LinearLayout) card.getTag();
    }

    /** v5.6.0: launcher icon scaled to sizePx with rounded corners for the About card. */
    private Bitmap roundedLauncherIcon(int sizePx, float radiusPx) {
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        try {
            Bitmap src = BitmapFactory.decodeResource(getResources(), R.mipmap.ic_reader_launcher);
            if (src == null) return out;
            Bitmap scaled = Bitmap.createScaledBitmap(src, sizePx, sizePx, true);
            if (scaled != src) src.recycle();
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setShader(new BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(0, 0, sizePx, sizePx), radiusPx, radiusPx, p);
            scaled.recycle();
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** v5.4: inset panel used for the live font previews inside a card.
     *  v5.6.17: flat panel (no shadow) with the shared 10dp panel radius and deeper panelBg. */
    private LinearLayout previewPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.panelBg(this));
        bg.setCornerRadius(dp(RADIUS_PANEL));
        box.setBackgroundDrawable(bg);
        int p = dp(16);
        box.setPadding(p, p, p, p);
        return box;
    }


    /** v5.4: hairline divider between blocks inside a card. */
    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(RssColors.divider(this));
        return v;
    }

    private LinearLayout.LayoutParams dividerLp(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f)));
        lp.topMargin = topMargin;
        return lp;
    }

    /** v5.6.25: layout params for a section hint — same gutter as the title ink, and one
     *  shared gap above (SPACE_HINT_TOP) and below (SPACE_HINT_BOTTOM) so every module's
     *  card -> hint -> next title chain has the same rhythm. */
    private LinearLayout.LayoutParams hintLp(int padH) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = padH + dp(4);
        lp.rightMargin = padH + dp(4);
        // the CardBox above already ends 12dp (its halo reserve) below the card surface,
        // so SPACE_HINT_TOP alone puts the hint ~22dp under the surface
        lp.topMargin = dp(SPACE_HINT_TOP);
        lp.bottomMargin = dp(SPACE_HINT_BOTTOM);
        return lp;
    }

    /** v5.4: level-1 section header — accent bar + bold title, outside the card. */
    private LinearLayout sectionHeader(String text, int padH, int top, int bottom) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(padH + dp(4), top, padH, bottom);

        View bar = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.accent(this));
        bg.setCornerRadius(dp(1.5f));
        bar.setBackgroundDrawable(bg);
        LinearLayout.LayoutParams lpBar = new LinearLayout.LayoutParams(dp(3), dp(13));
        lpBar.rightMargin = dp(8);
        row.addView(bar, lpBar);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14.5f);
        tv.setTextColor(RssColors.title(this));
        tv.getPaint().setFakeBoldText(true);
        row.addView(tv, wrapWrap());
        return row;
    }

    /** Single-line setting row: title on the left, value on the right. Tag holds the value TextView.
     *  v5.6.24: the row pads itself 12dp on all four sides (same value as the card), so the text
     *  ink sits 12dp from the card edge top/bottom as well as left/right. The old 48dp
     *  min-height centred the text and left ~17dp of blank above and below it. */
    private LinearLayout settingRow(String title, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(CARD_ROW_PAD_V);
        row.setPadding(0, pad, 0, pad);           // 12dp top/bottom, left/right comes from the card body
        row.setClickable(true);
        row.setFocusable(true);

        // v7.2c: in the narrow overlay panel the label keeps its natural single-line width
        // (it used to be squeezed one character per line, e.g. 导/出/订/阅) and the value
        // column takes the remaining width, wrapping to two lines when needed.
        boolean compact = RssLandscape.isCompactPanel(this);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15f);
        t.setTextColor(RssColors.dialogTitle(this));
        t.setIncludeFontPadding(false);   // v5.6.24: ink sits right at the 12dp row padding
        if (compact) t.setSingleLine(true);
        LinearLayout.LayoutParams lpt = compact
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(t, lpt);

        // long values (e.g. the default prompt) wrap to two lines instead of being cut off
        TextView v = new TextView(this);
        v.setText(value == null ? "" : value);
        v.setTextSize(13.5f);
        v.setTextColor(RssColors.meta(this));
        v.setIncludeFontPadding(false);   // v5.6.24: same vertical metric as the title
        if (compact) {
            v.setSingleLine(false);
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
        } else if (title != null && title.contains("提示词")) {
            v.setSingleLine(false);
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
        } else {
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        }
        v.setGravity(Gravity.END);
        LinearLayout.LayoutParams lpv = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpv.leftMargin = compact ? dp(8) : dp(12);
        if (compact) {
            lpv.width = 0;
            lpv.weight = 1f;
        } else if (title != null && title.contains("提示词")) {
            lpv.width = 0;
            lpv.weight = 1.4f;
        }
        row.addView(v, lpv);
        row.setTag(v);
        return row;
    }

    /** v5.4: updates the summary text shown on the right side of a collapsible section header. */
    private static void setCollapsibleSummary(LinearLayout header, String summary) {
        if (header == null) return;
        View line = header.getChildAt(0);
        if (!(line instanceof LinearLayout)) return;
        LinearLayout row = (LinearLayout) line;
        for (int i = 0; i < row.getChildCount(); i++) {
            View c = row.getChildAt(i);
            if (c instanceof TextView && "rss_header_summary".equals(c.getTag())) {
                ((TextView) c).setText(summary == null ? "" : summary);
                return;
            }
        }
    }

    /** Collapsible section header: same level-1 style as {@link #sectionHeader} plus summary + chevron. */
    private LinearLayout collapsibleHeader(String title, String summary, boolean expanded,
                                           int padH, int top, int bottom, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(padH + dp(4), top, padH, bottom);
        box.setClickable(true);
        box.setFocusable(true);
        box.setOnClickListener(click);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        // v5.6.25: no 30dp min-height — the line is exactly as tall as the title row in
        // sectionHeader(), so collapsible titles share the plain titles' vertical rhythm.
        box.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View bar = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.accent(this));
        bg.setCornerRadius(dp(1.5f));
        bar.setBackgroundDrawable(bg);
        LinearLayout.LayoutParams lpBar = new LinearLayout.LayoutParams(dp(3), dp(13));
        lpBar.rightMargin = dp(8);
        line.addView(bar, lpBar);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(14.5f);
        t.setTextColor(RssColors.title(this));
        t.getPaint().setFakeBoldText(true);
        line.addView(t, wrapWrap());

        TextView sum = new TextView(this);
        sum.setText(summary == null ? "" : summary);
        sum.setTextSize(12.5f);
        sum.setTextColor(RssColors.meta(this));
        // v7.2c: in the narrow overlay panel the summary may wrap to a second line instead
        // of cutting the model name off ("已开启 · gpt-4o-m…").
        if (RssLandscape.isCompactPanel(this)) {
            sum.setSingleLine(false);
            sum.setMaxLines(2);
        } else {
            sum.setSingleLine(true);
        }
        sum.setEllipsize(TextUtils.TruncateAt.END);
        sum.setGravity(Gravity.END);
        sum.setTag("rss_header_summary");
        LinearLayout.LayoutParams lpSum = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpSum.leftMargin = dp(10);
        line.addView(sum, lpSum);

        TextView arrow = new TextView(this);
        arrow.setText(expanded ? "\u25BE" : "\u25B8");
        arrow.setTag("rss_header_arrow");
        arrow.setTextSize(14f);
        arrow.setTextColor(RssColors.meta(this));
        arrow.setGravity(Gravity.CENTER);
        arrow.setMinWidth(dp(26));
        LinearLayout.LayoutParams lpArrow = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpArrow.leftMargin = dp(6);
        line.addView(arrow, lpArrow);
        return box;
    }

    private String aiSummaryText() {
        String model = RssPrefs.aiModel(this);
        if (model == null || model.length() == 0) model = "未选择模型";
        return (RssPrefs.aiEnabled(this) ? "已开启" : "已关闭") + " · " + model;
    }

    private LinearLayout segment() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.segmentBg(this));
        // v5.6.17: 10dp track + 2dp inset + 8dp pill = concentric corners.
        bg.setCornerRadius(dp(RADIUS_PANEL));
        row.setBackgroundDrawable(bg);
        int p = dp(2);
        row.setPadding(p, p, p, p);
        return row;
    }

    private TextView segOption(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        // v7.2c: inside the narrow overlay panel 3- and 5-way segments shrink their label so
        // "跟随系统" / "思源黑体" stay complete instead of being clipped by equal weights.
        boolean compact = RssLandscape.isCompactPanel(this);
        float panelDp = RssLandscape.panelWidthDp(this);
        // v7.2d: compact narrow panels (<300dp) use 12sp; wider compact panels (300-330dp)
        // step up to 13sp since the 320dp+ panel gives each 3-way slot plenty of room.
        tv.setTextSize(compact ? (panelDp >= 300f ? 13f : 12f) : 14f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setMinHeight(dp(34));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setPadding(dp(compact ? 2 : 4), 0, dp(compact ? 2 : 4), 0);
        return tv;
    }

    private void addSegmentOption(LinearLayout seg, TextView opt) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        seg.addView(opt, lp);
    }

    private void styleOption(TextView tv, boolean selected) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(RADIUS_CONTROL));
        if (selected) {
            g.setColor(RssColors.accent(this));
            tv.setTextColor(RssColors.onAccent(this));
            tv.getPaint().setFakeBoldText(true);
        } else {
            g.setColor(0x00000000);
            tv.setTextColor(RssColors.dialogMessage(this));
            tv.getPaint().setFakeBoldText(false);
        }
        tv.setBackgroundDrawable(g);
    }

    /** v5.4: level-2 setting label inside a card. */
    private TextView subLabel(String text) {
        return subLabelTop(text, 0);
    }

    private TextView subLabelTop(String text, int top) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setTextColor(RssColors.dialogTitle(this));
        tv.setPadding(0, top, 0, 0);
        return tv;
    }

    /** v5.3.4: holder for the home-list style preview row. */
    private static final class ListPreview {
        RelativeLayout row;
        ImageView thumb;
        TextView title;
        TextView sum;
        TextView meta;
    }

    /** v5.3.4: holder for the article style preview block. */
    private static final class ArticlePreview {
        LinearLayout panel;
        TextView title;
        TextView author;
        TextView lead;
        TextView body1;
        TextView body2;
        View leadRule;
    }

    /** v5.3.4: builds a single home-list row (same layout as RssAdapter) for the font-size preview. */
    private ListPreview buildListPreview() {
        ListPreview p = new ListPreview();
        RelativeLayout row = new RelativeLayout(this);
        // v5.5.4: use the same inset preview panel style as the article preview so both
        // font-size previews look identical (background, corner radius, padding).
        // v5.6.17: shared panelBg / 10dp radius, thumbnail uses the 8dp control radius.
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.panelBg(this));
        bg.setCornerRadius(dp(RADIUS_PANEL));
        row.setBackgroundDrawable(bg);
        // v7.2c: in the narrow panel the preview thumbnail shrinks so the title/summary
        // column keeps a readable width (a 104dp thumb left almost no room for text).
        boolean compact = RssLandscape.isCompactPanel(this);
        int thumbW = compact ? 60 : 104;
        int thumbH = compact ? 42 : 72;
        int rowPad = compact ? 12 : 16;
        int textGap = compact ? (10 + thumbW + 10) : (15 + thumbW + 15);
        row.setPadding(dp(rowPad), dp(rowPad), dp(rowPad), dp(rowPad));

        ImageView thumb = new ImageView(this);
        thumb.setId(R.id.big_thumbnail);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ImgLoader.round(thumb, dp(RADIUS_CONTROL));
        ImgLoader.roundPlaceholder(thumb, dp(RADIUS_CONTROL), RssColors.thumbPlaceholder(this));
        RelativeLayout.LayoutParams lpThumb = new RelativeLayout.LayoutParams(dp(thumbW), dp(thumbH));
        lpThumb.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        lpThumb.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        row.addView(thumb, lpThumb);
        loadAssetPreview(thumb, "img/preview_t1.png");

        TextView title = new TextView(this);
        title.setId(R.id.title);
        title.setText("锤子手机 T1 正式发布");
        title.setTextColor(RssColors.title(this));
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setIncludeFontPadding(false);
        RelativeLayout.LayoutParams lpTitle = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTitle.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpTitle.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        lpTitle.rightMargin = dp(textGap);
        row.addView(title, lpTitle);

        TextView sum = new TextView(this);
        sum.setId(R.id.content);
        sum.setText("5 月 20 日，锤子科技在北京国家会议中心发布 Smartisan T1，搭载 4.95 英寸屏幕与 Smartisan OS。");
        sum.setTextColor(RssColors.summary(this));
        sum.setMaxLines(2);
        sum.setEllipsize(TextUtils.TruncateAt.END);
        sum.setIncludeFontPadding(false);
        RelativeLayout.LayoutParams lpSum = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSum.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpSum.addRule(RelativeLayout.BELOW, title.getId());
        lpSum.rightMargin = dp(textGap);
        lpSum.topMargin = dp(6);
        row.addView(sum, lpSum);

        TextView meta = new TextView(this);
        meta.setId(R.id.author);
        meta.setText("锤子科技 · 刚刚");
        meta.setTextColor(RssColors.meta(this));
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        RelativeLayout.LayoutParams lpMeta = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpMeta.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpMeta.addRule(RelativeLayout.BELOW, sum.getId());
        lpMeta.rightMargin = dp(textGap);
        lpMeta.topMargin = dp(8);
        row.addView(meta, lpMeta);

        p.row = row;
        p.thumb = thumb;
        p.title = title;
        p.sum = sum;
        p.meta = meta;
        return p;
    }

    /** v5.3.4: builds the article style preview (title, author, lead, body copy) from a T1 sample article. */
    private ArticlePreview buildArticlePreview() {
        boolean night = RssColors.isNight(this);
        ArticlePreview p = new ArticlePreview();
        LinearLayout panel = previewPanel();
        boolean compact = RssLandscape.isCompactPanel(this);
        int pp = compact ? 12 : 16;
        panel.setPadding(dp(pp), dp(pp), dp(pp), dp(pp));
        p.panel = panel;

        TextView title = new TextView(this);
        title.setText("锤子手机 T1 正式发布");
        title.setGravity(Gravity.CENTER);
        title.setTextColor(night ? 0xffededed : 0xff343434);
        title.setIncludeFontPadding(false);
        panel.addView(title, matchWrap(0));
        p.title = title;

        TextView author = new TextView(this);
        author.setText("锤子科技 · 2014-05-20");
        author.setGravity(Gravity.CENTER);
        author.setTextColor(RssColors.meta(this));
        author.setIncludeFontPadding(false);
        LinearLayout.LayoutParams lpAuthor = matchWrap(dp(14));
        lpAuthor.bottomMargin = dp(24);
        panel.addView(author, lpAuthor);
        p.author = author;

        TextView lead = new TextView(this);
        lead.setText("Smartisan OS 与硬件工艺的全面亮相");
        lead.setGravity(Gravity.CENTER);
        lead.setTextColor(night ? 0xffc4c4c4 : 0xff5c5c5c);
        lead.setIncludeFontPadding(false);
        panel.addView(lead, matchWrap(0));
        p.lead = lead;

        View rule = new View(this);
        rule.setBackgroundColor(night ? 0xff3a3a3a : 0xffe4e4e4);
        LinearLayout.LayoutParams lpRule = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f)));
        lpRule.topMargin = dp(14);
        lpRule.bottomMargin = dp(18);
        panel.addView(rule, lpRule);
        p.leadRule = rule;

        TextView body1 = new TextView(this);
        body1.setText("5 月 20 日晚，锤子科技在北京国家会议中心举行发布会，正式推出旗下首款智能手机 Smartisan T1。");
        body1.setTextColor(night ? 0xffb8b8b8 : 0xff525252);
        body1.setIncludeFontPadding(false);
        panel.addView(body1, matchWrap(0));
        p.body1 = body1;

        TextView body2 = new TextView(this);
        body2.setText("Smartisan T1 采用 4.95 英寸 1080p 屏幕，搭载高通骁龙 801 处理器，运行基于 Android 定制的 Smartisan OS，16GB 版售价 3000 元。");
        body2.setTextColor(night ? 0xffb8b8b8 : 0xff525252);
        body2.setIncludeFontPadding(false);
        panel.addView(body2, matchWrap(dp(14)));
        p.body2 = body2;
        return p;
    }

    private void loadAssetPreview(ImageView view, String assetPath) {
        try {
            java.io.InputStream in = getAssets().open(assetPath);
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            if (bmp != null) {
                ImgLoader.setBitmap(view, bmp);
                // v5.3.4: make sure the rounded bitmap really replaces the placeholder background
                view.setBackgroundDrawable(null);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Home list preview: title / summary / meta scaled by the list font size (no family/weight change). */
    private void applyListPreview(ListPreview p, String fontClass) {
        float scale = RssPrefs.listFontScale(fontClass);
        p.title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f * scale);
        p.title.setLineSpacing(dp(5) * scale, 1f);
        p.sum.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f * scale);
        p.sum.setLineSpacing(dp(4) * scale, 1f);
        p.meta.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f * scale);
    }

    /** v5.3.4: article preview — mirrors the reader CSS (21/30 title, 13/19 author, 17/34 lead, 16/26 body). */
    private void applyPreview(ArticlePreview p, String fontClass, String family, String weight) {
        float scale = RssPrefs.listFontScale(fontClass);
        float body = 16f * scale;
        float lead = Math.max(body + 1f, body * 1.08f);
        float title = 21f * scale;
        float author = 13f * scale;

        p.title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, title);
        p.title.setLineSpacing(dp((30f - 21f) * scale), 1f);
        applyArticleTypeface(p.title, family, "bold");

        p.author.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, author);
        p.author.setLineSpacing(dp((19f - 13f) * scale), 1f);
        applyArticleTypeface(p.author, family, weight);

        p.lead.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, lead);
        p.lead.setLineSpacing(dp((26f * 1.3f - 17.3f) * scale), 1f);
        applyArticleTypeface(p.lead, family, "medium");

        p.body1.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, body);
        p.body1.setLineSpacing(dp((26f - 16f) * scale), 1f);
        applyArticleTypeface(p.body1, family, weight);
        p.body2.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, body);
        p.body2.setLineSpacing(dp((26f - 16f) * scale), 1f);
        applyArticleTypeface(p.body2, family, weight);

        LinearLayout.LayoutParams lp2 = (LinearLayout.LayoutParams) p.body2.getLayoutParams();
        lp2.topMargin = dp(14f * scale);
        p.body2.setLayoutParams(lp2);

        // keep the preview proportional to the card width: the reader shows the article at
        // ~360dp viewport, so scale the type sizes with the actual panel width.
        if (p.panel.getWidth() > 0) {
            float factor = p.panel.getWidth() / getResources().getDisplayMetrics().density / 360f;
            if (factor > 0.4f && factor < 1.6f) {
                p.title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, title * factor);
                p.author.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, author * factor);
                p.lead.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, lead * factor);
                p.body1.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, body * factor);
                p.body2.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, body * factor);
            }
        }

        // v5.6.8: mirror the reader's tracking for the bundled Source Han fonts so switching
        // 跟随系统 <-> 思源黑体 / 思源宋体 visibly updates the preview (system = no extra
        // tracking; Source Han = 0.02em headings / 0.04em body copy, see RssLayout.css).
        applyPreviewSpacing(p.title, family, 0.02f);
        applyPreviewSpacing(p.author, family, 0.04f);
        applyPreviewSpacing(p.lead, family, 0.04f);
        applyPreviewSpacing(p.body1, family, 0.04f);
        applyPreviewSpacing(p.body2, family, 0.04f);
    }

    /** v5.6.8: extra letter spacing for bundled Source Han fonts, 0 for 跟随系统. */
    private static void applyPreviewSpacing(TextView tv, String family, float em) {
        if (android.os.Build.VERSION.SDK_INT < 21) return;
        boolean bundled = RssPrefs.FONT_FAMILY_SANS.equals(family) || RssPrefs.FONT_FAMILY_SERIF.equals(family);
        tv.setLetterSpacing(bundled ? em : 0f);
    }

    /** Applies the bundled (or system) typeface for family + weight to a preview TextView. */
    private void applyArticleTypeface(TextView tv, String family, String weight) {
        android.graphics.Typeface bundled = bundledTypeface(family, weight);
        if (bundled != null) {
            tv.setTypeface(bundled);
        } else {
            tv.setTypeface(typefaceFor(family, weight));
        }
        tv.getPaint().setFakeBoldText(false);
    }

    private static android.graphics.Typeface typefaceFor(String family, String weight) {
        int weightNum;
        if ("bold".equals(weight)) weightNum = 700;
        else if ("medium".equals(weight)) weightNum = 500;
        else if ("light".equals(weight)) weightNum = 300;
        else weightNum = 400;
        String fam;
        if (RssPrefs.FONT_FAMILY_SERIF.equals(family)) fam = "serif";
        else if (RssPrefs.FONT_FAMILY_SANS.equals(family)) fam = "sans-serif";
        else fam = null;
        // v5.6.8: on API 28+ map the four weight levels onto the system font weight axis
        // (300/400/500/700) so 跟随系统 responds to 字重 changes instead of collapsing into
        // just NORMAL / BOLD.
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.graphics.Typeface base = fam == null
                    ? android.graphics.Typeface.DEFAULT
                    : android.graphics.Typeface.create(fam, android.graphics.Typeface.NORMAL);
            return android.graphics.Typeface.create(base, weightNum, false);
        }
        int style = weightNum >= 600 ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL;
        if (fam == null) return android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, style);
        return android.graphics.Typeface.create(fam, style);
    }

    /** v5.4: loads the bundled Source Han typeface from assets (falls back to system). */
    private android.graphics.Typeface bundledTypeface(String family, String weight) {
        String asset = RssPrefs.articleFontAsset(family, weight);
        if (asset == null) return null;
        try {
            return android.graphics.Typeface.createFromAsset(getAssets(), asset);
        } catch (Throwable t) {
            return null;
        }
    }

    // ---- v5.5.7: OPML import / export + background refresh ----

    private static String autoRefreshHint(Context ctx) {
        String base = "开启后由系统按所选间隔在后台检查订阅更新；关闭时不产生后台任务。";
        long last = RssPrefs.lastAutoRefresh(ctx);
        if (last <= 0) return base + "\n上次自动刷新：尚未执行";
        String t;
        try {
            t = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(last));
        } catch (Throwable e) {
            t = "";
        }
        String sum = RssPrefs.lastAutoRefreshSummary(ctx);
        return base + "\n上次自动刷新：" + t + (sum == null || sum.length() == 0 ? "" : "（" + sum + "）");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        final Uri uri = data.getData();
        if (uri == null) return;
        final Context app = getApplicationContext();
        if (requestCode == REQ_EXPORT_OPML) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String msg;
                    try {
                        List<RssFeed> ordered = RssOpml.orderedFeeds(app);
                        String xml = RssOpml.buildXml(ordered, System.currentTimeMillis());
                        OutputStream os = app.getContentResolver().openOutputStream(uri, "wt");
                        if (os == null) throw new java.io.IOException("无法写入文件");
                        try {
                            os.write(xml.getBytes("UTF-8"));
                            os.flush();
                        } finally {
                            os.close();
                        }
                        msg = "已导出 " + ordered.size() + " 个订阅";
                    } catch (Throwable t) {
                        String m = t.getMessage();
                        msg = "导出失败：" + (m == null || m.length() == 0 ? t.getClass().getSimpleName() : m);
                    }
                    final String out = msg;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) Toast.makeText(RssSettingsActivity.this, out, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }).start();
        } else if (requestCode == REQ_IMPORT_OPML) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String msg;
                    int added = 0;
                    try {
                        String xml = readText(app, uri, MAX_OPML_BYTES);
                        List<RssOpml.Entry> entries = RssOpml.parseXml(xml);
                        if (entries.isEmpty()) {
                            msg = "文件中没有可导入的订阅";
                        } else {
                            RssOpml.ImportResult res = RssOpml.importInto(app, entries);
                            added = res.added;
                            msg = "已导入 " + res.added + " 个订阅";
                            if (res.skipped > 0) msg += "，跳过 " + res.skipped + " 个已存在";
                            if (res.failed > 0) msg += "，失败 " + res.failed + " 个";
                        }
                    } catch (Throwable t) {
                        String m = t.getMessage();
                        msg = "导入失败：" + (m == null || m.length() == 0 ? t.getClass().getSimpleName() : m);
                    }
                    final String out = msg;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) Toast.makeText(RssSettingsActivity.this, out, Toast.LENGTH_SHORT).show();
                        }
                    });
                    if (added > 0) {
                        try {
                            RssService.refreshAll(app, 0);
                        } catch (Throwable ignored) {
                        }
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    RssBus.notifyFeedsChanged();
                                } catch (Throwable ignored) {
                                }
                            }
                        });
                    }
                }
            }).start();
        }
    }

    private static String readText(Context ctx, Uri uri, int maxBytes) throws java.io.IOException {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new java.io.IOException("无法读取文件");
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > maxBytes) throw new java.io.IOException("文件过大");
                bo.write(buf, 0, n);
            }
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }

}
