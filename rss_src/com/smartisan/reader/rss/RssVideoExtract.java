package com.smartisan.reader.rss;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v7.2bj: generic page-level video extractor.
 *
 * <p>Many sites describe their video only in machine-readable page metadata instead of a
 * {@code <video>} element or a player iframe: JSON-LD {@code VideoObject} (contentUrl /
 * embedUrl / thumbnailUrl), Open Graph {@code og:video}, or an embedded JSON blob in a
 * {@code data-*} attribute / inline script (multi-resolution {@code mediaFiles}, {@code
 * contentUrl}, {@code playUrl}, bare {@code .mp4}/{@code .m3u8} URLs). {@link RssService}
 * calls this after generic article extraction so pages fetched for excerpt-only feeds get a
 * playable card without a per-site adapter. Site adapters remain necessary only for
 * token-protected streams (机核 play-auth), private APIs (少数派 {@code video_code}) or DRM.</p>
 *
 * <p>Extraction order (first hit wins): {@code <video>} element → structured {@code data-*}
 * blob → JSON-LD {@code VideoObject} → {@code og:video}/{@code twitter:player} meta → known
 * player iframe → inline script structured JSON → generic quoted media URL in scripts/attrs.
 * Results are resolved against the page URL and filtered for ad/tracker media.</p>
 */
public final class RssVideoExtract {

    /** Extracted video descriptor. */
    public static class Result {
        public String url = "";
        public String kind = "direct"; // direct | embed | page
        public String label = "视频";
        public String poster = "";
    }

    /** Preferred renditions when a {@code mediaFiles}-style map offers several qualities. */
    private static final String[] MEDIA_ORDER = {"720", "1080", "480", "360"};

