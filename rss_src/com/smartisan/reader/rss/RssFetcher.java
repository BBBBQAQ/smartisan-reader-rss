package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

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

    public static String resolve(String base, String rel) {
        if (rel == null) return null;
        String r = rel.trim();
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
        return fetchInternal(url, etag, lastModified, CONNECT_TIMEOUT, READ_TIMEOUT, 0L, null);
    }

    /**
     * v5.6.12: bounded fetch for secondary work such as pulling the original article page when a
     * feed only carries a short excerpt. Shorter socket timeouts plus an overall deadline keep a
     * slow host from holding a background thread (or an old blocking caller) for tens of seconds.
     */
    public static Response fetchQuick(String url) throws FetchException {
        return fetchInternal(url, null, null, 6000, 8000, 12000L, null);
    }

    /**
     * v5.6.13: bounded GET for public JSON:API endpoints that reject the generic feed Accept
     * header (gcores requires {@code application/vnd.api+json}). Same deadline model as
     * {@link #fetchQuick(String)}.
     */
    public static Response fetchApi(String url) throws FetchException {
        return fetchInternal(url, null, null, 8000, 12000, 15000L, "application/vnd.api+json");
    }

    /**
     * v5.6.27: bounded GET for plain JSON endpoints (GitHub REST API rejects the JSON:API
     * Accept header with 415). Same deadline model as {@link #fetchQuick(String)}.
     */
    public static Response fetchJson(String url) throws FetchException {
        return fetchInternal(url, null, null, 8000, 12000, 15000L, "application/json");
    }

    /** True only for explicit http:// or https:// URLs (blocks file://, ftp://, etc.). */
    public static boolean isHttpUrl(String url) {
        if (url == null) return false;
        String low = url.trim().toLowerCase(Locale.US);
        return low.startsWith("http://") || low.startsWith("https://");
    }

    private static Response fetchInternal(String url, String etag, String lastModified,
                                          int connectTimeout, int readTimeout, long totalTimeoutMs,
                                          String accept) throws FetchException {
        String current = normalizeUrl(url);
        if (!isHttpUrl(current)) throw new FetchException("invalid url");
        boolean conditional = (etag != null && etag.length() > 0) || (lastModified != null && lastModified.length() > 0);
        long deadline = totalTimeoutMs > 0 ? System.currentTimeMillis() + totalTimeoutMs : 0L;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = null;
            try {
                if (deadline > 0 && System.currentTimeMillis() > deadline) throw new FetchException("timeout");
                if (!isHttpUrl(current)) throw new FetchException("unsupported redirect scheme");
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(connectTimeout);
                conn.setReadTimeout(readTimeout);
                conn.setRequestProperty("User-Agent", UA);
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
                    String next = resolve(current, loc);
                    if (!isHttpUrl(next)) throw new FetchException("unsupported redirect scheme");
                    current = next;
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
        String current = normalizeUrl(url);
        if (!isHttpUrl(current)) throw new FetchException("invalid url");
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = null;
            try {
                if (!isHttpUrl(current)) throw new FetchException("unsupported redirect scheme");
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(CONNECT_TIMEOUT);
                conn.setReadTimeout(READ_TIMEOUT);
                conn.setRequestProperty("User-Agent", UA);
                conn.setRequestProperty("Accept", "image/*,*/*");
                conn.setRequestProperty("Accept-Encoding", "gzip");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.length() == 0) throw new FetchException("HTTP " + code);
                    String next = resolve(current, loc);
                    if (!isHttpUrl(next)) throw new FetchException("unsupported redirect scheme");
                    current = next;
                    continue;
                }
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
        throw new FetchException("too many redirects");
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

    /** Extracts the main article body from an HTML page (simplified readability). */
    public static String extractArticle(String html, String baseUrl) {
        if (html == null || html.length() == 0) return "";
        try {
            Document doc = Jsoup.parse(html, baseUrl);
            String[] junk = new String[]{"script", "style", "noscript", "iframe", "nav", "header", "footer",
                    "aside", "form", "svg", "canvas", "select", "textarea", "button"};
            for (String tag : junk) {
                for (Element e : doc.getElementsByTag(tag)) {
                    e.remove();
                }
            }
            // v4.7: a concrete body container (by class) is almost always a better answer than
            // a generic <article> wrapper that also carries the hero image, author card and
            // share bars; give those containers a bonus so they win the scoring.
            List<Element> candidates = new ArrayList<>();
            List<Double> bonuses = new ArrayList<>();
            for (String tag : new String[]{"article", "main"}) {
                for (Element e : doc.getElementsByTag(tag)) {
                    candidates.add(e);
                    bonuses.add(1.0);
                }
            }
            for (String cls : new String[]{"article__main__content", "rich_media_content", "post-content",
                    "entry-content", "article-content", "article-body", "article_content", "content-body",
                    // v5.6.13: gcores (机核) article / radio body container
                    "articlePage_content", "entry", "post", "content"}) {
                for (Element e : doc.getElementsByClass(cls)) {
                    candidates.add(e);
                    bonuses.add(1.6);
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
            return RssParser.sanitize(best.html(), baseUrl);
        } catch (Exception e) {
            return "";
        }
    }

    private static double scoreElement(Element el) {
        if (el == null) return 0;
        String text = el.text();
        int len = text == null ? 0 : text.length();
        if (len < 40) return 0;
        int pCount = el.getElementsByTag("p").size();
        int imgCount = el.getElementsByTag("img").size();
        int linkLen = 0;
        for (Element a : el.getElementsByTag("a")) {
            String t = a.text();
            if (t != null) linkLen += t.length();
        }
        double linkDensity = (double) linkLen / len;
        return len + pCount * 40.0 + imgCount * 15.0 - linkDensity * len * 0.8;
    }
}
