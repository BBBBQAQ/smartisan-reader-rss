package com.smartisan.reader.rss;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * v5.5: keyword search for public RSS / Atom feeds (Feedly public feed-search API).
 * Blocking — call from a background thread. {@link #parse(String)} and the formatting
 * helpers are pure JVM so they can be unit-tested on the desktop.
 */
public class RssFeedSearch {

    /** One feed candidate returned by the search. */
    public static class Result {
        public String title;
        /** Direct feed URL (the {@code feed/} prefix of Feedly's feedId is stripped). */
        public String url;
        public String siteUrl;
        public String description;
        public long subscribers;
    }

    public static class SearchException extends Exception {
        public SearchException(String msg) {
            super(msg);
        }
    }

    public static final String ENDPOINT = "https://cloud.feedly.com/v3/search/feeds?query=%s&count=%d";
    public static final int MAX_RESULTS = 20;

    /** Searches feeds by keyword. Throws {@link SearchException} with a user-readable message. */
    public static List<Result> search(String query) throws SearchException {
        String q = query == null ? "" : query.trim();
        if (q.length() == 0) throw new SearchException("关键词为空");
        String url;
        try {
            url = String.format(Locale.US, ENDPOINT, URLEncoder.encode(q, "UTF-8"), MAX_RESULTS);
        } catch (Exception e) {
            throw new SearchException("关键词编码失败");
        }
        String text;
        try {
            RssFetcher.Response resp = RssFetcher.fetch(url);
            text = RssFetcher.decode(resp.data, resp.contentType);
        } catch (Exception e) {
            String m = e.getMessage();
            throw new SearchException(m == null || m.length() == 0 ? "网络错误" : m);
        }
        List<Result> out = parse(text);
        if (out.isEmpty()) {
            // a malformed / non-JSON body is reported as a parse failure rather than "no results"
            String t = text == null ? "" : text.trim();
            if (t.length() == 0 || (t.charAt(0) != '{' && t.charAt(0) != '[')) {
                throw new SearchException("搜索结果解析失败");
            }
        }
        return out;
    }

    /** Parses a Feedly /v3/search/feeds JSON response into feed candidates (deduped, http(s) only). */
    public static List<Result> parse(String json) {
        List<Result> out = new ArrayList<Result>();
        if (json == null) return out;
        JSONObject root;
        try {
            root = new JSONObject(json);
        } catch (Exception e) {
            return out;
        }
        JSONArray arr = root.optJSONArray("results");
        if (arr == null) return out;
        Set<String> seen = new LinkedHashSet<String>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String feedId = o.optString("feedId", "");
            if (feedId == null) continue;
            feedId = feedId.trim();
            if (feedId.startsWith("feed/")) feedId = feedId.substring(5);
            if (!feedId.startsWith("http://") && !feedId.startsWith("https://")) continue;
            if (!seen.add(feedId)) continue;
            Result r = new Result();
            r.url = feedId;
            String t = o.optString("title", "").trim();
            if (t.length() == 0) t = hostOf(feedId);
            r.title = t;
            r.siteUrl = o.optString("website", "");
            r.description = o.optString("description", "");
            r.subscribers = o.optLong("subscribers", 0);
            out.add(r);
        }
        return out;
    }

    /** Host part of a URL ("https://sspai.com/feed" -> "sspai.com"); never null. */
    public static String hostOf(String url) {
        if (url == null) return "";
        String u = url.trim();
        int p = u.indexOf("://");
        if (p >= 0) u = u.substring(p + 3);
        int s = u.indexOf('/');
        if (s >= 0) u = u.substring(0, s);
        return u;
    }

    /** "1.8 万订阅" / "980 订阅"; "" when unknown. */
    public static String formatSubscribers(long n) {
        if (n <= 0) return "";
        if (n >= 10000) {
            double v = n / 10000.0;
            return (v >= 10 ? String.format(Locale.US, "%.0f", v) : String.format(Locale.US, "%.1f", v)) + " 万订阅";
        }
        if (n >= 1000) return String.format(Locale.US, "%.1f 千订阅", n / 1000.0);
        return n + " 订阅";
    }

    /** Secondary line of a result row: host · subscribers · description (trimmed to 40 chars). */
    public static String subtitle(Result r) {
        if (r == null) return "";
        StringBuilder sb = new StringBuilder();
        String site = r.siteUrl != null && r.siteUrl.trim().length() > 0 ? r.siteUrl : r.url;
        String host = hostOf(site);
        if (host.length() > 0) sb.append(host);
        String sub = formatSubscribers(r.subscribers);
        if (sub.length() > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(sub);
        }
        String d = r.description == null ? "" : r.description.replaceAll("\\s+", " ").trim();
        if (d.length() > 40) d = d.substring(0, 40) + "…";
        if (d.length() > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(d);
        }
        return sb.toString();
    }
}
