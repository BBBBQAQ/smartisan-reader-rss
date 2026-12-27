package com.smartisan.reader.rss;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.smartisan.pullToRefresh.PullToRefreshBaseView;
import com.smartisan.pullToRefresh.PullToRefreshListView;
import com.smartisan.reader.R;
import com.smartisan.reader.views.StateView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * v5.6.45: single-feed "media home" presented as a dialog sheet above the manage page.
 * The v5.6.44 full-screen activity was turned into this card by user request
 * (弹窗样式，媒体主页的感觉，符合锤子风格审美).
 *
 * One rounded card, 24dp side gutter (same as every RSS dialog), top to bottom:
 *   1. Cover — the feed's newest article image with the feed title in Source Han Serif and
 *      a quiet meta line (category · article count · unread count) on the lower-left under
 *      a bottom scrim; when the feed has no image the cover is a plain solid traditional
 *      colour picked at random per open, carrying the same serif masthead and meta line
 *      directly on the flat colour (no scrim, no big initial letter) in white with a soft
 *      ink drop shadow, exactly like on a photo. A translucent ink disc "×"
 *      sits top-right on the cover so it stays legible on photos, light tints and dark
 *      covers alike.
 *   2. Action row — accent-tinted pill "标为已读" and ghost pill "刷新", each with a soft
 *      settings-card halo (rendered outside the pill bounds so it fades naturally) and a
 *      quick scale-down / overshoot press animation.
 *   3. Article list — the home RssAdapter rows (feed name hidden: the page IS the feed);
 *      pull-down refreshes this feed only, pull-up pages older articles, empty / error state
 *      carries the RSS accent button.
 *
 * The sheet registers as an extra RssBus listener, refreshes when the host page resumes
 * (e.g. returning from an article opened from here) and calls {@code onDismiss} when closed
 * so the manage page can reload its unread counts.
 */
public final class RssFeedDialog implements RssBus.Listener {

    /** Articles fetched per page (initial load and each "load more" step). */
    private static final int PAGE_SIZE = 40;
    /** Safety net: give up waiting for a pull-down refresh after this long. */
    private static final long REFRESH_WATCHDOG_MS = 60000L;
    /** Slightly deeper dim than the standard 0.45f so the large sheet reads as a floating card. */
    private static final float SHEET_DIM = 0.56f;
    /** Press scale of the cover close disc (slightly deeper than the pills: small target). */
    private static final float CLOSE_PRESS_SCALE = 0.92f;

    /** Typeface cache: asset path -> Typeface (a null value marks a failed load). */
    private static final HashMap<String, Typeface> TYPEFACES = new HashMap<String, Typeface>();
    /** The sheet currently open (only one at a time), so the host page can refresh it on resume. */
    private static WeakReference<RssFeedDialog> sActive;

    private final Activity activity;
    private final Context appCtx;
    private final long feedId;
    /** v7.2ap: preview mode — a recommended feed viewed before subscribing (no DB writes). */
    private final boolean preview;
    private final String previewInput;
    private final String previewCategory;
    private final Runnable onDismiss;
    private String feedTitle;

    private Dialog dialog;
    private boolean dismissed;

    private RssFeed feed;
    private int totalCount;
    private int unreadCount;
    private boolean feedError;

    private ImageView cover;
    private View coverTint;
    private int fallbackTint;
    private SheetBackdrop cardBg;
    private View scrim;
    private View textBox;
    private TextView titleView;
    private TextView subtitleView;
    private TextView markBtn;
    private PullToRefreshListView listView;
    private StateView stateView;
    private RssAdapter adapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AbsListView.OnScrollListener scrollListener;

    /** Bumped on every list reload; stale background results are dropped. */
    private int loadGen;
    private boolean loading;
    private boolean loadingMore;
    private boolean refreshing;
    private boolean hasMore;
    private int pullResetSeq;
    private Runnable refreshWatchdog;

    private int keepFirstPos = -1;
    private int keepFirstTop = 0;
    private int keepCount = 0;

    private RssFeedDialog(Activity activity, long feedId, String title, Runnable onDismiss) {
        this.activity = activity;
        this.appCtx = activity.getApplicationContext();
        this.feedId = feedId;
        this.preview = false;
        this.previewInput = null;
        this.previewCategory = null;
        this.feedTitle = title;
        this.onDismiss = onDismiss;
    }

    /** v7.2ap: preview sheet for a feed that is not subscribed yet. */
    private RssFeedDialog(Activity activity, String title, String feedUrl, String category, Runnable onDismiss) {
        this.activity = activity;
        this.appCtx = activity.getApplicationContext();
        this.feedId = 0L;
        this.preview = true;
        this.previewInput = feedUrl;
        this.previewCategory = category;
        this.feedTitle = title;
        this.onDismiss = onDismiss;
    }

    // ------------------------------------------------------------------ entry points

    /** Opens the feed home sheet for {@code feed}. */
    public static void show(Activity activity, RssFeed feed) {
        show(activity, feed, null);
    }

    public static void show(Activity activity, RssFeed feed, Runnable onDismiss) {
        if (activity == null || feed == null || feed.id <= 0 || activity.isFinishing()) return;
        String title = feed.title != null && feed.title.length() > 0 ? feed.title : feed.url;
        show(activity, feed.id, title, onDismiss);
    }

    public static void show(Activity activity, long feedId, String title, Runnable onDismiss) {
        if (activity == null || feedId <= 0 || activity.isFinishing()) return;
        // one sheet at a time: a second open replaces the first
        RssFeedDialog prev = active();
        if (prev != null) prev.dismiss();
        RssFeedDialog d = new RssFeedDialog(activity, feedId, title, onDismiss);
        d.open(pickFallbackTint());
    }

