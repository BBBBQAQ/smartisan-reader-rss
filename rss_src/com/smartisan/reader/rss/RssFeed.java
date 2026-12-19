package com.smartisan.reader.rss;

public class RssFeed {
    public long id;
    public String url;
    public String title;
    public String siteUrl;
    public long lastUpdate;
    public String lastError;
    /** v4.4: user-defined category; empty means the default "未分类" group. */
    public String category;
    /** v4.4: true when the user renamed the feed, so refreshes must not overwrite the title. */
    public boolean titleCustom;
    /** v5.1: per-feed rule-based layout plan JSON (empty = default layout, no plan). */
    public String layoutPlan;
    /** v5.5.6: HTTP validators from the last successful fetch (conditional GET / 304). */
    public String etag;
    public String lastModified;

    /** v5.5.6: true when a stored validator lets the next refresh use a conditional GET. */
    public boolean hasValidators() {
        return (etag != null && etag.length() > 0) || (lastModified != null && lastModified.length() > 0);
    }

    /** True when a layout plan is stored for this feed. */
    public boolean hasLayoutPlan() {
        return layoutPlan != null && layoutPlan.trim().length() > 0;
    }

    /** Display name of the category ("未分类" when unset). */
    public String categoryName() {
        return RssStore.displayCategory(category);
    }
}
