package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * v7.2bi: site adapter for IGN 中国 (ign.com.cn) article / video pages.
 *
 * <p>The RSS feed only carries a short excerpt plus a thumbnail, while the article page holds
 * clean semantic markup ({@code #id_title}, {@code #id_deck}, {@code #id_text}) mixed with
 * recirculation widgets and lazy-loaded images ({@code data-src} with a {@code data:} SVG
 * placeholder in {@code src}). Video pages do not embed a {@code <video>} or {@code <iframe>}:
 * the stream is described by a JSON blob in the {@code data-json} attribute of the player
 * container ({@code mediaFiles} maps 1080/720/480/360 to public {@code .mp4} files, plus a
 * {@code poster} path), and by a JSON-LD {@code VideoObject}. Since v7.2bj that metadata is
 * resolved by the generic {@link RssVideoExtract} layer; this class only owns the IGN body
 * cleanup and the optional subtitle (the deck).</p>
 */
public class RssIgn {

    /** {@code https://www.ign.com.cn/<category>/<id>[/<slug>]} (query / fragment allowed). */
    private static final Pattern URL_RE = Pattern.compile(
            "^https?://(?:www\\.)?ign\\.com\\.cn/[^/]+/\\d+(?:/[^/?#]*)?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private RssIgn() {
    }

    /** True for article / video permalinks on ign.com.cn. */
    public static boolean isIgnUrl(String url) {
        return url != null && URL_RE.matcher(url.trim()).matches();
    }

    /**
     * Fetches the page and returns reader HTML. Returns an empty string on any failure so
     * callers can fall back to generic page extraction.
     */
    public static String fetchHtml(String url) {
        if (!isIgnUrl(url)) return "";
        try {
            RssFetcher.Response r = RssFetcher.fetchPage(url);
            if (r == null || r.data == null) return "";
            String html = RssFetcher.decode(r.data, r.contentType);
            String base = r.finalUrl != null && r.finalUrl.trim().length() > 0 ? r.finalUrl : url;
            return renderPage(html, base);
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * Renders an IGN page into reader HTML. Pure function (no network) so it can be unit
     * tested against captured markup.
     */
    public static String renderPage(String html, String pageUrl) {
        if (html == null || html.trim().length() == 0) return "";
        String base = pageUrl == null ? "https://www.ign.com.cn/" : pageUrl;
        try {
            Document doc = Jsoup.parse(html, base);

            // Deck / standfirst (IGN labels it the description under the title).
            String deck = "";
            Element deckEl = doc.select("#id_deck").first();
            if (deckEl == null) deckEl = doc.select("[itemprop=description]").first();
            if (deckEl != null) deck = deckEl.text().replace('\u00a0', ' ').trim();

            // v7.2bj: video metadata is resolved by the generic extractor (data-json
            // mediaFiles, JSON-LD VideoObject, og:video, ...) rather than IGN-only parsing.
            String videoUrl = "";
            String videoKind = "direct";
            String videoLabel = "IGN视频";
            String poster = "";
            RssVideoExtract.Result vr = RssVideoExtract.extract(html, base);
            if (vr != null) {
                videoUrl = vr.url == null ? "" : vr.url;
                videoKind = vr.kind == null || vr.kind.length() == 0 ? "direct" : vr.kind;
                if (!"direct".equals(videoKind)) videoLabel = vr.label;
                poster = vr.poster == null ? "" : vr.poster;
            }
            if (poster.length() == 0) {
                Element og = doc.select("meta[property=og:image]").first();
                if (og != null) poster = RssVideo.absUrl(og.attr("content").trim(), base);
            }

            // Article body.
            Element body = doc.select("#id_text").first();
            if (body == null) body = doc.select("[itemprop=articleBody]").first();
            String bodyHtml = "";
            if (body != null) {
                for (Element junk : new ArrayList<Element>(body.select(
                        "script,style,noscript,iframe,svg,link,.recirc-title,.recircblock,"
                                + "aside.floatrecirc,.video-actions,.related-content,.share-tools,"
                                + ".tags,.tag-list,.newsletter-signup"))) {
                    junk.remove();
                }
                for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
                    String src = img.attr("src").trim();
                    if (src.length() == 0 || src.startsWith("data:") || src.startsWith("about:")) {
                        src = "";
                        for (String attr : new String[]{"data-src", "data-original", "data-lazy-src",
                                "data-actualsrc"}) {
                            String v = img.attr(attr).trim();
                            if (v.length() > 0 && !v.startsWith("data:")) {
                                src = v;
                                break;
                            }
                        }
                    }
                    if (src.length() == 0) {
                        // IGN pairs the placeholder with <link itemprop="url" href="..."> in
                        // the same figure.
                        Element par = img.parent();
                        if (par != null) {
                            Element lk = par.select("link[itemprop=url]").first();
                            if (lk == null) lk = par.select("link[href]").first();
                            if (lk != null) src = lk.attr("href").trim();
                        }
                    }
                    if (src.length() == 0) {
                        src = pickSrcset(img.attr("data-srcset").trim());
                        if (src.length() == 0) src = pickSrcset(img.attr("srcset").trim());
                    }
                    String abs = RssVideo.absUrl(src, base);
                    if (abs.length() == 0) {
                        img.remove();
                        continue;
                    }
                    img.attr("src", abs);
                    for (String attr : new String[]{"srcset", "data-srcset", "data-src",
                            "data-original", "data-lazy-src", "data-actualsrc", "loading",
                            "sizes"}) {
                        img.removeAttr(attr);
                    }
                }
                // IGN leaves its paragraphs unclosed; jsoup already repaired them. When the
                // body is a single loose text run (video pages), wrap it into a paragraph.
                if (!hasBlockChild(body)) {
                    String txt = body.text().replace('\u00a0', ' ').trim();
                    if (txt.length() > 0) bodyHtml = "<p>" + escText(txt) + "</p>";
                } else {
                    bodyHtml = body.html().trim();
                }
            }

            if (bodyHtml.length() == 0 && videoUrl.length() == 0) return "";

            StringBuilder out = new StringBuilder();
            if (deck.length() >= 2) {
                out.append("<p class=\"rss-subtitle\">").append(escText(deck)).append("</p>");
            }
            if (videoUrl.length() > 0) {
                out.append(RssVideo.cardHtml(videoUrl, poster, videoKind, videoLabel));
            }
            out.append(bodyHtml);
            return out.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean hasBlockChild(Element body) {
        if (body == null) return false;
        for (Element ch : body.children()) {
            String tag = ch.tagName().toLowerCase(Locale.US);
            if (tag.equals("p") || tag.equals("div") || tag.equals("h1") || tag.equals("h2")
                    || tag.equals("h3") || tag.equals("h4") || tag.equals("h5") || tag.equals("h6")
                    || tag.equals("ul") || tag.equals("ol") || tag.equals("blockquote")
                    || tag.equals("pre") || tag.equals("figure") || tag.equals("table")
                    || tag.equals("section") || tag.equals("article")) {
                return true;
            }
        }
        return false;
    }

    /** Picks a sensible candidate from a srcset list (prefers the 2x entry, else the first). */
    private static String pickSrcset(String srcset) {
        if (srcset == null || srcset.trim().length() == 0) return "";
        String first = "";
        String twoX = "";
        for (String part : srcset.split(",")) {
            String s = part.trim();
            if (s.length() == 0) continue;
            String[] bits = s.split("\\s+");
            String url = bits[0];
            if (first.length() == 0) first = url;
            if (bits.length > 1 && "2x".equalsIgnoreCase(bits[1])) twoX = url;
        }
        return twoX.length() > 0 ? twoX : first;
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
