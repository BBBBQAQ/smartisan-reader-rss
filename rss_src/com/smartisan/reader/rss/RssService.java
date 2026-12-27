package com.smartisan.reader.rss;

import android.content.Context;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Feed subscription / refresh orchestration (blocking; call from a background thread). */
public class RssService {

    public static class ServiceException extends Exception {
        public ServiceException(String msg) {
            super(msg);
        }
    }

    public static class RefreshResult {
        public int newCount;
        public int okFeeds;
        public int failedFeeds;
        public String lastError;
    }

    /** Result of resolving a user-entered URL to an actual feed (may follow discovery links). */
    private static class Resolved {
        String feedUrl;
        RssParser.ParsedFeed pf;
    }

    /** v7.2ap: read-only feed preview (title / site / latest articles), never written to the DB. */
    public static class PreviewResult {
        public String feedUrl;
        public String title;
        public String siteUrl;
        public List<RssItem> items = new ArrayList<RssItem>();
    }

    /**
     * v7.2ap: fetches and parses a feed for the "查看主页" preview sheet without subscribing:
     * same URL resolution / discovery as {@link #addFeed} but no database writes and no
     * duplicate check, so the user can read a recommended source before adding it.
     */
    public static PreviewResult previewFeed(String input) throws ServiceException {
        Resolved r = resolveFeed(input);
        PreviewResult p = new PreviewResult();
        p.feedUrl = r.feedUrl;
        p.title = r.pf.title;
        p.siteUrl = r.pf.siteUrl;
        if (r.pf.items != null) p.items.addAll(r.pf.items);
        return p;
    }

