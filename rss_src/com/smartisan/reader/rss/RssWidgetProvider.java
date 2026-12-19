package com.smartisan.reader.rss;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * v5.6.16: home screen widget in the quiet Smartisan reading style — a hairline-bordered
 * card (white by day, warm charcoal at night) that always surfaces the next unread article:
 *
 *   ● 锤子阅读 · RSS                       12 篇未读
 *   ──────────────────────────────────────────────
 *   不做美少女改做历史名将？和制作组聊聊…
 *   机核 · 2 小时前
 *
 * Tapping the headline (or its meta line) opens that article directly; tapping anywhere
 * else opens the reading list. When everything is read the latest article is shown in a
 * muted tone with "已读完"; with no subscriptions yet the card shows the slogan instead.
 *
 * The provider lives in classes3.dex and is declared in overlay/AndroidManifest.xml; its
 * layout and drawables are new resources referenced by name at runtime (getIdentifier),
 * so no compile-time R symbols are needed. Updates are coalesced onto one background thread
 * and triggered from the store mutations / refresh completion, plus the system's 30-minute
 * widget refresh period.
 */
public class RssWidgetProvider extends AppWidgetProvider {

    private static final String MAIN_CLASS = "com.smartisan.reader.activities.MainActivity_";
    private static final String ARTICLE_CLASS = "com.smartisan.reader.rss.RssArticleActivity";
    private static final String EXTRA_ARTICLE_ID = "rss_article_id";
    private static final String URI_BASE = "smartisanreader://widget/";
    private static final int REQ_OPEN_APP = 0x5701;
    private static final int REQ_OPEN_ARTICLE = 0x5702;

