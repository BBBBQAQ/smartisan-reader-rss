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

    public static void notifyFeedsChanged() {
        Listener l = sListener;
        if (l != null) l.onFeedsChanged();
    }

    public static void notifyArticlesChanged() {
        Listener l = sListener;
        if (l != null) l.onArticlesChanged();
    }

    public static void notifySearchRequested(String keyword) {
        Listener l = sListener;
        if (l != null) l.onSearchRequested(keyword);
    }

    public static void notifyRefreshRequested() {
        Listener l = sListener;
        if (l != null) l.onRefreshRequested();
    }
}