    /**
     * v7.2ap: opens the media-home sheet for a recommended feed without subscribing to it.
     * The feed is fetched in memory (no DB rows, no unread counts); the sheet hides
     * "标为已读" and shows a "预览" meta line instead.
     */
    public static void showPreview(Activity activity, String title, String feedUrl,
                                   String category, Runnable onDismiss) {
        if (activity == null || TextUtils.isEmpty(feedUrl) || activity.isFinishing()) return;
        RssFeedDialog prev = active();
        if (prev != null) prev.dismiss();
        RssFeedDialog d = new RssFeedDialog(activity, title, feedUrl, category, onDismiss);
        d.open(pickFallbackTint());
    }

    private static RssFeedDialog active() {
        RssFeedDialog d = sActive == null ? null : sActive.get();
        return d != null && !d.dismissed && d.dialog != null && d.dialog.isShowing() ? d : null;
    }

    /** v5.6.45: true while a sheet is open (host page uses it to refresh on resume). */
    public static boolean isShowing() {
        return active() != null;
    }

    /**
     * v5.6.45: true only when the open sheet sits above {@code host}. The sheet can be opened
     * from the article page ("更多" → 查看主页); if another article is then opened from that
     * sheet, the new article page must not treat the sheet (hosted by the previous page) as
     * its own — e.g. back must finish the new article, not close the sheet behind it.
     */
    public static boolean isShowingOn(Activity host) {
        RssFeedDialog d = active();
        return d != null && host != null && d.activity == host;
    }

    /**
     * v5.6.45: called from the host page's onResume — when the reader comes back from an
     * article opened from the sheet, the list and the header counts are refreshed in place.
     * Only the activity that hosts the sheet refreshes it.
     */
    public static void onHostResume(Activity host) {
        RssFeedDialog d = active();
        if (d == null || host == null || d.activity != host) return;
        d.captureListState();
        d.loadHeaderOnly();
        d.loadData(false);
    }

    /**
     * v5.6.45: closes the open sheet only when it is hosted by {@code host}; returns true
     * when it was closed (the host's back handler then consumes the key event).
     */
    public static boolean dismissOn(Activity host) {
        RssFeedDialog d = active();
        if (d == null || host == null || d.activity != host) return false;
        d.dismiss();
        return true;
    }

    /** v5.6.45: closes the open sheet, if any. */
    public static void dismissActive() {
        RssFeedDialog d = active();
        if (d != null) d.dismiss();
    }

