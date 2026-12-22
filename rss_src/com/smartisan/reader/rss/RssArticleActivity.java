package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.net.Uri;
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
    // v5.6.44: feed scope when the article is opened from a feed's standalone page
    private static final String EXTRA_SCOPE_FEED = "rss_article_scope_feed";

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
    private boolean scopeUnread;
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
        open(ctx, it, category, keyword, unreadOnly, 0L);
    }

    /** v5.6.44: full overload adding an optional feed scope (0 = no feed restriction). */
    public static void open(Context ctx, RssItem it, String category, String keyword,
                            boolean unreadOnly, long feedId) {
        if (ctx == null || it == null) return;
        Intent i = new Intent(ctx, RssArticleActivity.class);
        i.putExtra(EXTRA_ID, it.id);
        i.putExtra(EXTRA_TITLE, it.title);
        i.putExtra(EXTRA_LINK, it.link);
        i.putExtra(EXTRA_CONTENT, it.content);
        i.putExtra(EXTRA_AUTHOR, it.author);
        i.putExtra(EXTRA_FEED, it.feedTitle);
        if (category != null) i.putExtra(EXTRA_SCOPE_CATEGORY, category);
        if (keyword != null && keyword.trim().length() > 0) i.putExtra(EXTRA_SCOPE_KEYWORD, keyword.trim());
        if (unreadOnly) i.putExtra(EXTRA_SCOPE_UNREAD, true);
        if (feedId > 0) i.putExtra(EXTRA_SCOPE_FEED, feedId);
        if (!(ctx instanceof android.app.Activity)) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        ctx.startActivity(i);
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
        scopeUnread = getIntent().getBooleanExtra(EXTRA_SCOPE_UNREAD, false);
        scopeFeed = getIntent().getLongExtra(EXTRA_SCOPE_FEED, 0L);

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
        translateBtn = tb.b(iconRes(R.drawable.standard_icon_share_selector, "rss_ic_translate_selector"), 1);
        translateBtn.setContentDescription("AI 翻译");
        translateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTranslate();
            }
        });

        ImageView moreBtn = tb.b(iconRes(R.drawable.ic_more_normal, "rss_ic_more_selector"), 2);
        moreBtn.setContentDescription("更多");
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (item == null) return;
                RssDialogs.showArticleMenu(RssArticleActivity.this, item, null);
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
        // v4.5: in v4.4 the TitleBar's 2px bottom divider sat on top of the shadow's first rows.
        // Now that the title layer ends above the shadow, redraw the same divider (divider_bg,
        // bar_divider_height) as an overlay so the top edge keeps the exact previous look.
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
        // The WebView above it is shortened by the card height so no article text is covered.
        if (RssPrefs.aiEnabled(this)) {
            RelativeLayout.LayoutParams lpCard = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpCard.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            final View card = buildAiCard();
            root.addView(card, lpCard);
            card.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    int h = bottom - top;
                    if (h <= 0 || stage == null) return;
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) stage.getLayoutParams();
                    if (lp.bottomMargin != h) {
                        lp.bottomMargin = h;
                        stage.setLayoutParams(lp);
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
        final boolean onlyUnread = scopeUnread;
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
                                    scopeOrder = store.getScopeArticleIdsForFeed(scopeFeed, cat, kw, onlyUnread, article.id);
                                }
                                if (scopeOrder == null) {
                                    scopeOrder = store.getScopeArticleIds(cat, kw, onlyUnread, article.id);
                                }
                            }
                            navPrev = resolveNeighbor(store, article, cat, kw, onlyUnread, true);
                            navNext = resolveNeighbor(store, article, cat, kw, onlyUnread, false);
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
                                    boolean onlyUnread, boolean newer) {
        if (it == null || it.id <= 0) return null;
        // v5.6.41: when the scope sequence was captured (including the just-opened article),
        // walk it — even when it has only one entry, the article is alone in its scope
        if (scopeOrder != null) {
            return store.getNeighborInSequence(scopeOrder, it.id, newer ? -1 : 1);
        }
        return store.getAdjacentArticle(it.id, it.pubTime, cat, kw, onlyUnread, newer);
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
            rawHtml = RssLayout.apply(r.plan, rawHtml, it.title, it.feedTitle, it.link);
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
        if (RssPrefs.aiTrAlwaysOn(this)) {
            // v5.6.46: unless "翻译系统相同语言内容" is on, always-on leaves articles that
            // are already in the system language untouched (manual tap still works).
            trOn = trConfigured && !trSkipSameLanguage(r);
        } else {
            Boolean remembered = trConfigured ? TR_MANUAL_ON.get(r.key) : null;
            trOn = remembered != null && remembered.booleanValue();
        }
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
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setAllowFileAccessFromFileURLs(false);
        ws.setAllowUniversalAccessFromFileURLs(false);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(100);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        // v4.7+: allow legacy http:// feed images while blocking active mixed content (scripts/iframes).
        try {
            if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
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
        if (wv == webView) pageLoading = true;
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
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = (request != null && request.getUrl() != null) ? request.getUrl().toString() : null;
                return handleWebNavigation(url);
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleWebNavigation(url);
            }
        });
        wv.loadDataWithBaseURL(RssPrefs.ASSET_ORIGIN + "/", html, "text/html", "utf-8", null);
        wv.clearHistory();
    }

    /** Only permits opening http(s) links in external browser (or mailto:); blocks file/js/intent navigation. */
    private boolean handleWebNavigation(String url) {
        if (url == null) return true;
        String trimmed = url.trim();
        if (RssFetcher.isHttpUrl(trimmed)) {
            RssDialogs.openBrowser(RssArticleActivity.this, trimmed);
            return true;
        }
        String low = trimmed.toLowerCase(Locale.US);
        if (low.startsWith("mailto:")) {
            try {
                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse(trimmed));
                startActivity(i);
            } catch (Throwable ignored) {
            }
            return true;
        }
        // Block file://, content://, javascript:, intent://, data:, etc. from navigating the WebView.
        return true;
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
    }

    private String buildHtml(RssItem it, String content, String bodyClass, int titleTrIndex) {
        return buildHtmlWith(it, content, bodyClass, titleTrIndex, plan);
    }

    private static final java.security.SecureRandom CSP_RNG = new java.security.SecureRandom();
    private static final String CSP_NONCE_PREFIX = "script-src 'nonce-";

    private static String nextPageNonce() {
        byte[] buf = new byte[16];
        CSP_RNG.nextBytes(buf);
        StringBuilder hex = new StringBuilder(32);
        for (byte b : buf) {
            int v = b & 0xff;
            if (v < 16) hex.append('0');
            hex.append(Integer.toHexString(v));
        }
        return hex.toString();
    }

    /** v5.6.30: same page template for the current article and for the neighbour preview. */
    private String buildHtmlWith(RssItem it, String content, String bodyClass, int titleTrIndex,
                                 RssLayout.Plan pagePlan) {
        String nonce = nextPageNonce();
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<html><head><title></title><meta charset='utf-8'>");
        sb.append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; ")
                .append("img-src http: https: data:; style-src 'self' 'unsafe-inline'; ")
                .append("font-src 'self'; ").append(CSP_NONCE_PREFIX).append(nonce)
                .append("'; media-src http: https:;\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">");
        sb.append("<meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge,chrome=1\">");
        sb.append("<link rel=\"stylesheet\" type=\"text/css\" href=\"")
                .append(RssPrefs.ASSET_BASE).append("css/app.css\">");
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
        boolean hasSafeLink = RssFetcher.isHttpUrl(it.link);
        if (!hasSafeLink) {
            // v5.6.36: no footer -> keep the same bottom breathing room as the footer's
            // padding, so a page always ends in blank space at the hand-off seam
            sb.append("<style id=\"rss-tail\">.rss-wrapper{padding-bottom:36px !important;}</style>");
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
            sb.append(".rss-wrapper .content .rss-tr.rss-tr-error{color:#e57373 !important;}");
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
        if (hasSafeLink) {
            sb.append("<div class=\"footer\"><h6>").append(escape(it.feedTitle == null ? "RSS" : it.feedTitle))
                    .append("</h6><a href=\"").append(escapeAttr(it.link.trim())).append("\">查看原文</a></div>");
        }
        // v5.6.30: report scroll position / range to the native edge hand-off
        sb.append("<script nonce=\"").append(nonce).append("\">(function(){");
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
        sb.append("rep();})();</script>");
        sb.append("</div></body></html>");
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
                // re-render the plain article (translations are cached in trMap for the next toggle)
                reload();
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
        if (!trParas.isEmpty() && trMap.size() >= trParas.size() && !trBusy) {
            // everything already translated: re-render with cached translations
            reload();
            return;
        }
        // make sure the rendered HTML carries the data-tr stamps before translating
        if (trParas.isEmpty() || !translationStampsReady()) {
            reload();
            return;
        }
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

    /** v5.6.42: remembers the manual translation choice of the current article for this session. */
    private void rememberTrChoice(boolean on) {
        if (RssPrefs.aiTrAlwaysOn(this)) return;
        String key = trArticleKey;
        if ((key == null || key.length() == 0) && item != null) key = articleKey(item);
        if (key == null || key.length() == 0) return;
        TR_MANUAL_ON.put(key, Boolean.valueOf(on));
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
        // show a pending placeholder under every not-yet-translated block
        for (int idx : pendingIdx) injectTranslation(idx, null);
        final int gen = ++trGen;
        trReq = RssAi.translateAll(this, pending, new RssAi.TranslateCallback() {
            @Override
            public void onParagraph(int index, String translation) {
                if (gen != trGen || isFinishing() || isDestroyed() || !trOn) return;
                if (index < 0 || index >= pendingIdx.size()) return;
                int paraIdx = pendingIdx.get(index);
                trMap.put(paraIdx, translation);
                injectTranslation(paraIdx, translation);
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
        String js = buildInjectJs(idx, "翻译失败，点击右上角按钮重试", true);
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

    /** JS that creates/updates the .rss-tr block right after the source block (null = no translation). */
    private static String buildInjectJs(int idx, String translation, boolean error) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("(function(){var src=document.querySelector('[data-tr=\"").append(idx).append("\"]');")
                .append("if(!src)return;")
                .append("var tr=document.querySelector('.rss-tr[data-tr-for=\"").append(idx).append("\"]');")
                .append("if(!tr){tr=document.createElement('div');tr.className='rss-tr';")
                .append("tr.setAttribute('data-tr-for','").append(idx).append("');")
                .append("src.parentNode.insertBefore(tr,src.nextSibling);}");
        if (translation == null) {
            sb.append("tr.className='rss-tr rss-tr-pending';tr.textContent='正在翻译…';");
        } else {
            sb.append("tr.className='rss-tr").append(error ? " rss-tr-error" : "").append("';")
                    .append("tr.textContent=").append(jsString(translation)).append(";");
        }
        sb.append("if(window.__rssReportScroll)window.__rssReportScroll();})();");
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
     * v4.4: bottom-peeking panel background: only the top corners are rounded (12dp); the
     * bottom edge runs straight into the bottom of the screen with no solid strip underneath.
     */
    private GradientDrawable aiCardBg(boolean night) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        float r = dp(14);
        gd.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        // v5.6.19: shared panel token (panelBg + divider) instead of the old one-off greys.
        gd.setColor(RssColors.panelBg(this));
        gd.setStroke(Math.max(1, Math.round(0.5f * getResources().getDisplayMetrics().density)),
                RssColors.divider(this));
        return gd;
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
            aiCard.setPadding(padH, dp(12), padH, dp(12) + bottomInset);
        }
        // With the AI panel the WebViews already stop above it; without it each pane keeps the
        // last lines above the gesture bar while its background fills the edge.
        int padBottom = aiCard == null ? bottomInset : 0;
        if (webContainer != null && webContainer.getPaddingBottom() != padBottom) {
            webContainer.setPadding(0, 0, 0, padBottom);
        }
        if (incomingPage != null && incomingPage.getPaddingBottom() != padBottom) {
            incomingPage.setPadding(0, 0, 0, padBottom);
        }
    }

    private View buildAiCard() {
        final boolean night = RssColors.isNight(this);
        aiCard = new LinearLayout(this);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        aiCard.setBackgroundDrawable(aiCardBg(night));
        if (Build.VERSION.SDK_INT >= 21) aiCard.setElevation(dp(6));
        int padH = dp(16);
        int padV = dp(12);
        aiCard.setPadding(padH, padV, padH, padV + bottomInset);

        // header row: "AI 总结" + state hint. v5.5.3: the header is also the drag handle
        // (drag it down to collapse the expanded panel) and the toggle button carries the
        // explicit actions (收起 / 点击展开 / 点击重试 / 点击停止).
        final LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(36));
        aiCard.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("AI 总结");
        title.setTextSize(15f);
        title.setTextColor(RssColors.dialogTitle(this));
        title.getPaint().setFakeBoldText(true);
        header.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        aiToggle = new TextView(this);
        aiToggle.setTextSize(12.5f);
        aiToggle.setTextColor(RssColors.meta(this));
        aiToggle.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        aiToggle.setPadding(dp(10), dp(6), dp(4), dp(6));
        aiToggle.setClickable(true);
        aiToggle.setFocusable(true);
        aiToggle.setBackgroundDrawable(RssDialog.pressBg(this, 8));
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
                            dragging = true;
                            // follow the finger; the card never moves above its resting place
                            aiCard.setTranslationY(Math.max(0f, dy));
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        float dy = e.getRawY() - downY;
                        if (dragging) {
                            if (dy > collapseDist) {
                                collapseAiCard();
                            } else {
                                aiCard.animate().translationY(0f).setDuration(140).start();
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
                        if (aiCard != null) aiCard.animate().translationY(0f).setDuration(140).start();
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
        lpWrap.topMargin = dp(8);
        aiCard.addView(aiBodyWrap, lpWrap);

        View line = new View(this);
        line.setBackgroundColor(RssColors.dialogDivider(this));
        aiBodyWrap.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(0.5f * getResources().getDisplayMetrics().density))));

        aiBody = new TextView(this);
        aiBody.setTextSize(14.5f);
        aiBody.setTextColor(RssColors.dialogMessage(this));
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

    private static final long EXPAND_MS = 420L;
    private static final long COLLAPSE_MS = 300L;

    /** Smooth ease-out curve (fast start, long soft landing) used for the card expand / collapse. */
    private static Interpolator easeOut() {
        if (Build.VERSION.SDK_INT >= 21) {
            return new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        }
        return new DecelerateInterpolator(1.6f);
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
        if ("".equals(aiState) || "error".equals(aiState)) {
            requestAiSummary();
        }
        refreshAiCard();
        animateAiBody(true);
    }

    /** v5.5.3: collapses the expanded panel (explicit 收起 button or header drag-down). */
    private void collapseAiCard() {
        if (aiCard == null || aiBodyWrap == null || !aiExpanded) return;
        aiExpanded = false;
        aiCard.animate().translationY(0f).setDuration(140).start();
        animateAiBody(false);
        refreshAiCard();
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
            refreshAiCard();
            return;
        }
        if ("error".equals(aiState)) {
            if (!aiRequested) requestAiSummary();
            refreshAiCard();
            return;
        }
        collapseAiCard();
    }

    /**
     * v4.5: one continuous, interruptible height animation for both directions. Reversing
     * mid-flight continues from the current height (no jump), the card grows / shrinks from
     * its header edge while the content fades and slides into place with a soft ease-out.
     */
    private void animateAiBody(final boolean expand) {
        final View body = aiBodyWrap;
        if (body == null) return;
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
        if (expand) {
            body.setVisibility(View.VISIBLE);
            int cur = body.getHeight();
            if (cur > 0 && body.getLayoutParams().height > 0) {
                startH = cur;
                startAlpha = body.getAlpha();
            } else {
                startH = dp(8);
                startAlpha = 0f;
                body.setAlpha(0f);
                body.setTranslationY(dp(12));
                body.getLayoutParams().height = startH;
                body.requestLayout();
            }
            endH = measureWrapHeight(body, bodyWidth());
        } else {
            startH = Math.max(1, body.getHeight());
            startAlpha = body.getAlpha();
            endH = 1;
        }
        final float slide = dp(12);
        final float startSlide = body.getTranslationY();
        final float endSlide = expand ? 0f : slide * 0.6f;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(expand ? EXPAND_MS : COLLAPSE_MS);
        anim.setInterpolator(easeOut());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = ((Float) a.getAnimatedValue()).floatValue();
                int h = startH + Math.round((endH - startH) * f);
                ViewGroup.LayoutParams lp = body.getLayoutParams();
                if (lp.height != h) {
                    lp.height = h;
                    body.requestLayout();
                }
                float alpha = startAlpha + ((expand ? 1f : 0f) - startAlpha) * f;
                body.setAlpha(expand ? Math.min(1f, alpha * 1.12f) : alpha);
                body.setTranslationY(startSlide + (endSlide - startSlide) * f);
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

    private void finishAiAnim(boolean expand) {
        if (aiBodyWrap == null) return;
        aiBodyWrap.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        aiBodyWrap.setAlpha(1f);
        aiBodyWrap.setTranslationY(0f);
        if (!expand) aiBodyWrap.setVisibility(View.GONE);
        aiBodyWrap.requestLayout();
    }

    private int bodyWidth() {
        int w = aiCard == null ? 0 : aiCard.getWidth() - aiCard.getPaddingLeft() - aiCard.getPaddingRight();
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels - dp(32);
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
        if (aiAnim != null) {
            aiAnim.cancel();
            aiAnim = null;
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
                aiBodyWrap.setLayoutParams(lp);
            }
        }
        if (aiCard != null) aiCard.setTranslationY(0f);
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
            refreshAiCard();
            return;
        }
        aiState = "loading";
        aiError = "";
        refreshAiCard();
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
                refreshAiCard();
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
                refreshAiCard();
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

    /** v4.7: referer sent with intercepted image requests: scheme://host/ of the article. */
    private String articleReferer() {
        return articleReferer(item);
    }

    private static String articleReferer(RssItem target) {
        try {
            if (target != null && !TextUtils.isEmpty(target.link)) {
                URL url = new URL(target.link);
                String protocol = url.getProtocol();
                String host = url.getHost();
                if (protocol != null && host != null) {
                    return protocol + "://" + host + "/";
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** v4.7: true when a request is for an image (extension, Accept header, or CDN image suffix). */
    private static boolean isImageRequest(String str, Map<String, String> map) {
        if (str == null) return false;
        String lower = str.toLowerCase(Locale.US);
        int q = lower.indexOf('?');
        String path = q >= 0 ? lower.substring(0, q) : lower;
        if (path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png")
                || path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".bmp")
                || path.endsWith(".svg") || path.endsWith(".avif") || path.endsWith(".ico")) {
            return true;
        }
        if (map != null) {
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Accept")
                        && e.getValue() != null && e.getValue().toLowerCase(Locale.US).contains("image")) {
                    return true;
                }
            }
        }
        return lower.contains("imageview2") || lower.contains("x-oss-process=image")
                || lower.contains("imageMogr2");
    }

    /** v5.6.12: uniform WebResourceResponse for cached / freshly downloaded article images. */
    private static WebResourceResponse imageResponse(String contentType, byte[] data) {
        String ct = contentType == null ? "image/jpeg" : contentType;
        int semi = ct.indexOf(';');
        if (semi >= 0) ct = ct.substring(0, semi).trim();
        if (!ct.toLowerCase(Locale.US).startsWith("image/")) ct = "image/jpeg";
        HashMap<String, String> headers = new HashMap<String, String>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Cache-Control", "public, max-age=86400");
        String subtype = ct.substring(6);
        if (subtype.length() == 0) subtype = "jpeg";
        return new WebResourceResponse(subtype, "utf-8", 200, "OK", headers,
                new ByteArrayInputStream(data));
    }

    /**
     * v4.7: images are fetched here so they carry a Referer of the article's site and a
     * browser-like User-Agent (several CDNs reject hotlink requests with 403).
     */
    public WebResourceResponse intercept(String str, Map<String, String> map) throws Throwable {
        return interceptFor(item, str, map);
    }

    /** Serves whitelisted bundled assets (css/, fonts/) for the virtual HTTPS origin. */
    private WebResourceResponse serveBundledAsset(String url) {
        if (url == null || !url.startsWith(RssPrefs.ASSET_BASE)) return null;
        String rel = url.substring(RssPrefs.ASSET_BASE.length());
        int q = rel.indexOf('?');
        if (q >= 0) rel = rel.substring(0, q);
        int h = rel.indexOf('#');
        if (h >= 0) rel = rel.substring(0, h);
        if (rel.length() == 0 || rel.startsWith("/") || rel.contains("..")
                || rel.indexOf('\\') >= 0 || rel.indexOf('\0') >= 0) {
            return null;
        }
        if (!rel.startsWith("css/") && !rel.startsWith("fonts/")) {
            return null;
        }
        String low = rel.toLowerCase(Locale.US);
        String mime;
        String encoding = null;
        if (low.endsWith(".css")) {
            mime = "text/css";
            encoding = "utf-8";
        } else if (low.endsWith(".otf")) {
            mime = "font/otf";
        } else if (low.endsWith(".ttf")) {
            mime = "font/ttf";
        } else if (low.endsWith(".woff2")) {
            mime = "font/woff2";
        } else {
            return null;
        }
        try {
            InputStream in = getAssets().open(rel);
            if (Build.VERSION.SDK_INT >= 21) {
                HashMap<String, String> headers = new HashMap<String, String>();
                headers.put("Access-Control-Allow-Origin", RssPrefs.ASSET_ORIGIN);
                headers.put("Cache-Control", "public, max-age=31536000, immutable");
                return new WebResourceResponse(mime, encoding, 200, "OK", headers, in);
            }
            return new WebResourceResponse(mime, encoding, in);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** v5.6.30: same image interception for a given article (preview uses its own referer). */
    private WebResourceResponse interceptFor(RssItem target, String str, Map<String, String> map) throws Throwable {
        if (str == null) return null;
        if (str.startsWith(RssPrefs.ASSET_BASE)) {
            return serveBundledAsset(str);
        }
        if (!isImageRequest(str, map)) return null;
        if (!RssFetcher.isHttpUrl(str)) return null;
        // v5.6.12: hit the article-image disk cache first (reopening an article or changing
        // font / theme no longer downloads every picture again).
        try {
            ImgLoader.ArticleImage cached = ImgLoader.readArticleImage(getApplicationContext(), str);
            if (cached != null) return imageResponse(cached.mime, cached.data);
        } catch (Throwable ignored) {
        }
        String current = str;
        String originHost = null;
        try {
            originHost = new URL(str).getHost();
        } catch (Throwable ignored) {
        }
        String cookie = null;
        if (map != null) {
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Cookie")) {
                    cookie = e.getValue();
                }
            }
        }
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = null;
            InputStream in = null;
            try {
                if (!RssFetcher.isHttpUrl(current)) return null;
                URL u = new URL(current);
                conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(15000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", RssFetcher.UA);
                String referer = articleReferer(target);
                if (referer != null) conn.setRequestProperty("Referer", referer);
                conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
                if (cookie != null && cookie.length() > 0 && originHost != null
                        && originHost.equalsIgnoreCase(u.getHost())) {
                    conn.setRequestProperty("Cookie", cookie);
                }
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.length() == 0) return null;
                    String next = RssFetcher.resolve(current, loc);
                    if (!RssFetcher.isHttpUrl(next)) return null;
                    current = next;
                    continue;
                }
                if (code >= 200 && code < 300) {
                    String contentType = conn.getContentType();
                    if (contentType == null) contentType = "image/jpeg";
                    int semi = contentType.indexOf(';');
                    if (semi >= 0) contentType = contentType.substring(0, semi).trim();
                    if (!contentType.toLowerCase(Locale.US).startsWith("image/")) {
                        return null;
                    }
                    in = conn.getInputStream();
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int total = 0;
                    while (true) {
                        int n = in.read(buf);
                        if (n <= 0 || (total += n) > 16 * 1024 * 1024) break;
                        bos.write(buf, 0, n);
                    }
                    String encoding = conn.getContentEncoding();
                    byte[] data = bos.toByteArray();
                    if (encoding == null || encoding.length() == 0) {
                        ImgLoader.writeArticleImage(getApplicationContext(), str, contentType, data);
                        return imageResponse(contentType, data);
                    }
                    HashMap<String, String> headers = new HashMap<String, String>();
                    headers.put("Access-Control-Allow-Origin", "*");
                    headers.put("Cache-Control", "public, max-age=86400");
                    headers.put("Content-Encoding", encoding);
                    String subtype = contentType.substring(6);
                    if (subtype.length() == 0) subtype = "jpeg";
                    return new WebResourceResponse(subtype, "utf-8", 200, "OK", headers,
                            new ByteArrayInputStream(data));
                }
                return null;
            } catch (Throwable ignored) {
                return null;
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (conn != null) {
                    try {
                        conn.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return null;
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

    private void onMainPagePainted() {
        evalJs("if(window.__rssReportScroll)window.__rssReportScroll();");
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
    private static final String PIN_BOTTOM_SCRIPT_BODY =
            "(function(){var st=window.__rssPinBottomState;" +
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

    /** Injects the PREV-preview bottom pin before {@code </body>}, preserving the page CSP nonce. */
    private static String withBottomPin(String html) {
        if (html == null) return null;
        String scriptTag = "<script>";
        int ni = html.indexOf(CSP_NONCE_PREFIX);
        if (ni >= 0) {
            int start = ni + CSP_NONCE_PREFIX.length();
            int end = html.indexOf('\'', start);
            if (end > start) {
                scriptTag = "<script nonce=\"" + html.substring(start, end) + "\">";
            }
        }
        String injected = scriptTag + PIN_BOTTOM_SCRIPT_BODY;
        int i = html.lastIndexOf("</body>");
        if (i < 0) return html + injected;
        return html.substring(0, i) + injected + html.substring(i);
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
        final boolean onlyUnread = scopeUnread;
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
                        p = resolveNeighbor(store, target, cat, kw, onlyUnread, true);
                        n = resolveNeighbor(store, target, cat, kw, onlyUnread, false);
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
        lp.bottomMargin = top ? 0 : dp(26) - halo + (aiCard == null ? bottomInset : 0);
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
                            cancelTranslate();
                            trBusy = false;
                            refreshTranslateButton();
                            reload();
                        }
                    } else if (!trOn && RssAi.isTranslateConfigured(this)) {
                        trOn = true;
                        refreshTranslateButton();
                        if (trParas.isEmpty() || !translationStampsReady()) reload();
                        else startTranslate();
                    }
                } else if (modeChanged && trOn) {
                    trOn = false;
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
