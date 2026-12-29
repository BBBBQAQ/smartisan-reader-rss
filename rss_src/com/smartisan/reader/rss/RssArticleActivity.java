package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.smartisan.reader.R;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import com.smartisan.reader.activities.BaseActivity;
import smartisan.widget.TitleBar;

/** Article reading page: original app.css typography inside a WebView, with a native TitleBar. */
public class RssArticleActivity extends BaseActivity {

    private static final String EXTRA_ID = "rss_article_id";
    private static final String EXTRA_TITLE = "rss_article_title";
    private static final String EXTRA_LINK = "rss_article_link";
    private static final String EXTRA_CONTENT = "rss_article_content";
    private static final String EXTRA_AUTHOR = "rss_article_author";
    private static final String EXTRA_FEED = "rss_article_feed";
    // v5.6.30: list scope the article was opened from (category tab / search / unread filter)
    private static final String EXTRA_SCOPE_CATEGORY = "rss_article_scope_category";
    private static final String EXTRA_SCOPE_KEYWORD = "rss_article_scope_keyword";
    private static final String EXTRA_SCOPE_UNREAD = "rss_article_scope_unread";
    /** v7.1r: three-way list read-state filter the article was opened from (0 全部 / 1 未读 / 2 已读). */
    private static final String EXTRA_SCOPE_FILTER = "rss_article_scope_filter";
    // v5.6.44: feed scope when the article is opened from a feed's standalone page
    private static final String EXTRA_SCOPE_FEED = "rss_article_scope_feed";
    /** v7.2at: reading progress 0..1 carried when rotating from the landscape article pane (-1 = none). */
    private static final String EXTRA_START_PROGRESS = "rss_article_start_progress";

    private WebView webView;
    private FrameLayout webContainer;
    private View stateView;
    private View progress;
    private int bottomInset;
    private RssItem item;
    private String fontClass = "";
    private RssLayout.Plan plan = RssLayout.defaultPlan();
    private boolean loaded;
    private boolean pageShown;
    private String renderedSig = "";
    /** v5.6.12: increments on every load/retry/destroy so stale background work is ignored. */
    private volatile int loadGen;

    // ---- v5.6.30: pull-down = 上一篇, pull-up = 下一篇 (same tab scope as the list) ----
    private String scopeCategory;
    private String scopeKeyword;
    /** v7.1r: read-state filter of the list the article was opened from (RssStore.READ_FILTER_*). */
    private int scopeFilter;
    /** v5.6.44: > 0 when opened from the standalone feed page (prev / next stay in the feed). */
    private long scopeFeed;
    /** Frame that hosts the current page and the preloaded neighbour preview. */
    private PagerStage stage;
    /** Staging pane: the neighbour rendered by a second, identical WebView (hidden). */
    private FrameLayout incomingPage;
    private WebView incomingWeb;
    private View incomingLoading;
    private boolean incomingLoaderVisible;
    private volatile RssItem incomingItem;
    private int incomingDir;
    private String incomingKey = "";
    private volatile int incomingGen;
    /** v5.6.31: everything built for the staged neighbour — adopted on hand-off without rebuilding. */
    private Rendered incomingRendered;
    private boolean incomingReady;
    /** Neighbours of the article currently shown, resolved from the same list scope. */
    private RssItem prevItem;
    private RssItem nextItem;
    private long neighborsForId = -1;
    /**
     * v5.6.41: ordered id sequence of the list scope captured when the page opened. Neighbours
     * are resolved inside this sequence instead of re-querying "nearest unread" every time —
     * with the unread-only filter the set shrinks on each hand-off, so a fresh SQL lookup made
     * the path drift (jumping over articles / bouncing back).
     */
    private List<Long> scopeOrder;
    private String loadedArticleKey = "";
    // page scroll state reported by the in-page script (background bridge thread -> volatile)
    private volatile int pageScrollY;
    private volatile int pageMaxScroll;
    private volatile boolean pageScrollKnown;
    // v7.2at: reading progress carried from the landscape reader; applied to the fresh page
    // (kept briefly so a follow-up full-content reload also lands at the same spot).
    private float startProgress = -1f;
    private long startProgressDeadline;
    private boolean rotFadePending;
    private final AtomicBoolean scrollCheckPending = new AtomicBoolean(false);
    // gesture state
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private VelocityTracker pagerVt;
    private ValueAnimator pagerAnim;
    private int pagerDir;
    private float pagerOffset;
    private float pagerAnchorY;
    private boolean pagerEdgeMode;
    private float pagerTopAnchorY = Float.NaN;
    private float pagerBottomAnchorY = Float.NaN;
    private boolean pagerTouching;
    // v5.6.32: one quiet capsule at the top for the hand-off ("进入上一篇 / 进入下一篇")
    // and the edge notice ("已经是第一篇 / 已经是最后一篇")
    private TextView navHint;
    private int hintToken;
    private Runnable hintFadeRunnable;
    /** v5.6.31: hand-off committed before the staged page finished painting. */
    private boolean promotePending;
    private RssItem promoteTarget;
    private int promoteToken;
    private Runnable promoteWatchdog;
    /** v5.6.31: quiet window so staging never competes with the visible page's frames. */
    private long previewNotBefore;
    private boolean previewRefreshPosted;

    /** v5.6.31: an article fully rendered to reader HTML plus the state adopted with it. */
    private static final class Rendered {
        RssItem article;
        RssLayout.Plan plan;
        String key;
        String sig;
        String fontClass;
        String html;
        String rawHtml;
        String plain;
        List<String> paras;
        String trSig;
        String aiSig;
        String cachedAi;
        Map<Integer, String> cachedTr;
        int titleIndex;
        RssItem prev;
        RssItem next;
        boolean hasNav;
    }

    /** v5.6.31: one page pane = WebView + its loading overlay. Both panes are identical. */
    private static final class PagePane {
        FrameLayout box;
        WebView web;
        View loader;
    }

    // v4.2: AI summary card (collapsed by default, expands to show the generated summary)
    private LinearLayout aiCard;
    private LinearLayout aiBodyWrap;
    private TextView aiBody;
    private TextView aiToggle;
    private String aiState = ""; // "" | loading | done | error
    private String aiError = "";
    private String aiSummary = "";
    private String aiPlain = "";
    private boolean aiExpanded;
    private boolean aiRequested;
    // v4.5: retry progress + cancelable request
    private RssAi.Request aiReq;
    /** v5.6.30: bumps when the article switches / the card resets; stale AI callbacks are ignored. */
    private volatile int aiGen;
    private int aiAttempt;
    private int aiMaxAttempts = RssAi.MAX_ATTEMPTS;
    private String aiLastError = "";
    // v7.1: AI panel = translucent frosted glass over the article behind it (collapsed and expanded)
    private FrostBg frostBg;
    private Bitmap frostBmp;
    /** v7.1h: soft shadow around the panel (edge definition + depth). v7.2ag: full 2D wrap. */
    private View aiShadow;
    /** v7.2ai: drawable driven by card geometry (fixed View bounds, cached blurred silhouette). */
    private PanelShadow aiShadowDrawable;
    /** v7.2ag: overhang of the shadow silhouette beyond the card on the top / left / right. */
    private int aiShadowPad;
    private int aiPadCss = -1;
    /** v7.2ah: collapsed AI bar peek — 8dp top + 32dp header + 8dp bottom = 48dp (was 60dp).
     *  v7.2ai: the card keeps this compact padding in both states; the expanded panel's extra
     *  air (12dp total vs the 8dp peek) rides on the body's margins so the resize animation
     *  never re-pads the card (one layout pass per frame, no padding churn). */
    private static final int AI_BAR_PAD_V = 8;
    private static final int AI_EXP_PAD_V = 12;
    private static final int AI_BAR_HEADER = 32;
    private static final int AI_BAR_DP = AI_BAR_PAD_V * 2 + AI_BAR_HEADER;
    /** v7.1b: downscale factor of the blurred backdrop snapshot (1/8 of the panel size). */
    private static final int FROST_SCALE = 8;
    /** v7.1n: fade of the native snapshot over the confirmed live CSS frosted layer. */
    private static final long LIVE_FADE_MS = 180L;
    /**
     * v7.1o: the backdrop never swaps while the panel is at rest — after a panel animation
     * lands on the native snapshot, the live CSS layer is only armed underneath it (after the
     * landing has settled) and faded in when the page starts moving.
     */
    private static final long FROST_ARM_DELAY = 320L;
    /** v7.1o: debounce for pre-capturing a warm snapshot while the live CSS layer is at rest. */
    private static final long FROST_WARM_DELAY = 300L;
    private boolean frostFadeOnReady;
    /** signature of the last captured snapshot — lets a panel transition reuse it without a WebView draw. */
    private String frostCapKey = "";
    private int frostCapScroll = -1;
    private int frostCapMax = -1;
    private int frostCapW = -1;
    private int frostCapCapH = -1;
    private boolean frostCapNight;
    /** v7.1e: base interval between backdrop re-captures (the backdrop itself slides with scroll). */
    private static final long FROST_MIN_INTERVAL = 90L;
    /** v7.1e: adaptive interval — stretched when a WebView software draw is expensive. */
    private long frostInterval = FROST_MIN_INTERVAL;
    private long frostLastCapture;
    private boolean frostRefreshPending;
    private long frostRefreshWhen;
    /** v7.1e: CSS scroll offset the current backdrop snapshot was captured at. */
    private int frostCaptureScrollY;
    /** v7.1j: the page's WebView reported CSS backdrop-filter support (live GPU frosted layer). */
    private boolean frostCssSupported;
    /** v7.1j: the page's CSS frosted layer is the active backdrop (native snapshot hidden). */
    private boolean frostLive;