    private void open(int tint) {
        sActive = new WeakReference<RssFeedDialog>(this);
        fallbackTint = tint;
        buildUi();
        RssBus.addListener(this);
        loadData(true);
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        // v5.6.45: card backdrop = a two-band rounded drawable: the top 158dp (the cover)
        // carries the cover colour — the photo-less tint, or sheet white while a photo is
        // shown — and the rest is the sheet surface. The rounded outline then anti-aliases
        // the solid cover against the dim window rather than against a white card, so a
        // solid tint no longer has a pale rim around its corners. No hairline stroke either:
        // a card stroke leaked a pale 1px rim around the photo; the rounded clip and the
        // outer halo already define the card silhouette. In-card dividers use `hair` below.
        cardBg = new SheetBackdrop(dp(14), dp(158), fallbackTint, RssColors.sheetBg(activity));
        card.setBackgroundDrawable(cardBg);
        card.setClipToOutline(true);
        try {
            card.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(14));
                }
            });
        } catch (Throwable ignored) {
        }
        card.setClickable(true);

        // ---- 1. cover + masthead ----
        FrameLayout coverBox = new FrameLayout(activity);
        // v5.6.45: the cover box itself stays transparent — the card backdrop (SheetBackdrop)
        // paints the cover band, so the tint and the photo fill the cover edge to edge with
        // no lighter panel peeking through the rounded corners or anti-aliased edges.
        coverBox.setBackgroundColor(Color.TRANSPARENT);
        card.addView(coverBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(158)));

        // v5.6.45: photo-less fallback backdrop — a plain solid traditional colour (random
        // per open) painted here; hidden while a cover photo is shown. The feed masthead is
        // drawn on top of it just like on a photo (only the centred initial glyph is gone).
        coverTint = new View(activity);
        coverTint.setBackgroundColor(fallbackTint);
        coverBox.addView(coverTint, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverBox.addView(cover, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // bottom scrim: transparent -> deep ink so the masthead text stays legible on any photo
        // (hidden on the photo-less solid cover, which needs no black fade)
        scrim = new View(activity);
        scrim.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x66000000, 0xd9000000}));
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(108));
        scrimLp.gravity = Gravity.BOTTOM;
        coverBox.addView(scrim, scrimLp);

        // masthead text, lower-left of the cover (over a photo or a solid tint)
        textBox = new LinearLayout(activity);
        ((LinearLayout) textBox).setOrientation(LinearLayout.VERTICAL);
        // v5.6.45: no child / padding clipping and a taller top gutter (the box is bottom-anchored
        // at wrap height, so the text itself does not move) — the soft ink drop shadow of the
        // title and meta line needs room above the first line and below the last one, otherwise
        // its blur gets cut off into a hard edge at the text box bounds.
        textBox.setPadding(dp(18), dp(16), dp(18), dp(13));
        ((LinearLayout) textBox).setClipChildren(false);
        ((LinearLayout) textBox).setClipToPadding(false);
        FrameLayout.LayoutParams textLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.gravity = Gravity.BOTTOM;
        coverBox.addView(textBox, textLp);

        titleView = new TextView(activity);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25f);
        titleView.setTextColor(Color.WHITE);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setIncludeFontPadding(false);
        titleView.setLineSpacing(dp(3), 1f);
        titleView.setShadowLayer(dp(6), 0, dp(1), 0x66000000);
        titleView.setTypeface(bundled("fonts/SourceHanSerifCN-Bold.otf", Typeface.DEFAULT_BOLD));
        ((LinearLayout) textBox).addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subtitleView = new TextView(activity);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subtitleView.setTextColor(0xccffffff);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setIncludeFontPadding(false);
        subtitleView.setShadowLayer(dp(5), 0, dp(1), 0x66000000);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(7);
        ((LinearLayout) textBox).addView(subtitleView, subLp);

        // v5.6.45: close disc sits on the cover, top-right — translucent ink disc + light ring
        // + white glyph so it stays legible on bright photos, light tints and dark covers.
        TextView closeBtn = new TextView(activity);
        closeBtn.setText("×");
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        closeBtn.setTextColor(RssColors.sheetCloseGlyph(activity));
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setIncludeFontPadding(false);
        closeBtn.setContentDescription("关闭");
        closeBtn.setShadowLayer(dp(3), 0, dp(1), 0x66000000);
        closeBtn.setBackgroundDrawable(closeDisc(activity));
        closeBtn.setClickable(true);
        closeBtn.setFocusable(true);
        closeBtn.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate().scaleX(CLOSE_PRESS_SCALE).scaleY(CLOSE_PRESS_SCALE)
                            .setDuration(70).setInterpolator(new DecelerateInterpolator()).start();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(150).setInterpolator(new OvershootInterpolator(1.5f)).start();
                }
                return false;
            }
        });
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(dp(38), dp(38));
        closeLp.gravity = Gravity.TOP | Gravity.END;
        closeLp.topMargin = dp(10);
        closeLp.rightMargin = dp(10);
        coverBox.addView(closeBtn, closeLp);

        // ---- 2. action row ----
        // v5.6.45: the pills carry their halo reserve inside their own bounds (14dp around a
        // 34dp capsule), so the row has no extra padding of its own; the small negative
        // gap margin offsets the two halo reserves to leave a ~12dp visual gap.
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), 0, dp(0), 0);
        row.setBackgroundColor(RssColors.sheetBarBg(activity));

        markBtn = pillButton("标为已读", true, fallbackTint);
        markBtn.setContentDescription("标为已读");
        if (preview) markBtn.setVisibility(View.GONE);
        markBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                markAllRead();
            }
        });
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        markLp.rightMargin = -dp(2 * PillButton.HALO_PAD_DP - 12);
        row.addView(markBtn, markLp);

        TextView refreshBtn = pillButton("刷新", false, fallbackTint);
        refreshBtn.setContentDescription("刷新");
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!refreshCurrent()) resetPullState(1);
            }
        });
        LinearLayout.LayoutParams refreshLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        refreshLp.rightMargin = dp(0);
        row.addView(refreshBtn, refreshLp);

        View spacer = new View(activity);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // hairline between the masthead and the list
        View hair = new View(activity);
        hair.setBackgroundColor(RssColors.sheetHairline(activity));
        card.addView(hair, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(dp(0.5f)))));

        // ---- 3. article list ----
        FrameLayout listWrap = new FrameLayout(activity);
        listWrap.setBackgroundColor(RssColors.sheetBg(activity));
        card.addView(listWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listHeightPx()));
        View timeline = LayoutInflater.from(activity).inflate(R.layout.fragment_timeline_list, listWrap, false);
        listWrap.addView(timeline, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        listView = (PullToRefreshListView) timeline.findViewById(android.R.id.list);
        stateView = (StateView) timeline.findViewById(R.id.state_view);
        // the stock fragment layout offsets the state panel for the home tab header; this
        // sheet has no tab header, so centre the empty / loading / error panel in the list area
        try {
            if (stateView != null && stateView.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
                RelativeLayout.LayoutParams slp = (RelativeLayout.LayoutParams) stateView.getLayoutParams();
                slp.topMargin = 0;
                stateView.setLayoutParams(slp);
            }
        } catch (Throwable ignored) {
        }
        adapter = new RssAdapter(activity);
        adapter.setHideFeedTitle(true);
        if (preview) adapter.setPreviewMode(true);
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
                if (preview) {
                    // v7.2ap: preview articles are not in the DB — open them directly and
                    // leave read state / feed scope untouched.
                    if (isLandscapeHost() && RssBus.openLandscapeFullscreen(it)) {
                        dismiss();
                        return;
                    }
                    RssArticleActivity.open(activity, it, null, null, false, 0L);
                    return;
                }
                RssStore.get(appCtx).setRead(it.id, true);
                it.read = true;
                adapter.notifyDataSetChanged();
                // v7.2s: in landscape the article opens straight into the fullscreen paged
                // reader in the right-hand pane (the sheet closes first).
                if (isLandscapeHost() && RssBus.openLandscapeFullscreen(it)) {
                    dismiss();
                    return;
                }
                // v5.6.44: open the article with the feed scope so prev / next stay in this feed.
                RssArticleActivity.open(activity, it, null, null, false, feedId);
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getRefreshableView().getHeaderViewsCount();
                if (idx < 0 || idx >= adapter.getCount()) return true;
                RssItem it = (RssItem) adapter.getItem(idx);
                if (it != null) RssDialogs.showArticleMenu(activity, it, new Runnable() {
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
                if (!refreshCurrent()) resetPullState(1);
            }

            @Override
            public void b() {
                onPullUpTriggered();
            }

            @Override
            public void c() {
                onPullUpTriggered();
            }
        });
        scrollListener = new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
                if (dismissed || totalItemCount == 0) return;
                if (firstVisibleItem + visibleItemCount >= totalItemCount - 1) {
                    loadMore();
                }
            }
        };
        listView.a(scrollListener);

        // HaloFrame wrapper: 24dp side gutter + room for the card's soft halo on all sides.
        View wrapped = RssDialog.wrapInMargin(activity, card, 24f);
        dialog = RssDialog.show(activity, wrapped, false, SHEET_DIM);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                finishDismiss();
            }
        });
    }

    private TextView pillButton(String text, boolean accent, int tint) {
        PillButton b = new PillButton(activity, accent, tint);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setIncludeFontPadding(false);
        b.setTypeface(bundled("fonts/SourceHanSansCN-Medium.otf", Typeface.DEFAULT_BOLD));
        b.setTextColor(accent ? RssColors.accentText(activity) : RssColors.dialogMessage(activity));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /**
     * v5.6.45: capsule button with the same soft ambient halo as the settings cards
     * (half-resolution software bitmap with setShadowLayer, drawn scaled) and a restrained
     * press animation: quick scale-down on touch, soft overshoot back on release.
     *
     * The halo reserve (HALO_PAD) is part of the view bounds so the shadow can fade out
     * inside the action row without being clipped; the visible capsule is 34dp tall.
     */
    private final class PillButton extends TextView {
        private static final float HALO_BLUR_DP = 12f;
        private static final float HALO_DY_DP = 2f;
        // v5.6.45: the reserve must cover blur + drop (12 + 2) so the halo fades to zero
        // inside the drawable bounds instead of being cut off at the view edge.
        private static final float HALO_PAD_DP = 14f;
        private static final float PRESS_SCALE = 0.94f;

        PillButton(Context ctx, boolean accent, int tint) {
            super(ctx);
            float pad = dp(HALO_PAD_DP);
            int hpad = dp(15) + Math.round(pad);
            int vpad = Math.round(pad);
            setPadding(hpad, vpad, hpad, vpad);
            // visible capsule stays 34dp tall; the halo reserve sits outside it
            int minH = Math.round(dp(34) + 2 * pad);
            setMinHeight(minH);
            setMinimumHeight(minH);
            setBackgroundDrawable(new PillDrawable(accent, tint));
            setClickable(true);
            setFocusable(true);
            setSoundEffectsEnabled(true);
            setOnTouchListener(new OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        animate().cancel();
                        animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                                .setDuration(70).setInterpolator(new DecelerateInterpolator()).start();
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        animate().cancel();
                        animate().scaleX(1f).scaleY(1f)
                                .setDuration(150).setInterpolator(new OvershootInterpolator(1.5f)).start();
                    }
                    return false;
                }
            });
        }

        /**
         * v5.6.45: background drawable that paints the capsule with the settings-card halo
         * (half-resolution software bitmap with setShadowLayer, drawn scaled) plus a hairline
         * and a pressed fill. Painting through a Drawable keeps the standard TextView draw
         * path, which is reliable on every API level and hardware path.
         */
        private final class PillDrawable extends android.graphics.drawable.Drawable {
            private final float radiusPx;
            private final float padPx;
            private final float blurPx;
            private final float dropPx;
            private final int haloColor;
            private final int hairline;
            private final int normalFill;
            private final int pressedFill;
            private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF pill = new RectF();
            private Bitmap haloCache;
            private int cacheW, cacheH;
            private boolean pressed;

            PillDrawable(boolean accent, int tint) {
                radiusPx = dp(17);
                padPx = dp(HALO_PAD_DP);
                blurPx = dp(HALO_BLUR_DP);
                dropPx = dp(HALO_DY_DP);
                // v5.6.45: lighter than the first cut (light 14% -> 9%, night 25% -> 17%)
                // so the halo is a quiet lift rather than a dark smudge on the bar
                haloColor = RssColors.isNight(activity) ? 0x2c000000 : 0x18000000;
                hairline = RssColors.sheetHairline(activity);
                normalFill = accent ? RssColors.sheetBg(activity) : RssColors.sheetPanelBg(activity);
                pressedFill = accent
                        ? withAlpha(RssColors.accent(activity), 0x30)
                        : RssColors.pressedBg(activity);
            }

            @Override
            public boolean isStateful() {
                return true;
            }

            @Override
            protected boolean onStateChange(int[] state) {
                boolean p = false;
                for (int st : state) {
                    if (st == android.R.attr.state_pressed || st == android.R.attr.state_focused) {
                        p = true;
                        break;
                    }
                }
                if (p != pressed) {
                    pressed = p;
                    invalidateSelf();
                    return true;
                }
                return false;
            }

        private Bitmap build(int w, int h) {
            // v5.6.45: full-resolution software bitmap. At 0.5x the faint halo quantised
            // into visible 2px bands; 1x keeps the low-alpha falloff smooth.
            float s = 1f;
                int bw = Math.max(1, (int) Math.ceil(w * s));
                int bh = Math.max(1, (int) Math.ceil(h * s));
                Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                c.scale(bw / (float) w, bh / (float) h);
                pill.set(padPx, padPx, w - padPx, h - padPx);
                // 1) soft halo
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(normalFill);
                p.setShadowLayer(blurPx, 0f, dropPx, haloColor);
                c.drawRoundRect(pill, radiusPx, radiusPx, p);
                // 2) opaque capsule body on top of the halo
                Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
                body.setColor(normalFill);
                c.drawRoundRect(pill, radiusPx, radiusPx, body);
                // 3) hairline
                Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
                line.setColor(hairline);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(Math.max(1f, dp(0.5f)));
                c.drawRoundRect(pill, radiusPx, radiusPx, line);
                return bmp;
            }

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                int w = b.width(), h = b.height();
                if (w <= 0 || h <= 0) return;
                if (haloCache == null || cacheW != w || cacheH != h) {
                    if (haloCache != null) haloCache.recycle();
                    haloCache = build(w, h);
                    cacheW = w;
                    cacheH = h;
                }
                c.drawBitmap(haloCache, null, new RectF(b.left, b.top, b.right, b.bottom), haloPaint);
                if (pressed) {
                    pill.set(b.left + padPx, b.top + padPx, b.right - padPx, b.bottom - padPx);
                    fillPaint.setColor(pressedFill);
                    c.drawRoundRect(pill, radiusPx, radiusPx, fillPaint);
                }
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }

            @Override
            public int getIntrinsicWidth() {
                return -1;
            }

            @Override
            public int getIntrinsicHeight() {
                return -1;
            }
        }
    }

    /** Picks a random fallback cover tint, avoiding an immediate repeat of the last one. */
    private static int sLastFallbackTint = -1;

    private static int pickFallbackTint() {
        int[] palette = RssColors.SHEET_FALLBACK_TINTS;
        int tint = palette[new java.util.Random().nextInt(palette.length)];
        if (tint == sLastFallbackTint) {
            tint = palette[(indexOf(palette, tint) + 1 + new java.util.Random().nextInt(palette.length - 1)) % palette.length];
        }
        sLastFallbackTint = tint;
        return tint;
    }

    private static int indexOf(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }

    /**
     * v5.6.45: close disc on the cover — translucent ink fill with a hairline light ring so
     * it reads on bright photos, light fallback tints and deep covers alike; pressed state
     * deepens the fill and brightens the ring.
     */
    private StateListDrawable closeDisc(Context ctx) {
        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.OVAL);
        normal.setColor(RssColors.sheetCloseFill(ctx));
        normal.setStroke(Math.max(1, Math.round(dp(0.75f))), RssColors.sheetCloseRing(ctx));
        GradientDrawable pressed = new GradientDrawable();
        pressed.setShape(GradientDrawable.OVAL);
        pressed.setColor(RssColors.sheetCloseFillPressed(ctx));
        pressed.setStroke(Math.max(1, Math.round(dp(0.75f))), RssColors.sheetCloseRingPressed(ctx));
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{android.R.attr.state_focused}, pressed);
        sd.addState(new int[]{}, normal);
        return sd;
    }

    /**
     * List height: about 56% of the screen, clamped so the card (cover 158dp + action row +
     * list + halo margins) never exceeds the space between the system bars.
     */
    private int listHeightPx() {
        android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int screenH = dm.heightPixels;
        int avail = screenH - statusBarH() - navBarH() - dp(44);
        int maxList = avail - dp(158) - dp(63) - dp(10);
        int h = (int) (screenH * 0.54f);
        int min = Math.min(dp(280), maxList);
        if (h > maxList) h = maxList;
        if (h < min) h = min;
        return Math.max(dp(160), h);
    }

    private int statusBarH() {
        try {
            int id = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
            return id > 0 ? activity.getResources().getDimensionPixelSize(id) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private int navBarH() {
        try {
            int id = activity.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            return id > 0 ? activity.getResources().getDimensionPixelSize(id) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ header

    private void bindHeader() {
        if (dismissed || titleView == null) return;
        String title = feedTitle == null ? "" : feedTitle;
        if (feed != null) {
            title = feed.title == null || feed.title.length() == 0 ? feed.url : feed.title;
            feedTitle = title;
        }
        titleView.setText(title);
        String cat = preview
                ? RssStore.displayCategory(previewCategory == null ? "" : previewCategory)
                : RssStore.displayCategory(feed == null ? "" : feed.category);
        String sub;
        if (preview) {
            if (feedError) sub = cat + " · 预览加载失败";
            else sub = cat + " · 预览 · " + totalCount + " 篇文章";
        } else if (feedError) {
            sub = cat + " · " + totalCount + " 篇文章 · 上次刷新失败";
        } else if (unreadCount > 0) {
            sub = cat + " · " + totalCount + " 篇文章 · " + unreadCount + " 篇未读";
        } else {
            sub = cat + " · 共 " + totalCount + " 篇文章";
        }
        subtitleView.setText(sub);
        String coverUrl = null;
        if (adapter != null) {
            List<RssItem> items = adapter.getItems();
            for (int i = 0; i < items.size(); i++) {
                RssItem it = items.get(i);
                if (it != null && !TextUtils.isEmpty(it.image)) {
                    coverUrl = it.image;
                    break;
                }
            }
        }
        if (!TextUtils.isEmpty(coverUrl)) {
            cover.setVisibility(View.VISIBLE);
            coverTint.setVisibility(View.GONE);
            scrim.setVisibility(View.VISIBLE);
            textBox.setVisibility(View.VISIBLE);
            styleMasthead();
            cardBg.setTopColor(RssColors.sheetBg(activity));
            int w = activity.getResources().getDisplayMetrics().widthPixels;
            ImgLoader.get().load(cover, coverUrl, w, dp(158));
        } else {
            // v5.6.45: a photo-less cover is a plain solid traditional colour with the feed's
            // own masthead (title + meta line) over it — only the centred initial glyph is gone,
            // and no bottom scrim: the flat colour needs no black fade. The masthead keeps the
            // photo treatment — white serif title + quiet white meta line with a soft ink drop
            // shadow, which carries the contrast on the pale tints as well.
            cover.setVisibility(View.GONE);
            coverTint.setVisibility(View.VISIBLE);
            scrim.setVisibility(View.GONE);
            textBox.setVisibility(View.VISIBLE);
            styleMasthead();
            cardBg.setTopColor(fallbackTint);
        }
    }

    /**
     * v5.6.45: the sheet card backdrop — a rounded card in two bands: the top {@code topH}
     * pixels carry the cover colour (the photo-less tint, or sheet white while a photo is
     * shown) and the rest is the sheet surface. Each band's rounded corners are drawn
     * directly, so the top corners anti-alias the solid cover against the dim window and
     * never pick up a pale white rim; children clipped by the card outline blend into the
     * matching band colour underneath.
     */
    private static final class SheetBackdrop extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path upper = new Path();
        private final Path lower = new Path();
        private final RectF rect = new RectF();
        private final float radius;
        private final float topH;
        private int topColor;
        private final int bottomColor;

        SheetBackdrop(float radius, float topH, int topColor, int bottomColor) {
            paint.setStyle(Paint.Style.FILL);
            this.radius = radius;
            this.topH = topH;
            this.topColor = topColor;
            this.bottomColor = bottomColor;
        }

        void setTopColor(int color) {
            if (topColor == color) return;
            topColor = color;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            float cut = Math.max(b.top, Math.min(b.top + topH, b.bottom));
            paint.setXfermode(null);
            if (cut < b.bottom) {
                // lower band: square top, rounded bottom corners; drawn first so the upper
                // band overlaps its straight top edge by a pixel and leaves no seam
                lower.reset();
                rect.set(b.left, cut - 1f, b.right, b.bottom);
                lower.addRoundRect(rect,
                        new float[]{0f, 0f, 0f, 0f, radius, radius, radius, radius},
                        Path.Direction.CW);
                paint.setColor(bottomColor);
                canvas.drawPath(lower, paint);
            }
            upper.reset();
            if (cut >= b.bottom) {
                rect.set(b.left, b.top, b.right, b.bottom);
                upper.addRoundRect(rect, radius, radius, Path.Direction.CW);
            } else {
                rect.set(b.left, b.top, b.right, cut + 1f);
                upper.addRoundRect(rect,
                        new float[]{radius, radius, radius, radius, 0f, 0f, 0f, 0f},
                        Path.Direction.CW);
            }
            paint.setColor(topColor);
            canvas.drawPath(upper, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
            paint.setColorFilter(cf);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** v5.6.45: masthead style — white serif title + quiet white meta line with a soft ink
     *  drop shadow, identical over a cover photo and over a photo-less solid tint. */
    private void styleMasthead() {
        titleView.setTextColor(Color.WHITE);
        titleView.setShadowLayer(dp(6), 0, dp(1), 0x66000000);
        subtitleView.setTextColor(0xccffffff);
        subtitleView.setShadowLayer(dp(5), 0, dp(1), 0x66000000);
    }

    // ------------------------------------------------------------------ bus

    @Override
    public void onFeedsChanged() {
        if (preview) return;
        loadHeaderOnly();
        loadData(false);
    }

    @Override
    public void onArticlesChanged() {
        if (preview) return;
        loadHeaderOnly();
        loadData(false);
    }

    @Override
    public void onSearchRequested(String keyword) {
    }

    @Override
    public void onRefreshRequested() {
        if (!refreshCurrent()) resetPullState(1);
    }

    private void loadHeaderOnly() {
        if (preview) {
            bindHeader();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final RssStore store = RssStore.get(appCtx);
                final RssFeed f = store.getFeed(feedId);
                final int total = store.countArticles(feedId);
                final int unread = store.unreadCount(feedId);
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed) return;
                        if (f == null) {
                            dismiss();
                            return;
                        }
                        feed = f;
                        totalCount = total;
                        unreadCount = unread;
                        feedError = f.lastError != null && f.lastError.length() > 0;
                        bindHeader();
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------------------------ list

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

    // ------------------------------------------------------------------ preview (v7.2ap)

    /** Fetches the recommended feed in memory and fills the list without touching the DB. */
    private void loadPreview(final boolean showLoading) {
        final int gen = ++loadGen;
        pullResetSeq++;
        loading = true;
        loadingMore = false;
        hasMore = false;
        if (showLoading && stateView != null) stateView.b();
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssService.PreviewResult pr = null;
                String err = null;
                try {
                    pr = RssService.previewFeed(previewInput);
                } catch (Throwable t) {
                    err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                }
                final RssService.PreviewResult fPr = pr;
                final String fErr = err;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed || gen != loadGen) return;
                        loading = false;
                        applyPreview(fPr, fErr);
                    }
                });
            }
        }).start();
    }

    private boolean refreshPreview() {
        refreshing = true;
        pullResetSeq++;
        resetListAnchor();
        armRefreshWatchdog();
        final int gen = ++loadGen;
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssService.PreviewResult pr = null;
                String err = null;
                try {
                    pr = RssService.previewFeed(previewInput);
                } catch (Throwable t) {
                    err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                }
                final RssService.PreviewResult fPr = pr;
                final String fErr = err;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed || gen != loadGen) return;
                        finishRefresh();
                        resetPullState(1);
                        applyPreview(fPr, fErr);
                        if (fPr == null) {
                            toast("刷新失败，请检查网络连接");
                        } else if (fPr.items == null || fPr.items.isEmpty()) {
                            toast("该订阅源暂无文章");
                        } else {
                            toast("已刷新");
                        }
                    }
                });
            }
        }).start();
        return true;
    }

    private void applyPreview(RssService.PreviewResult pr, String err) {
        if (adapter == null) return;
        if (pr == null) {
            feedError = true;
            totalCount = 0;
            unreadCount = 0;
            hasMore = false;
            adapter.setItems(new ArrayList<RssItem>());
            showPreviewError(err);
            updateFooterState();
            bindHeader();
            return;
        }
        feedError = false;
        List<RssItem> items = new ArrayList<RssItem>();
        if (pr.items != null) {
            for (int i = 0; i < pr.items.size(); i++) {
                RssItem src = pr.items.get(i);
                if (src == null) continue;
                // never persisted: zero ids keep read-state and neighbour lookups away from the DB
                src.id = 0L;
                src.feedId = 0L;
                src.read = false;
                if (TextUtils.isEmpty(src.feedTitle)) src.feedTitle = feedTitle;
                items.add(src);
            }
        }
        totalCount = items.size();
        unreadCount = 0;
        hasMore = false;
        adapter.setItems(items);
        if (items.isEmpty()) {
            showEmptyState(false);
        } else if (stateView != null) {
            stateView.a();
        }
        updateFooterState();
        bindHeader();
    }

    private void showPreviewError(String err) {
        if (stateView == null) return;
        final View.OnClickListener retry = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!refreshCurrent()) resetPullState(1);
            }
        };
        String detail = err == null || err.length() == 0 ? "请检查网络后重试" : err;
        stateView.a(false, "预览加载失败", detail, getString(R.string.refresh), retry);
        styleStateActionButton();
    }

    private void loadData(boolean first) {
        if (preview) {
            boolean showLoading = adapter == null || adapter.getItems().isEmpty();
            loadPreview(showLoading);
            return;
        }
        final int gen = ++loadGen;
        pullResetSeq++;
        loading = true;
        loadingMore = false;
        final boolean showLoading = adapter == null || adapter.getItems().isEmpty();
        final boolean restore = !first && keepFirstPos >= 0 && keepCount > 0;
        final int limit = restore ? Math.max(PAGE_SIZE, keepCount) : PAGE_SIZE;
        final int restorePos = restore ? keepFirstPos : -1;
        final int restoreTop = restore ? keepFirstTop : 0;
        if (showLoading && stateView != null) stateView.b();
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<RssItem> items = null;
                RssFeed f = null;
                int total = 0, unread = 0;
                try {
                    RssStore store = RssStore.get(appCtx);
                    items = store.getArticles(feedId, null, null, limit, 0, false);
                    f = store.getFeed(feedId);
                    total = store.countArticles(feedId);
                    unread = store.unreadCount(feedId);
                } catch (Throwable ignored) {
                }
                final List<RssItem> loaded = items == null ? new ArrayList<RssItem>() : items;
                final RssFeed fFinal = f;
                final int tFinal = total, uFinal = unread;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed || gen != loadGen) return;
                        loading = false;
                        if (fFinal == null) {
                            dismiss();
                            return;
                        }
                        feed = fFinal;
                        totalCount = tFinal;
                        unreadCount = uFinal;
                        feedError = fFinal.lastError != null && fFinal.lastError.length() > 0;
                        adapter.setItems(loaded);
                        hasMore = loaded.size() >= limit;
                        if (restorePos >= 0) {
                            applyListAnchor(restorePos, restoreTop);
                            handler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!dismissed) applyListAnchor(restorePos, restoreTop);
                                }
                            });
                        }
                        resetListAnchor();
                        if (loaded.isEmpty()) {
                            showEmptyState(feedError);
                        } else if (stateView != null) {
                            stateView.a();
                        }
                        updateFooterState();
                        bindHeader();
                    }
                });
            }
        }).start();
    }

    private void showEmptyState(boolean feedError) {
        if (stateView == null) return;
        final View.OnClickListener retry = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!refreshCurrent()) resetPullState(1);
            }
        };
        stateView.a(false,
                feedError ? getString(R.string.empty_alert) : "该订阅源还没有文章",
                feedError ? getString(R.string.retry_connection) : "下拉刷新或点击刷新按钮获取最新内容。",
                getString(R.string.refresh), retry);
        styleStateActionButton();
    }

    private void styleStateActionButton() {
        if (stateView == null) return;
        View st1 = stateView.findViewById(R.id.can_not_get_data);
        if (st1 instanceof TextView) ((TextView) st1).setTextColor(RssColors.statePrimary(activity));
        View st2 = stateView.findViewById(R.id.please_connect_net);
        if (st2 instanceof TextView) ((TextView) st2).setTextColor(RssColors.stateSecondary(activity));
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
        float d = activity.getResources().getDisplayMetrics().density;
        int radius = (int) (8 * d + 0.5f);
        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setCornerRadius(radius);
        normal.setColor(RssColors.accent(activity));
        GradientDrawable pressed = new GradientDrawable();
        pressed.setShape(GradientDrawable.RECTANGLE);
        pressed.setCornerRadius(radius);
        pressed.setColor(RssColors.accentPressed(activity));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, pressed);
        bg.addState(new int[]{android.R.attr.state_focused}, pressed);
        bg.addState(new int[]{}, normal);
        btn.setBackgroundDrawable(bg);
        btn.setTextColor(RssColors.onAccent(activity));
        btn.setTextSize(15f);
        btn.getPaint().setFakeBoldText(false);
        btn.setGravity(Gravity.CENTER);
        int ph = (int) (20 * d + 0.5f);
        int pv = (int) (10 * d + 0.5f);
        btn.setPadding(ph, pv, ph, pv);
        int minH = (int) (40 * d + 0.5f);
        btn.setMinHeight(minH);
        btn.setMinimumHeight(minH);
        btn.setShadowLayer(0f, 0f, 0f, 0);
        btn.setAllCaps(false);
    }

    private void onPullUpTriggered() {
        if (loading || refreshing || loadingMore || !hasMore
                || adapter == null || adapter.getCount() == 0) {
            resetPullState(0);
            return;
        }
        loadMore();
    }

    private void loadMore() {
        if (preview) {
            resetPullState(0);
            return;
        }
        if (loading || loadingMore || refreshing || !hasMore) return;
        if (adapter == null || adapter.getCount() == 0) return;
        final int gen = loadGen;
        pullResetSeq++;
        loadingMore = true;
        final int offset = adapter.getCount();
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<RssItem> page = null;
                try {
                    page = RssStore.get(appCtx).getArticles(feedId, null, null, PAGE_SIZE, offset, false);
                } catch (Throwable ignored) {
                }
                final List<RssItem> loaded = page;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed || gen != loadGen) return;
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
                if (dismissed || listView == null) return;
                if (seq != pullResetSeq) return;
                try {
                    if (listView.getCurrentStatus() == 2) listView.a(type);
                } catch (Throwable ignored) {
                }
            }
        }, 900L);
    }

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

    private boolean refreshCurrent() {
        if (dismissed || refreshing) return false;
        if (preview) return refreshPreview();
        refreshing = true;
        pullResetSeq++;
        resetListAnchor();
        armRefreshWatchdog();
        new Thread(new Runnable() {
            @Override
            public void run() {
                int newCount = 0, ok = 0, failed = 0;
                try {
                    RssService.RefreshResult res = RssService.refreshAll(appCtx, feedId);
                    newCount = res.newCount;
                    ok = res.okFeeds;
                    failed = res.failedFeeds;
                } catch (Throwable t) {
                    failed = 1;
                }
                final int fNew = newCount, fOk = ok, fFailed = failed;
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed) return;
                        finishRefresh();
                        resetPullState(1);
                        if (fFailed > 0 && fOk == 0) {
                            toast("刷新失败，请检查网络连接");
                        } else if (fNew > 0) {
                            toast("更新了 " + fNew + " 篇文章");
                        } else if (fOk > 0) {
                            toast("已是最新");
                        }
                        loadHeaderOnly();
                        loadData(false);
                    }
                });
            }
        }).start();
        return true;
    }

    // ------------------------------------------------------------------ mark read

    private void markAllRead() {
        if (preview) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int n = RssStore.get(appCtx).unreadCount(feedId);
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed) return;
                        if (n <= 0) {
                            toast("没有未读文章");
                            return;
                        }
                        RssDialog.showConfirm(activity, "标为已读",
                                "将该订阅源的 " + n + " 篇未读文章标为已读？",
                                "标为已读", getString(R.string.cancel), false, new RssDialog.OnConfirm() {
                                    @Override
                                    public void onConfirm() {
                                        doMarkAllRead(n);
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    private void doMarkAllRead(final int count) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssStore.get(appCtx).setAllRead(feedId);
                runOnUi(new Runnable() {
                    @Override
                    public void run() {
                        if (dismissed) return;
                        toast("已将 " + count + " 篇文章标为已读");
                        captureListState();
                        loadHeaderOnly();
                        loadData(false);
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------------------------ lifecycle

    /** v7.2s: true when the host window is laid out wider than tall (landscape shell). */
    private boolean isLandscapeHost() {
        try {
            View decor = activity.getWindow().getDecorView();
            if (decor != null && decor.getWidth() > 0 && decor.getHeight() > 0) {
                return decor.getWidth() > decor.getHeight();
            }
        } catch (Throwable ignored) {
        }
        return RssLandscape.isLandscape(activity);
    }

    public void dismiss() {
        if (dismissed) return;
        try {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
        } catch (Throwable ignored) {
        }
        finishDismiss();
    }

    private void finishDismiss() {
        if (dismissed) return;
        dismissed = true;
        RssFeedDialog cur = sActive == null ? null : sActive.get();
        if (cur == this) sActive = null;
        RssBus.removeListener(this);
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
        if (onDismiss != null) {
            try {
                onDismiss.run();
            } catch (Throwable ignored) {
            }
        }
        // the sheet overlays the host page without pausing it, so nudge the host to re-read
        // its unread counts after the sheet closes (e.g. after "标为已读" or opening an article)
        try {
            RssBus.notifyFeedsChanged();
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ helpers

    private void runOnUi(final Runnable r) {
        if (dismissed) return;
        try {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (!dismissed && !activity.isFinishing()) r.run();
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void toast(String msg) {
        try {
            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    private String getString(int resId) {
        try {
            return activity.getString(resId);
        } catch (Throwable t) {
            return "";
        }
    }

    private int dp(float v) {
        return (int) (activity.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00ffffff) | (alpha << 24);
    }

    /** Loads a bundled Source Han typeface from the app assets; falls back to {@code fallback}. */
    private Typeface bundled(String asset, Typeface fallback) {
        synchronized (TYPEFACES) {
            if (TYPEFACES.containsKey(asset)) {
                Typeface cached = TYPEFACES.get(asset);
                return cached == null ? fallback : cached;
            }
        }
        Typeface tf = null;
        try {
            tf = Typeface.createFromAsset(appCtx.getAssets(), asset);
        } catch (Throwable ignored) {
        }
        synchronized (TYPEFACES) {
            TYPEFACES.put(asset, tf);
        }
        return tf == null ? fallback : tf;
    }
}
