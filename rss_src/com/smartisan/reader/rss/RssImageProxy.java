package com.smartisan.reader.rss;

import android.content.Context;
import android.text.TextUtils;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shared article-image proxy for both the portrait article page and the landscape article pane.
 *
 * Images are fetched here so they carry a Referer of the article's site and a browser-like
 * User-Agent: several CDNs (e.g. cdnfile.sspai.com) reject hotlink requests with 403, which
 * made pictures in those feeds fail to load. Responses are cached on disk through
 * {@link ImgLoader} so reopening an article does not download every picture again.
 *
 * v7.2s: extracted from RssArticleActivity so the landscape WebView (normal + fullscreen paged
 * reading) uses the exact same interception.
 */
final class RssImageProxy {

    private RssImageProxy() {
    }

    /** True when a request is for an image (extension, Accept header, or CDN image suffix). */
    static boolean isImageRequest(String str, Map<String, String> map) {
        if (str == null) return false;
        String lower = str.toLowerCase(Locale.US);
        int q = lower.indexOf('?');
        String path = q >= 0 ? lower.substring(0, q) : lower;
        if (path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png")
                || path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".bmp")
                || path.endsWith(".svg") || path.endsWith(".avif") || path.endsWith(".ico")) {
            return true;
        }
        if (map != null) {
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Accept")
                        && e.getValue() != null && e.getValue().toLowerCase(Locale.US).contains("image")) {
                    return true;
                }
            }
        }
        // v7.2s: `lower` is already lowercase — the old mixed-case "imageMogr2" literal never
        // matched, so CDN URLs without a file extension (e.g. .../avatar/<hash>?imageMogr2/...)
        // skipped the proxy and were fetched by the WebView without a Referer.
        return lower.contains("imageview2") || lower.contains("x-oss-process=image")
                || lower.contains("imagemogr2");
    }

    /** Referer sent with intercepted image requests: scheme://host/ of the article. */
    static String articleReferer(RssItem target) {
        try {
            if (target != null && !TextUtils.isEmpty(target.link)) {
                URL url = new URL(target.link);
                String protocol = url.getProtocol();
                String host = url.getHost();
                if (protocol != null && host != null) {
                    return protocol + "://" + host + "/";
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Uniform WebResourceResponse for cached / freshly downloaded article images. */
    static WebResourceResponse imageResponse(String contentType, byte[] data) {
        String ct = contentType == null ? "image/jpeg" : contentType;
        int semi = ct.indexOf(';');
        if (semi >= 0) ct = ct.substring(0, semi).trim();
        if (!ct.toLowerCase(Locale.US).startsWith("image/")) ct = "image/jpeg";
        HashMap<String, String> headers = new HashMap<String, String>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Cache-Control", "public, max-age=86400");
        String subtype = ct.substring(6);
        if (subtype.length() == 0) subtype = "jpeg";
        return new WebResourceResponse(subtype, "utf-8", 200, "OK", headers,
                new ByteArrayInputStream(data));
    }

    /**
     * Fetches an article image with the article's Referer / browser UA (and the WebView's
     * Cookie when present). Returns null for non-image requests or failed downloads so the
     * WebView falls back to its own loader.
     */
    static WebResourceResponse fetch(Context ctx, RssItem target, String str, Map<String, String> map) {
        if (!isImageRequest(str, map)) return null;
        if (!str.startsWith("http://") && !str.startsWith("https://")) return null;
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext();
        try {
            ImgLoader.ArticleImage cached = ImgLoader.readArticleImage(app, str);
            if (cached != null) return imageResponse(cached.mime, cached.data);
        } catch (Throwable ignored) {
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(str).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", RssFetcher.UA);
            String referer = articleReferer(target);
            if (referer != null) conn.setRequestProperty("Referer", referer);
            conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
            String cookie = null;
            if (map != null) {
                for (Map.Entry<String, String> e : map.entrySet()) {
                    if (e.getKey() != null && e.getKey().equalsIgnoreCase("Cookie")) {
                        cookie = e.getValue();
                    }
                }
            }
            if (cookie != null && cookie.length() > 0) conn.setRequestProperty("Cookie", cookie);
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String contentType = conn.getContentType();
                if (contentType == null) contentType = "image/jpeg";
                int semi = contentType.indexOf(';');
                if (semi >= 0) contentType = contentType.substring(0, semi).trim();
                if (!contentType.toLowerCase(Locale.US).startsWith("image/")) {
                    return null;
                }
                InputStream in = conn.getInputStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int total = 0;
                while (true) {
                    int n = in.read(buf);
                    if (n <= 0 || (total += n) > 16 * 1024 * 1024) break;
                    bos.write(buf, 0, n);
                }
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
                String encoding = conn.getContentEncoding();
                byte[] data = bos.toByteArray();
                if (encoding == null || encoding.length() == 0) {
                    ImgLoader.writeArticleImage(app, str, contentType, data);
                    return imageResponse(contentType, data);
                }
                HashMap<String, String> headers = new HashMap<String, String>();
                headers.put("Access-Control-Allow-Origin", "*");
                headers.put("Cache-Control", "public, max-age=86400");
                headers.put("Content-Encoding", encoding);
                String subtype = contentType.substring(6);
                if (subtype.length() == 0) subtype = "jpeg";
                return new WebResourceResponse(subtype, "utf-8", 200, "OK", headers,
                        new ByteArrayInputStream(data));
            }
            return null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