    // v5.4: AI translation (paragraph-by-paragraph, injected below each source block)
    private ImageView translateBtn;
    private boolean trOn;
    private boolean trBusy;
    private RssAi.Request trReq;
    /** v5.6.30: bumps whenever a translation request is started / cancelled; stale callbacks are ignored. */
    private volatile int trGen;
    /** Translated paragraphs of the current article, indexed by data-tr order. */
    private final Map<Integer, String> trMap = new HashMap<Integer, String>();
    /** Plain text of each translatable block in the cleaned article HTML (for translation). */
    private final List<String> trParas = new ArrayList<String>();
    /** v5.6.7: data-tr index stamped on the title heading, or -1 when the title is not translated. */
    private int trTitleIndex = -1;
    private String trArticleKey = "";
    /** v5.5.4: translation mode last seen in onResume, to react to settings changes. */
    private String lastTrMode = "";
    /** v5.6.46: "翻译系统相同语言内容" sub-option last seen in onResume. */
    private boolean lastTrSameLang = true;
    /**
     * v5.6.42: a manual toggle tapped before the article finished loading (1 = on, -1 = off,
     * 0 = none). Adopted when the page is ready, so an early tap is never overwritten back
     * to "off" by the load thread.
     */
    private int trPending;
    /**
     * v5.6.42: true from loadDataWithBaseURL until the document has finished loading; cached
     * translations are injected only after that (an early script runs against the old page).
     */
    private volatile boolean pageLoading;
    /** v5.6.42: token of the latest main-page load, so callbacks of a superseded load are ignored. */
    private volatile int pageGen;
    /**
     * v5.6.42: per-article translation choice made in this session (key -> on/off, LRU capped).
     * Returning to the list and opening the same article again restores its translated view.
     */
    private static final java.util.LinkedHashMap<String, Boolean> TR_MANUAL_ON =
            new java.util.LinkedHashMap<String, Boolean>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > 64;
                }
            };
    /** Last cleaned article HTML (with data-tr stamps) and its body class, for translation refresh. */
    private String lastRawHtml = "";
    private String lastBodyClass = "";
    /** v5.5.5: AI settings signatures the in-memory caches belong to (for persistence). */
    private String trCacheSig = "";
    private String aiCacheSig = "";


    public static void open(Context ctx, RssItem it) {
        open(ctx, it, null, null, false);
    }

    /**
     * v5.6.44: opens an article from a feed's standalone page; the reader's prev / next
     * neighbours are restricted to articles of that feed.
     */
    public static void open(Context ctx, RssItem it, long feedId) {
        open(ctx, it, null, null, false, feedId);
    }

    /**
     * v5.6.30: opens an article remembering the list scope it was tapped from, so the
     * pull-down / pull-up neighbours are resolved inside that same category tab (and the
     * active search keyword / unread-only filter, when present).
     */
    public static void open(Context ctx, RssItem it, String category, String keyword, boolean unreadOnly) {
        open(ctx, it, category, keyword, unreadOnly ? RssStore.READ_FILTER_UNREAD : RssStore.READ_FILTER_ALL, 0L);
    }

    /** v7.1r: opens an article with the home list's three-way read-state filter (0 全部 / 1 未读 / 2 已读). */
    public static void open(Context ctx, RssItem it, String category, String keyword, int readFilter) {
        open(ctx, it, category, keyword, readFilter, 0L);
    }

    /** v5.6.44: full overload adding an optional feed scope (0 = no feed restriction). */
    public static void open(Context ctx, RssItem it, String category, String keyword,
                            boolean unreadOnly, long feedId) {
        open(ctx, it, category, keyword, unreadOnly ? RssStore.READ_FILTER_UNREAD : RssStore.READ_FILTER_ALL, feedId);
    }

    /** v7.1r: full overload with the three-way read-state filter and an optional feed scope. */
    public static void open(Context ctx, RssItem it, String category, String keyword,
                            int readFilter, long feedId) {
        open(ctx, it, category, keyword, readFilter, feedId, -1f);
    }

    /**
     * v7.2at: opens the article page carrying the reading progress (0..1) from the landscape
     * reader, so a landscape -> portrait rotation lands at the same spot instead of the top.
     */
    public static void open(Context ctx, RssItem it, String category, String keyword,
                            int readFilter, long feedId, float startProgress) {
        if (ctx == null || it == null) return;
        if (readFilter < RssStore.READ_FILTER_ALL || readFilter > RssStore.READ_FILTER_READ) {
            readFilter = RssStore.READ_FILTER_ALL;
        }
        Intent i = new Intent(ctx, RssArticleActivity.class);
        i.putExtra(EXTRA_ID, it.id);
        i.putExtra(EXTRA_TITLE, it.title);
        i.putExtra(EXTRA_LINK, it.link);
        i.putExtra(EXTRA_CONTENT, it.content);
        i.putExtra(EXTRA_AUTHOR, it.author);
        i.putExtra(EXTRA_FEED, it.feedTitle);
        if (category != null) i.putExtra(EXTRA_SCOPE_CATEGORY, category);
        if (keyword != null && keyword.trim().length() > 0) i.putExtra(EXTRA_SCOPE_KEYWORD, keyword.trim());
        if (readFilter != RssStore.READ_FILTER_ALL) i.putExtra(EXTRA_SCOPE_FILTER, readFilter);
        if (readFilter == RssStore.READ_FILTER_UNREAD) i.putExtra(EXTRA_SCOPE_UNREAD, true);
        if (feedId > 0) i.putExtra(EXTRA_SCOPE_FEED, feedId);
        if (startProgress >= 0f) i.putExtra(EXTRA_START_PROGRESS, Math.min(1f, startProgress));
        if (!(ctx instanceof android.app.Activity)) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        ctx.startActivity(i);
        if (ctx instanceof android.app.Activity) {
            // v7.2at: rotation handoff — no window transition, the page simply replaces the
            // landscape frame in place.
            try {
                ((android.app.Activity) ctx).overridePendingTransition(0, 0);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * v7.2ac: the article page follows the device orientation. Rotating to landscape hands the
     * current article to the landscape host's fullscreen paged reader and finishes this page;
     * leaving that reader then lands on the landscape shell (horizontal mode is kept). Rotating
     * back to portrait is handled by the landscape shell's updateOrientationMode(), which
     * reopens this page with the carried article.
     *
     * v7.2ae: this activity (and the host) declares screenOrientation="user" instead of
     * "fullSensor" — the rotation follows the system auto-rotate switch (device rotation lock
     * keeps the current orientation, no switch at all) and avoids reverse / upside-down
     * orientations, so the rotation direction is stable.
     */
    /** v7.2at: reading progress 0..1 of the current portrait page (-1 when unknown). */
    private float portraitProgress() {
        try {
            if (pageScrollKnown && pageMaxScroll > 0) {
                float p = pageScrollY / (float) pageMaxScroll;
                if (p < 0f) p = 0f;
                if (p > 1f) p = 1f;
                return p;
            }
        } catch (Throwable ignored) {
        }
        return -1f;
    }

    private void handoffToLandscape() {
        RssItem it = item != null ? item : itemFromIntent();
        if (it == null) {
            finish();
            return;
        }
        RssBus.requestLandscapeArticle(it, scopeCategory, scopeKeyword, scopeFilter, scopeFeed,
                portraitProgress());
        try {
            Intent home = new Intent();
            home.setClassName(this, "com.smartisan.reader.activities.MainActivity_");
            home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(home);
        } catch (Throwable ignored) {
        }
        finish();
        try {
            overridePendingTransition(0, 0);
        } catch (Throwable ignored) {
        }
    }

    /** v7.2ac: minimal article from launch extras, used before the async load seeded {@link #item}. */
    private RssItem itemFromIntent() {
        try {
            Intent i = getIntent();
            if (i == null) return null;
            long id = i.getLongExtra(EXTRA_ID, 0L);
            RssItem it = new RssItem();
            it.id = id;
            it.title = i.getStringExtra(EXTRA_TITLE);
            it.link = i.getStringExtra(EXTRA_LINK);
            it.content = i.getStringExtra(EXTRA_CONTENT);
            it.author = i.getStringExtra(EXTRA_AUTHOR);
            it.feedTitle = i.getStringExtra(EXTRA_FEED);
            if (id <= 0 && (it.title == null || it.title.length() == 0)
                    && (it.link == null || it.link.length() == 0)) {
                return null;
            }
            return it;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * v7.2av: display rotation as the ground truth for the handoff decision — a stale
     * configuration callback right after a rotation must not hand the page over while the
     * display is still in the other orientation.
     */
    private boolean displayLandscapeNow() {
        try {
            android.view.WindowManager wm = (android.view.WindowManager)
                    getSystemService(android.content.Context.WINDOW_SERVICE);
            if (wm != null) {
                android.graphics.Point p = new android.graphics.Point();
                wm.getDefaultDisplay().getRealSize(p);
                if (p.x > 0 && p.y > 0) return p.x > p.y;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (newConfig == null) return;
        if (newConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            // v7.2av: only hand over once the display really is landscape; a stale callback
            // would otherwise finish this page and strand the reader without its article.
            if (!isFinishing() && displayLandscapeNow()) handoffToLandscape();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lastTrMode = RssPrefs.aiTrMode(this);
        lastTrSameLang = RssPrefs.aiTrSameLang(this);
        fontClass = RssPrefs.articleFontClass(this);
        scopeCategory = getIntent().getStringExtra(EXTRA_SCOPE_CATEGORY);
        scopeKeyword = getIntent().getStringExtra(EXTRA_SCOPE_KEYWORD);
        if (scopeKeyword != null && scopeKeyword.trim().length() == 0) scopeKeyword = null;
        scopeFilter = getIntent().getIntExtra(EXTRA_SCOPE_FILTER,
                getIntent().getBooleanExtra(EXTRA_SCOPE_UNREAD, false)
                        ? RssStore.READ_FILTER_UNREAD : RssStore.READ_FILTER_ALL);
        if (scopeFilter < RssStore.READ_FILTER_ALL || scopeFilter > RssStore.READ_FILTER_READ) {
            scopeFilter = RssStore.READ_FILTER_ALL;
        }
        scopeFeed = getIntent().getLongExtra(EXTRA_SCOPE_FEED, 0L);
        // v7.2at: progress carried from the landscape reader (applied once the page paints)
        startProgress = getIntent().getFloatExtra(EXTRA_START_PROGRESS, -1f);
        startProgressDeadline = android.os.SystemClock.uptimeMillis() + 1800L;
        if (startProgress > 1f) startProgress = 1f;
        if (startProgress < 0f) startProgress = -1f;

        // v7.2ac: opened while the device is already landscape — hand straight over to the
        // landscape host's fullscreen reader instead of drawing a stretched portrait page.
        if (displayLandscapeNow()
                || getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            handoffToLandscape();
            return;
        }

        final RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(RssColors.pageBg(this));
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // v5.6.17: edge-to-edge — title bar surface continues behind the status bar.
        final View statusBg = new View(this);
        statusBg.setBackgroundColor(RssColors.titleBarBg(this));
        RelativeLayout.LayoutParams lpStatusBg = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        lpStatusBg.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(statusBg, lpStatusBg);

        final View titleRoot = LayoutInflater.from(this).inflate(R.layout.titlebar, root, false);
        titleRoot.setId(0x7e500101);
        View aboveLine = titleRoot.findViewById(R.id.line_above_titlebar);
        if (aboveLine != null) aboveLine.setVisibility(View.GONE);
        // v4.5: TitleBar paints its 2px divider just below its own bounds; with the shadow
        // placeholder removed titleRoot is shorter, so let the divider overflow unclipped.
        ((android.view.ViewGroup) titleRoot).setClipChildren(false);
        root.addView(titleRoot);
        // v4.5: the shadow band must not reserve a white strip under the title bar. The layout's
        // shadow placeholder is removed (GONE still leaves a 15dp gap because titleRoot wraps
        // content and BELOW aligns to its bottom edge); the shadow itself is re-added as an
        // overlay drawn on top of the article content (same drawable, same position).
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
        tb.setCenterText(R.string.app_ch_name);
        tb.setShadowVisible(false);
        ImageView back = tb.a(R.drawable.back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        // v5.4: the top-right share button became the AI translation toggle (锤子风格图标)
        // v7.2af: the two top-right icons are swapped — "更多" takes the rightmost slot at the
        // edge and the translation toggle sits to its left.
        ImageView moreBtn = tb.b(iconRes(R.drawable.ic_more_normal, "rss_ic_more_selector"), 1);
        moreBtn.setContentDescription("更多");
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (item == null) return;
                RssDialogs.showArticleMenu(RssArticleActivity.this, item, null);
            }
        });

        translateBtn = tb.b(iconRes(R.drawable.standard_icon_share_selector, "rss_ic_translate_selector"), 2);
        translateBtn.setContentDescription("AI 翻译");
        translateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTranslate();
            }
        });

        // v5.6.30/v5.6.31: stage hosts two identical page panes — the visible article and a
        // hidden staging pane that renders the neighbour completely. Committing a hand-off
        // swaps their roles (no reload, no rebuild), so the new article is on screen in the
        // same frame it finishes rolling in.
        RelativeLayout.LayoutParams lpWeb = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        // BELOW must point at a direct child of root; title_bar itself lives inside titleRoot.
        lpWeb.addRule(RelativeLayout.BELOW, titleRoot.getId());
        stage = new PagerStage(this);
        stage.setBackgroundColor(RssColors.pageBg(this));
        root.addView(stage, lpWeb);

        PagePane mainPane = createPagePane();
        webContainer = mainPane.box;
        webView = mainPane.web;
        // v7.2at: a page opened by the landscape->portrait rotation fades its text in on the
        // first paint, so the reflow reads as a rotation rather than a reload pop.
        if (startProgress >= 0f) {
            rotFadePending = true;
            webView.setAlpha(0f);
        }
        progress = mainPane.loader;
        progress.setVisibility(View.VISIBLE);
        stage.addView(webContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // v4.5: title bar bottom shadow drawn above the WebView, directly over the article.
        View topShadow = new View(this);
        topShadow.setBackgroundResource(R.drawable.title_bar_shadow);
        topShadow.setClickable(false);
        topShadow.setFocusable(false);
        RelativeLayout.LayoutParams lpShadow = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.title_bar_shadow_height));
        lpShadow.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topShadow, lpShadow);
        // v7.1af: 2px hairline over the shadow at the title bar bottom edge (same as home).
        View topDivider = new View(this);
        topDivider.setBackgroundResource(R.drawable.divider_bg);
        topDivider.setClickable(false);
        topDivider.setFocusable(false);
        RelativeLayout.LayoutParams lpDivider = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.bar_divider_height));
        lpDivider.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topDivider, lpDivider);

        // v5.6.32: overlays live above the panes; the staging pane is inserted at index 1
        buildNavHint();

        stateView = buildErrorView();
        stateView.setVisibility(View.GONE);
        stage.addView(stateView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // v4.4: AI summary card is a full-width bottom-peeking panel: it is pinned to the very
        // bottom edge of the screen (under the system navigation inset, no solid strip underneath),
        // only its top corners are rounded and its top shadow spreads softly over the article.
        // v7.1: the article now runs behind the collapsed panel — it shows through as blurred
        // frosted glass — and the page gets bottom padding so the last lines can scroll above it.
        if (RssPrefs.aiEnabled(this)) {
            // v7.2ac: inset the sheet from both screen edges (20dp each side, the same inset
            // the landscape sheet uses) so the glass reads as a floating card rather than a
            // full-bleed band. Bottom stays flush with the screen edge; only the top two
            // corners repeat the 14dp radius.
            final int panelInset = dp(20);
            // v7.2ag: ONE continuous 2D drop shadow wraps the floating card — top penumbra
            // plus a soft falloff down both side gutters, matching the landscape sheet's
            // LandSheetShadow (v7.2y). The silhouette is inset by the overhang (shadowPad)
            // so the blurred penumbra falls off naturally, and the card's rounded silhouette
            // is cut out so no grey builds up behind the translucent glass.
            // v7.2ai: the shadow View now spans the whole page with FIXED bounds and the
            // drawable places the cached silhouette from the card's live geometry
            // (setCardGeometry): resizing the card each animation frame no longer relayouts
            // the shadow View or re-blurs its bitmap, it only invalidates the shadow band —
            // the expand / collapse animation stays one layout pass per frame.
            final int shadowPad = dp(24);
            aiShadowPad = shadowPad;
            aiShadow = new View(this);
            float shadowR = dp(14);
            int shadowC = RssColors.isNight(this) ? 0x52000000 : 0x2c000000;
            aiShadowDrawable = new PanelShadow(
                    getResources().getDisplayMetrics().density, shadowR, panelInset, shadowPad, shadowC);
            aiShadow.setBackgroundDrawable(aiShadowDrawable);
            aiShadowDrawable.attachHost(aiShadow);
            aiShadow.setClickable(false);
            aiShadow.setFocusable(false);
            RelativeLayout.LayoutParams lpSh = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            root.addView(aiShadow, lpSh);
            RelativeLayout.LayoutParams lpCard = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpCard.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            lpCard.leftMargin = panelInset;
            lpCard.rightMargin = panelInset;
            final View card = buildAiCard();
            root.addView(card, lpCard);
            card.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    if (bottom - top <= 0) return;
                    // v7.2ai: just refresh the shadow geometry (fixed bounds, no relayout, no
                    // re-blur) — the per-frame resize touches one drawable + one dirty band.
                    syncAiShadow();
                    updateAiPad(false);
                    // v7.1j: at rest the page's live CSS frosted layer owns the backdrop (and its
                    // height follows the card); while the card animates it stays on the snapshot
                    // v7.1o: after a panel transition the native snapshot stays in front — the
                    // live layer is only armed underneath once the landing has settled, and it
                    // takes over when the page starts moving. No backdrop swap at rest.
                    if (aiAnim == null && aiContentAnim == null && pagerDir == 0 && pagerAnim == null && !promotePending) {
                        if (frostBg != null && frostBg.snapshotCovers()) {
                            if (!frostBg.isLive() && frostCssSupported && !pageLoading) frostArmSoon();
                        } else {
                            frostUseLive(false);
                        }
                    } else if (frostLive) {
                        frostUseSnapshot(false);
                    }
                }
            });
        }

        setContentView(root);
        RssSystemBars.apply(this, RssColors.pageBg(this));
        setupBottomEdge(root, titleRoot, statusBg);

        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        load(id);
    }

    /** Resolves a newly added drawable by name (R class only knows original resources), with a fallback. */
    private int iconRes(int fallback, String name) {
        try {
            int id = getResources().getIdentifier(name, "drawable", getPackageName());
            if (id != 0) return id;
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private void load(final long id) {
        showLoading();
        final int gen = ++loadGen;
        final Context appCtx = getApplicationContext();
        // v5.6.30: a new document starts at the top again; the bridge will refresh these
        pageScrollY = 0;
        pageMaxScroll = 0;
        pageScrollKnown = false;
        final String cat = scopeCategory;
        final String kw = scopeKeyword;
        final int filter = scopeFilter;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    RssItem it = null;
                    if (id > 0) it = RssStore.get(appCtx).getArticle(id);
                    if (it == null) {
                        it = new RssItem();
                        it.title = getIntent().getStringExtra(EXTRA_TITLE);
                        it.link = getIntent().getStringExtra(EXTRA_LINK);
                        it.content = getIntent().getStringExtra(EXTRA_CONTENT);
                        it.author = getIntent().getStringExtra(EXTRA_AUTHOR);
                        it.feedTitle = getIntent().getStringExtra(EXTRA_FEED);
                    }
                    if (it.id > 0 && !it.read) {
                        RssStore.get(appCtx).setRead(it.id, true);
                        it.read = true;
                    }
                    final RssItem article = it;
                    // v5.6.30: resolve the neighbours in the entered tab scope off the UI thread
                    // v5.6.41: capture the ordered id sequence of that scope once (the opened
                    // article stays in it via includeId even though it was just marked read) and
                    // walk it instead of re-querying "nearest unread" — the unread set shrinks
                    // on every hand-off, which made a fresh SQL lookup skip articles / bounce
                    // back when switching back and forth
                    RssItem navPrev = null;
                    RssItem navNext = null;
                    if (article.id > 0) {
                        try {
                            RssStore store = RssStore.get(appCtx);
                            if (scopeOrder == null) {
                                // v5.6.44: feed page scope first; falls back to the tab scope
                                if (scopeFeed > 0) {
                                    scopeOrder = store.getScopeArticleIdsForFeed(scopeFeed, cat, kw, filter, article.id);
                                }
                                if (scopeOrder == null) {
                                    scopeOrder = store.getScopeArticleIds(cat, kw, filter, article.id);
                                }
                            }
                            navPrev = resolveNeighbor(store, article, cat, kw, filter, true);
                            navNext = resolveNeighbor(store, article, cat, kw, filter, false);
                        } catch (Throwable ignored) {
                        }
                    }
                    final Rendered r = renderArticle(article,
                            article.content == null ? "" : article.content,
                            RssPrefs.articleFontClass(RssArticleActivity.this),
                            renderedSignature(), true, navPrev, navNext);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (gen != loadGen || isFinishing() || isDestroyed() || webView == null) return;
                            // v5.6.12: paint the stored content immediately instead of blocking the
                            // page on fetching the original web page; the full article upgrades behind it.
                            adoptRendered(r, false);
                            startFullContentFetch(article, gen);
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (gen == loadGen && !isFinishing() && !isDestroyed()) showError();
                        }
                    });
                }
            }
        }, "rss-article-load").start();
    }

    /**
     * v5.6.41: neighbour of {@code it} in the captured list sequence; falls back to the
     * scope SQL lookup when no sequence is available (e.g. opened from a widget).
     */
    private RssItem resolveNeighbor(RssStore store, RssItem it, String cat, String kw,
                                    int readFilter, boolean newer) {
        if (it == null || it.id <= 0) return null;
        // v5.6.41: when the scope sequence was captured (including the just-opened article),
        // walk it — even when it has only one entry, the article is alone in its scope
        if (scopeOrder != null) {
            return store.getNeighborInSequence(scopeOrder, it.id, newer ? -1 : 1);
        }
        return store.getAdjacentArticle(it.id, it.pubTime, cat, kw, readFilter, newer);
    }

    /** Stable key of an article (id when stored, otherwise its link) used to keep translation state. */
    private static String articleKey(RssItem it) {
        if (it == null) return "";
        if (it.id > 0) return "id:" + it.id;
        return "link:" + (it.link == null ? "" : it.link);
    }

    /**
     * v5.6.31: renders one article completely (layout plan, AI translation stamps, reader HTML
     * and its cached translation / summary state). Runs off the UI thread for both the active
     * page and the hidden staging pane, so a hand-off never has to build anything.
     */
    private Rendered renderArticle(RssItem it, String content, String font, String sig,
                                   boolean withNav, RssItem navPrev, RssItem navNext) {
        Rendered r = new Rendered();
        r.article = it;
        r.key = articleKey(it);
        r.sig = sig;
        r.fontClass = font;
        r.plan = RssLayout.parsePlan(it.feedLayoutPlan);
        if (r.plan == null) r.plan = RssLayout.defaultPlan();
        String rawHtml = content == null ? "" : content;
        try {
            rawHtml = RssLayout.apply(r.plan, rawHtml, it.title, it.feedTitle, it.link, it.author, it.image);
        } catch (Throwable ignored) {
        }
        // v5.4: stamp translatable blocks with data-tr="i" and collect their plain text
        // v5.6.7: the article title is translated first (index 0) alongside the body blocks
        RssTranslate.Prepared prep = RssTranslate.prepare(rawHtml, it.title);
        rawHtml = prep.html;
        r.rawHtml = rawHtml;
        r.titleIndex = prep.titleIndex;
        r.paras = new ArrayList<String>(prep.paragraphs);
        r.html = buildHtmlWith(it, rawHtml, font, prep.titleIndex, r.plan);
        r.plain = RssParser.plainText(rawHtml);
        // v5.5.5: cached translations / AI summary persisted with the article row.
        // Only reused while the AI settings signature still matches.
        r.trSig = RssTranslate.cacheSig(
                RssPrefs.aiTrUrl(RssArticleActivity.this),
                RssPrefs.aiTrModel(RssArticleActivity.this),
                RssPrefs.aiTrPrompt(RssArticleActivity.this))
                + "|" + RssTranslate.paragraphsSig(r.paras);
        r.aiSig = RssTranslate.cacheSig(
                RssPrefs.aiUrl(RssArticleActivity.this),
                RssPrefs.aiModel(RssArticleActivity.this),
                RssPrefs.aiPrompt(RssArticleActivity.this));
        r.cachedTr = (it.id > 0 && r.trSig.equals(it.trSig))
                ? RssTranslate.decodeMap(it.trCache)
                : new HashMap<Integer, String>();
        r.cachedAi = (it.id > 0 && r.aiSig.equals(it.aiSig) && it.aiSummary != null)
                ? it.aiSummary.trim() : "";
        r.prev = navPrev;
        r.next = navNext;
        r.hasNav = withNav;
        return r;
    }

    /**
     * Adopts a rendered article as the active page. With {@code promote == true} the document
     * is already loaded and painted in the (formerly staging) active WebView, so nothing is
     * reloaded — only state and per-article caches are switched over.
     */
    private void adoptRendered(Rendered r, boolean promote) {
        item = r.article;
        plan = r.plan;
        loaded = true;
        fontClass = r.fontClass;
        aiPlain = r.plain;
        loadedArticleKey = r.key;
        renderedSig = r.sig;
        lastRawHtml = r.rawHtml;
        lastBodyClass = r.fontClass;
        trTitleIndex = r.titleIndex;
        trCacheSig = r.trSig;
        aiCacheSig = r.aiSig;
        if (r.hasNav) {
            prevItem = r.prev;
            nextItem = r.next;
            neighborsForId = r.article.id;
        }
        // v5.4: translation state is per article; reset when a different article is shown
        cancelTranslate();
        trMap.clear();
        trParas.clear();
        trParas.addAll(r.paras);
        // v5.5.4: translation mode decides the initial state. "翻译常开" starts translating
        // every article on open (when a key is configured); "手动启用" keeps the old behaviour
        // and starts untranslated until the reader taps the title-bar button.
        // v5.6.42: in manual mode the choice made on this article is remembered for the session,
        // so returning to the list and opening the same article again keeps its translation on
        // (or off) instead of dropping back to plain text / losing an early button tap.
        boolean trConfigured = RssAi.isTranslateConfigured(this);
        // v5.5.4/v5.6.46: the mode decides the default — "翻译常开" starts translating every
        // article (unless it is already in the system language), "手动启用" starts untranslated.
        // v7.2ad: a session choice made in either orientation wins over that default, so
        // rotating between the portrait page and the landscape reader keeps translation as the
        // reader left it instead of flipping back to the mode default.
        boolean trDefault = RssPrefs.aiTrAlwaysOn(this) && !trSkipSameLanguage(r);
        Boolean remembered = trConfigured ? TR_MANUAL_ON.get(r.key) : null;
        trOn = trConfigured && (remembered != null ? remembered.booleanValue() : trDefault);
        if (trConfigured) rememberSessionTranslate(r.article, trOn);
        // v5.6.42: a toggle tapped while the page was still loading wins over the initial state
        if (trPending != 0) {
            boolean want = trPending > 0;
            trPending = 0;
            if (want && trConfigured) {
                trOn = true;
                if (!RssPrefs.aiTrAlwaysOn(this)) TR_MANUAL_ON.put(r.key, Boolean.TRUE);
            } else if (!want) {
                trOn = false;
                if (!RssPrefs.aiTrAlwaysOn(this)) TR_MANUAL_ON.put(r.key, Boolean.FALSE);
            }
        }
        trBusy = false;
        trArticleKey = r.key;
        if (!r.cachedTr.isEmpty()) {
            for (Map.Entry<Integer, String> e : r.cachedTr.entrySet()) {
                if (e.getKey() != null && e.getKey() >= 0 && e.getKey() < trParas.size()) {
                    trMap.put(e.getKey(), e.getValue());
                }
            }
        }
        // v5.6.30: a switched article starts from its own AI card state
        resetAiForArticle(r.cachedAi);
        updateAiPad(true);
        if (!promote && !frostCssSupported) scheduleFrostRefresh(120L);
        refreshAiCard();
        refreshTranslateButton();
        pageScrollY = 0;
        pageMaxScroll = 0;
        pageScrollKnown = false;
        if (!promote) {
            loadPageInto(webView, r.article, r.html, -1);
            // v5.6.43: onPageFinished calls restoreTranslations() once the document is ready
            if (trOn) restoreTranslations();
            return;
        }
        // v5.6.31: promoted page is already on screen — re-sync scroll and restore translations
        evalJs("if(window.__rssReportScroll)window.__rssReportScroll();");
        if (trOn) {
            restoreTranslations();
        }
    }

    /** v5.6.31: re-renders the current article in place after a typography / theme change. */
    private void applyReload(Rendered r) {
        lastRawHtml = r.rawHtml;
        lastBodyClass = r.fontClass;
        trTitleIndex = r.titleIndex;
        trCacheSig = r.trSig;
        aiCacheSig = r.aiSig;
        plan = r.plan;
        fontClass = r.fontClass;
        aiPlain = r.plain;
        renderedSig = r.sig;
        pageScrollY = 0;
        pageMaxScroll = 0;
        pageScrollKnown = false;
        loadPageInto(webView, item, r.html, -1);
        // v5.6.43: cached translations are restored in onPageFinished (restoreTranslations)
        if (trOn) restoreTranslations();
        // v5.6.31: the staged neighbour was built with the old typography — restage after idle
        invalidateStaging();
        schedulePreviewRefresh(320L);
    }

    /** v5.6.12: upgrades the page in place once the original article's full text arrives. */
    private void applyInPlaceUpgrade(Rendered r) {
        boolean sameArticle = trParas.size() == r.paras.size() && trParas.equals(r.paras);
        plan = r.plan;
        fontClass = r.fontClass;
        aiPlain = r.plain;
        renderedSig = r.sig;
        lastRawHtml = r.rawHtml;
        lastBodyClass = r.fontClass;
        trTitleIndex = r.titleIndex;
        trCacheSig = r.trSig;
        aiCacheSig = r.aiSig;
        pageScrollY = 0;
        pageMaxScroll = 0;
        pageScrollKnown = false;
        if (!sameArticle) {
            // v5.6.12: an in-place upgrade changed the text; drop the old translation
            // request so stale paragraphs cannot be injected into the new document.
            if (trBusy || trReq != null) cancelTranslate();
            trParas.clear();
            trParas.addAll(r.paras);
            trMap.clear();
            if (!r.cachedTr.isEmpty()) {
                for (Map.Entry<Integer, String> e : r.cachedTr.entrySet()) {
                    if (e.getKey() != null && e.getKey() >= 0 && e.getKey() < r.paras.size()) {
                        trMap.put(e.getKey(), e.getValue());
                    }
                }
            }
        }
        if (r.cachedAi.length() > 0 && !"done".equals(aiState)) {
            aiSummary = r.cachedAi;
            aiState = "done";
            aiError = "";
            aiRequested = false;
        }
        refreshAiCard();
        refreshTranslateButton();
        loadPageInto(webView, item, r.html, -1);
        // v5.6.43: onPageFinished restores every cached translation and requests the missing ones
        if (trOn) restoreTranslations();
        schedulePreviewRefresh(300L);
    }

    /** v5.6.12: fetches the original article in the background and upgrades the page in place. */
    private void startFullContentFetch(final RssItem article, final int gen) {
        if (article == null || !RssService.needsFullContent(article)) return;
        final Context appCtx = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String full;
                try {
                    full = RssService.fetchFullContent(appCtx, article);
                } catch (Throwable t) {
                    return;
                }
                if (full == null || full.length() == 0) return;
                if (gen != loadGen || isFinishing() || isDestroyed()) return;
                final Rendered r;
                try {
                    r = renderArticle(article, full,
                            RssPrefs.articleFontClass(RssArticleActivity.this),
                            renderedSignature(), false, null, null);
                } catch (Throwable t) {
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != loadGen || isFinishing() || isDestroyed() || webView == null) return;
                        if (item == null || item.id != article.id) return;
                        applyInPlaceUpgrade(r);
                    }
                });
            }
        }, "rss-full-content").start();
    }

    /** v5.6.31: shared WebView setup for both the active and the staging pane. */
    @SuppressLint("SetJavaScriptEnabled")
    private void configurePageWebView(final WebView wv) {
        wv.setBackgroundColor(RssColors.pageBg(this));
        // v5.6.30: no glow / stretch — the page itself rolls once the edge is reached
        wv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        wv.addJavascriptInterface(new ScrollBridge(wv), "RssScrollBridge");
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(false);
        ws.setLoadsImagesAutomatically(true);
        ws.setBlockNetworkImage(false);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(100);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        // v7.2ax: inline video / iframe players expand in place and start after the card tap
        try {
            ws.setMediaPlaybackRequiresUserGesture(false);
        } catch (Throwable ignored) {
        }
        // v4.7: feed bodies mix http images into an https-ish page; the WebView must not block them.
        try {
            if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        } catch (Throwable ignored) {
        }
        wv.setWebChromeClient(new WebChromeClient());
    }

    /** v5.6.31: builds one page pane (WebView + full-page loading overlay). */
    private PagePane createPagePane() {
        PagePane pane = new PagePane();
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(RssColors.pageBg(this));
        WebView wv = new WebView(this);
        configurePageWebView(wv);
        FrameLayout loader = new FrameLayout(this);
        loader.setBackgroundColor(RssColors.loadingBg(this));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
        try {
            pb.setIndeterminateDrawable(getResources().getDrawable(R.drawable.ic_loading_large));
        } catch (Throwable ignored) {
        }
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(48), dp(48));
        plp.gravity = Gravity.CENTER;
        loader.addView(pb, plp);
        loader.setClickable(false);
        box.addView(wv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(loader, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pane.box = box;
        pane.web = wv;
        pane.loader = loader;
        return pane;
    }

    /**
     * v5.6.31: loads a rendered page into {@code wv}, binding its image requests to
     * {@code article}'s own Referer and routing paint callbacks by the WebView's current role
     * (active or staging), so a promoted page keeps working without being reloaded.
     */
    private void loadPageInto(final WebView wv, final RssItem article, final String html,
                              final int stageGen) {
        if (wv == null) return;
        // v5.6.42: remember which main-page load this is; onPageFinished callbacks of a superseded
        // load (reload / upgrade / neighbour promotion) must not restore translations.
        final int myPageGen = (wv == webView) ? ++pageGen : 0;
        if (wv == webView) {
            pageLoading = true;
            // v7.1j: keep the native snapshot behind the panel while the new document loads
            // (the incoming page's CSS frosted layer is hidden until it has painted)
            frostUseSnapshot(true);
        }
        wv.setWebViewClient(new WebViewClient() {
            // v4.7: images are fetched here so they carry a Referer of the article's site and
            // a browser-like User-Agent. Several CDNs (e.g. cdnfile.sspai.com) reject image
            // requests without the right Referer (403), which is why feed images failed to load.
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    if (request != null && request.getUrl() != null) {
                        return interceptFor(article, request.getUrl().toString(), request.getRequestHeaders());
                    }
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                try {
                    return interceptFor(article, url, null);
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, url);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                if (wv == webView) {
                    // v5.6.12: reveal the article as soon as the main document is painted; slow
                    // images keep loading underneath instead of holding the spinner over the text.
                    if (progress != null) progress.setVisibility(View.GONE);
                    onMainPagePainted();
                } else if (wv == incomingWeb) {
                    onStagingPainted(stageGen);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (wv == webView) {
                    // v5.6.42: a callback of a superseded load (newer load already started) is stale;
                    // myPageGen == 0 is a staging pane promoted to the active role (already ready)
                    if (myPageGen != 0 && myPageGen != pageGen) return;
                    if (myPageGen != 0) pageLoading = false;
                    pageShown = true;
                    if (progress != null) progress.setVisibility(View.GONE);
                    // v7.2at: restore the reading position carried from the landscape reader
                    applyStartProgress();
                    onMainPagePainted();
                    // v5.4: cached translations must be injected only after the page has loaded;
                    // otherwise the script runs against the old/blank document and is lost.
                    // v5.6.43: restore ALL cached paragraphs (not only when the cache is full) and
                    // then request the missing ones — a partial cache used to drop its blocks.
                    if (trOn && webView != null) restoreTranslations();
                } else if (wv == incomingWeb) {
                    onStagingPainted(stageGen);
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return false;
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    RssDialogs.openBrowser(RssArticleActivity.this, url);
                    return true;
                }
                return false;
            }
        });
        wv.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "utf-8", null);
        wv.clearHistory();
    }

    private View buildErrorView() {
        RelativeLayout box = new RelativeLayout(this);
        box.setBackgroundColor(RssColors.pageBg(this));
        TextView t1 = new TextView(this);
        t1.setText(R.string.empty_alert);
        t1.setTextSize(19f);
        t1.getPaint().setFakeBoldText(true);
        t1.setTextColor(RssColors.statePrimary(this));
        t1.setId(0x7e500111);
        RelativeLayout.LayoutParams lp1 = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.addRule(RelativeLayout.CENTER_HORIZONTAL);
        lp1.addRule(RelativeLayout.CENTER_VERTICAL);
        box.addView(t1, lp1);

        TextView t2 = new TextView(this);
        t2.setText(R.string.retry_connection);
        t2.setTextSize(15f);
        t2.getPaint().setFakeBoldText(true);
        t2.setTextColor(RssColors.stateSecondary(this));
        t2.setId(0x7e500112);
        RelativeLayout.LayoutParams lp2 = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.addRule(RelativeLayout.CENTER_HORIZONTAL);
        lp2.addRule(RelativeLayout.BELOW, 0x7e500111);
        lp2.topMargin = dp(4);
        box.addView(t2, lp2);

        TextView btn = new TextView(this);
        btn.setText(R.string.refresh);
        btn.setTextSize(15f);
        btn.setTextColor(RssColors.onAccent(this));
        btn.setGravity(android.view.Gravity.CENTER);
        btn.setBackgroundDrawable(buildButtonBg());
        btn.setPadding(dp(16), dp(10), dp(16), dp(10));
        RelativeLayout.LayoutParams lp3 = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp3.addRule(RelativeLayout.CENTER_HORIZONTAL);
        lp3.addRule(RelativeLayout.BELOW, 0x7e500112);
        lp3.topMargin = dp(32);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load(item == null ? 0 : item.id);
            }
        });
        box.addView(btn, lp3);
        return box;
    }

    private android.graphics.drawable.Drawable buildButtonBg() {
        // v5.6.19: shared 8dp control radius + pressed state (was a flat 4dp shape).
        android.graphics.drawable.GradientDrawable normal = new android.graphics.drawable.GradientDrawable();
        normal.setColor(RssColors.accent(this));
        normal.setCornerRadius(dp(8));
        android.graphics.drawable.GradientDrawable pressed = new android.graphics.drawable.GradientDrawable();
        pressed.setColor(RssColors.accentPressed(this));
        pressed.setCornerRadius(dp(8));
        android.graphics.drawable.StateListDrawable sd = new android.graphics.drawable.StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{android.R.attr.state_focused}, pressed);
        sd.addState(new int[]{}, normal);
        return sd;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showLoading() {
        if (progress != null) progress.setVisibility(View.VISIBLE);
        if (stateView != null) stateView.setVisibility(View.GONE);
    }

    private void showError() {
        if (progress != null) progress.setVisibility(View.GONE);
        if (stateView != null) stateView.setVisibility(View.VISIBLE);
        if (rotFadePending) {
            rotFadePending = false;
            if (webView != null) webView.setAlpha(1f);
        }
    }

    private String buildHtml(RssItem it, String content, String bodyClass, int titleTrIndex) {
        return buildHtmlWith(it, content, bodyClass, titleTrIndex, plan);
    }

    /** v5.6.30: same page template for the current article and for the neighbour preview. */
    private String buildHtmlWith(RssItem it, String content, String bodyClass, int titleTrIndex,
                                 RssLayout.Plan pagePlan) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<html><head><title></title><meta charset='utf-8'>");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">");
        sb.append("<meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge,chrome=1\">");
        sb.append("<link rel=\"stylesheet\" type=\"text/css\" href=\"file:///android_asset/css/app.css\">");
        // v4.6: the rule-plan (typography hierarchy + block styles) always wins over app.css
        // v6.0: reading preferences (font family / weight) and Latin paragraph rhythm are applied here
        try {
            float fs = RssPrefs.listFontScale(bodyClass);
            boolean latin = RssLayout.isLatinDominant(content);
            // v5.4: bundled Source Han font faces (@font-face) so 思源黑体/思源宋体 really render
            String faceCss = RssPrefs.articleFontFaceCss(this);
            if (faceCss.length() > 0) {
                sb.append("<style id=\"rss-fonts\">").append(faceCss).append("</style>");
            }
            sb.append("<style id=\"rss-plan\">")
                    .append(RssLayout.css(pagePlan, RssColors.isNight(this), fs,
                            RssPrefs.articleFontFamilyCss(this),
                            RssPrefs.fontWeightCss(RssPrefs.articleFontWeight(this)),
                            latin))
                    .append("</style>");
        } catch (Throwable ignored) {
        }
        // v4.1: keep every feed image proportional regardless of stale width/height attributes
        sb.append("<style id=\"rss-img\">.rss-wrapper .content img{height:auto !important;max-width:100% !important;}</style>");
        if (RssPrefs.aiEnabled(this)) {
            // v7.1j: live frosted backdrop — the page itself blurs the article behind the AI
            // panel on the GPU (backdrop-filter), so the glass tracks the scroll 1:1 at 60 fps
            // with zero work on the UI thread. Its height / visibility are driven from the app.
            // v7.1k: the blur layer is 24px taller than the panel and clipped back to the panel
            // rect (clip-path inset) — the extra 24px above the top edge lets the blur sample the
            // article that sits just above the panel, so content crossing the edge (a text line,
            // an image) bleeds softly into the glass instead of ending in a hard band.
            sb.append("<style id=\"rss-frost-css\">");
            sb.append("#rss-frost{position:fixed;left:20px;right:20px;bottom:0;height:0;display:none;");
            sb.append("pointer-events:none;z-index:2147483000;");
            sb.append("-webkit-backdrop-filter:blur(10px);backdrop-filter:blur(10px);");
            sb.append("clip-path:inset(24px 0 0 0 round 14px 14px 0 0);}");
            sb.append("</style>");
        }
        if (TextUtils.isEmpty(it.link)) {
            // v5.6.36: no footer -> keep the same bottom breathing room as the footer's
            // padding, so a page always ends in blank space at the hand-off seam
            sb.append("<style id=\"rss-tail\">.rss-wrapper{padding-bottom:36px !important;}</style>");
        }
        if (RssPrefs.aiEnabled(this)) {
            // v7.1: room for the collapsed frosted AI panel overlaying the bottom of the page;
            // updateAiPad() later refines the exact value once the navigation inset is known.
            // v7.2ah: the compact 48dp bar needs less placeholder room up front.
            sb.append("<style id=\"rss-ai-pad\">.rss-wrapper{padding-bottom:84px !important;}</style>");
        }
        if (RssColors.isNight(this)) {
            sb.append("<style id=\"rss-dark\">");
            sb.append("html,body{background:#1b1b1b !important;color:#c8c8c8 !important;}");
            sb.append(".rss-wrapper{background:#1b1b1b !important;}");
            sb.append(".rss-wrapper .content h1{color:#f2f2f2 !important;}");
            sb.append(".rss-wrapper .content h2,.rss-wrapper .content h3,.rss-wrapper .content h4,.rss-wrapper .content h5,.rss-wrapper .content h6{color:#ededed !important;}");
            sb.append(".rss-wrapper .content p,.rss-wrapper .content div,.rss-wrapper .content li,.rss-wrapper .content ul,.rss-wrapper .content ol{color:#b8b8b8 !important;}");
            sb.append(".rss-wrapper .content strong,.rss-wrapper .content b{color:#e6e6e6 !important;}");
            sb.append(".rss-wrapper .content a{color:#7fa3f0 !important;}");
            sb.append(".rss-wrapper .content blockquote{color:#a0a0a0 !important;border-left-color:#4a4a4a !important;background:transparent !important;}");
            sb.append(".rss-wrapper .content blockquote p{color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .content pre,.rss-wrapper .content code,.rss-wrapper .content kbd,.rss-wrapper .content samp{background:#242424 !important;color:#d0d0d0 !important;}");
            sb.append(".rss-wrapper .content pre code{background:transparent !important;}");
            sb.append(".rss-wrapper .content hr{background:#333333 !important;}");
            sb.append(".rss-wrapper .content th,.rss-wrapper .content td{border-color:#333333 !important;color:#b8b8b8 !important;}");
            sb.append(".rss-wrapper .content th{border-bottom-color:#4a4a4a !important;background:transparent !important;color:#ededed !important;}");
            sb.append(".rss-wrapper .content figcaption,.rss-wrapper .content .rss-cap{color:#9a9a9a !important;}");
            sb.append(".rss-wrapper .content h2,.rss-wrapper .content h3,.rss-wrapper .content h4,.rss-wrapper .content h5,.rss-wrapper .content h6{border-left-color:#7fa3f0 !important;}");
            sb.append(".rss-wrapper .content p.rss-subhead{color:#ededed !important;}");
            sb.append(".rss-wrapper .content .rss-tr{color:#c2c2c2 !important;background:#22262e !important;border-left-color:#4b6cb0 !important;}");
            sb.append(".rss-wrapper .content .rss-tr p{color:#c2c2c2 !important;}");
            sb.append(".rss-wrapper .content .rss-tr.rss-tr-pending{color:#9a9a9a !important;}");
            sb.append(".rss-wrapper .content .rss-tr.rss-tr-error{color:#b98f89 !important;}");
            sb.append(".rss-wrapper .footer{border-top-color:#333 !important;color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .footer h6{color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .footer a{color:#7fa3f0 !important;}");
            sb.append("img{opacity:.92;}");
            sb.append("</style>");
        }
        sb.append("</head><body class=\"").append(bodyClass == null ? "" : bodyClass).append(" night-rss\">");
        sb.append("<div class=\"rss-wrapper\"><div class=\"content\">");
        String title = it.title == null ? "" : it.title;
        // v4.7: minimal header — centered title, then the centered author only (the feed name
        // and publish time are dropped; the author is cleaned from "email (Name)" style values).
        // v5.6.7: the title carries data-tr="0" when the translator included it
        sb.append("<h1 class=\"rss-title\" align=\"center\"");
        if (titleTrIndex >= 0) sb.append(" data-tr=\"").append(titleTrIndex).append("\"");
        sb.append(">").append(escape(title)).append("</h1>");
        String author = cleanAuthor(it.author);
        if (author.length() > 0) {
            sb.append("<p class=\"rss-author\" align=\"center\">").append(escape(author)).append("</p>");
        }
        sb.append(RssLayout.lazyImages(content));
        sb.append("</div>");
        if (!TextUtils.isEmpty(it.link)) {
            sb.append("<div class=\"footer\"><h6>").append(escape(it.feedTitle == null ? "RSS" : it.feedTitle))
                    .append("</h6><a href=\"").append(escapeAttr(it.link)).append("\">查看原文</a></div>");
        }
        // v5.6.30: report scroll position / range to the native edge hand-off
        sb.append("<script>(function(){");
        sb.append("function rep(){try{");
        sb.append("var y=window.pageYOffset||document.documentElement.scrollTop||(document.body?document.body.scrollTop:0)||0;");
        sb.append("var d=document.documentElement,b=document.body;");
        sb.append("var sh=Math.max(d?d.scrollHeight:0,b?b.scrollHeight:0);");
        sb.append("var vh=window.innerHeight||(d?d.clientHeight:0)||0;");
        sb.append("var mx=sh-vh;if(mx<0)mx=0;");
        sb.append("if(window.RssScrollBridge)window.RssScrollBridge.update(Math.round(y),Math.round(mx));");
        sb.append("}catch(e){}}");
        sb.append("window.__rssReportScroll=rep;");
        sb.append("window.addEventListener('scroll',rep,{passive:true});");
        sb.append("window.addEventListener('resize',rep,false);");
        sb.append("window.addEventListener('load',rep,false);");
        sb.append("document.addEventListener('DOMContentLoaded',rep,false);");
        sb.append("document.addEventListener('load',rep,true);");
        sb.append("if(window.ResizeObserver){try{new ResizeObserver(rep).observe(document.body);}catch(e){}}");
        // v7.1q: smooth reveal / collapse of AI translation blocks (height + cross-fade)
        sb.append(trRuntimeJs());
        // v5.6.47: tapping a failed translation block asks the app to retry the failed paragraphs.
        // Delegated on document so blocks injected later need no per-element handler.
        sb.append("document.addEventListener('click',function(e){try{");
        sb.append("var el=e.target;");
        sb.append("while(el&&el!==document){");
        sb.append("if(typeof el.className==='string'&&(' '+el.className+' ').indexOf(' rss-tr-error ')>=0){");
        sb.append("var i=parseInt(el.getAttribute('data-tr-for'),10);");
        sb.append("if(!isNaN(i)&&window.RssScrollBridge&&window.RssScrollBridge.retryTranslate){window.RssScrollBridge.retryTranslate(i);}");
        sb.append("e.preventDefault();e.stopPropagation();return;}");
        sb.append("el=el.parentNode;}}catch(err){}},false);");
        // v7.1j: live frosted backdrop layer + capability report (CSS backdrop-filter)
        // v7.1n: once the layer has actually been painted (two frames later) the page reports
        // frostReady, so the native snapshot is only dropped after the live blur is on screen.
        sb.append("window.__rssFrost=function(h,on,off){try{var d=document.getElementById('rss-frost');if(!d)return;");
        sb.append("var b=window.RssScrollBridge;");
        sb.append("if(on&&h>0){var hh=h+24;var o=(off||0);var same=d.style.display==='block'&&d.__h===hh;d.__h=hh;d.style.height=hh+'px';d.style.bottom=o+'px';d.style.display='block';");
        sb.append("if(same&&d.__rdy)return;d.__rdy=false;var g=(window.__rssFrostGen||0)+1;window.__rssFrostGen=g;");
        sb.append("var go=function(){if(window.__rssFrostGen!==g)return;d.__rdy=true;if(b&&b.frostReady){try{b.frostReady();}catch(e){}}};");
        sb.append("if(window.requestAnimationFrame){requestAnimationFrame(function(){requestAnimationFrame(function(){setTimeout(go,0);});});}else{setTimeout(go,60);}");
        sb.append("}else{d.style.display='none';d.__rdy=false;window.__rssFrostGen=(window.__rssFrostGen||0)+1;}");
        sb.append("}catch(e){}};");
        sb.append("try{if(window.RssScrollBridge&&window.RssScrollBridge.frostSupport){var ok=false;");
        sb.append("try{ok=!!(window.CSS&&CSS.supports&&(CSS.supports('backdrop-filter','blur(2px)')||CSS.supports('-webkit-backdrop-filter','blur(2px)')));}catch(e){}");
        sb.append("window.RssScrollBridge.frostSupport(ok);}}catch(e){}");
        sb.append("rep();})();</script>");
        sb.append("</div>");
        sb.append("<div id=\"rss-frost\"></div>");
        // v7.2aw: delegated tap handler for in-article video cards
        sb.append("<script>").append(RssVideo.clickJs()).append("</script>");
        sb.append("</body></html>");
        return sb.toString();
    }

    // ---- v5.4: AI translation (paragraph-by-paragraph) ----

    /** Refreshes the title-bar translation icon: normal when off, tinted when enabled. */
    private void refreshTranslateButton() {
        if (translateBtn == null) return;
        int id = iconRes(R.drawable.standard_icon_share_selector,
                trOn ? "rss_ic_translate_on_selector" : "rss_ic_translate_selector");
        try {
            translateBtn.setImageResource(id);
        } catch (Throwable ignored) {
        }
        translateBtn.setSelected(trOn);
        translateBtn.setContentDescription(trOn ? "关闭 AI 翻译" : "开启 AI 翻译");
    }

    /** Title-bar button: toggles AI translation for the current article. */
    private void toggleTranslate() {
        if (trOn) {
            trOn = false;
            cancelTranslate();
            trBusy = false;
            rememberTrChoice(false);
            refreshTranslateButton();
            if (!loaded || item == null) {
                // v5.6.42: switched off before the article finished loading
                trPending = -1;
            } else if (webView != null) {
                // v7.1q: let the injected blocks fold away in place instead of reloading the
                // page — no flash, no scroll reset, and the cache in trMap stays untouched
                clearTranslations();
            }
            Toast.makeText(this, "已关闭 AI 翻译", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!RssAi.isTranslateConfigured(this)) {
            Toast.makeText(this, "请先在设置中配置 AI 翻译", Toast.LENGTH_SHORT).show();
            return;
        }
        trOn = true;
        rememberTrChoice(true);
        refreshTranslateButton();
        if (!loaded || item == null) {
            // v5.6.42: tapped before the article finished loading — adoptRendered applies it,
            // so the tap is never lost when the load thread completes a moment later.
            trPending = 1;
            return;
        }
        // make sure the rendered HTML carries the data-tr stamps before translating
        if (trParas.isEmpty() || !translationStampsReady()) {
            reload();
            return;
        }
        // v7.1q: cached and missing paragraphs are restored straight into the page (cached
        // blocks fade in, missing ones start translating) — even a full cache no longer needs
        // a full reload. restoreTranslations() is a no-op while the page is still loading;
        // onPageFinished calls it again once the document is ready.
        // v5.6.43: re-inject already translated blocks too, then request only the missing ones
        restoreTranslations();
    }

    /**
     * v5.6.46: true when always-on translation should skip this article because it is already
     * written in the system language and the "翻译系统相同语言内容" sub-option is off.
     */
    private boolean trSkipSameLanguage(Rendered r) {
        if (r == null) return false;
        return trSkipSameLanguageText(r.article != null ? r.article.title : null, r.paras);
    }

    private boolean trSkipSameLanguageText(String title, java.util.List<String> paras) {
        if (RssPrefs.aiTrSameLang(this)) return false;
        StringBuilder sb = new StringBuilder();
        if (title != null) sb.append(title).append('\n');
        if (paras != null) {
            for (int i = 0; i < paras.size() && sb.length() < RssLang.SAMPLE; i++) {
                String p = paras.get(i);
                if (p != null && p.length() > 0) sb.append(p).append('\n');
            }
        }
        return RssLang.sameAsSystem(sb.toString());
    }

    /**
     * v7.2ad: remembers the user's translation choice for this article across orientations.
     * Recorded in both modes (always-on included) so an explicit off/on survives a rotation.
     */
    private void rememberTrChoice(boolean on) {
        String key = trArticleKey;
        if ((key == null || key.length() == 0) && item != null) key = articleKey(item);
        if (key == null || key.length() == 0) return;
        TR_MANUAL_ON.put(key, Boolean.valueOf(on));
    }

    /**
     * v7.2ad: session translation toggle of an article, shared by the portrait article page
     * and the landscape host so switching orientations never flips translation on/off.
     */
    static Boolean sessionTranslateChoice(RssItem it) {
        String key = articleKey(it);
        if (key.length() == 0) return null;
        synchronized (TR_MANUAL_ON) {
            return TR_MANUAL_ON.get(key);
        }
    }

    /** v7.2ad: records the current translation toggle (from either orientation) for this session. */
    static void rememberSessionTranslate(RssItem it, boolean on) {
        String key = articleKey(it);
        if (key.length() == 0) return;
        synchronized (TR_MANUAL_ON) {
            TR_MANUAL_ON.put(key, Boolean.valueOf(on));
        }
    }

    /** v5.6.7: true when the rendered page carries usable data-tr targets (body or title). */
    private boolean translationStampsReady() {
        return (lastRawHtml != null && lastRawHtml.contains(RssTranslate.ATTR)) || trTitleIndex >= 0;
    }

    /**
     * v5.6.43: brings the on-screen document in line with trMap — injects every cached
     * translation block (even when only part of the article is translated yet) and then
     * requests whatever is still missing. A partial cache used to be treated as "not cached"
     * and its already translated paragraphs were left out of the page on re-entry.
     * Guarded by pageLoading so a call right after loadPageInto() is a no-op; the page's
     * onPageFinished calls it again once the document is ready.
     */
    private void restoreTranslations() {
        if (!trOn || trParas.isEmpty() || pageLoading) return;
        for (Map.Entry<Integer, String> e : trMap.entrySet()) {
            if (e.getKey() != null && e.getValue() != null && e.getValue().trim().length() > 0) {
                injectTranslation(e.getKey(), e.getValue());
            }
        }
        boolean missing = false;
        for (int i = 0; i < trParas.size(); i++) {
            String v = trMap.get(i);
            if (v == null || v.trim().length() == 0) {
                missing = true;
                break;
            }
        }
        if (missing) {
            startTranslate();
        }
    }

    /** Starts translating the paragraphs of the current article (progressive output). */
    private void startTranslate() {
        if (trBusy || trReq != null) return;
        if (trParas.isEmpty()) {
            Toast.makeText(this, "没有可翻译的段落", Toast.LENGTH_SHORT).show();
            return;
        }
        // v5.6.42: never inject placeholders / translations before the document is ready — the
        // script would run against the previous (or blank) page and the result would be lost.
        // onPageFinished calls startTranslate() again once the load completes.
        if (pageLoading) return;
        trBusy = true;
        final List<String> pending = new ArrayList<String>();
        final List<Integer> pendingIdx = new ArrayList<Integer>();
        for (int i = 0; i < trParas.size(); i++) {
            if (trMap.get(i) == null || trMap.get(i).trim().length() == 0) {
                pending.add(trParas.get(i));
                pendingIdx.add(i);
            }
        }
        if (pending.isEmpty()) {
            trBusy = false;
            return;
        }
        // v7.1q: only the paragraph currently being translated carries the placeholder — it
        // advances to the next pending paragraph as each translation arrives, so the page
        // never fills up with a wall of "正在翻译…" blocks or jumps all at once.
        injectTranslation(pendingIdx.get(0), null);
        final int gen = ++trGen;
        trReq = RssAi.translateAll(this, pending, new RssAi.TranslateCallback() {
            @Override
            public void onParagraph(int index, String translation) {
                if (gen != trGen || isFinishing() || isDestroyed() || !trOn) return;
                if (index < 0 || index >= pendingIdx.size()) return;
                int paraIdx = pendingIdx.get(index);
                trMap.put(paraIdx, translation);
                injectTranslation(paraIdx, translation);
                // v7.1q: hand the placeholder over to the next paragraph in line (the swap and
                // the new placeholder animate together, so the following text glides instead
                // of jumping twice)
                if (index + 1 < pendingIdx.size()) injectTranslation(pendingIdx.get(index + 1), null);
                persistTranslations();
            }

            @Override
            public void onDone(String error, boolean cancelled) {
                if (gen != trGen) return;
                if (isFinishing() || isDestroyed()) return;
                trReq = null;
                trBusy = false;
                if (cancelled || !trOn) return;
                if (error != null && !error.isEmpty()) {
                    Toast.makeText(RssArticleActivity.this, "AI 翻译失败：" + error, Toast.LENGTH_SHORT).show();
                    for (int idx : pendingIdx) {
                        if (trMap.get(idx) == null || trMap.get(idx).trim().length() == 0) {
                            markTranslationError(idx);
                        }
                    }
                    // keep whatever paragraphs did succeed before the failure
                    persistTranslations();
                }
            }
        });
    }

    /** v5.5.5: writes the current paragraph translations to the article row (background). */
    private void persistTranslations() {
        final RssItem it = item;
        if (it == null || it.id <= 0) return;
        final String sig = trCacheSig;
        if (sig == null || sig.length() == 0) return;
        final String json = RssTranslate.encodeMap(trMap);
        if (json.length() == 0) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    RssStore.get(RssArticleActivity.this.getApplicationContext()).saveTranslations(it.id, sig, json);
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    /** v5.5.5: writes the generated AI summary to the article row (background). */
    private void persistAiSummary(String summary) {
        final RssItem it = item;
        if (it == null || it.id <= 0 || summary == null || summary.length() == 0) return;
        final String sig = aiCacheSig;
        if (sig == null || sig.length() == 0) return;
        final String text = summary;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    RssStore.get(RssArticleActivity.this.getApplicationContext()).saveAiSummary(it.id, sig, text);
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private void cancelTranslate() {
        trGen++;
        RssAi.Request r = trReq;
        trReq = null;
        if (r != null) r.cancel();
        trBusy = false;
    }

    /** Inserts (or updates) the translation block below the source block with data-tr="idx". */
    private void injectTranslation(int idx, String translation) {
        injectTranslation(idx, translation, false);
    }

    /** Inserts (or updates) the translation block below the source block with data-tr="idx". */
    private void injectTranslation(int idx, String translation, boolean error) {
        if (webView == null) return;
        // v5.6.42: the page is being replaced; a script sent now would land in the old document
        if (pageLoading) return;
        String js = buildInjectJs(idx, translation, error);
        if (js == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                webView.evaluateJavascript(js, null);
            } else {
                webView.loadUrl("javascript:" + js);
            }
        } catch (Throwable ignored) {
        }
    }

    private void markTranslationError(int idx) {
        if (webView == null) return;
        String js = buildInjectJs(idx, "翻译失败，点击重试", true);
        try {
            if (Build.VERSION.SDK_INT >= 19) webView.evaluateJavascript(js, null);
            else webView.loadUrl("javascript:" + js);
        } catch (Throwable ignored) {
        }
    }

    private static String jsString(String s) {
        if (s == null) return "''";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        sb.append('\'');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') sb.append("\\\\");
            else if (c == '\'') sb.append("\\'");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '<') sb.append("\\u003c");
            else if (c == '>') sb.append("\\u003e");
            else if (c == '&') sb.append("\\u0026");
            else if (c == '\u2028') sb.append("\\u2028");
            else if (c == '\u2029') sb.append("\\u2029");
            else sb.append(c);
        }
        sb.append('\'');
        return sb.toString();
    }

    /** v7.1q: collapses every injected translation block in place (no page reload). */
    private void clearTranslations() {
        if (webView == null || pageLoading) return;
        String js = "(function(){if(window.__rssTrClear){window.__rssTrClear();return;}"
                + "var e=document.querySelectorAll('.rss-tr');for(var i=0;i<e.length;i++){if(e[i].parentNode)e[i].parentNode.removeChild(e[i]);}"
                + "if(window.__rssReportScroll)window.__rssReportScroll();})();";
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                webView.evaluateJavascript(js, null);
            } else {
                webView.loadUrl("javascript:" + js);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * v7.1q: page-side runtime for the AI translation blocks. A block never snaps into the
     * layout: it grows from zero height while fading in, and when its text changes (a pending
     * "正在翻译…" placeholder turning into the translation, or an error) the old text fades
     * out and the new one is revealed while the block glides to its new height. That keeps
     * the article text below flowing with the change instead of jumping a frame later.
     * State is tracked per block (data-tr-for) so duplicate / stale updates are ignored;
     * the scroll range is reported once each animation settles.
     */
    static String trRuntimeJs() {
        StringBuilder sb = new StringBuilder(4600);
        // v7.1q: scroll anchoring — while a block changes height above the viewport, the text
        // the reader is looking at must not drift. A light rAF watcher keeps the first
        // on-screen source block pinned: whenever a layout change moves it, the scroll offset
        // is adjusted by the same delta on the same frame. User scrolls always win: a scroll
        // change that came from outside simply re-baselines the anchor.
        sb.append("window.__rssTrS={n:0,raf:0,anchor:null,top:0,lastY:0};");
        sb.append("window.__rssTrLock=function(){var s=window.__rssTrS;");
        sb.append("if(s.n===0){s.anchor=null;var y=window.pageYOffset||0;s.lastY=y;");
        sb.append("if(y>0&&document.querySelectorAll){var k=document.querySelectorAll('.content > *:not(.rss-tr)');");
        sb.append("for(var i=0;i<k.length;i++){var r=k[i].getBoundingClientRect();if(r.bottom>4){s.anchor=k[i];s.top=r.top;break;}}}}");
        sb.append("s.n++;if(!s.raf&&window.requestAnimationFrame){s.raf=requestAnimationFrame(window.__rssTrTick);}};");
        sb.append("window.__rssTrUnlock=function(){var s=window.__rssTrS;if(s.n>0)s.n--;};");
        sb.append("window.__rssTrTick=function(){var s=window.__rssTrS;if(s.n<=0){s.raf=0;s.anchor=null;return;}");
        sb.append("var y=window.pageYOffset||0;");
        sb.append("if(y<=0){s.anchor=null;}else if(!s.anchor||!s.anchor.parentNode){");
        sb.append("var k=document.querySelectorAll('.content > *:not(.rss-tr)');");
        sb.append("for(var i=0;i<k.length;i++){var r=k[i].getBoundingClientRect();if(r.bottom>4){s.anchor=k[i];s.top=r.top;break;}}}else{");
        sb.append("if(Math.abs(y-s.lastY)>1.5){s.top=s.anchor.getBoundingClientRect().top;}");
        sb.append("else{var d=s.anchor.getBoundingClientRect().top-s.top;if(Math.abs(d)>0.5){window.scrollBy(0,d);y=window.pageYOffset||0;}}}");
        sb.append("s.lastY=y;s.raf=requestAnimationFrame(window.__rssTrTick);};");
        // v7.1q: the block itself. A new block is inserted at zero height and grows into
        // place while fading in; replacing the text of an existing block (pending -> done or
        // error) fades the old text out, then reveals the new one while the block glides from
        // its old height to its new height. State is tracked per block (data-tr-for) so
        // duplicate / stale updates are ignored; the scroll range is reported on settle.
        sb.append("window.__rssTr=function(idx,st,txt){try{");
        sb.append("var src=document.querySelector('[data-tr=\"'+idx+'\"]');if(!src)return;");
        sb.append("var tr=document.querySelector('.rss-tr[data-tr-for=\"'+idx+'\"]');var fresh=!tr;");
        sb.append("if(fresh){tr=document.createElement('div');tr.setAttribute('data-tr-for',''+idx);}");
        sb.append("var key=st+'|'+(txt||'');if(!fresh&&tr.__rssKey===key)return;tr.__rssKey=key;");
        sb.append("var cls='rss-tr'+(st===0?' rss-tr-pending':(st===2?' rss-tr-error':''));");
        sb.append("var canAnim=!!tr.animate&&!!window.requestAnimationFrame;");
        sb.append("function rep(){try{if(window.__rssReportScroll)window.__rssReportScroll();}catch(e){}}");
        sb.append("function fill(){tr.className=cls;if(st===0){tr.textContent='';var sp=document.createElement('span');sp.className='rss-tr-txt';sp.textContent=txt||'正在翻译…';tr.appendChild(sp);}else{tr.textContent=txt||'';}}");
        sb.append("function unlockOp(){var o=tr.__rssOp;if(o&&o.lk){o.lk=0;window.__rssTrUnlock();}tr.__rssOp=null;}");
        sb.append("function stop(){var a=tr.__rssTrAnim;tr.__rssTrAnim=null;if(a){try{a.cancel();}catch(e){}}");
        sb.append("var c=tr.__rssClear;tr.__rssClear=null;if(c){try{c.cancel();}catch(e){}}unlockOp();");
        sb.append("tr.style.overflow='';tr.style.boxSizing='';tr.style.height='';tr.style.paddingTop='';tr.style.paddingBottom='';tr.style.marginTop='';tr.style.marginBottom='';tr.style.opacity='';tr.style.transform='';}");
        sb.append("function settle(a){tr.__rssTrAnim=a;a.onfinish=function(){if(tr.__rssTrAnim!==a)return;stop();rep();};");
        sb.append("a.oncancel=function(){if(tr.__rssTrAnim===a)tr.__rssTrAnim=null;};}");
        sb.append("if(!fresh&&(tr.__rssTrAnim||tr.__rssClear||tr.__rssOp))stop();");
        sb.append("if(!canAnim){if(fresh)src.parentNode.insertBefore(tr,src.nextSibling);fill();rep();return;}");
        sb.append("window.__rssTrLock();tr.__rssOp={lk:1};");
        sb.append("var EASE='cubic-bezier(0.22,0.61,0.36,1)';");
        sb.append("if(fresh){src.parentNode.insertBefore(tr,src.nextSibling);fill();var cs=getComputedStyle(tr);var h=tr.offsetHeight;");
        sb.append("tr.style.boxSizing='border-box';tr.style.overflow='hidden';tr.style.height='0px';tr.style.paddingTop='0px';tr.style.paddingBottom='0px';tr.style.marginTop='0px';tr.style.marginBottom='0px';tr.style.opacity='0';");
        sb.append("settle(tr.animate([{height:'0px',paddingTop:'0px',paddingBottom:'0px',marginTop:'0px',marginBottom:'0px',opacity:0,transform:'translateY(-6px)'},");
        sb.append("{height:h+'px',paddingTop:cs.paddingTop,paddingBottom:cs.paddingBottom,marginTop:cs.marginTop,marginBottom:cs.marginBottom,opacity:1,transform:'translateY(0px)'}],");
        sb.append("{duration:340,easing:EASE,fill:'both'}));return;}");
        sb.append("var h0=tr.offsetHeight;var out=tr.animate([{opacity:1},{opacity:0}],{duration:110,easing:'ease-out',fill:'both'});");
        sb.append("tr.__rssTrAnim=out;out.oncancel=function(){if(tr.__rssTrAnim===out)tr.__rssTrAnim=null;};");
        sb.append("out.onfinish=function(){if(tr.__rssTrAnim!==out)return;try{out.cancel();}catch(e){}tr.__rssTrAnim=null;");
        sb.append("fill();var h1=tr.offsetHeight;tr.style.boxSizing='border-box';tr.style.overflow='hidden';");
        sb.append("settle(tr.animate([{height:h0+'px',opacity:0,transform:'translateY(-3px)'},{height:h1+'px',opacity:1,transform:'translateY(0px)'}],");
        sb.append("{duration:300,easing:EASE,fill:'both'}));};}catch(e){}};");
        // v7.1q: folding every block away (turning translation off) — same easing family, no reload.
        sb.append("window.__rssTrClear=function(){try{var els=document.querySelectorAll('.rss-tr');if(!els.length)return;");
        sb.append("function rep(){try{if(window.__rssReportScroll)window.__rssReportScroll();}catch(e){}}");
        sb.append("function unlockEl(el){var o=el.__rssOp;if(o&&o.lk){o.lk=0;window.__rssTrUnlock();}el.__rssOp=null;}");
        sb.append("for(var i=0;i<els.length;i++){(function(el){try{");
        // capture the current visual state first (a block may still be mid-enter / mid-swap),
        // so the fold-away starts exactly where the block is instead of snapping to its full box
        sb.append("var cs=getComputedStyle(el);var curH=el.getBoundingClientRect().height;var curO=1;try{curO=parseFloat(cs.opacity);if(isNaN(curO))curO=1;}catch(e){}");
        sb.append("var pt=cs.paddingTop,pb=cs.paddingBottom,mt=cs.marginTop,mb=cs.marginBottom;");
        sb.append("var a=el.__rssTrAnim;el.__rssTrAnim=null;if(a){try{a.cancel();}catch(e){}}");
        sb.append("var c=el.__rssClear;el.__rssClear=null;if(c){try{c.cancel();}catch(e){}}unlockEl(el);");
        sb.append("el.style.overflow='';el.style.boxSizing='';el.style.height='';el.style.paddingTop='';el.style.paddingBottom='';el.style.marginTop='';el.style.marginBottom='';el.style.opacity='';el.style.transform='';");
        sb.append("if(!el.animate||!window.requestAnimationFrame){if(el.parentNode)el.parentNode.removeChild(el);return;}");
        sb.append("window.__rssTrLock();el.__rssOp={lk:1};");
        sb.append("el.style.boxSizing='border-box';el.style.overflow='hidden';");
        sb.append("var an=el.animate([{height:curH+'px',paddingTop:pt,paddingBottom:pb,marginTop:mt,marginBottom:mb,opacity:curO},");
        sb.append("{height:'0px',paddingTop:'0px',paddingBottom:'0px',marginTop:'0px',marginBottom:'0px',opacity:0}],{duration:240,easing:'cubic-bezier(0.4,0,0.2,1)',fill:'both'});");
        sb.append("el.__rssClear=an;an.onfinish=function(){if(el.__rssClear!==an)return;el.__rssClear=null;unlockEl(el);try{if(el.parentNode)el.parentNode.removeChild(el);}catch(e){}rep();};");
        sb.append("an.oncancel=function(){if(el.__rssClear===an){el.__rssClear=null;unlockEl(el);}};");
        sb.append("}catch(e){unlockEl(el);try{if(el.parentNode)el.parentNode.removeChild(el);}catch(e2){}}})(els[i]);}setTimeout(rep,260);}catch(e){}};");
        return sb.toString();
    }

    /**
     * JS that creates/updates the .rss-tr block right after the source block (null = pending
     * placeholder, error = failed state). v7.1q: delegates to the page's __rssTr runtime so
     * the block animates in / cross-fades instead of appearing instantaneously; a plain
     * fallback keeps older documents working.
     */
    static String buildInjectJs(int idx, String translation, boolean error) {
        StringBuilder sb = new StringBuilder(256);
        int st = translation == null ? 0 : (error ? 2 : 1);
        String txt = translation == null ? "正在翻译…" : translation;
        sb.append("(function(){var st=").append(st).append(",tx=").append(jsString(txt)).append(";");
        sb.append("if(window.__rssTr){window.__rssTr(").append(idx).append(",st,tx);return;}");
        sb.append("var src=document.querySelector('[data-tr=\"").append(idx).append("\"]');")
                .append("if(!src)return;")
                .append("var tr=document.querySelector('.rss-tr[data-tr-for=\"").append(idx).append("\"]');")
                .append("if(!tr){tr=document.createElement('div');tr.className='rss-tr';")
                .append("tr.setAttribute('data-tr-for','").append(idx).append("');")
                .append("src.parentNode.insertBefore(tr,src.nextSibling);}")
                .append("tr.className='rss-tr").append(st == 0 ? " rss-tr-pending" : (error ? " rss-tr-error" : "")).append("';")
                .append("tr.textContent=tx;")
                .append("if(window.__rssReportScroll)window.__rssReportScroll();})();");
        return sb.toString();
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String escapeAttr(String s) {
        return escape(s).replace("'", "&#39;");
    }

    // ---- v4.2: AI summary card ----

    /**
     * v7.1: background of the AI summary panel.
     *
     * Collapsed, it is a translucent frosted glass: a downscaled + blurred snapshot of the
     * article behind the panel, veiled with a soft light (day) / dark (night) gradient that
     * keeps the header text readable. Expanded, it cross-fades to the original opaque panel
     * surface. Only the top corners are rounded; the bottom edge runs into the screen edge.
     */
    /**
     * v7.2ag/v7.2ai: ONE continuous 2D rounded-rect drop shadow around the floating portrait
     * AI card — the same construction as the landscape sheet's LandSheetShadow (v7.2y). The
     * card's silhouette sits on a padded bitmap so the box blur falls off naturally above the
     * card and down both side gutters; the rounded silhouette is cut out so the translucent
     * glass never shows a grey band behind it. Only the penumbra outside the card paints.
     * v7.2ai: the drawable spans a fixed page-sized View and follows the card's live geometry
     * — the blurred bitmap is built once per window size and the per-frame expand / collapse
     * resize only slides it + cuts the hole + invalidates the shadow band. No shadow
     * relayout, no per-frame re-blur (the main source of dropped animation frames).
     */
    static final class PanelShadow extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF dst = new RectF();
        private final RectF holeRect = new RectF();
        private final Rect srcRect = new Rect();
        private final Rect dirty = new Rect();
        private final Path hole = new Path();
        private final float density;
        private final float radius;
        /** horizontal inset of the card from the page edges (card left / right margins). */
        private final float insetX;
        /** vertical overhang reserved above the card top on the cached silhouette. */
        private final float topPad;
        private final int color;
        private View host;
        private float cardTop;
        private float cardH;
        private boolean holeDirty = true;
        private int holeW = -1;
        private Bitmap bmp;
        private int bmpW, bmpH;

        PanelShadow(float density, float radius, float insetX, float topPad, int color) {
            this.density = density;
            this.radius = radius;
            this.insetX = Math.max(0f, insetX);
            this.topPad = Math.max(0f, topPad);
            this.color = color;
        }

        void attachHost(View v) {
            host = v;
        }

        /** Card top / height in this drawable's own bounds (layout top + drag translation). */
        void setCardGeometry(float topPx, float heightPx) {
            float h = Math.max(0f, heightPx);
            if (Math.abs(topPx - cardTop) < 0.5f && Math.abs(h - cardH) < 0.5f) return;
            float oldTop = cardTop, oldH = cardH;
            cardTop = topPx;
            cardH = h;
            holeDirty = true;
            if (host != null) {
                Rect b = getBounds();
                if (!b.isEmpty()) {
                    // invalidate only the band the shadow moves through (top penumbra + side
                    // gutters down to the card bottom, union of the old and new positions)
                    float reach = topPad + radius * 3f;
                    dirty.set(b.left,
                            (int) Math.floor(Math.min(oldTop, topPx) - reach),
                            b.right,
                            (int) Math.ceil(Math.max(oldTop + oldH, topPx + h) + radius * 2f));
                    if (dirty.intersect(b.left, b.top, b.right, b.bottom)) {
                        host.invalidate(dirty);
                        return;
                    }
                }
            }
            invalidateSelf();
        }

        private Bitmap build(int w, int h) {
            final int scale = 4;
            int bw = Math.max(1, w / scale), bh = Math.max(1, h / scale);
            Bitmap bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            try {
                Canvas c = new Canvas(bm);
                c.scale(bw / (float) w, bh / (float) h);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xff000000);
                Path path = new Path();
                // silhouette sits on the padded bitmap (topPad above the card, insetX from the
                // page edges) and runs past the bottom edge with straight sides, so one cached
                // bitmap serves every card height — the live geometry just slides it vertically.
                path.addRoundRect(new RectF(insetX, topPad,
                                Math.max(insetX, w - insetX), h + radius * 2f),
                        new float[]{radius, radius, radius, radius, 0, 0, 0, 0}, Path.Direction.CW);
                c.drawPath(path, p);
                int[] px = new int[bw * bh];
                bm.getPixels(px, 0, bw, 0, 0, bw, bh);
                float sig = 7.0f * density / scale;
                int r = Math.max(1, (int) Math.round((Math.sqrt(4.0 * sig * sig + 1.0) - 1.0) * 0.5));
                RssFrost.blur(px, bw, bh, r, RssFrost.PASSES);
                bm.setPixels(px, 0, bw, 0, 0, bw, bh);
            } catch (Throwable ignored) {
            }
            return bm;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty() || cardH <= 0f) return;
            if (bmp == null || bmpW != b.width() || bmpH != b.height()) {
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
                bmp = build(b.width(), b.height());
                bmpW = b.width();
                bmpH = b.height();
                holeW = -1;
            }
            if (holeDirty || holeW != b.width()) {
                hole.reset();
                holeRect.set(insetX, cardTop, Math.max(insetX, b.width() - insetX),
                        cardTop + cardH + radius * 2f);
                hole.addRoundRect(holeRect, new float[]{radius, radius, radius, radius, 0, 0, 0, 0},
                        Path.Direction.CW);
                holeDirty = false;
                holeW = b.width();
            }
            paint.setAlpha(Color.alpha(color));
            // slide the cached silhouette so its top edge (y = topPad) sits on the card top;
            // only the band from there down to the card bottom (+ blur reach) is drawn
            final float dy = cardTop - topPad;
            final float drawH = Math.min(b.height() - dy, topPad + cardH + radius * 4f);
            if (drawH <= 0f) return;
            dst.set(0f, dy, b.width(), dy + drawH);
            // bitmap rows map 1:1 to drawable pixels (same built scale) — use the bitmap's own
            // pixel dimensions (a quarter of the bounds), not the bounds size
            srcRect.set(0, 0, bmp.getWidth(),
                    Math.max(1, Math.min(bmp.getHeight(),
                            Math.round(drawH * bmp.getHeight() / (float) b.height()))));
            int save = canvas.save();
            if (Build.VERSION.SDK_INT >= 26) {
                canvas.clipOutPath(hole);
            } else {
                canvas.clipPath(hole, Region.Op.DIFFERENCE);
            }
            canvas.drawBitmap(bmp, srcRect, dst, paint);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private final class FrostBg extends Drawable {
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Paint oldPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint veilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path rimPath = new Path();
        private final RectF rimRect = new RectF();
        private final RectF rect = new RectF();
        private final Matrix matrix = new Matrix();
        private final Path clipPath = new Path();
        private final float radius;
        private final boolean night;
        private final int veilR, veilG, veilB;
        private final int baseColor;
        private final float density;
        private BitmapShader snapShader;
        private Bitmap snap;
        /** v7.1h: outgoing snapshot that keeps sliding while it cross-fades out. */
        private BitmapShader prevShader;
        private Bitmap prevSnap;
        private float prevShift;
        /** v7.1m: article height (px) the current / outgoing snapshot was captured across. */
        private int snapDesignH;
        private int prevDesignH;
        private float snapMix = 1f;
        private ValueAnimator snapAnim;
        /** v7.2ai: the three gradients are unit-height (y 0..1) and placed per draw with a
         *  local matrix — no per-frame LinearGradient allocations while the card resizes. */
        private final LinearGradient veilShader;
        private final LinearGradient sheenShader;
        private final LinearGradient rimShader;
        private final Matrix gradMatrix = new Matrix();
        private final int sheenH;
        private final int rimH;
        /** v7.1e: vertical offset (px) of the blurred content — follows the article scroll. */
        private float contentShift;
        /** 0 = collapsed glass, 1 = expanded glass (extra veil scrim fades in for readability). */
        private float solid;
        /** v7.1j: live mode — the page's CSS backdrop-filter layer draws the blur, so this
         *  drawable only paints the veil / scrim / rim on top of it (no snapshot layer). */
        private boolean live;
        /** v7.1n: 1 = native snapshot fully covers the glass, 0 = the live CSS layer shows. */
        private float snapOut = 1f;
        private ValueAnimator liveAnim;

        FrostBg(Context ctx) {
            night = RssColors.isNight(ctx);
            radius = dp(14);
            density = ctx.getResources().getDisplayMetrics().density;
            sheenH = Math.max(1, Math.round(16 * density));
            rimH = Math.max(1, Math.round(8 * density));
            int veil = night ? 0xff1b1b1b : 0xffffffff;
            veilR = Color.red(veil);
            veilG = Color.green(veil);
            veilB = Color.blue(veil);
            baseColor = RssColors.pageBg(ctx);
            int topA = night ? 0x58 : 0x4e;
            int botA = night ? 0x92 : 0x8e;
            veilShader = new LinearGradient(0f, 0f, 0f, 1f,
                    Color.argb(topA, veilR, veilG, veilB),
                    Color.argb(botA, veilR, veilG, veilB), Shader.TileMode.CLAMP);
            // v7.1ag: halve the night-mode top sheen and rim light — white highlights read
            // too loud on the dark frosted glass; day keeps its original values.
            int sa = night ? 0x10 : 0x2c;
            sheenShader = new LinearGradient(0f, 0f, 0f, 1f,
                    Color.argb(sa, 255, 255, 255), 0x00ffffff, Shader.TileMode.CLAMP);
            int ra = night ? 0x22 : 0x66;
            rimShader = new LinearGradient(0f, 0f, 0f, 1f,
                    Color.argb(ra, 255, 255, 255), 0x00ffffff, Shader.TileMode.CLAMP);
            rimPaint.setShader(rimShader);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(Math.max(1f, density * 0.75f));
        }

        boolean isNight() {
            return night;
        }

        boolean isLive() {
            return live;
        }

        /**
         * v7.1o: switches the live CSS layer on / off. Turning it on only places the page's
         * painted frosted layer underneath the native snapshot — the snapshot keeps covering
         * at its current opacity until {@link #fadeSnapshotOut(long)} is called, so the
         * backdrop never swaps while the panel is sitting at rest.
         */
        void setLive(boolean on) {
            if (live == on) return;
            if (liveAnim != null) {
                ValueAnimator a = liveAnim;
                liveAnim = null;
                a.cancel();
            }
            live = on;
            if (!on) {
                // back to the native snapshot: it must cover the glass immediately
                snapOut = 1f;
            }
            invalidateSelf();
        }

        /** v7.1p: shows the confirmed live CSS layer immediately — a pager drag takes over. */
        void revealLiveNow() {
            if (liveAnim != null) {
                ValueAnimator a = liveAnim;
                liveAnim = null;
                a.cancel();
            }
            live = true;
            snapOut = 0f;
            invalidateSelf();
        }

        /** v7.1o: true while the native snapshot still covers the glass (opaque or fading). */
        boolean snapshotCovers() {
            return snapOut > 0f;
        }

        boolean isFadingOut() {
            return liveAnim != null;
        }

        /**
         * v7.1o: fades the native snapshot out over the live CSS layer. Called only when the
         * page is moving (scroll start) or right after the page content was replaced — never
         * at the end of a panel animation, where swapping the two blur renders as the panel
         * lands read as a hitch.
         */
        void fadeSnapshotOut(long ms) {
            if (!live || liveAnim != null || snapOut <= 0f) return;
            if (snap == null || snap.isRecycled()) {
                snapOut = 0f;
                invalidateSelf();
                return;
            }
            liveAnim = ValueAnimator.ofFloat(snapOut, 0f);
            liveAnim.setDuration(ms);
            liveAnim.setInterpolator(new DecelerateInterpolator());
            liveAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    snapOut = ((Float) a.getAnimatedValue()).floatValue();
                    invalidateSelf();
                }
            });
            liveAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator a) {
                    if (liveAnim == a) {
                        liveAnim = null;
                        snapOut = 0f;
                        invalidateSelf();
                    }
                }
            });
            liveAnim.start();
            invalidateSelf();
        }

        Bitmap currentSnapshot() {
            return snap;
        }

        void setSnapshot(Bitmap b) {
            setSnapshot(b, 0f, 0);
        }

        /**
         * v7.1h: hands over a fresh snapshot. The previous one stays visible at its own
         * slide offset and cross-fades out over ~220 ms, so the backdrop never pops when a
         * capture lands (that pop read as a hitch right after scrolling stopped).
         */
        void setSnapshot(Bitmap b, float oldShift, int designH) {
            if (!live && snap != null && !snap.isRecycled() && snap != b) {
                if (snapAnim != null) {
                    snapAnim.cancel();
                    snapAnim = null;
                }
                prevSnap = snap;
                prevShader = snapShader;
                prevShift = oldShift;
                prevDesignH = snapDesignH;
                snapMix = 0f;
                snapAnim = ValueAnimator.ofFloat(0f, 1f);
                snapAnim.setDuration(220L);
                snapAnim.setInterpolator(new DecelerateInterpolator());
                snapAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        snapMix = ((Float) a.getAnimatedValue()).floatValue();
                        invalidateSelf();
                    }
                });
                snapAnim.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator a) {
                        if (snapAnim == a) {
                            snapAnim = null;
                            prevSnap = null;
                            prevShader = null;
                            snapMix = 1f;
                            invalidateSelf();
                        }
                    }
                });
                snapAnim.start();
            }
            snap = b;
            snapDesignH = designH;
            // v7.1f: MIRROR vertically — while the backdrop slides with the scroll (no capture
            // during scrolling), the small snapshot tiles seamlessly instead of leaving gaps
            snapShader = (b != null && !b.isRecycled())
                    ? new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.MIRROR) : null;
            bmpPaint.setShader(snapShader);
            invalidateSelf();
        }

        /** v7.1e: slides the blurred backdrop by the scroll delta — no re-capture needed. */
        void setContentShift(float px) {
            if (Math.abs(px - contentShift) < 0.5f) return;
            contentShift = px;
            invalidateSelf();
        }

        void setSolid(float f) {
            f = Math.max(0f, Math.min(1f, f));
            if (Math.abs(f - solid) < 0.001f) return;
            solid = f;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.isEmpty()) return;
            rect.set(b.left, b.top, b.right, b.bottom);
            int save = -1;
            if (Build.VERSION.SDK_INT < 21) {
                // legacy fallback: before API 21 the card cannot clip to its outline
                float r = Math.min(radius, b.height());
                clipPath.reset();
                clipPath.addRoundRect(rect, new float[]{r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
                save = canvas.save();
                canvas.clipPath(clipPath);
            }
            // v7.1e: one shader-mapped rect draws the blurred backdrop; the snapshot is small
            // (1/8 size) and CLAMP stretches its edges while it slides with the scroll, so
            // scrolling costs a single GPU blit per frame — no WebView draw in the scroll path.
            // v7.1j: in live mode the page's CSS backdrop-filter layer draws the blur behind
            // the card, so this drawable skips the snapshot and only paints veil/rim above it.
            // v7.1n: in live mode the snapshot fades out (snapOut 1 -> 0) over the page's
            // painted frosted layer instead of vanishing at a frame boundary; once faded out
            // (snapOut 0) it is skipped entirely — zero cost while scrolling.
            float snapOutA = live ? snapOut : 1f;
            if (snapOutA > 0f) {
                int outA = Math.round(255f * snapOutA);
                boolean fading = prevShader != null && prevSnap != null && !prevSnap.isRecycled() && snapMix < 1f;
                if (fading) {
                    // outgoing snapshot: opaque underneath, anchored to the bottom edge like the
                    // incoming one. v7.1i: it keeps following the live scroll (prevShift is its
                    // offset at hand-over, contentShift the scroll since then) so the cross-fade
                    // stays aligned even when a capture lands mid-scroll.
                    float psx = b.width() / (float) prevSnap.getWidth();
                    // v7.1m: restore the captured strip's exact geometry (the bitmap is an
                    // integer-row copy of a designH-tall strip, so its y scale is designH/rows
                    // — not the x scale — otherwise the backdrop creeps by a few px per
                    // hundred dp and jumps when the CSS layer takes over)
                    float psy = prevDesignH > 0 ? prevDesignH / (float) prevSnap.getHeight() : psx;
                    float pdrawnH = prevSnap.getHeight() * psy;
                    float pperiod = pdrawnH * 2f;
                    float pshift = pperiod > 0f ? ((prevShift + contentShift) % pperiod) : 0f;
                    matrix.setScale(psx, psy);
                    matrix.postTranslate(b.left, b.bottom - pdrawnH + pshift);
                    prevShader.setLocalMatrix(matrix);
                    oldPaint.setShader(prevShader);
                    oldPaint.setAlpha(outA);
                    if (outA > 0) canvas.drawRect(b, oldPaint);
                }
                if (snap != null && snapShader != null && !snap.isRecycled()) {
                    float sx = b.width() / (float) snap.getWidth();
                    // v7.1g: bottom anchoring — while the panel expands or collapses its height
                    // changes every frame, and stretching the snapshot to the live bounds
                    // squashed the blurred backdrop. v7.1m: the y scale is fixed to the
                    // captured design height (not the x scale) so every row maps back to the
                    // article 1:1 at any panel height — no drift / jump when the live CSS
                    // layer takes the backdrop over, and the MIRROR tile still fills any extra
                    // area without distortion.
                    float sy = snapDesignH > 0 ? snapDesignH / (float) snap.getHeight() : sx;
                    float drawnH = snap.getHeight() * sy;
                    float period = drawnH * 2f;
                    float shift = period > 0f ? (contentShift % period) : 0f;
                    matrix.setScale(sx, sy);
                    matrix.postTranslate(b.left, b.bottom - drawnH + shift);
                    snapShader.setLocalMatrix(matrix);
                    bmpPaint.setAlpha(Math.round((fading ? 255f * snapMix : 255f) * snapOutA));
                    canvas.drawRect(b, bmpPaint);
                } else if (!fading && !live) {
                    fillPaint.setColor(baseColor);
                    fillPaint.setAlpha(255);
                    canvas.drawRect(b, fillPaint);
                }
            }
            // soft veil: thinner at the top rim, denser toward the bottom
            // v7.1n: lighter than v7.1m (day 31->56%, night 35->57%) so more of the live blurred
            // article shows through; the frosted blur + the text halo keep copy readable.
            // v7.2ai: cached unit gradient mapped over the live bounds (no per-frame allocation)
            gradMatrix.setScale(1f, Math.max(1f, b.height()));
            gradMatrix.postTranslate(0f, b.top);
            veilShader.setLocalMatrix(gradMatrix);
            veilPaint.setShader(veilShader);
            canvas.drawRect(b, veilPaint);
            // v7.1e: the expanded panel is frosted glass too — an extra veil scrim fades in
            // (alpha 0 -> 0x5c) so the summary text stays readable over busy photos while the
            // blurred article still shows through.
            if (solid > 0f) {
                fillPaint.setColor(Color.rgb(veilR, veilG, veilB));
                fillPaint.setAlpha(Math.round(0x44 * solid));
                canvas.drawRect(b, fillPaint);
            }
            // v7.1i: glass rim light — a tight top sheen (16dp) plus a crisp 1px specular
            // highlight along the rounded top edge that fades out down the sides. Together
            // with the blurred shadow above it reads as a lit, beveled glass edge.
            gradMatrix.setScale(1f, sheenH);
            gradMatrix.postTranslate(0f, b.top);
            sheenShader.setLocalMatrix(gradMatrix);
            sheenPaint.setShader(sheenShader);
            canvas.drawRect(b.left, b.top, b.right, Math.min(b.bottom, b.top + sheenH), sheenPaint);
            gradMatrix.setScale(1f, rimH);
            gradMatrix.postTranslate(0f, b.top);
            rimShader.setLocalMatrix(gradMatrix);
            float hw = rimPaint.getStrokeWidth() * 0.5f;
            float rr = Math.max(0f, radius - hw);
            rimRect.set(b.left + hw, b.top + hw, b.right - hw, b.bottom + radius);
            rimPath.reset();
            rimPath.addRoundRect(rimRect, new float[]{rr, rr, rr, rr, 0, 0, 0, 0}, Path.Direction.CW);
            canvas.drawPath(rimPath, rimPaint);
            if (save >= 0) canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private final Runnable frostRunnable = new Runnable() {
        @Override
        public void run() {
            frostRefreshPending = false;
            captureFrost();
        }
    };

    /**
     * v7.1f: runs once the scroll has settled (debounced 150 ms). Scrolling itself never
     * captures — it only slides the existing blurred snapshot — so the UI thread performs no
     * WebView software draw while the finger is moving.
     */
    private final Runnable frostSettleRunnable = new Runnable() {
        @Override
        public void run() {
            frostRefreshPending = false;
            captureFrost();
        }
    };

    private void scheduleFrostSettleRefresh() {
        if (aiCard == null || frostBg == null || stage == null) return;
        uiHandler.removeCallbacks(frostSettleRunnable);
        uiHandler.postDelayed(frostSettleRunnable, 150L);
    }

    // ---- v7.1j: live CSS frosted layer (real-time, GPU-blurred, zero UI-thread work) ----

    /**
     * v7.1j: the page renders the frosted backdrop itself — a fixed, rounded div with CSS
     * {@code backdrop-filter: blur()} sitting behind the panel. Chromium blurs the scrolling
     * article on the GPU every frame, so the glass tracks the content 1:1 with no capture, no
     * snapshot sliding and no per-frame invalidation on the UI thread. The native snapshot
     * drawable stays as the fallback and takes over whenever the panel or the page is moving
     * (expand / collapse / drag / hand-off), where the CSS layer would be misaligned or its
     * height out of sync with the card.
     * v7.1n: this runnable is only the safety net (e.g. page JS unavailable) — the normal path
     * is onFrostReadyReported(), which fires once the page has actually painted the frosted
     * layer, so the snapshot is never dropped while Chromium is still producing that frame.
     */
    private final Runnable frostLiveRunnable = new Runnable() {
        @Override
        public void run() {
            if (!frostLive || !frostCssSupported || aiCard == null || frostBg == null) return;
            if (aiAnim != null || aiContentAnim != null || pagerAnim != null || pagerDir != 0 || promotePending || pageLoading) return;
            if (frostBg.isLive()) return;
            // v7.1o: the page never confirmed a painted frosted frame (e.g. its JS is missing) —
            // dropping the native snapshot now would expose the unblurred article, so stay on
            // the snapshot path for this document instead.
            frostCssSupported = false;
            frostLive = false;
            frostFadeOnReady = false;
            updateFrostDom();
            frostBg.setLive(false);
            scheduleFrostRefresh(0L);
        }
    };

    /** v7.1j: pushes the panel's current height + visibility to the page's CSS frosted layer. */
    private void updateFrostDom() {
        if (aiCard == null) return;
        float density = getResources().getDisplayMetrics().density;
        int hCss = Math.max(0, Math.round(aiCard.getHeight() / density));
        boolean on = frostLive && frostCssSupported && hCss > 0;
        String js = "(function(){if(window.__rssFrost)window.__rssFrost(" + hCss + ","
                + (on ? "true" : "false") + ",0);})();";
        if (webView != null) evalJs(webView, js);
        if (incomingWeb != null) {
            evalJs(incomingWeb, "(function(){if(window.__rssFrost)window.__rssFrost(0,false,0);})();");
        }
    }

    /**
     * v7.1p: while the pages slide during a prev / next switch the live frosted layer of each
     * page is re-pinned to the bottom of the stage by shifting it up inside the page by that
     * page's own vertical translation (CSS {@code bottom = translationY / density}). Both
     * panes keep their layer shown: each WebView clips it to the part of the stage that pane
     * covers, so the glass blurs the moving page(s) in real time and the seam where the two
     * pages meet inside the panel is exact. Panes whose layer is off screen are clipped out by
     * their viewport automatically.
     */
    private void updatePagerFrost() {
        if (!frostCssSupported || !frostLive || aiCard == null || aiCard.getHeight() <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        int hCss = Math.max(0, Math.round(aiCard.getHeight() / density));
        if (hCss <= 0) return;
        if (webView != null) {
            float ty = webContainer != null ? webContainer.getTranslationY() : 0f;
            pushPagerFrost(webView, hCss, ty / density);
        }
        if (incomingWeb != null) {
            boolean hasPreview = !pagerEdgeMode && incomingItem != null && incomingPage != null;
            if (hasPreview) {
                pushPagerFrost(incomingWeb, hCss, incomingPage.getTranslationY() / density);
            } else {
                evalJs(incomingWeb, "(function(){if(window.__rssFrost)window.__rssFrost(0,false,0);})();");
            }
        }
    }

    private void pushPagerFrost(WebView page, int hCss, float offCss) {
        if (page == null) return;
        float o = Math.round(offCss * 100f) / 100f;
        String js = "(function(){if(window.__rssFrost)window.__rssFrost(" + hCss + ",true," + o + ");})();";
        evalJs(page, js);
    }

    /**
     * v7.1j: hands the backdrop over to the page's live CSS frosted layer (idempotent).
     * v7.1o: {@code fade} picks the hand-over style. Panel transitions arm the layer underneath
     * the still-opaque snapshot ({@code fade = false}); page (re)loads and navigation fade the
     * stale snapshot out as soon as the page confirms its painted layer ({@code fade = true});
     * scroll hand-over fades while the page is moving.
     */
    private void frostUseLive(boolean fade) {
        if (aiCard == null || frostBg == null || stage == null || webView == null) return;
        if (!frostCssSupported) {
            scheduleFrostRefresh(0L);
            return;
        }
        if (aiAnim != null || aiContentAnim != null || pagerAnim != null || pagerDir != 0 || promotePending) return;
        if (pageLoading) return;
        if (aiCard.getHeight() <= 0) return;
        uiHandler.removeCallbacks(frostArmRunnable);
        if (frostLive && frostBg.isLive()) {
            updateFrostDom();
            if (fade) frostBg.fadeSnapshotOut(LIVE_FADE_MS);
            return;
        }
        frostLive = true;
        frostFadeOnReady = fade;
        updateFrostDom();
        uiHandler.removeCallbacks(frostLiveRunnable);
        // v7.1n: waiting for the page's frostReady handshake; this is only the fallback
        uiHandler.postDelayed(frostLiveRunnable, 600L);
    }

    /** v7.1o: arms the live layer under the opaque snapshot once the landing has settled. */
    private void frostArmSoon() {
        uiHandler.removeCallbacks(frostArmRunnable);
        uiHandler.postDelayed(frostArmRunnable, FROST_ARM_DELAY);
    }

    private final Runnable frostArmRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            if (aiAnim != null || aiContentAnim != null || pagerAnim != null || pagerDir != 0 || promotePending || pageLoading) return;
            if (frostBg == null || aiCard == null) return;
            if (!frostCssSupported || !frostBg.snapshotCovers() || frostBg.isLive()) return;
            // cover mode: the snapshot stays opaque on top; the live layer is only prepared
            // underneath so a later scroll can fade over to it without any work at rest
            frostUseLive(false);
        }
    };

    /**
     * v7.1n: the page reported that a frame containing the live frosted layer has been painted
     * (double requestAnimationFrame after showing it). v7.1o: after a panel transition the
     * snapshot stays in front (no fade at rest); only hand-overs requested with fade (page
     * loads, navigation, scroll start) fade the snapshot out over the live layer.
     */
    private void onFrostReadyReported(final WebView owner) {
        if (owner == null) return;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (owner != webView && owner != incomingWeb) return;
                if (!frostLive || !frostCssSupported || frostBg == null || aiCard == null) return;
                if (pagerDir != 0 || pagerAnim != null) {
                    // v7.1p: a page under the sliding panel confirmed its re-pinned live layer
                    if (!frostBg.isLive()) frostBg.setLive(true);
                    if (frostFadeOnReady) {
                        frostFadeOnReady = false;
                        frostBg.fadeSnapshotOut(LIVE_FADE_MS);
                    }
                    return;
                }
                if (owner != webView) return;
                if (aiAnim != null || aiContentAnim != null || promotePending || pageLoading) return;
                if (aiCard.getHeight() <= 0) return;
                uiHandler.removeCallbacks(frostLiveRunnable);
                if (!frostBg.isLive()) frostBg.setLive(true);
                if (frostFadeOnReady) {
                    frostFadeOnReady = false;
                    frostBg.fadeSnapshotOut(LIVE_FADE_MS);
                }
                scheduleFrostWarm();
            }
        });
    }

    /** v7.1j: falls back to the native snapshot while the panel or the page is moving. */
    private void frostUseSnapshot(boolean captureNow) {
        if (aiCard == null || frostBg == null) return;
        uiHandler.removeCallbacks(frostLiveRunnable);
        uiHandler.removeCallbacks(frostArmRunnable);
        uiHandler.removeCallbacks(frostWarmRunnable);
        frostFadeOnReady = false;
        boolean wasLive = frostLive || frostBg.isLive();
        // v7.1o: reuse the pre-captured snapshot when it still matches the article at the
        // current scroll position — the tap that starts an expand / collapse never blocks the
        // UI thread on a WebView software draw, so the animation starts on the very frame.
        if (captureNow && !frostWarmValid()) captureFrost();
        if (wasLive || frostLive) {
            frostLive = false;
            frostBg.setLive(false);
            updateFrostDom();
        }
    }

    /**
     * v7.1o: while the live layer sits at rest, pre-capture the snapshot for the next panel
     * transition in the background of the UI thread (invisible under the live layer, so it
     * never changes what is on screen).
     */
    private final Runnable frostWarmRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            if (!frostCssSupported || aiCard == null || frostBg == null || stage == null) return;
            if (aiAnim != null || aiContentAnim != null || pagerAnim != null || pagerDir != 0 || promotePending || pageLoading) return;
            if (!frostBg.isLive()) return;
            if (frostBg.snapshotCovers()) {
                // the snapshot is still visible (fading out during scroll) — try again shortly
                if (frostBg.isFadingOut()) uiHandler.postDelayed(this, 120L);
                return;
            }
            if (frostWarmValid()) return;
            captureFrost();
        }
    };

    private void scheduleFrostWarm() {
        if (!frostCssSupported || aiCard == null || frostBg == null || stage == null) return;
        uiHandler.removeCallbacks(frostWarmRunnable);
        uiHandler.postDelayed(frostWarmRunnable, FROST_WARM_DELAY);
    }

    /** v7.1o: whether the cached snapshot matches the article at the current scroll / geometry. */
    private boolean frostWarmValid() {
        if (aiCard == null || frostBg == null) return false;
        Bitmap s = frostBg.currentSnapshot();
        if (s == null || s.isRecycled()) return false;
        int w = aiCard.getWidth(), h = aiCard.getHeight();
        if (w <= 0 || h <= 0) return false;
        int capH = Math.max(h, frostCaptureHeight());
        int scroll = pageScrollKnown ? pageScrollY : 0;
        return frostCapW == w && frostCapCapH == capH && frostCapScroll == scroll
                && frostCapMax == pageMaxScroll && frostCapNight == RssColors.isNight(this)
                && TextUtils.equals(frostCapKey, loadedArticleKey);
    }

    /** v7.1j: a page reported whether its WebView supports CSS backdrop-filter. */
    private void onFrostSupportReported(WebView owner, final boolean ok) {
        if (owner == null || (owner != webView && owner != incomingWeb)) return;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                frostCssSupported = ok;
                if (ok) {
                    frostUseLive(true);
                } else {
                    frostLive = false;
                    if (frostBg != null) frostBg.setLive(false);
                    scheduleFrostRefresh(0L);
                }
            }
        });
    }

    /**
     * v7.1e: schedules a backdrop re-capture. Never captures synchronously — the capture (a
     * software WebView draw) is always deferred off the scroll callback frame, throttled by
     * {@code frostInterval} (90 ms base, stretched adaptively on slow devices). v7.1j: only
     * used for the native snapshot (transitions and the no-backdrop-filter fallback); with
     * CSS support the page's live frosted layer needs no captures at all.
     */
    private void scheduleFrostRefresh(long delayMs) {
        if (aiCard == null || frostBg == null || stage == null) return;
        long now = SystemClock.uptimeMillis();
        long when = Math.max(now + Math.max(0L, delayMs), frostLastCapture + frostInterval);
        if (frostRefreshPending && frostRefreshWhen <= when) return;
        frostRefreshPending = true;
        frostRefreshWhen = when;
        uiHandler.removeCallbacks(frostRunnable);
        uiHandler.postDelayed(frostRunnable, Math.max(0L, when - now));
    }

    /**
     * v7.1: renders the strip of the article behind the AI panel into a tiny bitmap
     * (1/FROST_SCALE size), blurs it and hands it to the panel background. Works for both the
     * collapsed bar and the expanded glass panel.
     */
    private void captureFrost() {
        if (aiCard == null || frostBg == null || stage == null) return;
        if (pagerDir != 0 || pagerAnim != null || promotePending) return;
        uiHandler.removeCallbacks(frostSettleRunnable);
        uiHandler.removeCallbacks(frostRunnable);
        frostRefreshPending = false;
        int w = aiCard.getWidth(), h = aiCard.getHeight();
        if (w <= 0 || h <= 0) return;
        int[] cLoc = new int[2], sLoc = new int[2];
        try {
            aiCard.getLocationInWindow(cLoc);
            stage.getLocationInWindow(sLoc);
        } catch (Throwable t) {
            return;
        }
        // v7.1k: capture the whole area the panel can occupy (expanded height), bottom-aligned
        // with the card. The strip extends above the collapsed card, so the expand / collapse /
        // drag animations reveal the real blurred article for every panel height instead of
        // mirror-tiled filler. The card's drag translation is ignored (dy uses the resting
        // layout position) so the snapshot always maps to the article behind the resting card.
        int capH = Math.max(h, frostCaptureHeight());
        int extra = capH - h;
        int dx = sLoc[0] - cLoc[0];
        int dy = sLoc[1] - cLoc[1] + Math.round(aiCard.getTranslationY());
        int sw = Math.max(1, w / FROST_SCALE), sh = Math.max(1, (int) Math.ceil(capH / (float) FROST_SCALE));
        // v7.1h: a fresh bitmap per capture — the previous snapshot stays intact while it
        // cross-fades out (reusing one buffer would mutate it under the outgoing layer)
        Bitmap bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        long drawStart = SystemClock.uptimeMillis();
        try {
            Canvas c = new Canvas(bmp);
            c.drawColor(RssColors.pageBg(this));
            c.scale(sw / (float) w, sh / (float) capH);
            c.translate(dx, dy + extra);
            // only rasterise the strip of the article that sits behind the panel
            c.clipRect(-dx, -dy - extra, w - dx, h - dy);
            stage.draw(c);
        } catch (Throwable t) {
            // keep the previous snapshot (or the flat fallback) if the article cannot be drawn
        }
        // the WebView software draw is the only costly part of a capture; on slower devices
        // stretch the interval so scrolling keeps tracking the finger smoothly
        long drawCost = SystemClock.uptimeMillis() - drawStart;
        if (drawCost >= 8L) frostInterval = 240L;
        else if (drawCost >= 4L) frostInterval = 160L;
        else frostInterval = FROST_MIN_INTERVAL;
        int[] px = new int[sw * sh];
        bmp.getPixels(px, 0, sw, 0, 0, sw, sh);
        // v7.1m: blur strength matched to the page's CSS backdrop blur (blur(10px) = 10dp
        // sigma) in device pixels, so the native snapshot and the live CSS layer look the
        // same when the panel hands the backdrop between them (an unmatched radius read as
        // a sudden blur jump at the start / end of expand / collapse).
        RssFrost.blur(px, sw, sh, frostBlurRadius(getResources().getDisplayMetrics().density),
                RssFrost.PASSES);
        bmp.setPixels(px, 0, sw, 0, 0, sw, sh);
        // v7.1h: the outgoing snapshot keeps its slide offset while fading out, so the
        // hand-over is seamless (no backdrop jump when the capture lands). v7.1j: coming from
        // live mode there is no visible outgoing snapshot (the CSS layer covered it), so no
        // offset to carry over.
        float oldShift = frostBg.isLive() ? 0f
                : -( (pageScrollKnown ? pageScrollY : 0) - frostCaptureScrollY)
                * getResources().getDisplayMetrics().density;
        frostCaptureScrollY = pageScrollKnown ? pageScrollY : 0;
        frostBg.setContentShift(0f);
        frostLastCapture = SystemClock.uptimeMillis();
        frostBg.setSnapshot(bmp, oldShift, capH);
        // v7.1o: remember what this snapshot depicts so a panel transition can reuse it
        frostCapKey = loadedArticleKey;
        frostCapScroll = pageScrollKnown ? pageScrollY : 0;
        frostCapMax = pageMaxScroll;
        frostCapW = w;
        frostCapCapH = capH;
        frostCapNight = RssColors.isNight(this);
    }

    /**
     * v7.1m: box-blur radius (in snapshot pixels) whose three-pass approximation has the
     * same sigma as the page's CSS {@code backdrop-filter: blur(10px)} (10dp), which is the
     * live blurred backdrop the panel hands over to / takes back from. Solves
     * sigma^2 = ((2r + 1)^2 - 1) / 4 for r at the 1/{@code FROST_SCALE} capture scale.
     */
    private static int frostBlurRadius(float density) {
        double sigma = 10.0 * density / FROST_SCALE;
        int r = (int) Math.round((Math.sqrt(4.0 * sigma * sigma + 1.0) - 1.0) * 0.5);
        return Math.max(1, r);
    }

    /**
     * v7.1k: height (px) of the article strip the backdrop snapshot must cover — the taller of
     * the current card and the fully expanded card. Capturing the expanded height up front
     * means an expand / collapse animation reveals the real blurred article behind the panel
     * at every frame (the page does not scroll during the animation), instead of mirror-tiling
     * the collapsed strip and looking stale / out of sync.
     */
    private int frostCaptureHeight() {
        if (aiCard == null) return 0;
        int h = aiCard.getHeight();
        if (aiBodyWrap == null) return h;
        try {
            int bodyH = measureWrapHeight(aiBodyWrap, bodyWidth());
            int curH = 0, curM = 0;
            if (aiBodyWrap.getVisibility() == View.VISIBLE) {
                curH = Math.max(0, aiBodyWrap.getHeight());
                curM = topMarginOf(aiBodyWrap);
            }
            int expanded = h - curH - curM + bodyH + dp(8);
            return Math.max(h, expanded);
        } catch (Throwable t) {
            return h;
        }
    }

    /**
     * v7.1: the article runs behind the collapsed AI panel, so the page gets a bottom padding
     * equal to the collapsed bar (AI_BAR_DP = 48dp v7.2ah, was 60dp + navigation inset) + a
     * little air: the last lines can always scroll fully above the frosted glass.
     */
    private void updateAiPad(boolean force) {
        if (aiCard == null) return;
        int padCss = AI_BAR_DP + Math.round(bottomInset / getResources().getDisplayMetrics().density) + 12;
        if (!force && padCss == aiPadCss) return;
        aiPadCss = padCss;
        String js = "(function(){var s=document.getElementById('rss-ai-pad');"
                + "if(!s){s=document.createElement('style');s.id='rss-ai-pad';"
                + "(document.head||document.documentElement).appendChild(s);}"
                + "s.textContent='.rss-wrapper{padding-bottom:" + padCss + "px !important;}';"
                + "if(window.__rssReportScroll)window.__rssReportScroll();})();";
        if (webView != null) evalJs(webView, js);
        if (incomingWeb != null) evalJs(incomingWeb, js);
    }

    /**
     * v5.6.17: the window is edge-to-edge on every API (transparent status + navigation bars).
     * The title bar surface extends behind the status bar, and the bottom inset is consumed by
     * whichever view sits at the bottom edge: the AI panel (so it reaches the physical bottom
     * edge while its content clears the gesture bar) or the article container when no panel
     * is shown (so the last lines are never hidden by the navigation bar).
     */
    private void setupBottomEdge(View root, final View titleRoot, final View statusBg) {
        RssSystemBars.listen(root, new RssSystemBars.InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                ViewGroup.LayoutParams slp = statusBg.getLayoutParams();
                if (slp.height != top) {
                    slp.height = top;
                    statusBg.setLayoutParams(slp);
                }
                statusBg.setVisibility(top > 0 ? View.VISIBLE : View.GONE);
                ViewGroup.MarginLayoutParams tlp = (ViewGroup.MarginLayoutParams) titleRoot.getLayoutParams();
                if (tlp != null && tlp.topMargin != top) {
                    tlp.topMargin = top;
                    titleRoot.setLayoutParams(tlp);
                }
                if (bottomInset != bottom) {
                    bottomInset = bottom;
                    applyBottomInset();
                }
            }
        });
    }

    private void applyBottomInset() {
        int padH = dp(16);
        if (aiCard != null) {
            // v7.2ai: the card keeps the compact 8dp padding in both states (the expanded
            // extra air lives on the body margins), so only the bottom inset is refreshed.
            aiCard.setPadding(padH, dp(AI_BAR_PAD_V), padH, dp(AI_BAR_PAD_V) + bottomInset);
        }
        // v7.1: with the AI panel the article runs behind the collapsed glass and gets its
        // bottom padding from the page itself (updateAiPad); without it each pane keeps the
        // last lines above the gesture bar while its background fills the edge.
        int padBottom = aiCard == null ? bottomInset : 0;
        if (webContainer != null && webContainer.getPaddingBottom() != padBottom) {
            webContainer.setPadding(0, 0, 0, padBottom);
        }
        if (incomingPage != null && incomingPage.getPaddingBottom() != padBottom) {
            incomingPage.setPadding(0, 0, 0, padBottom);
        }
        if (aiCard != null) {
            updateAiPad(false);
            scheduleFrostRefresh(0L);
        }
    }

    /**
     * v7.1n: soft halo behind the panel copy so the thinner glass veil stays readable over busy
     * (bright / saturated) imagery in both themes: a light glow under dark day-mode text, a
     * dark glow under light night-mode text.
     */
    private void applyAiTextHalo(TextView v) {
        if (v == null) return;
        float d = getResources().getDisplayMetrics().density;
        int c = RssColors.isNight(this) ? 0xa6000000 : 0xa6ffffff;
        v.setShadowLayer(Math.max(1f, 3f * d), 0f, 0f, c);
    }

    private View buildAiCard() {
        aiCard = new LinearLayout(this);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        frostBg = new FrostBg(this);
        aiCard.setBackgroundDrawable(frostBg);
        if (Build.VERSION.SDK_INT >= 21) {
            // v7.1f: no elevation shadow — the panel is invalidated on every scroll frame while
            // the backdrop slides, and a shadow would be re-composited each time
            try {
                // v7.1e: clip the card to a crisp top-rounded outline at full resolution — the
                // blurred snapshot itself is no longer corner-masked at 1/8 scale, which made
                // the rounded corners look soft and fuzzy.
                aiCard.setClipToOutline(true);
                aiCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        int w = view.getWidth(), h = view.getHeight();
                        if (w <= 0 || h <= 0) {
                            outline.setEmpty();
                            return;
                        }
                        float r = dp(14);
                        Path p = new Path();
                        p.addRoundRect(0f, 0f, w, h, new float[]{r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
                        outline.setConvexPath(p);
                    }
                });
            } catch (Throwable ignored) {
            }
        }
        int padH = dp(16);
        int padV = dp(AI_BAR_PAD_V);
        aiCard.setPadding(padH, padV, padH, padV + bottomInset);

        // header row: "AI 总结" + state hint. v5.5.3: the header is also the drag handle
        // (drag it down to collapse the expanded panel) and the toggle button carries the
        // explicit actions (收起 / 点击展开 / 点击重试 / 点击停止).
        // v7.2ah: compact 32dp header keeps the collapsed peek slim (48dp total with padding).
        final LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(AI_BAR_HEADER));
        aiCard.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("AI 总结");
        title.setTextSize(15f);
        title.setTextColor(RssColors.dialogTitle(this));
        title.getPaint().setFakeBoldText(true);
        applyAiTextHalo(title);
        header.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        aiToggle = new TextView(this);
        aiToggle.setTextSize(12.5f);
        aiToggle.setTextColor(RssColors.meta(this));
        applyAiTextHalo(aiToggle);
        aiToggle.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        // v7.2ah: slimmer vertical padding keeps the label comfortably inside the 32dp header
        // (no glyph clipping at the compact bar height).
        aiToggle.setPadding(dp(10), dp(4), dp(4), dp(4));
        aiToggle.setClickable(true);
        aiToggle.setFocusable(true);
        // v7.1g: soft press feedback — the old pressed-state background snapped on and off
        // as a hard grey block. Now the label gently shrinks and dims while held and eases
        // back on release (the click itself still fires normally).
        aiToggle.setBackgroundDrawable(null);
        aiToggle.setOnTouchListener(new View.OnTouchListener() {
            private final DecelerateInterpolator dec = new DecelerateInterpolator();

            private void press(float scale, float alpha, long dur) {
                aiToggle.animate().cancel();
                aiToggle.animate().scaleX(scale).scaleY(scale).alpha(alpha)
                        .setDuration(dur).setInterpolator(dec).start();
            }

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.setPivotX(v.getWidth() - dp(14));
                        v.setPivotY(v.getHeight() * 0.5f);
                        press(0.92f, 0.5f, 90L);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        press(1f, 1f, 220L);
                        break;
                }
                return false;
            }
        });
        aiToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onAiToggleClick();
            }
        });
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpT.leftMargin = dp(10);
        header.addView(aiToggle, lpT);

        // v5.5.3: header gesture — tap expands a collapsed panel, drag down collapses an
        // expanded one. Content (summary text) no longer collapses on tap.
        header.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private boolean dragging;
            private final int slop = dp(10);
            private final int collapseDist = dp(56);

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dy = e.getRawY() - downY;
                        if (aiExpanded && dy > slop) {
                            if (!dragging) {
                                // v7.1j: the card is about to move under the finger — swap the
                                // page's CSS layer for the native snapshot so the glass moves
                                // with the card instead of staying pinned to the page
                                frostUseSnapshot(true);
                            }
                            dragging = true;
                            // follow the finger; the card never moves above its resting place
                            float ty = Math.max(0f, dy);
                            aiCard.setTranslationY(ty);
                            syncAiShadow();
                            // v7.1k: keep the snapshot glued to the article while the card is
                            // dragged (its resting capture is offset back by the translation)
                            if (frostBg != null) frostBg.setContentShift(-ty);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        float dy = e.getRawY() - downY;
                        if (dragging) {
                            if (dy > collapseDist) {
                                collapseAiCard();
                            } else {
                                animateCardToRest(true);
                            }
                        } else if (Math.abs(dy) <= slop) {
                            // a plain tap on the header expands a collapsed panel; it never
                            // collapses an expanded one (that needs 收起 or a drag-down)
                            if (!aiExpanded) {
                                toggleAiCard();
                            }
                        }
                        dragging = false;
                        return true;
                    }
                    case MotionEvent.ACTION_CANCEL:
                        dragging = false;
                        animateCardToRest(true);
                        return true;
                }
                return false;
            }
        });

        // body (hidden while collapsed)
        aiBodyWrap = new LinearLayout(this);
        aiBodyWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpWrap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        // v7.2ai: the body's top / bottom margins carry the expanded panel's extra air (the
        // card padding itself stays at the compact peek in both states).
        lpWrap.topMargin = 0;
        lpWrap.bottomMargin = 0;
        aiCard.addView(aiBodyWrap, lpWrap);

        View line = new View(this);
        line.setBackgroundColor(RssColors.dialogDivider(this));
        aiBodyWrap.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(0.5f * getResources().getDisplayMetrics().density))));

        aiBody = new TextView(this);
        aiBody.setTextSize(14.5f);
        aiBody.setTextColor(RssColors.dialogMessage(this));
        applyAiTextHalo(aiBody);
        aiBody.setLineSpacing(dp(5), 1f);
        aiBody.setPadding(0, dp(10), 0, dp(2));
        aiBody.setTextIsSelectable(true);
        aiBodyWrap.addView(aiBody, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // v5.5.3: the card body is no longer clickable — tapping / selecting the summary text
        // must never collapse the panel. Collapse via the "收起" button or by dragging the
        // panel header down; the collapsed header still expands on tap.
        aiBodyWrap.setVisibility(View.GONE);

        return aiCard;
    }

    private ValueAnimator aiAnim;

    /**
     * v7.2aj: the body height animation that plays when the generated summary replaces the
     * loading copy in an already-open panel (separate from the tap expand / collapse animator
     * so either can interrupt the other cleanly).
     */
    private ValueAnimator aiContentAnim;

    private static final long EXPAND_MS = 420L;
    private static final long COLLAPSE_MS = 340L;
    private static final long SETTLE_OUT_MS = 100L;
    private static final long SETTLE_IN_MS = 320L;

    /** Smooth ease-out curve (fast start, long soft landing) used for the card expand / collapse. */
    private static Interpolator easeOut() {
        if (Build.VERSION.SDK_INT >= 21) {
            return new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        }
        return new DecelerateInterpolator(1.6f);
    }

    /**
     * v7.1g: balanced ease-in-out for the collapse — the old fast-start curve dropped the
     * panel almost instantly and then crawled, which read as a hard snap.
     */
    private static Interpolator easeInOut() {
        if (Build.VERSION.SDK_INT >= 21) {
            return new PathInterpolator(0.4f, 0f, 0.2f, 1f);
        }
        return new AccelerateDecelerateInterpolator();
    }

    /**
     * v7.2aj: soft S-curve for the summary-arrival growth — a gentle start and a long soft
     * landing, so a tall summary unfurls instead of shooting open.
     */
    private static Interpolator easeSettle() {
        if (Build.VERSION.SDK_INT >= 21) {
            return new PathInterpolator(0.25f, 0.1f, 0.25f, 1f);
        }
        return new AccelerateDecelerateInterpolator();
    }

    private void toggleAiCard() {
        if (aiCard == null || aiBodyWrap == null) return;
        boolean expanding = !aiExpanded;
        if (!expanding) {
            collapseAiCard();
            return;
        }
        aiExpanded = true;
        aiCard.setTranslationY(0f);
        syncAiShadow();
        if ("".equals(aiState) || "error".equals(aiState)) {
            requestAiSummary();
        }
        refreshAiCard();
        frostUseSnapshot(true);
        animateAiBody(true);
    }

    /** v5.5.3: collapses the expanded panel (explicit 收起 button or header drag-down). */
    private void collapseAiCard() {
        if (aiCard == null || aiBodyWrap == null || !aiExpanded) return;
        aiExpanded = false;
        frostUseSnapshot(true);
        animateCardToRest(false);
        animateAiBody(false);
        // v7.1g: the label flips to "点击展开" only when the collapse has landed (see
        // finishAiAnim) — flipping it at touch time while the panel was still open looked abrupt.
    }

    private ValueAnimator cardBackAnim;

    /**
     * v7.2ag/v7.2ai: keeps the portrait AI card's 2D shadow glued to the card's live geometry
     * (layout top + drag translation + current height). The shadow View has fixed bounds, so
     * this is a pure drawable update: no relayout, no shadow bitmap rebuild.
     */
    private void syncAiShadow() {
        if (aiShadowDrawable == null || aiCard == null) return;
        aiShadowDrawable.setCardGeometry(aiCard.getTop() + aiCard.getTranslationY(), aiCard.getHeight());
    }

    /**
     * v7.1k: eases the dragged card back to its resting translation while keeping the snapshot
     * glued to the article (contentShift = -translationY), so the glass does not slide over the
     * text during a drag / snap-back / drag-collapse.
     */
    private void animateCardToRest(final boolean liveAfter) {
        if (aiCard == null) return;
        if (cardBackAnim != null) {
            ValueAnimator prev = cardBackAnim;
            cardBackAnim = null;
            prev.cancel();
        }
        aiCard.animate().cancel();
        final float startTy = aiCard.getTranslationY();
        if (Math.abs(startTy) < 0.5f) {
            aiCard.setTranslationY(0f);
            syncAiShadow();
            if (frostBg != null) frostBg.setContentShift(0f);
            if (liveAfter) frostUseLive(false);
            return;
        }
        if (frostBg != null) frostBg.setContentShift(-startTy);
        ValueAnimator anim = ValueAnimator.ofFloat(startTy, 0f);
        anim.setDuration(140L);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float ty = ((Float) a.getAnimatedValue()).floatValue();
                if (aiCard != null) aiCard.setTranslationY(ty);
                syncAiShadow();
                if (frostBg != null) frostBg.setContentShift(-ty);
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (cardBackAnim != a) return;
                cardBackAnim = null;
                if (aiCard != null) aiCard.setTranslationY(0f);
                syncAiShadow();
                if (frostBg != null) frostBg.setContentShift(0f);
                if (liveAfter) frostUseLive(false);
            }
        });
        cardBackAnim = anim;
        anim.start();
    }

    /**
     * v5.5.3: the header's right-hand button. Collapsed: expand. Expanded: 收起 collapses,
     * 点击重试 retries a failed summary, 点击停止 interrupts the in-flight retry loop.
     */
    private void onAiToggleClick() {
        if (aiCard == null || aiBodyWrap == null) return;
        if (!aiExpanded) {
            toggleAiCard();
            return;
        }
        if ("loading".equals(aiState)) {
            cancelAiRetry(true);
            aiExpanded = true;
            settleAiExpandedContent();
            return;
        }
        if ("error".equals(aiState)) {
            if (!aiRequested) requestAiSummary();
            settleAiExpandedContent();
            return;
        }
        collapseAiCard();
    }

    private void cancelAiContentAnim() {
        if (aiContentAnim != null) {
            ValueAnimator a = aiContentAnim;
            aiContentAnim = null;
            a.removeAllListeners();
            a.cancel();
        }
    }

    /**
     * v7.2aj: a new copy arrived (summary / retry status / error) while the panel is already
     * open. Instead of swapping the loading text and letting the card jump to the new height
     * in a single frame, the old copy fades out briefly, then the new copy is applied, the
     * card grows / shrinks on a gentle S-curve and the new text fades and settles into place.
     * A tap-expand still in flight simply re-targets its height; collapse / article switch
     * cancels this cleanly.
     */
    private void settleAiExpandedContent() {
        final View body = aiBodyWrap;
        if (body == null || aiCard == null || aiBody == null || aiToggle == null) {
            refreshAiCard();
            return;
        }
        if (!aiExpanded || body.getVisibility() != View.VISIBLE || aiCard.getHeight() <= 0) {
            refreshAiCard();
            return;
        }
        if (aiAnim != null) {
            // the tap expand is still running: apply the new copy and let the running expand
            // re-measure its target from the live values (no cut, no end snap)
            refreshAiCard();
            animateAiBody(true);
            return;
        }
        cancelAiContentAnim();
        final int fromH = Math.max(1, body.getHeight());
        // Probe the new copy once to learn its real height and whether anything changed,
        // then put the old copy back for the fade-out beat.
        final CharSequence oldBody = aiBody.getText() == null ? "" : aiBody.getText();
        final int oldColor = aiBody.getCurrentTextColor();
        final CharSequence oldToggle = aiToggle.getText() == null ? "" : aiToggle.getText();
        refreshAiCard();
        final CharSequence newBody = aiBody.getText() == null ? "" : aiBody.getText();
        final CharSequence newToggle = aiToggle.getText() == null ? "" : aiToggle.getText();
        final int targetH = Math.max(1, measureWrapHeight(body, Math.max(1, bodyWidth())));
        if (TextUtils.equals(oldBody, newBody) && TextUtils.equals(oldToggle, newToggle)
                && Math.abs(targetH - fromH) < dp(2)) {
            settleAiBodyRest();
            return;
        }
        if (oldBody.length() > 0 && body.getAlpha() > 0.05f) {
            aiBody.setText(oldBody);
            aiBody.setTextColor(oldColor);
            aiToggle.setText(oldToggle);
            final float startA = body.getAlpha();
            ValueAnimator out = ValueAnimator.ofFloat(startA, 0f);
            out.setDuration(SETTLE_OUT_MS);
            out.setInterpolator(new DecelerateInterpolator(1.4f));
            out.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    body.setAlpha((Float) a.getAnimatedValue());
                }
            });
            out.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator a) {
                    if (aiContentAnim != a) return;
                    aiContentAnim = null;
                    growAiContent(fromH);
                }
            });
            aiContentAnim = out;
            out.start();
            return;
        }
        growAiContent(fromH);
    }

    /** v7.2aj: the card smoothly takes its new content height and the new copy fades in. */
    private void growAiContent(final int fromH) {
        final View body = aiBodyWrap;
        if (body == null || aiCard == null || aiBody == null || !aiExpanded) return;
        if (body.getVisibility() != View.VISIBLE || aiAnim != null) {
            refreshAiCard();
            return;
        }
        refreshAiCard();
        final int toH = Math.max(1, measureWrapHeight(body, Math.max(1, bodyWidth())));
        if (Math.abs(toH - fromH) < dp(2)) {
            settleAiBodyRest();
            return;
        }
        // the live CSS layer cannot follow a per-frame height change: the native snapshot
        // (captured at the new expanded height) covers the growth, then the layout listener
        // re-arms the live layer once the panel has landed
        frostUseSnapshot(true);
        ViewGroup.LayoutParams lp = body.getLayoutParams();
        if (lp != null && lp.height != fromH) {
            lp.height = fromH;
            body.requestLayout();
        }
        final float lift = dp(5);
        body.setAlpha(0f);
        body.setTranslationY(lift);
        final int from = fromH, to = toH;
        ValueAnimator in = ValueAnimator.ofFloat(0f, 1f);
        aiContentAnim = in;
        in.setDuration(SETTLE_IN_MS);
        in.setInterpolator(easeSettle());
        in.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                int h = from + Math.round((to - from) * f);
                ViewGroup.LayoutParams l = body.getLayoutParams();
                if (l != null && l.height != h) {
                    l.height = h;
                    body.requestLayout();
                }
                body.setAlpha(Math.min(1f, f * 1.15f));
                body.setTranslationY(lift * (1f - f));
            }
        });
        in.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (aiContentAnim != a) return;
                aiContentAnim = null;
                if (body != aiBodyWrap || aiCard == null) return;
                settleAiBodyRest();
                if (!frostCssSupported) scheduleFrostRefresh(0L);
            }
        });
        in.start();
    }

    /** v7.2aj: lands the body back on WRAP_CONTENT at full opacity with no leftover offset. */
    private void settleAiBodyRest() {
        if (aiBodyWrap == null) return;
        ViewGroup.LayoutParams lp = aiBodyWrap.getLayoutParams();
        if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            aiBodyWrap.requestLayout();
        }
        aiBodyWrap.setAlpha(1f);
        aiBodyWrap.setTranslationY(0f);
        syncAiShadow();
    }

    /**
     * v4.5: one continuous, interruptible height animation for both directions. Reversing
     * mid-flight continues from the current height (no jump), the card grows / shrinks from
     * its header edge while the content fades and slides into place with a soft ease-out.
     */
    private void animateAiBody(final boolean expand) {
        final View body = aiBodyWrap;
        if (body == null) return;
        cancelAiContentAnim();
        if (aiAnim != null) {
            // v4.5: detach before cancelling so the old animation's onAnimationEnd does not
            // snap the view to its end state; the reversed run continues from the live values.
            ValueAnimator prev = aiAnim;
            aiAnim = null;
            prev.cancel();
        }
        final int startH;
        final int endH;
        final float startAlpha;
        final int startMargin;
        final int endMargin = dp(AI_EXP_PAD_V);
        final int startBottom;
        final int endBottom = expand ? dp(AI_EXP_PAD_V - AI_BAR_PAD_V) : 0;
        if (expand) {
            body.setVisibility(View.VISIBLE);
            int cur = body.getHeight();
            if (cur > 0 && body.getLayoutParams().height > 0) {
                startH = cur;
                startAlpha = body.getAlpha();
                startMargin = topMarginOf(body);
                startBottom = bottomMarginOf(body);
            } else {
                startH = 0;
                startAlpha = 0f;
                startMargin = 0;
                startBottom = 0;
                body.setAlpha(0f);
                body.setTranslationY(dp(12));
                body.getLayoutParams().height = 0;
                setTopMargin(body, 0);
                setBottomMargin(body, 0);
                body.requestLayout();
            }
            endH = measureWrapHeight(body, bodyWidth());
        } else {
            startH = Math.max(1, body.getHeight());
            startAlpha = body.getAlpha();
            startMargin = topMarginOf(body);
            startBottom = bottomMarginOf(body);
            endH = 0;
        }
        final float slide = dp(12);
        final float startSlide = body.getTranslationY();
        final float endSlide = expand ? 0f : slide * 0.6f;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(expand ? EXPAND_MS : COLLAPSE_MS);
        anim.setInterpolator(expand ? easeOut() : easeInOut());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = ((Float) a.getAnimatedValue()).floatValue();
                int h = startH + Math.round((endH - startH) * f);
                // v7.1g: animate the body's top margin together with its height — leaving
                // the gap out of the animation made the panel snap ~9dp at the very end
                // of a collapse (and at the start of an expand).
                int m = startMargin + Math.round(((expand ? endMargin : 0) - startMargin) * f);
                // v7.2ai: the expanded panel's bottom air rides on the body's bottom margin
                // too, so the card padding never changes during the animation (the whole
                // resize is one height / margin / alpha / translation update per frame).
                int bm = startBottom + Math.round((endBottom - startBottom) * f);
                ViewGroup.LayoutParams lp = body.getLayoutParams();
                boolean changed = false;
                if (lp.height != h) {
                    lp.height = h;
                    changed = true;
                }
                if (topMarginOf(body) != m) {
                    setTopMargin(body, m);
                    changed = true;
                }
                if (bottomMarginOf(body) != bm) {
                    setBottomMargin(body, bm);
                    changed = true;
                }
                if (changed) body.requestLayout();
                float alpha = startAlpha + ((expand ? 1f : 0f) - startAlpha) * f;
                body.setAlpha(expand ? Math.min(1f, alpha * 1.12f) : alpha);
                body.setTranslationY(startSlide + (endSlide - startSlide) * f);
                if (frostBg != null) frostBg.setSolid(expand ? f : 1f - f);
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (aiAnim == animation) {
                    aiAnim = null;
                    // v4.5: the final state is always the requested direction, even when the
                    // animation was cancelled midway by an opposite tap.
                    finishAiAnim(expand);
                }
            }
        });
        aiAnim = anim;
        anim.start();
    }

    private static int topMarginOf(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        return lp instanceof ViewGroup.MarginLayoutParams ? ((ViewGroup.MarginLayoutParams) lp).topMargin : 0;
    }

    private static void setTopMargin(View v, int m) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) ((ViewGroup.MarginLayoutParams) lp).topMargin = m;
    }

    private static int bottomMarginOf(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        return lp instanceof ViewGroup.MarginLayoutParams ? ((ViewGroup.MarginLayoutParams) lp).bottomMargin : 0;
    }

    private static void setBottomMargin(View v, int m) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) ((ViewGroup.MarginLayoutParams) lp).bottomMargin = m;
    }

    private void finishAiAnim(boolean expand) {
        if (aiBodyWrap == null) return;
        aiBodyWrap.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        setTopMargin(aiBodyWrap, expand ? dp(AI_EXP_PAD_V) : 0);
        setBottomMargin(aiBodyWrap, expand ? dp(AI_EXP_PAD_V - AI_BAR_PAD_V) : 0);
        aiBodyWrap.setAlpha(1f);
        aiBodyWrap.setTranslationY(0f);
        if (!expand) aiBodyWrap.setVisibility(View.GONE);
        aiBodyWrap.requestLayout();
        // v7.2ai: the card padding never changes (compact peek in both states) — the expanded
        // extra air already lives on the body's margins, so no padding relayout is needed here.
        if (frostBg != null) frostBg.setSolid(expand ? 1f : 0f);
        // v7.1g: the 收起 label flips to 点击展开 once the collapse has landed
        if (!expand) refreshAiCard();
        // v7.1e: both states are frosted glass — capture a backdrop matching the final height
        // v7.1m: with the live CSS layer available the snapshot taken when the animation
        // started already spans the expanded height and is aligned with the article, so the
        // end-of-animation capture (plus the 220 ms cross-fade it kicked off) only added a
        // software WebView draw and a visible shimmer right as the panel landed. Hand the
        // backdrop straight back to the CSS layer instead (layout listener -> frostUseLive).
        if (!frostCssSupported) scheduleFrostRefresh(0L);
    }

    private int bodyWidth() {
        int w = aiCard == null ? 0 : aiCard.getWidth() - aiCard.getPaddingLeft() - aiCard.getPaddingRight();
        // v7.2ac: before the first layout, mirror the card occupying the screen minus its
        // 20dp side insets and the 16dp inner padding on both sides (72dp total).
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels - dp(72);
        return w;
    }

    private int measureWrapHeight(View body, int width) {
        try {
            int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            body.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, width), View.MeasureSpec.EXACTLY), unspecified);
            return Math.max(1, body.getMeasuredHeight());
        } catch (Throwable t) {
            return dp(80);
        }
    }

    /**
     * v5.6.30: when the page switches to a neighbour, the AI card starts from that article's
     * own persisted summary (or collapsed empty) — never the previous article's state.
     */
    private void resetAiForArticle(String cachedAi) {
        aiGen++;
        cancelAiContentAnim();
        if (aiAnim != null) {
            aiAnim.cancel();
            aiAnim = null;
        }
        if (cardBackAnim != null) {
            ValueAnimator cb = cardBackAnim;
            cardBackAnim = null;
            cb.cancel();
        }
        if (aiReq != null) {
            aiReq.cancel();
            aiReq = null;
        }
        aiRequested = false;
        aiExpanded = false;
        aiAttempt = 0;
        aiLastError = "";
        aiError = "";
        if (aiBodyWrap != null) {
            aiBodyWrap.setVisibility(View.GONE);
            aiBodyWrap.setAlpha(1f);
            aiBodyWrap.setTranslationY(0f);
            ViewGroup.LayoutParams lp = aiBodyWrap.getLayoutParams();
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ((ViewGroup.MarginLayoutParams) lp).topMargin = 0;
                    ((ViewGroup.MarginLayoutParams) lp).bottomMargin = 0;
                }
                aiBodyWrap.setLayoutParams(lp);
            }
        }
        if (aiCard != null) {
            aiCard.setTranslationY(0f);
            // v7.2ah: a freshly opened / switched article always starts with the compact peek.
            aiCard.setPadding(dp(16), dp(AI_BAR_PAD_V), dp(16), dp(AI_BAR_PAD_V) + bottomInset);
            syncAiShadow();
        }
        frostCaptureScrollY = 0;
        if (frostBg != null) {
            frostBg.setSolid(0f);
            frostBg.setContentShift(0f);
        }
        if (cachedAi != null && cachedAi.length() > 0) {
            aiSummary = cachedAi;
            aiState = "done";
        } else {
            aiSummary = "";
            aiState = "";
        }
    }

    private void requestAiSummary() {
        if (aiRequested) return;
        aiRequested = true;
        aiAttempt = 0;
        aiLastError = "";
        aiMaxAttempts = RssAi.MAX_ATTEMPTS;
        if (!RssAi.isConfigured(this)) {
            aiRequested = false;
            aiState = "error";
            aiError = "请先在设置中配置 AI 接口与 API Key";
            return;
        }
        aiState = "loading";
        aiError = "";
        final String title = item == null ? "" : item.title;
        final String plain = aiPlain;
        final String reqKey = loadedArticleKey;
        final int reqGen = ++aiGen;
        // v4.5: automatic multi-round retry when the model fails or returns nothing usable;
        // tapping the card (or leaving the page) interrupts the loop.
        aiReq = RssAi.summarize(this, title, plain, new RssAi.RetryCallback() {
            @Override
            public void onAttempt(int attempt, int maxAttempts, String lastError) {
                if (isFinishing() || isDestroyed()) return;
                // v5.6.30: a late retry from a previous article must not touch the new card
                if (reqGen != aiGen || reqKey == null || !reqKey.equals(loadedArticleKey)) return;
                aiAttempt = attempt;
                aiMaxAttempts = maxAttempts;
                if (lastError != null) aiLastError = lastError;
                aiState = "loading";
                if (aiExpanded) settleAiExpandedContent(); else refreshAiCard();
            }

            @Override
            public void onResult(String summary, String error, boolean cancelled, int attempts) {
                if (isFinishing() || isDestroyed()) return;
                if (reqGen != aiGen || reqKey == null || !reqKey.equals(loadedArticleKey)) return;
                aiReq = null;
                aiRequested = false;
                if (summary != null && summary.length() > 0) {
                    aiState = "done";
                    aiSummary = summary.trim();
                    aiError = "";
                    aiLastError = "";
                    persistAiSummary(aiSummary);
                } else {
                    aiState = "error";
                    aiError = error == null ? "" : error;
                }
                if (aiExpanded) settleAiExpandedContent(); else refreshAiCard();
            }
        });
    }

    /** v4.5: interrupts the in-flight request / retry loop. */
    private void cancelAiRetry(boolean manual) {
        RssAi.Request r = aiReq;
        aiReq = null;
        if (r != null) r.cancel();
        aiRequested = false;
        if ("loading".equals(aiState)) {
            aiState = "error";
            aiError = manual ? "已停止自动重试" : "已停止自动重试";
            if (manual) Toast.makeText(this, "已停止重试", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshAiCard() {
        if (aiCard == null) return;
        boolean loading = "loading".equals(aiState);
        String loadingText = aiAttempt > 1
                ? "正在总结…（第 " + aiAttempt + "/" + aiMaxAttempts + " 次尝试）"
                : "正在总结…";
        if (!aiExpanded) {
            if (loading) {
                aiToggle.setText(loadingText);
            } else if ("done".equals(aiState)) {
                aiToggle.setText("已生成 · 点击展开");
            } else if ("error".equals(aiState)) {
                aiToggle.setText("点击重试");
            } else {
                aiToggle.setText("点击展开");
            }
            return;
        }
        if (loading) {
            aiToggle.setText(aiAttempt > 1 ? loadingText + " · 停止" : "正在总结… · 停止");
            aiBody.setTextColor(RssColors.meta(this));
            StringBuilder sb = new StringBuilder();
            if (aiAttempt > 1) {
                sb.append("第 ").append(aiAttempt).append("/").append(aiMaxAttempts).append(" 次尝试…");
                if (!TextUtils.isEmpty(aiLastError)) {
                    sb.append("\n上次失败：").append(aiLastError);
                }
                sb.append("\n点击右上角「停止」可停止自动重试。");
            } else {
                sb.append("正在生成摘要，请稍候…\n点击右上角「停止」可停止自动重试。");
            }
            aiBody.setText(sb.toString());
        } else if ("error".equals(aiState)) {
            aiToggle.setText("点击重试");
            aiBody.setTextColor(RssColors.error(this));
            aiBody.setText(TextUtils.isEmpty(aiError) ? "AI 总结失败，请稍后重试" : aiError);
        } else if ("done".equals(aiState)) {
            aiToggle.setText("收起");
            aiBody.setTextColor(RssColors.dialogMessage(this));
            aiBody.setText(aiSummary);
        } else {
            aiToggle.setText("点击展开");
        }
    }

    /** v4.7: strips "email (Name)" / "Name <email>" wrappers down to the bare author name. */
    static String cleanAuthor(String str) {
        if (str == null) return "";
        String s = str.replace((char) 160, ' ').trim();
        if (s.length() == 0) return "";
        int lp = s.lastIndexOf('(');
        int rp = s.lastIndexOf(')');
        if (lp > 0 && rp == s.length() - 1 && rp > lp + 1) {
            String inner = s.substring(lp + 1, rp).trim();
            if (inner.length() > 0) return inner;
            return s;
        }
        int lt = s.lastIndexOf('<');
        int gt = s.lastIndexOf('>');
        if (lt > 0 && gt == s.length() - 1 && gt > lt + 1) {
            return s.substring(0, lt).trim();
        }
        return s;
    }

    /**
     * v4.7/v7.2s: images are fetched through the shared proxy so they carry a Referer of the
     * article's site and a browser-like User-Agent (several CDNs reject hotlink requests with
     * 403, which made pictures in those feeds fail to load).
     */
    public WebResourceResponse intercept(String str, Map<String, String> map) throws Throwable {
        return interceptFor(item, str, map);
    }

    /** v5.6.30: same image interception for a given article (preview uses its own referer). */
    private WebResourceResponse interceptFor(RssItem target, String str, Map<String, String> map) throws Throwable {
        return RssImageProxy.fetch(getApplicationContext(), target, str, map);
    }

    // ---- v5.6.30/v5.6.31: article hand-off (pull down at top = 上一篇, pull up at bottom = 下一篇) ----

    /**
     * FrameLayout that lets the article's WebView scroll normally until the finger pulls
     * outward at the very top / bottom; from there it takes over and rolls the neighbour
     * page in with the finger (1:1, no overshoot). A single quiet capsule at the top
     * ("进入上一篇 / 进入下一篇", or the edge notice) is the only transition marker.
     */
    private final class PagerStage extends FrameLayout {
        PagerStage(Context context) {
            super(context);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            return stageIntercept(ev);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            return stageTouch(ev);
        }
    }

    /** JS bridge for one WebView; reports from the hidden staging page are ignored. */
    public final class ScrollBridge {
        private final WebView owner;

        ScrollBridge(WebView owner) {
            this.owner = owner;
        }

        @JavascriptInterface
        public void update(int y, int max) {
            onPageScrollReported(owner, y, max);
        }

        /** v5.6.47: a failed translation block was tapped; retry the failed paragraphs. */
        @JavascriptInterface
        public void retryTranslate(int idx) {
            onRetryTranslateRequested(owner, idx);
        }

        /** v7.1j: reports whether the page's WebView supports CSS backdrop-filter. */
        @JavascriptInterface
        public void frostSupport(boolean ok) {
            onFrostSupportReported(owner, ok);
        }

        /** v7.1n: the page has painted a frame with the live frosted layer on screen. */
        @JavascriptInterface
        public void frostReady() {
            onFrostReadyReported(owner);
        }

        /** v7.2aw: an in-article video card was tapped; opens the in-app player. */
        @JavascriptInterface
        public void playVideo(final String url, final String poster, final String label, final String kind) {
            if (owner == null || owner != webView) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    RssVideoActivity.open(RssArticleActivity.this, url, poster, label, kind,
                            item != null ? item.title : "");
                }
            });
        }

        /**
         * v7.2ay: a gcores video card asked for inline playback. Fetches the Aliyun VOD vid and
         * play-auth on a background thread, then hands the credentials back to the page script
         * (which embeds the official H5 player inside the card) or reports failure so the page
         * falls back to the fullscreen player.
         */
        @JavascriptInterface
        public void resolveGcores(final String url, final String token) {
            if (owner == null || owner != webView) return;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final String json = RssGcores.inlineAuth(url);
                    final String tok = token == null ? "" : token;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed() || webView == null) return;
                            String js = "window.RssVideoInline&&window.RssVideoInline."
                                    + (json != null && json.length() > 0
                                    ? "resolve(" + org.json.JSONObject.quote(tok) + ","
                                    + org.json.JSONObject.quote(json) + ")"
                                    : "fail(" + org.json.JSONObject.quote(tok) + ")") + ";";
                            try {
                                if (Build.VERSION.SDK_INT >= 19) webView.evaluateJavascript(js, null);
                                else webView.loadUrl("javascript:" + js);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
            }, "rss-gcores-inline").start();
        }
    }

    /**
     * v5.6.47: bridge callback for tapping a failed translation block (arrives on the JS bridge
     * thread). Reports from a hidden staging page are ignored; the retry runs on the UI thread.
     */
    private void onRetryTranslateRequested(WebView owner, final int idx) {
        if (owner == null || owner != webView) return;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                retryFailedTranslation(idx);
            }
        });
    }

    /**
     * v5.6.47: retries only the paragraphs that are still missing (i.e. failed) — paragraphs
     * already translated stay untouched. Ignores taps on blocks that are not failed and taps
     * while another translation / retry request is already running.
     */
    private void retryFailedTranslation(int idx) {
        if (!trOn || trBusy || trReq != null || pageLoading) return;
        if (idx < 0 || idx >= trParas.size()) return;
        String done = trMap.get(idx);
        if (done != null && done.trim().length() > 0) return;
        if (!RssAi.isTranslateConfigured(this)) {
            Toast.makeText(this, "请先在设置中配置 AI 翻译", Toast.LENGTH_SHORT).show();
            return;
        }
        startTranslate();
    }

    private void onPageScrollReported(WebView owner, int y, int max) {
        if (owner == null || owner != webView) return;
        if (y < 0) y = 0;
        if (max < 0) max = 0;
        pageScrollY = y;
        pageMaxScroll = max;
        pageScrollKnown = true;
        if (promotePending || pagerDir != 0 || pagerAnim != null) return;
        if (!scrollCheckPending.compareAndSet(false, true)) return;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                scrollCheckPending.set(false);
                if (isFinishing() || isDestroyed()) return;
                // v7.1j: with CSS backdrop-filter support the page's frosted layer tracks the
                // scroll on the GPU by itself — the UI thread does nothing while the finger
                // moves (no capture, no shader shift, no card invalidation). The fallback for
                // older WebViews slides the native snapshot and refreshes it once scroll settles.
                // v7.1o: right after a panel transition the native snapshot still covers the
                // glass; scrolling glues it to the article (contentShift) and hands it over to
                // the live layer with a fade while the content is moving — never at rest.
                if (frostBg != null && aiCard != null) {
                    float density = getResources().getDisplayMetrics().density;
                    int deltaCss = pageScrollY - frostCaptureScrollY;
                    if (!frostCssSupported) {
                        frostBg.setContentShift(-deltaCss * density);
                        scheduleFrostSettleRefresh();
                    } else if (frostBg.snapshotCovers()) {
                        frostBg.setContentShift(-deltaCss * density);
                        frostUseLive(true);
                    }
                    scheduleFrostWarm();
                }
                // v5.6.31: debounced — stage the neighbour only after scrolling settles, so
                // building / loading the hidden page never lands on a visible scroll frame.
                schedulePreviewRefresh(150L);
            }
        });
    }

    private void evalJs(String js) {
        evalJs(webView, js);
    }

    private void evalJs(WebView wv, String js) {
        if (wv == null || js == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 19) wv.evaluateJavascript(js, null);
            else wv.loadUrl("javascript:" + js);
        } catch (Throwable ignored) {
        }
    }

    /** v7.2at: scrolls the freshly loaded page to the reading progress carried on launch. */
    private void applyStartProgress() {
        if (startProgress < 0f || webView == null) return;
        if (android.os.SystemClock.uptimeMillis() > startProgressDeadline) {
            startProgress = -1f;
            return;
        }
        final float p = startProgress;
        if (p <= 0.001f) {
            startProgress = -1f;
            return;
        }
        final String js = "(function(){try{var d=document.documentElement||document.body;"
                + "var m=Math.max(0,((d&&d.scrollHeight)||0)-(window.innerHeight||0));"
                + "window.scrollTo(0,Math.round(m*" + p + "));"
                + "if(window.__rssReportScroll)window.__rssReportScroll();}catch(e){}})();";
        evalJs(webView, js);
        uiHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (webView == null || isFinishing()) return;
                if (android.os.SystemClock.uptimeMillis() > startProgressDeadline) return;
                evalJs(webView, js);
            }
        }, 300L);
    }

    private void onMainPagePainted() {
        if (rotFadePending) {
            rotFadePending = false;
            if (webView != null) {
                webView.animate().cancel();
                webView.animate().alpha(1f).setDuration(180L).start();
            }
        }
        evalJs("if(window.__rssReportScroll)window.__rssReportScroll();");
        updateAiPad(true);
        if (frostCssSupported) {
            frostUseLive(true);
            scheduleFrostWarm();
        } else {
            scheduleFrostRefresh(120L);
        }
        schedulePreviewRefresh(320L);
    }

    private final Runnable previewRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            previewRefreshPosted = false;
            long wait = previewNotBefore - SystemClock.uptimeMillis();
            if (wait > 0) {
                previewRefreshPosted = true;
                uiHandler.postDelayed(this, wait);
                return;
            }
            refreshPreviewForScroll();
        }
    };

    /** v5.6.31: schedules staging of the hidden neighbour after a quiet window. */
    private void schedulePreviewRefresh(long delayMs) {
        if (stage == null) return;
        long when = SystemClock.uptimeMillis() + Math.max(0L, delayMs);
        if (when > previewNotBefore) previewNotBefore = when;
        if (previewRefreshPosted) return;
        previewRefreshPosted = true;
        uiHandler.postDelayed(previewRefreshRunnable,
                Math.max(0L, previewNotBefore - SystemClock.uptimeMillis()));
    }

    private void cancelPreviewRefresh() {
        previewRefreshPosted = false;
        uiHandler.removeCallbacks(previewRefreshRunnable);
    }

    private int stageHeight() {
        int h = stage == null ? 0 : stage.getHeight();
        if (h <= 0) h = getResources().getDisplayMetrics().heightPixels;
        return Math.max(1, h);
    }

    private boolean isAtTop() {
        return !pageScrollKnown || pageScrollY <= 2;
    }

    private boolean isAtBottom() {
        return pageScrollKnown && (pageMaxScroll <= 0 || pageScrollY >= pageMaxScroll - 2);
    }

    /** Chooses / refreshes the hidden neighbour preview for the current scroll position. */
    private void refreshPreviewForScroll() {
        if (promotePending || pagerDir != 0 || pagerAnim != null) return;
        if (!loaded || item == null || stage == null || webView == null) return;
        if (neighborsForId != item.id) return;
        int dir = RssArticleNav.previewDirection(pageScrollKnown, pageScrollY, pageMaxScroll,
                stageHeight(), prevItem != null, nextItem != null, incomingDir);
        if (dir == 0) return;
        RssItem target = dir == RssArticleNav.DIR_PREV ? prevItem : nextItem;
        if (target == null) return;
        prepareIncoming(target, dir);
    }

    /**
     * v5.6.36: a PREVIOUS-article preview is stacked ABOVE the current page, so the part of it
     * that meets the seam is its END (footer + bottom padding), never a cut mid-article line.
     * The staged document is therefore pinned to the bottom of its own scroll range: on load,
     * on every layout growth (lazy images / fonts), and it may be released via
     * {@code __rssPinBottomStop()} as soon as the page is promoted to the active role.
     */
    private static final String PIN_BOTTOM_SCRIPT =
            "<script>(function(){var st=window.__rssPinBottomState;" +
            "if(!st){st=window.__rssPinBottomState={on:true,hooked:false};}" +
            "st.on=true;" +
            "function pin(){if(!st.on||!st.pin)return;try{" +
            "var d=document.documentElement,b=document.body;" +
            "var sh=Math.max(d?d.scrollHeight:0,b?b.scrollHeight:0);" +
            "window.scrollTo(0,sh);}catch(e){}}" +
            "st.pin=pin;window.__rssPinBottom=pin;" +
            "window.__rssPinBottomStop=function(){st.on=false;};" +
            "if(!st.hooked){st.hooked=true;" +
            "window.addEventListener('load',pin,true);document.addEventListener('load',pin,true);" +
            "window.addEventListener('resize',pin,false);" +
            "window.addEventListener('scroll',pin,{passive:true});" +
            "if(window.ResizeObserver){try{new ResizeObserver(pin).observe(document.documentElement);}catch(e){}}}" +
            "pin();if(window.requestAnimationFrame)requestAnimationFrame(pin);" +
            "setTimeout(pin,60);setTimeout(pin,220);})();</script>";

    /** Injects the PREV-preview bottom pin before {@code </body>}. */
    private static String withBottomPin(String html) {
        if (html == null) return null;
        int i = html.lastIndexOf("</body>");
        if (i < 0) return html + PIN_BOTTOM_SCRIPT;
        return html.substring(0, i) + PIN_BOTTOM_SCRIPT + html.substring(i);
    }

    /**
     * v5.6.31: renders {@code target} into the hidden staging pane (identical WebView and
     * full reader HTML, its own neighbours resolved in the same list scope). A no-op when
     * that article is already staged.
     */
    private void prepareIncoming(final RssItem target, int dir) {
        if (target == null || dir == 0) return;
        String key = articleKey(target) + "|" + renderedSignature();
        if (key.equals(incomingKey) && incomingItem != null && incomingItem.id == target.id) {
            incomingDir = dir;
            // v5.6.36: same article re-used for PREV — make sure its end is at the seam
            if (dir == RssArticleNav.DIR_PREV && incomingReady) {
                evalJs(incomingWeb, "window.__rssPinBottom&&window.__rssPinBottom();");
            }
            return;
        }
        ensureIncomingPage();
        if (incomingPage == null || incomingWeb == null) return;
        final int gen = ++incomingGen;
        incomingItem = target;
        incomingDir = dir;
        incomingKey = key;
        incomingRendered = null;
        incomingReady = false;
        incomingLoaderVisible = true;
        int H = stageHeight();
        incomingPage.setVisibility(View.INVISIBLE);
        incomingPage.setTranslationY(dir == RssArticleNav.DIR_PREV ? -H : H);
        showIncomingLoader();
        final String font = RssPrefs.articleFontClass(this);
        final String sig = renderedSignature();
        final String cat = scopeCategory;
        final String kw = scopeKeyword;
        final int filter = scopeFilter;
        new Thread(new Runnable() {
            @Override
            public void run() {
                Rendered r;
                try {
                    RssStore store = RssStore.get(RssArticleActivity.this.getApplicationContext());
                    RssItem p = null;
                    RssItem n = null;
                    if (target.id > 0) {
                        // v5.6.41: same captured sequence as the active page (stable path)
                        p = resolveNeighbor(store, target, cat, kw, filter, true);
                        n = resolveNeighbor(store, target, cat, kw, filter, false);
                    }
                    r = renderArticle(target, target.content == null ? "" : target.content,
                            font, sig, true, p, n);
                } catch (Throwable t) {
                    r = null;
                }
                final Rendered out = r;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != incomingGen || isFinishing() || isDestroyed()) return;
                        if (out == null || incomingWeb == null) {
                            // staging failed: a later pass retries; a pending commit falls back
                            incomingKey = "";
                            incomingItem = null;
                            incomingRendered = null;
                            incomingReady = false;
                            if (promotePending) fallbackPromote();
                            return;
                        }
                        incomingRendered = out;
                        // v5.6.36: PREV previews show the previous article's ending at the seam
                        loadPageInto(incomingWeb, target,
                                dir == RssArticleNav.DIR_PREV ? withBottomPin(out.html) : out.html,
                                gen);
                    }
                });
            }
        }, "rss-article-preview").start();
    }

    /** Lazily creates the staging pane (identical to the active pane) below the stage overlays. */
    private void ensureIncomingPage() {
        if (incomingPage != null || stage == null) return;
        PagePane staging = createPagePane();
        incomingPage = staging.box;
        incomingWeb = staging.web;
        incomingLoading = staging.loader;
        incomingLoading.setAlpha(0f);
        incomingLoading.setVisibility(View.GONE);
        incomingPage.setVisibility(View.INVISIBLE);
        int pad = webContainer == null ? 0 : webContainer.getPaddingBottom();
        incomingPage.setPadding(0, 0, 0, pad);
        stage.addView(incomingPage, 1, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Drops the staged neighbour (typography / theme changed); it is rebuilt after idle. */
    private void invalidateStaging() {
        incomingGen++;
        incomingItem = null;
        incomingRendered = null;
        incomingReady = false;
        incomingKey = "";
        if (incomingPage != null) {
            incomingPage.setVisibility(View.INVISIBLE);
        }
    }

    /**
     * v5.6.38: the capsule carries the same soft ambient halo as the settings cards
     * (see RssSettingsActivity.CardBox). The view reserves HALO_PAD dp on every side,
     * paints the pill inset inside that box and renders the pill's blurred silhouette
     * once into a half-resolution ARGB bitmap on a software canvas (where setShadowLayer
     * works), then draws it at full size underneath the pill. Because the halo lives
     * inside the view bounds, the pill's visual position and size are unchanged; only
     * the layout margins shrink by HALO_PAD so the pill still starts in the same slot.
     */
    private final class CapsuleHint extends TextView {
        static final int HALO_PAD = 12;      // dp reserved around the pill for the halo
        private static final int HALO_BLUR = 12;        // same soft halo as the settings cards
        private static final int HALO_DY = 2;           // slight downward bias
        private static final int HALO_LIGHT = 0x0f000000; // 6% black (light)
        private static final int HALO_DARK = 0x40000000;  // 25% black (night)

        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF haloRect = new RectF();
        private final float radius;
        private final float haloPad;
        private final int surfaceColor;
        private final int shadowColor;
        private final float blur;
        private final float drop;
        private Bitmap haloCache;
        private int cacheW, cacheH;

        CapsuleHint(Context ctx) {
            super(ctx);
            radius = dp(16);
            haloPad = dp(HALO_PAD);
            surfaceColor = RssColors.panelBg(ctx);
            shadowColor = RssColors.isNight(ctx) ? HALO_DARK : HALO_LIGHT;
            blur = dp(HALO_BLUR);
            drop = dp(HALO_DY);
        }

        private Bitmap buildHalo(int w, int h) {
            float s = 0.5f;
            int bw = Math.max(1, (int) Math.ceil(w * s));
            int bh = Math.max(1, (int) Math.ceil(h * s));
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.scale(bw / (float) w, bh / (float) h);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(surfaceColor);
            // v5.6.41: software Canvas — setShadowLayer works on every API level, so no 21 guard.
            p.setShadowLayer(blur, 0f, drop, shadowColor);
            haloRect.set(haloPad, haloPad, w - haloPad, h - haloPad);
            float r = Math.min(radius, Math.min(w - haloPad * 2f, h - haloPad * 2f) / 2f);
            c.drawRoundRect(haloRect, r, r, p);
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
        public void draw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w > 0 && h > 0) {
                if (haloCache == null || cacheW != w || cacheH != h) {
                    if (haloCache != null) haloCache.recycle();
                    haloCache = buildHalo(w, h);
                    cacheW = w;
                    cacheH = h;
                }
                canvas.drawBitmap(haloCache, null, new RectF(0, 0, w, h), haloPaint);
            }
            super.draw(canvas);
        }
    }

    private android.graphics.drawable.Drawable hintBg() {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(16));
        gd.setColor(RssColors.panelBg(this));
        gd.setStroke(Math.max(1, Math.round(0.5f * getResources().getDisplayMetrics().density)),
                RssColors.divider(this));
        return gd;
    }

    // ---- v5.6.32: unified capsule hint (hand-off indicator + edge notice) ----

    /**
     * v5.6.32: the single quiet capsule. It replaces the former edge-only hint and the
     * dedicated buffer strip: one pill, same surface as the reader chrome, used for
     * "进入上一篇 / 进入下一篇" while dragging and for the edge notice when there is no
     * neighbour to enter. v5.6.33: anchored to the incoming page / page edge instead of
     * floating at a fixed screen position.
     */
    private void buildNavHint() {
        navHint = new CapsuleHint(this);
        navHint.setTextSize(12.5f);
        navHint.setTextColor(RssColors.meta(this));
        navHint.setGravity(Gravity.CENTER);
        int halo = dp(CapsuleHint.HALO_PAD);
        // v5.6.38: the InsetDrawable keeps the pill inset by the halo pad; set the view's
        // padding AFTER the background because setBackgroundDrawable adopts background padding.
        navHint.setBackgroundDrawable(new InsetDrawable(hintBg(), halo, halo, halo, halo));
        navHint.setPadding(dp(12) + halo, dp(6) + halo, dp(12) + halo, dp(6) + halo);
        navHint.setAlpha(0f);
        navHint.setVisibility(View.INVISIBLE);
        navHint.setClickable(false);
        navHint.setFocusable(false);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        lp.topMargin = dp(30 - CapsuleHint.HALO_PAD);
        stage.addView(navHint, lp);
    }

    /**
     * v5.6.33: the capsule lives in a page's top header gutter (30dp above the title, the
     * same slot as the 「已经是第一篇」 edge notice) or, for the last-article edge notice,
     * above the AI panel. v5.6.34: it never sits over article text — while dragging it
     * rides a page surface (the incoming page's gutter for "next", the outgoing page's
     * gutter for "previous") so it unfolds and folds away with the content itself.
     */
    private void positionNavHint(int gravity) {
        if (navHint == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) navHint.getLayoutParams();
        boolean top = gravity == Gravity.TOP;
        int halo = dp(CapsuleHint.HALO_PAD);
        lp.gravity = Gravity.CENTER_HORIZONTAL | (top ? Gravity.TOP : Gravity.BOTTOM);
        lp.topMargin = top ? dp(30) - halo : 0;
        int bar = aiCard == null ? bottomInset
                : (aiCard.getHeight() > 0 ? aiCard.getHeight() : dp(AI_BAR_DP) + bottomInset);
        lp.bottomMargin = top ? 0 : dp(26) - halo + bar;
        navHint.setLayoutParams(lp);
    }

    private void showNavHint(String label) {
        if (navHint == null) return;
        hintToken++;
        if (hintFadeRunnable != null) {
            uiHandler.removeCallbacks(hintFadeRunnable);
            hintFadeRunnable = null;
        }
        navHint.animate().cancel();
        navHint.setText(label);
        try {
            // v5.6.36: measure now so centring is exact from the very first dragged frame
            navHint.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        } catch (Throwable ignored) {
        }
        navHint.setTranslationY(0f);
        navHint.setAlpha(0f);
        navHint.setVisibility(View.VISIBLE);
    }

    private void hideNavHintNow() {
        hintToken++;
        if (hintFadeRunnable != null) {
            uiHandler.removeCallbacks(hintFadeRunnable);
            hintFadeRunnable = null;
        }
        if (navHint != null) {
            navHint.animate().cancel();
            navHint.setTranslationY(0f);
            navHint.setAlpha(0f);
            navHint.setVisibility(View.INVISIBLE);
        }
    }

    /** Soft fade for cancelled drags. */
    private void hideNavHintQuick() {
        if (navHint == null || navHint.getVisibility() != View.VISIBLE) {
            hideNavHintNow();
            return;
        }
        final int tok = ++hintToken;
        if (hintFadeRunnable != null) {
            uiHandler.removeCallbacks(hintFadeRunnable);
            hintFadeRunnable = null;
        }
        navHint.animate().cancel();
        navHint.animate().alpha(0f).setDuration(160L).setInterpolator(easeOut())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (navHint != null && tok == hintToken) {
                            navHint.setAlpha(0f);
                            navHint.setVisibility(View.INVISIBLE);
                        }
                    }
                }).start();
    }

    /** Keeps the capsule up through the hand-off, then lets it fade away. */
    private void scheduleNavHintFade(long delayMs) {
        if (navHint == null || navHint.getVisibility() != View.VISIBLE) return;
        final int tok = ++hintToken;
        if (hintFadeRunnable != null) uiHandler.removeCallbacks(hintFadeRunnable);
        hintFadeRunnable = new Runnable() {
            @Override
            public void run() {
                hintFadeRunnable = null;
                if (navHint == null || tok != hintToken) return;
                navHint.animate().cancel();
                navHint.animate().alpha(0f).setDuration(220L).setInterpolator(easeOut())
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                if (navHint != null && tok == hintToken) {
                                    navHint.setAlpha(0f);
                                    navHint.setVisibility(View.INVISIBLE);
                                }
                            }
                        }).start();
            }
        };
        uiHandler.postDelayed(hintFadeRunnable, Math.max(0L, delayMs));
    }

    // ---- loaders ----

    private void showIncomingLoader() {
        if (incomingLoading == null) return;
        incomingLoaderVisible = true;
        try {
            incomingLoading.animate().cancel();
        } catch (Throwable ignored) {
        }
        incomingLoading.setAlpha(1f);
        incomingLoading.setVisibility(View.VISIBLE);
    }

    /** Fades the staging loader away once the staged document is painted. */
    private void markIncomingReady() {
        if (incomingReady) return;
        incomingReady = true;
        if (incomingLoading == null) return;
        final View loader = incomingLoading;
        incomingLoaderVisible = false;
        try {
            loader.animate().cancel();
            loader.animate().alpha(0f).setDuration(180L).setInterpolator(easeOut())
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            // only hide when it actually finished fading (not re-shown meanwhile)
                            if (loader.getAlpha() <= 0.01f) loader.setVisibility(View.GONE);
                        }
                    }).start();
        } catch (Throwable t) {
            loader.setVisibility(View.GONE);
        }
    }

    /** Staging page painted: mark it ready and finish a pending hand-off on this frame. */
    private void onStagingPainted(int gen) {
        if (gen != incomingGen || incomingWeb == null || incomingRendered == null) return;
        if (incomingDir == RssArticleNav.DIR_PREV) {
            // v5.6.36: belt and braces — re-pin the staged end before it can be seen
            evalJs(incomingWeb, "window.__rssPinBottom&&window.__rssPinBottom();");
        }
        markIncomingReady();
        if (promotePending) promoteNow();
    }

    // ---- touch handling on the stage ----

    private boolean stageIntercept(MotionEvent ev) {
        if (promotePending || pagerAnim != null) return true;
        if (!loaded || item == null || webView == null || progress == null) return false;
        if (progress.getVisibility() == View.VISIBLE) return false;
        int action = ev.getActionMasked();
        float y = ev.getY();
        float slop = dp(8);
        if (action == MotionEvent.ACTION_DOWN) {
            pagerTouching = true;
            pagerTopAnchorY = isAtTop() ? y : Float.NaN;
            pagerBottomAnchorY = isAtBottom() ? y : Float.NaN;
            return false;
        }
        if (!pagerTouching) return false;
        if (action == MotionEvent.ACTION_MOVE) {
            boolean atTop = isAtTop();
            boolean atBottom = isAtBottom();
            if (atTop) {
                if (Float.isNaN(pagerTopAnchorY)) pagerTopAnchorY = y;
                float raw = y - pagerTopAnchorY;
                if (raw > slop) return beginPagerDrag(ev, RssArticleNav.DIR_PREV, raw);
            } else {
                pagerTopAnchorY = Float.NaN;
            }
            if (atBottom) {
                if (Float.isNaN(pagerBottomAnchorY)) pagerBottomAnchorY = y;
                float raw = y - pagerBottomAnchorY;
                if (raw < -slop) return beginPagerDrag(ev, RssArticleNav.DIR_NEXT, raw);
            } else {
                pagerBottomAnchorY = Float.NaN;
            }
            return false;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            pagerTouching = false;
            pagerTopAnchorY = Float.NaN;
            pagerBottomAnchorY = Float.NaN;
        }
        return false;
    }

    private boolean beginPagerDrag(MotionEvent ev, int dir, float raw) {
        // v7.1j: the pages are about to slide under the panel — the page's CSS frosted layer
        // would roll away with them, so the native snapshot takes over for the hand-off
        // v7.1p: with CSS backdrop-filter the live layer stays in charge — updatePagerFrost()
        // re-pins each page's layer to the stage bottom as it slides, so the glass tracks the
        // switching pages in real time (only older WebViews fall back to the snapshot)
        if (frostCssSupported && aiCard != null && frostBg != null && !pageLoading) {
            uiHandler.removeCallbacks(frostArmRunnable);
            uiHandler.removeCallbacks(frostLiveRunnable);
            uiHandler.removeCallbacks(frostWarmRunnable);
            frostLive = true;
            frostFadeOnReady = false;
            if (frostBg.isLive()) {
                frostBg.revealLiveNow();
            } else {
                // the layer was not armed yet: keep the snapshot until the page confirms it
                frostFadeOnReady = true;
                uiHandler.postDelayed(frostLiveRunnable, 600L);
            }
        } else {
            frostUseSnapshot(true);
        }
        pagerDir = dir;
        pagerEdgeMode = false;
        RssItem target = null;
        if (item != null && neighborsForId == item.id) {
            target = dir == RssArticleNav.DIR_PREV ? prevItem : nextItem;
        }
        if (target == null) {
            pagerEdgeMode = true;
            if (incomingPage != null) incomingPage.setVisibility(View.INVISIBLE);
            positionNavHint(dir == RssArticleNav.DIR_PREV ? Gravity.TOP : Gravity.BOTTOM);
            showNavHint(dir == RssArticleNav.DIR_PREV ? "已经是第一篇" : "已经是最后一篇");
        } else {
            positionNavHint(Gravity.TOP);
            showNavHint(RssArticleNav.hintLabel(dir));
            prepareIncoming(target, dir);
            if (incomingPage != null) {
                int H = stageHeight();
                incomingPage.setVisibility(View.VISIBLE);
                incomingPage.setTranslationY(dir == RssArticleNav.DIR_PREV ? -H : H);
            }
        }
        pagerAnchorY = ev.getY() - raw;
        pagerOffset = 0f;
        if (webContainer != null) webContainer.setTranslationY(0f);
        if (pagerVt != null) {
            try {
                pagerVt.recycle();
            } catch (Throwable ignored) {
            }
        }
        pagerVt = VelocityTracker.obtain();
        pagerVt.addMovement(ev);
        applyDragRaw(ev.getY() - pagerAnchorY);
        return true;
    }

    private void applyDragRaw(float raw) {
        int H = stageHeight();
        if (pagerEdgeMode) {
            float limit = Math.min(H * 0.12f, dp(72));
            applyPagerOffset(RssArticleNav.rubberBand(raw, limit));
        } else {
            if (raw > H) raw = H;
            else if (raw < -H) raw = -H;
            applyPagerOffset(raw);
        }
    }

    private void applyPagerOffset(float offset) {
        applyPagerOffset(offset, 0f);
    }

    /**
     * v5.6.37: {@code exitP} is the 0..1 progress of a commit settle (0 while dragging or
     * cancelling). On commit the capsule rides the seam all the way out of the stage — an
     * extra half-height + 2dp in the travel direction scaled by the settle progress — so it
     * is already fully clipped beyond the edge when the switch completes, instead of
     * hanging half-visible at the edge and dissolving after the page swap.
     */
    private void applyPagerOffset(float offset, float exitP) {
        int H = stageHeight();
        pagerOffset = offset;
        if (webContainer != null) webContainer.setTranslationY(offset);
        boolean hasPreview = !pagerEdgeMode && incomingItem != null && incomingPage != null;
        if (hasPreview) {
            float base = pagerDir == RssArticleNav.DIR_PREV ? -H : H;
            incomingPage.setTranslationY(base + offset);
        }
        // v7.1p: keep the live frosted layers pinned to the screen bottom while the pages slide
        if (pagerDir != 0 && frostCssSupported && frostLive && aiCard != null && frostBg != null) {
            updatePagerFrost();
        }
        // v5.6.35/v5.6.36: the capsule never covers article text and sits vertically centred in
        // the REAL whitespace between the two articles' content. Both directions now put a
        // page's genuine end above the seam (the current page is at its bottom for NEXT; the
        // staged PREVIOUS page is pinned to its bottom for PREV — see withBottomPin):
        //  - above the seam: the page's last footer line plus its 36dp bottom padding (~39dp);
        //  - below the seam: the next page's 28dp top padding + title margin (~37dp);
        // so the middle of that gap is ~1dp below the seam (measured on device: the ink gap
        // between the footer line and the next title centres 3px above seam + 2dp). The pill
        // is centred there with its measured height, straddling the (invisible) seam — blank
        // on both sides:
        //  - NEXT: it enters from the bottom edge riding the incoming page;
        //  - PREV: it is pushed down with the outgoing page, riding the staged page's end.
        // The stage clips it at the edge, so on cancel it folds back out and on commit it is
        // carried fully past the edge with the page switch — never a fixed HUD.
        if (pagerDir != 0 && navHint != null && navHint.getVisibility() == View.VISIBLE) {
            if (hasPreview) {
                float seamY = pagerDir == RssArticleNav.DIR_PREV ? offset : H + offset;
                int h = navHint.getHeight() > 0 ? navHint.getHeight()
                        : (navHint.getMeasuredHeight() > 0 ? navHint.getMeasuredHeight()
                        : dp(30) + dp(CapsuleHint.HALO_PAD) * 2);
                // v5.6.38: the view's centre equals the pill's centre (the halo pad is
                // symmetric), and the layout top margin is 30dp minus that pad — so the
                // pill is still centred on seamY + 1dp at exactly the same place.
                float exit = 0f;
                if (exitP > 0f) {
                    float sign = pagerDir == RssArticleNav.DIR_PREV ? 1f : -1f;
                    exit = sign * (h / 2f + dp(2)) * Math.min(1f, exitP);
                }
                navHint.setTranslationY(seamY + dp(1) - h / 2f
                        - (dp(30) - dp(CapsuleHint.HALO_PAD)) + exit);
            } else {
                // edge notice stays in its resting slot (top / above the AI panel) and fades
                navHint.setTranslationY(0f);
            }
            navHint.setAlpha(RssArticleNav.hintAlpha(offset, dp(64)));
        }
    }

    private boolean stageTouch(MotionEvent ev) {
        if (promotePending || pagerAnim != null) return true;
        int action = ev.getActionMasked();
        if (pagerDir == 0) return true;
        if (action == MotionEvent.ACTION_MOVE) {
            if (pagerVt != null) pagerVt.addMovement(ev);
            applyDragRaw(ev.getY() - pagerAnchorY);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            float vy = 0f;
            if (pagerVt != null) {
                try {
                    pagerVt.addMovement(ev);
                    pagerVt.computeCurrentVelocity(1000);
                    vy = pagerVt.getYVelocity();
                } catch (Throwable ignored) {
                }
                try {
                    pagerVt.recycle();
                } catch (Throwable ignored) {
                }
                pagerVt = null;
            }
            int dir = pagerDir;
            float offset = pagerOffset;
            if (pagerEdgeMode) {
                animatePagerTo(0f, false, vy, dir, offset);
            } else {
                boolean commit = action == MotionEvent.ACTION_UP
                        && RssArticleNav.shouldCommit(dir, offset, vy, stageHeight());
                int H = stageHeight();
                float end = commit ? (dir == RssArticleNav.DIR_PREV ? H : -H) : 0f;
                animatePagerTo(end, commit, vy, dir, offset);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) return true;
        return true;
    }

    private void animatePagerTo(final float endOffset, final boolean commit,
                                float velocityY, final int dir, float startOffset) {
        if (pagerAnim != null) {
            ValueAnimator prev = pagerAnim;
            pagerAnim = null;
            prev.cancel();
        }
        long dur = RssArticleNav.settleDuration(dir, startOffset, velocityY, stageHeight(), commit);
        ValueAnimator anim = ValueAnimator.ofFloat(startOffset, endOffset);
        anim.setDuration(dur);
        anim.setInterpolator(easeOut());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float value = ((Float) a.getAnimatedValue()).floatValue();
                // v5.6.37: on commit the settle progress carries the capsule out with the seam
                applyPagerOffset(value, commit ? a.getAnimatedFraction() : 0f);
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (pagerAnim != animation) return;
                pagerAnim = null;
                if (commit) {
                    RssItem target = null;
                    if (item != null && neighborsForId == item.id) {
                        target = dir == RssArticleNav.DIR_PREV ? prevItem : nextItem;
                    }
                    onPagerCommitted(target);
                } else {
                    onPagerCancelled(dir);
                }
            }
        });
        pagerAnim = anim;
        anim.start();
    }

    private void onPagerCancelled(int dir) {
        int H = stageHeight();
        if (webContainer != null) webContainer.setTranslationY(0f);
        if (incomingPage != null) {
            incomingPage.setVisibility(View.INVISIBLE);
            incomingPage.setTranslationY(dir == RssArticleNav.DIR_PREV ? -H : H);
        }
        hideNavHintQuick();
        pagerDir = 0;
        pagerOffset = 0f;
        pagerEdgeMode = false;
        pagerTopAnchorY = Float.NaN;
        pagerBottomAnchorY = Float.NaN;
        pagerTouching = false;
        frostUseLive(true);
    }

    /**
     * v5.6.32: the drag reached the neighbour. Its page is already rendered in the staging
     * pane, so committing is a role swap — no reload, no rebuild, no flash. The capsule
     * keeps naming the neighbour through the hand-off and fades once the page is in place.
     */
    private void onPagerCommitted(RssItem target) {
        pagerDir = 0;
        pagerOffset = 0f;
        pagerEdgeMode = false;
        pagerTopAnchorY = Float.NaN;
        pagerBottomAnchorY = Float.NaN;
        pagerTouching = false;
        // v5.6.37: the commit settle already carried the capsule fully past the stage edge,
        // so it is clipped out by the time the swap lands — drop it now, never fade it after
        hideNavHintNow();
        if (target == null || target.id <= 0 || incomingItem == null || incomingItem.id != target.id) {
            if (webContainer != null) webContainer.setTranslationY(0f);
            if (incomingPage != null) incomingPage.setVisibility(View.INVISIBLE);
            hideNavHintNow();
            frostUseLive(true);
            return;
        }
        try {
            if (!target.read) {
                RssStore.get(getApplicationContext()).setRead(target.id, true);
                target.read = true;
            }
        } catch (Throwable ignored) {
        }
        if (incomingRendered != null && incomingRendered.article != null
                && incomingRendered.article.id == target.id && incomingReady) {
            promoteNow();
        } else {
            promotePending = true;
            promoteTarget = target;
            final int tok = ++promoteToken;
            if (promoteWatchdog != null) uiHandler.removeCallbacks(promoteWatchdog);
            promoteWatchdog = new Runnable() {
                @Override
                public void run() {
                    if (!promotePending || tok != promoteToken) return;
                    // staging never painted in time: fall back to an ordinary reload
                    fallbackPromote();
                }
            };
            uiHandler.postDelayed(promoteWatchdog, 2500L);
        }
    }

    /** v5.6.31: swaps the staged page into the active role and adopts its article state. */
    private void promoteNow() {
        final Rendered r = incomingRendered;
        final RssItem pendingTarget = promoteTarget != null ? promoteTarget : incomingItem;
        promotePending = false;
        promoteToken++;
        if (promoteWatchdog != null) {
            uiHandler.removeCallbacks(promoteWatchdog);
            promoteWatchdog = null;
        }
        promoteTarget = null;
        if (r == null || incomingPage == null || incomingWeb == null) {
            promoteTarget = pendingTarget;
            fallbackPromote();
            return;
        }
        final FrameLayout oldBox = webContainer;
        final WebView oldWeb = webView;
        final View oldLoader = progress;
        // staging -> active
        webContainer = incomingPage;
        webView = incomingWeb;
        progress = incomingLoading;
        // previously active pane -> staging, reused for the next neighbour
        incomingPage = oldBox;
        incomingWeb = oldWeb;
        incomingLoading = oldLoader;
        incomingItem = null;
        incomingRendered = null;
        incomingReady = false;
        incomingKey = "";
        incomingDir = 0;
        incomingLoaderVisible = false;
        incomingGen++;
        cancelPreviewRefresh();
        if (incomingWeb != null) {
            try {
                incomingWeb.stopLoading();
            } catch (Throwable ignored) {
            }
        }
        if (incomingPage != null) {
            incomingPage.setVisibility(View.INVISIBLE);
            incomingPage.setTranslationY(0f);
        }
        if (incomingLoading != null) {
            try {
                incomingLoading.animate().cancel();
            } catch (Throwable ignored) {
            }
            incomingLoading.setAlpha(0f);
            incomingLoading.setVisibility(View.GONE);
        }
        if (webContainer != null) {
            webContainer.setVisibility(View.VISIBLE);
            webContainer.setTranslationY(0f);
            webContainer.setAlpha(1f);
        }
        if (progress != null) {
            try {
                progress.animate().cancel();
            } catch (Throwable ignored) {
            }
            progress.setAlpha(0f);
            progress.setVisibility(View.GONE);
        }
        final int gen = ++loadGen;
        // v5.6.42: the promoted page is already loaded — nothing is pending for the main pane
        pageLoading = false;
        pageGen++;
        // v5.6.36: the staged page may be paused at its end (PREV preview) — it is the live page
        // now, so the bottom pin must let go before the reader can scroll it
        evalJs(webView, "window.__rssPinBottomStop&&window.__rssPinBottomStop();");
        adoptRendered(r, true);
        // v7.1j: the promoted page is now the active one — hand the backdrop back to its live
        // CSS frosted layer (the card's layout change re-syncs the height once it has settled)
        frostUseLive(true);
        scheduleNavHintFade(420L);
        schedulePreviewRefresh(480L);
        startFullContentFetch(r.article, gen);
    }

    /** v5.6.31: graceful fallback when the staged page could not be shown in time. */
    private void fallbackPromote() {
        RssItem target = promoteTarget;
        promotePending = false;
        promoteToken++;
        if (promoteWatchdog != null) {
            uiHandler.removeCallbacks(promoteWatchdog);
            promoteWatchdog = null;
        }
        promoteTarget = null;
        pagerDir = 0;
        pagerOffset = 0f;
        pagerEdgeMode = false;
        if (webContainer != null) webContainer.setTranslationY(0f);
        if (incomingPage != null) {
            incomingPage.setVisibility(View.INVISIBLE);
            incomingPage.setTranslationY(0f);
        }
        if (incomingLoading != null) {
            try {
                incomingLoading.animate().cancel();
            } catch (Throwable ignored) {
            }
            incomingLoading.setAlpha(0f);
            incomingLoading.setVisibility(View.GONE);
        }
        hideNavHintQuick();
        if (incomingWeb != null) {
            evalJs(incomingWeb, "window.__rssPinBottomStop&&window.__rssPinBottomStop();");
        }
        if (target != null && target.id > 0) {
            load(target.id);
        } else {
            frostUseLive(true);
        }
    }

    @Override
    public void onBackPressed() {
        // v5.6.45: the feed home sheet can be opened above this page from "更多" → 查看主页;
        // back closes the sheet first instead of leaving the article.
        if (RssFeedDialog.dismissOn(this)) {
            return;
        }
        // v4.1: the reader page never navigates inside the WebView (external links open in
        // the system browser) and preference reloads must not create a WebView history
        // entry, so the back gesture always returns to the list instead of replaying a reload.
        finish();
    }

    /** v5.4: typography signature of the page currently rendered (size / family / weight / theme). */
    private String renderedSignature() {
        return RssPrefs.articleFontClass(this) + "|" + RssPrefs.articleFontFamily(this) + "|"
                + RssPrefs.articleFontWeight(this) + "|" + RssColors.isNight(this);
    }

    /**
     * v5.5.8: applies a font size picked from the article "更多" menu. Re-renders the
     * current article in place (same WebView, no activity restart) so the new size is
     * visible immediately and the choice is already saved in {@link RssPrefs}.
     */
    public void applyFontSizeNow() {
        if (!loaded || item == null || webView == null) return;
        renderedSig = renderedSignature();
        fontClass = RssPrefs.articleFontClass(this);
        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        // v5.6.45: a feed home sheet opened from "更多" → 查看主页 sits above this page; if the
        // user opened another article from it, this page reloads the newly focused article
        // (see load()) and the sheet is refreshed when the reader comes back.
        RssFeedDialog.onHostResume(this);
        // v5.5.4: the translation mode may have been changed in settings while this page was
        // paused — "翻译常开" switches translation on for the current article, "手动启用" off.
        // v5.6.46: the "翻译系统相同语言内容" sub-option may have changed too: turning it off
        // stops auto-translating an article already in the system language, turning it on
        // starts translating it.
        String mode = RssPrefs.aiTrMode(this);
        boolean sameLang = RssPrefs.aiTrSameLang(this);
        boolean modeChanged = mode != null && !mode.equals(lastTrMode);
        boolean subChanged = sameLang != lastTrSameLang;
        if (modeChanged || subChanged) {
            lastTrMode = mode;
            lastTrSameLang = sameLang;
            if (loaded && item != null && webView != null) {
                if (RssPrefs.aiTrAlwaysOn(this)) {
                    boolean skip = trSkipSameLanguageText(item.title, trParas);
                    if (skip) {
                        if (trOn) {
                            trOn = false;
                            rememberTrChoice(false);
                            cancelTranslate();
                            trBusy = false;
                            refreshTranslateButton();
                            reload();
                        }
                    } else if (!trOn && RssAi.isTranslateConfigured(this)) {
                        trOn = true;
                        rememberTrChoice(true);
                        refreshTranslateButton();
                        if (trParas.isEmpty() || !translationStampsReady()) reload();
                        else startTranslate();
                    }
                } else if (modeChanged && trOn) {
                    trOn = false;
                    rememberTrChoice(false);
                    cancelTranslate();
                    trBusy = false;
                    refreshTranslateButton();
                    reload();
                }
            }
        }
        // v5.4: when the user changed font settings while this page was alive, re-render it
        // immediately so the new font size / family / weight takes effect without reopening.
        if (loaded && item != null && webView != null) {
            String sig = renderedSignature();
            if (!sig.equals(renderedSig)) {
                renderedSig = sig;
                fontClass = RssPrefs.articleFontClass(this);
                reload();
            }
        }
        // v5.6.30: keep the hidden neighbour preview in step with typography / theme changes
        schedulePreviewRefresh(360L);
    }

    /** Re-renders the current article with the latest typography preferences (no refetch). */
    private void reload() {
        final RssItem it = item;
        if (it == null) return;
        final String font = RssPrefs.articleFontClass(this);
        final String sig = renderedSignature();
        new Thread(new Runnable() {
            @Override
            public void run() {
                // v5.6.12: re-render only what is already stored — never refetch the original
                // page just because the reader changed font size / theme / translation state.
                final Rendered r;
                try {
                    r = renderArticle(it, it.content == null ? "" : it.content, font, sig,
                            false, null, null);
                } catch (Throwable t) {
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed() || webView == null) return;
                        if (item != it) return;
                        applyReload(r);
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) webView.onPause();
    }

    @Override
    protected void onDestroy() {
        loadGen++;
        incomingGen++;
        cancelTranslate();
        if (aiReq != null) {
            aiReq.cancel();
            aiReq = null;
        }
        if (aiAnim != null) {
            aiAnim.cancel();
            aiAnim = null;
        }
        cancelAiContentAnim();
        if (cardBackAnim != null) {
            ValueAnimator cb = cardBackAnim;
            cardBackAnim = null;
            cb.cancel();
        }
        if (pagerAnim != null) {
            ValueAnimator anim = pagerAnim;
            pagerAnim = null;
            anim.cancel();
        }
        if (pagerVt != null) {
            try {
                pagerVt.recycle();
            } catch (Throwable ignored) {
            }
            pagerVt = null;
        }
        cancelPreviewRefresh();
        if (promoteWatchdog != null) {
            uiHandler.removeCallbacks(promoteWatchdog);
            promoteWatchdog = null;
        }
        if (hintFadeRunnable != null) {
            uiHandler.removeCallbacks(hintFadeRunnable);
            hintFadeRunnable = null;
        }
        hintToken++;
        if (incomingWeb != null) {
            try {
                incomingWeb.stopLoading();
                incomingWeb.setWebViewClient(new WebViewClient());
                incomingWeb.removeAllViews();
                incomingWeb.destroy();
            } catch (Exception ignored) {
            }
            incomingWeb = null;
        }
        if (webView != null) {
            try {
                webView.stopLoading();
                webView.setWebViewClient(new WebViewClient());
                webView.removeAllViews();
                webView.destroy();
            } catch (Exception ignored) {
            }
            webView = null;
        }
        super.onDestroy();
    }
}