    /** Empty-state copy shown before the first subscription exists. */
    public static final String EMPTY_TITLE = "优雅阅读永不过时";
    public static final String EMPTY_META = "还没有文章，点击从这里开始";

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "rss-widget");
            t.setDaemon(true);
            return t;
        }
    });

    /** Pure display model for one widget render; kept free of Android calls for JVM tests. */
    public static final class Scene {
        public final int unread;
        public final boolean hasArticle;
        public final boolean featuredUnread;
        public final long articleId;
        public final String count;
        public final String title;
        public final String meta;
        /** Second unread headline (compact row under the hairline); empty when only one is unread. */
        public final String secondTitle;
        public final String secondFeed;
        public final long secondId;

        Scene(int unread, boolean hasArticle, boolean featuredUnread, long articleId,
              String count, String title, String meta,
              String secondTitle, String secondFeed, long secondId) {
            this.unread = unread;
            this.hasArticle = hasArticle;
            this.featuredUnread = featuredUnread;
            this.articleId = articleId;
            this.count = count;
            this.title = title;
            this.meta = meta;
            this.secondTitle = secondTitle;
            this.secondFeed = secondFeed;
            this.secondId = secondId;
        }

        public boolean hasSecond() {
            return secondTitle != null && secondTitle.length() > 0 && secondId > 0;
        }
    }

    /**
     * Builds the display model: the next unread article when there is one, otherwise the
     * latest article in a read (muted) tone, otherwise the slogan empty state.
     */
    public static Scene scene(RssItem item, RssItem second, int unread, long now) {
        int u = unread < 0 ? 0 : unread;
        if (item == null) {
            return new Scene(0, false, false, 0L, "", EMPTY_TITLE, EMPTY_META, "", "", 0L);
        }
        boolean unreadItem = !item.read && u > 0;
        String count = u > 0 ? (u + " 篇未读") : "已读完";
        String title = item.title == null ? "" : item.title.trim();
        if (title.length() == 0) title = "无标题";
        String feed = item.feedTitle == null ? "" : item.feedTitle.trim();
        if (feed.length() == 0) feed = "RSS";
        String when = RssAdapter.formatTime(item.pubTime, now);
        String meta = when.length() == 0 ? feed : feed + " · " + when;
        String secondTitle = "";
        String secondFeed = "";
        long secondId = 0L;
        if (second != null && second.id > 0 && unreadItem) {
            secondTitle = second.title == null ? "" : second.title.trim();
            if (secondTitle.length() == 0) secondTitle = "无标题";
            secondFeed = second.feedTitle == null ? "" : second.feedTitle.trim();
            if (secondFeed.length() == 0) secondFeed = "RSS";
            secondId = second.id;
        }
        return new Scene(u, true, unreadItem, item.id, count, title, meta,
                secondTitle, secondFeed, secondId);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        // Draw immediately so the first placement never waits on the worker queue.
        updateAll(context);
    }

    @Override
    public void onEnabled(Context context) {
        requestUpdate(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        requestUpdate(context);
    }

    /** Coalesces update requests onto one background thread; safe from UI / DB / refresh threads. */
    public static void requestUpdate(Context ctx) {
        if (ctx == null) return;
        final Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            WORKER.execute(new Runnable() {
                @Override
                public void run() {
                    updateAll(app);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /** Renders and pushes the current scene to every placed instance of the widget. */
    public static void updateAll(Context ctx) {
        if (ctx == null) return;
        try {
            Context app = ctx.getApplicationContext();
            if (app == null) app = ctx;
            AppWidgetManager mgr = AppWidgetManager.getInstance(app);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(app, RssWidgetProvider.class));
            if (ids == null || ids.length == 0) return;

            RssStore store = RssStore.get(app);
            int unread = 0;
            try {
                unread = store.unreadCount(0);
            } catch (Throwable ignored) {
            }
            RssItem item = null;
            RssItem second = null;
            if (unread > 0) {
                try {
                    List<RssItem> l = store.getArticles(0, null, null, 2, 0, true);
                    if (l != null && !l.isEmpty()) item = l.get(0);
                    if (l != null && l.size() > 1) second = l.get(1);
                } catch (Throwable ignored) {
                }
            }
            if (item == null) {
                try {
                    List<RssItem> l = store.getArticles(0, null, null, 1, 0);
                    if (l != null && !l.isEmpty()) item = l.get(0);
                } catch (Throwable ignored) {
                }
            }

            boolean night = RssColors.isNight(app);
            Scene s = scene(item, second, unread, System.currentTimeMillis());
            for (int id : ids) {
                try {
                    Bundle opts = mgr.getAppWidgetOptions(id);
                    int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
                    int maxH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
                    boolean roomy = minH == 0 || Math.max(minH, maxH) >= SECOND_ROW_MIN_HEIGHT_DP;
                    RemoteViews rv = build(app, s, night, roomy);
                    if (rv != null) mgr.updateAppWidget(id, rv);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Height (dp) from which the compact second headline row is shown; shorter widgets stay single. */
    static final int SECOND_ROW_MIN_HEIGHT_DP = 165;

    /** Builds the RemoteViews for one scene; returns null when the widget resources are missing. */
    static RemoteViews build(Context ctx, Scene s, boolean night, boolean roomy) {
        int layout = res(ctx, "layout", "rss_widget");
        if (layout == 0) return null;
        int idRoot = res(ctx, "id", "rss_widget_root");
        int idMark = res(ctx, "id", "rss_widget_mark");
        int idBrand = res(ctx, "id", "rss_widget_brand");
        int idCount = res(ctx, "id", "rss_widget_count");
        int idDivider = res(ctx, "id", "rss_widget_divider");
        int idTitle = res(ctx, "id", "rss_widget_title");
        int idMeta = res(ctx, "id", "rss_widget_meta");
        int idSecondary = res(ctx, "id", "rss_widget_secondary");
        int idDivider2 = res(ctx, "id", "rss_widget_divider2");
        int idTitle2 = res(ctx, "id", "rss_widget_title2");
        int idFeed2 = res(ctx, "id", "rss_widget_feed2");

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layout);

        int bg = res(ctx, "drawable", night ? "rss_widget_bg_dark" : "rss_widget_bg_light");
        if (bg != 0 && idRoot != 0) rv.setInt(idRoot, "setBackgroundResource", bg);
        int line = res(ctx, "drawable", night ? "rss_widget_divider_dark" : "rss_widget_divider_light");
        if (line != 0 && idDivider != 0) rv.setInt(idDivider, "setBackgroundResource", line);
        if (line != 0 && idDivider2 != 0) rv.setInt(idDivider2, "setBackgroundResource", line);
        int dot = res(ctx, "drawable", night ? "rss_widget_accent_dark" : "rss_widget_accent_light");
        if (dot != 0 && idMark != 0) rv.setInt(idMark, "setBackgroundResource", dot);

        int accent = RssColors.accentText(ctx);
        int meta = RssColors.meta(ctx);
        int titleColor = (s.featuredUnread || !s.hasArticle) ? RssColors.title(ctx) : RssColors.titleRead(ctx);

        if (idBrand != 0) rv.setTextColor(idBrand, meta);
        if (idCount != 0) {
            rv.setTextViewText(idCount, s.count);
            rv.setTextColor(idCount, s.unread > 0 ? accent : meta);
        }
        if (idTitle != 0) {
            rv.setTextViewText(idTitle, s.title);
            rv.setTextColor(idTitle, titleColor);
        }
        if (idMeta != 0) {
            rv.setTextViewText(idMeta, s.meta);
            rv.setTextColor(idMeta, meta);
        }
        boolean showSecond = roomy && s.hasSecond();
        if (idSecondary != 0) {
            rv.setViewVisibility(idSecondary, showSecond ? View.VISIBLE : View.GONE);
        }
        if (showSecond) {
            int secondaryColor = RssColors.titleRead(ctx);
            if (idTitle2 != 0) {
                rv.setTextViewText(idTitle2, s.secondTitle);
                rv.setTextColor(idTitle2, secondaryColor);
            }
            if (idFeed2 != 0) {
                rv.setTextViewText(idFeed2, s.secondFeed);
                rv.setTextColor(idFeed2, meta);
            }
        }

        PendingIntent openApp = appIntent(ctx);
        if (openApp != null && idRoot != 0) rv.setOnClickPendingIntent(idRoot, openApp);
        if (s.hasArticle && s.articleId > 0) {
            PendingIntent openArticle = articleIntent(ctx, s.articleId);
            if (openArticle != null) {
                if (idTitle != 0) rv.setOnClickPendingIntent(idTitle, openArticle);
                if (idMeta != 0) rv.setOnClickPendingIntent(idMeta, openArticle);
            }
        }
        if (showSecond) {
            PendingIntent openSecond = articleIntent(ctx, s.secondId);
            if (openSecond != null) {
                if (idTitle2 != 0) rv.setOnClickPendingIntent(idTitle2, openSecond);
                if (idFeed2 != 0) rv.setOnClickPendingIntent(idFeed2, openSecond);
            }
        }
        return rv;
    }

    private static int res(Context ctx, String type, String name) {
        try {
            return ctx.getResources().getIdentifier(name, type, ctx.getPackageName());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int piFlags() {
        return PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    private static PendingIntent appIntent(Context ctx) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setClassName(ctx.getPackageName(), MAIN_CLASS);
            i.setData(Uri.parse(URI_BASE + "open"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            return PendingIntent.getActivity(ctx, REQ_OPEN_APP, i, piFlags());
        } catch (Throwable t) {
            return null;
        }
    }

    private static PendingIntent articleIntent(Context ctx, long articleId) {
        try {
            Intent i = new Intent();
            i.setClassName(ctx.getPackageName(), ARTICLE_CLASS);
            i.putExtra(EXTRA_ARTICLE_ID, articleId);
            i.setData(Uri.parse(URI_BASE + "article/" + articleId));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            return PendingIntent.getActivity(ctx, REQ_OPEN_ARTICLE, i, piFlags());
        } catch (Throwable t) {
            return null;
        }
    }
}