    private static Resolved resolveFeed(String input) throws ServiceException {
        String url = RssFetcher.normalizeUrl(input);
        if (url == null) throw new ServiceException("链接为空");
        RssFetcher.Response resp;
        try {
            resp = RssFetcher.fetch(url);
        } catch (RssFetcher.FetchException e) {
            throw new ServiceException("网络错误: " + e.getMessage());
        }
        String text = RssFetcher.decode(resp.data, resp.contentType);
        String feedUrl = resp.finalUrl;
        RssParser.ParsedFeed pf = null;
        try {
            pf = RssParser.parse(text, feedUrl);
        } catch (RssParser.ParseException ignored) {
        }
        if (pf == null) {
            List<String> candidates = new ArrayList<>();
            String alt = RssFetcher.findAlternate(text, feedUrl);
            if (alt != null) candidates.add(alt);
            candidates.addAll(RssFetcher.probeCandidates(feedUrl));
            for (String cand : candidates) {
                if (cand.equals(feedUrl)) continue;
                try {
                    RssFetcher.Response r2 = RssFetcher.fetch(cand);
                    String t2 = RssFetcher.decode(r2.data, r2.contentType);
                    RssParser.ParsedFeed p2 = RssParser.parse(t2, r2.finalUrl);
                    if (p2 != null && p2.items.size() > 0) {
                        pf = p2;
                        feedUrl = r2.finalUrl;
                        break;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (pf == null) throw new ServiceException("该地址不是 RSS/Atom 源，也未发现订阅链接");
        Resolved r = new Resolved();
        r.feedUrl = feedUrl;
        r.pf = pf;
        return r;
    }

    public static RssFeed addFeed(Context ctx, String input) throws ServiceException {
        return addFeed(ctx, input, null);
    }

    /** v5.4: adds a feed directly into a category folder (null / "" = 未分类). */
    public static RssFeed addFeed(Context ctx, String input, String category) throws ServiceException {
        String url = RssFetcher.normalizeUrl(input);
        if (url == null) throw new ServiceException("链接为空");
        RssStore store = RssStore.get(ctx);
        RssFeed existing = store.findFeedByUrl(url);
        if (existing != null) throw new ServiceException("已经订阅过该地址");

        Resolved r = resolveFeed(input);
        String feedUrl = r.feedUrl;
        RssParser.ParsedFeed pf = r.pf;

        RssFeed dup = store.findFeedByUrl(feedUrl);
        if (dup != null) throw new ServiceException("已经订阅过该地址");

        long id = store.addFeed(feedUrl, pf.title, pf.siteUrl, category);
        if (id <= 0) throw new ServiceException("保存订阅失败");
        RssFeed feed = store.getFeed(id);
        if (feed == null) {
            feed = new RssFeed();
            feed.id = id;
            feed.url = feedUrl;
            feed.title = pf.title;
        }
        int added = 0;
        for (RssItem it : pf.items) {
            it.feedId = id;
            if (store.upsertArticle(it)) added++;
        }
        store.updateFeedMeta(id, pf.title, pf.siteUrl, System.currentTimeMillis(), null);
        feed.lastUpdate = System.currentTimeMillis();
        RssWidgetProvider.requestUpdate(ctx);
        return feed;
    }

    /**
     * v4.4: edits a subscription. A changed title is remembered as a user-defined name so
     * refreshes never overwrite it; a changed URL is re-resolved, validated, de-duplicated
     * and its articles are replaced with the ones from the new source.
     */
    public static RssFeed updateFeed(Context ctx, long feedId, String newTitle, String newUrlInput,
                                     String newCategory) throws ServiceException {
        RssStore store = RssStore.get(ctx);
        RssFeed feed = store.getFeed(feedId);
        if (feed == null) throw new ServiceException("订阅源不存在");
        String title = newTitle == null ? "" : newTitle.trim();
        String category = RssStore.normalizeCategory(newCategory);

        String input = newUrlInput == null ? "" : newUrlInput.trim();
        String normalized = input.length() == 0 ? feed.url : RssFetcher.normalizeUrl(input);
        if (normalized == null) throw new ServiceException("链接为空");

        boolean urlChanged = !normalized.equals(feed.url);
        if (urlChanged) {
            RssFeed dup = store.findFeedByUrl(normalized);
            if (dup != null && dup.id != feed.id) throw new ServiceException("已经订阅过该地址");
            Resolved r = resolveFeed(input);
            RssFeed dup2 = store.findFeedByUrl(r.feedUrl);
            if (dup2 != null && dup2.id != feed.id) throw new ServiceException("已经订阅过该地址");
            RssParser.ParsedFeed pf = r.pf;

            boolean custom = title.length() == 0 ? false
                    : (!title.equals(feed.title) || feed.titleCustom);
            String finalTitle = title.length() > 0 ? title : (pf.title != null && pf.title.length() > 0 ? pf.title : feed.title);
            long now = System.currentTimeMillis();
            store.updateFeedUrl(feed.id, r.feedUrl, pf.siteUrl != null ? pf.siteUrl : feed.siteUrl);
            store.deleteArticlesForFeed(feed.id);
            for (RssItem it : pf.items) {
                it.feedId = feed.id;
                store.upsertArticle(it);
            }
            store.updateFeedInfo(feed.id, finalTitle, custom, category);
            store.updateFeedMeta(feed.id, finalTitle, pf.siteUrl, now, null);
            return store.getFeed(feed.id);
        }

        boolean custom;
        if (title.length() == 0) {
            custom = false;
        } else if (title.equals(feed.title)) {
            custom = feed.titleCustom;
        } else {
            custom = true;
        }
        String finalTitle = title.length() > 0 ? title : feed.title;
        store.updateFeedInfo(feed.id, finalTitle, custom, category);
        return store.getFeed(feed.id);
    }

    public static int refreshFeed(Context ctx, RssFeed feed) throws ServiceException {
        return refreshFeed(ctx, feed, false);
    }

    /**
     * v5.5.6: refreshes one feed with a conditional GET when validators are stored.
     * A 304 Not Modified counts as success (0 new articles, last_update refreshed, no
     * parsing or writing of articles). After a 200 the stored validators are replaced by
     * the ones echoed (or cleared) and old read articles beyond the retention window are pruned.
     * {@code quiet} suppresses the last_error write (used by concurrent batches, which
     * report per-feed errors in their own result map instead of racing on one row).
     */
    public static int refreshFeed(Context ctx, RssFeed feed, boolean quiet) throws ServiceException {
        if (feed == null) throw new ServiceException("订阅源不存在");
        RssStore store = RssStore.get(ctx);
        try {
            boolean conditional = feed.hasValidators();
            RssFetcher.Response resp = conditional
                    ? RssFetcher.fetch(feed.url, feed.etag, feed.lastModified)
                    : RssFetcher.fetch(feed.url);
            long now = System.currentTimeMillis();
            if (resp.notModified) {
                store.updateFeedMeta(feed.id, null, null, now, null);
                if (resp.etag != null && resp.etag.length() > 0) feed.etag = resp.etag;
                if (resp.lastModified != null && resp.lastModified.length() > 0) feed.lastModified = resp.lastModified;
                store.updateFeedValidators(feed.id, feed.etag, feed.lastModified);
                // v5.5.6: enforce the retention window even on a cheap 304 round-trip
                store.pruneArticles(feed.id, RssStore.KEEP_ARTICLES_PER_FEED);
                feed.lastUpdate = now;
                feed.lastError = null;
                RssWidgetProvider.requestUpdate(ctx);
                return 0;
            }
            String text = RssFetcher.decode(resp.data, resp.contentType);
            RssParser.ParsedFeed pf = RssParser.parse(text, resp.finalUrl);
            int added = 0;
            for (RssItem it : pf.items) {
                it.feedId = feed.id;
                if (store.upsertArticle(it)) added++;
            }
            // v4.4: a user-renamed feed keeps its custom title across refreshes.
            String titleToWrite = feed.titleCustom ? null : pf.title;
            store.updateFeedMeta(feed.id, titleToWrite, pf.siteUrl, now, null);
            feed.etag = resp.etag == null ? "" : resp.etag;
            feed.lastModified = resp.lastModified == null ? "" : resp.lastModified;
            store.updateFeedValidators(feed.id, feed.etag, feed.lastModified);
            // v5.5.6: bound database growth — drop old *read* articles beyond the window
            store.pruneArticles(feed.id, RssStore.KEEP_ARTICLES_PER_FEED);
            if (!feed.titleCustom && pf.title != null && pf.title.length() > 0) feed.title = pf.title;
            if (pf.siteUrl != null) feed.siteUrl = pf.siteUrl;
            feed.lastUpdate = now;
            feed.lastError = null;
            RssWidgetProvider.requestUpdate(ctx);
            return added;
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg == null || msg.length() == 0) msg = e.getClass().getSimpleName();
            if (!quiet) store.updateFeedMeta(feed.id, null, null, feed.lastUpdate, msg);
            feed.lastError = msg;
            throw new ServiceException(msg);
        }
    }

    /**
     * v5.5.6: refreshes all subscriptions (or one when {@code feedId > 0}) concurrently on a
     * small dedicated thread pool instead of serially waiting for each feed in turn. Each
     * worker calls {@link #refreshFeed(Context, RssFeed, boolean)} with quiet=true; the
     * caller aggregates counts and writes any error message to the feed row afterwards.
     */
    public static RefreshResult refreshAll(Context ctx, long feedId) {
        List<RssFeed> feeds = RssStore.get(ctx).getFeeds();
        if (feedId > 0) {
            List<RssFeed> one = new ArrayList<RssFeed>();
            for (RssFeed f : feeds) {
                if (f.id == feedId) {
                    one.add(f);
                    break;
                }
            }
            feeds = one;
        }
        return refreshBatch(ctx, feeds);
    }

    /** v4.4: refreshes every feed that belongs to a category ("" = default "未分类" group). */
    public static RefreshResult refreshCategory(Context ctx, String category) {
        String cat = RssStore.normalizeCategory(category);
        List<RssFeed> feeds = new ArrayList<RssFeed>();
        for (RssFeed f : RssStore.get(ctx).getFeeds()) {
            if (cat.equals(RssStore.normalizeCategory(f.category))) feeds.add(f);
        }
        return refreshBatch(ctx, feeds);
    }

    private static RefreshResult refreshBatch(Context ctx, List<RssFeed> feeds) {
        RefreshResult res = new RefreshResult();
        if (feeds == null || feeds.isEmpty()) return res;
        int threads = Math.min(4, feeds.size());
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Integer>> futures = new ArrayList<Future<Integer>>();
        try {
            final Context appCtx = ctx.getApplicationContext();
            for (final RssFeed f : feeds) {
                futures.add(pool.submit(new Callable<Integer>() {
                    @Override
                    public Integer call() throws Exception {
                        return refreshFeed(appCtx, f, true);
                    }
                }));
            }
            RssStore store = RssStore.get(ctx);
            for (int i = 0; i < futures.size(); i++) {
                RssFeed f = feeds.get(i);
                try {
                    Integer n = futures.get(i).get();
                    res.newCount += n == null ? 0 : n;
                    res.okFeeds++;
                    if (f.lastError != null && f.lastError.length() > 0) {
                        store.updateFeedMeta(f.id, null, null, f.lastUpdate, null);
                        f.lastError = null;
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    String msg = cause.getMessage();
                    if (msg == null || msg.length() == 0) msg = cause.getClass().getSimpleName();
                    res.failedFeeds++;
                    res.lastError = msg;
                    try {
                        store.updateFeedMeta(f.id, null, null, f.lastUpdate, msg);
                    } catch (Exception ignored) {
                    }
                }
            }
        } finally {
            pool.shutdown();
            try {
                pool.awaitTermination(2, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
        }
        // v5.6.16: the home screen widget shows the next unread headline after a refresh.
        RssWidgetProvider.requestUpdate(ctx);
        return res;
    }

    // ---- v5.1: per-feed rule-based layout plan ----

    /**
     * Builds the rule-based layout plan for a feed from its latest articles.
     * The plan is deterministic (cleanup masks + content-type driven styles); it is
     * stored as JSON in {@code feeds.layout_plan}. Blocking — call from a background thread.
     */
    public static RssLayout.Plan buildLayoutPlan(Context ctx, RssFeed feed) {
        if (feed == null) return RssLayout.defaultPlan();
        RssStore store = RssStore.get(ctx);
        List<RssItem> samples = store.getArticles(feed.id, null, 6);
        RssLayout.Plan rule = RssLayout.analyzeRule(feed.title, feed.url, samples);
        rule.analyzedAt = System.currentTimeMillis();
        return rule;
    }

    /**
     * v5.6.12: true when the feed only supplied an excerpt and the original page should be
     * fetched. The article page renders this excerpt immediately and upgrades in the background,
     * so a slow or unreachable source never blocks the first screen.
     */
    public static boolean needsFullContent(RssItem item) {
        if (item == null) return false;
        if (item.link == null || item.link.trim().length() == 0) return false;
        // v5.6.14: gcores feeds (official or third-party mirrors) may ship the whole rendered
        // page as the description; the JSON:API body is still the authoritative text, so the
        // adapter is consulted regardless of how long the stored excerpt already is.
        if (RssGcores.isGcoresUrl(item.link)) return true;
        // v7.2al: oschina pages are an SPA shell; the JSON API holds the article body
        if (RssOschina.isOschinaUrl(item.link)) return true;
        // v7.2al: some feeds (什么值得买) are excerpt-only regardless of excerpt length
        if (RssSites.forceFullFetch(item.link)) return true;
        String content = item.content == null ? "" : item.content;
        return RssParser.plainText(content).length() < 240;
    }

    /**
     * v5.6.12: fetches and extracts the original article page with a bounded timeout. Returns
     * the extracted HTML when it is meaningfully longer than the feed excerpt (updating the row
     * and the in-memory item just like before), or null when nothing better was found.
     */
    public static String fetchFullContent(Context ctx, RssItem item) {
        if (item == null || item.link == null || item.link.trim().length() == 0) return null;
        String content = item.content == null ? "" : item.content;
        String plain = RssParser.plainText(content);
        boolean gcores = RssGcores.isGcoresUrl(item.link);
        boolean oschina = RssOschina.isOschinaUrl(item.link);
        boolean force = RssSites.forceFullFetch(item.link);
        if (!gcores && !oschina && !force && plain.length() >= 240) return null;
        try {
            // v5.6.13: gcores pages only carry image placeholders / carousel chrome in static
            // HTML; its public JSON:API serves the structured Draft.js body instead. Fall back
            // to generic extraction whenever the adapter yields nothing.
            String extracted = null;
            boolean structured = false;
            if (gcores) {
                extracted = RssGcores.fetchHtml(item.link);
                if (extracted != null && extracted.trim().length() > 0) structured = true;
            } else if (oschina) {
                // v7.2al: oschina.net serves /news and /doc bodies from a public JSON API.
                extracted = RssOschina.fetchHtml(item.link);
                if (extracted != null && extracted.trim().length() > 0) structured = true;
            }
            // v5.6.14: the API body is authoritative even when the stored feed description is
            // a long page dump (which the old length check refused to replace), and is matched
            // by identity so an already-corrected article is left untouched.
            if (structured) {
                if (extracted.trim().equals(content.trim())) return null;
                if (item.rawContent == null || item.rawContent.length() == 0) item.rawContent = content;
                if (item.id > 0) RssStore.get(ctx).updateArticleContent(item.id, extracted, null);
                item.content = extracted;
                return extracted;
            }
            if (!force && plain.length() >= 240) return null;
            if (extracted == null || extracted.trim().length() == 0) {
                // v7.2al: forced article fetches (什么值得买) use a desktop browser UA; the source
                // answers the app's mobile UA with an anti-bot probe page instead of the article.
                RssFetcher.Response resp = force ? RssFetcher.fetchPage(item.link) : RssFetcher.fetchQuick(item.link);
                String html = RssFetcher.decode(resp.data, resp.contentType);
                extracted = RssFetcher.extractArticle(html, resp.finalUrl);
            }
            String exPlain = RssParser.plainText(extracted);
            // Generic extraction must still be meaningfully longer than the feed excerpt.
            boolean better = exPlain.length() > plain.length() + 80;
            if (better) {
                // v5.0: the original feed HTML is kept in raw_content (updateArticleContent stores
                // it before overwriting); the in-memory item keeps it too.
                if (item.rawContent == null || item.rawContent.length() == 0) item.rawContent = content;
                if (item.id > 0) RssStore.get(ctx).updateArticleContent(item.id, extracted, null);
                item.content = extracted;
                return extracted;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Returns full content for an article, fetching the original page when the feed only gave a summary. */
    public static String ensureFullContent(Context ctx, RssItem item) {
        if (item == null) return "";
        String full = fetchFullContent(ctx, item);
        return full != null ? full : (item.content == null ? "" : item.content);
    }

    /**
     * v5.0: original HTML of an article (never cleaned, never overwritten by extraction).
     * Falls back to content for legacy rows.
     */
    public static String originalContent(RssItem item) {
        if (item == null) return "";
        if (item.rawContent != null && item.rawContent.length() > 0) return item.rawContent;
        return item.content == null ? "" : item.content;
    }
}
