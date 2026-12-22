package com.smartisan.reader.rss;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.HorizontalScrollView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RelativeLayout;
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
    /** v7.1y: the bar shadow only shows while the pull-to-refresh header is exposed. */
    private final android.view.ViewTreeObserver.OnPreDrawListener shadowPullWatcher =
            new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    updateHeaderShadowReveal();
                    return true;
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
     * v7.1y: no shadow while the list rests at the top; it fades in with the pull-down header
     * and fades back out as the header retracts.
     */
    private void updateHeaderShadowReveal() {
        if (headerShadow == null || listView == null) return;
        int top = 0;
        int height = 0;
        try {
            com.smartisan.pullToRefresh.HeaderListView lv = listView.getRefreshableView();
            if (lv != null) {
                top = lv.getHeaderTop();
                height = lv.getHeaderHeight();
            }
        } catch (Throwable ignored) {
        }
        // The refresh header rests at paddingTop = -height (fully retracted); as the pull
        // grows, top rises towards 0 and the exposed fraction goes 0 -> 1.
        float reveal = 0f;
        if (height > 0) {
            float exposed = top + height;
            if (exposed > 0f) reveal = Math.min(1f, exposed / height);
        }
        if (reveal <= 0f) {
            headerShadow.setAlpha(0f);
            if (headerShadow.getVisibility() != View.INVISIBLE) headerShadow.setVisibility(View.INVISIBLE);
        } else {
            if (headerShadow.getVisibility() != View.VISIBLE) headerShadow.setVisibility(View.VISIBLE);
            headerShadow.setAlpha(reveal);
        }
    }

    /**
     * v5.6.27: re-applies the current theme to the existing home list without rebuilding the
     * view tree, so the theme switch keeps the list scroll position and loaded pages.
     */
    public void applyTheme() {
        Activity act = getActivity();
        if (act == null || viewDestroyed || root == null) return;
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
            // v7.1y: keep the band under the timeline (it shades the page background only,
            // never the list content); start hidden and let the pre-draw watcher reveal it
            // only while the pull-down header is exposed.
            headerShadow.setAlpha(0f);
            headerShadow.setVisibility(View.INVISIBLE);
            if (root != null) root.getViewTreeObserver().addOnPreDrawListener(shadowPullWatcher);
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
        RssSystemBars.listen(root, new RssSystemBars.InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                applyBottomInset(bottom);
            }
        });

        RssBus.setListener(this);
        buildTabs();
        loadData(true);
        return root;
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
        RssBus.clear(this);
        if (root != null) {
            try {
                android.view.ViewTreeObserver vto = root.getViewTreeObserver();
                if (vto.isAlive()) vto.removeOnPreDrawListener(shadowPullWatcher);
            } catch (Throwable ignored) {
            }
        }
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
        return rb.getId();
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
}