    private static final Pattern MEDIA_FILES = Pattern.compile(
            "\"mediaFiles\"\\s*:\\s*\\{([^}]*)\\}", Pattern.CASE_INSENSITIVE);
    private static final Pattern RES_PAIR = Pattern.compile("\"(\\d{3,4})\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern KEY_URL = Pattern.compile(
            "\"(?:contentUrl|contentURL|content_url|videoUrl|videoURL|video_url|playUrl|playURL|"
                    + "play_url|videoSrc|video_src|mp4Url|mp4_url|hlsUrl|hls_url)\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern QUOTED_MEDIA = Pattern.compile(
            "\"([^\"\\s<>]{4,2048}?\\.(?:mp4|m4v|webm|mov|m3u8)(?:\\?[^\"\\s<>]*)?)\"",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern POSTER_KEY = Pattern.compile(
            "\"(?:poster|thumbnailUrl|thumbnail_url|cover)\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern QUOTED_URL = Pattern.compile(
            "\"((?:https?:)?//[^\"\\s<>]+)\"");

    private RssVideoExtract() {
    }

    /** Convenience: returns the ready-to-insert {@code div.rss-video} card HTML or "". */
    public static String cardForPage(String html, String pageUrl, String fallbackPoster) {
        Result r = extract(html, pageUrl);
        if (r == null || !RssVideo.isHttp(r.url)) return "";
        String poster = r.poster != null && r.poster.length() > 0 ? r.poster : fallbackPoster;
        return RssVideo.cardHtml(r.url, poster, r.kind, r.label);
    }

    /**
     * Prepends the page's video card to {@code bodyHtml} (generic full-content branch). The
     * card's poster is often the same picture the page extractor picked as the article cover
     * ({@code figure.rss-cover}), so a duplicate copy is dropped to avoid printing it twice.
     * Returns {@code bodyHtml} unchanged when the page has no video.
     */
    public static String attachCard(String bodyHtml, String html, String pageUrl, String fallbackPoster) {
        String body = bodyHtml == null ? "" : bodyHtml;
        Result r = extract(html, pageUrl);
        if (r == null || !RssVideo.isHttp(r.url)) return body;
        String poster = r.poster != null && r.poster.length() > 0 ? r.poster : fallbackPoster;
        String card = RssVideo.cardHtml(r.url, poster, r.kind, r.label);
        if (card.length() == 0) return body;
        if (poster != null && poster.trim().length() > 0) {
            body = stripDuplicatePoster(body, poster);
        }
        return card + body;
    }

    /**
     * Drops leading cover figures whose image is the same picture as the video poster
     * (normalised URL comparison, query string ignored).
     */
    public static String stripDuplicatePoster(String bodyHtml, String posterUrl) {
        if (bodyHtml == null || bodyHtml.length() == 0) return "";
        if (posterUrl == null || posterUrl.trim().length() == 0) return bodyHtml;
        String key = RssVideo.normKey(posterUrl);
        if (key.length() == 0) return bodyHtml;
        try {
            Document doc = Jsoup.parseBodyFragment(bodyHtml);
            org.jsoup.nodes.Element body = doc.body();
            boolean changed = false;
            for (org.jsoup.nodes.Element fig : new ArrayList<org.jsoup.nodes.Element>(
                    body.select("figure.rss-cover, figure.rss-figure"))) {
                org.jsoup.nodes.Element img = fig.select("img").first();
                if (img == null) continue;
                if (!key.equals(RssVideo.normKey(img.attr("src")))) continue;
                fig.remove();
                changed = true;
            }
            return changed ? body.html() : bodyHtml;
        } catch (Throwable t) {
            return bodyHtml;
        }
    }

    /** Extracts the page's main video, or null when none is found. */
    public static Result extract(String html, String pageUrl) {
        if (html == null || html.trim().length() == 0) return null;
        String base = pageUrl == null ? "" : pageUrl;
        Document doc;
        try {
            doc = Jsoup.parse(html, base);
        } catch (Throwable t) {
            return null;
        }
        Result r = fromVideoElements(doc, base);
        if (r == null) r = fromDataAttrs(doc, base, false);
        if (r == null) r = fromJsonLd(doc, base);
        if (r == null) r = fromMeta(doc, base);
        if (r == null) r = fromIframes(doc, base);
        if (r == null) r = fromScripts(doc, base, false);
        if (r == null) r = fromScripts(doc, base, true);
        if (r == null) r = fromDataAttrs(doc, base, true);
        if (r == null) return null;
        return finish(doc, r, base);
    }

    // ------------------------------------------------------------------ <video> element

    private static Result fromVideoElements(Document doc, String base) {
        for (Element v : doc.select("video")) {
            String src = RssVideo.videoSource(v, base);
            if (src.length() == 0 || isJunkMedia(src)) continue;
            Result r = result(src, "direct", "视频", "");
            r.poster = RssVideo.absUrl(v.attr("poster").trim(), base);
            return r;
        }
        return null;
    }

    // ------------------------------------------------------------------ data-* attributes

    private static Result fromDataAttrs(Document doc, String base, boolean generic) {
        try {
            for (Element el : doc.getAllElements()) {
                if (el == null) continue;
                for (org.jsoup.nodes.Attribute a : el.attributes().asList()) {
                    String key = a.getKey();
                    if (key == null) continue;
                    String lk = key.toLowerCase(Locale.US);
                    if (!lk.startsWith("data-")) continue;
                    String val = a.getValue();
                    if (val == null || val.length() < 8) continue;
                    String low = val.toLowerCase(Locale.US);
                    if (!generic && !low.contains("mp4") && !low.contains("m3u8")
                            && !low.contains("mediafiles") && !low.contains("contenturl")
                            && !low.contains("playurl") && !low.contains("videourl")
                            && !low.contains("video_url") && !low.contains("videoinfo")
                            && !low.contains("video_info")) {
                        continue;
                    }
                    Result r = candidateFromText(val, base, generic);
                    if (r != null) return r;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // ------------------------------------------------------------------ JSON-LD VideoObject

    private static Result fromJsonLd(Document doc, String base) {
        Result best = null;
        int bestScore = 0;
        for (Element s : doc.select("script")) {
            String type = s.attr("type").toLowerCase(Locale.US);
            if (!type.contains("ld+json")) continue;
            String txt = s.data();
            if (txt == null) continue;
            txt = txt.trim();
            if (txt.startsWith("<!--")) txt = txt.substring(4);
            if (txt.endsWith("-->")) txt = txt.substring(0, txt.length() - 3);
            txt = txt.trim();
            if (txt.length() == 0) continue;
            try {
                Object root;
                if (txt.startsWith("[")) root = new JSONArray(txt);
                else root = new JSONObject(txt);
                List<JSONObject> vids = new ArrayList<JSONObject>();
                collectVideoObjects(root, vids);
                for (JSONObject vo : vids) {
                    Result r = fromVideoObject(vo, base);
                    if (r == null) continue;
                    int score = score(r.kind);
                    if (score > bestScore) {
                        best = r;
                        bestScore = score;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return best;
    }

    private static void collectVideoObjects(Object node, List<JSONObject> out) {
        if (node == null || out.size() >= 12) return;
        if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length() && out.size() < 12; i++) {
                collectVideoObjects(arr.opt(i), out);
            }
            return;
        }
        if (!(node instanceof JSONObject)) return;
        JSONObject obj = (JSONObject) node;
        if (isVideoObject(obj)) out.add(obj);
        Iterator<?> it = obj.keys();
        while (it.hasNext()) {
            String k = String.valueOf(it.next());
            Object v = obj.opt(k);
            if (v instanceof JSONObject || v instanceof JSONArray) {
                collectVideoObjects(v, out);
            }
        }
    }

    private static boolean isVideoObject(JSONObject obj) {
        Object type = obj.opt("@type");
        if (type != null) {
            if (type instanceof JSONArray) {
                JSONArray arr = (JSONArray) type;
                for (int i = 0; i < arr.length(); i++) {
                    String s = String.valueOf(arr.opt(i));
                    if (s.toLowerCase(Locale.US).contains("videoobject")) return true;
                }
            } else if (String.valueOf(type).toLowerCase(Locale.US).contains("videoobject")) {
                return true;
            }
        }
        return false;
    }

    private static Result fromVideoObject(JSONObject vo, String base) {
        String content = firstUrlField(vo, "contentUrl", "contentURL", "content_url");
        String embed = firstUrlField(vo, "embedUrl", "embedURL", "embed_url");
        Result best = null;
        int bestScore = 0;
        if (content.length() > 0) {
            Result r = resultFromUrl(content, base);
            if (r != null && score(r.kind) > bestScore) {
                best = r;
                bestScore = score(r.kind);
            }
        }
        if (embed.length() > 0) {
            Result r = resultFromUrl(embed, base);
            if (r != null && score(r.kind) > bestScore) {
                best = r;
                bestScore = score(r.kind);
            }
        }
        if (best == null) return null;
        String thumb = firstUrlField(vo, "thumbnailUrl", "thumbnailURL", "thumbnail_url");
        if (thumb.length() == 0) thumb = firstUrlField(vo, "image");
        best.poster = RssVideo.absUrl(thumb, base);
        return best;
    }

    private static String firstUrlField(JSONObject obj, String... keys) {
        if (obj == null) return "";
        for (String k : keys) {
            Object v = obj.opt(k);
            String s = urlFromJsonValue(v);
            if (s.length() > 0) return s;
        }
        return "";
    }

    private static String urlFromJsonValue(Object v) {
        if (v == null || v == JSONObject.NULL) return "";
        if (v instanceof String) return ((String) v).trim();
        if (v instanceof JSONArray) {
            JSONArray arr = (JSONArray) v;
            for (int i = 0; i < arr.length(); i++) {
                String s = urlFromJsonValue(arr.opt(i));
                if (s.length() > 0) return s;
            }
            return "";
        }
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            for (String k : new String[]{"url", "contentUrl", "@id", "href"}) {
                String s = urlFromJsonValue(o.opt(k));
                if (s.length() > 0) return s;
            }
        }
        return "";
    }

    // ------------------------------------------------------------------ og:video / twitter meta

    private static Result fromMeta(Document doc, String base) {
        String[] keys = {"og:video:secure_url", "og:video:url", "og:video", "twitter:player:stream",
                "twitter:player"};
        for (String key : keys) {
            for (Element m : doc.select("meta")) {
                String prop = m.attr("property");
                if (prop.length() == 0) prop = m.attr("name");
                if (!key.equalsIgnoreCase(prop.trim())) continue;
                String raw = m.attr("content").trim();
                if (raw.length() == 0) continue;
                Result r = resultFromUrl(raw, base);
                if (r != null) return r;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ known player iframes

    private static Result fromIframes(Document doc, String base) {
        for (Element f : doc.select("iframe[src]")) {
            String abs = RssVideo.absUrl(f.attr("src").trim(), base);
            if (!RssVideo.isHttp(abs)) continue;
            String[] info = RssVideo.embedInfo(abs);
            if (info != null) return result(info[0], "embed", info[1], "");
            if (RssVideo.isVideoPageUrl(abs)) return result(abs, "page", RssVideo.pageLabel(abs), "");
        }
        return null;
    }

    // ------------------------------------------------------------------ inline scripts

    private static Result fromScripts(Document doc, String base, boolean generic) {
        for (Element s : doc.select("script")) {
            String type = s.attr("type").toLowerCase(Locale.US);
            if (type.contains("ld+json")) continue;
            String txt = s.data();
            if (txt == null || txt.length() < 8 || txt.length() > 2000000) continue;
            if (!generic) {
                String low = txt.toLowerCase(Locale.US);
                if (!low.contains("mp4") && !low.contains("m3u8") && !low.contains("mediafiles")
                        && !low.contains("contenturl") && !low.contains("playurl")
                        && !low.contains("videourl") && !low.contains("video_url")) {
                    continue;
                }
            }
            Result r = candidateFromText(txt, base, generic);
            if (r != null) return r;
        }
        return null;
    }

    /**
     * Scans a JSON-ish text blob. When {@code generic} is false only explicit video keys
     * ({@code mediaFiles}, {@code contentUrl}, {@code playUrl}, ...) are accepted; when true a
     * quoted media URL is also accepted as a last resort.
     */
    public static Result candidateFromText(String text, String base, boolean generic) {
        if (text == null || text.length() < 8) return null;
        String t = text.replace("\\/", "/");
        String poster = posterFromText(t, base);

        // 1) multi-resolution map (IGN-style mediaFiles / video_url maps)
        Matcher mm = MEDIA_FILES.matcher(t);
        while (mm.find()) {
            String body = mm.group(1);
            Map<String, String> map = new HashMap<String, String>();
            Matcher pm = RES_PAIR.matcher(body);
            while (pm.find()) {
                String k = pm.group(1);
                String v = pm.group(2);
                if (k != null && v != null) map.put(k, v);
            }
            for (String k : MEDIA_ORDER) {
                String v = map.get(k);
                if (v == null) continue;
                Result r = directIfPlayable(v, base, poster);
                if (r != null) return r;
            }
            for (String v : map.values()) {
                Result r = directIfPlayable(v, base, poster);
                if (r != null) return r;
            }
        }

        // 2) explicit video URL keys
        Matcher km = KEY_URL.matcher(t);
        while (km.find()) {
            String raw = km.group(1);
            if (raw == null || raw.trim().length() == 0) continue;
            Result r = resultFromUrl(raw.replace("\\/", "/").trim(), base);
            if (r != null) {
                if (r.poster.length() == 0) r.poster = poster;
                return r;
            }
        }

        // 3) last resort: any quoted media file
        if (generic) {
            Matcher qm = QUOTED_MEDIA.matcher(t);
            while (qm.find()) {
                String raw = qm.group(1);
                if (raw == null) continue;
                Result r = directIfPlayable(raw.trim(), base, poster);
                if (r != null) return r;
            }
        }
        return null;
    }

    private static Result directIfPlayable(String raw, String base, String poster) {
        String abs = RssVideo.absUrl(raw, base);
        if (abs.length() == 0 || !RssVideo.isPlayable(abs, "") || isJunkMedia(abs)) return null;
        return result(abs, "direct", "视频", poster);
    }

    /** Classifies a raw URL (direct media / known embed player / known video page). */
    private static Result resultFromUrl(String raw, String base) {
        String abs = RssVideo.absUrl(raw, base);
        if (!RssVideo.isHttp(abs) || isJunkMedia(abs)) return null;
        if (RssVideo.isPlayable(abs, "")) return result(abs, "direct", "视频", "");
        String[] info = RssVideo.embedInfo(abs);
        if (info != null) return result(info[0], "embed", info[1], "");
        if (RssVideo.isVideoPageUrl(abs)) return result(abs, "page", RssVideo.pageLabel(abs), "");
        return null;
    }

    private static String posterFromText(String t, String base) {
        try {
            Matcher m = POSTER_KEY.matcher(t);
            while (m.find()) {
                String raw = m.group(1);
                if (raw == null) continue;
                String v = raw.replace("\\/", "/").trim();
                if (v.startsWith("data:") || v.startsWith("blob:")) continue;
                String abs = RssVideo.absUrl(v, base);
                if (RssVideo.isHttp(abs)) return abs;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static Result finish(Document doc, Result r, String base) {
        if (r == null) return null;
        if (r.poster == null || r.poster.length() == 0) {
            r.poster = metaImage(doc, base);
        }
        if (r.kind == null || r.kind.length() == 0) r.kind = "direct";
        if (r.label == null || r.label.length() == 0) r.label = "视频";
        return r;
    }

    private static String metaImage(Document doc, String base) {
        for (String key : new String[]{"og:image", "twitter:image", "og:image:secure_url"}) {
            for (Element m : doc.select("meta")) {
                String prop = m.attr("property");
                if (prop.length() == 0) prop = m.attr("name");
                if (!key.equalsIgnoreCase(prop.trim())) continue;
                String abs = RssVideo.absUrl(m.attr("content").trim(), base);
                if (RssVideo.isHttp(abs)) return abs;
            }
        }
        return "";
    }

    private static Result result(String url, String kind, String label, String poster) {
        Result r = new Result();
        r.url = url == null ? "" : url;
        r.kind = kind == null ? "direct" : kind;
        r.label = label == null || label.length() == 0 ? "视频" : label;
        r.poster = poster == null ? "" : poster;
        return r;
    }

    private static int score(String kind) {
        if ("direct".equals(kind)) return 3;
        if ("embed".equals(kind)) return 2;
        return 1;
    }

    /** Filters obvious ad/tracker/placeholder media URLs picked up from page scripts. */
    public static boolean isJunkMedia(String url) {
        if (url == null) return true;
        String l = url.toLowerCase(Locale.US);
        if (l.startsWith("data:") || l.startsWith("blob:") || l.startsWith("javascript:")) return true;
        return l.contains("doubleclick") || l.contains("googlesyndication")
                || l.contains("adservice") || l.contains("adsystem")
                || l.contains("scorecardresearch") || l.contains("google-analytics")
                || l.contains("facebook.com/tr") || l.contains("placeholder")
                || l.contains("/blank.mp4") || l.contains("/empty.mp4");
    }
}
