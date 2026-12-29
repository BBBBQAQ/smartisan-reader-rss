package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/** Network helpers: HTTP fetch with redirects/gzip/charset detection, feed discovery, article extraction. */
public class RssFetcher {

    public static final String UA = "Mozilla/5.0 (Linux; Android 11; Smartisan) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/90.0.4430.91 Mobile Safari/537.36 ReaderRSS/1.0";

    /**
     * v7.2al: desktop browser UA used for article pages. Some article hosts (post.smzdm.com) answer
     * mobile UAs with an anti-bot probe script instead of the page, while desktop UAs get the article.
     */
    public static final String DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 20000;
    private static final int MAX_BYTES = 6 * 1024 * 1024;

    public static class FetchException extends Exception {
        public FetchException(String msg) {
            super(msg);
        }
    }

    public static class Response {
        public byte[] data;
        public String contentType;
        public String finalUrl;
        /** v5.5.6: validators echoed by the server (null when absent). */
        public String etag;
        public String lastModified;
        /** v5.5.6: true when the server answered 304 Not Modified (data is null). */
        public boolean notModified;
    }

    public static String normalizeUrl(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.length() == 0) return null;
        if (s.startsWith("feed://")) s = "http://" + s.substring(7);
        else if (s.startsWith("feed:http")) s = s.substring(5);
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "http://" + s;
        }
        return s;
    }

    /**
     * v7.2al: repairs malformed absolute URLs seen in the wild: a doubled scheme
     * ("https:https://img...") or a page path glued in front of an absolute image URL
     * ("https://www.jiemian.com/article/https://img..."). Other URLs are returned as-is.
     */
    public static String repairUrl(String url) {
        if (url == null) return null;
        String r = url.trim();
        while (r.matches("(?i)^https?:https?://.*")) r = r.substring(r.indexOf(':') + 1);
        r = r.replaceFirst("(?i)^https?://(?:www\\.)?jiemian\\.com/article/(https?://.*)$", "$1");
        return r;
    }

    public static String resolve(String base, String rel) {
        if (rel == null) return null;
        String r = repairUrl(rel);
        if (r.length() == 0) return base;
        if (r.startsWith("http://") || r.startsWith("https://")) return r;
        if (r.startsWith("//")) {
            try {
                URL u = new URL(base);
                return u.getProtocol() + ":" + r;
            } catch (Exception e) {
                return "https:" + r;
            }
        }
        try {
            return new URL(new URL(base), r).toString();
        } catch (Exception e) {
            return r;
        }
    }

    public static Response fetch(String url) throws FetchException {
        return fetch(url, null, null);
    }

    /**
     * v5.5.6: conditional GET. With no validators this behaves exactly like {@link #fetch(String)}.
     * When the server answers 304 Not Modified it is not an error: a Response with
     * {@code notModified = true} and no body is returned. Validators only go with the first
     * request; after a redirect they are dropped (they belong to the original URL).
     */
    public static Response fetch(String url, String etag, String lastModified) throws FetchException {
        return fetchInternal(url, etag, lastModified, CONNECT_TIMEOUT, READ_TIMEOUT, 0L, null, null);
    }

    /**
     * v5.6.12: bounded fetch for secondary work such as pulling the original article page when a
     * feed only carries a short excerpt. Shorter socket timeouts plus an overall deadline keep a
     * slow host from holding a background thread (or an old blocking caller) for tens of seconds.
     */
    public static Response fetchQuick(String url) throws FetchException {
        return fetchInternal(url, null, null, 6000, 8000, 12000L, null, null);
    }

    /**
     * v5.6.13: bounded GET for public JSON:API endpoints that reject the generic feed Accept
     * header (gcores requires {@code application/vnd.api+json}). Same deadline model as
     * {@link #fetchQuick(String)}.
     */
    public static Response fetchApi(String url) throws FetchException {
        return fetchInternal(url, null, null, 8000, 12000, 15000L, "application/vnd.api+json", null);
    }

    /**
     * v5.6.27: bounded GET for plain JSON endpoints (GitHub REST API rejects the JSON:API
     * Accept header with 415). Same deadline model as {@link #fetchQuick(String)}.
     */
    public static Response fetchJson(String url) throws FetchException {
        return fetchInternal(url, null, null, 8000, 12000, 15000L, "application/json", null);
    }

    /**
     * v7.2al: bounded GET for an article page with a desktop browser UA and HTML Accept header.
     * Used when the feed only carries an excerpt and generic extraction is required.
     */
    public static Response fetchPage(String url) throws FetchException {
        return fetchInternal(url, null, null, 8000, 12000, 15000L,
                "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8", DESKTOP_UA);
    }

    private static Response fetchInternal(String url, String etag, String lastModified,
                                          int connectTimeout, int readTimeout, long totalTimeoutMs,
                                          String accept, String ua) throws FetchException {
        String current = normalizeUrl(url);
        if (current == null) throw new FetchException("empty url");
        boolean conditional = (etag != null && etag.length() > 0) || (lastModified != null && lastModified.length() > 0);
        long deadline = totalTimeoutMs > 0 ? System.currentTimeMillis() + totalTimeoutMs : 0L;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = null;
            try {
                if (deadline > 0 && System.currentTimeMillis() > deadline) throw new FetchException("timeout");
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(connectTimeout);
                conn.setReadTimeout(readTimeout);
                conn.setRequestProperty("User-Agent", ua != null && ua.length() > 0 ? ua : UA);
                conn.setRequestProperty("Accept", accept != null && accept.length() > 0 ? accept
                        : "application/rss+xml, application/atom+xml, application/xml, text/xml, text/html, */*");
                conn.setRequestProperty("Accept-Encoding", "gzip");
                if (conditional) {
                    if (etag != null && etag.length() > 0) conn.setRequestProperty("If-None-Match", etag);
                    if (lastModified != null && lastModified.length() > 0) conn.setRequestProperty("If-Modified-Since", lastModified);
                }
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.length() == 0) throw new FetchException("HTTP " + code);
                    current = resolve(current, loc);
                    conditional = false;
                    continue;
                }
                if (code == 304) {
                    Response r = new Response();
                    r.notModified = true;
                    r.finalUrl = current;
                    r.etag = conn.getHeaderField("ETag");
                    r.lastModified = conn.getHeaderField("Last-Modified");
                    return r;
                }
                if (code < 200 || code >= 300) throw new FetchException("HTTP " + code);
                InputStream in = conn.getInputStream();
                if ("gzip".equalsIgnoreCase(conn.getContentEncoding())) {
                    in = new GZIPInputStream(in);
                }
                Response r = new Response();
                r.data = readAll(in, MAX_BYTES, deadline);
                r.contentType = conn.getContentType();
                r.finalUrl = current;
                r.etag = conn.getHeaderField("ETag");
                r.lastModified = conn.getHeaderField("Last-Modified");
                return r;
            } catch (FetchException e) {
                throw e;
            } catch (Exception e) {
                String m = e.getMessage();
                throw new FetchException(e.getClass().getSimpleName() + (m == null ? "" : ": " + m));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new FetchException("too many redirects");
    }

    public static byte[] fetchBytes(String url, int maxBytes) throws FetchException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(normalizeUrl(url)).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "image/*,*/*");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new FetchException("HTTP " + code);
            InputStream in = conn.getInputStream();
            if ("gzip".equalsIgnoreCase(conn.getContentEncoding())) in = new GZIPInputStream(in);
            return readAll(in, maxBytes);
        } catch (FetchException e) {
            throw e;
        } catch (Exception e) {
            throw new FetchException(e.getClass().getSimpleName());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream in, int maxBytes) throws Exception {
        return readAll(in, maxBytes, 0L);
    }

    private static byte[] readAll(InputStream in, int maxBytes, long deadline) throws Exception {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                total += n;
                if (total >= maxBytes) break;
                if (deadline > 0 && System.currentTimeMillis() > deadline) {
                    throw new FetchException("timeout");
                }
            }
            return bos.toByteArray();
        } finally {
            try {
                in.close();
            } catch (Exception ignored) {
            }
        }
    }

    public static String decode(byte[] data, String contentType) {
        if (data == null) return "";
        String cs = null;
        if (contentType != null) {
            Matcher m = Pattern.compile("charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", Pattern.CASE_INSENSITIVE).matcher(contentType);
            if (m.find()) cs = m.group(1);
        }
        if (cs == null) {
            int n = Math.min(data.length, 4096);
            String head = new String(data, 0, n, Charset.forName("ISO-8859-1"));
            Matcher m = Pattern.compile("<\\?xml[^>]*encoding\\s*=\\s*[\"']([A-Za-z0-9_\\-]+)[\"']", Pattern.CASE_INSENSITIVE).matcher(head);
            if (m.find()) cs = m.group(1);
            if (cs == null) {
                m = Pattern.compile("<meta[^>]*charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", Pattern.CASE_INSENSITIVE).matcher(head);
                if (m.find()) cs = m.group(1);
            }
        }
        if (cs == null) cs = "UTF-8";
        String text;
        try {
            text = new String(data, Charset.forName(cs));
        } catch (Exception e) {
            try {
                text = new String(data, "UTF-8");
            } catch (Exception e2) {
                text = "";
            }
        }
        if (text.length() > 0 && text.charAt(0) == '\uFEFF') text = text.substring(1);
        return text;
    }

    /** Finds a feed URL advertised by an HTML page (link rel=alternate). */
    public static String findAlternate(String html, String baseUrl) {
        try {
            Document doc = Jsoup.parse(html, baseUrl);
            String fallback = null;
            for (Element l : doc.getElementsByTag("link")) {
                String rel = l.attr("rel").toLowerCase(Locale.US);
                String type = l.attr("type").toLowerCase(Locale.US);
                String href = l.attr("href");
                if (href == null || href.length() == 0) continue;
                if (!rel.contains("alternate")) continue;
                String abs = resolve(baseUrl, href);
                if (type.contains("rss") || type.contains("atom")) return abs;
                if (type.contains("xml") && fallback == null) fallback = abs;
                String low = abs.toLowerCase(Locale.US);
                if (fallback == null && (low.matches(".*\\.(xml|rss|atom)(\\?.*)?$") || low.contains("/feed") || low.contains("/rss"))) {
                    fallback = abs;
                }
            }
            if (fallback == null) {
                for (Element a : doc.getElementsByTag("a")) {
                    String href = a.attr("href");
                    if (href == null || href.length() == 0) continue;
                    String low = href.toLowerCase(Locale.US);
                    if (low.endsWith(".xml") || low.endsWith(".rss") || low.endsWith("/feed") || low.endsWith("/rss")
                            || low.contains("feed.xml") || low.contains("rss.xml") || low.contains("atom.xml")) {
                        fallback = resolve(baseUrl, href);
                        break;
                    }
                }
            }
            return fallback;
        } catch (Exception e) {
            return null;
        }
    }

    /** Candidate feed locations for a site origin. */
    public static List<String> probeCandidates(String pageUrl) {
        List<String> out = new ArrayList<>();
        try {
            URL u = new URL(pageUrl);
            String origin = u.getProtocol() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
            out.add(origin + "/feed");
            out.add(origin + "/rss.xml");
            out.add(origin + "/atom.xml");
            out.add(origin + "/feed.xml");
            out.add(origin + "/index.xml");
            out.add(origin + "/rss");
            out.add(origin + "/feeds/posts/default?alt=rss");
        } catch (Exception ignored) {
        }
        return out;
    }

    // ------------------------------------------------------------------ v7.0 universal article extraction
    // 50-feed survey (zh/en, tech/news/business/science/culture/food/health):
    // 1) summary-only feeds (BBC/NYT/NPR/CNBC/Verge/...) need a full-text fetch; their pages
    //    carry JSON-LD, og:image, og:description and meta author that the old extractor ignored;
    // 2) page chrome (share, related, newsletter, comments, promo cards, author bio) often sits
    //    inside or around the best container and was kept as article text;
    // 3) the cover image usually lives outside the body container and was lost.
    // The extractor now pre-cleans chrome, scores semantic containers (incl. JSON-LD
    // articleBody), then prepends canonical header roles: subtitle, byline, cover.

    private static final Pattern EX_NOISE_RE = Pattern.compile(
            "(?i)(share|social|related|recommend|comment|comments|disqus|newsletter|subscribe|signup|sign-up"
                    + "|promo|promotion|advert|advertisement|sponsor|sponsored|breadcrumb|breadcrumbs|sidebar|widget"
                    + "|paywall|regwall|outbrain|taboola|trending|popular|author-bio|bio-box|post-tags|article-tags"
                    + "|tag-list|read-more|readmore|more-stories|more-articles|next-post|prev-post|post-nav|pagination"
                    + "|toolbar|cookie|consent|site-footer|site-header|site-nav|main-nav|top-nav|navbar|navigation"
                    + "|promoheadline|promocontent|promoswitch|relatedstory|relatedarticle|newsletterform|sociallinks"
                    + "|sharebutton|commentlist|commentsbutton|collapsedcomments|nextpost|prevpost|multisubscribe"
                    + "|newsletter__|authorcard|authorbox|aboutauthor"
                    + "|(^|[_-])(header|footer|nav|menu|topbar|topnav|subnav|bottomnav)($|[_-])"
                    + "|rm_nav|rm_footer|rm_header|rm_download|rm_relevant|nav_more|openapp|opendiv|skip"
                    + "|summary-title|summary-content|summary-paragraph|ai-summary|copyright|legal|disclaimer"
                    + "|site-info|footer-info|font_size|change_font|bigger_font|smaller_font|fontsize|font-size|readtime|read-time|timestamp|publish-time|published-time|article-date|post-date|entry-date)");
    private static final Pattern EX_CONTENT_RE = Pattern.compile(
            "(?i)(article[-_]?body|article[-_]?content|article__body|article__content|entry[-_]?content|post[-_]?content"
                    + "|post[-_]?body|post[-_]?entry|story[-_]?body|story[-_]?content|rich_media_content"
                    + "|articlepage_content|article__main__content|article-body-component|content[-_]?body"
                    + "|single[-_]?content|article[-_]?text|article[-_]?main|news[-_]?article|detail[-_]?content"
                    + "|detail[-_]?body|article_content|content__body|single-content__body__content"
                    + "|wp-block-post-content|article__main|article-content__body|story-body__inner)");
    private static final Pattern EX_CONTENT_TAGS = Pattern.compile(
            "(?i)(entry-content|post-content|article-content|article-body|article__body|article__content"
                    + "|story-body|rich_media_content|articlepage_content|article__main__content|content-body"
                    + "|post-body|single-content|article-text|article-main|article__main|article-body-component)");

    private static class ArticleMeta {
        String headline = "";
        String description = "";
        String image = "";
        String author = "";
        String articleBody = "";
        String date = "";
    }

    /** v7.0: true when a class/id token names page chrome that is never article body. */
    private static boolean isChromeClass(String cls, String id) {
        String s = ((cls == null ? "" : cls) + " " + (id == null ? "" : id)).toLowerCase(Locale.US).trim();
        if (s.length() == 0) return false;
        for (String tok : s.split("\\s+")) {
            if (tok.length() == 0) continue;
            if (EX_CONTENT_TAGS.matcher(tok).find()) continue;
            if (EX_NOISE_RE.matcher(tok).find()) return true;
        }
        return false;
    }

    private static final Pattern EX_STRONG_NOISE_RE = Pattern.compile(
            "(?i)(comment|comments|disqus|related|recommend|newsletter|subscribe|signup|sign-up|promo|promotion"
                    + "|advert|advertisement|sponsor|sponsored|breadcrumb|breadcrumbs|sidebar|widget|paywall|regwall"
                    + "|outbrain|taboola|trending|popular|author-bio|bio-box|post-tags|article-tags|tag-list"
                    + "|read-more|readmore|more-stories|more-articles|next-post|prev-post|post-nav|pagination"
                    + "|share|social|toolbar|cookie|consent|site-footer|site-header|site-nav|main-nav|top-nav"
                    + "|promoheadline|promocontent|promoswitch|relatedstory|relatedarticle|newsletterform|sociallinks"
                    + "|sharebutton|commentlist|commentsbutton|collapsedcomments|nextpost|prevpost|multisubscribe"
                    + "|newsletter__|authorcard|authorbox|aboutauthor"
                    + "|(^|[_-])(header|footer|nav|menu|topbar|topnav|subnav|bottomnav)($|[_-])"
                    + "|rm_nav|rm_footer|rm_header|rm_download|rm_relevant|nav_more|openapp|opendiv|skip"
                    + "|summary-title|summary-content|summary-paragraph|ai-summary|copyright|legal|disclaimer"
                    + "|site-info|footer-info|font_size|change_font|bigger_font|smaller_font|fontsize|font-size|readtime|read-time|timestamp|publish-time|published-time|article-date|post-date|entry-date)");

    private static boolean isChromeTag(String tag) {
        return tag.equals("div") || tag.equals("section") || tag.equals("aside") || tag.equals("nav")
                || tag.equals("footer") || tag.equals("header") || tag.equals("ul") || tag.equals("ol")
                || tag.equals("form");
    }

    /** True when the element itself or a descendant is the semantic article body container. */
    private static boolean containsArticleBody(Element e) {
        if (e == null) return false;
        if (e.hasAttr("itemprop") && "articleBody".equalsIgnoreCase(e.attr("itemprop"))) return true;
        if (EX_CONTENT_RE.matcher(e.attr("class")).find()) return true;
        return e.select("[itemprop=articleBody], [class*=entry-content], [class*=article-body], [class*=article-content], [class*=post-content], [class*=story-body], [class*=articlePage_content], [class*=article__body], [class*=article__content]").size() > 0;
    }

    private static boolean isStrongNoise(Element e) {
        String s = (e.attr("class") + " " + e.attr("id")).toLowerCase(Locale.US).trim();
        if (s.length() == 0) return false;
        for (String tok : s.split("\\s+")) {
            if (tok.length() == 0) continue;
            if (EX_CONTENT_TAGS.matcher(tok).find()) continue;
            if (EX_STRONG_NOISE_RE.matcher(tok).find()) return true;
        }
        return false;
    }

    /** v7.0: data-* / aria hooks that name page chrome (recommendations, byline block, share...). */
    private static final Pattern ATTR_NOISE_RE = Pattern.compile(
            "(?i)(recommend|related|byline|share|social|comment|newsletter|promo|advert|sidebar|most-read|popular|trending|outbrain|taboola|skip|footer|header|nav|menu)");
    private static final Pattern CREDIT_LINE_RE = Pattern.compile(
            "(?i)^(?:圖像來源|圖片來源|图片来源|图像来源|圖片説明|图片说明|image source|image caption|photo source|photo credit|credit|getty images|reuters|afp|shutterstock|版權所有|copyright|©)");
    private static final Pattern CREDIT_CLASS_RE = Pattern.compile(
            "(?i)(copyright|credit|image-source|photo-source|source-note)");
    private static final Pattern META_TIME_RE = Pattern.compile(
            "(?i)^(?:published|updated|posted|last\\s+updated|發表於|发布于|更新于|更新於)\\s*[:：]?\\s*\\d"
                    + "|^(?:閱讀時間|阅读时间|read\\s+time)\\b"
                    + "|^\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?(?:\\s+\\d{1,2}:\\d{2}(?::\\d{2})?)?(?:\\s*[|｜]?\\s*来源[:：].{0,30})?$"
                    + "|^\\d{4}年\\d{1,2}月\\d{1,2}日\\s*\\d{1,2}:\\d{2}\\s*来源[:：].{0,30}$"
                    + "|^来源[:：]\\s*\\S.{0,30}$");

    private static boolean isAttrNoise(Element e, boolean includeByline) {
        if (e == null) return false;
        String[] names = new String[]{"data-testid", "data-e2e", "data-component", "data-module",
                "data-type", "aria-labelledby", "aria-label"};
        for (String n : names) {
            String v = e.attr(n).toLowerCase(Locale.US);
            if (v.length() == 0) continue;
            if (!includeByline && v.contains("byline")) continue;
            if (ATTR_NOISE_RE.matcher(v).find()) return true;
        }
        return false;
    }

    private static boolean isMetaTimeLine(Element e) {
        if (e == null) return false;
        String tag = e.tagName().toLowerCase(Locale.US);
        if (!(tag.equals("p") || tag.equals("span") || tag.equals("div") || tag.equals("time") || tag.equals("small"))) return false;
        if (e.select("img,video,iframe,table,figure").size() > 0) return false;
        String t = e.text().replace('\u00a0', ' ').replace('\u3000', ' ').replaceAll("\\s+", " ").trim();
        if (t.length() == 0 || t.length() > 80) return false;
        if (tag.equals("time") && t.length() <= 40) return true;
        return META_TIME_RE.matcher(t).find();
    }

    private static boolean isCreditLine(Element e) {
        if (e == null) return false;
        String tag = e.tagName().toLowerCase(Locale.US);
        if (!(tag.equals("p") || tag.equals("span") || tag.equals("div") || tag.equals("small"))) return false;
        if (e.select("img,video,iframe,table,figure").size() > 0) return false;
        String t = e.text().replace('\u00a0', ' ').trim();
        if (t.length() == 0 || t.length() > 100) return false;
        if (CREDIT_LINE_RE.matcher(t).find()) return true;
        String cls = e.attr("class");
        return cls.length() > 0 && CREDIT_CLASS_RE.matcher(cls).find();
    }

    /** Removes obvious page chrome before container scoring so newsletter/share/related blocks do not win. */
    private static void removeChrome(Document doc) {
        for (Element e : new ArrayList<Element>(doc.getAllElements())) {
            if (e == null || e.parent() == null) continue;
            String tag = e.tagName().toLowerCase(Locale.US);
            if (tag.equals("article") || tag.equals("main") || tag.equals("body") || tag.equals("html")) continue;
            if (!isChromeTag(tag)) continue;
            if (tag.equals("form")) { e.remove(); continue; }
            if (!isChromeClass(e.attr("class"), e.attr("id")) && !isAttrNoise(e, false)) continue;
            // never remove a wrapper that carries the article body container itself
            if (containsArticleBody(e)) continue;
            if (isStrongNoise(e)) { e.remove(); continue; }
            String t = e.text().replace('\u00a0', ' ').trim();
            // keep a long mixed container (some layouts put the article inside a shared wrapper)
            int longP = 0;
            for (Element p : e.select("p")) if (p.text().trim().length() >= 80) longP++;
            if (longP >= 3 && t.length() >= 600) continue;
            e.remove();
        }
    }

    private static void collectLd(Object o, ArticleMeta m, int depth) {
        if (o == null || depth > 6) return;
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) collectLd(a.opt(i), m, depth + 1);
            return;
        }
        if (!(o instanceof JSONObject)) return;
        JSONObject j = (JSONObject) o;
        String type = "";
        Object t = j.opt("@type");
        if (t instanceof JSONArray) {
            JSONArray ta = (JSONArray) t;
            for (int i = 0; i < ta.length(); i++) type += " " + ta.optString(i);
        } else if (t != null) type = String.valueOf(t);
        boolean article = type.contains("Article") || type.contains("BlogPosting") || type.contains("ReportageNewsArticle")
                || type.contains("NewsArticle") || type.contains("Blog");
        if (article) {
            if (m.headline.length() == 0) m.headline = cleanLdText(j.optString("headline", j.optString("name", "")));
            if (m.description.length() == 0) m.description = cleanLdText(j.optString("description", ""));
            if (m.image.length() == 0) m.image = ldImage(j.opt("image"));
            if (m.author.length() == 0) m.author = ldAuthor(j.opt("author"));
            if (m.date.length() == 0) m.date = j.optString("datePublished", "");
            if (m.articleBody.length() == 0) {
                String ab = j.optString("articleBody", "");
                if (ab != null && ab.trim().length() > 0) m.articleBody = ab;
            }
        }
        if (j.has("@graph")) collectLd(j.opt("@graph"), m, depth + 1);
        if (j.has("mainEntity")) collectLd(j.opt("mainEntity"), m, depth + 1);
    }

    private static String cleanLdText(String s) {
        if (s == null) return "";
        String t = Jsoup.parse(s).text().replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        return t;
    }

    private static String ldImage(Object o) {
        if (o == null) return "";
        if (o instanceof String) return ((String) o).trim();
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) {
                String u = ldImage(a.opt(i));
                if (u.length() > 0) return u;
            }
        }
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            String u = j.optString("url", "");
            if (u.length() == 0) u = j.optString("contentUrl", "");
            return u == null ? "" : u.trim();
        }
        return "";
    }

    private static String ldAuthor(Object o) {
        if (o == null) return "";
        if (o instanceof String) return cleanLdText((String) o);
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < a.length(); i++) {
                String n = ldAuthor(a.opt(i));
                if (n.length() == 0) continue;
                if (sb.length() > 0) sb.append(", ");
                sb.append(n);
            }
            return sb.toString();
        }
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            String n = j.optString("name", "");
            if (n.length() == 0) n = j.optString("alternateName", "");
            return cleanLdText(n);
        }
        return "";
    }

    private static void readMeta(Document doc, ArticleMeta m) {
        for (Element s : doc.select("script[type=application/ld+json]")) {
            String raw = s.data() == null ? "" : s.data().trim();
            if (raw.length() == 0) continue;
            try {
                collectLd(new JSONTokener(raw).nextValue(), m, 0);
            } catch (Throwable ignored) {
            }
        }
        if (m.image.length() == 0) {
            m.image = attr(doc, "meta[property=og:image]");
            if (m.image.length() == 0) m.image = attr(doc, "meta[property=og:image:url]");
            if (m.image.length() == 0) m.image = attr(doc, "meta[name=twitter:image]");
            if (m.image.length() == 0) m.image = attr(doc, "meta[name=twitter:image:src]");
            if (m.image.length() == 0) m.image = attr(doc, "link[rel=image_src]");
        }
        if (m.description.length() == 0) {
            m.description = attr(doc, "meta[property=og:description]");
            if (m.description.length() == 0) m.description = attr(doc, "meta[name=description]");
            if (m.description.length() == 0) m.description = attr(doc, "meta[name=twitter:description]");
            m.description = cleanLdText(m.description);
        }
        if (m.author.length() == 0) {
            m.author = attr(doc, "meta[name=author]");
            if (m.author.length() == 0) m.author = attr(doc, "meta[property=article:author]");
            if (m.author.length() == 0) m.author = attr(doc, "meta[name=twitter:creator]");
            if (m.author.length() == 0) {
                Element ra = doc.select("[rel=author]").first();
                if (ra != null) m.author = ra.text();
            }
            m.author = cleanAuthorName(m.author);
        }
        if (m.headline.length() == 0) m.headline = attr(doc, "meta[property=og:title]");
    }

    private static String attr(Document doc, String sel) {
        Element e = doc.select(sel).first();
        if (e == null) return "";
        String v = e.attr("content");
        if (v == null || v.trim().length() == 0) v = e.attr("href");
        return v == null ? "" : v.trim();
    }

    /** v7.0: strips "By ", "Written by", "文｜", "作者：" wrappers down to the bare author name. */
    private static String cleanAuthorName(String s) {
        if (s == null) return "";
        String t = s.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        if (t.length() == 0) return "";
        t = t.replaceAll("(?i)^(written|posted|words|edited)?\\s*by\\s+", "");
        t = t.replaceAll("^(文|作者|撰文|记者|编辑|责编|编译|author)\\s*[|｜:：/／]\\s*", "");
        t = t.replaceAll("\\s*[|｜·•]\\s*(?:\\d{4}[-/.年].*)$", "").trim();
        t = t.replaceAll("^@", "");
        t = t.replaceAll("(?i)\\s*(说|说：|说:|says|said|wrote|回复|reply|评论|comment)\\s*[:：]?\\s*$", "").trim();
        if (t.length() > 80) t = t.substring(0, 80).trim();
        if (t.matches("[\\d\\s\\-]+")) return "";
        return t;
    }

    /** v7.0: fallback author lookup inside the chosen article body, never inside comments. */
    private static String findAuthor(Element best, Document doc) {
        String[] sels = new String[]{
                "[itemprop=author] [itemprop=name]", "[itemprop=author]", "[rel=author]",
                "[data-testid*=byline] [class*=Contributor_author]", "[class*=Contributor_author]",
                "[data-testid*=byline] [class*=author]", "[class*=byline] [class*=author]",
                ".author .fn", ".vcard .fn", ".entry-author .fn", ".author-name", ".author__name",
                ".byline__name", ".byline-name", ".bylines__byline", ".byline", "[class*=byline]",
                "[class*=author-name]", "[class*=authorName]"
        };
        Element root = best != null ? best : doc;
        for (String sel : sels) {
            for (Element e : root.select(sel)) {
                if (inComments(e)) continue;
                String t = e.text().replace('\u00a0', ' ').trim();
                if (t.length() < 2 || t.length() > 80) continue;
                String low = t.toLowerCase(Locale.US);
                if (low.contains("reply") || low.contains("回复") || low.contains("comment") || low.contains("评论")
                        || low.contains("说：") || low.contains("说:")) continue;
                if (e.select("img").size() > 0 && t.length() < 2) continue;
                String clean = cleanAuthorName(t);
                if (clean.length() >= 2 && clean.length() <= 60) return clean;
            }
        }
        // text pattern "作者：Name" / "By Name" in the first few blocks
        if (best != null) {
            int n = 0;
            for (Element p : best.select("p, div, span")) {
                if (++n > 40) break;
                String t = p.text().replace('\u00a0', ' ').trim();
                if (t.length() < 4 || t.length() > 60 || inComments(p)) continue;
                if (t.matches("(?i)^(作者|撰文|文|by|written by|posted by)\\s*[|｜:：/／]?\\s*[^\\s].{1,40}$")) {
                    String clean = cleanAuthorName(t);
                    if (clean.length() >= 2 && clean.length() <= 50) return clean;
                }
            }
        }
        return "";
    }

    private static boolean inComments(Element e) {
        Element p = e;
        int guard = 0;
        while (p != null && guard++ < 12) {
            String s = (p.attr("class") + " " + p.attr("id")).toLowerCase(Locale.US);
            if (s.contains("comment") || s.contains("disqus")) return true;
            p = p.parent();
        }
        return false;
    }

    private static String metaImageUrl(String raw, String baseUrl) {
        if (raw == null) return "";
        String u = raw.trim();
        if (u.length() == 0) return "";
        if (u.startsWith("//")) u = "https:" + u;
        if (u.startsWith("http://") || u.startsWith("https://")) return u;
        try {
            return new java.net.URL(new java.net.URL(baseUrl), u).toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean htmlHasImage(String html, String url) {
        if (html == null || url == null || url.length() == 0) return false;
        String key = url.replaceAll("^https?://", "").split("\\?")[0];
        return html.contains(url) || (key.length() > 8 && html.contains(key));
    }

    private static boolean htmlHasText(String html, String text) {
        if (html == null || text == null || text.trim().length() == 0) return false;
        String plain = Jsoup.parse(html).text().replace('\u00a0', ' ').replaceAll("\\s+", "");
        String t = text.replace('\u00a0', ' ').replaceAll("\\s+", "");
        if (t.length() == 0) return false;
        if (plain.contains(t)) return true;
        int n = Math.min(t.length(), 36);
        return n >= 12 && plain.contains(t.substring(0, n));
    }

    /** v7.0: cleans chrome inside the chosen body container, keeps prose/images/tables/code. */
    private static void cleanBodyChrome(Element best) {
        if (best == null) return;
        for (Element e : new ArrayList<Element>(best.getAllElements())) {
            if (e == best || e.parent() == null) continue;
            String tag = e.tagName().toLowerCase(Locale.US);
            if (tag.equals("form")) { e.remove(); continue; }
            if (isAttrNoise(e, true)) {
                if (!containsArticleBody(e)) { e.remove(); continue; }
            }
            if (isCreditLine(e) || isMetaTimeLine(e)) { e.remove(); continue; }
            // share/social/font-size widgets can be any inline tag (em/i/span/p), not only blocks
            String ecls = e.attr("class");
            if (ecls.length() > 0 && !containsArticleBody(e) && EX_STRONG_NOISE_RE.matcher(ecls.toLowerCase(Locale.US)).find()) {
                String et = e.text().replace('\u00a0', ' ').trim();
                if (et.length() <= 120 && e.select("table,pre,blockquote,figure").isEmpty()) { e.remove(); continue; }
            }
            if (!isChromeTag(tag)) continue;
            if (!isChromeClass(e.attr("class"), e.attr("id"))) continue;
            if (containsArticleBody(e)) continue;
            if (isStrongNoise(e)) { e.remove(); continue; }
            String t = e.text().replace('\u00a0', ' ').trim();
            int longP = 0;
            for (Element p : e.select("p")) if (p.text().trim().length() >= 80) longP++;
            if (longP >= 3 && t.length() >= 600) continue;
            if (t.length() > 400) continue;
            e.remove();
        }
        // link-heavy navigation / menu lists that survived class-based cleaning
        for (Element e : new ArrayList<Element>(best.select("ul,ol,div,section"))) {
            if (e == best || e.parent() == null) continue;
            String tag = e.tagName().toLowerCase(Locale.US);
            boolean list = tag.equals("ul") || tag.equals("ol");
            int longP = 0;
            for (Element p : e.select("p")) if (p.text().trim().length() >= 60) longP++;
            if (!list && longP >= 2) continue;
            int links = e.select("a").size();
            if (links < 5) continue;
            String t = e.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 1800) continue;
            int linkLen = 0;
            for (Element a : e.select("a")) linkLen += a.text().length();
            if (linkLen >= t.length() * 0.55) { e.remove(); continue; }
            // list of linked headlines with short snippets/dates (related-news widget)
            if (list && links >= 6) {
                if (longP == 0 && t.length() <= links * 60) e.remove();
            }
        }
    }

    private static Element ldBodyElement(String articleBody, String baseUrl) {
        if (articleBody == null || articleBody.trim().length() == 0) return null;
        String body = articleBody.trim();
        boolean hasHtml = body.indexOf('<') >= 0 && body.indexOf('>') > body.indexOf('<');
        if (!hasHtml) {
            StringBuilder sb = new StringBuilder();
            for (String line : body.split("\\n+")) {
                String l = line.trim();
                if (l.length() == 0) continue;
                sb.append("<p>").append(escapeHtml(l)).append("</p>");
            }
            body = sb.toString();
        }
        try {
            Element div = new Element(org.jsoup.parser.Tag.valueOf("div"), baseUrl == null ? "" : baseUrl);
            div.html(body);
            return div;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** v7.0: main label of the site host ("www.chinanews.com.cn" -> "chinanews"). */
    private static String hostLabel(String url) {
        if (url == null || url.trim().length() == 0) return "";
        try {
            java.net.URL u = new java.net.URL(url);
            String h = u.getHost().toLowerCase(Locale.US);
            if (h.startsWith("www.")) h = h.substring(4);
            String[] parts = h.split("\\.");
            for (String p : parts) {
                if (p.length() < 3) continue;
                if (p.equals("com") || p.equals("org") || p.equals("net") || p.equals("gov")
                        || p.equals("edu") || p.equals("co") || p.equals("cn") || p.equals("uk")) continue;
                return p;
            }
            return parts.length > 0 ? parts[0] : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** Extracts the main article body from an HTML page (readability + JSON-LD + header roles). */
    public static String extractArticle(String html, String baseUrl) {
        if (html == null || html.length() == 0) return "";
        try {
            Document doc = Jsoup.parse(html, baseUrl == null ? "" : baseUrl);
            ArticleMeta meta = new ArticleMeta();
            readMeta(doc, meta);
            // v7.0: meta author sometimes carries the site name ("chinanews") instead of a person
            String host = hostLabel(baseUrl);
            if (meta.author != null && meta.author.length() > 0 && host.length() >= 3
                    && meta.author.toLowerCase(Locale.US).contains(host)) meta.author = "";
            String[] junk = new String[]{"script", "style", "noscript", "iframe", "nav", "header", "footer",
                    "aside", "form", "svg", "canvas", "select", "textarea", "button"};
            for (String tag : junk) {
                for (Element e : doc.getElementsByTag(tag)) {
                    e.remove();
                }
            }
            removeChrome(doc);
            List<Element> candidates = new ArrayList<Element>();
            List<Double> bonuses = new ArrayList<Double>();
            for (String tag : new String[]{"article", "main"}) {
                for (Element e : doc.getElementsByTag(tag)) {
                    candidates.add(e);
                    bonuses.add(1.0);
                }
            }
            for (Element e : doc.getAllElements()) {
                String cls = e.attr("class");
                String tag = e.tagName().toLowerCase(Locale.US);
                if (cls.length() > 0 && EX_CONTENT_RE.matcher(cls).find()) {
                    candidates.add(e);
                    bonuses.add(1.7);
                } else if (e.hasAttr("itemprop") && "articleBody".equalsIgnoreCase(e.attr("itemprop"))) {
                    candidates.add(e);
                    bonuses.add(1.8);
                } else if (cls.length() > 0 && (cls.contains("content") || cls.contains("article"))
                        && !tag.equals("p") && !tag.equals("span") && !tag.equals("a")) {
                    candidates.add(e);
                    bonuses.add(1.1);
                }
            }
            for (String cls : new String[]{"article__main__content", "rich_media_content", "post-content",
                    "entry-content", "article-content", "article-body", "article_content", "content-body",
                    "articlePage_content", "entry", "post", "content"}) {
                for (Element e : doc.getElementsByClass(cls)) {
                    candidates.add(e);
                    bonuses.add(1.5);
                }
            }
            for (String id : new String[]{"js_content", "content", "article", "main"}) {
                Element e = doc.getElementById(id);
                if (e != null) {
                    candidates.add(e);
                    bonuses.add(1.3);
                }
            }
            Element best = null;
            double bestScore = 0;
            for (int ci = 0; ci < candidates.size(); ci++) {
                Element c = candidates.get(ci);
                if (c == null) continue;
                double score = scoreElement(c) * bonuses.get(ci);
                if (score > bestScore) {
                    bestScore = score;
                    best = c;
                }
            }
            if (best == null || bestScore < 80) {
                Element body = doc.body();
                if (body != null) {
                    Element largest = null;
                    double largestScore = 0;
                    for (Element d : body.getElementsByTag("div")) {
                        double sc = scoreElement(d);
                        if (sc > largestScore) {
                            largestScore = sc;
                            largest = d;
                        }
                    }
                    if (largest != null && largestScore > bestScore) {
                        best = largest;
                        bestScore = largestScore;
                    }
                    if (best == null) best = body;
                }
            }
            if (best == null) return "";
            // v7.0: JSON-LD articleBody is a clean, complete fallback when the DOM container is
            // shell-like or much shorter than the structured body (some SPA-ish sites).
            Element ldb = ldBodyElement(meta.articleBody, baseUrl);
            if (ldb != null) {
                String curText = best.text();
                String ldText = ldb.text();
                if (ldText.length() >= 200 && (curText.length() < 400 || ldText.length() > curText.length() * 1.6)) {
                    best = ldb;
                }
            }
            if (meta.author == null || meta.author.trim().length() == 0) {
                meta.author = findAuthor(best, doc);
                if (meta.author != null && host.length() >= 3
                        && meta.author.toLowerCase(Locale.US).contains(host)) meta.author = "";
            }
            cleanBodyChrome(best);
            // v7.2az: some feeds inline multi-megabyte PNGs as data: URIs (e.g. qbitai).
            // Strip them at extraction time so SQLite never stores a 2MB base64 blob; tiny
            // inline icons are kept. RssLayout.normalizeImages applies the same guard to
            // feeds that already ship full HTML.
            for (Element img : new ArrayList<Element>(best.getElementsByTag("img"))) {
                String src = img.attr("src").trim();
                if (!src.startsWith("data:") || src.length() <= 65536) continue;
                Element par = img.parent();
                img.remove();
                if (par != null && "figure".equals(par.tagName())
                        && par.getElementsByTag("img").isEmpty()
                        && par.text().trim().length() == 0) par.remove();
            }
            String out = best.html();
            // ---- header roles: subtitle, byline, cover (in that reading order) ----
            String title = meta.headline == null ? "" : meta.headline.trim();
            StringBuilder head = new StringBuilder();
            String desc = meta.description == null ? "" : meta.description.trim();
            if (desc.length() >= 16 && desc.length() <= 220 && !desc.equalsIgnoreCase(title)
                    && !htmlHasText(out, desc)) {
                head.append("<p class=\"rss-subtitle\">").append(escapeHtml(desc)).append("</p>");
            }
            String author = meta.author == null ? "" : meta.author.trim();
            if (author.length() >= 2 && author.length() <= 80 && !htmlHasText(out, author)) {
                head.append("<p class=\"rss-byline\">").append(escapeHtml(author)).append("</p>");
            }
            String cover = metaImageUrl(meta.image, baseUrl == null ? "" : baseUrl);
            if (cover.length() > 0 && !htmlHasImage(out, cover)) {
                head.append("<figure class=\"rss-cover\"><img src=\"").append(escapeHtml(cover))
                        .append("\" alt=\"\"></figure>");
            }
            if (head.length() > 0) out = head.toString() + out;
            return RssParser.sanitize(out, baseUrl);
        } catch (Exception e) {
            return "";
        }
    }

    private static double scoreElement(Element el) {
        if (el == null) return 0;
        String text = el.text();
        int len = text == null ? 0 : text.length();
        if (len < 40) return 0;
        int pCount = 0;
        int goodParas = 0;
        for (Element p : el.getElementsByTag("p")) {
            String pt = p.text() == null ? "" : p.text().trim();
            if (pt.length() >= 20) pCount++;
            if (pt.length() >= 60) goodParas++;
        }
        int imgCount = el.getElementsByTag("img").size();
        int linkLen = 0;
        for (Element a : el.getElementsByTag("a")) {
            String t = a.text();
            if (t != null) linkLen += t.length();
        }
        double linkDensity = (double) linkLen / len;
        // v7.0: prose-rich containers win; link-heavy navigation/promo wrappers lose.
        return len + pCount * 40.0 + goodParas * 45.0 + imgCount * 15.0 - linkDensity * len * 1.1;
    }
}
