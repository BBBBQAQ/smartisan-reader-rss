package com.smartisan.reader.rss;

public class RssItem {
    public long id;
    public long feedId;
    public String feedTitle;
    public String feedCategory;
    public String guidKey;
    public String title;
    public String link;
    public String author;
    public long pubTime;
    public String summary;
    public String content;
    /** v5.0: original HTML as first fetched from the feed; never overwritten by cleanup or extraction. */
    public String rawContent;
    public String image;
    public boolean read;
    /** v4.6: layout plan JSON of the article's feed (joined from feeds.layout_plan). */
    public String feedLayoutPlan;
    /** v5.5.5: persisted AI translation map (JSON index -> translation) and its settings signature. */
    public String trCache;
    public String trSig;
    /** v5.5.5: persisted AI summary and the settings signature that produced it. */
    public String aiSummary;
    public String aiSig;
}
