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
}
