package com.smartisan.reader.rss;

import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v7.2bi: site adapter for 少数派 (sspai.com) video posts.
 *
 * <p>sspai video posts ship only an excerpt in the RSS feed and the server-rendered article
 * page contains just the banner and a play button: the actual player markup is delivered by
 * the public article API ({@code /api/v1/article/info/get?id=<id>}) in the {@code video_code}
 * field (usually a Bilibili {@code player.bilibili.com} iframe, occasionally a direct
 * {@code <video>} or an embed URL). The API also carries the full {@code body} and
 * {@code banner}. This class turns a video post into reader HTML: an optional subtitle (the
 * summary), an embed/direct video card at the top, and the body. Non-video posts return an
 * empty string so the generic page extraction path stays untouched.</p>
 */
public class RssSspai {

    private static final String API_BASE = "https://sspai.com/api/v1/article/info/get?id=";
    private static final String IMAGE_BASE = "https://cdnfile.sspai.com/";

    /** {@code https://sspai.com/post/121807} (query / fragment allowed). */
    private static final Pattern URL_RE = Pattern.compile(
            "^https?://(?:www\\.)?sspai\\.com/post/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern URL_IN_TEXT = Pattern.compile("https?://[^\\s\"'<>\\\\]+");

    /**
     * Post ids already inspected in this process and found to be plain text posts; avoids
     * asking the API again on every open once a post has been classified.
     */
    private static final Set<String> TEXT_POSTS = Collections.synchronizedSet(new HashSet<String>());

    private RssSspai() {
    }

    /** True for sspai post permalinks. */
    public static boolean isSspaiUrl(String url) {
        return postId(url) != null;
    }

    /** Numeric post id of a sspai permalink, else null. */
    public static String postId(String url) {
        if (url == null) return null;
        Matcher m = URL_RE.matcher(url.trim());
        return m.matches() ? m.group(1) : null;
    }

    /** True when the post was already classified as a non-video post in this process. */
    public static boolean isKnownTextPost(String url) {
        String id = postId(url);
        return id != null && TEXT_POSTS.contains(id);
    }

    /**
     * Fetches the article API for a sspai post. Returns reader HTML for video posts and an
     * empty string for non-video posts or on any failure (callers fall back to the generic
     * page extraction).
     */
    public static String fetchHtml(String url) {
        String id = postId(url);
        if (id == null) return "";
        if (TEXT_POSTS.contains(id)) return "";
        try {
            RssFetcher.Response r = RssFetcher.fetchJson(API_BASE + id);
            if (r == null || r.data == null) return "";
            String json = RssFetcher.decode(r.data, r.contentType);
            String html = renderPost(json, url);
            if (html.length() == 0) TEXT_POSTS.add(id);
            return html;
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * Renders an article-API JSON response into reader HTML when the post is a video post.
     * Pure function (no network) so it can be unit tested against captured JSON.
     */
    public static String renderPost(String apiJson, String pageUrl) {
        if (apiJson == null || apiJson.trim().length() == 0) return "";
        try {
            JSONObject root = new JSONObject(apiJson);
            JSONObject data = root.optJSONObject("data");
            if (data == null) return "";
            String videoCode = data.optString("video_code", "").trim();
            String videoInfo = data.optString("video_info", "").trim();
            String[] video = videoFrom(videoCode, videoInfo, pageUrl);
            if (video == null) return "";

            String poster = data.optString("banner", "").trim();
            if (poster.length() == 0) poster = data.optString("promote_image", "").trim();
            poster = RssVideo.absUrl(poster, IMAGE_BASE);

            String body = data.optString("body", "").trim();
            String summary = data.optString("summary", "").replace('\u00a0', ' ').trim();
            if (summary.length() > 220) summary = "";
            if (summary.length() > 0 && body.length() > 0
                    && RssParser.plainText(body).contains(summary)) {
                summary = "";
            }

            StringBuilder out = new StringBuilder();
            if (summary.length() >= 8) {
                out.append("<p class=\"rss-subtitle\">").append(escText(summary)).append("</p>");
            }
            out.append(RssVideo.cardHtml(video[0], poster, video[1], video[2]));
            out.append(body);
            return out.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * Extracts {@code {url, kind, label}} from {@code video_code} (iframe / video / bare URL)
     * with {@code video_info} as a last-resort URL source; null when nothing playable is found.
     */
    private static String[] videoFrom(String videoCode, String videoInfo, String pageUrl) {
        String raw = videoCode == null ? "" : videoCode.trim();
        if (raw.length() > 0) {
            try {
                Document frag = Jsoup.parseBodyFragment(raw, pageUrl == null ? "" : pageUrl);
                Element ifr = frag.select("iframe[src]").first();
                if (ifr != null) {
                    String src = RssVideo.absUrl(ifr.attr("src").trim(), pageUrl);
                    if (RssVideo.isHttp(src)) {
                        String[] info = RssVideo.embedInfo(src);
                        String label = info != null ? info[1] : "视频";
                        String kind = RssVideo.isPlayable(src, "") ? "direct" : "embed";
                        return new String[]{src, kind, label};
                    }
                }
                Element vid = frag.select("video").first();
                if (vid != null) {
                    String src = RssVideo.videoSource(vid, pageUrl);
                    if (src.length() > 0) return new String[]{src, "direct", "视频"};
                }
            } catch (Throwable ignored) {
            }
            if (raw.startsWith("http://") || raw.startsWith("https://")) {
                String src = RssVideo.absUrl(raw, pageUrl);
                if (RssVideo.isPlayable(src, "")) return new String[]{src, "direct", "视频"};
                String[] info = RssVideo.embedInfo(src);
                if (info != null) return new String[]{info[0], "embed", info[1]};
            }
        }
        String vi = videoInfo == null ? "" : videoInfo.trim();
        if (vi.length() > 0) {
            Matcher m = URL_IN_TEXT.matcher(vi);
            while (m.find()) {
                String src = m.group(0).trim();
                if (RssVideo.isPlayable(src, "")) return new String[]{src, "direct", "视频"};
                String[] info = RssVideo.embedInfo(src);
                if (info != null) return new String[]{info[0], "embed", info[1]};
            }
        }
        return null;
    }

    private static String escText(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&') sb.append("&amp;");
            else if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else sb.append(c);
        }
        return sb.toString();
    }
}
