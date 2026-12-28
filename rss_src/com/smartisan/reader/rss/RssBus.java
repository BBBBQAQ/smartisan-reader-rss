package com.smartisan.reader.rss;

/** Lightweight in-process event bus between the RSS UI pieces. */
public class RssBus {

    public interface Listener {
        void onFeedsChanged();

        void onArticlesChanged();

        void onSearchRequested(String keyword);

        void onRefreshRequested();
    }

    private static Listener sListener;
    /** v5.6.45: additional listeners (e.g. the feed home sheet) kept alongside the main one. */
    private static final java.util.List<Listener> sExtra = new java.util.concurrent.CopyOnWriteArrayList<Listener>();
    /** v5.5.5: keyword currently applied to the home list, used to prefill the search dialog. */
    private static String sSearchKeyword = "";

    public static void setSearchKeyword(String keyword) {
        sSearchKeyword = keyword == null ? "" : keyword.trim();
    }

    /** Returns the active article search keyword, or null when the list is not filtered. */
    public static String searchKeyword() {
        return sSearchKeyword == null || sSearchKeyword.length() == 0 ? null : sSearchKeyword;
    }

    public static void setListener(Listener l) {
        sListener = l;
    }

    public static void clear(Listener l) {
        if (sListener == l) sListener = null;
    }

    /** v5.6.45: registers an additional listener without replacing the main page listener. */
    public static void addListener(Listener l) {
        if (l != null && !sExtra.contains(l)) sExtra.add(l);
    }

    /** v5.6.45: removes an additional listener registered through {@link #addListener(Listener)}. */
    public static void removeListener(Listener l) {
        if (l != null) sExtra.remove(l);
    }

    public static void notifyFeedsChanged() {
        Listener l = sListener;
        if (l != null) l.onFeedsChanged();
        for (Listener e : sExtra) {
            if (e != null) e.onFeedsChanged();
        }
    }

    public static void notifyArticlesChanged() {
        Listener l = sListener;
        if (l != null) l.onArticlesChanged();
        for (Listener e : sExtra) {
            if (e != null) e.onArticlesChanged();
        }
    }

    public static void notifySearchRequested(String keyword) {
        Listener l = sListener;
        if (l != null) l.onSearchRequested(keyword);
        for (Listener e : sExtra) {
            if (e != null) e.onSearchRequested(keyword);
        }
    }

    public static void notifyRefreshRequested() {
        Listener l = sListener;
        if (l != null) l.onRefreshRequested();
        for (Listener e : sExtra) {
            if (e != null) e.onRefreshRequested();
        }
    }

    /**
     * v7.2s: landscape shell entry used by the feed home sheet — opens an article in the
     * right-hand pane and enters fullscreen paged reading straight away.
     */
    public interface LandArticleSink {
        boolean openLandscapeFullscreen(RssItem it);
    }

    private static LandArticleSink sLandSink;

    public static void setLandArticleSink(LandArticleSink sink) {
        sLandSink = sink;
    }

    /** Returns true when the landscape shell handled the article (otherwise callers open the portrait page). */
    public static boolean openLandscapeFullscreen(RssItem it) {
        LandArticleSink sink = sLandSink;
        if (sink == null || it == null) return false;
        try {
            return sink.openLandscapeFullscreen(it);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * v7.2ac: article handed over from the portrait article page when the device rotates to
     * landscape — the landscape shell opens it straight into the fullscreen paged reader.
     */
    public static final class PendingArticle {
        public final RssItem item;
        public final String category;
        public final String keyword;
        public final int readFilter;
        public final long feedId;
        /** v7.2at: reading progress 0..1 carried from the portrait page (-1 when unknown). */
        public final float progress;

        PendingArticle(RssItem item, String category, String keyword, int readFilter, long feedId,
                       float progress) {
            this.item = item;
            this.category = category;
            this.keyword = keyword;
            this.readFilter = readFilter;
            this.feedId = feedId;
            this.progress = progress;
        }
    }

    private static PendingArticle sPendingArticle;

    public static void requestLandscapeArticle(RssItem it, String category, String keyword,
                                                int readFilter, long feedId) {
        requestLandscapeArticle(it, category, keyword, readFilter, feedId, -1f);
    }

    /** v7.2at: hands the article over together with its current reading progress (0..1). */
    public static void requestLandscapeArticle(RssItem it, String category, String keyword,
                                                int readFilter, long feedId, float progress) {
        if (it == null) return;
        float p = progress;
        if (p > 1f) p = 1f;
        if (p < 0f) p = -1f;
        sPendingArticle = new PendingArticle(it, category, keyword, readFilter, feedId, p);
    }

    public static PendingArticle peekPendingLandscapeArticle() {
        return sPendingArticle;
    }

    public static PendingArticle takePendingLandscapeArticle() {
        PendingArticle p = sPendingArticle;
        sPendingArticle = null;
        return p;
    }

    public static void clearPendingLandscapeArticle() {
        sPendingArticle = null;
    }
}
