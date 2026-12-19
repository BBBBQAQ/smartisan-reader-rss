package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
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

    private WebView webView;
    private LinearLayout webContainer;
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
    private int aiAttempt;
    private int aiMaxAttempts = RssAi.MAX_ATTEMPTS;
    private String aiLastError = "";

    // v5.4: AI translation (paragraph-by-paragraph, injected below each source block)
    private ImageView translateBtn;
    private boolean trOn;
    private boolean trBusy;
    private RssAi.Request trReq;
    /** Translated paragraphs of the current article, indexed by data-tr order. */
    private final Map<Integer, String> trMap = new HashMap<Integer, String>();
    /** Plain text of each translatable block in the cleaned article HTML (for translation). */
    private final List<String> trParas = new ArrayList<String>();
    /** v5.6.7: data-tr index stamped on the title heading, or -1 when the title is not translated. */
    private int trTitleIndex = -1;
    private String trArticleKey = "";
    /** v5.5.4: translation mode last seen in onResume, to react to settings changes. */
    private String lastTrMode = "";
    /** Last cleaned article HTML (with data-tr stamps) and its body class, for translation refresh. */
    private String lastRawHtml = "";
    private String lastBodyClass = "";
    /** v5.5.5: AI settings signatures the in-memory caches belong to (for persistence). */
    private String trCacheSig = "";
    private String aiCacheSig = "";


    public static void open(Context ctx, RssItem it) {
        if (ctx == null || it == null) return;
        Intent i = new Intent(ctx, RssArticleActivity.class);
        i.putExtra(EXTRA_ID, it.id);
        i.putExtra(EXTRA_TITLE, it.title);
        i.putExtra(EXTRA_LINK, it.link);
        i.putExtra(EXTRA_CONTENT, it.content);
        i.putExtra(EXTRA_AUTHOR, it.author);
        i.putExtra(EXTRA_FEED, it.feedTitle);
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
        fontClass = RssPrefs.articleFontClass(this);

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

        // v4.2: vertical container hosts the WebView; the AI card is a bottom-peeking panel
        // that sits above it (v4.4).
        webContainer = new LinearLayout(this);
        webContainer.setOrientation(LinearLayout.VERTICAL);
        webContainer.setBackgroundColor(RssColors.pageBg(this));
        RelativeLayout.LayoutParams lpWeb = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        // BELOW must point at a direct child of root; title_bar itself lives inside titleRoot.
        lpWeb.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(webContainer, lpWeb);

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

        webView = new WebView(this);
        webView.setBackgroundColor(RssColors.pageBg(this));
        webContainer.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // loading indicator + error state overlay (built in code to avoid <merge> layouts)
        progress = new FrameLayout(this);
        progress.setBackgroundColor(RssColors.loadingBg(this));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
        try {
            pb.setIndeterminateDrawable(getResources().getDrawable(R.drawable.ic_loading_large));
        } catch (Throwable ignored) {
        }
        FrameLayout.LayoutParams pbLp = new FrameLayout.LayoutParams(dp(48), dp(48));
        pbLp.gravity = android.view.Gravity.CENTER;
        ((FrameLayout) progress).addView(pb, pbLp);
        progress.setClickable(false);
        webContainer.addView(progress, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        stateView = buildErrorView();
        webContainer.addView(stateView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stateView.setVisibility(View.GONE);

        WebSettings ws = webView.getSettings();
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
        // v4.7: feed bodies mix http images into an https-ish page; the WebView must not block them.
        try {
            if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        } catch (Throwable ignored) {
        }
        webView.setWebViewClient(new WebViewClient() {
            // v4.7: images are fetched here so they carry a Referer of the article's site and
            // a browser-like User-Agent. Several CDNs (e.g. cdnfile.sspai.com) reject image
            // requests without the right Referer (403), which is why feed images failed to load.
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    if (request != null && request.getUrl() != null) {
                        return intercept(request.getUrl().toString(), request.getRequestHeaders());
                    }
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                try {
                    return intercept(url, null);
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, url);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                // v5.6.12: reveal the article as soon as the main document is painted; slow
                // images keep loading underneath instead of holding the spinner over the text.
                if (progress != null) progress.setVisibility(View.GONE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageShown = true;
                if (progress != null) progress.setVisibility(View.GONE);
                // v5.4: cached translations must be injected only after the page has loaded;
                // otherwise the script runs against the old/blank document and is lost.
                if (trOn && webView != null) {
                    if (!trParas.isEmpty() && trMap.size() >= trParas.size()) {
                        for (Map.Entry<Integer, String> e : trMap.entrySet()) {
                            injectTranslation(e.getKey(), e.getValue());
                        }
                    } else if (!trBusy && trReq == null) {
                        startTranslate();
                    }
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
        webView.setWebChromeClient(new WebChromeClient());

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
                    if (h <= 0 || webContainer == null) return;
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) webContainer.getLayoutParams();
                    if (lp.bottomMargin != h) {
                        lp.bottomMargin = h;
                        webContainer.setLayoutParams(lp);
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
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssItem it = null;
                try {
                    if (id > 0) it = RssStore.get(appCtx).getArticle(id);
                    if (it == null) {
                        it = new RssItem();
                        it.title = getIntent().getStringExtra(EXTRA_TITLE);
                        it.link = getIntent().getStringExtra(EXTRA_LINK);
                        it.content = getIntent().getStringExtra(EXTRA_CONTENT);
                        it.author = getIntent().getStringExtra(EXTRA_AUTHOR);
                        it.feedTitle = getIntent().getStringExtra(EXTRA_FEED);
                    }
                    item = it;
                    if (it.id > 0 && !it.read) {
                        RssStore.get(appCtx).setRead(it.id, true);
                        it.read = true;
                    }
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (gen == loadGen && !isFinishing() && !isDestroyed()) showError();
                        }
                    });
                    return;
                }
                final RssItem article = it;
                final String excerpt = article.content == null ? "" : article.content;
                final boolean needFull = RssService.needsFullContent(article);
                // v5.6.12: paint the feed content immediately instead of blocking the page on
                // fetching the original web page; the full article upgrades in behind it.
                buildAndShow(article, excerpt, gen);
                if (!needFull || gen != loadGen) return;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final String full = RssService.fetchFullContent(appCtx, article);
                        if (full == null || full.length() == 0) return;
                        if (gen != loadGen || isFinishing() || isDestroyed()) return;
                        // upgrade the page in place once the original article was extracted
                        buildAndShow(article, full, gen);
                    }
                }, "rss-full-content").start();
            }
        }, "rss-article-load").start();
    }

    /** v5.6.12: builds the reader page for {@code content} off the UI thread and shows it. */
    private void buildAndShow(final RssItem it, final String content, final int gen) {
        final String curFontClass = RssPrefs.articleFontClass(RssArticleActivity.this);
        // v6.0: only the rule-based plan is applied
        final RssLayout.Plan parsed = RssLayout.parsePlan(it.feedLayoutPlan);
        plan = parsed == null ? RssLayout.defaultPlan() : parsed;
        String rawHtml = content;
        try {
            rawHtml = RssLayout.apply(plan, content, it.title, it.feedTitle, it.link);
        } catch (Throwable ignored) {
        }
        // v5.4: stamp translatable blocks with data-tr="i" and collect their plain text
        // v5.6.7: the article title is translated first (index 0) alongside the body blocks
        RssTranslate.Prepared prep = RssTranslate.prepare(rawHtml, it.title);
        rawHtml = prep.html;
        final List<String> paras = new ArrayList<String>(prep.paragraphs);
        final String html = buildHtml(it, rawHtml, curFontClass, prep.titleIndex);
        final String plain = RssParser.plainText(rawHtml);
        // v5.5.5: cached translations / AI summary persisted with the article row.
        // Only reused while the AI settings signature still matches.
        final String trSig = RssTranslate.cacheSig(
                RssPrefs.aiTrUrl(RssArticleActivity.this),
                RssPrefs.aiTrModel(RssArticleActivity.this),
                RssPrefs.aiTrPrompt(RssArticleActivity.this))
                + "|" + RssTranslate.paragraphsSig(paras);
        final String aiSig = RssTranslate.cacheSig(
                RssPrefs.aiUrl(RssArticleActivity.this),
                RssPrefs.aiModel(RssArticleActivity.this),
                RssPrefs.aiPrompt(RssArticleActivity.this));
        final Map<Integer, String> cachedTr = (it.id > 0 && trSig.equals(it.trSig))
                ? RssTranslate.decodeMap(it.trCache)
                : new HashMap<Integer, String>();
        final String cachedAi = (it.id > 0 && aiSig.equals(it.aiSig) && it.aiSummary != null)
                ? it.aiSummary.trim() : "";
        // v5.4: translation state is per article; reset when a different article is loaded
        String key = articleKey(it);
        if (!key.equals(trArticleKey)) {
            cancelTranslate();
            trMap.clear();
            // v5.5.4: translation mode decides the initial state. "翻译常开" starts
            // translating every article on open (when a key is configured); "手动启用"
            // keeps the old behaviour and starts untranslated until the reader taps
            // the title-bar button.
            trOn = RssPrefs.aiTrAlwaysOn(RssArticleActivity.this)
                    && RssAi.isTranslateConfigured(RssArticleActivity.this);
            trBusy = false;
            trArticleKey = key;
        }
        final String rawHtml0 = rawHtml;
        final boolean sameArticle = trParas.size() == paras.size()
                && trParas.equals(paras);
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (gen != loadGen || isFinishing() || isDestroyed()) return;
                loaded = true;
                fontClass = curFontClass;
                aiPlain = plain;
                renderedSig = RssPrefs.articleFontClass(RssArticleActivity.this) + "|"
                        + RssPrefs.articleFontFamily(RssArticleActivity.this) + "|"
                        + RssPrefs.articleFontWeight(RssArticleActivity.this) + "|"
                        + RssColors.isNight(RssArticleActivity.this);
                lastRawHtml = rawHtml0;
                lastBodyClass = curFontClass;
                trTitleIndex = prep.titleIndex;
                trCacheSig = trSig;
                aiCacheSig = aiSig;
                if (!sameArticle) {
                    // v5.6.12: an in-place upgrade changed the text; drop the old translation
                    // request so stale paragraphs cannot be injected into the new document.
                    if (trBusy || trReq != null) cancelTranslate();
                    trParas.clear();
                    trParas.addAll(paras);
                    trMap.clear();
                    // v5.5.5: restore cached translations (only indices still present)
                    if (!cachedTr.isEmpty()) {
                        for (Map.Entry<Integer, String> e : cachedTr.entrySet()) {
                            if (e.getKey() != null && e.getKey() >= 0 && e.getKey() < paras.size()) {
                                trMap.put(e.getKey(), e.getValue());
                            }
                        }
                    }
                }
                // v5.5.5: restore a cached AI summary — no repeat request on reopen
                if (cachedAi.length() > 0 && !"done".equals(aiState)) {
                    aiSummary = cachedAi;
                    aiState = "done";
                    aiError = "";
                    aiRequested = false;
                }
                webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "utf-8", null);
                webView.clearHistory();
                refreshAiCard();
                refreshTranslateButton();
                if (trOn) {
                    if (trMap.size() >= trParas.size() && !trParas.isEmpty()) {
                        // all paragraphs cached: onPageFinished restores them once the page is ready
                    } else {
                        startTranslate();
                    }
                }
            }
        });
    }

    /** Stable key of an article (id when stored, otherwise its link) used to keep translation state. */
    private static String articleKey(RssItem it) {
        if (it == null) return "";
        if (it.id > 0) return "id:" + it.id;
        return "link:" + (it.link == null ? "" : it.link);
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
                    .append(RssLayout.css(plan, RssColors.isNight(this), fs,
                            RssPrefs.articleFontFamilyCss(this),
                            RssPrefs.fontWeightCss(RssPrefs.articleFontWeight(this)),
                            latin))
                    .append("</style>");
        } catch (Throwable ignored) {
        }
        // v4.1: keep every feed image proportional regardless of stale width/height attributes
        sb.append("<style id=\"rss-img\">.rss-wrapper .content img{height:auto !important;max-width:100% !important;}</style>");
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
        if (!TextUtils.isEmpty(it.link)) {
            sb.append("<div class=\"footer\"><h6>").append(escape(it.feedTitle == null ? "RSS" : it.feedTitle))
                    .append("</h6><a href=\"").append(escapeAttr(it.link)).append("\">查看原文</a></div>");
        }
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
            refreshTranslateButton();
            // re-render the plain article (translations are cached in trMap for the next toggle)
            if (loaded && item != null && webView != null) reload();
            Toast.makeText(this, "已关闭 AI 翻译", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!RssAi.isTranslateConfigured(this)) {
            Toast.makeText(this, "请先在设置中配置 AI 翻译", Toast.LENGTH_SHORT).show();
            return;
        }
        trOn = true;
        refreshTranslateButton();
        if (!loaded || item == null) return;
        if (!trMap.isEmpty() && trMap.size() >= trParas.size() && !trBusy) {
            // everything already translated: re-render with cached translations
            reload();
            return;
        }
        // make sure the rendered HTML carries the data-tr stamps before translating
        if (trParas.isEmpty() || !translationStampsReady()) {
            reload();
            return;
        }
        startTranslate();
    }

    /** v5.6.7: true when the rendered page carries usable data-tr targets (body or title). */
    private boolean translationStampsReady() {
        return (lastRawHtml != null && lastRawHtml.contains(RssTranslate.ATTR)) || trTitleIndex >= 0;
    }

    /** Starts translating the paragraphs of the current article (progressive output). */
    private void startTranslate() {
        if (trBusy || trReq != null) return;
        if (trParas.isEmpty()) {
            Toast.makeText(this, "没有可翻译的段落", Toast.LENGTH_SHORT).show();
            return;
        }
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
        trReq = RssAi.translateAll(this, pending, new RssAi.TranslateCallback() {
            @Override
            public void onParagraph(int index, String translation) {
                if (isFinishing() || isDestroyed() || !trOn) return;
                if (index < 0 || index >= pendingIdx.size()) return;
                int paraIdx = pendingIdx.get(index);
                trMap.put(paraIdx, translation);
                injectTranslation(paraIdx, translation);
                persistTranslations();
            }

            @Override
            public void onDone(String error, boolean cancelled) {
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
        sb.append("})();");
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
        if (webContainer != null) {
            // With the AI panel the WebView already stops above it; without it the container
            // keeps the last lines above the gesture bar while its background fills the edge.
            int padBottom = aiCard == null ? bottomInset : 0;
            if (webContainer.getPaddingBottom() != padBottom) {
                webContainer.setPadding(0, 0, 0, padBottom);
            }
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
        // v4.5: automatic multi-round retry when the model fails or returns nothing usable;
        // tapping the card (or leaving the page) interrupts the loop.
        aiReq = RssAi.summarize(this, title, plain, new RssAi.RetryCallback() {
            @Override
            public void onAttempt(int attempt, int maxAttempts, String lastError) {
                if (isFinishing() || isDestroyed()) return;
                aiAttempt = attempt;
                aiMaxAttempts = maxAttempts;
                if (lastError != null) aiLastError = lastError;
                aiState = "loading";
                refreshAiCard();
            }

            @Override
            public void onResult(String summary, String error, boolean cancelled, int attempts) {
                if (isFinishing() || isDestroyed()) return;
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
        try {
            if (item != null && !TextUtils.isEmpty(item.link)) {
                URL url = new URL(item.link);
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
        if (!isImageRequest(str, map)) return null;
        if (!str.startsWith("http://") && !str.startsWith("https://")) return null;
        // v5.6.12: hit the article-image disk cache first (reopening an article or changing
        // font / theme no longer downloads every picture again).
        try {
            ImgLoader.ArticleImage cached = ImgLoader.readArticleImage(getApplicationContext(), str);
            if (cached != null) return imageResponse(cached.mime, cached.data);
        } catch (Throwable ignored) {
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(str).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", RssFetcher.UA);
            String referer = articleReferer();
            if (referer != null) conn.setRequestProperty("Referer", referer);
            conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
            String cookie = null;
            if (map != null) {
                for (Map.Entry<String, String> e : map.entrySet()) {
                    if (e.getKey() != null && e.getKey().equalsIgnoreCase("Cookie")) {
                        cookie = e.getValue();
                    }
                }
            }
            if (cookie != null && cookie.length() > 0) conn.setRequestProperty("Cookie", cookie);
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String contentType = conn.getContentType();
                if (contentType == null) contentType = "image/jpeg";
                int semi = contentType.indexOf(';');
                if (semi >= 0) contentType = contentType.substring(0, semi).trim();
                if (!contentType.toLowerCase(Locale.US).startsWith("image/")) {
                    return null;
                }
                InputStream in = conn.getInputStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int total = 0;
                while (true) {
                    int n = in.read(buf);
                    if (n <= 0 || (total += n) > 16 * 1024 * 1024) break;
                    bos.write(buf, 0, n);
                }
                try {
                    in.close();
                } catch (Throwable ignored) {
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
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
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
        // v5.5.4: the translation mode may have been changed in settings while this page was
        // paused — "翻译常开" switches translation on for the current article, "手动启用" off.
        String mode = RssPrefs.aiTrMode(this);
        if (mode != null && !mode.equals(lastTrMode)) {
            lastTrMode = mode;
            if (loaded && item != null && webView != null) {
                if (RssPrefs.aiTrAlwaysOn(this)) {
                    if (!trOn && RssAi.isTranslateConfigured(this)) {
                        trOn = true;
                        refreshTranslateButton();
                        if (trParas.isEmpty() || !translationStampsReady()) reload();
                        else startTranslate();
                    }
                } else if (trOn) {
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
    }

    /** Re-renders the current article with the latest typography preferences (no refetch). */
    private void reload() {
        final RssItem it = item;
        if (it == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                // v5.6.12: re-render only what is already stored — never refetch the original
                // page just because the reader changed font size / theme / translation state.
                String content = it.content == null ? "" : it.content;
                String rawHtml = content;
                try {
                    rawHtml = RssLayout.apply(plan, content, it.title, it.feedTitle, it.link);
                } catch (Throwable ignored) {
                }
                // v5.4: keep the data-tr stamps so translations can be re-injected after re-render
                // v5.6.7: the title keeps index 0 alongside the body blocks
                RssTranslate.Prepared prep = RssTranslate.prepare(rawHtml, it.title);
                rawHtml = prep.html;
                final String rawHtml0 = rawHtml;
                final String html = buildHtml(it, rawHtml, fontClass, prep.titleIndex);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed() || webView == null) return;
                        lastRawHtml = rawHtml0;
                        lastBodyClass = fontClass;
                        trTitleIndex = prep.titleIndex;
                        webView.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "utf-8", null);
                        // v5.4: cached translations are restored in onPageFinished; if nothing is
                        // cached yet, start translating right away.
                        if (trOn && trMap.isEmpty()) startTranslate();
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
        cancelTranslate();
        if (aiReq != null) {
            aiReq.cancel();
            aiReq = null;
        }
        if (aiAnim != null) {
            aiAnim.cancel();
            aiAnim = null;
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
