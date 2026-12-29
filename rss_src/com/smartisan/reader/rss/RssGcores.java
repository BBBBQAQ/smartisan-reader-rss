package com.smartisan.reader.rss;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v5.6.13: site adapter for gcores (机核网) article / radio pages.
 *
 * <p>The public HTML of these pages is rendered for a JavaScript client: ordinary in-body
 * images appear only as loading placeholders and galleries ship as Slick carousels with pager
 * digits, so generic extraction ends up with either a broken layout (whole-page chrome when
 * scoring fails) or lost images and carousel noise. The same content is served as structured
 * Draft.js JSON by the public JSON:API; this class converts it into clean article HTML
 * (paragraphs, headings, lists, figures with captions, links).</p>
 */
public class RssGcores {

    private static final String API_BASE = "https://www.gcores.com/gapi/v1/";
    private static final String IMAGE_BASE = "https://image.gcores.com/";
    private static final String IMAGE_PARAMS =
            "?x-oss-process=image/resize,limit_1,m_mfit,w_2000/quality,q_90/format,webp";

    /** {@code https://www.gcores.com/articles/167778}, {@code .../radios/223703} or {@code .../videos/224019}. */
    private static final Pattern URL_RE = Pattern.compile(
            "^https?://(?:www\\.)?gcores\\.com/(articles|radios|videos)/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private RssGcores() {
    }

    /** True for article / radio permalinks on gcores.com. */
    public static boolean isGcoresUrl(String url) {
        return url != null && URL_RE.matcher(url.trim()).matches();
    }

    /** Maps an article / radio page URL to its public JSON:API endpoint (null when not applicable). */
    public static String apiUrl(String url) {
        if (url == null) return null;
        Matcher m = URL_RE.matcher(url.trim());
        if (!m.matches()) return null;
        return API_BASE + m.group(1).toLowerCase(Locale.US) + "/" + m.group(2);
    }

