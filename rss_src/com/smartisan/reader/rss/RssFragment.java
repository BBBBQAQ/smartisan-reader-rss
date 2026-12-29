package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.smartisan.pullToRefresh.PullToRefreshBaseView;
import com.smartisan.pullToRefresh.PullToRefreshListView;
import com.smartisan.reader.R;
import com.smartisan.reader.fragments.a;
import com.smartisan.reader.views.GestureDetectorRadioButton;
import com.smartisan.reader.views.StateView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Replacement home page: RSS subscription reader. Reuses the original explorer layout
 * (category bar + pull-to-refresh list + StateView) so the look and feel stays native.
 * v4.4: the tab bar lists user-defined categories instead of individual feeds.
 * v4.7: real paging — pull-down refresh and pull-up / scroll-to-bottom load more both
 * reset the widget's loading state so the footer never sticks on "loading".
 */
public class RssFragment extends a implements RssBus.Listener {

    /** Tag for the "全部" tab; all other tabs carry the normalized category string. */
    private static final String TAB_ALL = "\u0000all";
    /** v5.5.5: tag of the transient "搜索: keyword" tab; selecting it must not leave search. */
    private static final String TAB_SEARCH = "\u0000search";
    /** Articles fetched per page (initial load and each "load more" step). */
    private static final int PAGE_SIZE = 40;
    /** Safety net: give up waiting for a pull-down refresh after this long. */
    private static final long REFRESH_WATCHDOG_MS = 60000L;

    private View root;
    /** v5.6.21: quiet sliding selection highlight (extends RadioGroup, same id / params). */
    private RssTabStrip tabs;
    private HorizontalScrollView headerScroll;
    private PullToRefreshListView listView;
    private StateView stateView;
    private RssAdapter adapter;
    private View listContainer;
    /** v7.1r: read-state filter pinned at the right edge of the tab bar (0 全部 / 1 未读 / 2 已读). */
    private static final String[] FILTER_LABELS = new String[]{"全部", "未读", "已读"};
    private RssFilterButton filterButton;
    private int readFilter;
    /** v7.1s: soft bar shadow under the category bar (programmatic, refreshed with the theme). */
    private View headerShadow;
    /** v7.1aa: the band stays under the timeline at full strength; the list hides it at rest. */
    // ---- v7.2: landscape two-pane shell ----
    private FrameLayout host;
    private FrameLayout landRoot;
    private LinearLayout landSidebar;
    private LinearLayout landTabsCol;
    private FrameLayout landListPane;
    private FrameLayout landArticlePane;
    private FrameLayout landMenuDock;
    private LinearLayout landMenuPanel;
    /** v7.2p: toolbar is hidden while reading and appears on demand (tap) / briefly on entry. */
    private boolean landMenuVisible;
    private View landTabDivider;
    private View landListDivider;
    private ScrollView landTabScroll;
    private WebView landArticleWeb;
    private FrameLayout landArticleBody;
    private TextView landArticleEmpty;
    private RssSideIcon landFullscreenBtn;
    private RssSideIcon landTranslateBtn;
    private RssSideIcon landMoreBtn;
    private boolean landTrOn;
    private boolean landTrBusy;
    private boolean landPageLoading;
    private RssAi.Request landTrReq;
    private int landTrGen;
    private final Map<Integer, String> landTrMap = new HashMap<Integer, String>();
    private RssSideIcon landSubscribeBtn;
    private RssSideIcon landSearchBtn;
    private RssSideIcon landSettingsBtn;
    private RssItem landArticle;
    private boolean landArticleFullscreen;
    /** v7.2ar: typography + night signature of the HTML currently rendered in the pane. */
    private String landArtSig = "";
    // v7.2at: live reading position reported by the pane (pager page or scroll range), used
    // to carry the reading position across the portrait / landscape handoff.
    private volatile int landPagerPage;
    private volatile int landPagerPages;
    private volatile int landScrollY;
    private volatile int landScrollMax;
    private float landStartProgress = -1f;
    /** v7.2r: API 33+ back callback token while the article is fullscreen. */
    private Object landBackToken;
    // ---- v7.2s: landscape AI summary panel ----
    /** v7.2ah: compact collapsed bar — 5dp top + 30dp header + 4dp bottom = 39dp (was 45dp). */
    private static final int LAND_AI_BAR_PAD_V = 5;
    private static final int LAND_AI_BAR_HEADER = 30;
    private static final int LAND_AI_BAR_PAD_B = 4;
    private static final int LAND_AI_BAR_DP = LAND_AI_BAR_PAD_V + LAND_AI_BAR_HEADER + LAND_AI_BAR_PAD_B;
    private LinearLayout landAiPanel;
    private View landAiShadow;
    private boolean landAiShadowNight;
    private LinearLayout landAiBodyWrap;
    private TextView landAiTitle;
    private TextView landAiToggle;
    private TextView landAiBody;
    private LandAiScrollView landAiScroll;
    private View landAiDivider;
    private LandAiBg landAiBg;
    private boolean landAiExpanded;
    private String landAiState = "";
    private String landAiSummary = "";
    private String landAiError = "";
    private String landAiLastError = "";
    private String landAiPlain = "";
    private String landAiSig = "";
    private long landAiArticleId;
    private int landAiAttempt;
    private int landAiMaxAttempts = RssAi.MAX_ATTEMPTS;
    private RssAi.Request landAiReq;
    private boolean landAiRequested;
    private int landAiGen;
    // v7.2w: pure native blurred-snapshot frost (no WebView CSS backdrop-filter dependency)
    private int landAiFrostGen;
    private long landAiFrostLastCapture;
    private long landAiFrostInterval = 150L;
    /** v7.2x: live article offset in WebView physical px, streamed from page rAF for real-time glass. */
    private float landGlassYPx;
    private float landGlassXPx;
    private float landFrostCapYPx;
    private float landFrostCapXPx;
    private String landGlassLastCmd;
    // v7.2aa: page-rendered live frosted glass (cloned layer + CSS blur) state
    private boolean landGlassJsReady;
    private boolean landGlassUnsupported;
    private boolean landGlassLive;
    private boolean landGlassVisible;
    private String landGlassSentCmd;
    private long landGlassHideToken;
    private Runnable landGlassHideCb;
    private boolean landGlassFsPending;
    // v7.2ac: clean fullscreen switch — pixel-accurate scene grab in flight / live layer kept
    private boolean landFsGrabPending;
    private int landFsGrabGen;
    /** v7.2av: invalidates in-flight fullscreen grabs / glass-hide handshakes when state changes. */
    private int landFsGen;
    private boolean landFsKeepLive;
    private ValueAnimator landPaneAnim;
    private ImageView landSwitchOverlay;
    private Bitmap landSwitchShot;
    private ValueAnimator landBackAnim;
    private ValueAnimator landAiAnim;
    private int landInsetLeft, landInsetTop, landInsetRight, landInsetBottom;
    private boolean landscapeMode;
    private ViewGroup.LayoutParams tabsPortraitLp;
    private final Runnable landMenuHideTask = new Runnable() {
        @Override
        public void run() {
            hideLandMenu(true);
        }
    };

    private final List<RssFeed> feeds = new ArrayList<>();
    /** v5.5.7: unread counts per normalized category ("" = 未分类) and total unread, shown on tabs. */
    private final Map<String, Integer> tabUnread = new HashMap<String, Integer>();
    private int totalUnread;
    /** Current category filter; null = 全部. */
    private String currentCategory = null;
    private String keyword;
    private boolean loadedOnce;
    private boolean viewDestroyed;
    /** v5.6.18: original bottom padding of the list / state view before the nav-bar inset is added. */
    private int listBaseBottomPad = -1;
    private int stateBaseBottomPad = -1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AbsListView.OnScrollListener scrollListener;

    /** Bumped on every list reload; stale background results are dropped. */
    private int loadGen;
    /** Initial/full reload in flight. */
    private boolean loading;
    /** "Load more" append in flight. */
    private boolean loadingMore;
    /** Pull-down refresh in flight. */
    private boolean refreshing;
    /** True while older articles may still exist in the database. */
    private boolean hasMore;
    /** Token used to invalidate delayed pull-state reset retries. */
    private int pullResetSeq;
    private Runnable refreshWatchdog;

    // v5.5.5: list anchor captured before a reload, so returning from an article / manage
    // page keeps the scroll position and the pages already loaded (no jump back to the top).
    private int keepFirstPos = -1;
    private int keepFirstTop = 0;
    private int keepCount = 0;

    /** Records the current first visible row and loaded page count before a reload. */
    private void captureListState() {
        if (listView == null || adapter == null || adapter.getCount() == 0) return;
        try {
            com.smartisan.pullToRefresh.HeaderListView lv = listView.getRefreshableView();
            if (lv == null) return;
            int pos = lv.getFirstVisiblePosition();
            View child = lv.getChildAt(0);
            keepFirstPos = pos;
            keepFirstTop = child == null ? 0 : child.getTop();
            keepCount = adapter.getCount();
        } catch (Throwable ignored) {
        }
    }

    private void resetListAnchor() {
        keepFirstPos = -1;
        keepFirstTop = 0;
        keepCount = 0;
    }

