package com.smartisan.reader.rss;

import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v7.2al: site adapter for 开源中国 (oschina.net) news / document pages.
 *
 * <p>The public article pages are a JavaScript SPA shell (no article body in the HTML), so
 * generic extraction only sees the site slogan. The same content is served as JSON by the
 * public web API:
 * <ul>
 *   <li>{@code /news/504556} -> {@code /new/detail?id=504556} (result.detail is article HTML)</li>
 *   <li>{@code /doc/866} -> {@code /api/thinkTank/detail?id=866} (document summary + source)</li>
 * </ul>
 * This class maps a page URL to its API endpoint and renders the JSON into clean reader HTML.
 */
public class RssOschina {

    private static final String API_BASE = "https://apiv1.oschina.net/oschinapi";

    /** {@code https://www.oschina.net/news/504556} or {@code /doc/866} (query/fragment allowed). */
    private static final Pattern NEWS_RE = Pattern.compile(
            "^https?://(?:www\\.|m\\.)?oschina\\.net/news/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DOC_RE = Pattern.compile(
            "^https?://(?:www\\.|m\\.)?oschina\\.net/(?:doc|thinkTank)/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private RssOschina() {
    }

    /** True for oschina news / document permalinks. */
    public static boolean isOschinaUrl(String url) {
        return newsId(url) != null || docId(url) != null;
    }

    /** Document id when the URL is a /doc/ (or /thinkTank/) page, else null. */
    public static String docId(String url) {
        if (url == null) return null;
        Matcher m = DOC_RE.matcher(url.trim());
        return m.matches() ? m.group(1) : null;
    }

    /** News id when the URL is a /news/ page, else null. */
    public static String newsId(String url) {
        if (url == null) return null;
        Matcher m = NEWS_RE.matcher(url.trim());
        return m.matches() ? m.group(1) : null;
    }

    /** Maps a page URL to its public JSON API endpoint (null when not applicable). */
    public static String apiUrl(String url) {
        String doc = docId(url);
        if (doc != null) return API_BASE + "/api/thinkTank/detail?id=" + doc;
        String news = newsId(url);
        if (news != null) return API_BASE + "/new/detail?id=" + news;
        return null;
    }

    /**
     * Fetches the structured body for an oschina page and returns reader HTML. Returns an empty
     * string on any failure so callers can fall back to generic page extraction.
     */
    public static String fetchHtml(String url) {
        String api = apiUrl(url);
        if (api == null) return "";
        try {
            RssFetcher.Response r = RssFetcher.fetchApi(api);
            if (r == null || r.data == null) return "";
            return render(RssFetcher.decode(r.data, r.contentType), url);
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * Renders an oschina API response JSON into article HTML. News items yield their
     * {@code result.detail}; document items yield the full summary plus its source link.
     */
    public static String render(String apiJson, String pageUrl) {
        if (apiJson == null || apiJson.trim().length() == 0) return "";
        try {
            JSONObject root = new JSONObject(apiJson);
            JSONObject result = root.optJSONObject("result");
            if (result == null) return "";
            String detail = result.optString("detail", "").trim();
            if (detail.length() > 0) {
                // some news posts embed relative image paths; keep them absolute for the reader
                return detail;
            }
            String description = result.optString("description", "").trim();
            if (description.length() == 0) return "";
            StringBuilder sb = new StringBuilder();
            String[] paras = description.split("\\n+");
            for (String p : paras) {
                String s = p.trim();
                if (s.length() == 0) continue;
                sb.append("<p>").append(escapeHtml(s)).append("</p>");
            }
            String source = result.optString("source", "").trim();
            String title = result.optString("title", "").trim();
            if (source.length() > 0) {
                String label = title.length() > 0 ? title : source;
                sb.append("<p class=\"rss-url\">来源：<a href=\"").append(escapeAttr(source))
                        .append("\" target=\"_blank\">").append(escapeHtml(label)).append("</a></p>");
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String escapeAttr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