    /**
     * Fetches the structured body for a gcores page and returns reader HTML. Returns an empty
     * string on any failure so callers can fall back to generic page extraction.
     */
    public static String fetchHtml(String url) {
        String api = apiUrl(url);
        if (api == null) return "";
        try {
            RssFetcher.Response r = RssFetcher.fetchApi(api);
            if (r == null || r.data == null) return "";
            String json = RssFetcher.decode(r.data, r.contentType);
            // v7.2aw: video pages get a playable card in front of their body
            if (isVideoPage(url)) return renderVideo(json, url);
            return render(json);
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean isVideoPage(String url) {
        if (url == null) return false;
        Matcher m = URL_RE.matcher(url.trim());
        return m.matches() && "videos".equalsIgnoreCase(m.group(1));
    }

    /**
     * v7.2aw: gcores video pages (/videos/<id>). The RSS item only carries a cover and a short
     * description; the JSON:API serves the body. The stream itself plays on the gcores page
     * inside the in-app player, so the article opens with a video card followed by the text.
     */
    public static String renderVideo(String apiJson, String pageUrl) {
        if (apiJson == null || apiJson.trim().length() == 0) return "";
        try {
            JSONObject root = new JSONObject(apiJson);
            JSONObject data = root.optJSONObject("data");
            JSONObject attrs = data == null ? null : data.optJSONObject("attributes");
            if (attrs == null) return "";
            String content = attrs.optString("content", "");
            String html = "";
            if (content.trim().length() > 0) {
                html = draftToHtml(new JSONObject(content));
            }
            if (html.trim().length() == 0) {
                String desc = attrs.optString("desc", "").trim();
                if (desc.length() > 0) html = "<p>" + escapeHtml(desc) + "</p>";
            }
            String card = RssVideo.cardHtml(pageUrl, imageUrl(attrs.optString("thumb", "")), "page", "机核视频");
            return card + html;
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * v7.2ay: resolves the inline playback credentials of a gcores video page. Gcores streams
     * are Aliyun VOD assets protected by play-auth (no public mp4/m3u8), so the article page
     * embeds Aliyun's H5 player inside the video card and needs the {@code vod-file-id} plus a
     * fresh {@code play-auth} token. Runs on a background thread; returns a JSON object
     * {@code {"vid":"...","playauth":"...","cover":"..."}} or "" on failure.
     */
    public static String inlineAuth(String pageUrl) {
        if (pageUrl == null) return "";
        Matcher m = URL_RE.matcher(pageUrl.trim());
        if (!m.matches() || !"videos".equalsIgnoreCase(m.group(1))) return "";
        String id = m.group(2);
        try {
            RssFetcher.Response mr = RssFetcher.fetchApi(API_BASE + "videos/" + id + "/media");
            if (mr == null || mr.data == null) return "";
            JSONObject mroot = new JSONObject(RssFetcher.decode(mr.data, mr.contentType));
            JSONObject mdata = mroot.optJSONObject("data");
            JSONObject mattrs = mdata == null ? null : mdata.optJSONObject("attributes");
            String vid = mattrs == null ? "" : mattrs.optString("vod-file-id", "").trim();
            if (vid.length() == 0) return "";
            RssFetcher.Response ar = RssFetcher.fetchJson(
                    API_BASE + "medias/protected/videos/" + id + "/play-auth");
            if (ar == null || ar.data == null) return "";
            JSONObject aroot = new JSONObject(RssFetcher.decode(ar.data, ar.contentType));
            String auth = aroot.optString("play-auth", "").trim();
            if (auth.length() == 0) return "";
            JSONObject out = new JSONObject();
            out.put("vid", vid);
            out.put("playauth", auth);
            out.put("cover", aroot.optString("cover-url", "").trim());
            return out.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Parses a JSON:API response and renders its Draft.js {@code content} attribute. */
    public static String render(String apiJson) {
        if (apiJson == null || apiJson.trim().length() == 0) return "";
        try {
            JSONObject root = new JSONObject(apiJson);
            JSONObject data = root.optJSONObject("data");
            if (data == null) return "";
            JSONObject attrs = data.optJSONObject("attributes");
            if (attrs == null) return "";
            String content = attrs.optString("content", "");
            if (content.trim().length() == 0) return "";
            String html = draftToHtml(new JSONObject(content));
            // v5.6.14: radio pages (and text-only posts) keep their cover only in the feed /
            // API metadata; prepend it as the lead figure when the body itself has no image.
            if (html.length() > 0 && html.indexOf("<img") < 0) {
                String cover = attrs.optString("thumb", "");
                String url = imageUrl(cover);
                if (url.length() > 0) {
                    html = "<figure><img src=\"" + escapeAttr(url) + "\" alt=\"\" /></figure>" + html;
                }
            }
            return html;
        } catch (Throwable t) {
            return "";
        }
    }

    /** Converts a Draft.js raw content object ({@code {blocks, entityMap}}) to article HTML. */
    public static String draftToHtml(JSONObject doc) {
        if (doc == null) return "";
        JSONArray blocks = doc.optJSONArray("blocks");
        if (blocks == null) return "";
        JSONObject entityMap = doc.optJSONObject("entityMap");
        StringBuilder sb = new StringBuilder();
        String listTag = null;
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject b = blocks.optJSONObject(i);
            if (b == null) continue;
            String type = b.optString("type", "unstyled");
            String text = b.optString("text", "");
            boolean ul = "unordered-list-item".equals(type);
            boolean ol = "ordered-list-item".equals(type);
            if (!ul && !ol && listTag != null) {
                sb.append("</").append(listTag).append(">");
                listTag = null;
            }
            if ("atomic".equals(type)) {
                sb.append(atomicHtml(b, entityMap));
            } else if (ul || ol) {
                String want = ul ? "ul" : "ol";
                if (listTag == null || !listTag.equals(want)) {
                    if (listTag != null) sb.append("</").append(listTag).append(">");
                    sb.append("<").append(want).append(">");
                    listTag = want;
                }
                sb.append("<li>").append(inlineHtml(b, text, entityMap)).append("</li>");
            } else if ("header-one".equals(type)) {
                sb.append("<h2>").append(inlineHtml(b, text, entityMap)).append("</h2>");
            } else if ("header-two".equals(type)) {
                sb.append("<h3>").append(inlineHtml(b, text, entityMap)).append("</h3>");
            } else if ("header-three".equals(type)) {
                sb.append("<h4>").append(inlineHtml(b, text, entityMap)).append("</h4>");
            } else if ("header-four".equals(type)) {
                sb.append("<h5>").append(inlineHtml(b, text, entityMap)).append("</h5>");
            } else if ("blockquote".equals(type)) {
                sb.append("<blockquote><p>").append(inlineHtml(b, text, entityMap)).append("</p></blockquote>");
            } else if ("code-block".equals(type)) {
                sb.append("<pre><code>").append(escapeHtml(text)).append("</code></pre>");
            } else {
                if (text.trim().length() == 0) continue;
                sb.append("<p>").append(inlineHtml(b, text, entityMap)).append("</p>");
            }
        }
        if (listTag != null) sb.append("</").append(listTag).append(">");
        return sb.toString();
    }

    /** Renders a block's inline content: escapes text and turns LINK entity ranges into anchors. */
    private static String inlineHtml(JSONObject block, String text, JSONObject entityMap) {
        if (text == null || text.length() == 0) return "";
        JSONArray ranges = block.optJSONArray("entityRanges");
        if (ranges == null || ranges.length() == 0 || entityMap == null) {
            return escapeHtml(text).replace("\n", "<br/>");
        }
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        for (int i = 0; i < ranges.length(); i++) {
            JSONObject r = ranges.optJSONObject(i);
            if (r == null) continue;
            int off = r.optInt("offset", -1);
            int len = r.optInt("length", 0);
            if (off < pos || len <= 0 || off >= text.length()) continue;
            int end = Math.min(text.length(), off + len);
            if (off > pos) sb.append(escapeHtml(text.substring(pos, off)).replace("\n", "<br/>"));
            String seg = text.substring(off, end);
            JSONObject ent = entityMap.optJSONObject(r.optString("key", ""));
            String etype = ent == null ? "" : ent.optString("type", "");
            if ("LINK".equals(etype)) {
                JSONObject d = ent.optJSONObject("data");
                String url = d == null ? "" : d.optString("url", "");
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    sb.append("<a href=\"").append(escapeAttr(url)).append("\" target=\"_blank\">")
                            .append(escapeHtml(seg)).append("</a>");
                } else {
                    sb.append(escapeHtml(seg));
                }
            } else {
                sb.append(escapeHtml(seg));
            }
            pos = end;
        }
        if (pos < text.length()) sb.append(escapeHtml(text.substring(pos)).replace("\n", "<br/>"));
        return sb.toString();
    }

    /** Renders atomic blocks: IMAGE → figure, GALLERY → one figure per picture, app widgets skipped. */
    private static String atomicHtml(JSONObject block, JSONObject entityMap) {
        JSONArray ranges = block.optJSONArray("entityRanges");
        if (ranges == null || entityMap == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ranges.length(); i++) {
            JSONObject r = ranges.optJSONObject(i);
            if (r == null) continue;
            JSONObject ent = entityMap.optJSONObject(r.optString("key", ""));
            if (ent == null) continue;
            String etype = ent.optString("type", "");
            JSONObject d = ent.optJSONObject("data");
            if (d == null) continue;
            if ("IMAGE".equals(etype)) {
                sb.append(figureHtml(d.optString("path", ""), d.optString("caption", "")));
            } else if ("GALLERY".equals(etype)) {
                JSONArray imgs = d.optJSONArray("images");
                if (imgs == null) continue;
                for (int k = 0; k < imgs.length(); k++) {
                    JSONObject im = imgs.optJSONObject(k);
                    if (im == null) continue;
                    sb.append(figureHtml(im.optString("path", ""), im.optString("caption", "")));
                }
            }
            // WIDGET and other app cards are not article prose: skipped on purpose
        }
        return sb.toString();
    }

    private static String figureHtml(String path, String caption) {
        String url = imageUrl(path);
        if (url.length() == 0) return "";
        StringBuilder sb = new StringBuilder("<figure><img src=\"").append(escapeAttr(url)).append("\" alt=\"\" />");
        String cap = caption == null ? "" : caption.trim();
        if (cap.length() > 0) sb.append("<figcaption>").append(escapeHtml(cap)).append("</figcaption>");
        sb.append("</figure>");
        return sb.toString();
    }

    private static String imageUrl(String path) {
        if (path == null) return "";
        String p = path.trim();
        if (p.length() == 0) return "";
        if (p.startsWith("http://") || p.startsWith("https://")) return p;
        return IMAGE_BASE + p + IMAGE_PARAMS;
    }

    static String escapeHtml(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escapeAttr(String s) {
        return escapeHtml(s);
    }
}