    /**
     * v7.1r: pins a compact filter icon at the right edge of the category bar and narrows
     * the scrolling tab strip by its width, so the read-state filter stays reachable
     * without scrolling. Tapping it opens the 全部 / 未读 / 已读 sheet.
     */
    private void setupFilterButton(Context ctx) {
        if (root == null || headerScroll == null || ctx == null) return;
        readFilter = RssPrefs.homeReadFilter(ctx.getApplicationContext());
        if (readFilter < RssStore.READ_FILTER_ALL || readFilter > RssStore.READ_FILTER_READ) {
            readFilter = RssStore.READ_FILTER_ALL;
        }
        float d = ctx.getResources().getDisplayMetrics().density;
        final int w = (int) (d * 48 + 0.5f);
        final int h = (int) (d * 48 + 0.5f);
        try {
            ViewGroup.LayoutParams lp = headerScroll.getLayoutParams();
            if (lp instanceof RelativeLayout.LayoutParams) {
                ((RelativeLayout.LayoutParams) lp).rightMargin = w;
                headerScroll.setLayoutParams(lp);
            }
        } catch (Throwable ignored) {
        }
        RssFilterButton btn = new RssFilterButton(ctx);
        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(w, h);
        tlp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        tlp.addRule(RelativeLayout.ALIGN_TOP, R.id.explorer_header_scrollview);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFilterMenu();
            }
        });
        if (root instanceof ViewGroup) ((ViewGroup) root).addView(btn, tlp);
        filterButton = btn;
        updateFilterButton();
    }

    /** v7.1r: offers 全部 / 未读 / 已读 with the active choice checked. */
    private void showFilterMenu() {
        final Activity act = getActivity();
        if (act == null || act.isFinishing()) return;
        RssDialog.showMenuChecked(act, "筛选", FILTER_LABELS, readFilter, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                if (which < 0 || which >= FILTER_LABELS.length || which == readFilter) return;
                applyReadFilter(which);
            }
        });
    }

    /** v7.1r: applies and remembers the read-state filter, then reloads the list from the top. */
    private void applyReadFilter(int filter) {
        if (filter < RssStore.READ_FILTER_ALL || filter > RssStore.READ_FILTER_READ) filter = RssStore.READ_FILTER_ALL;
        readFilter = filter;
        Context ctx = getContext();
        if (ctx != null) RssPrefs.setHomeReadFilter(ctx.getApplicationContext(), filter);
        updateFilterButton();
        resetListAnchor();
        loadData(false);
    }

    /** v7.1r: accent icon while 未读 / 已读 is active; muted funnel when showing 全部. */
    private void updateFilterButton() {
        if (filterButton == null) return;
        int idx = readFilter < 0 || readFilter >= FILTER_LABELS.length ? 0 : readFilter;
        filterButton.refreshPalette();
        filterButton.setActive(idx != RssStore.READ_FILTER_ALL);
        filterButton.setContentDescription("筛选：" + FILTER_LABELS[idx]);
    }

    /** v7.1s: installs the soft theme-aware top shadow under the category bar. */
    private void applyHeaderShadow(Context ctx) {
        if (headerShadow == null || ctx == null) return;
        boolean night;
        try {
            night = RssColors.isNight(ctx);
        } catch (Throwable t) {
            night = false;
        }
        android.graphics.drawable.Drawable d = headerShadow.getBackground();
        if (d instanceof RssTopShadow) {
            ((RssTopShadow) d).setNight(night);
        } else {
            headerShadow.setBackground(new RssTopShadow(night));
        }
    }

    /**
     * v5.6.27: re-applies the current theme to the existing home list without rebuilding the
     * view tree, so the theme switch keeps the list scroll position and loaded pages.
     */
    public void applyTheme() {
        Activity act = getActivity();
        if (act == null || viewDestroyed || root == null) return;
        if (landscapeMode && landRoot != null) applyLandscapeTheme(act);
        try {
            android.graphics.drawable.Drawable bg =
                    RssTheme.drawable(act, R.drawable.activity_content_background);
            if (bg != null) root.setBackgroundDrawable(bg);
        } catch (Throwable ignored) {
        }
        if (headerScroll != null) {
            headerScroll.setBackgroundColor(RssColors.titleBarBg(act));
        }
        if (headerShadow != null) {
            android.graphics.drawable.Drawable d = headerShadow.getBackground();
            if (d instanceof RssTopShadow) ((RssTopShadow) d).setNight(RssColors.isNight(act));
            else applyHeaderShadow(act);
        }
        if (tabs != null) tabs.refreshPalette();
        updateFilterButton();
        if (adapter != null) adapter.notifyDataSetChanged();
        styleStateActionButton();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, android.os.Bundle savedInstanceState) {
        // v5.5.7: keep the scheduled background refresh armed (re-arms after an app update/reboot)
        try {
            RssAutoRefresh.schedule(inflater.getContext().getApplicationContext());
        } catch (Throwable ignored) {
        }
        viewDestroyed = false;
        landscapeMode = RssLandscape.isLandscape(inflater.getContext());
        host = new FrameLayout(inflater.getContext());
        host.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if ((r - l) == (or - ol) && (b - t) == (ob - ot)) return;
                if (viewDestroyed) return;
                // v7.2: the host activity consumes the configuration change itself, so the
                // fragment may not receive onConfigurationChanged — the size change is the
                // reliable cue to swap between the portrait and landscape shells.
                v.post(new Runnable() {
                    @Override
                    public void run() {
                        if (viewDestroyed) return;
                        updateOrientationMode();
                        // v7.2ae/v7.2av: a landscape handoff that is still pending is only
                        // dropped when the display really is back in portrait — and only after
                        // a second look, so a transient pre-rotation reading can never discard
                        // a valid rotation (which would land on the three-column list).
                        if (RssBus.peekPendingLandscapeArticle() != null) {
                            if (landscapeMode) {
                                consumePendingLandscapeArticle();
                            } else if (!displayLandscapeNow()) {
                                schedulePendingClearIfPortrait();
                            }
                        }
                    }
                });
            }
        });
        loading = false;
        loadingMore = false;
        refreshing = false;
        hasMore = false;
        loadGen++;
        listBaseBottomPad = -1;
        stateBaseBottomPad = -1;
        root = inflater.inflate(R.layout.fragment_explorer, container, false);
        RadioGroup originalTabs = (RadioGroup) root.findViewById(R.id.interest_radiogroup);
        tabs = replaceTabStrip(originalTabs);
        headerScroll = (HorizontalScrollView) root.findViewById(R.id.explorer_header_scrollview);
        setupFilterButton(inflater.getContext());

        // fragment_explorer has no list container: inflate fragment_timeline_list and host it.
        View timeline = inflater.inflate(R.layout.fragment_timeline_list, (ViewGroup) root, false);
        RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.addRule(RelativeLayout.BELOW, R.id.explorer_header_scrollview);
        ((ViewGroup) root).addView(timeline, lp);
        listContainer = timeline;

        listView = (PullToRefreshListView) timeline.findViewById(android.R.id.list);
        stateView = (StateView) timeline.findViewById(R.id.state_view);
        View pager = root.findViewById(R.id.view_pager);
        if (pager != null) pager.setVisibility(View.GONE);
        View line = root.findViewById(R.id.line_below_radiogroup);
        if (line != null) line.setVisibility(View.GONE);
        // v7.1s: the layout's shadow band sits right below the (hidden) tab hairline; swap its
        // bitmap drawable for the theme-aware soft shadow so night mode is not a heavy strip.
        if (root instanceof ViewGroup) {
            ViewGroup rg0 = (ViewGroup) root;
            for (int i = 0; i < rg0.getChildCount(); i++) {
                View c = rg0.getChildAt(i);
                if (!(c.getLayoutParams() instanceof RelativeLayout.LayoutParams)) continue;
                int below = ((RelativeLayout.LayoutParams) c.getLayoutParams())
                        .getRule(RelativeLayout.BELOW);
                if (below == R.id.line_below_radiogroup) headerShadow = c;
            }
        }
        applyHeaderShadow(inflater.getContext());
        // v7.1t: the timeline is added programmatically after inflation, so it would sit on
        // top of the layout's shadow band and slice it mid-fade while pulling to refresh.
        // Move the band after the timeline so the whole soft fade is drawn over the content.
        if (headerShadow != null) {
            // v7.1t/v7.1aa: the band is drawn under the timeline (never over list rows or the
            // refresh label) and stays a fixed, full-strength layer — no alpha fade in or out.
            // With subscriptions the opaque list covers it at rest and the pull-down header
            // expands downward to uncover it; with no subscriptions the transparent empty
            // state keeps it visible under the category bar all the time.
            headerShadow.setAlpha(1f);
            headerShadow.setVisibility(View.VISIBLE);
        }
        // fragment_explorer ships its own StateView_ as the last child of the root layout;
        // it covers the whole page and swallows touch events, so hide it and rely on the
        // StateView_ that comes with fragment_timeline_list.
        if (root instanceof ViewGroup) {
            ViewGroup rg = (ViewGroup) root;
            for (int i = 0; i < rg.getChildCount(); i++) {
                View c = rg.getChildAt(i);
                if (c != timeline && c instanceof StateView) {
                    c.setVisibility(View.GONE);
                }
            }
        }

        setStateView(stateView);
        styleStateActionButton();
        adapter = new RssAdapter(inflater.getContext());
        listView.setAdapter(adapter);
        listView.setNoMoreText(getString(R.string.no_article));
        listView.setVisibility(View.VISIBLE);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getRefreshableView().getHeaderViewsCount();
                if (idx < 0 || idx >= adapter.getCount()) return;
                RssItem it = (RssItem) adapter.getItem(idx);
                if (it == null) return;
                RssStore.get(getActivity()).setRead(it.id, true);
                it.read = true;
                adapter.notifyDataSetChanged();
                if (landscapeMode) {
                    // v7.2: landscape shows the article in the right-hand detail pane
                    openArticleInPane(it);
                    return;
                }
                // v5.6.30: pass the active tab filter so the article page's pull-down /
                // pull-up neighbours follow the category (and search / read-state) list shown here
                RssArticleActivity.open(getActivity(), it, currentCategory, keyword, readFilter);
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getRefreshableView().getHeaderViewsCount();
                if (idx < 0 || idx >= adapter.getCount()) return true;
                RssItem it = (RssItem) adapter.getItem(idx);
                if (it != null) RssDialogs.showArticleMenu(getActivity(), it, new Runnable() {
                    @Override
                    public void run() {
                        captureListState();
                        loadData(false);
                    }
                });
                return true;
            }
        });
        listView.setRefreshListener(new PullToRefreshBaseView.e() {
            @Override
            public void a() {
                // pull-down: refresh feeds. If we cannot start (already running / detached),
                // reset the widget so the header does not stay in the loading state.
                if (!refreshCurrent()) resetPullState(1);
            }

            @Override
            public void b() {
                // pull-up at the bottom: load the next page. Always reset the footer state,
                // even when there is nothing (more) to load.
                onPullUpTriggered();
            }

            @Override
            public void c() {
                // footer click ("load more" style layouts): same as pull-up.
                onPullUpTriggered();
            }
        });
        scrollListener = new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
                if (viewDestroyed || totalItemCount == 0) return;
                if (firstVisibleItem + visibleItemCount >= totalItemCount - 1) {
                    loadMore();
                }
            }
        };
        listView.a(scrollListener);
        listView.setVisibility(View.VISIBLE);

        tabs.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                for (int i = 0; i < group.getChildCount(); i++) {
                    View child = group.getChildAt(i);
                    if (child.getId() == checkedId) {
                        Object tag = child.getTag();
                        if (tag instanceof String) {
                            String tab = (String) tag;
                            // v5.5.5: programmatic check of the "搜索: kw" tab must be ignored
                            if (TAB_SEARCH.equals(tab)) break;
                            String nextCat = TAB_ALL.equals(tab) ? null : tab;
                            boolean changed = (nextCat == null) ? (currentCategory != null)
                                    : !nextCat.equals(currentCategory);
                            // v5.5.5: tapping any category (or 全部) while a search is active
                            // leaves the search view and shows that category.
                            boolean searchCleared = keyword != null;
                            if (changed || searchCleared) {
                                if (searchCleared) {
                                    keyword = null;
                                    RssBus.setSearchKeyword(null);
                                }
                                currentCategory = nextCat;
                                resetListAnchor();
                                if (searchCleared) buildTabs();
                                loadData(false);
                            }
                            // v5.6.21: glide the stock chip to the new tab, cross-fade label colours.
                            if (!searchCleared) tabs.onSelectionChanged(true);
                            // v5.6.45: make sure the tapped tab is on screen when the bar scrolls.
                            scrollTabIntoView(i, true);
                        }
                        break;
                    }
                }
            }
        });

        // v5.6.18: edge-to-edge — the list runs under the transparent navigation bar; the
        // inset is consumed as bottom padding so the last row still clears the bar while the
        // surface behind it stays the page background.
        RssSystemBars.listen(host, new RssSystemBars.InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                if (landscapeMode) applyLandInsets(left, top, right, bottom);
                else applyBottomInset(bottom);
            }
        });

        RssBus.setListener(this);
        buildTabs();
        loadData(true);
        host.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (landscapeMode) {
            buildLandscape(inflater.getContext());
            host.addView(landRoot, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            root.setVisibility(View.GONE);
            applyLandscapeChrome(true);
        }
        return host;
    }

    /** v5.6.18: keeps the last list row / empty state above the system navigation bar. */
    private void applyBottomInset(int bottom) {
        if (listView != null) {
            try {
                com.smartisan.pullToRefresh.HeaderListView lv = listView.getRefreshableView();
                if (lv != null) {
                    lv.setClipToPadding(false);
                    if (listBaseBottomPad < 0) listBaseBottomPad = lv.getPaddingBottom();
                    int pad = listBaseBottomPad + bottom;
                    if (lv.getPaddingBottom() != pad) {
                        lv.setPadding(lv.getPaddingLeft(), lv.getPaddingTop(), lv.getPaddingRight(), pad);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (stateView != null) {
            if (stateBaseBottomPad < 0) stateBaseBottomPad = stateView.getPaddingBottom();
            int pad = stateBaseBottomPad + bottom;
            if (stateView.getPaddingBottom() != pad) {
                stateView.setPadding(stateView.getPaddingLeft(), stateView.getPaddingTop(),
                        stateView.getPaddingRight(), pad);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        RssBus.setListener(this);
        updateOrientationMode();
        syncLandAiEnabled();
        // v7.2at: returning from a portrait article page opened during a landscape->portrait
        // handoff — make sure the portrait list is visible again.
        if (!landscapeMode && root != null && root.getVisibility() != View.VISIBLE) {
            root.setVisibility(View.VISIBLE);
        }
        // v7.2ar: catch up if the article typography / theme changed while the page was away
        // (the live update already ran when the landscape settings panel changed it).
        applyArticleStyleLive();
        if (RssBus.peekPendingLandscapeArticle() != null && host != null) {
            // v7.2ac/v7.2ae: an article handed over while rotating to landscape — the host
            // may still carry its pre-rotation bounds at resume, so re-check once the new
            // layout has landed instead of judging the handoff from the stale size here.
            host.post(new Runnable() {
                @Override
                public void run() {
                    if (viewDestroyed) return;
                    updateOrientationMode();
                    consumePendingLandscapeArticle();
                    // v7.2av: only drop the handoff after the display is confirmed portrait on
                    // a second look — a stale reading here used to discard a valid rotation.
                    if (RssBus.peekPendingLandscapeArticle() != null) {
                        if (landscapeMode) {
                            consumePendingLandscapeArticle();
                        } else if (!displayLandscapeNow()) {
                            schedulePendingClearIfPortrait();
                        }
                    }
                }
            });
        }
        if (landRoot != null && landRoot.getTranslationX() != 0f) {
            // v7.2b: the left panel overlays the home page, so the home content never moves;
            // just make sure it is at rest.
            landRoot.animate().cancel();
            landRoot.setTranslationX(0f);
        }
        if (loadedOnce) {
            // coming back from article / manage pages: keep the scroll position and the
            // pages already loaded, reload feeds (categories may have changed) and rebuild
            // the tab bar.
            captureListState();
            reloadFeeds(true);
        }
        // v5.6.45: a feed home sheet can be opened above the home list from long-press →
        // 查看主页; refresh it in place when the reader returns from an article it opened.
        RssFeedDialog.onHostResume(getActivity());
    }

    @Override
    public void onDestroyView() {
        viewDestroyed = true;
        landFsGen++;
        releaseLandBack();
        RssBus.setLandArticleSink(null);
        releaseLandAi();
        cancelLandMenuHide();
        cancelLandTrWork();
        landTrOn = false;
        landTrMap.clear();
        RssBus.clear(this);
        if (landArticleWeb != null) {
            try {
                landArticleWeb.stopLoading();
                landArticleWeb.destroy();
            } catch (Throwable ignored) {
            }
            landArticleWeb = null;
        }
        // v7.2ar: the kept landscape shell dies with the view tree — drop every reference so a
        // recreated view never re-attaches the destroyed shell.
        landRoot = null;
        landSidebar = null;
        landTabsCol = null;
        landListPane = null;
        landArticlePane = null;
        landMenuDock = null;
        landMenuPanel = null;
        landTabScroll = null;
        landTabDivider = null;
        landListDivider = null;
        landArticleBody = null;
        landArticleEmpty = null;
        landFullscreenBtn = null;
        landTranslateBtn = null;
        landMoreBtn = null;
        landSubscribeBtn = null;
        landSearchBtn = null;
        landSettingsBtn = null;
        landArticle = null;
        landArticleFullscreen = false;
        landArtSig = "";
        landscapeMode = false;
        try {
            handler.removeCallbacksAndMessages(null);
        } catch (Throwable ignored) {
        }
        if (listView != null && scrollListener != null) {
            try {
                listView.b(scrollListener);
            } catch (Throwable ignored) {
            }
        }
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        RssBus.clear(this);
        super.onDestroy();
    }

    // ---- RssBus.Listener ----
    @Override
    public void onFeedsChanged() {
        reloadFeeds(true);
    }

    @Override
    public void onArticlesChanged() {
        // Settings panel changed the list font size (refresh rows in place) or the manage
        // page marked articles read (reload from the store).
        captureListState();
        if (adapter != null) adapter.notifyDataSetChanged();
        loadData(false);
    }

    @Override
    public void onSearchRequested(String kw) {
        keyword = (kw == null || kw.trim().length() == 0) ? null : kw.trim();
        RssBus.setSearchKeyword(keyword);
        currentCategory = null;
        resetListAnchor();
        buildTabs();
        loadData(false);
    }

    @Override
    public void onRefreshRequested() {
        if (!refreshCurrent()) resetPullState(1);
    }

    // ---- data / UI ----

    /**
     * Distinct categories present in the current feeds ("" = default "未分类" group).
     * v5.5.3: ordered by the persisted category order (sortable in the manage page) so the
     * home tab bar follows the same order; categories without a stored row fall back to
     * first-subscription order.
     */
    private List<String> collectCategories() {
        List<String> present = new ArrayList<>();
        for (RssFeed f : feeds) {
            String c = RssStore.normalizeCategory(f.category);
            if (!present.contains(c)) present.add(c);
        }
        List<String> out = new ArrayList<>();
        try {
            Activity act = getActivity();
            if (act != null) {
                for (String c : RssStore.get(act.getApplicationContext()).getCategories()) {
                    if (present.contains(c) && !out.contains(c)) out.add(c);
                }
            }
        } catch (Throwable ignored) {
        }
        for (String c : present) {
            if (!out.contains(c)) out.add(c);
        }
        return out;
    }

    private void reloadFeeds(boolean refreshList) {
        final Context ctx = getActivity();
        if (ctx == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<RssFeed> list = RssStore.get(ctx).getFeeds();
                final Map<String, Integer> counts = queryUnreadCounts(ctx, list);
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        feeds.clear();
                        feeds.addAll(list);
                        applyUnreadCounts(counts);
                        if (currentCategory != null && !collectCategories().contains(currentCategory)) {
                            currentCategory = null;
                        }
                        buildTabs();
                        if (refreshList) loadData(false);
                    }
                });
            }
        }).start();
    }

    private void runOnUi(final Runnable r) {
        Activity act = getActivity();
        if (act == null) return;
        act.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!viewDestroyed && isAdded()) r.run();
            }
        });
    }

    private int unreadIn(String category) {
        Integer n = tabUnread.get(RssStore.normalizeCategory(category));
        return n == null ? 0 : n.intValue();
    }

    private void applyUnreadCounts(Map<String, Integer> counts) {
        tabUnread.clear();
        int sum = 0;
        if (counts != null) {
            tabUnread.putAll(counts);
            for (Integer v : counts.values()) {
                if (v != null) sum += v.intValue();
            }
        }
        totalUnread = sum;
    }

    /** Queries unread totals for every category known to the store / feed list (background thread). */
    private static Map<String, Integer> queryUnreadCounts(Context ctx, List<RssFeed> list) {
        Map<String, Integer> out = new HashMap<String, Integer>();
        if (ctx == null) return out;
        try {
            RssStore store = RssStore.get(ctx);
            Set<String> cats = new HashSet<String>();
            cats.add(RssStore.DEFAULT_CATEGORY);
            for (String c : store.getCategories()) cats.add(RssStore.normalizeCategory(c));
            if (list != null) {
                for (RssFeed f : list) {
                    if (f != null) cats.add(RssStore.normalizeCategory(f.category));
                }
            }
            for (String c : cats) out.put(c, store.unreadCountInCategory(c));
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** Updates existing tab texts in place (no rebuild, no selection change). */
    private void refreshTabLabels() {
        if (tabs == null) return;
        for (int i = 0; i < tabs.getChildCount(); i++) {
            View child = tabs.getChildAt(i);
            if (!(child instanceof RadioButton)) continue;
            Object tag = child.getTag();
            if (!(tag instanceof String)) continue;
            String t = (String) tag;
            String base;
            int count;
            if (TAB_ALL.equals(t)) {
                base = "全部";
                count = totalUnread;
            } else if (TAB_SEARCH.equals(t)) {
                base = "搜索: " + (keyword == null ? "" : keyword);
                count = 0;
            } else {
                base = RssStore.displayCategory(t);
                count = unreadIn(t);
            }
            String label = RssStore.tabLabel(base, count);
            TextView tv = (TextView) child;
            String cur = tv.getText() == null ? "" : tv.getText().toString();
            if (!label.equals(cur)) tv.setText(label);
            Object cd = child.getContentDescription();
            if (cd == null || !label.equals(cd.toString())) child.setContentDescription(label);
        }
    }

    /**
     * v5.6.21: swaps the plain RadioGroup for RssTabStrip in place, keeping the same id and
     * layout params so the rest of the fragment (and the resource tree) stays compatible.
     */
    private RssTabStrip replaceTabStrip(RadioGroup original) {
        ViewGroup parent = (ViewGroup) original.getParent();
        int index = parent.indexOfChild(original);
        ViewGroup.LayoutParams lp = original.getLayoutParams();
        tabsPortraitLp = lp;
        parent.removeViewAt(index);
        RssTabStrip strip = new RssTabStrip(original.getContext());
        strip.setId(R.id.interest_radiogroup);
        strip.setLayoutParams(lp);
        parent.addView(strip, index);
        return strip;
    }

    private void buildTabs() {
        if (tabs == null) return;
        tabs.removeAllViews();
        int checked = addTab(RssStore.tabLabel("全部", totalUnread), TAB_ALL, true);
        List<String> cats = collectCategories();
        for (String c : cats) {
            String name = RssStore.displayCategory(c);
            int id = addTab(RssStore.tabLabel(name, unreadIn(c)), c, false);
            if (currentCategory != null && currentCategory.equals(c)) checked = id;
        }
        if (currentCategory == null && keyword != null && keyword.length() > 0) {
            checked = addTab("搜索: " + keyword, TAB_SEARCH, false);
        }
        if (checked != 0) {
            View v = tabs.findViewById(checked);
            if (v instanceof RadioButton) ((RadioButton) v).setChecked(true);
        }
        // v5.6.21: rebuilt tabs start with the chip already on the checked item (no slide).
        tabs.onTabsRebuilt();
        if (landscapeMode) {
            // vertical strip: let the chip settle onto the re-laid-out rows
            tabs.post(new Runnable() {
                @Override
                public void run() {
                    if (!viewDestroyed && tabs != null) tabs.onTabsRebuilt();
                }
            });
        }
    }

    private int addTab(String name, String tag, boolean bold) {
        GestureDetectorRadioButton rb = (GestureDetectorRadioButton)
                LayoutInflater.from(getActivity()).inflate(R.layout.explorer_bar_radio, tabs, false);
        int min = (int) (getResources().getDisplayMetrics().density * 48 + 0.5f);
        rb.setMinHeight(min);
        rb.setMinWidth(min);
        rb.setText(name);
        rb.setTag(tag);
        rb.setContentDescription(name);
        rb.setSingleLine(true);
        // v5.6.21: the strip paints the stock chip; labels carry the colour.
        rb.setBackground(null);
        int pad = (int) (getResources().getDisplayMetrics().density * 12 + 0.5f);
        rb.setPadding(pad, 0, pad, 0);
        rb.setTextColor(RssColors.tabText(getActivity()));
        tabs.addView(rb);
        applyTabLayout(rb);
        return rb.getId();
    }

    /** v7.2: tab geometry follows the strip orientation (horizontal bar / vertical column). */
    private void applyTabLayout(View child) {
        if (child == null) return;
        float d = getResources().getDisplayMetrics().density;
        if (landscapeMode) {
            float shortDp = landScreenDp()[0];
            int rowH = (int) (RssLandscape.tabRowHeightDp(shortDp) * d + 0.5f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, rowH);
            child.setLayoutParams(lp);
            if (child instanceof TextView) {
                TextView tv = (TextView) child;
                // v7.2m: keep label centred symmetrically inside the stock pill (never
                // left-aligned — asymmetric padding makes the chip look crooked); the chip
                // keeps its full v7.2k width while the column hugs it with a 1dp side pad.
                tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                int pad = (int) (RssLandscape.tabHorizontalPadDp(shortDp) * d + 0.5f);
                tv.setPadding(pad, 0, pad, 0);
                tv.setMinHeight(0);
                tv.setMinWidth(0);
            }
        } else {
            RadioGroup.LayoutParams lp = new RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, (int) (48 * d + 0.5f));
            child.setLayoutParams(lp);
            if (child instanceof TextView) {
                TextView tv = (TextView) child;
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                int pad = (int) (12 * d + 0.5f);
                tv.setPadding(pad, 0, pad, 0);
                int min = (int) (48 * d + 0.5f);
                tv.setMinHeight(min);
                tv.setMinWidth(min);
            }
        }
    }

    private void applyAllTabLayouts() {
        if (tabs == null) return;
        for (int i = 0; i < tabs.getChildCount(); i++) applyTabLayout(tabs.getChildAt(i));
    }

    private void selectTab(String tag) {
        if (tabs == null) return;
        for (int i = 0; i < tabs.getChildCount(); i++) {
            View child = tabs.getChildAt(i);
            Object t = child.getTag();
            if (t instanceof String && t.equals(tag) && child instanceof RadioButton) {
                ((RadioButton) child).setChecked(true);
                return;
            }
        }
    }

    /** v5.6.45: keeps the tapped tab visible inside the horizontally scrolling bar. */
    private void scrollTabIntoView(int index, boolean smooth) {
        if (headerScroll == null || tabs == null) return;
        if (index < 0 || index >= tabs.getChildCount()) return;
        View tab = tabs.getChildAt(index);
        int viewW = headerScroll.getWidth();
        if (tab == null || viewW <= 0) return;
        int pad = (int) (12 * getResources().getDisplayMetrics().density + 0.5f);
        int max = Math.max(0, tabs.getWidth() - viewW);
        int target = headerScroll.getScrollX();
        if (tab.getLeft() - pad < target) target = tab.getLeft() - pad;
        else if (tab.getRight() + pad > target + viewW) target = tab.getRight() + pad - viewW;
        target = Math.max(0, Math.min(max, target));
        if (target == headerScroll.getScrollX()) return;
        if (smooth) headerScroll.smoothScrollTo(target, 0);
        else headerScroll.scrollTo(target, 0);
    }

    /** Full reload of the first page (category switch, search, refresh completion). */
    private void loadData(boolean first) {
        final Context ctx = getActivity();
        if (ctx == null) return;
        loadedOnce = true;
        final int gen = ++loadGen;
        pullResetSeq++;
        loading = true;
        loadingMore = false;
        final String category = currentCategory;
        final String kw = keyword;
        final int filter = readFilter;
        final boolean showLoading = adapter == null || adapter.getItems().isEmpty();
        // v5.5.5: when a reload happens while the list is already on screen (returning from
        // the article / manage page), reload every already-loaded page and restore the
        // first visible row, so the user is not thrown back to the top.
        final boolean restore = !first && keepFirstPos >= 0 && keepCount > 0;
        final int limit = restore ? Math.max(PAGE_SIZE, keepCount) : PAGE_SIZE;
        final int restorePos = restore ? keepFirstPos : -1;
        final int restoreTop = restore ? keepFirstTop : 0;
        runOnUi(new Runnable() {
            @Override
            public void run() {
                if (showLoading) a(3);
            }
        });
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<RssItem> items = null;
                List<RssFeed> feedList = null;
                try {
                    items = RssStore.get(ctx).getArticles(0, category, kw, limit, 0, filter);
                    feedList = RssStore.get(ctx).getFeeds();
                } catch (Throwable ignored) {
                }
                final List<RssItem> loaded = items == null ? new ArrayList<RssItem>() : items;
                final List<RssFeed> loadedFeeds = feedList == null ? new ArrayList<RssFeed>() : feedList;
                final Map<String, Integer> loadedCounts = queryUnreadCounts(ctx, loadedFeeds);
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != loadGen) return;
                        loading = false;
                        feeds.clear();
                        feeds.addAll(loadedFeeds);
                        applyUnreadCounts(loadedCounts);
                        if (category == null) buildTabsKeepingSelection();
                        refreshTabLabels();
                        adapter.setItems(loaded);
                        hasMore = loaded.size() >= limit;
                        if (restorePos >= 0) {
                            applyListAnchor(restorePos, restoreTop);
                            handler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!viewDestroyed) applyListAnchor(restorePos, restoreTop);
                                }
                            });
                        }
                        resetListAnchor();
                        if (listContainer != null) listContainer.setVisibility(View.VISIBLE);
                        if (loaded.isEmpty()) {
                            showEmptyState();
                        } else {
                            a(1);
                        }
                        updateFooterState();
                    }
                });
            }
        }).start();
    }

    /** v5.5.5: scrolls the list to a captured row (clamped to the current adapter size). */
    private void applyListAnchor(int pos, int top) {
        if (listView == null) return;
        try {
            com.smartisan.pullToRefresh.HeaderListView lv = listView.getRefreshableView();
            if (lv == null || lv.getCount() <= 0) return;
            int p = Math.max(0, Math.min(pos, lv.getCount() - 1));
            lv.setSelectionFromTop(p, top);
        } catch (Throwable ignored) {
        }
    }

    /** Called when the widget fires its pull-up callback (gesture or footer click). */
    private void onPullUpTriggered() {
        if (loading || refreshing || loadingMore || !hasMore
                || adapter == null || adapter.getCount() == 0) {
            // Nothing to load right now: release the footer so it never sticks on "loading".
            resetPullState(0);
            return;
        }
        loadMore();
    }

    /** Appends the next page of older articles. */
    private void loadMore() {
        final Context ctx = getActivity();
        if (ctx == null || loading || loadingMore || refreshing || !hasMore) return;
        if (adapter == null || adapter.getCount() == 0) return;
        final int gen = loadGen;
        pullResetSeq++;
        loadingMore = true;
        final String category = currentCategory;
        final String kw = keyword;
        final int filter = readFilter;
        final int offset = adapter.getCount();
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<RssItem> page = null;
                try {
                    page = RssStore.get(ctx).getArticles(0, category, kw, PAGE_SIZE, offset, filter);
                } catch (Throwable ignored) {
                }
                final List<RssItem> loaded = page;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != loadGen) return;
                        loadingMore = false;
                        if (loaded == null) {
                            resetPullState(0);
                            return;
                        }
                        adapter.appendItems(loaded);
                        hasMore = loaded.size() >= PAGE_SIZE;
                        resetPullState(0);
                        updateFooterState();
                    }
                });
            }
        }).start();
    }

    /**
     * Resets the pull-to-refresh widget after a refresh (type 1) or load-more (type 0).
     * The widget silently drops a reset while its collapse animation is still running, so
     * a delayed retry makes sure the loading state can never stick (a stuck state also
     * blocks pull-down refresh, because the widget ignores it while loading).
     */
    private void resetPullState(final int type) {
        if (listView == null) return;
        final int seq = ++pullResetSeq;
        try {
            listView.a(type);
        } catch (Throwable ignored) {
        }
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (viewDestroyed || listView == null) return;
                if (seq != pullResetSeq) return;
                try {
                    if (listView.getCurrentStatus() == 2) listView.a(type);
                } catch (Throwable ignored) {
                }
            }
        }, 900L);
    }

    /** Shows "没有更多文章" when everything is loaded, hides it (and keeps pull-up on) otherwise. */
    private void updateFooterState() {
        if (listView == null) return;
        try {
            if (adapter == null || adapter.getCount() == 0) {
                listView.l();
                listView.j();
                return;
            }
            if (hasMore) {
                listView.l();
                listView.j();
            } else {
                listView.k();
                listView.i();
            }
        } catch (Throwable ignored) {
        }
    }

    private void buildTabsKeepingSelection() {
        // Compare the actual tab tags (category names), not just the count: renaming a
        // category keeps the number of tabs unchanged but must still refresh their labels.
        List<String> cats = collectCategories();
        boolean same = tabs.getChildCount() == 1 + cats.size()
                + (keyword != null && keyword.length() > 0 ? 1 : 0);
        if (same) {
            int idx = 0;
            for (int i = 0; i < tabs.getChildCount() && same; i++) {
                Object tag = tabs.getChildAt(i).getTag();
                String expect;
                if (idx == 0) expect = TAB_ALL;
                else if (idx <= cats.size()) expect = cats.get(idx - 1);
                else expect = TAB_SEARCH;
                if (!(tag instanceof String) || !expect.equals(tag)) same = false;
                idx++;
            }
        }
        if (!same) {
            buildTabs();
            selectTab(currentCategory == null ? TAB_ALL : currentCategory);
        }
    }

    private void showEmptyState() {
        if (feeds.isEmpty()) {
            a(2, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialogs.showAddFeedDialog(getActivity(), new Runnable() {
                        @Override
                        public void run() {
                            reloadFeeds(true);
                        }
                    });
                }
            });
            stateView.a(true, getString(R.string.timeline_fragment_empty),
                    getString(R.string.timeline_fragment_empty_des),
                    getString(R.string.timeline_fragment_empty_btn),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            RssDialogs.showAddFeedDialog(getActivity(), new Runnable() {
                                @Override
                                public void run() {
                                    reloadFeeds(true);
                                }
                            });
                        }
                    });
            return;
        }
        if (keyword != null && keyword.length() > 0) {
            a(2, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    keyword = null;
                    RssBus.setSearchKeyword(null);
                    resetListAnchor();
                    buildTabs();
                    loadData(false);
                }
            });
            stateView.a(true, getString(R.string.no_search_result),
                    getString(R.string.no_search_result1), getString(R.string.refresh),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            keyword = null;
                            RssBus.setSearchKeyword(null);
                            resetListAnchor();
                            buildTabs();
                            loadData(false);
                        }
                    });
            return;
        }
        if (readFilter != RssStore.READ_FILTER_ALL) {
            // v7.1r: dedicated empty state for the 未读 / 已读 filter, with a shortcut to
            // switch the filter back to 全部 instead of the generic "no articles" panel.
            final boolean unread = readFilter == RssStore.READ_FILTER_UNREAD;
            final View.OnClickListener showAll = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    applyReadFilter(RssStore.READ_FILTER_ALL);
                }
            };
            a(2, showAll);
            stateView.a(true,
                    unread ? "没有未读文章" : "没有已读文章",
                    unread ? "当前范围内文章都已读完，可切换到「全部」查看。"
                            : "当前范围内还没有已读文章，可切换到「全部」查看。",
                    "查看全部", showAll);
            return;
        }
        final boolean hasError = currentCategory == null && anyFeedError();
        a(2, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!refreshCurrent()) resetPullState(1);
            }
        });
        stateView.a(false,
                hasError ? getString(R.string.empty_alert) : getString(R.string.subscribe_list_empty_msg),
                hasError ? getString(R.string.retry_connection) : getString(R.string.subscribe_list_empty_desc),
                getString(R.string.refresh),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (!refreshCurrent()) resetPullState(1);
                    }
                });
    }

    /**
     * v5.6.2: the legacy StateView action button (grey bordered pill) clashes with the flat
     * accent-blue buttons used across the RSS UI; restyle it in place to match the article
     * page retry button (accent fill, 4dp corners, 15sp white label, pressed darkening).
     */
    private void styleStateActionButton() {
        if (stateView == null) return;
        final Activity act = getActivity();
        if (act == null) return;
        // v5.6.19: the legacy state texts use 20% / 12% black (≈1.6:1) — restyle them with the
        // readable state tokens so empty / error messages are actually legible.
        View st1 = stateView.findViewById(R.id.can_not_get_data);
        if (st1 instanceof TextView) ((TextView) st1).setTextColor(RssColors.statePrimary(act));
        View st2 = stateView.findViewById(R.id.please_connect_net);
        if (st2 instanceof TextView) ((TextView) st2).setTextColor(RssColors.stateSecondary(act));
        View v = stateView.findViewById(R.id.refresh_btn);
        if (!(v instanceof TextView)) return;
        TextView btn = (TextView) v;
        if (btn instanceof smartisan.widget.ShadowButton) {
            try {
                smartisan.widget.ShadowButton sb = (smartisan.widget.ShadowButton) btn;
                sb.setShadowEnabled(false);
                sb.setShadowEnable(false);
            } catch (Throwable ignored) {
            }
        }
        // v5.6.19: shared 8dp control radius + token pressed colour (was 4dp / old blue).
        float d = act.getResources().getDisplayMetrics().density;
        int radius = (int) (8 * d + 0.5f);
        android.graphics.drawable.GradientDrawable normal = new android.graphics.drawable.GradientDrawable();
        normal.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        normal.setCornerRadius(radius);
        normal.setColor(RssColors.accent(act));
        android.graphics.drawable.GradientDrawable pressed = new android.graphics.drawable.GradientDrawable();
        pressed.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        pressed.setCornerRadius(radius);
        pressed.setColor(RssColors.accentPressed(act));
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, pressed);
        bg.addState(new int[]{android.R.attr.state_focused}, pressed);
        bg.addState(new int[]{}, normal);
        btn.setBackgroundDrawable(bg);
        btn.setTextColor(RssColors.onAccent(act));
        btn.setTextSize(15f);
        btn.getPaint().setFakeBoldText(false);
        btn.setGravity(android.view.Gravity.CENTER);
        int ph = (int) (20 * d + 0.5f);
        int pv = (int) (10 * d + 0.5f);
        btn.setPadding(ph, pv, ph, pv);
        int minH = (int) (40 * d + 0.5f);
        btn.setMinHeight(minH);
        btn.setMinimumHeight(minH);
        btn.setShadowLayer(0f, 0f, 0f, 0);
        btn.setAllCaps(false);
    }

    private boolean anyFeedError() {
        for (RssFeed f : feeds) {
            if (f.lastError != null && f.lastError.length() > 0) return true;
        }
        return false;
    }

    private void armRefreshWatchdog() {
        if (refreshWatchdog != null) {
            handler.removeCallbacks(refreshWatchdog);
            refreshWatchdog = null;
        }
        refreshWatchdog = new Runnable() {
            @Override
            public void run() {
                refreshWatchdog = null;
                if (!refreshing) return;
                refreshing = false;
                resetPullState(1);
            }
        };
        handler.postDelayed(refreshWatchdog, REFRESH_WATCHDOG_MS);
    }

    private void finishRefresh() {
        refreshing = false;
        if (refreshWatchdog != null) {
            handler.removeCallbacks(refreshWatchdog);
            refreshWatchdog = null;
        }
    }

    /**
     * Pull-down refresh. Returns false when a refresh is already running (or the fragment
     * is detached), so the caller can release the pull-to-refresh widget.
     */
    private boolean refreshCurrent() {
        final Context ctx = getActivity();
        if (ctx == null) return false;
        if (refreshing) return false;
        refreshing = true;
        pullResetSeq++;
        if (keyword != null && keyword.length() > 0) {
            keyword = null;
            RssBus.setSearchKeyword(null);
            buildTabs();
        }
        resetListAnchor();
        final String category = currentCategory;
        armRefreshWatchdog();
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean empty = false;
                int newCount = 0;
                int ok = 0;
                int failed = 0;
                try {
                    // Read subscriptions from the store rather than the in-memory copy: the
                    // first load may still be running when the user pulls down, and an empty
                    // in-memory list used to open the "add feed" dialog instead of refreshing.
                    List<RssFeed> stored = RssStore.get(ctx).getFeeds();
                    if (stored.isEmpty()) {
                        empty = true;
                    } else {
                        RssService.RefreshResult res = category == null
                                ? RssService.refreshAll(ctx, 0)
                                : RssService.refreshCategory(ctx, category);
                        newCount = res.newCount;
                        ok = res.okFeeds;
                        failed = res.failedFeeds;
                    }
                } catch (Throwable t) {
                    failed = 1;
                }
                final boolean fEmpty = empty;
                final int fNew = newCount;
                final int fOk = ok;
                final int fFailed = failed;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        finishRefresh();
                        resetPullState(1);
                        if (fEmpty) {
                            RssDialogs.showAddFeedDialog(getActivity(), new Runnable() {
                                @Override
                                public void run() {
                                    reloadFeeds(true);
                                }
                            });
                            return;
                        }
                        if (fFailed > 0 && fOk == 0) {
                            a(2, new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    if (!refreshCurrent()) resetPullState(1);
                                }
                            });
                            stateView.a(false, getString(R.string.empty_alert),
                                    getString(R.string.retry_connection), getString(R.string.refresh),
                                    new View.OnClickListener() {
                                        @Override
                                        public void onClick(View v) {
                                            if (!refreshCurrent()) resetPullState(1);
                                        }
                                    });
                            android.widget.Toast.makeText(getActivity(), "刷新失败，请检查网络连接",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        } else if (fNew > 0) {
                            android.widget.Toast.makeText(getActivity(), "更新了 " + fNew + " 篇文章",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        } else if (fFailed > 0 && fOk > 0) {
                            android.widget.Toast.makeText(getActivity(), "部分订阅源刷新失败",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        } else if (fOk > 0) {
                            android.widget.Toast.makeText(getActivity(), "已是最新",
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                        reloadFeeds(true);
                    }
                });
            }
        }).start();
        return true;
    }

    @Override
    public void a(PullToRefreshListView pullToRefreshListView) {
        // triggered by title bar center click: scroll to top
        if (listView != null) super.a(listView);
    }

    // ---- v7.2: landscape two-pane shell ----

    private int dp(float v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    /** Applies the system-bar insets as padding around the landscape shell. */
    private void applyLandInsets(int left, int top, int right, int bottom) {
        landInsetLeft = left;
        landInsetTop = top;
        landInsetRight = right;
        landInsetBottom = bottom;
        applyHostInsets();
        applyLandNavInsets();
    }

    /**
     * v7.2b: the host activity swallows configuration changes, so its Resources
     * configuration can stay stale after a rotation — the laid-out host size is the
     * reliable orientation signal (fall back to the configuration before first layout).
     */
    private boolean isLandscapeNow() {
        // v7.2ar: the display rotation is the timely signal after a configuration change —
        // the host still carries its pre-rotation bounds until the next layout pass, which
        // made the shell swap wait for layout and show the old shell stretched in between.
        try {
            Activity act = getActivity();
            if (act != null) {
                android.view.WindowManager wm = (android.view.WindowManager)
                        act.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    android.graphics.Point p = new android.graphics.Point();
                    wm.getDefaultDisplay().getRealSize(p);
                    if (p.x > 0 && p.y > 0) return p.x > p.y;
                }
            }
        } catch (Throwable ignored) {
        }
        if (host != null && host.getWidth() > 0 && host.getHeight() > 0) {
            return host.getWidth() > host.getHeight();
        }
        Activity act = getActivity();
        return RssLandscape.isLandscape(act != null ? act : getContext());
    }

    /**
     * v7.2ae: orientation straight from the current display rotation — independent of the
     * host's (possibly pre-rotation) laid-out bounds and of a stale activity configuration.
     * Used to decide whether a pending landscape handoff is still valid; the shell switch
     * itself keeps using {@link #isLandscapeNow()} so the swap happens only once the new
     * layout has landed.
     */
    private boolean displayLandscapeNow() {
        try {
            Activity act = getActivity();
            if (act == null) return false;
            android.view.WindowManager wm = (android.view.WindowManager)
                    act.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return false;
            android.graphics.Point p = new android.graphics.Point();
            wm.getDefaultDisplay().getRealSize(p);
            return p.x > p.y;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * v7.2av: display rotation as the ground truth for orientation decisions, falling back to
     * the supplied configuration orientation when the display size cannot be read.
     */
    private boolean displayLandscapeOr(int fallbackOrientation) {
        try {
            Activity act = getActivity();
            if (act != null) {
                android.view.WindowManager wm = (android.view.WindowManager)
                        act.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    android.graphics.Point p = new android.graphics.Point();
                    wm.getDefaultDisplay().getRealSize(p);
                    if (p.x > 0 && p.y > 0) return p.x > p.y;
                }
            }
        } catch (Throwable ignored) {
        }
        return fallbackOrientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /**
     * v7.2av: drops a landscape handoff only after the display is confirmed portrait on a
     * second look. A single stale reading right after a configuration change could otherwise
     * discard a valid rotation and leave the reader on the three-column list.
     */
    private final Runnable landPendingClearRun = new Runnable() {
        @Override
        public void run() {
            if (viewDestroyed) return;
            if (RssBus.peekPendingLandscapeArticle() == null) return;
            updateOrientationMode();
            if (landscapeMode || displayLandscapeNow()) {
                consumePendingLandscapeArticle();
                return;
            }
            RssBus.clearPendingLandscapeArticle();
        }
    };

    private void schedulePendingClearIfPortrait() {
        if (handler == null) return;
        handler.removeCallbacks(landPendingClearRun);
        handler.postDelayed(landPendingClearRun, 180L);
    }

    /**
     * v7.2ac: consumes an article handed over from the portrait article page while the device
     * rotated to landscape — opens it straight into the landscape fullscreen paged reader.
     * v7.2av: only while the display really is landscape (a stale pre-rotation reading keeps
     * the handoff pending for the next layout pass instead of consuming it into a shell that
     * is about to be put to sleep) and enters fullscreen deterministically.
     */
    private void consumePendingLandscapeArticle() {
        RssBus.PendingArticle p = RssBus.peekPendingLandscapeArticle();
        if (p == null) return;
        if (!landscapeMode || landRoot == null || landArticleWeb == null) return;
        if (!displayLandscapeNow()) return;
        p = RssBus.takePendingLandscapeArticle();
        if (p == null || p.item == null) return;
        // v7.2at: carry the portrait reading progress over; the paged reader jumps there once
        // the document is laid out.
        landStartProgress = p.progress;
        openArticleInPane(p.item);
        enterLandFullscreenDirect();
    }

    /**
     * Switches between the portrait and landscape shells on a configuration change.
     * v7.2ae: the host declares screenOrientation="user", so the system only rotates the
     * window when device auto-rotate is on (rotation lock keeps the current shell as is);
     * the shell swap below therefore reacts to real window-size changes only.
     */
    private void updateOrientationMode() {
        switchOrientation(isLandscapeNow());
    }

    /**
     * v7.2ar: reacts to the configuration callback itself — the display has already rotated
     * while the host still carries its pre-rotation bounds, so swapping the shell right here
     * (instead of waiting for the next layout pass) keeps the old shell from being re-laid-out
     * stretched across the new bounds for a frame.
     */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // v7.2av: the display rotation is the ground truth — a configuration callback that
        // carries a stale orientation (or a duplicate one) must not swap the shell the wrong
        // way, which used to drop the fullscreen reader back to the three-column list.
        if (newConfig == null
                || newConfig.orientation == Configuration.ORIENTATION_UNDEFINED) {
            updateOrientationMode();
            return;
        }
        switchOrientation(displayLandscapeOr(newConfig.orientation));
    }

    /** v7.2ar: swaps the visible shell (both shells are kept alive across rotations). */
    private void switchOrientation(boolean land) {
        Activity act = getActivity();
        if (act == null || viewDestroyed || host == null) return;
        if (land == landscapeMode) {
            if (land && landRoot != null) {
                // v7.2av: a repeated landscape configuration change (reverse-landscape
                // rotation, duplicate callbacks) only refreshes the chrome — the open
                // fullscreen article stays fullscreen and any handoff is consumed.
                applyLandscapeChrome(true);
                if (landArticleFullscreen) ensureLandFullscreenLayout();
                consumePendingLandscapeArticle();
            }
            return;
        }
        landscapeMode = land;
        if (land) {
            if (landRoot == null) buildLandscape(act);
            attachLandToShell();
            if (landRoot.getParent() == null) {
                host.addView(landRoot, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            landRoot.setVisibility(View.VISIBLE);
            landRoot.setAlpha(1f);
            landRoot.setTranslationX(0f);
            if (landArticleWeb != null) {
                try {
                    landArticleWeb.onResume();
                } catch (Throwable ignored) {
                }
            }
            root.setVisibility(View.GONE);
            applyLandscapeChrome(true);
            applyLandscapeTheme(act);
            host.requestApplyInsets();
            consumePendingLandscapeArticle();
        } else {
            // v7.2: if the landscape pane is showing an article, keep reading it — hand it
            // over to the portrait article page once the portrait shell is back.
            final RssItem carry = landArticle;
            // v7.2at: read the live reading position before the shell sleeps so the portrait
            // page opens at the same spot instead of jumping back to the top.
            final float carryProg = carry != null ? landReadingProgress() : -1f;
            if (landRoot != null) {
                moveLandViewsBackToPortrait();
                resetLandForPortrait();
            }
            host.setPadding(0, 0, 0, 0);
            root.setAlpha(1f);
            applyLandscapeChrome(false);
            applyTheme();
            host.requestApplyInsets();
            if (carry != null && host != null) {
                // v7.2at: keep the portrait list hidden until the article page takes over, so
                // the rotation goes straight from the landscape article into the portrait
                // article page (no one-frame flash of the list in between).
                root.setVisibility(View.GONE);
                host.post(new Runnable() {
                    @Override
                    public void run() {
                        Activity a = getActivity();
                        if (a == null || a.isFinishing() || viewDestroyed) {
                            if (root != null && !landscapeMode) root.setVisibility(View.VISIBLE);
                            return;
                        }
                        if (landscapeMode) {
                            // v7.2av: the device rotated back to landscape before the
                            // portrait page could open — keep the article in the landscape
                            // fullscreen reader instead of dropping it onto the list.
                            if (landRoot != null && landArticleWeb != null) {
                                landStartProgress = carryProg;
                                openArticleInPane(carry);
                                enterLandFullscreenDirect();
                            } else {
                                RssBus.requestLandscapeArticle(carry, currentCategory, keyword,
                                        readFilter, 0L, carryProg);
                                consumePendingLandscapeArticle();
                            }
                            return;
                        }
                        RssArticleActivity.open(a, carry, currentCategory, keyword, readFilter, 0L, carryProg);
                    }
                });
            } else {
                root.setVisibility(View.VISIBLE);
            }
        }
    }

    /** v7.2at: reading progress (0..1) of the open landscape article, or -1 when unknown. */
    private float landReadingProgress() {
        if (landArticle == null) return -1f;
        if (landArticleFullscreen && landPagerPages > 1) {
            return landClamp01((landPagerPage - 1) / (float) (landPagerPages - 1));
        }
        if (landScrollMax > 0) return landClamp01(landScrollY / (float) landScrollMax);
        return -1f;
    }

    /** v7.2at: reports the scroll range of the ordinary (non-paged) landscape reader. */
    private static final String LAND_PROGRESS_WATCH_JS =
            "(function(){try{var w=window;if(w.__rssLandProgWatch)return;w.__rssLandProgWatch=1;"
                    + "var t=0;function rep(){try{var d=document.documentElement||document.body;"
                    + "var m=Math.max(0,((d&&d.scrollHeight)||0)-(w.innerHeight||0));"
                    + "var y=w.pageYOffset||(d&&d.scrollTop)||0;"
                    + "if(w.RssReader&&w.RssReader.onLandScroll)w.RssReader.onLandScroll(Math.round(y),Math.round(m));}catch(e){}}"
                    + "w.addEventListener('scroll',function(){if(t)return;t=setTimeout(function(){t=0;rep();},120);},{passive:true});"
                    + "rep();}catch(e){}})();";

    /** v7.2at: jumps the freshly opened landscape paged reader to the carried progress. */
    private void scheduleLandStartProgress() {
        if (landStartProgress < 0f) return;
        handler.removeCallbacks(landStartProgressRun);
        handler.postDelayed(landStartProgressRun, 560L);
    }

    private final Runnable landStartProgressRun = new Runnable() {
        @Override
        public void run() {
            if (viewDestroyed || landArticleWeb == null) {
                landStartProgress = -1f;
                return;
            }
            if (!landArticleFullscreen) {
                if (landStartProgress >= 0f) handler.postDelayed(this, 200L);
                return;
            }
            final float prog = landStartProgress;
            landStartProgress = -1f;
            if (prog <= 0.001f) return;
            evalLandJs("(function(){try{var p=window.__rssPager;if(p&&p.pages&&p.go){"
                    + "var n=p.pages();if(n>0)p.go(Math.round(" + prog + "*(n-1)));}}catch(e){}})();");
        }
    };

    /** v7.2ar: moves the category strip and the timeline back into the portrait layout. */
    private void moveLandViewsBackToPortrait() {
        if (tabs != null) {
            if (tabs.getParent() instanceof ViewGroup) {
                ((ViewGroup) tabs.getParent()).removeView(tabs);
            }
            tabs.setOrientation(LinearLayout.HORIZONTAL);
            tabs.setPadding(0, 0, 0, 0);
            applyAllTabLayouts();
            if (headerScroll != null) {
                // wrap_content height so the restored bar measures to its 48dp rows
                headerScroll.addView(tabs, new RadioGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
        if (listContainer != null && landListPane != null
                && listContainer.getParent() == landListPane) {
            landListPane.removeView(listContainer);
            RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lp.addRule(RelativeLayout.BELOW, R.id.explorer_header_scrollview);
            ((ViewGroup) root).addView(listContainer, lp);
        }
    }

    /** v7.2ar: moves the category strip and the timeline into the kept landscape shell. */
    private void attachLandToShell() {
        if (landRoot == null) return;
        RssBus.setLandArticleSink(new RssBus.LandArticleSink() {
            @Override
            public boolean openLandscapeFullscreen(RssItem it) {
                if (landRoot == null || landArticleWeb == null || it == null) return false;
                openArticleInPane(it);
                setLandFullscreen(true);
                return true;
            }
        });
        if (tabs != null && tabs.getParent() != landTabScroll) {
            if (tabs.getParent() instanceof ViewGroup) {
                ((ViewGroup) tabs.getParent()).removeView(tabs);
            }
            tabs.setOrientation(LinearLayout.VERTICAL);
            tabs.setLayoutParams(new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tabs.setPadding(0, dp(4), 0, dp(4));
            if (landTabScroll != null) landTabScroll.addView(tabs);
            applyAllTabLayouts();
        }
        if (listContainer != null && landListPane != null
                && listContainer.getParent() != landListPane) {
            if (listContainer.getParent() instanceof ViewGroup) {
                ((ViewGroup) listContainer.getParent()).removeView(listContainer);
            }
            landListPane.addView(listContainer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    /**
     * v7.2ar: puts the kept landscape shell to sleep while the portrait shell is shown — the
     * article / menu / AI / fullscreen state is reset but the views (and the WebView) stay
     * alive so rotating back does not rebuild them.
     */
    private void resetLandForPortrait() {
        landFsGen++;
        landFsGrabPending = false;
        landArticle = null;
        landArtSig = "";
        landPageLoading = false;
        // v7.2at: the reading position belongs to the page being handed over; clear it so a
        // later article starts fresh.
        landPagerPage = 0;
        landPagerPages = 0;
        landScrollY = 0;
        landScrollMax = 0;
        landStartProgress = -1f;
        if (landArticleFullscreen) {
            applyLandFullscreenState(false);
        }
        if (landArticleWeb != null) {
            try {
                landArticleWeb.stopLoading();
                landArticleWeb.onPause();
            } catch (Throwable ignored) {
            }
            landArticleWeb.setVisibility(View.GONE);
        }
        if (landArticleEmpty != null) landArticleEmpty.setVisibility(View.VISIBLE);
        hideLandMenu(false);
        cancelLandMenuHide();
        releaseLandBack();
        RssBus.setLandArticleSink(null);
        resetLandAiForPortrait();
        cancelLandTrWork();
        landTrOn = false;
        landTrMap.clear();
        if (landRoot != null) landRoot.setVisibility(View.GONE);
    }

    /** v7.2ar: cancels / hides the landscape AI panel without dropping its views. */
    private void resetLandAiForPortrait() {
        landAiGen++;
        landAiFrostGen++;
        cancelLandPaneSwitch();
        cancelLandBackPreview(false);
        if (landAiAnim != null) {
            try {
                landAiAnim.cancel();
            } catch (Throwable ignored) {
            }
            landAiAnim = null;
        }
        if (landAiReq != null) {
            try {
                landAiReq.cancel();
            } catch (Throwable ignored) {
            }
            landAiReq = null;
        }
        handler.removeCallbacks(landAiFrostRetry);
        handler.removeCallbacks(landAiFrostSettle);
        landGlassJsReady = false;
        landGlassUnsupported = false;
        landGlassLive = false;
        landGlassVisible = false;
        landGlassSentCmd = null;
        landGlassLastCmd = null;
        landGlassFsPending = false;
        landGlassHideToken++;
        landGlassHideCb = null;
        if (landAiBg != null) {
            landAiBg.setLive(false, false);
            landAiBg.clearSnapshot();
            landAiBg.setScrollOffset(0f, 0f);
        }
        landAiRequested = false;
        landAiExpanded = false;
        landAiState = "";
        landAiSummary = "";
        landAiError = "";
        landAiPlain = "";
        landAiSig = "";
        landAiArticleId = 0;
        landAiAttempt = 0;
        if (landAiBodyWrap != null) {
            landAiBodyWrap.setVisibility(View.GONE);
            landAiBodyWrap.setAlpha(1f);
            landAiBodyWrap.setTranslationY(0f);
            ViewGroup.LayoutParams lp = landAiBodyWrap.getLayoutParams();
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                landAiBodyWrap.setLayoutParams(lp);
            }
        }
        if (landAiPanel != null) {
            landAiPanel.setVisibility(View.GONE);
            landAiPanel.setAlpha(1f);
            landAiPanel.setTranslationY(0f);
        }
        if (landAiShadow != null) landAiShadow.setVisibility(View.GONE);
    }

    /** Hides the stock title bar in landscape and restores it in portrait. */
    private void applyLandscapeChrome(boolean land) {
        Activity act = getActivity();
        if (act == null) return;
        try {
            View tb = act.findViewById(R.id.title_bar_normal);
            if (tb != null) tb.setVisibility(land ? View.GONE : View.VISIBLE);
            // v7.2 fix: fake_radiogroup is the stock empty placeholder bar under the title bar;
            // the real category strip lives inside this fragment, so the placeholder must stay
            // hidden in portrait too — showing it would cover the lower half of the tabs.
            View fb = act.findViewById(R.id.fake_radiogroup);
            if (fb != null) fb.setVisibility(View.GONE);
        } catch (Throwable ignored) {
        }
        RssLandscape.setLandscapeCutout(act, land);
        if (land) {
            applyLandscapeColumnMetrics();
            applyHostInsets();
            applyLandNavInsets();
        }
        if (host != null) host.setBackgroundColor(RssColors.titleBarBg(act));
    }

    /** Real display short/long side in dp (independent of window cutout insets). */
    private float[] landScreenDp() {
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        try {
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            android.app.Activity a = getActivity();
            if (a != null) {
                android.view.WindowManager wm =
                        (android.view.WindowManager) a.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) wm.getDefaultDisplay().getRealMetrics(dm);
            }
            if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                int spx = Math.min(dm.widthPixels, dm.heightPixels);
                int lpx = Math.max(dm.widthPixels, dm.heightPixels);
                return new float[]{spx / d, lpx / d};
            }
        } catch (Throwable ignored) {
        }
        float w = getResources().getDisplayMetrics().widthPixels / d;
        float h = getResources().getDisplayMetrics().heightPixels / d;
        return new float[]{Math.min(w, h), Math.max(w, h)};
    }

    /**
     * v7.2e: sizes the left icon rail, measured tag column, tag row height and list/detail
     * split from current screen dp metrics and label widths — recomputed on entry into
     * landscape and on every configuration change so nothing is fixed to one device.
     */
    private void applyLandscapeColumnMetrics() {
        if (!landscapeMode || landRoot == null) return;
        try {
            float d = getResources().getDisplayMetrics().density;
            if (d <= 0f) d = 1f;
            float[] dims = landScreenDp();
            float shortDp = dims[0], longDp = dims[1];

            if (landSidebar != null) {
                ViewGroup.LayoutParams slp = landSidebar.getLayoutParams();
                int railW = Math.round(RssLandscape.sideRailWidthDp(shortDp) * d);
                if (slp != null && slp.width != railW) {
                    slp.width = railW;
                    landSidebar.setLayoutParams(slp);
                }
                int btnPx = Math.round(RssLandscape.sideButtonSizeDp(shortDp) * d);
                for (int i = 0; i < landSidebar.getChildCount(); i++) {
                    View c = landSidebar.getChildAt(i);
                    if (c instanceof RssSideIcon) {
                        ViewGroup.LayoutParams clp = c.getLayoutParams();
                        if (clp != null && (clp.width != btnPx || clp.height != btnPx)) {
                            clp.width = btnPx;
                            clp.height = btnPx;
                            c.setLayoutParams(clp);
                        }
                    }
                }
            }

            applyAllTabLayouts();
            float maxRowW = 0f;
            if (tabs != null) {
                for (int i = 0; i < tabs.getChildCount(); i++) {
                    View v = tabs.getChildAt(i);
                    if (v instanceof TextView) {
                        TextView tv = (TextView) v;
                        CharSequence cs = tv.getText();
                        // v7.2m: measure the pure label width; chipWidthDp adds the symmetric
                        // padding itself so large font scales never ellipsize the tag text.
                        float tw = tv.getPaint().measureText(cs != null ? cs.toString() : "");
                        if (tw > maxRowW) maxRowW = tw;
                    }
                }
            }
            int tagColW = RssLandscape.tagColumnWidthPx(maxRowW, dp(8), shortDp, d);
            if (landTabsCol != null) {
                // v7.2m: icon rail stays untouched; shift the tag column (and everything to
                // its right) left with a negative margin so the blank strip beside the rail
                // is closed and the reclaimed width goes to the article detail pane.
                ViewGroup.LayoutParams tlp = landTabsCol.getLayoutParams();
                int shiftPx = -Math.round(RssLandscape.tagShiftLeftDp(shortDp) * d);
                if (tlp instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) tlp;
                    if (llp.width != tagColW || llp.leftMargin != shiftPx) {
                        llp.width = tagColW;
                        llp.leftMargin = shiftPx;
                        landTabsCol.setLayoutParams(llp);
                    }
                } else if (tlp != null && tlp.width != tagColW) {
                    tlp.width = tagColW;
                    landTabsCol.setLayoutParams(tlp);
                }
            }

            float lw = RssLandscape.landListWeight(shortDp, longDp);
            float aw = RssLandscape.landArticleWeight(shortDp, longDp);
            if (landListPane != null && landListPane.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) landListPane.getLayoutParams();
                if (llp.weight != lw) { llp.weight = lw; landListPane.setLayoutParams(llp); }
            }
            if (landArticlePane != null && landArticlePane.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams alp = (LinearLayout.LayoutParams) landArticlePane.getLayoutParams();
                if (alp.weight != aw) { alp.weight = aw; landArticlePane.setLayoutParams(alp); }
            }

            applyLandMenuMetrics(shortDp, d);
            landRoot.requestLayout();
            if (tabs != null) {
                tabs.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!viewDestroyed && tabs != null) tabs.onTabsRebuilt();
                    }
                });
            }
        } catch (Throwable ignored) {
        }
    }

    private void buildLandscape(Context ctx) {
        Activity act = getActivity() == null ? (ctx instanceof Activity ? (Activity) ctx : null) : getActivity();
        if (ctx == null || act == null) return;
        landscapeMode = true;
        landRoot = new FrameLayout(ctx);
        landRoot.setBackgroundColor(RssColors.pageBg(ctx));
        // v7.2s: the feed home sheet opens articles straight into the fullscreen paged reader
        // while the landscape shell is alive.
        RssBus.setLandArticleSink(new RssBus.LandArticleSink() {
            @Override
            public boolean openLandscapeFullscreen(RssItem it) {
                if (landRoot == null || landArticleWeb == null || it == null) return false;
                openArticleInPane(it);
                setLandFullscreen(true);
                return true;
            }
        });
        // v7.2r: pre-Android-13 fallback — system back (key or edge swipe) leaves fullscreen
        // first instead of closing the host activity.
        landRoot.setFocusableInTouchMode(true);
        landRoot.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK
                        && event.getAction() == KeyEvent.ACTION_UP
                        && landArticleFullscreen) {
                    setLandFullscreen(false);
                    return true;
                }
                return false;
            }
        });

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        landRoot.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- left sidebar: subscribe on top, search below, settings at the bottom ----
        landSidebar = new LinearLayout(ctx);
        landSidebar.setOrientation(LinearLayout.VERTICAL);
        landSidebar.setGravity(Gravity.CENTER_HORIZONTAL);
        landSidebar.setBackgroundColor(RssColors.titleBarBg(ctx));

        landSubscribeBtn = new RssSideIcon(ctx, RssSideIcon.ICON_SUBSCRIBE);
        // v7.2b: stock title-bar icons (same glyphs / pressed state / night variants)
        landSubscribeBtn.setResIcon(R.drawable.home_account);
        landSubscribeBtn.setContentDescription("订阅管理");
        landSubscribeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLandPanel(new Intent(getActivity(), RssManageActivity.class));
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(46), dp(46));
        blp.topMargin = dp(10);
        landSidebar.addView(landSubscribeBtn, blp);

        landSearchBtn = new RssSideIcon(ctx, RssSideIcon.ICON_SEARCH);
        landSearchBtn.setResIcon(R.drawable.home_search);
        landSearchBtn.setContentDescription("搜索文章");
        landSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Activity a = getActivity();
                if (a == null || a.isFinishing()) return;
                RssDialogs.showSearchDialog(a, RssBus.searchKeyword(), new RssDialogs.KeywordCallback() {
                    @Override
                    public void onKeyword(String keyword) {
                        RssBus.notifySearchRequested(keyword);
                    }
                });
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(46), dp(46));
        slp.topMargin = dp(4);
        landSidebar.addView(landSearchBtn, slp);

        View spacer = new View(ctx);
        landSidebar.addView(spacer, new LinearLayout.LayoutParams(dp(1), 0, 1f));

        landSettingsBtn = new RssSideIcon(ctx, RssSideIcon.ICON_SETTINGS);
        landSettingsBtn.setResIcon(R.drawable.home_customize);
        landSettingsBtn.setContentDescription("设置");
        landSettingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLandPanel(new Intent(getActivity(), RssSettingsActivity.class));
            }
        });
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(dp(46), dp(46));
        stlp.bottomMargin = dp(10);
        landSidebar.addView(landSettingsBtn, stlp);

        row.addView(landSidebar, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- vertical category column right beside the sidebar ----
        landTabsCol = new LinearLayout(ctx);
        landTabsCol.setOrientation(LinearLayout.VERTICAL);
        landTabsCol.setBackgroundColor(RssColors.titleBarBg(ctx));
        landTabScroll = new ScrollView(ctx);
        landTabScroll.setFillViewport(true);
        landTabScroll.setVerticalScrollBarEnabled(false);
        landTabScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        if (tabs != null) {
            if (tabs.getParent() instanceof ViewGroup) {
                ((ViewGroup) tabs.getParent()).removeView(tabs);
            }
            tabs.setOrientation(LinearLayout.VERTICAL);
            tabs.setLayoutParams(new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tabs.setPadding(0, dp(4), 0, dp(4));
            landTabScroll.addView(tabs);
            applyAllTabLayouts();
        }
        landTabsCol.addView(landTabScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(landTabsCol, new LinearLayout.LayoutParams(dp(104), ViewGroup.LayoutParams.MATCH_PARENT));

        landTabDivider = new View(ctx);
        landTabDivider.setBackgroundColor(RssColors.divider(ctx));
        row.addView(landTabDivider, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- feed list (original timeline list, unchanged row style) ----
        landListPane = new FrameLayout(ctx);
        landListPane.setBackgroundColor(RssColors.pageBg(ctx));
        if (listContainer != null) {
            if (listContainer.getParent() instanceof ViewGroup) {
                ((ViewGroup) listContainer.getParent()).removeView(listContainer);
            }
            landListPane.addView(listContainer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        row.addView(landListPane, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f));

        landListDivider = new View(ctx);
        landListDivider.setBackgroundColor(RssColors.divider(ctx));
        row.addView(landListDivider, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- article detail pane ----
        // v7.2c: the header floats over the body, so in fullscreen it can slide away and
        // leave the paged article filling the whole pane.
        landArticlePane = new FrameLayout(ctx);
        landArticlePane.setBackgroundColor(RssColors.pageBg(ctx));

        FrameLayout body = new FrameLayout(ctx);
        // v7.2b: the WebView itself stays transparent; the pane behind it carries the page
        // colour, so an empty detail pane follows an in-place day/night switch (WebView
        // paints its own white when it has no page loaded).
        body.setBackgroundColor(RssColors.pageBg(ctx));
        landArticleBody = body;
        landArticleWeb = new WebView(ctx);
        configureLandWeb(ctx);
        landArticleEmpty = new TextView(ctx);
        landArticleEmpty.setText("从左侧列表选择一篇文章");
        landArticleEmpty.setTextColor(RssColors.summary(ctx));
        landArticleEmpty.setTextSize(14f);
        landArticleEmpty.setGravity(Gravity.CENTER);
        body.addView(landArticleWeb, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(landArticleEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams bodyLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        bodyLp.topMargin = 0;
        landArticlePane.addView(body, bodyLp);

        // v7.2o: always-visible horizontal toolbar centred at the top of the article pane,
        // directly above the article body (no folding, no edge drawer). The article body
        // reserves its own top space so the toolbar never covers the text.
        landMenuPanel = new LinearLayout(ctx);
        landMenuPanel.setOrientation(LinearLayout.HORIZONTAL);
        landMenuPanel.setGravity(Gravity.CENTER_VERTICAL);
        int cardPad = dp(2);
        landMenuPanel.setPadding(cardPad, cardPad, cardPad, cardPad);

        landFullscreenBtn = new RssSideIcon(ctx, RssSideIcon.ICON_FULLSCREEN);
        landFullscreenBtn.setContentDescription("全屏阅读");
        landFullscreenBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLandFullscreen(!landArticleFullscreen);
            }
        });
        landMenuPanel.addView(landFullscreenBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        landMenuPanel.addView(makeLandMenuVDivider(ctx));

        landTranslateBtn = new RssSideIcon(ctx, RssSideIcon.ICON_SUBSCRIBE);
        landTranslateBtn.setResIcon(iconRes(R.drawable.standard_icon_share_selector,
                "rss_ic_translate_selector"));
        landTranslateBtn.setContentDescription("AI 翻译");
        landTranslateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLandTranslate();
            }
        });
        landMenuPanel.addView(landTranslateBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        landMenuPanel.addView(makeLandMenuVDivider(ctx));

        landMoreBtn = new RssSideIcon(ctx, RssSideIcon.ICON_SUBSCRIBE);
        landMoreBtn.setResIcon(iconRes(R.drawable.ic_more_normal, "rss_ic_more_selector"));
        landMoreBtn.setContentDescription("更多");
        landMoreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Activity a = getActivity();
                if (a == null || a.isFinishing() || landArticle == null) return;
                RssDialogs.showArticleMenu(a, landArticle, null);
            }
        });
        landMenuPanel.addView(landMoreBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        // Clipping is relaxed on every ancestor so the toolbar's elevation shadow is never
        // cut off.
        landMenuDock = new FrameLayout(ctx);
        landMenuDock.setClipChildren(false);
        landMenuDock.setClipToPadding(false);
        landMenuDock.addView(landMenuPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (Build.VERSION.SDK_INT >= 21) {
            // v7.2q: a whisper of elevation instead of a heavy floating card
            landMenuPanel.setElevation(dp(2));
        }
        applyLandMenuPanelBg();
        landArticlePane.setClipChildren(false);
        landArticlePane.setClipToPadding(false);
        if (landRoot != null) {
            landRoot.setClipChildren(false);
            landRoot.setClipToPadding(false);
        }
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        dockLp.topMargin = dp(8);
        landMenuDock.setVisibility(View.INVISIBLE);
        landMenuDock.setAlpha(0f);
        landArticlePane.addView(landMenuDock, dockLp);
        // v7.2s: AI summary panel floating at the bottom of the article pane (full width in
        // the three-pane layout, right half in fullscreen paged reading).
        buildLandAiPanel(ctx);
        landArticlePane.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) applyLandAiLayout();
            }
        });

        row.addView(landArticlePane, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f));
        applyLandArticleChrome();
    }

    private void configureLandWeb(final Context ctx) {
        if (landArticleWeb == null) return;
        landArticleWeb.setBackgroundColor(Color.TRANSPARENT);
        landArticleWeb.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings ws = landArticleWeb.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(false);
        ws.setLoadsImagesAutomatically(true);
        ws.setBlockNetworkImage(false);
        ws.setAllowFileAccess(true);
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
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            }
        } catch (Throwable ignored) {
        }
        // v7.2c: lets the paged reader report taps (toggle the floating header)
        try {
            landArticleWeb.addJavascriptInterface(new LandReaderBridge(), "RssReader");
        } catch (Throwable ignored) {
        }
        // v7.2h: non-paged (normal) article taps bring back the dimmed floating menu;
        // fullscreen paged taps are reported by the JS bridge above.
        landArticleWeb.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private long downAt;
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (landArticleFullscreen) return false;
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX = ev.getX();
                    downY = ev.getY();
                    downAt = System.currentTimeMillis();
                } else if (a == MotionEvent.ACTION_UP
                        && System.currentTimeMillis() - downAt < 500L
                        && Math.abs(ev.getX() - downX) < dp(8)
                        && Math.abs(ev.getY() - downY) < dp(8)) {
                    // v7.2p: a plain tap on the article toggles the floating toolbar.
                    toggleLandMenu();
                }
                return false;
            }
        });
        landArticleWeb.setWebChromeClient(new WebChromeClient());
        landArticleWeb.setWebViewClient(new WebViewClient() {
            // v7.2s: images in the landscape pane go through the same proxy as the portrait
            // article page (article Referer + browser UA + disk cache), so CDNs that reject
            // hotlink requests (e.g. cdnfile.sspai.com → 403) load here too.
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    if (request != null && request.getUrl() != null) {
                        Context c = getActivity() != null ? getActivity().getApplicationContext() : null;
                        RssItem target = landArticle;
                        return RssImageProxy.fetch(c, target, request.getUrl().toString(),
                                request.getRequestHeaders());
                    }
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                try {
                    Context c = getActivity() != null ? getActivity().getApplicationContext() : null;
                    RssItem target = landArticle;
                    return RssImageProxy.fetch(c, target, url, null);
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, url);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                landPageLoading = true;
                landAiFrostGen++;
                landGlassYPx = 0f;
                landGlassXPx = 0f;
                landGlassLastCmd = null;
                landFrostCapYPx = 0f;
                landFrostCapXPx = 0f;
                landGlassJsReady = false;
                landGlassUnsupported = false;
                landGlassLive = false;
                landGlassVisible = false;
                landGlassSentCmd = null;
                landGlassFsPending = false;
                landGlassHideToken++;
                landGlassHideCb = null;
                if (landAiBg != null) {
                    landAiBg.setLive(false, false);
                    landAiBg.clearSnapshot();
                    landAiBg.setScrollOffset(0f, 0f);
                }
                handler.removeCallbacks(landAiFrostSettle);
                handler.removeCallbacks(landAiFrostRetry);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                landPageLoading = false;
                if (landArticleFullscreen) injectPaged(true);
                else clearLandMenuTextClearance();
                applyLandAiArticlePad();
                // v7.2ar: if the font / theme preference changed while the page was loading,
                // restyle the freshly loaded document in place before anything else runs.
                applyArticleStyleLive();
                // v7.2at: watch the reading position (scroll range for the three-pane reader;
                // the paged reader reports its page through the bridge).
                evalLandJs(LAND_PROGRESS_WATCH_JS);
                scheduleLandStartProgress();
                syncLandAiGlass();
                refreshLandGlassLive();
                scheduleLandAiFrostCapture(420L);
                if (landTrOn) requestLandTrParagraphs();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return false;
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    Activity a = getActivity();
                    if (a != null) RssDialogs.openBrowser(a, url);
                    return true;
                }
                return false;
            }
        });
    }

    private void openLandPanel(Intent intent) {
        Activity act = getActivity();
        if (act == null || act.isFinishing() || landRoot == null || intent == null) return;
        // v7.2b: the panel slides in over the home page; nothing on the home side moves
        RssLandscape.openLeftPanel(act, landRoot, intent);
    }

    private void openArticleInPane(final RssItem it) {
        if (it == null || landArticleWeb == null) return;
        final Activity act = getActivity();
        if (act == null) return;
        boolean sameArticle = landArticle != null && landArticle.id == it.id;
        if (!sameArticle) {
            resetLandTranslate();
            // v7.2ad: restore the article's session translation toggle, shared with the
            // portrait article page, so rotating between orientations (or coming back to an
            // article translated elsewhere) keeps translation on/off instead of flipping it.
            Boolean trRemembered = RssArticleActivity.sessionTranslateChoice(it);
            if (trRemembered != null && RssAi.isTranslateConfigured(act)) {
                landTrOn = trRemembered.booleanValue();
                refreshLandTranslateButton();
            }
        }
        landPageLoading = true;
        landArticle = it;
        // v7.2at: a new document starts with an unknown reading position.
        landPagerPage = 0;
        landPagerPages = 0;
        landScrollY = 0;
        landScrollMax = 0;
        if (landArticleEmpty != null) landArticleEmpty.setVisibility(View.GONE);
        landArticleWeb.setVisibility(View.VISIBLE);
        showLandMenuTemporarily();
        final Context app = act.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssItem full = null;
                try {
                    RssStore store = RssStore.get(app);
                    full = store.getArticle(it.id);
                    // v7.2s: feeds like sspai ship only an excerpt — upgrade with the original
                    // page in the background, same as the portrait article page does.
                    if (full != null && RssService.needsFullContent(full)) {
                        String upgraded = RssService.fetchFullContent(app, full);
                        if (upgraded != null) {
                            RssItem again = store.getArticle(it.id);
                            if (again != null) full = again;
                        }
                    }
                } catch (Throwable ignored) {
                }
                final RssItem use = full != null ? full : it;
                final String styleSig = articleStyleSig(app);
                final String html = RssLandscapeArticle.buildHtml(app, use);
                final String plain = RssLandscapeArticle.buildPlain(app, use);
                final String aiSig = RssTranslate.cacheSig(
                        RssPrefs.aiUrl(app), RssPrefs.aiModel(app), RssPrefs.aiPrompt(app));
                final String cachedAi = (use.id > 0 && aiSig.equals(use.aiSig) && use.aiSummary != null)
                        ? use.aiSummary.trim() : "";
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (viewDestroyed || landArticleWeb == null || landArticle != it) return;
                        landArtSig = styleSig;
                        landArticleWeb.loadDataWithBaseURL("file:///android_asset/", html,
                                "text/html", "utf-8", null);
                        landArticleWeb.clearHistory();
                        setLandAiArticle(use, plain, aiSig, cachedAi);
                    }
                });
            }
        }).start();
    }

    /** v7.2ar: typography + night signature of the landscape article preferences. */
    private static String articleStyleSig(Context c) {
        return RssPrefs.articleFontClass(c) + "|" + RssPrefs.articleFontFamily(c) + "|"
                + RssPrefs.articleFontWeight(c) + "|" + RssColors.isNight(c);
    }

    /** v7.2ar: true while the landscape shell is the live page (used by the settings panel). */
    public boolean isLandscapeShellActive() {
        return landscapeMode && landRoot != null && !viewDestroyed;
    }

    /**
     * v7.2ar: re-applies the current article typography / night palette to the open landscape
     * article in place. Called while the landscape settings panel is open (the article pane
     * stays visible beside it) and as a catch-up when the home page resumes. The document is
     * not reloaded: the addressable style blocks and body class are updated through JS, then
     * the frosted clone and the pager relayout, so the change is immediate and keeps the
     * current page / scroll position.
     */
    public void applyArticleStyleLive() {
        final Activity act = getActivity();
        if (act == null || viewDestroyed || landRoot == null || landArticle == null
                || landArticleWeb == null || landPageLoading) return;
        final RssItem it = landArticle;
        final Context app = act.getApplicationContext();
        final String sig = articleStyleSig(app);
        if (sig.equals(landArtSig)) return;
        landArtSig = sig;
        // building the stylesheet cleans the article HTML again — keep it off the UI thread
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String js;
                try {
                    js = RssLandscapeArticle.styleUpdateJs(app, it);
                } catch (Throwable t) {
                    return;
                }
                if (js == null || js.length() == 0) return;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (viewDestroyed || landArticleWeb == null || landArticle != it) return;
                        evalLandJs(js);
                    }
                });
            }
        }).start();
    }

    /** v7.2r: drops the fullscreen back callback (leaving fullscreen / teardown). */
    private void releaseLandBack() {
        // v7.2t: do not snap preview transforms here — leaving fullscreen via a back swipe
        // continues its transition from the gesture's current scale/alpha.
        if (landBackAnim != null) {
            ValueAnimator a = landBackAnim;
            landBackAnim = null;
            a.removeAllListeners();
            a.cancel();
        }
        if (landBackToken != null) {
            RssBackCompat.unregister(getActivity(), landBackToken);
            landBackToken = null;
        }
    }

    private void setLandFullscreen(boolean on) {
        if (landArticlePane == null || landSidebar == null) return;
        if (on && landArticle == null) return;
        if (landArticleFullscreen == on) return;
        final int gen = ++landFsGen;
        // v7.2ac: grab the actual on-screen frame first (PixelCopy, includes the live frosted
        // panel, its shadow and the toolbar) so there is neither an async glass-hide wait nor
        // any jump at the start of the transition. Only the legacy path falls back to the
        // software snapshot + hide handshake below.
        if (Build.VERSION.SDK_INT >= 26 && tryGrabLandSceneThen(on, gen)) return;
        setLandFullscreenLegacy(on);
    }

    /**
     * v7.2av: deterministic fullscreen entry for an article opened together with the landscape
     * shell (portrait -> landscape handoff, feed home sheet, or a rotation that flipped back to
     * landscape before the portrait page could open). There is no previous landscape scene to
     * animate from and the shell may not be laid out yet, so the paged state is applied
     * synchronously instead of going through the PixelCopy / legacy glass-hide handshake —
     * which could be delayed or dropped by a rotation landing in between, leaving the reader
     * on the three-column list.
     */
    private void enterLandFullscreenDirect() {
        if (landArticlePane == null || landSidebar == null) return;
        if (landArticle == null) return;
        if (landArticleFullscreen) {
            ensureLandFullscreenLayout();
        } else {
            applyLandFullscreenState(true);
        }
        landFsKeepLive = false;
        injectPaged(true);
        if (landRoot != null) {
            landRoot.requestLayout();
            showLandMenuTemporarily();
        }
    }

    /**
     * v7.2av: re-asserts the hidden side columns / visible paged reader while the fullscreen
     * flag is on, so a layout pass or chrome refresh can never leave the three-column shell
     * showing while the state still says fullscreen.
     */
    private void ensureLandFullscreenLayout() {
        if (!landArticleFullscreen) return;
        int gone = View.GONE;
        if (landSidebar != null && landSidebar.getVisibility() != gone) landSidebar.setVisibility(gone);
        if (landTabsCol != null && landTabsCol.getVisibility() != gone) landTabsCol.setVisibility(gone);
        if (landListPane != null && landListPane.getVisibility() != gone) landListPane.setVisibility(gone);
        if (landTabDivider != null && landTabDivider.getVisibility() != gone) landTabDivider.setVisibility(gone);
        if (landListDivider != null && landListDivider.getVisibility() != gone) landListDivider.setVisibility(gone);
        if (landArticleWeb != null && landArticleWeb.getVisibility() != View.VISIBLE) {
            landArticleWeb.setVisibility(View.VISIBLE);
        }
        if (landArticleEmpty != null && landArticleEmpty.getVisibility() != View.GONE) {
            landArticleEmpty.setVisibility(View.GONE);
        }
        if (landFullscreenBtn != null) {
            landFullscreenBtn.setIcon(RssSideIcon.ICON_EXIT_FULLSCREEN);
            landFullscreenBtn.setContentDescription("退出全屏");
        }
        if (landRoot != null) landRoot.requestLayout();
    }

    /** v7.2ac: pre-API-26 / grab-failure fallback — hide the live layer, snapshot, then switch. */
    private void setLandFullscreenLegacy(final boolean on) {
        if (landArticlePane == null || landSidebar == null) return;
        if (on && landArticle == null) return;
        if (landArticleFullscreen == on) return;
        if (landGlassLive || landGlassVisible
                || (landAiBg != null && landAiBg.liveMix() > 0.001f)) {
            final int gen = ++landFsGen;
            landFsGrabPending = false;
            landGlassFsPending = true;
            disableLandGlassForFallback(true);
            hideLandGlassThen(new Runnable() {
                @Override
                public void run() {
                    landGlassFsPending = false;
                    // v7.2av: ignore a hide handshake that a newer fullscreen request or a
                    // rotation (portrait reset) has already superseded.
                    if (!viewDestroyed && gen == landFsGen) setLandFullscreenLegacy(on);
                }
            });
            return;
        }
        landFsKeepLive = false;
        applyLandFullscreenState(on);
        animateLandFullscreenSwitch(on, captureLandSwitchSnapshot());
    }

    /**
     * v7.2ac: requests a pixel copy of the whole landscape scene as it is on screen right now
     * (WebView live glass, AI panel, shadow and toolbar included). Returns true while the grab
     * is in flight; the callback performs the layout switch with that exact frame.
     */
    private boolean tryGrabLandSceneThen(final boolean on, final int gen) {
        final Activity act = getActivity();
        if (act == null || landRoot == null) return false;
        if (gen != landFsGen) return true;
        final int w = landRoot.getWidth(), h = landRoot.getHeight();
        if (w <= 0 || h <= 0) return false;
        if (landFsGrabPending && landFsGrabGen == gen) return true;
        final Bitmap bmp;
        try {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (Throwable t) {
            return false;
        }
        final int[] rl = new int[2], al = new int[2];
        landRoot.getLocationInWindow(rl);
        float px = w * 0.5f, py = h * 0.5f;
        if (landArticlePane != null && landArticlePane.getWidth() > 0) {
            landArticlePane.getLocationInWindow(al);
            px = (al[0] - rl[0]) + landArticlePane.getWidth() * 0.5f;
            py = (al[1] - rl[1]) + landArticlePane.getHeight() * 0.5f;
        }
        final float pivotX = px, pivotY = py;
        landFsGrabPending = true;
        landFsGrabGen = gen;
        try {
            android.graphics.Rect src = new android.graphics.Rect(
                    rl[0], rl[1], rl[0] + w, rl[1] + h);
            android.view.PixelCopy.request(act.getWindow(), src, bmp,
                    new android.view.PixelCopy.OnPixelCopyFinishedListener() {
                        @Override
                        public void onPixelCopyFinished(int result) {
                            if (landFsGrabGen == gen) landFsGrabPending = false;
                            // v7.2av: a stale grab (newer request / rotation) must never
                            // flip the fullscreen state.
                            if (gen != landFsGen || viewDestroyed || landRoot == null
                                    || landArticlePane == null
                                    || landArticleFullscreen == on || (on && landArticle == null)) {
                                recycleLandShot(bmp);
                                return;
                            }
                            if (result == android.view.PixelCopy.SUCCESS) {
                                boolean wasLive = landGlassLive || landGlassVisible
                                        || (landAiBg != null && landAiBg.liveMix() > 0.001f);
                                applyLandFullscreenState(on);
                                landFsKeepLive = wasLive;
                                animateLandFullscreenSwitchClean(on, bmp, pivotX, pivotY);
                            } else {
                                recycleLandShot(bmp);
                                setLandFullscreenLegacy(on);
                            }
                        }
                    }, handler);
            return true;
        } catch (Throwable t) {
            if (landFsGrabGen == gen) landFsGrabPending = false;
            recycleLandShot(bmp);
            return false;
        }
    }

    private static void recycleLandShot(Bitmap b) {
        if (b == null) return;
        try {
            if (!b.isRecycled()) b.recycle();
        } catch (Throwable ignored) {
        }
    }

    /**
     * v7.2ac: mutates fullscreen visibility / chrome / insets / panel dock. Callers capture the
     * outgoing frame before this so the new layout can be fully settled underneath it.
     */
    private void applyLandFullscreenState(boolean on) {
        if (landPaneAnim != null || landSwitchOverlay != null) cancelLandPaneSwitch();
        landArticleFullscreen = on;
        int vis = on ? View.GONE : View.VISIBLE;
        landSidebar.setVisibility(vis);
        landTabsCol.setVisibility(vis);
        landListPane.setVisibility(vis);
        if (landTabDivider != null) landTabDivider.setVisibility(vis);
        if (landListDivider != null) landListDivider.setVisibility(vis);
        if (landFullscreenBtn != null) {
            landFullscreenBtn.setIcon(on ? RssSideIcon.ICON_EXIT_FULLSCREEN : RssSideIcon.ICON_FULLSCREEN);
            landFullscreenBtn.setContentDescription(on ? "退出全屏" : "全屏阅读");
        }
        // v7.2r: side-swipe back leaves fullscreen instead of closing the app
        if (on) {
            if (landBackToken == null) {
                landBackToken = RssBackCompat.register(getActivity(), new Runnable() {
                    @Override
                    public void run() {
                        if (landArticleFullscreen) setLandFullscreen(false);
                    }
                }, landBackPreviewListener);
            }
            if (landRoot != null) landRoot.requestFocus();
        } else {
            releaseLandBack();
        }
        // keep the floating toolbar out of the scene transition; it fades in gently once landed
        hideLandMenu(false);
        applyLandArticleChrome();
        applyLandNavInsets();
        applyLandAiArticlePad();
    }

    // ---- v7.2t: smooth fullscreen enter/exit transitions and finger-following back swipe ----

    /** v7.2u: draws landRoot into a standalone bitmap (excluding AI panel, shadow and toolbar). */
    private Bitmap captureLandSwitchSnapshot() {
        if (landRoot == null || landRoot.getWidth() <= 0 || landRoot.getHeight() <= 0) return null;
        int w = landRoot.getWidth(), h = landRoot.getHeight();
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            int pv = landAiPanel != null ? landAiPanel.getVisibility() : -1;
            int sv = landAiShadow != null ? landAiShadow.getVisibility() : -1;
            int mv = landMenuDock != null ? landMenuDock.getVisibility() : -1;
            if (landAiPanel != null) landAiPanel.setVisibility(View.INVISIBLE);
            if (landAiShadow != null) landAiShadow.setVisibility(View.INVISIBLE);
            if (landMenuDock != null) landMenuDock.setVisibility(View.INVISIBLE);
            try {
                Canvas c = new Canvas(bmp);
                landRoot.draw(c);
            } finally {
                if (landAiPanel != null && pv >= 0) landAiPanel.setVisibility(pv);
                if (landAiShadow != null && sv >= 0) landAiShadow.setVisibility(sv);
                if (landMenuDock != null && mv >= 0) landMenuDock.setVisibility(mv);
            }
            return bmp;
        } catch (Throwable t) {
            if (bmp != null) {
                try {
                    bmp.recycle();
                } catch (Throwable ignored) {
                }
            }
            return null;
        }
    }

    private void clearLandSwitchOverlay() {
        if (landSwitchOverlay != null) {
            try {
                ViewGroup p = (ViewGroup) landSwitchOverlay.getParent();
                if (p != null) p.removeView(landSwitchOverlay);
            } catch (Throwable ignored) {
            }
            landSwitchOverlay.setImageDrawable(null);
            landSwitchOverlay = null;
        }
        if (landSwitchShot != null) {
            try {
                if (!landSwitchShot.isRecycled()) landSwitchShot.recycle();
            } catch (Throwable ignored) {
            }
            landSwitchShot = null;
        }
        if (landAiPanel != null && landArticleWeb != null) {
            scheduleLandAiFrostCapture(380L);
        }
    }

    private void cancelLandPaneSwitch() {
        if (landPaneAnim != null) {
            ValueAnimator a = landPaneAnim;
            landPaneAnim = null;
            a.removeAllListeners();
            a.cancel();
        }
        landFsKeepLive = false;
        clearLandSwitchOverlay();
        resetLandSwitchTransforms();
        refreshLandGlassLive();
    }

    private void resetLandSwitchTransforms() {
        View[] vs = {landSidebar, landTabsCol, landListPane, landTabDivider, landListDivider,
                landArticleBody, landAiPanel};
        for (View v : vs) {
            if (v == null) continue;
            v.setAlpha(1f);
            v.setTranslationX(0f);
            v.setTranslationY(0f);
            v.setScaleX(1f);
            v.setScaleY(1f);
        }
        syncLandAiShadow();
    }

    private static float landClamp01(float f) {
        return f < 0f ? 0f : (f > 1f ? 1f : f);
    }

    /** Hermite smoothstep with clamped [edge0, edge1] — zero slope at both ends for velvety alpha ramps. */
    private static float landSmoothstep(float edge0, float edge1, float x) {
        if (edge1 <= edge0) return x < edge0 ? 0f : 1f;
        float u = landClamp01((x - edge0) / (edge1 - edge0));
        return u * u * (3f - 2f * u);
    }

    /**
     * v7.2u: smooth fullscreen <-> three-pane scene transition.
     * The outgoing frame is held on an opaque snapshot overlay while the new layout is
     * measured/laid out synchronously and the paged JS runs against the final WebView size
     * (so there is no async reflow flash or double-ghost). Then, with the Material ease-in-out
     * curve, the old scene gently recedes (enter: scale -> 0.94, fade out) or lifts (exit:
     * scale -> 1.05, fade out) to reveal the crisp new page already settling from its own
     * subtle scale; exiting columns stagger-fade in from a slight left offset, and the AI
     * panel (plus its ambient shadow) fades into its new dock while staying pixel-aligned with the CSS glass. Pure render transforms per
     * frame — zero layout passes during the animation itself.
     */
    private void animateLandFullscreenSwitch(final boolean entering, Bitmap shot) {
        if (landPaneAnim != null) {
            ValueAnimator prev = landPaneAnim;
            landPaneAnim = null;
            prev.removeAllListeners();
            prev.cancel();
        }
        clearLandSwitchOverlay();
        resetLandSwitchTransforms();
        if (landRoot == null || viewDestroyed) {
            if (shot != null && !shot.isRecycled()) shot.recycle();
            return;
        }

        // place overlay on top, then force one synchronous layout of the NEW structure so
        // WebView dimensions are final before paged JS runs
        landSwitchShot = shot;
        final View[] cols = {landSidebar, landTabsCol, landListPane, landTabDivider, landListDivider};
        if (shot != null && !shot.isRecycled()) {
            landSwitchOverlay = new ImageView(landRoot.getContext());
            landSwitchOverlay.setImageBitmap(shot);
            landSwitchOverlay.setScaleType(ImageView.ScaleType.FIT_XY);
            landSwitchOverlay.setClickable(false);
            landSwitchOverlay.setFocusable(false);
            FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            landRoot.addView(landSwitchOverlay, olp);
        }
        int rw = landRoot.getWidth(), rh = landRoot.getHeight();
        if (rw > 0 && rh > 0) {
            for (int pass = 0; pass < 2; pass++) {
                landRoot.measure(View.MeasureSpec.makeMeasureSpec(rw, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(rh, View.MeasureSpec.EXACTLY));
                landRoot.layout(landRoot.getLeft(), landRoot.getTop(), landRoot.getRight(), landRoot.getBottom());
            }
        }
        if (landSwitchOverlay != null) {
            landSwitchOverlay.setPivotX(landSwitchOverlay.getWidth() * 0.5f);
            landSwitchOverlay.setPivotY(landSwitchOverlay.getHeight() * 0.46f);
            landSwitchOverlay.setAlpha(1f);
        }
        // set JS paging on the final WebView geometry (FIFO after __rssBottomInset)
        injectPaged(entering);
        syncLandAiGlass();

        // initial transforms of the NEW content — fully covered by the opaque snapshot
        final View body = landArticleBody;
        if (body != null) {
            body.setPivotX(body.getWidth() * 0.5f);
            body.setPivotY(body.getHeight() * 0.5f);
            float bs0 = entering ? 1.03f : 0.98f;
            body.setScaleX(bs0);
            body.setScaleY(bs0);
            body.setAlpha(shot != null ? 0f : 1f);
            body.setTranslationX(0f);
        }
        for (View v : cols) {
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            v.setAlpha(entering ? 1f : 0f);
            v.setTranslationX(entering ? 0f : -dp(14));
        }
        if (landAiPanel != null && landAiPanel.getVisibility() == View.VISIBLE) {
            // keep panel translation at 0 so native veil and CSS glass stay pixel-aligned
            landAiPanel.setAlpha(0f);
            landAiPanel.setTranslationY(0f);
        }
        syncLandAiShadow();

        final float bodyScale0 = entering ? 1.03f : 0.98f;
        final float colSlide = dp(14);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        landPaneAnim = a;
        a.setDuration(entering ? 460L : 480L);
        if (Build.VERSION.SDK_INT >= 21) {
            a.setInterpolator(new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        } else {
            a.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                float t = (Float) anim.getAnimatedValue();
                if (landSwitchOverlay != null) {
                    // sequenced smoothstep fade: outgoing layer clears by t=0.80 so the
                    // two unrelated layouts never peak together as a muddy 50/50 double image
                    landSwitchOverlay.setAlpha(1f - landSmoothstep(0.04f, 0.80f, t));
                    float os = entering ? (1f - 0.045f * t) : (1f + 0.03f * t);
                    landSwitchOverlay.setScaleX(os);
                    landSwitchOverlay.setScaleY(os);
                }
                if (body != null) {
                    float bs = bodyScale0 + (1f - bodyScale0) * t;
                    body.setScaleX(bs);
                    body.setScaleY(bs);
                    body.setAlpha(landSmoothstep(0.14f, 0.92f, t));
                }
                if (!entering) {
                    for (int i = 0; i < cols.length; i++) {
                        View v = cols[i];
                        if (v == null || v.getVisibility() != View.VISIBLE) continue;
                        float ct = landSmoothstep(0.16f + i * 0.04f, 0.78f + i * 0.04f, t);
                        v.setAlpha(ct);
                        v.setTranslationX(-colSlide * (1f - ct));
                    }
                }
                if (landAiPanel != null && landAiPanel.getVisibility() == View.VISIBLE) {
                    landAiPanel.setAlpha(landSmoothstep(0.22f, 0.95f, t));
                    syncLandAiShadow();
                }
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            private void finish(Animator anim) {
                if (landPaneAnim != anim) return;
                landPaneAnim = null;
                clearLandSwitchOverlay();
                resetLandSwitchTransforms();
                syncLandAiGlass();
                refreshLandGlassLive();
                // restore floating toolbar after the scene has landed, as before
                if (!viewDestroyed && landArticle != null && landRoot != null) {
                    showLandMenuTemporarily();
                }
            }

            @Override
            public void onAnimationEnd(Animator anim) {
                finish(anim);
            }

            @Override
            public void onAnimationCancel(Animator anim) {
                finish(anim);
            }
        });
        a.start();
    }

    /**
     * v7.2ac: clean fullscreen enter/exit transition. The held frame is a pixel-accurate grab
     * of the previous screen (live frosted panel, shadow and toolbar included) laid over the
     * already-settled new layout. Only the outgoing frame dissolves — with a subtle recede on
     * enter / lift on exit — while the incoming scene stays static and crisp underneath: no
     * double scale, no resampled text during the fade, no panel flash and no wait for an async
     * glass hide. The live frosted layer (when it was active) is kept on and re-placed onto
     * the final panel rect under the opaque frame, so the panel's real-time glass never swaps
     * through the fallback snapshot.
     */
    private void animateLandFullscreenSwitchClean(final boolean entering, Bitmap shot,
                                                  final float pivotX, final float pivotY) {
        clearLandSwitchOverlay();
        resetLandSwitchTransforms();
        if (landRoot == null || viewDestroyed) {
            recycleLandShot(shot);
            landFsKeepLive = false;
            return;
        }
        landSwitchShot = shot;
        if (shot != null && !shot.isRecycled()) {
            landSwitchOverlay = new ImageView(landRoot.getContext());
            landSwitchOverlay.setImageBitmap(shot);
            landSwitchOverlay.setScaleType(ImageView.ScaleType.FIT_XY);
            landSwitchOverlay.setClickable(false);
            landSwitchOverlay.setFocusable(false);
            FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            landRoot.addView(landSwitchOverlay, olp);
        }
        int rw = landRoot.getWidth(), rh = landRoot.getHeight();
        if (rw > 0 && rh > 0) {
            for (int pass = 0; pass < 2; pass++) {
                landRoot.measure(View.MeasureSpec.makeMeasureSpec(rw, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(rh, View.MeasureSpec.EXACTLY));
                landRoot.layout(landRoot.getLeft(), landRoot.getTop(), landRoot.getRight(), landRoot.getBottom());
            }
        }
        if (landSwitchOverlay != null) {
            landSwitchOverlay.setPivotX(pivotX);
            landSwitchOverlay.setPivotY(pivotY);
            landSwitchOverlay.setAlpha(1f);
            landSwitchOverlay.setScaleX(1f);
            landSwitchOverlay.setScaleY(1f);
        }
        // set JS paging on the final WebView geometry (FIFO after __rssBottomInset), then
        // re-place the live frosted layer onto the new panel rect while the grab still covers it
        injectPaged(entering);
        syncLandAiGlass();
        refreshLandGlassLive();
        syncLandAiShadow();

        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        landPaneAnim = a;
        a.setDuration(entering ? 400L : 360L);
        if (Build.VERSION.SDK_INT >= 21) {
            a.setInterpolator(new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        } else {
            a.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                float t = (Float) anim.getAnimatedValue();
                if (landSwitchOverlay != null) {
                    // outgoing frame dissolves with a soft start/landing; subtle scale gives
                    // direction (enter: recedes into the article, exit: lifts back out)
                    landSwitchOverlay.setAlpha(1f - landSmoothstep(0.02f, 0.92f, t));
                    float st = landSmoothstep(0f, 1f, t);
                    float sc = entering ? (1f - 0.03f * st) : (1f + 0.025f * st);
                    landSwitchOverlay.setScaleX(sc);
                    landSwitchOverlay.setScaleY(sc);
                }
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            private void finish(Animator anim) {
                if (landPaneAnim != anim) return;
                landPaneAnim = null;
                landFsKeepLive = false;
                clearLandSwitchOverlay();
                resetLandSwitchTransforms();
                syncLandAiGlass();
                refreshLandGlassLive();
                // restore floating toolbar after the scene has landed, as before
                if (!viewDestroyed && landArticle != null && landRoot != null) {
                    showLandMenuTemporarily();
                }
            }

            @Override
            public void onAnimationEnd(Animator anim) {
                finish(anim);
            }

            @Override
            public void onAnimationCancel(Animator anim) {
                finish(anim);
            }
        });
        a.start();
    }

    private final RssBackCompat.SwipePreviewListener landBackPreviewListener =
            new RssBackCompat.SwipePreviewListener() {
                @Override
                public void onBackSwipeStart() {
                    runOnUi(new Runnable() {
                        @Override
                        public void run() {
                            if (viewDestroyed || !landArticleFullscreen) return;
                            // v7.2t: the floating toolbar is not part of the preview transform —
                            // hide it at gesture start so it never floats unscaled over a scaling article
                            hideLandMenu(false);
                            cancelLandPaneSwitch();
                            cancelLandBackPreview(false);
                            prepareLandFallbackForAnim();
                        }
                    });
                }

                @Override
                public void onBackSwipeProgress(final float progress,
                                                final boolean fromRightEdge) {
                    runOnUi(new Runnable() {
                        @Override
                        public void run() {
                            if (viewDestroyed || !landArticleFullscreen) return;
                            float p = Math.max(0f, Math.min(1f, progress));
                            float dir = fromRightEdge ? -1f : 1f;
                            View[] vs = {landArticleBody, landAiPanel};
                            for (View v : vs) {
                                if (v == null) continue;
                                if (v.getWidth() > 0) v.setPivotX(v.getWidth() * 0.5f);
                                if (v.getHeight() > 0) v.setPivotY(v.getHeight() * 0.5f);
                                float s = 1f - 0.065f * p;
                                v.setScaleX(s);
                                v.setScaleY(s);
                                v.setAlpha(1f - 0.18f * p);
                                v.setTranslationX(dir * dp(20) * p);
                            }
                        }
                    });
                }

                @Override
                public void onBackSwipeCancel() {
                    runOnUi(new Runnable() {
                        @Override
                        public void run() {
                            if (!viewDestroyed) cancelLandBackPreview(true);
                        }
                    });
                }
            };

    /** v7.2t: springs the finger-following preview back to rest (or snaps immediately). */
    private void cancelLandBackPreview(boolean animate) {
        if (landBackAnim != null) {
            ValueAnimator a = landBackAnim;
            landBackAnim = null;
            a.cancel();
        }
        final View[] vs = {landArticleBody, landAiPanel};
        final float startScale = vs[0] != null ? vs[0].getScaleX() : 1f;
        final float startAlpha = vs[0] != null ? vs[0].getAlpha() : 1f;
        final float startTx = vs[0] != null ? vs[0].getTranslationX() : 0f;
        if (!animate) {
            for (View v : vs) {
                if (v == null) continue;
                v.setScaleX(1f);
                v.setScaleY(1f);
                v.setAlpha(1f);
                v.setTranslationX(0f);
            }
            refreshLandGlassLive();
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        landBackAnim = a;
        a.setDuration(240L);
        a.setInterpolator(new DecelerateInterpolator(1.4f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                float t = (Float) anim.getAnimatedValue();
                for (View v : vs) {
                    if (v == null) continue;
                    v.setScaleX(startScale + (1f - startScale) * t);
                    v.setScaleY(startScale + (1f - startScale) * t);
                    v.setAlpha(startAlpha + (1f - startAlpha) * t);
                    v.setTranslationX(startTx * (1f - t));
                }
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator anim) {
                if (landBackAnim != anim) return;
                landBackAnim = null;
                for (View v : vs) {
                    if (v == null) continue;
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                    v.setAlpha(1f);
                    v.setTranslationX(0f);
                }
                refreshLandGlassLive();
            }
        });
        a.start();
    }

    /**
     * v7.2g/v7.2n: there is no article top bar — the article body fills the detail pane in
     * both normal and fullscreen modes, and the collapsible menu button sits at the top-right
     * corner. In fullscreen the host's top inset is dropped so content runs edge to edge.
     */
    private void applyLandArticleChrome() {
        if (landArticlePane == null || landMenuPanel == null || landArticleBody == null) return;
        boolean full = landArticleFullscreen;
        ViewGroup.LayoutParams rawB = landArticleBody.getLayoutParams();
        if (rawB instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams blp = (FrameLayout.LayoutParams) rawB;
            if (blp.topMargin != 0 || blp.bottomMargin != 0) {
                blp.topMargin = 0;
                blp.bottomMargin = 0;
                landArticleBody.setLayoutParams(blp);
            }
        }
        float[] dims = landScreenDp();
        applyLandMenuMetrics(dims[0], getResources().getDisplayMetrics().density);
        applyLandMenuPanelBg();
        if (landArticle == null) hideLandMenu(false);
        applyHostInsets();
        if ((landArticle == null || !landAiAllowed()) && landAiPanel != null) landAiPanel.setVisibility(View.GONE);
        applyLandAiLayout();
    }

    /** v7.2o/v7.2q: short translucent hairline between the horizontal toolbar actions. */
    private View makeLandMenuVDivider(Context ctx) {
        View v = new View(ctx);
        int dv = RssColors.dialogDivider(ctx);
        v.setBackgroundColor((dv & 0x00ffffff) | 0x73000000);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Math.max(1, dp(0.5f)), dp(14));
        lp.leftMargin = dp(1);
        lp.rightMargin = dp(1);
        v.setLayoutParams(lp);
        return v;
    }

    /**
     * v7.2q: lightweight toolbar surface — a translucent 10dp rounded capsule with a faint
     * hairline (no solid card fill / strong border), so it reads as a slim overlay instead of
     * a heavy floating panel.
     */
    private void applyLandMenuPanelBg() {
        if (landMenuPanel == null) return;
        Context ctx = landMenuPanel.getContext();
        float d = getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        // v7.2p: keep the same 10dp corner radius as RssDialog / the old floating menu card
        // so the toolbar matches the app's rounded-rectangle surfaces (not a full pill).
        gd.setCornerRadius(dp(10));
        // v7.2q: day uses a soft grey capsule (white-on-white would vanish); night keeps
        // the translucent dialog tone so it stays a quiet overlay on the dark article page.
        boolean night = RssColors.isNight(ctx);
        int fill = night ? RssColors.dialogBg(ctx) : RssColors.panelBg(ctx);
        int fillAlpha = night ? 0xd9 : 0xe6;
        gd.setColor((fill & 0x00ffffff) | (fillAlpha << 24));
        int edge = RssColors.divider(ctx);
        int edgeAlpha = night ? 0x4d : 0x99;
        gd.setStroke(Math.max(1, Math.round(0.5f * d)), (edge & 0x00ffffff) | (edgeAlpha << 24));
        landMenuPanel.setBackgroundDrawable(gd);
        int dv = RssColors.dialogDivider(ctx);
        int dvSoft = (dv & 0x00ffffff) | ((night ? 0x73 : 0xa6) << 24);
        for (int i = 0; i < landMenuPanel.getChildCount(); i++) {
            View ch = landMenuPanel.getChildAt(i);
            if (ch instanceof RssSideIcon) {
                // v7.2ad: keep the stock 36dp glyph at its natural size — the same size and
                // stroke weight as the portrait title-bar icons (0.78 shrank and thinned them).
                ((RssSideIcon) ch).setGlyphScale(1f);
            } else {
                ch.setBackgroundColor(dvSoft);
            }
        }
    }

    /** Updates button sizes and toolbar placement from device short-edge dp (no hardcoded px). */
    private void applyLandMenuMetrics(float shortDp, float d) {
        if (landMenuDock == null || landMenuPanel == null) return;
        if (d <= 0f) d = 1f;
        int btnPx = Math.round(RssLandscape.menuButtonSizeDp(shortDp) * d);
        for (int i = 0; i < landMenuPanel.getChildCount(); i++) {
            View c = landMenuPanel.getChildAt(i);
            if (c instanceof RssSideIcon) {
                ViewGroup.LayoutParams clp = c.getLayoutParams();
                if (clp != null && (clp.width != btnPx || clp.height != btnPx)) {
                    clp.width = btnPx;
                    clp.height = btnPx;
                    c.setLayoutParams(clp);
                }
            }
        }
        int cardPad = Math.round(2f * d);
        if (landMenuPanel.getPaddingLeft() != cardPad
                || landMenuPanel.getPaddingTop() != cardPad
                || landMenuPanel.getPaddingRight() != cardPad
                || landMenuPanel.getPaddingBottom() != cardPad) {
            landMenuPanel.setPadding(cardPad, cardPad, cardPad, cardPad);
        }
        applyLandMenuDockMargins();
    }

    /**
     * v7.2p: centres the floating toolbar horizontally at the top of the article pane,
     * clearing the status bar / cutout in fullscreen (where the host drops its top padding).
     */
    private void applyLandMenuDockMargins() {
        if (landMenuDock == null) return;
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        int top = Math.round(8f * d) + (landArticleFullscreen ? landInsetTop : 0);
        ViewGroup.LayoutParams lp = landMenuDock.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams dlp = (FrameLayout.LayoutParams) lp;
            if (dlp.topMargin != top || dlp.leftMargin != 0 || dlp.rightMargin != 0) {
                dlp.topMargin = top;
                dlp.leftMargin = 0;
                dlp.rightMargin = 0;
                landMenuDock.setLayoutParams(dlp);
            }
        }
    }

    /**
     * v7.2p: the toolbar floats over the article and is hidden while reading, so it never
     * occupies or covers the text at rest. It appears briefly on entering an article / mode
     * switch and on any article tap, then fades out again after a short idle.
     */
    private void showLandMenuTemporarily() {
        if (landMenuDock == null) return;
        cancelLandMenuHide();
        boolean wasHidden = landMenuDock.getVisibility() != View.VISIBLE;
        landMenuVisible = true;
        landMenuDock.animate().cancel();
        if (wasHidden) {
            landMenuDock.setAlpha(0f);
            landMenuDock.setTranslationY(-dp(6));
        }
        landMenuDock.setVisibility(View.VISIBLE);
        landMenuDock.animate().alpha(1f).translationY(0f)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .setDuration(160L).start();
        scheduleLandMenuHide();
    }

    /** v7.2p: fades the toolbar out and makes it INVISIBLE so it never intercepts taps. */
    private void hideLandMenu(boolean animate) {
        if (landMenuDock == null) return;
        cancelLandMenuHide();
        landMenuVisible = false;
        landMenuDock.animate().cancel();
        if (animate && landMenuDock.getVisibility() == View.VISIBLE) {
            landMenuDock.animate().alpha(0f).translationY(-dp(6))
                    .setInterpolator(new DecelerateInterpolator(1.4f))
                    .setDuration(160L)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (!landMenuVisible && landMenuDock != null) {
                                landMenuDock.setVisibility(View.INVISIBLE);
                            }
                        }
                    }).start();
        } else {
            landMenuDock.setVisibility(View.INVISIBLE);
            landMenuDock.setAlpha(0f);
            landMenuDock.setTranslationY(0f);
        }
    }

    private void toggleLandMenu() {
        if (landMenuVisible) hideLandMenu(true);
        else showLandMenuTemporarily();
    }

    private void scheduleLandMenuHide() {
        cancelLandMenuHide();
        if (!landMenuVisible) return;
        handler.postDelayed(landMenuHideTask, RssLandscape.menuAutoHideMs());
    }

    private void cancelLandMenuHide() {
        handler.removeCallbacks(landMenuHideTask);
    }

    /**
     * v7.2h: the floating menu never squeezes the article column. Removes any legacy
     * right-clearance CSS injected by v7.2g so the body always uses its natural width.
     */
    private void clearLandMenuTextClearance() {
        if (landArticleWeb == null) return;
        evalLandJs("(function(){var s=document.getElementById('rss-menu-clear');"
                + "if(s&&s.parentNode)s.parentNode.removeChild(s);})();");
    }

    /** Applies the system-bar insets to the host (fullscreen lets the content reach the top). */
    private void applyHostInsets() {
        if (host == null) return;
        int top = landArticleFullscreen ? 0 : landInsetTop;
        // v7.2k: immersive navigation bar — the landscape shell extends behind the transparent
        // system navigation bar on both bottom and right (host padding stays 0 there) just like
        // the portrait edge-to-edge shell. Each pane consumes the bottom inset itself via
        // applyLandNavInsets() and the floating menu clears the right bar via its own margin,
        // so surfaces run edge to edge while the bar icons stay legible (light/dark appearance
        // synced in RssSystemBars).
        if (host.getPaddingLeft() != 0 || host.getPaddingTop() != top
                || host.getPaddingRight() != 0 || host.getPaddingBottom() != 0) {
            host.setPadding(0, top, 0, 0);
        }
    }

    /**
     * v7.2k: immersive navigation bar for the landscape shell. The host no longer lifts the
     * three columns with a bottom/right padding; instead each column paints behind the
     * transparent navigation bar and reserves its own bottom safe-area so interactive / trailing
     * content clears the gesture bar — mirroring the portrait {@link #applyBottomInset(int)}.
     */
    private void applyLandNavInsets() {
        if (!landscapeMode || landRoot == null) return;
        int bottom = landInsetBottom;
        // left icon rail: the settings button sits at the bottom, lift it by the bar inset
        if (landSettingsBtn != null) {
            ViewGroup.LayoutParams lp = landSettingsBtn.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) lp;
                int mb = dp(10) + bottom;
                if (slp.bottomMargin != mb) {
                    slp.bottomMargin = mb;
                    landSettingsBtn.setLayoutParams(slp);
                }
            }
        }
        // category column: last tab must be able to scroll clear of the navigation bar
        if (landTabScroll != null) {
            int pb = dp(4) + bottom;
            if (landTabScroll.getPaddingBottom() != pb) {
                landTabScroll.setPadding(landTabScroll.getPaddingLeft(),
                        landTabScroll.getPaddingTop(), landTabScroll.getPaddingRight(), pb);
            }
        }
        // feed list: reuse the portrait list / empty-state bottom padding logic
        applyBottomInset(bottom);
        // article: body background paints behind the transparent bar; keep the WebView's
        // trailing content clear of the gesture bar without lifting the pane surface
        if (landArticleBody != null) {
            // v7.2u: like portrait aiCard, let the WebView extend behind the transparent
            // navigation bar while the AI panel is on screen so the live CSS frosted layer
            // covers the whole panel height with no bottom seam strip. Text clearance is
            // handled by the page bottom padding and (in paged mode) __rssBottomInset.
            int pbTarget = landAiPanel != null && landAiPanel.getVisibility() == View.VISIBLE ? 0 : bottom;
            int pb = landArticleBody.getPaddingBottom();
            if (pb != pbTarget) {
                landArticleBody.setPadding(landArticleBody.getPaddingLeft(),
                        landArticleBody.getPaddingTop(), landArticleBody.getPaddingRight(), pbTarget);
            }
        }
        syncLandBottomInsetJs();
        if (landArticleEmpty != null) {
            landArticleEmpty.setPadding(0, 0, 0, bottom);
        }
        applyLandMenuDockMargins();
        applyLandAiLayout();
    }

    /** v7.2c / v7.2f: JS bridge (tap -> header toggle; paragraph list -> AI translation). */
    private final class LandReaderBridge {
        /** v7.2aw: an in-article video card was tapped; opens the in-app player. */
        @JavascriptInterface
        public void playVideo(final String url, final String poster, final String label, final String kind) {
            final Activity a = getActivity();
            if (a == null) return;
            runOnUi(new Runnable() {
                @Override
                public void run() {
                    if (viewDestroyed || a.isFinishing()) return;
                    RssVideoActivity.open(a, url, poster, label, kind,
                            landArticle != null ? landArticle.title : "");
                }
            });
        }

        /** v7.2ay: gcores inline playback credentials (see RssArticleActivity.ScrollBridge). */
        @JavascriptInterface
        public void resolveGcores(final String url, final String token) {
            final Activity a = getActivity();
            if (a == null) return;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final String json = RssGcores.inlineAuth(url);
                    final String tok = token == null ? "" : token;
                    runOnUi(new Runnable() {
                        @Override
                        public void run() {
                            if (viewDestroyed || a.isFinishing() || landArticleWeb == null) return;
                            String js = "window.RssVideoInline&&window.RssVideoInline."
                                    + (json != null && json.length() > 0
                                    ? "resolve(" + org.json.JSONObject.quote(tok) + ","
                                    + org.json.JSONObject.quote(json) + ")"
                                    : "fail(" + org.json.JSONObject.quote(tok) + ")") + ";";
                            try {
                                if (Build.VERSION.SDK_INT >= 19) landArticleWeb.evaluateJavascript(js, null);
                                else landArticleWeb.loadUrl("javascript:" + js);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
            }, "rss-gcores-inline").start();
        }

        @JavascriptInterface
        public void onTap() {
            runOnUi(new Runnable() {
                @Override
                public void run() {
                    if (!viewDestroyed) toggleLandMenu();
                }
            });
        }

        /** v7.2at: paged reader reports the current spread (1-based) and the page count. */
        @JavascriptInterface
        public void onPagerPage(int page, int pages) {
            landPagerPage = page;
            landPagerPages = pages;
        }

        /** v7.2at: scrolling reader reports the scroll offset and its maximum range. */
        @JavascriptInterface
        public void onLandScroll(int y, int max) {
            landScrollY = y;
            landScrollMax = max;
        }

        @JavascriptInterface
        public void onLandTrParagraphs(final String token, final String json) {
            runOnUi(new Runnable() {
                @Override
                public void run() {
                    if (!viewDestroyed) handleLandTrParagraphs(token, json);
                }
            });
        }

        /** v7.2x/aa: fallback article offset (physical px) while the page live glass is hidden. */
        @JavascriptInterface
        public void onGlassScroll(final float yPx, final float xPx) {
            runOnUi(new Runnable() {
                @Override
                public void run() {
                    if (viewDestroyed || landAiPanel == null || landAiBg == null) return;
                    landGlassYPx = yPx;
                    landGlassXPx = xPx;
                    if (landGlassLive || landGlassVisible) return;
                    landAiBg.setScrollOffset(-(yPx - landFrostCapYPx), xPx - landFrostCapXPx);
                    // refresh the underlying strip only once the finger / page motion settles
                    scheduleLandAiFrostCapture(240L);
                }
            });
        }

        /** v7.2aa: live glass lifecycle (ready / live / hidden / unsupported) with current offsets. */
        @JavascriptInterface
        public void onGlassEvent(final String evt, final float yPx, final float xPx) {
            runOnUi(new Runnable() {
                @Override
                public void run() {
                    if (viewDestroyed) return;
                    landGlassYPx = yPx;
                    landGlassXPx = xPx;
                    if ("ready".equals(evt)) {
                        landGlassJsReady = true;
                        landGlassUnsupported = false;
                        refreshLandGlassLive();
                    } else if ("unsupported".equals(evt)) {
                        landGlassJsReady = false;
                        landGlassUnsupported = true;
                        disableLandGlassForFallback(false);
                        scheduleLandAiFrostCapture(120L);
                    } else if ("live".equals(evt)) {
                        if (canLandGlassLive()) {
                            landGlassVisible = true;
                            landGlassLive = true;
                            handler.removeCallbacks(landAiFrostSettle);
                            handler.removeCallbacks(landAiFrostRetry);
                            if (landAiBg != null) landAiBg.setLive(true, true);
                        } else {
                            evalLandJs("if(window.__rssLandGlassHide)window.__rssLandGlassHide();");
                        }
                    } else if ("hidden".equals(evt)) {
                        if (landGlassHideCb != null) {
                            landGlassVisible = false;
                            landGlassLive = false;
                            runLandGlassHideCb(landGlassHideToken);
                        } else if (!landGlassLive) {
                            landGlassVisible = false;
                        }
                    }
                }
            });
        }
    }

    private int iconRes(int fallback, String name) {
        try {
            Context c = getContext();
            if (c == null && landMenuPanel != null) c = landMenuPanel.getContext();
            if (c != null) {
                int id = c.getResources().getIdentifier(name, "drawable", c.getPackageName());
                if (id != 0) return id;
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private void evalLandJs(String js) {
        if (landArticleWeb == null || js == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 19) landArticleWeb.evaluateJavascript(js, null);
            else landArticleWeb.loadUrl("javascript:" + js);
        } catch (Throwable ignored) {
        }
    }

    private void refreshLandTranslateButton() {
        if (landTranslateBtn == null) return;
        int resId = iconRes(R.drawable.standard_icon_share_selector,
                landTrOn ? "rss_ic_translate_on_selector" : "rss_ic_translate_selector");
        landTranslateBtn.setResIcon(resId);
        landTranslateBtn.setSelected(landTrOn);
        landTranslateBtn.setContentDescription(landTrOn ? "关闭 AI 翻译" : "开启 AI 翻译");
    }

    private void toggleLandTranslate() {
        Activity act = getActivity();
        if (act == null || landArticle == null || landArticleWeb == null) return;
        if (landTrOn) {
            landTrOn = false;
            RssArticleActivity.rememberSessionTranslate(landArticle, false);
            cancelLandTrWork();
            landTrMap.clear();
            refreshLandTranslateButton();
            evalLandJs("(function(){if(window.__rssTrClear){window.__rssTrClear();return;}"
                    + "var e=document.querySelectorAll('.rss-tr');"
                    + "for(var i=0;i<e.length;i++){if(e[i].parentNode)e[i].parentNode.removeChild(e[i]);}})();");
            relayoutLandSoon();
            android.widget.Toast.makeText(act, "已关闭 AI 翻译", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        if (!RssAi.isTranslateConfigured(act)) {
            android.widget.Toast.makeText(act, "请先在设置中配置 AI 翻译",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        landTrOn = true;
        RssArticleActivity.rememberSessionTranslate(landArticle, true);
        refreshLandTranslateButton();
        requestLandTrParagraphs();
    }

    private void resetLandTranslate() {
        landTrOn = false;
        cancelLandTrWork();
        landTrMap.clear();
        refreshLandTranslateButton();
    }

    private void cancelLandTrWork() {
        landTrGen++;
        landTrBusy = false;
        if (landTrReq != null) {
            try {
                landTrReq.cancel();
            } catch (Throwable ignored) {
            }
            landTrReq = null;
        }
    }

    /** Stamps DOM blocks with data-tr indices and returns their texts via the bridge. */
    private void requestLandTrParagraphs() {
        if (!landTrOn || landArticleWeb == null || landPageLoading || landTrBusy) return;
        int gen = landTrGen;
        String js = "(function(){try{var root=document.querySelector('.rss-wrapper .content')||document.body;"
                + "var els=root.querySelectorAll('h1.rss-title,h2,h3,h4,h5,h6,p,blockquote,ul,ol');"
                + "var out=[];for(var i=0;i<els.length;i++){var el=els[i];"
                + "if(el.classList&&(el.classList.contains('rss-tr')||el.classList.contains('rss-author')))continue;"
                + "var p=el.parentNode,nested=false;while(p&&p!==root){var tn=p.tagName||'';"
                + "if(tn==='P'||tn==='BLOCKQUOTE'||tn==='UL'||tn==='OL'||(tn.length===2&&tn.charAt(0)==='H')){nested=true;break;}p=p.parentNode;}"
                + "if(nested)continue;var t=(el.innerText||el.textContent||'').replace(/\\s+/g,' ');"
                + "t=t.replace(/^ +| +$/g,'');if(t.length<2)continue;"
                + "el.setAttribute('data-tr',''+out.length);out.push(t);}"
                + "if(window.RssReader&&window.RssReader.onLandTrParagraphs){window.RssReader.onLandTrParagraphs('"
                + gen + "',JSON.stringify(out));}}catch(e){}})();";
        evalLandJs(js);
    }

    private void handleLandTrParagraphs(String token, String json) {
        if (!landTrOn || viewDestroyed || landArticleWeb == null || token == null) return;
        if (!token.equals(String.valueOf(landTrGen))) return;
        final Activity act = getActivity();
        if (act == null || act.isFinishing()) return;
        List<String> texts = new ArrayList<String>();
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) texts.add(arr.optString(i, ""));
        } catch (Throwable ignored) {
            return;
        }
        if (texts.isEmpty()) {
            android.widget.Toast.makeText(act, "没有可翻译的段落", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final List<String> pending = new ArrayList<String>();
        final List<Integer> pendingIdx = new ArrayList<Integer>();
        for (int i = 0; i < texts.size(); i++) {
            String cached = landTrMap.get(i);
            if (cached != null && cached.trim().length() > 0) {
                injectLandTr(i, cached, false);
            } else {
                pending.add(texts.get(i));
                pendingIdx.add(i);
            }
        }
        relayoutLandSoon();
        if (pending.isEmpty() || landTrBusy) return;
        landTrBusy = true;
        injectLandTr(pendingIdx.get(0), null, false);
        final int gen = landTrGen;
        landTrReq = RssAi.translateAll(act, pending, new RssAi.TranslateCallback() {
            @Override
            public void onParagraph(int index, String translation) {
                if (gen != landTrGen || viewDestroyed || !landTrOn || landArticleWeb == null) return;
                if (index < 0 || index >= pendingIdx.size()) return;
                int paraIdx = pendingIdx.get(index);
                landTrMap.put(paraIdx, translation);
                injectLandTr(paraIdx, translation, false);
                if (index + 1 < pendingIdx.size()) {
                    injectLandTr(pendingIdx.get(index + 1), null, false);
                }
                relayoutLandSoon();
            }

            @Override
            public void onDone(String error, boolean cancelled) {
                if (gen != landTrGen) return;
                landTrReq = null;
                landTrBusy = false;
                if (cancelled || !landTrOn || viewDestroyed) return;
                if (error != null && error.length() > 0) {
                    Activity a = getActivity();
                    if (a != null) {
                        android.widget.Toast.makeText(a, "AI 翻译失败：" + error,
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                    for (int i = 0; i < pendingIdx.size(); i++) {
                        int pi = pendingIdx.get(i);
                        String done = landTrMap.get(pi);
                        if (done == null || done.trim().length() == 0) {
                            injectLandTr(pi, "翻译失败", true);
                        }
                    }
                    relayoutLandSoon();
                }
            }
        });
    }

    private void injectLandTr(int idx, String translation, boolean error) {
        evalLandJs(RssArticleActivity.buildInjectJs(idx, translation, error));
    }

    private void relayoutLandSoon() {
        if (landArticleWeb == null) return;
        final WebView wv = landArticleWeb;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (viewDestroyed || wv != landArticleWeb || !landArticleFullscreen) return;
                evalLandJs("if(window.__rssPager&&window.__rssPager.relayout){window.__rssPager.relayout();}");
            }
        }, 380L);
    }

    /** Adds / removes the paged book-spread reader (CSS + touch handling) in the WebView. */
    private int landBottomInsetCss() {
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        return Math.max(0, Math.round(landInsetBottom / d));
    }

    private void syncLandBottomInsetJs() {
        if (landArticleWeb == null) return;
        evalLandJs("window.__rssBottomInset=" + landBottomInsetCss() + ";");
    }

    private void injectPaged(boolean on) {
        if (landArticleWeb == null) return;
        String pre = "window.__rssBottomInset=" + landBottomInsetCss() + ";";
        String js = pre + (on ? RssLandscapeReader.pagedJs() : RssLandscapeReader.UNPAGED_JS);
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                landArticleWeb.evaluateJavascript(js, null);
            } else {
                landArticleWeb.loadUrl("javascript:" + js);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Re-applies the current theme colours to the landscape shell without rebuilding it. */
    private void applyLandscapeTheme(Activity act) {
        if (landRoot == null || act == null) return;
        int bar = RssColors.titleBarBg(act);
        int page = RssColors.pageBg(act);
        int divider = RssColors.divider(act);
        landRoot.setBackgroundColor(page);
        if (host != null) host.setBackgroundColor(bar);
        if (landSidebar != null) landSidebar.setBackgroundColor(bar);
        if (landTabsCol != null) landTabsCol.setBackgroundColor(bar);
        if (landArticlePane != null) landArticlePane.setBackgroundColor(page);
        if (landListPane != null) landListPane.setBackgroundColor(page);
        if (landTabDivider != null) landTabDivider.setBackgroundColor(divider);
        if (landListDivider != null) landListDivider.setBackgroundColor(divider);
        applyLandMenuPanelBg();
        if (landArticleEmpty != null) landArticleEmpty.setTextColor(RssColors.summary(act));
        if (landArticleBody != null) landArticleBody.setBackgroundColor(page);
        if (landArticleWeb != null) landArticleWeb.setBackgroundColor(Color.TRANSPARENT);
        if (tabs != null) tabs.refreshPalette();
        if (landSubscribeBtn != null) landSubscribeBtn.refreshPalette();
        if (landSearchBtn != null) landSearchBtn.refreshPalette();
        if (landSettingsBtn != null) landSettingsBtn.refreshPalette();
        if (landFullscreenBtn != null) landFullscreenBtn.refreshPalette();
        if (landTranslateBtn != null) landTranslateBtn.refreshPalette();
        if (landMoreBtn != null) landMoreBtn.refreshPalette();
        applyLandAiTheme();
        // v7.2ar: restyle the open article in place (no reload / flash) instead of rebuilding
        // the document; the night palette and typography live in addressable style blocks.
        if (landArticle != null) applyArticleStyleLive();
    }


    // ------------------------------------------------------------------ v7.2s: landscape AI summary panel

    /** v7.2s: builds the floating AI summary panel (bottom of the article pane). */
    private void buildLandAiPanel(Context ctx) {
        if (ctx == null || landArticlePane == null) return;
        final float d = getResources().getDisplayMetrics().density;
        landAiPanel = new LinearLayout(ctx);
        landAiPanel.setOrientation(LinearLayout.VERTICAL);
        landAiBg = new LandAiBg(ctx);
        landAiPanel.setBackgroundDrawable(landAiBg);
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                landAiPanel.setClipToOutline(true);
                landAiPanel.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        int w = view.getWidth(), h = view.getHeight();
                        if (w <= 0 || h <= 0) {
                            outline.setEmpty();
                            return;
                        }
                        float r = dp(14);
                        // v7.2x: bottom-docked half-exposed sheet like portrait aiCard — only top
                        // two corners rounded, bottom edge flush with the pane / screen bottom.
                        Path p = new Path();
                        p.addRoundRect(0f, 0f, w, h, new float[]{r, r, r, r, 0, 0, 0, 0},
                                Path.Direction.CW);
                        outline.setConvexPath(p);
                    }
                });
            } catch (Throwable ignored) {
            }
        }
        int padH = dp(16), padV = dp(LAND_AI_BAR_PAD_V);
        landAiPanel.setPadding(padH, padV, padH,
                dp(LAND_AI_BAR_PAD_B) + Math.min(landInsetBottom, dp(8)));

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(LAND_AI_BAR_HEADER));

        landAiTitle = new TextView(ctx);
        landAiTitle.setText("AI 总结");
        landAiTitle.setTextSize(15f);
        landAiTitle.setTextColor(RssColors.dialogTitle(ctx));
        landAiTitle.getPaint().setFakeBoldText(true);
        applyLandAiTextHalo(landAiTitle);
        header.addView(landAiTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        landAiToggle = new TextView(ctx);
        landAiToggle.setTextSize(12.5f);
        landAiToggle.setTextColor(RssColors.meta(ctx));
        applyLandAiTextHalo(landAiToggle);
        landAiToggle.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        // v7.2ah: slimmer vertical padding keeps the label comfortably inside the 30dp header.
        landAiToggle.setPadding(dp(10), dp(4), dp(4), dp(4));
        landAiToggle.setClickable(true);
        landAiToggle.setFocusable(true);
        landAiToggle.setBackgroundDrawable(null);
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpT.leftMargin = dp(10);
        header.addView(landAiToggle, lpT);

        View.OnClickListener click = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onLandAiToggleClick();
            }
        };
        landAiToggle.setOnClickListener(click);
        header.setOnClickListener(click);
        landAiPanel.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        landAiBodyWrap = new LinearLayout(ctx);
        landAiBodyWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpWrap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpWrap.topMargin = dp(8);
        landAiPanel.addView(landAiBodyWrap, lpWrap);

        landAiDivider = new View(ctx);
        landAiDivider.setBackgroundColor(RssColors.dialogDivider(ctx));
        landAiBodyWrap.addView(landAiDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(0.5f * d))));

        landAiScroll = new LandAiScrollView(ctx);
        landAiScroll.setVerticalScrollBarEnabled(false);
        landAiScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        landAiBody = new TextView(ctx);
        landAiBody.setTextSize(14.5f);
        landAiBody.setTextColor(RssColors.dialogMessage(ctx));
        applyLandAiTextHalo(landAiBody);
        landAiBody.setLineSpacing(dp(5), 1f);
        landAiBody.setPadding(0, dp(10), 0, dp(10));
        landAiBody.setTextIsSelectable(true);
        landAiScroll.addView(landAiBody, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        landAiBodyWrap.addView(landAiScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        landAiBodyWrap.setVisibility(View.GONE);
        landAiPanel.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                    syncLandAiShadow();
                    syncLandAiGlass();
                    // v7.2aa: height/margins settle a frame after the animator ends — resync the
                    // page's live blurred window with the real laid-out panel rect on every change
                    refreshLandGlassLive();
                }
            }
        });

        landAiPanel.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        // v7.2u: same ambient top shadow strip as portrait aiCard — gives the glass a crisp,
        // lifted outline over the article without a hard hairline. Drawn below landAiPanel
        // and cut out inside the card's rounded silhouette by PanelShadow itself.
        landAiShadow = new View(ctx);
        landAiShadow.setClickable(false);
        landAiShadow.setFocusable(false);
        landAiShadowNight = RssColors.isNight(ctx);
        landAiShadow.setBackgroundDrawable(new LandSheetShadow(d, dp(14), dp(24), dp(24), dp(24),
                landAiShadowNight ? 0x5a000000 : 0x34000000));
        FrameLayout.LayoutParams shLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(80));
        shLp.gravity = Gravity.BOTTOM;
        landAiShadow.setVisibility(View.GONE);
        landArticlePane.addView(landAiShadow, shLp);
        landArticlePane.addView(landAiPanel, lp);
    }

    /**
     * v7.2y: ONE continuous 2D rounded-rect drop shadow for the bottom sheet — silhouette sits
     * on a padded bitmap (topZone / leftZone inset) so the box blur never clamps against the
     * bitmap edges (that clamping caused the boxy vertical cliff / horizontal seam in v7.2x).
     * Card rounded silhouette is cut out so no grey builds up behind the glass, leaving a single
     * smooth penumbra that wraps naturally around the top-left corner and along both top & left.
     */
    private static final class LandSheetShadow extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF dst = new RectF(), holeRect = new RectF();
        private final Path hole = new Path();
        private final float radius, topZone, leftZone, rightZone, density;
        private final int color;
        private Bitmap bmp;
        private int bmpW, bmpH;

        LandSheetShadow(float density, float radius, float topZone, float leftZone, float rightZone, int color) {
            this.density = density;
            this.radius = radius;
            this.topZone = topZone;
            this.leftZone = leftZone;
            this.rightZone = rightZone;
            this.color = color;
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
                path.addRoundRect(new RectF(leftZone, topZone, w - rightZone, h + radius),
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

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            if (bmp == null || bmpW != b.width() || bmpH != b.height()) {
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
                bmp = build(b.width(), b.height());
                bmpW = b.width();
                bmpH = b.height();
            }
            paint.setAlpha(Color.alpha(color));
            dst.set(b.left, b.top, b.right, b.bottom);
            holeRect.set(b.left + leftZone, b.top + topZone, b.right - rightZone, b.bottom + radius * 2f);
            hole.reset();
            hole.addRoundRect(holeRect, new float[]{radius, radius, radius, radius, 0, 0, 0, 0},
                    Path.Direction.CW);
            int save = canvas.save();
            if (Build.VERSION.SDK_INT >= 26) {
                canvas.clipOutPath(hole);
            } else {
                canvas.clipPath(hole, android.graphics.Region.Op.DIFFERENCE);
            }
            canvas.drawBitmap(bmp, null, dst, paint);
            canvas.restoreToCount(save);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /**
     * v7.2y: single unified shadow View sized to panel height + top overhang, offset left by
     * leftZone overhang so its hole matches the card's top-left corner pixel-for-pixel. Only
     * translationY is animated with the panel; bitmap rebuilds happen lazily on size change.
     */
    private void syncLandAiShadow() {
        if (landAiShadow == null || landAiPanel == null) return;
        int plm = 0, prm = 0;
        ViewGroup.LayoutParams plp = landAiPanel.getLayoutParams();
        if (plp instanceof FrameLayout.LayoutParams) {
            plm = ((FrameLayout.LayoutParams) plp).leftMargin;
            prm = ((FrameLayout.LayoutParams) plp).rightMargin;
        }
        int padL = dp(24), padR = dp(24), padT = dp(24);
        int wantH = landAiPanel.getHeight() + padT;
        ViewGroup.LayoutParams raw = landAiShadow.getLayoutParams();
        if (raw instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams slp = (FrameLayout.LayoutParams) raw;
            if (slp.width != ViewGroup.LayoutParams.MATCH_PARENT || slp.leftMargin != plm - padL
                    || slp.rightMargin != prm - padR || slp.height != wantH || slp.gravity != Gravity.BOTTOM) {
                slp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                slp.gravity = Gravity.BOTTOM;
                slp.leftMargin = plm - padL;
                slp.rightMargin = prm - padR;
                slp.height = wantH;
                landAiShadow.setLayoutParams(slp);
            }
        }
        boolean vis = landArticle != null && landAiPanel.getVisibility() == View.VISIBLE
                && landAiPanel.getHeight() > 0;
        int wantVis = vis ? View.VISIBLE : View.GONE;
        if (landAiShadow.getVisibility() != wantVis) landAiShadow.setVisibility(wantVis);
        if (vis) {
            landAiShadow.setTranslationY(landAiPanel.getTranslationY());
            landAiShadow.setAlpha(landAiPanel.getAlpha());
        }
    }

    private void applyLandAiTextHalo(TextView v) {
        if (v == null) return;
        float d = getResources().getDisplayMetrics().density;
        int c = RssColors.isNight(v.getContext()) ? 0xa6000000 : 0xa6ffffff;
        v.setShadowLayer(Math.max(1f, 3f * d), 0f, 0f, c);
    }

    /** v7.2af: the "show AI summary card on article pages" switch (RssPrefs.aiEnabled) also
     *  governs the landscape summary panel — the same gate the portrait page uses. */
    private boolean landAiAllowed() {
        Context c = getActivity();
        if (c == null) c = getContext();
        return RssPrefs.aiEnabled(c);
    }

    /**
     * v7.2af: re-applies the AI summary switch after returning from settings (the settings
     * page can be opened from the landscape rail while an article is already in the pane).
     * Off → cancel in-flight work, hide the panel / shadow / page glass and drop the article
     * bottom padding; on again → bring the collapsed panel back for the open article.
     */
    private void syncLandAiEnabled() {
        if (landAiPanel == null) return;
        if (!landAiAllowed()) {
            landAiGen++;
            if (landAiReq != null) {
                landAiReq.cancel();
                landAiReq = null;
            }
            cancelLandAiRetry();
            landAiRequested = false;
            landAiExpanded = false;
            if ("loading".equals(landAiState)) {
                landAiState = "";
                landAiError = "";
            }
            if (landAiAnim != null) {
                landAiAnim.cancel();
                landAiAnim = null;
            }
            if (landAiBodyWrap != null) {
                landAiBodyWrap.setVisibility(View.GONE);
                ViewGroup.LayoutParams lp = landAiBodyWrap.getLayoutParams();
                if (lp != null) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    landAiBodyWrap.setLayoutParams(lp);
                }
            }
            if (landAiBg != null) {
                landAiBg.setLive(false, false);
                landAiBg.clearSnapshot();
            }
            landGlassLive = false;
            landGlassVisible = false;
            evalLandJs("if(window.__rssLandGlassHide)window.__rssLandGlassHide();");
            if (landAiPanel.getVisibility() != View.GONE) landAiPanel.setVisibility(View.GONE);
            if (landAiShadow != null && landAiShadow.getVisibility() != View.GONE) {
                landAiShadow.setVisibility(View.GONE);
            }
            applyLandAiArticlePad();
            applyLandNavInsets();
            return;
        }
        if (landArticle != null && landAiPanel.getVisibility() != View.VISIBLE) {
            landAiPanel.setVisibility(View.VISIBLE);
            refreshLandAi();
            applyLandAiLayout();
            applyLandNavInsets();
            syncLandAiShadow();
            applyLandAiArticlePad();
            syncLandAiGlass();
            refreshLandGlassLive();
            scheduleLandAiFrostCapture(160L);
        }
    }

    /** v7.2s: resets the panel for a newly opened article (cached summary reused when valid). */
    private void setLandAiArticle(RssItem use, String plain, String sig, String cached) {
        if (landAiPanel == null) return;
        landAiGen++;
        if (landAiAnim != null) {
            landAiAnim.cancel();
            landAiAnim = null;
        }
        if (landAiReq != null) {
            landAiReq.cancel();
            landAiReq = null;
        }
        landAiRequested = false;
        landAiExpanded = false;
        landAiAttempt = 0;
        landAiLastError = "";
        landAiError = "";
        landAiArticleId = use == null ? 0 : use.id;
        landAiPlain = plain == null ? "" : plain;
        landAiSig = sig == null ? "" : sig;
        if (cached != null && cached.length() > 0) {
            landAiSummary = cached;
            landAiState = "done";
        } else {
            landAiSummary = "";
            landAiState = "";
        }
        if (landAiBodyWrap != null) {
            landAiBodyWrap.setVisibility(View.GONE);
            landAiBodyWrap.setAlpha(1f);
            landAiBodyWrap.setTranslationY(0f);
            ViewGroup.LayoutParams lp = landAiBodyWrap.getLayoutParams();
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                landAiBodyWrap.setLayoutParams(lp);
            }
            setLandAiTopMargin(landAiBodyWrap, dp(8));
        }
        if (landAiBg != null) landAiBg.setSolid(0f);
        // v7.2af: honour the AI summary switch in landscape too (off → no panel)
        boolean aiOn = landAiAllowed();
        if (!aiOn) {
            if (landAiBg != null) {
                landAiBg.setLive(false, false);
                landAiBg.clearSnapshot();
            }
            landGlassLive = false;
            landGlassVisible = false;
            evalLandJs("if(window.__rssLandGlassHide)window.__rssLandGlassHide();");
        }
        landAiPanel.setVisibility(landArticle != null && aiOn ? View.VISIBLE : View.GONE);
        refreshLandAi();
        applyLandAiLayout();
        applyLandNavInsets();
        syncLandAiShadow();
        applyLandAiArticlePad();
        if (landAiBg != null) landAiBg.setSolid(0f);
        syncLandAiGlass();
        refreshLandGlassLive();
        if (aiOn) scheduleLandAiFrostCapture(160L);
    }

    /** v7.2s/w: full-width bottom sheet in the three-pane layout; floating rounded card in fullscreen. */
    private void applyLandAiLayout() {
        if (landAiPanel == null || landArticlePane == null) return;
        ViewGroup.LayoutParams raw = landAiPanel.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
        int paneW = landArticlePane.getWidth();
        if (paneW <= 0 && landRoot != null) paneW = landRoot.getWidth();
        // v7.2z (final visual-harmony layout): bottom-docked half-exposed sheet with portrait
        // rounded top corners / square bottom corners. Normal three-pane: inset horizontally
        // from the article pane edges instead of stretching full-bleed. Fullscreen: horizontally
        // centred inside the right half at a comfortable share of the right-half width, leaving
        // symmetric breathing room on both sides. Widths are harmonious rather than forced equal.
        int insetH = dp(20);
        int wantW = ViewGroup.LayoutParams.MATCH_PARENT;
        int wantG = Gravity.BOTTOM;
        int wantLeft = insetH;
        int wantRight = insetH;
        if (landArticleFullscreen && paneW > 0) {
            int rightLeft = paneW / 2;
            int rightHalfW = paneW - rightLeft;
            int panelW = Math.round(rightHalfW * 0.84f);
            panelW = Math.max(dp(200), Math.min(panelW, rightHalfW - dp(16)));
            wantLeft = rightLeft + (rightHalfW - panelW) / 2;
            wantRight = paneW - wantLeft - panelW;
        }
        int wantBottom = 0;
        if (lp.width != wantW || lp.gravity != wantG || lp.leftMargin != wantLeft
                || lp.rightMargin != wantRight || lp.bottomMargin != wantBottom) {
            lp.width = wantW;
            lp.gravity = wantG;
            lp.leftMargin = wantLeft;
            lp.rightMargin = wantRight;
            lp.bottomMargin = wantBottom;
            landAiPanel.setLayoutParams(lp);
        }
        if (Build.VERSION.SDK_INT >= 21) {
            if (Math.abs(landAiPanel.getElevation()) > 0.1f) landAiPanel.setElevation(0f);
        }
        int padH = dp(16), padV = dp(LAND_AI_BAR_PAD_V);
        int pb = dp(LAND_AI_BAR_PAD_B) + Math.min(landInsetBottom, dp(8));
        if (landAiPanel.getPaddingLeft() != padH || landAiPanel.getPaddingTop() != padV
                || landAiPanel.getPaddingRight() != padH || landAiPanel.getPaddingBottom() != pb) {
            landAiPanel.setPadding(padH, padV, padH, pb);
        }
        if (landAiExpanded) capLandAiScroll();
        syncLandAiShadow();
        syncLandAiGlass();
        refreshLandGlassLive();
    }

    private void refreshLandAi() {
        if (landAiPanel == null || landAiToggle == null || landAiBody == null) return;
        // v7.2af: nothing to refresh while the AI summary switch is off
        if (!landAiAllowed()) return;
        Context ctx = landAiPanel.getContext();
        boolean loading = "loading".equals(landAiState);
        String loadingText = landAiAttempt > 1
                ? "正在总结…（第 " + landAiAttempt + "/" + landAiMaxAttempts + " 次尝试）"
                : "正在总结…";
        if (!landAiExpanded) {
            if (loading) {
                landAiToggle.setText(loadingText);
            } else if ("done".equals(landAiState)) {
                landAiToggle.setText("已生成 · 点击展开");
            } else if ("error".equals(landAiState)) {
                landAiToggle.setText("点击重试");
            } else {
                landAiToggle.setText("点击展开");
            }
            return;
        }
        if (loading) {
            landAiToggle.setText(landAiAttempt > 1 ? loadingText + " · 停止" : "正在总结… · 停止");
            landAiBody.setTextColor(RssColors.meta(ctx));
            StringBuilder sb = new StringBuilder();
            if (landAiAttempt > 1) {
                sb.append("第 ").append(landAiAttempt).append("/").append(landAiMaxAttempts).append(" 次尝试…");
                if (!TextUtils.isEmpty(landAiLastError)) {
                    sb.append("\n上次失败：").append(landAiLastError);
                }
                sb.append("\n点击右上角「停止」可停止自动重试。");
            } else {
                sb.append("正在生成摘要，请稍候…\n点击右上角「停止」可停止自动重试。");
            }
            landAiBody.setText(sb.toString());
        } else if ("error".equals(landAiState)) {
            landAiToggle.setText("点击重试");
            landAiBody.setTextColor(RssColors.error(ctx));
            landAiBody.setText(TextUtils.isEmpty(landAiError) ? "AI 总结失败，请稍后重试" : landAiError);
        } else if ("done".equals(landAiState)) {
            landAiToggle.setText("收起");
            landAiBody.setTextColor(RssColors.dialogMessage(ctx));
            landAiBody.setText(landAiSummary);
        } else {
            landAiToggle.setText("点击展开");
        }
        capLandAiScroll();
    }

    private void onLandAiToggleClick() {
        if (landAiPanel == null || landAiBodyWrap == null) return;
        if (!landAiAllowed()) return;
        if (!landAiExpanded) {
            expandLandAi();
            return;
        }
        if ("loading".equals(landAiState)) {
            cancelLandAiRetry();
            refreshLandAi();
            return;
        }
        if ("error".equals(landAiState)) {
            if (!landAiRequested) requestLandAiSummary();
            refreshLandAi();
            return;
        }
        collapseLandAi();
    }

    private void expandLandAi() {
        if (landAiPanel == null || landAiBodyWrap == null) return;
        if (!landAiAllowed()) return;
        landAiExpanded = true;
        if ("".equals(landAiState) || "error".equals(landAiState)) requestLandAiSummary();
        refreshLandAi();
        animateLandAiBody(true);
        syncLandAiGlass();
        scheduleLandAiFrostCapture(120L);
    }

    private void collapseLandAi() {
        if (landAiPanel == null || landAiBodyWrap == null || !landAiExpanded) return;
        landAiExpanded = false;
        refreshLandAi();
        animateLandAiBody(false);
        syncLandAiGlass();
        scheduleLandAiFrostCapture(380L);
    }

    /** v7.2t: max inner ScrollView height so header + paddings + body stay within 55% of screen. */
    private int landAiScrollMax(int innerW) {
        float d = getResources().getDisplayMetrics().density;
        int maxTotal = Math.round(getResources().getDisplayMetrics().heightPixels * 0.55f);
        if (landArticleFullscreen && landArticlePane != null && landArticlePane.getHeight() > 0) {
            int room = landArticlePane.getHeight() - dp(12);
            if (room > dp(80) && room < maxTotal) maxTotal = room;
        }
        int chrome = Math.max(1, Math.round(0.5f * d)) + dp(8);
        if (landAiPanel != null) {
            chrome += landAiPanel.getPaddingTop() + landAiPanel.getPaddingBottom();
            View header = landAiPanel.getChildCount() > 0 ? landAiPanel.getChildAt(0) : null;
            if (header != null) {
                // never call header.measure() on an already-laid-out child here: an external
                // EXACTLY measure pollutes LinearLayout's measure cache and makes header wider
                // than bodyWrap. Collapsed header height is already laid out and exact.
                chrome += header.getHeight() > 0 ? header.getHeight() : dp(LAND_AI_BAR_HEADER);
            }
        }
        return Math.max(dp(36), maxTotal - chrome);
    }

    /** v7.2w: computes target text height without ever externally measuring landAiBody. */
    private int measureLandAiBody(int width) {
        if (landAiBodyWrap == null || landAiBody == null) return 0;
        float d = getResources().getDisplayMetrics().density;
        android.text.TextPaint tp = new android.text.TextPaint(landAiBody.getPaint());
        CharSequence txt = landAiBody.getText();
        if (txt == null) txt = "";
        int textW = Math.max(1, width - landAiBody.getPaddingLeft() - landAiBody.getPaddingRight());
        android.text.StaticLayout sl = new android.text.StaticLayout(txt, tp, textW,
                android.text.Layout.Alignment.ALIGN_NORMAL, 1f, dp(5), true);
        int textH = sl.getHeight() + landAiBody.getPaddingTop() + landAiBody.getPaddingBottom();
        int extra = Math.max(1, Math.round(0.5f * d));
        int scrollMax = landAiScrollMax(width);
        return Math.min(textH, scrollMax) + extra;
    }

    /**
     * v7.2ab: exact wrapped height of the summary body measured through its real parent chain
     * (same result as the panel's WRAP_CONTENT layout pass). The StaticLayout estimate can be
     * off by a line, which made the expand/collapse animations land short and snap at the end.
     * Falls back to the text estimate if measuring is unavailable.
     */
    private int measureLandAiBodyExact(int width) {
        if (landAiBodyWrap == null) return 0;
        try {
            View v = landAiBodyWrap;
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            int keepH = lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.height;
            if (lp != null && keepH != ViewGroup.LayoutParams.WRAP_CONTENT) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                v.setLayoutParams(lp);
            }
            int wSpec = View.MeasureSpec.makeMeasureSpec(Math.max(1, width), View.MeasureSpec.EXACTLY);
            int hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            v.measure(wSpec, hSpec);
            int h = v.getMeasuredHeight();
            if (lp != null && lp.height != keepH) {
                lp.height = keepH;
                v.setLayoutParams(lp);
            }
            if (h > 0) return h;
        } catch (Throwable ignored) {
        }
        return measureLandAiBody(width);
    }

    /**
     * v7.2w: capping lives inside LandAiScrollView.onMeasure so landAiBody is measured only by
     * its real parent chain — external TextView.measure() polluted measuredWidth on mode switch
     * (panel widened to fullscreen then children laid out with a stale wider TextView width).
     */
    private void capLandAiScroll() {
        if (landAiScroll == null || !landAiExpanded) return;
        ViewGroup.LayoutParams lp = landAiScroll.getLayoutParams();
        if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            landAiScroll.setLayoutParams(lp);
        } else if (landAiScroll.getParent() != null) {
            landAiScroll.requestLayout();
        }
    }

    /** ScrollView that caps its measured height to landAiScrollMax using its own widthMeasureSpec. */
    private final class LandAiScrollView extends ScrollView {
        LandAiScrollView(Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (landAiExpanded && landAiPanel != null) {
                int wSize = View.MeasureSpec.getSize(widthMeasureSpec)
                        - getPaddingLeft() - getPaddingRight();
                int maxH = landAiScrollMax(Math.max(1, wSize));
                int mode = View.MeasureSpec.getMode(heightMeasureSpec);
                if (mode == View.MeasureSpec.UNSPECIFIED || View.MeasureSpec.getSize(heightMeasureSpec) > maxH) {
                    heightMeasureSpec = View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    private static long landAiExpandMs() {
        return 420L;
    }

    private static long landAiCollapseMs() {
        return 340L;
    }

    private static int landAiTopMargin(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        return lp instanceof ViewGroup.MarginLayoutParams ? ((ViewGroup.MarginLayoutParams) lp).topMargin : 0;
    }

    private static void setLandAiTopMargin(View v, int m) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).topMargin = m;
            v.setLayoutParams(lp);
        }
    }

    /**
     * v7.2u: mirrors portrait animateAiBody so the summary opens/closes with the exact same
     * feel: 420ms easeOut (0.22,1,0.36,1) expand and 340ms easeInOut (0.4,0,0.2,1) collapse,
     * height + 8dp top margin interpolated together (no end-of-collapse snap), body copy
     * fading and lifting 12dp into place, and the expanded glass scrim (solid 0 -> 1)
     * following the animation progress.
     */
    private void animateLandAiBody(final boolean expand) {
        final View body = landAiBodyWrap;
        if (body == null) return;
        if (landAiAnim != null) {
            ValueAnimator prev = landAiAnim;
            landAiAnim = null;
            prev.removeAllListeners();
            prev.cancel();
        }
        // v7.2ab: the live page layer stays visible through the height animation — its clip
        // window is resized in place every frame by syncLandAiGlass() (no fallback / fade).
        int parentW = landAiPanel == null ? 0
                : landAiPanel.getWidth() - landAiPanel.getPaddingLeft() - landAiPanel.getPaddingRight();
        final int endMargin = dp(8);
        final int startH;
        final int endH;
        final float startAlpha;
        final int startMargin;
        if (expand) {
            body.setVisibility(View.VISIBLE);
            int cur = body.getHeight();
            if (cur > 0 && body.getLayoutParams().height > 0) {
                startH = cur;
                startAlpha = body.getAlpha();
                startMargin = landAiTopMargin(body);
            } else {
                startH = 0;
                startAlpha = 0f;
                startMargin = 0;
                body.setAlpha(0f);
                body.setTranslationY(dp(12));
                ViewGroup.LayoutParams lp = body.getLayoutParams();
                if (lp != null) {
                    lp.height = 0;
                    body.setLayoutParams(lp);
                }
                setLandAiTopMargin(body, 0);
                body.requestLayout();
            }
            endH = Math.max(0, measureLandAiBodyExact(Math.max(1, parentW)));
        } else {
            startH = Math.max(1, body.getHeight());
            startAlpha = body.getAlpha();
            startMargin = landAiTopMargin(body);
            endH = 0;
        }
        final float startSlide = body.getTranslationY();
        final float endSlide = expand ? 0f : dp(12) * 0.6f;
        final float startSolid = landAiBg != null ? landAiBg.solid() : (expand ? 0f : 1f);
        final float endSolid = expand ? 1f : 0f;
        if (startH == endH) {
            ViewGroup.LayoutParams lp = body.getLayoutParams();
            if (lp != null) {
                lp.height = expand ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                body.setLayoutParams(lp);
            }
            setLandAiTopMargin(body, expand ? endMargin : 0);
            body.setAlpha(1f);
            body.setTranslationY(0f);
            if (!expand) body.setVisibility(View.GONE);
            else capLandAiScroll();
            if (landAiBg != null) landAiBg.setSolid(endSolid);
            syncLandAiShadow();
            syncLandAiGlass();
            refreshLandGlassLive();
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        landAiAnim = anim;
        final long durMs = expand ? landAiExpandMs() : landAiCollapseMs();
        anim.setDuration(durMs);
        if (Build.VERSION.SDK_INT >= 21) {
            anim.setInterpolator(expand ? new PathInterpolator(0.22f, 1f, 0.36f, 1f)
                    : new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        } else {
            anim.setInterpolator(expand ? new DecelerateInterpolator(1.6f) : new AccelerateDecelerateInterpolator());
        }
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                int h = startH + Math.round((endH - startH) * f);
                int m = startMargin + Math.round(((expand ? endMargin : 0) - startMargin) * f);
                ViewGroup.LayoutParams lp = body.getLayoutParams();
                if (lp != null) {
                    lp.height = h;
                    body.setLayoutParams(lp);
                }
                if (landAiTopMargin(body) != m) setLandAiTopMargin(body, m);
                float alpha = startAlpha + ((expand ? 1f : 0f) - startAlpha) * f;
                body.setAlpha(expand ? Math.min(1f, alpha * 1.12f) : alpha);
                body.setTranslationY(startSlide + (endSlide - startSlide) * f);
                if (landAiBg != null) landAiBg.setSolid(startSolid + (endSolid - startSolid) * f);
                syncLandAiShadow();
                syncLandAiGlass();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (landAiAnim != a) return;
                landAiAnim = null;
                if (landAiBodyWrap == null) return;
                ViewGroup.LayoutParams lp = body.getLayoutParams();
                if (lp != null) {
                    lp.height = expand ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                    body.setLayoutParams(lp);
                }
                setLandAiTopMargin(body, expand ? endMargin : 0);
                if (!expand) {
                    body.setVisibility(View.GONE);
                    body.setAlpha(1f);
                    body.setTranslationY(0f);
                } else {
                    body.setAlpha(1f);
                    body.setTranslationY(0f);
                    capLandAiScroll();
                }
                if (landAiBg != null) landAiBg.setSolid(endSolid);
                syncLandAiShadow();
                // v7.2ab: the WRAP_CONTENT height only lands on the next layout pass — resync
                // the page clip window after that so place() never snaps to a stale rect.
                if (landAiPanel != null) {
                    landAiPanel.post(new Runnable() {
                        @Override
                        public void run() {
                            if (viewDestroyed) return;
                            syncLandAiGlass();
                            refreshLandGlassLive();
                        }
                    });
                } else {
                    syncLandAiGlass();
                    refreshLandGlassLive();
                }
            }
        });
        // v7.2ab: same duration + curve as the native height animator; runs on the WebView
        // compositor in lockstep, so the frosted window resizes smoothly with zero per-frame calls.
        // collapse animates the body's top margin to 0, expand to dp(8) — the delta must use the
        // real end margin so the page clip window lands exactly on the final panel height.
        final int endBodyMargin = expand ? endMargin : 0;
        animateLandGlassLive((endH + endBodyMargin) - (startH + startMargin), durMs,
                expand ? "cubic-bezier(0.22,1,0.36,1)" : "cubic-bezier(0.4,0,0.2,1)");
        anim.start();
    }

    /**
     * v7.2ab: the summary arrives while the sheet is already expanded (first expand starts on
     * the loading placeholder): re-measure the body and animate old -> new height with the same
     * curve on both the native sheet and the page's live blurred clip window, so neither the
     * card nor its frosted backdrop snaps when the text grows/shrinks.
     */
    private void settleLandAiExpandedContent() {
        final View body = landAiBodyWrap;
        if (body == null || landAiPanel == null || landAiBody == null || !landAiExpanded) return;
        if (body.getVisibility() != View.VISIBLE) return;
        if (landAiAnim != null) {
            // still expanding: restart the expand from the current height/alpha/slide so the new
            // measured text height is reached without cutting the fade or snapping the sheet
            animateLandAiBody(true);
            return;
        }
        int parentW = Math.max(1, landAiPanel.getWidth()
                - landAiPanel.getPaddingLeft() - landAiPanel.getPaddingRight());
        int curH = Math.max(1, body.getHeight());
        int targetH = Math.max(0, measureLandAiBodyExact(parentW));
        int dH = targetH - curH;
        if (Math.abs(dH) < dp(2)) {
            ViewGroup.LayoutParams lp0 = body.getLayoutParams();
            if (lp0 != null) {
                lp0.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                body.setLayoutParams(lp0);
            }
            capLandAiScroll();
            syncLandAiShadow();
            syncLandAiGlass();
            refreshLandGlassLive();
            return;
        }
        // v7.2aj: the new copy fades in under the growth instead of popping at full opacity
        body.setAlpha(0f);
        body.setTranslationY(0f);
        ViewGroup.LayoutParams lp = body.getLayoutParams();
        if (lp != null) {
            lp.height = curH;
            body.setLayoutParams(lp);
        }
        setLandAiTopMargin(body, dp(8));
        if (landAiBg != null) landAiBg.setSolid(1f);
        final long dur = 300L;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        landAiAnim = anim;
        anim.setDuration(dur);
        if (Build.VERSION.SDK_INT >= 21) {
            anim.setInterpolator(new PathInterpolator(0.25f, 0.1f, 0.25f, 1f));
        } else {
            anim.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        final int fromH = curH, toH = targetH;
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                int h = fromH + Math.round((toH - fromH) * f);
                ViewGroup.LayoutParams lp2 = body.getLayoutParams();
                if (lp2 != null) {
                    lp2.height = h;
                    body.setLayoutParams(lp2);
                }
                body.setAlpha(Math.min(1f, f * 1.15f));
                syncLandAiShadow();
                syncLandAiGlass();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (landAiAnim != a) return;
                landAiAnim = null;
                if (landAiBodyWrap == null) return;
                ViewGroup.LayoutParams lp2 = body.getLayoutParams();
                if (lp2 != null) {
                    lp2.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    body.setLayoutParams(lp2);
                }
                setLandAiTopMargin(body, dp(8));
                body.setAlpha(1f);
                body.setTranslationY(0f);
                capLandAiScroll();
                if (landAiBg != null) landAiBg.setSolid(1f);
                syncLandAiShadow();
                if (landAiPanel != null) {
                    landAiPanel.post(new Runnable() {
                        @Override
                        public void run() {
                            if (viewDestroyed) return;
                            syncLandAiGlass();
                            refreshLandGlassLive();
                        }
                    });
                } else {
                    syncLandAiGlass();
                    refreshLandGlassLive();
                }
            }
        });
        animateLandGlassLive(dH, dur, "cubic-bezier(0.25,0.1,0.25,1)");
        anim.start();
    }

    private void requestLandAiSummary() {
        if (landAiRequested) return;
        // v7.2af: never spend an AI call when the summary switch is off
        if (!landAiAllowed()) return;
        final Activity act = getActivity();
        if (act == null) return;
        landAiRequested = true;
        landAiAttempt = 0;
        landAiLastError = "";
        landAiMaxAttempts = RssAi.MAX_ATTEMPTS;
        if (!RssAi.isConfigured(act)) {
            landAiRequested = false;
            landAiState = "error";
            landAiError = "请先在设置中配置 AI 接口与 API Key";
            refreshLandAi();
            return;
        }
        landAiState = "loading";
        landAiError = "";
        refreshLandAi();
        final String title = landArticle == null ? "" : landArticle.title;
        final String plain = landAiPlain;
        final int gen = ++landAiGen;
        final long articleId = landAiArticleId;
        final String sig = landAiSig;
        landAiReq = RssAi.summarize(act.getApplicationContext(), title, plain, new RssAi.RetryCallback() {
            @Override
            public void onAttempt(int attempt, int maxAttempts, String lastError) {
                if (viewDestroyed || gen != landAiGen || articleId != landAiArticleId) return;
                landAiAttempt = attempt;
                landAiMaxAttempts = maxAttempts;
                if (lastError != null) landAiLastError = lastError;
                landAiState = "loading";
                refreshLandAi();
                if (landAiExpanded) settleLandAiExpandedContent();
            }

            @Override
            public void onResult(String summary, String error, boolean cancelled, int attempts) {
                if (viewDestroyed || gen != landAiGen || articleId != landAiArticleId) return;
                landAiReq = null;
                landAiRequested = false;
                if (summary != null && summary.length() > 0) {
                    landAiState = "done";
                    landAiSummary = summary.trim();
                    landAiError = "";
                    landAiLastError = "";
                    persistLandAiSummary(articleId, sig, landAiSummary);
                } else {
                    landAiState = "error";
                    landAiError = error == null ? "" : error;
                }
                refreshLandAi();
                if (landAiExpanded) settleLandAiExpandedContent();
                syncLandAiGlass();
            }
        });
    }

    private void cancelLandAiRetry() {
        RssAi.Request r = landAiReq;
        landAiReq = null;
        if (r != null) r.cancel();
        landAiRequested = false;
        if ("loading".equals(landAiState)) {
            landAiState = "error";
            landAiError = "已停止自动重试";
            Activity a = getActivity();
            if (a != null) {
                android.widget.Toast.makeText(a, "已停止重试", android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** v7.2s: persists the generated summary so the portrait page reuses it (same signature). */
    private void persistLandAiSummary(final long articleId, final String sig, final String summary) {
        if (articleId <= 0 || summary == null || summary.length() == 0) return;
        final Activity act = getActivity();
        if (act == null) return;
        final Context app = act.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    RssStore.get(app).saveAiSummary(articleId, sig, summary);
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    /** v7.2s: in the three-pane layout the article gets bottom padding so its last lines can
     *  scroll above the floating AI panel (fullscreen paged reading is left untouched). */
    private void applyLandAiArticlePad() {
        if (landArticleWeb == null) return;
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        if (landArticleFullscreen || landAiPanel == null || landArticle == null || !landAiAllowed()) {
            evalLandJs("(function(){var s=document.getElementById('rss-land-ai-pad');"
                    + "if(s&&s.parentNode)s.parentNode.removeChild(s);})();");
            return;
        }
        int padCss = LAND_AI_BAR_DP + Math.round(landInsetBottom / d) + 12;
        evalLandJs("(function(){var s=document.getElementById('rss-land-ai-pad');"
                + "if(!s){s=document.createElement('style');s.id='rss-land-ai-pad';"
                + "(document.head||document.documentElement).appendChild(s);}"
                + "s.textContent='.rss-wrapper{padding-bottom:" + padCss + "px !important;}';})();");
    }

    /**
     * v7.2x: pure native frosted glass sync. Publishes WebView physical width so the page's
     * requestAnimationFrame loop can convert scrollY / pager matrix translateX into physical px
     * for onGlassScroll (60fps BitmapShader LocalMatrix offset between snapshot captures),
     * and keeps the page-number indicator centred in [0, panelLeft].
     */
    private void syncLandAiGlass() {
        if (landAiPanel == null || landAiBg == null) return;
        if (landArticleWeb == null) return;
        // Pure native snapshot glass: only the page-number indicator needs syncing so it stays
        // centred in the area to the left of a right-docked fullscreen panel.
        int webW = landArticleWeb.getWidth();
        int pl = 0, pw = 0;
        if (landArticle != null && landAiPanel.getVisibility() == View.VISIBLE
                && landAiPanel.getWidth() > 0) {
            int[] pLoc = new int[2], wLoc = new int[2];
            try {
                landAiPanel.getLocationInWindow(pLoc);
                landArticleWeb.getLocationInWindow(wLoc);
                pl = pLoc[0] - wLoc[0];
                pw = landAiPanel.getWidth();
            } catch (Throwable ignored) {
            }
        }
        // v7.2ab: while the live blurred layer is showing, resize its clip window to the current
        // panel rect in the same call — expand/collapse tracks the height animation per frame
        // with no hide, no snapshot capture and no liveMix fade.
        boolean placeLive = false;
        int[] g = new int[5];
        String placeKey = null;
        if (landAiAnim == null && landGlassVisible && landGlassLive
                && canLandGlassLive() && landGlassGeom(g)) {
            placeKey = landGlassKey(g);
            placeLive = true;
            landGlassSentCmd = placeKey;
        }
        String cmd = "(function(){window.__rssWebW=" + webW
                + ";if(window.__rssLandPageInd)window.__rssLandPageInd("
                + pl + "," + pw + "," + webW + ");"
                + (placeLive ? landGlassPlaceJs(g) : "")
                + "})();";
        if (!cmd.equals(landGlassLastCmd)) {
            landGlassLastCmd = cmd;
            evalLandJs(cmd);
        }
    }

    /** v7.2ab: current panel rect in WebView physical px -> {left, top, width, height, webW}. */
    private boolean landGlassGeom(int[] out) {
        if (landAiPanel == null || landArticleWeb == null) return false;
        int[] pLoc = new int[2], wLoc = new int[2];
        try {
            landAiPanel.getLocationInWindow(pLoc);
            landArticleWeb.getLocationInWindow(wLoc);
        } catch (Throwable t) {
            return false;
        }
        int webW = landArticleWeb.getWidth();
        int w = landAiPanel.getWidth(), h = landAiPanel.getHeight();
        if (webW <= 0 || w <= 0 || h <= 0) return false;
        out[0] = pLoc[0] - wLoc[0];
        out[1] = pLoc[1] - wLoc[1];
        out[2] = w;
        out[3] = h;
        out[4] = webW;
        return true;
    }

    private static String landGlassKey(int[] g) {
        return g[0] + "," + g[1] + "," + g[2] + "," + g[3] + "," + g[4];
    }

    /** v7.2ab: page-side call placing/resizing the existing live glass window (no ack). */
    private String landGlassPlaceJs(int[] g) {
        int rad = dp(14), blur = dp(14);
        return "if(window.__rssLandGlassPlace)window.__rssLandGlassPlace("
                + g[0] + "," + g[1] + "," + g[2] + "," + g[3] + "," + rad + "," + blur + "," + g[4] + ");";
    }

    /** v7.2aa: page-side call creating/showing the live glass window (acks via "live"). */
    private String landGlassShowJs(int[] g) {
        int rad = dp(14), blur = dp(14);
        return "if(window.__rssLandGlassShow)window.__rssLandGlassShow("
                + g[0] + "," + g[1] + "," + g[2] + "," + g[3] + "," + rad + "," + blur + "," + g[4] + ");";
    }

    /**
     * v7.2ab: hands the panel height animation's clip-window resize to a page-side CSS transition
     * with the same duration and easing curve, so the blurred backdrop follows on the WebView
     * compositor at display refresh rate with a single JS call (no per-frame bridge round-trips,
     * no snapshot fallback, no liveMix fade).
     */
    private void animateLandGlassLive(int dHpx, long durMs, String ease) {
        if (dHpx == 0 || landGlassUnsupported || !landGlassJsReady) return;
        if (!landGlassVisible || !landGlassLive || !canLandGlassLive()) return;
        if (landArticleWeb == null) return;
        landGlassSentCmd = null; // force one exact place() sync once the final layout settles
        evalLandJs("(function(){if(window.__rssLandGlassAnim)window.__rssLandGlassAnim("
                + dHpx + "," + durMs + ",\"" + ease + "\");})();");
    }

    /**
     * v7.2aa: whether the page's live blurred clone should be visible right now. Only static,
     * settled panel states use live glass; animations, scene switches and loading use the
     * native snapshot fallback so no sharp / stale backdrop can ever show through.
     */
    private boolean canLandGlassLive() {
        if (landGlassUnsupported || !landGlassJsReady || landGlassHideCb != null) return false;
        if (landArticleWeb == null || landAiPanel == null || landAiBg == null || landArticle == null) return false;
        if (landPageLoading || landGlassFsPending || viewDestroyed) return false;
        if (landAiPanel.getVisibility() != View.VISIBLE) return false;
        if (landAiPanel.getWidth() <= 0 || landAiPanel.getHeight() <= 0) return false;
        // v7.2ab: the height expand/collapse keeps the live page layer and only resizes its
        // clip window per frame; pane-scale gestures and fullscreen switches still fall back.
        // v7.2ac: the clean fullscreen switch keeps the new scene static under the held frame,
        // so an already-live layer stays on and is re-placed to the final panel rect.
        if ((landPaneAnim != null || landSwitchOverlay != null) && !landFsKeepLive) return false;
        return true;
    }

    /** v7.2aa: drop back to the native opaque base + snapshot fallback immediately. */
    private void disableLandGlassForFallback(boolean clearSnap) {
        landGlassLive = false;
        landGlassVisible = false;
        landGlassSentCmd = null;
        if (landAiBg != null) {
            landAiBg.setLive(false, false);
            if (clearSnap) landAiBg.clearSnapshot();
        }
    }

    /**
     * v7.2aa: asks the page to hide its live glass and runs {@code onHidden} once JS confirms the
     * layer is gone (or on a short timeout). Native must already be in fallback mode so no sharp
     * article flashes in between; the page paints a clean glass-less frame before native
     * captures a fallback / scene-switch snapshot.
     */
    private void hideLandGlassThen(final Runnable onHidden) {
        if (!landGlassJsReady || landGlassUnsupported || landArticleWeb == null) {
            if (onHidden != null) onHidden.run();
            return;
        }
        final long token = ++landGlassHideToken;
        landGlassHideCb = onHidden;
        try {
            evalLandJs("if(window.__rssLandGlassHide)window.__rssLandGlassHide();");
        } catch (Throwable ignored) {
        }
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token == landGlassHideToken && landGlassHideCb != null) runLandGlassHideCb(token);
            }
        }, 150L);
    }

    private void runLandGlassHideCb(long token) {
        if (token != landGlassHideToken) return;
        Runnable cb = landGlassHideCb;
        landGlassHideCb = null;
        try {
            if (cb != null) cb.run();
        } catch (Throwable ignored) {
        } finally {
            // the hidden ack may have landed after an animation / layout already settled
            refreshLandGlassLive();
        }
    }

    /**
     * v7.2aa: synchronises the page's live glass rect with the native panel geometry. Sends the
     * rect in WebView physical px; the page converts with its measured CSS/px ratio and acks via
     * onGlassEvent("live") after two compositor frames, at which point native fades the fallback
     * out and lets the live blurred clone show through the veil.
     */
    private void refreshLandGlassLive() {
        if (landAiPanel == null || landAiBg == null || landArticleWeb == null || landArticlePane == null) return;
        if (!canLandGlassLive()) {
            boolean wasLiveOrVisible = landGlassLive || landGlassVisible
                    || (landAiBg != null && landAiBg.liveMix() > 0.001f);
            if (wasLiveOrVisible) {
                disableLandGlassForFallback(true);
                if (landGlassJsReady && !landGlassUnsupported) {
                    evalLandJs("if(window.__rssLandGlassHide)window.__rssLandGlassHide();");
                }
                scheduleLandAiFrostCapture(160L);
            }
            return;
        }
        // v7.2ab: the height animation already resizes the clip window every frame through
        // syncLandAiGlass(); skip duplicate calls until layout settles after the animation.
        if (landAiAnim != null && landGlassVisible && landGlassLive) return;
        int[] g = new int[5];
        if (!landGlassGeom(g)) return;
        String key = landGlassKey(g);
        if (landGlassVisible && landGlassLive) {
            // geometry changed while the live layer is showing: resize in place — never hide
            // and re-show (that used to drop the backdrop and fade back in on every layout)
            if (key.equals(landGlassSentCmd)) return;
            landGlassSentCmd = key;
            evalLandJs("(function(){" + landGlassPlaceJs(g) + "})();");
            return;
        }
        if (key.equals(landGlassSentCmd)) {
            if (landGlassVisible && !landGlassLive) {
                landGlassLive = true;
                landAiBg.setLive(true, true);
            }
            return;
        }
        landGlassSentCmd = key;
        landGlassVisible = false;
        if (landGlassLive) {
            landGlassLive = false;
            landAiBg.setLive(false, false);
            landAiBg.clearSnapshot();
        }
        evalLandJs("(function(){" + landGlassShowJs(g) + "})();");
    }

    /**
     * v7.2aa: used before transforms that move/scale the whole scene (back-swipe preview): leave
     * live mode instantly, hide the page glass, then capture a clean fallback snapshot.
     * (v7.2ab: the panel's height expand/collapse no longer uses this — it keeps the live layer
     * and resizes its clip window in place each frame.)
     */
    private void prepareLandFallbackForAnim() {
        boolean wasLive = landGlassLive || landGlassVisible
                || (landAiBg != null && landAiBg.liveMix() > 0.001f);
        if (!wasLive) return;
        disableLandGlassForFallback(true);
        hideLandGlassThen(new Runnable() {
            @Override
            public void run() {
                if (viewDestroyed) return;
                landAiFrostLastCapture = 0L;
                captureLandAiFrost();
            }
        });
    }

    private final Runnable landAiFrostRetry = new Runnable() {
        @Override
        public void run() {
            if (!viewDestroyed) captureLandAiFrost();
        }
    };

    private final Runnable landAiFrostSettle = new Runnable() {
        @Override
        public void run() {
            if (!viewDestroyed) captureLandAiFrost();
        }
    };

    private void scheduleLandAiFrostCapture(long delayMs) {
        handler.removeCallbacks(landAiFrostSettle);
        handler.postDelayed(landAiFrostSettle, delayMs);
    }

    /**
     * v7.2x: captures the bottom-anchored strip on UI thread (tiny 1/8 bitmap) and blurs off the
     * UI thread. Between captures the blurred bitmap slides at 60fps via BitmapShader LocalMatrix
     * driven by onGlassScroll — real-time tracking with zero UI capture during scroll frames.
     */
    private void captureLandAiFrost() {
        if (landAiPanel == null || landAiBg == null || landArticleWeb == null || landArticlePane == null) return;
        if (landGlassLive || landGlassVisible || landGlassHideCb != null) return;
        if (landAiPanel.getVisibility() != View.VISIBLE || landSwitchOverlay != null) return;
        final int w = landAiPanel.getWidth(), h = landAiPanel.getHeight();
        if (w <= 0 || h <= 0 || landArticleWeb.getWidth() <= 0) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (now - landAiFrostLastCapture < landAiFrostInterval) {
            handler.removeCallbacks(landAiFrostRetry);
            handler.postDelayed(landAiFrostRetry, landAiFrostInterval - (now - landAiFrostLastCapture));
            return;
        }
        landAiFrostLastCapture = now;
        int bottomMargin = 0;
        ViewGroup.LayoutParams praw = landAiPanel.getLayoutParams();
        if (praw instanceof FrameLayout.LayoutParams) {
            bottomMargin = ((FrameLayout.LayoutParams) praw).bottomMargin;
        }
        int headerH = dp(LAND_AI_BAR_HEADER);
        View hc = landAiPanel.getChildCount() > 0 ? landAiPanel.getChildAt(0) : null;
        if (hc != null && hc.getHeight() > 0) headerH = hc.getHeight();
        int innerW = Math.max(1, w - landAiPanel.getPaddingLeft() - landAiPanel.getPaddingRight());
        int bodyH = measureLandAiBody(innerW);
        int wantCapH = landAiPanel.getPaddingTop() + headerH + dp(8) + bodyH
                + landAiPanel.getPaddingBottom();
        int paneH = landArticlePane.getHeight();
        int capH = Math.max(h, wantCapH);
        if (paneH > 0 && capH > paneH - bottomMargin) capH = Math.max(h, paneH - bottomMargin);

        int[] pLoc = new int[2], wLoc = new int[2];
        try {
            landAiPanel.getLocationInWindow(pLoc);
            landArticleWeb.getLocationInWindow(wLoc);
        } catch (Throwable t) {
            return;
        }
        final int scale = 8;
        final int sw = Math.max(1, w / scale);
        final int sh = Math.max(1, (int) Math.ceil(capH / (float) scale));
        final Bitmap bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        final float d = getResources().getDisplayMetrics().density;
        final double sigma = 14.0 * d / scale;
        final int r = Math.max(2, (int) Math.round((Math.sqrt(4.0 * sigma * sigma + 1.0) - 1.0) * 0.5));
        final int gen = landAiFrostGen;
        final int designH = capH;
        final float capYPx = landGlassYPx;
        final float capXPx = landGlassXPx;
        try {
            long drawStart = android.os.SystemClock.uptimeMillis();
            Canvas c = new Canvas(bmp);
            Context pc = landAiPanel.getContext();
            c.drawColor(RssColors.pageBg(pc));
            c.scale(sw / (float) w, sh / (float) capH);
            int dx = wLoc[0] - pLoc[0];
            int dy = wLoc[1] - (pLoc[1] + h - capH);
            c.translate(dx, dy);
            c.clipRect(-dx, -dy, w - dx, capH - dy);
            landArticleWeb.draw(c);
            long drawCost = android.os.SystemClock.uptimeMillis() - drawStart;
            landAiFrostInterval = drawCost >= 8L ? 240L : (drawCost >= 4L ? 170L : 120L);
            final int[] px = new int[sw * sh];
            bmp.getPixels(px, 0, sw, 0, 0, sw, sh);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        RssFrost.blur(px, sw, sh, r, RssFrost.PASSES);
                        bmp.setPixels(px, 0, sw, 0, 0, sw, sh);
                        handler.post(new RssFrostBgTask(bmp, gen, designH, capYPx, capXPx));
                    } catch (Throwable ignored) {
                    }
                }
            }, "rss-land-frost-blur").start();
        } catch (Throwable ignored) {
        }
    }

    private final class RssFrostBgTask implements Runnable {
        private final Bitmap bmp;
        private final int gen;
        private final int designH;
        private final float capYPx, capXPx;

        RssFrostBgTask(Bitmap b, int g, int dh, float cy, float cx) {
            bmp = b;
            gen = g;
            designH = dh;
            capYPx = cy;
            capXPx = cx;
        }

        @Override
        public void run() {
            if (viewDestroyed || gen != landAiFrostGen || landAiBg == null) return;
            landFrostCapYPx = capYPx;
            landFrostCapXPx = capXPx;
            landAiBg.setSnapshot(bmp, designH, -(landGlassYPx - capYPx), landGlassXPx - capXPx);
        }
    }

    private void applyLandAiTheme() {
        if (landAiPanel == null) return;
        Context ctx = landAiPanel.getContext();
        boolean nightNow = RssColors.isNight(ctx);
        if (landAiBg != null) landAiBg.setNight(nightNow);
        if (landAiShadow != null && landAiShadowNight != nightNow) {
            landAiShadowNight = nightNow;
            float sd = getResources().getDisplayMetrics().density;
            landAiShadow.setBackgroundDrawable(new LandSheetShadow(sd, dp(14), dp(24), dp(24), dp(24),
                    nightNow ? 0x5a000000 : 0x34000000));
        }
        if (landAiTitle != null) {
            landAiTitle.setTextColor(RssColors.dialogTitle(ctx));
            applyLandAiTextHalo(landAiTitle);
        }
        if (landAiToggle != null) {
            landAiToggle.setTextColor(RssColors.meta(ctx));
            applyLandAiTextHalo(landAiToggle);
        }
        if (landAiBody != null) {
            landAiBody.setTextColor(RssColors.dialogMessage(ctx));
            applyLandAiTextHalo(landAiBody);
        }
        if (landAiDivider != null) landAiDivider.setBackgroundColor(RssColors.dialogDivider(ctx));
        refreshLandAi();
        syncLandAiGlass();
        refreshLandGlassLive();
        scheduleLandAiFrostCapture(120L);
    }

    private void releaseLandAi() {
        landAiGen++;
        landAiFrostGen++;
        cancelLandPaneSwitch();
        cancelLandBackPreview(false);
        if (landAiAnim != null) {
            try {
                landAiAnim.cancel();
            } catch (Throwable ignored) {
            }
            landAiAnim = null;
        }
        if (landAiReq != null) {
            try {
                landAiReq.cancel();
            } catch (Throwable ignored) {
            }
            landAiReq = null;
        }
        handler.removeCallbacks(landAiFrostRetry);
        handler.removeCallbacks(landAiFrostSettle);
        landGlassJsReady = false;
        landGlassUnsupported = false;
        landGlassLive = false;
        landGlassVisible = false;
        landGlassSentCmd = null;
        landGlassFsPending = false;
        landGlassHideToken++;
        landGlassHideCb = null;
        if (landAiBg != null) {
            landAiBg.setLive(false, false);
            landAiBg.clearSnapshot();
        }
        landAiRequested = false;
        landAiExpanded = false;
        landAiPanel = null;
        landAiShadow = null;
        landAiBodyWrap = null;
        landAiTitle = null;
        landAiToggle = null;
        landAiBody = null;
        landAiScroll = null;
        landAiDivider = null;
        landAiBg = null;
    }

    /**
     * v7.2w: pure native frosted-glass background. Always draws an opaque base colour plus the
     * bottom-anchored 1/8 blurred article snapshot (cross-faded between captures), a milky veil
     * and expanded scrim, then sheen / rim / hairline outline. Never relies on CSS backdrop-filter.
     */
    private final class LandAiBg extends Drawable {
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Paint veilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint solidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path rimPath = new Path();
        private final RectF rimRect = new RectF();
        private final Path clip = new Path();
        private final RectF clipRect = new RectF();
        private final RectF lastBounds = new RectF();
        private final android.graphics.Matrix bmpMatrix = new android.graphics.Matrix();
        private final float radius;
        private final float density;
        private final int sheenH;
        private final int rimH;
        private boolean night;
        private float solid;
        private Bitmap snap;
        private int snapDesignH = 1;
        private android.graphics.BitmapShader snapShader;
        private Paint prevPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private Bitmap prevSnap;
        private android.graphics.BitmapShader prevShader;
        private int prevDesignH = 1;
        private float prevBaseDY, prevBaseDX;
        private float shiftY, shiftX;
        private float snapMix = 1f;
        private ValueAnimator mixAnim;
        private float liveMix = 0f;
        private ValueAnimator liveAnim;
        private int veilTopA, veilBotA;
        private int solidMaxA;
        private LinearGradient veil;
        private int veilKey = -1;
        private LinearGradient sheenShader;
        private int sheenTop = Integer.MIN_VALUE;
        private LinearGradient rimShader;
        private int rimTop = Integer.MIN_VALUE;

        LandAiBg(Context ctx) {
            radius = dp(14);
            density = getResources().getDisplayMetrics().density;
            sheenH = Math.max(1, Math.round(16 * density));
            rimH = Math.max(1, Math.round(8 * density));
            night = RssColors.isNight(ctx);
            basePaint.setColor(night ? 0xff1b1b1b : 0xffffffff);
        }

        float solid() {
            return solid;
        }

        void setNight(boolean n) {
            night = n;
            basePaint.setColor(n ? 0xff1b1b1b : 0xffffffff);
            veil = null;
            veilKey = -1;
            sheenShader = null;
            sheenTop = Integer.MIN_VALUE;
            rimShader = null;
            rimTop = Integer.MIN_VALUE;
            invalidateSelf();
        }

        void setSolid(float s) {
            s = Math.max(0f, Math.min(1f, s));
            if (Math.abs(solid - s) < 0.001f) return;
            solid = s;
            invalidateSelf();
        }

        /** v7.2aa: 0 = opaque native snapshot fallback, 1 = transparent veil over the page's live
         *  blurred clone. Animated on hand-over so neither sharp copy nor flat card ever flashes. */
        float liveMix() {
            return liveMix;
        }

        void setLive(boolean live, boolean animate) {
            float target = live ? 1f : 0f;
            if (liveAnim != null) {
                ValueAnimator a = liveAnim;
                liveAnim = null;
                a.removeAllListeners();
                a.cancel();
            }
            if (!animate || Math.abs(liveMix - target) < 0.001f) {
                if (Math.abs(liveMix - target) >= 0.001f) {
                    liveMix = target;
                    veilKey = -1;
                    if (target == 0f) veil = null;
                    invalidateSelf();
                }
                return;
            }
            ValueAnimator a = ValueAnimator.ofFloat(liveMix, target);
            liveAnim = a;
            a.setDuration(180L);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator anim) {
                    liveMix = ((Float) anim.getAnimatedValue()).floatValue();
                    veilKey = -1;
                    invalidateSelf();
                }
            });
            a.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator anim) {
                    if (liveAnim == anim) {
                        liveAnim = null;
                        invalidateSelf();
                    }
                }
            });
            a.start();
        }

        void clearSnapshot() {
            if (mixAnim != null) {
                ValueAnimator a = mixAnim;
                mixAnim = null;
                a.removeAllListeners();
                a.cancel();
            }
            snap = null;
            snapShader = null;
            prevSnap = null;
            prevShader = null;
            snapMix = 1f;
            bmpPaint.setShader(null);
            prevPaint.setShader(null);
            invalidateSelf();
        }

        /** v7.2x: per-frame real-time offset of the blurred backdrop — GPU shader matrix only. */
        void setScrollOffset(float dy, float dx) {
            if (Math.abs(shiftY - dy) < 0.5f && Math.abs(shiftX - dx) < 0.5f) return;
            shiftY = dy;
            shiftX = dx;
            invalidateSelf();
        }

        void setSnapshot(Bitmap b, int designH, float initShiftY, float initShiftX) {
            if (b == null || b.isRecycled() || snap == b) return;
            if (mixAnim != null) {
                ValueAnimator a = mixAnim;
                mixAnim = null;
                a.cancel();
            }
            if (snap != null && !snap.isRecycled() && snapShader != null) {
                prevSnap = snap;
                prevShader = snapShader;
                prevDesignH = snapDesignH;
                prevBaseDY = shiftY - initShiftY;
                prevBaseDX = shiftX - initShiftX;
                snapMix = 0f;
                mixAnim = ValueAnimator.ofFloat(0f, 1f);
                mixAnim.setDuration(160L);
                mixAnim.setInterpolator(new DecelerateInterpolator());
                mixAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        snapMix = ((Float) a.getAnimatedValue()).floatValue();
                        invalidateSelf();
                    }
                });
                mixAnim.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator a) {
                        if (mixAnim == a) {
                            mixAnim = null;
                            snapMix = 1f;
                            prevSnap = null;
                            prevShader = null;
                            invalidateSelf();
                        }
                    }
                });
                mixAnim.start();
            } else {
                prevSnap = null;
                prevShader = null;
                snapMix = 1f;
            }
            snap = b;
            snapDesignH = Math.max(1, designH);
            // MIRROR on both axes so live panning / scrolling never reveals an unpainted edge
            snapShader = new android.graphics.BitmapShader(b,
                    Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
            bmpPaint.setShader(snapShader);
            shiftY = initShiftY;
            shiftX = initShiftX;
            invalidateSelf();
        }

        private void drawBottomAnchored(Canvas canvas, Rect b, Paint paint, Bitmap bmp,
                                        android.graphics.BitmapShader shader, int designH,
                                        float dy, float dx, int alpha) {
            if (shader == null || bmp == null || bmp.isRecycled() || alpha <= 0
                    || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return;
            float sx = b.width() / (float) bmp.getWidth();
            float sy = designH / (float) bmp.getHeight();
            float drawnH = bmp.getHeight() * sy;
            bmpMatrix.setScale(sx, sy);
            bmpMatrix.postTranslate(b.left + dx, b.bottom - drawnH + dy);
            shader.setLocalMatrix(bmpMatrix);
            paint.setShader(shader);
            paint.setAlpha(Math.min(255, Math.max(0, alpha)));
            canvas.drawRect(b, paint);
            paint.setAlpha(255);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            if (!lastBounds.equals(b)) {
                lastBounds.set(b);
                clip.reset();
                clipRect.set(b.left, b.top, b.right, b.bottom);
                float[] corners = new float[]{radius, radius, radius, radius, 0, 0, 0, 0};
                clip.addRoundRect(clipRect, corners, Path.Direction.CW);
            }
            int save = canvas.save();
            canvas.clipPath(clip);
            // v7.2aa: while the page's live blurred clone shows through, the opaque base and
            // snapshot fade out by liveMix so only the milky veil / sheen / rim remain on top.
            float fb = 1f - liveMix;
            int baseA = Math.round(255f * fb);
            if (baseA > 0) {
                basePaint.setAlpha(baseA);
                canvas.drawRect(b, basePaint);
                basePaint.setAlpha(255);
            }
            if (fb > 0.001f) {
                if (snapMix < 0.999f && prevSnap != null) {
                    drawBottomAnchored(canvas, b, prevPaint, prevSnap, prevShader, prevDesignH,
                            prevBaseDY + shiftY, prevBaseDX + shiftX, Math.round(255f * fb));
                }
                drawBottomAnchored(canvas, b, bmpPaint, snap, snapShader, snapDesignH,
                        shiftY, shiftX, Math.round(255f * snapMix * fb));
            }
            // milky frosted veil — v7.2aa slides to portrait's live veil (day 0x4e→0x8e,
            // night 0x58→0x92) as the live layer takes over, keeping the two orientations
            // visually identical in feel; fallback stays a touch denser for crisp snapshots.
            int wantTopA = Math.round((night ? 0x5e : 0x6c) + ((night ? 0x58 : 0x4e) - (night ? 0x5e : 0x6c)) * liveMix);
            int wantBotA = Math.round((night ? 0x98 : 0xa4) + ((night ? 0x92 : 0x8e) - (night ? 0x98 : 0xa4)) * liveMix);
            int wantSolidA = Math.round((night ? 0x4c : 0x50) + (0x44 - (night ? 0x4c : 0x50)) * liveMix);
            if (veil == null || veilKey != b.height() || veilTopA != wantTopA
                    || veilBotA != wantBotA) {
                veilKey = b.height();
                veilTopA = wantTopA;
                veilBotA = wantBotA;
                int vrgb = night ? 0xff1b1b1b : 0xffffffff;
                veil = new LinearGradient(0, b.top, 0, b.bottom,
                        Color.argb(wantTopA, Color.red(vrgb), Color.green(vrgb), Color.blue(vrgb)),
                        Color.argb(wantBotA, Color.red(vrgb), Color.green(vrgb), Color.blue(vrgb)),
                        Shader.TileMode.CLAMP);
            }
            veilPaint.setShader(veil);
            canvas.drawRect(b.left, b.top, b.right, b.bottom, veilPaint);
            if (solid > 0f) {
                solidPaint.setShader(null);
                solidPaint.setColor(night ? 0xff1b1b1b : 0xffffffff);
                solidPaint.setAlpha(Math.round(wantSolidA * solid));
                canvas.drawRect(b.left, b.top, b.right, b.bottom, solidPaint);
            }
            if (sheenShader == null || sheenTop != b.top) {
                int sa = night ? 0x10 : 0x2c;
                sheenShader = new LinearGradient(0, b.top, 0, b.top + sheenH,
                        Color.argb(sa, 255, 255, 255), 0x00ffffff, Shader.TileMode.CLAMP);
                sheenTop = b.top;
            }
            sheenPaint.setShader(sheenShader);
            canvas.drawRect(b.left, b.top, b.right, Math.min(b.bottom, b.top + sheenH), sheenPaint);
            // portrait FrostBg exact rim: tight 8dp gradient stroke along the top rounded edge
            if (rimShader == null || rimTop != b.top) {
                int ra = night ? 0x22 : 0x66;
                rimShader = new LinearGradient(0, b.top, 0, b.top + rimH,
                        Color.argb(ra, 255, 255, 255), 0x00ffffff, Shader.TileMode.CLAMP);
                rimPaint.setShader(rimShader);
                rimPaint.setStyle(Paint.Style.STROKE);
                rimPaint.setStrokeWidth(Math.max(1f, density * 0.75f));
                rimTop = b.top;
            }
            rimPaint.setShader(rimShader);
            float hw = rimPaint.getStrokeWidth() * 0.5f;
            float rr = Math.max(0f, radius - hw);
            rimRect.set(b.left + hw, b.top + hw, b.right - hw, b.bottom + radius);
            rimPath.reset();
            rimPath.addRoundRect(rimRect, new float[]{rr, rr, rr, rr, 0, 0, 0, 0}, Path.Direction.CW);
            canvas.drawPath(rimPath, rimPaint);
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

}