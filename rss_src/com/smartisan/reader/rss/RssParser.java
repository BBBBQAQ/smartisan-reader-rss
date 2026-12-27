package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Whitelist;
import org.jsoup.select.Elements;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RssParser {

    public static class ParsedFeed {
        public String title;
        public String siteUrl;
        public List<RssItem> items = new ArrayList<>();
    }

    public static class ParseException extends Exception {
        public ParseException(String msg) {
            super(msg);
        }
    }

    private static final String[] DATE_PATTERNS = new String[]{
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm Z",
            "EEE, dd MMM yyyy HH:mm:ss",
            "dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy/MM/dd"
    };

    public static ParsedFeed parse(String xml, String baseUrl) throws ParseException {
        if (xml == null || xml.trim().length() == 0) {
            throw new ParseException("empty response");
        }
        Document doc;
        try {
            doc = Jsoup.parse(xml, baseUrl == null ? "" : baseUrl, Parser.xmlParser());
        } catch (Exception e) {
            throw new ParseException("xml parse error: " + e.getMessage());
        }
        ParsedFeed feed = new ParsedFeed();
        Elements channels = doc.select("channel");
        if (channels.size() > 0) {
            // RSS 2.0 / RSS 1.0 (RDF)
            Element channel = channels.first();
            feed.title = firstText(channel, "title");
            feed.siteUrl = firstText(channel, "link");
            Elements items = channel.select("item");
            if (items.size() == 0) items = doc.select("item");
            for (Element item : items) {
                RssItem it = parseRssItem(item, baseUrl);
                if (it != null) feed.items.add(it);
            }
        } else if (doc.select("feed").size() > 0) {
            // Atom
            Element root = doc.select("feed").first();
            feed.title = firstText(root, "title");
            feed.siteUrl = atomLink(root, "alternate");
            if (feed.siteUrl == null) feed.siteUrl = firstText(root, "link");
            for (Element entry : root.select("entry")) {
                RssItem it = parseAtomEntry(entry, baseUrl);
                if (it != null) feed.items.add(it);
            }
        } else {
            // Fallback: some feeds omit channel wrapper
            Elements items = doc.select("item");
            if (items.size() == 0) {
                throw new ParseException("not a rss/atom feed");
            }
            feed.title = firstText(doc, "title");
            for (Element item : items) {
                RssItem it = parseRssItem(item, baseUrl);
                if (it != null) feed.items.add(it);
            }
        }
        if (feed.title == null || feed.title.trim().length() == 0) {
            feed.title = hostOf(baseUrl);
        }
        return feed;
    }

    private static String hostOf(String url) {
        try {
            java.net.URL u = new java.net.URL(url);
            return u.getHost();
        } catch (Exception e) {
            return url;
        }
    }

    private static RssItem parseRssItem(Element item, String baseUrl) {
        RssItem it = new RssItem();
        it.title = firstText(item, "title");
        if (it.title == null || it.title.trim().length() == 0) it.title = "(无标题)";
        it.link = firstText(item, "link");
        if (it.link == null || it.link.trim().length() == 0) it.link = firstText(item, "guid");
        String guid = firstText(item, "guid");
        String author = firstText(item, "author");
        if (author == null) author = firstText(item, "dc:creator");
        if (author == null) author = firstText(item, "creator");
        it.author = RssSites.cleanAuthor(author, it.link);
        // v7.2al: drop site-specific title suffixes (e.g. cnblogs "标题 - 作者")
        it.title = RssSites.cleanTitle(it.title, it.author, it.link);
        String pub = firstText(item, "pubDate");
        if (pub == null) pub = firstText(item, "dc:date");
        if (pub == null) pub = firstText(item, "date");
        it.pubTime = parseDate(pub);

        String descHtml = htmlOf(item, "description");
        String contentHtml = htmlOf(item, "content:encoded");
        if (contentHtml == null) contentHtml = htmlOf(item, "content");
        String rawBody = (contentHtml != null && contentHtml.trim().length() > 0) ? contentHtml : descHtml;
        if (rawBody == null) rawBody = "";

        String base = it.link != null && it.link.startsWith("http") ? it.link : baseUrl;
        it.content = sanitize(rawBody, base);
        String summaryText = summaryFrom(descHtml != null ? descHtml : rawBody);
        if (summaryText.length() == 0) summaryText = summaryFrom(rawBody);
        // v7.2ad: digest-style posts (dated <h1> sections followed by link lists, e.g. 不死鸟
        // 「每日分享」) show the feed's fixed boilerplate as their description; use the latest
        // dated section's link titles as the list summary so rows are actually distinguishable.
        String digest = digestSummary(it.content);
        if (digest.length() > 0) summaryText = digest;
        it.summary = RssSites.cleanSummary(summaryText, it.link);
        it.image = RssSites.cleanCover(extractImage(item, it.content, rawBody, base), it.link);
        it.guidKey = guid != null && guid.trim().length() > 0 ? guid.trim()
                : (it.link != null && it.link.trim().length() > 0 ? it.link.trim() : it.title);
        return it;
    }

    private static RssItem parseAtomEntry(Element entry, String baseUrl) {
        RssItem it = new RssItem();
        it.title = firstText(entry, "title");
        if (it.title == null || it.title.trim().length() == 0) it.title = "(无标题)";
        it.link = atomLink(entry, "alternate");
        if (it.link == null) it.link = firstText(entry, "link");
        String id = firstText(entry, "id");
        String author = null;
        Element authorEl = entry.select("author").first();
        if (authorEl != null) {
            author = firstText(authorEl, "name");
            if (author == null) author = firstText(authorEl, "email");
        }
        if (author == null) author = firstText(entry, "dc:creator");
        it.author = RssSites.cleanAuthor(author, it.link);
        // v7.2al: drop site-specific title suffixes (e.g. cnblogs "标题 - 作者")
        it.title = RssSites.cleanTitle(it.title, it.author, it.link);
        String pub = firstText(entry, "published");
        if (pub == null) pub = firstText(entry, "updated");
        if (pub == null) pub = firstText(entry, "issued");
        it.pubTime = parseDate(pub);

        String contentHtml = htmlOf(entry, "content");
        String summaryHtml = htmlOf(entry, "summary");
        String rawBody = (contentHtml != null && contentHtml.trim().length() > 0) ? contentHtml : summaryHtml;
        if (rawBody == null) rawBody = "";
        String base = it.link != null && it.link.startsWith("http") ? it.link : baseUrl;
        it.content = sanitize(rawBody, base);
        String summaryText = summaryFrom(summaryHtml != null ? summaryHtml : rawBody);
        if (summaryText.length() == 0) summaryText = summaryFrom(rawBody);
        String digest = digestSummary(it.content);
        if (digest.length() > 0) summaryText = digest;
        it.summary = RssSites.cleanSummary(summaryText, it.link);
        it.image = RssSites.cleanCover(extractImage(entry, it.content, rawBody, base), it.link);
        it.guidKey = id != null && id.trim().length() > 0 ? id.trim()
                : (it.link != null && it.link.trim().length() > 0 ? it.link.trim() : it.title);
        return it;
    }

    private static String atomLink(Element parent, String rel) {
        Elements links = parent.select("link");
        for (Element l : links) {
            String r = l.attr("rel");
            if (rel.equals(r) || (rel.equals("alternate") && (r == null || r.length() == 0))) {
                String href = l.attr("href");
                if (href != null && href.length() > 0) return href;
            }
        }
        // RSS 1.0 style
        Element l = parent.select("link").first();
        if (l != null) {
            String href = l.attr("href");
            if (href != null && href.length() > 0) return href;
            String t = l.text();
            if (t != null && t.length() > 0) return t.trim();
        }
        return null;
    }

    /** Reads text content of first matching child (direct child preferred). */
    private static String firstText(Element parent, String tag) {
        if (parent == null) return null;
        Element el = directChild(parent, tag);
        if (el == null) {
            Elements els = parent.getElementsByTag(tag);
            if (els.size() > 0) el = els.first();
        }
        if (el == null) return null;
        String t = el.text();
        if (t == null) t = el.data();
        return t == null ? null : t.trim();
    }

    /**
     * Returns the inner (X)HTML of a field, handling both CDATA-wrapped and
     * entity-escaped representations.
     */
    private static String htmlOf(Element parent, String tag) {
        if (parent == null) return null;
        Element el = directChild(parent, tag);
        if (el == null) {
            Elements els = parent.getElementsByTag(tag);
            if (els.size() > 0) el = els.first();
        }
        if (el == null) return null;
        String data = el.data();
        if (data != null && data.trim().length() > 0) return data;
        String html = el.html();
        if (html != null && html.indexOf('<') >= 0) {
            // Escaped HTML entities: html() returns &lt;p&gt;... -> decode via text()
            String text = el.text();
            if (text != null && text.indexOf('<') >= 0) return text;
            return html;
        }
        String text = el.text();
        return text == null ? "" : text;
    }

    private static Element directChild(Element parent, String tag) {
        for (Element c : parent.children()) {
            if (c.tagName().equalsIgnoreCase(tag)) return c;
        }
        return null;
    }

    private static String extractImage(Element item, String cleanedContent, String rawBody, String base) {
        // enclosure / media
        for (Element e : item.getElementsByTag("enclosure")) {
            String url = e.attr("url");
            String type = e.attr("type");
            if (url != null && url.length() > 0 && (type == null || type.length() == 0 || type.startsWith("image"))) {
                return abs(url, base);
            }
        }
        for (Element e : item.getElementsByTag("media:content")) {
            String url = e.attr("url");
            String medium = e.attr("medium");
            if (url != null && url.length() > 0 && (medium == null || medium.length() == 0 || "image".equals(medium))) {
                return abs(url, base);
            }
        }
        for (Element e : item.getElementsByTag("media:thumbnail")) {
            String url = e.attr("url");
            if (url != null && url.length() > 0) return abs(url, base);
        }
        for (Element e : item.getElementsByTag("itunes:image")) {
            String url = e.attr("href");
            if (url != null && url.length() > 0) return abs(url, base);
        }
        // first <img> in content (visitor counters / hit badges are never a cover)
        String html = cleanedContent != null && cleanedContent.length() > 0 ? cleanedContent : rawBody;
        if (html != null && html.indexOf("<img") >= 0) {
            try {
                Document d = Jsoup.parseBodyFragment(html, base);
                for (Element img : d.select("img")) {
                    String src = img.attr("src");
                    if (src == null || src.length() == 0) continue;
                    String full = abs(src, base);
                    if (isCounterImage(full)) continue;
                    return full;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /**
     * v7.2ad: visitor-counter / hit-badge images (count.moeyy.cn, count.getloli.com,
     * busuanzi, statcounter, …) are page decorations from the feed template, never article
     * content or a cover. They used to be picked as the row thumbnail and left a meaningless
     * picture at the end of digest posts.
     */
    public static boolean isCounterImage(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.US);
        if (u.length() == 0) return false;
        String host = "";
        try {
            host = new java.net.URL(u).getHost();
            if (host == null) host = "";
        } catch (Throwable ignored) {
        }
        if (host.startsWith("count.") || host.startsWith("counter.") || host.startsWith("stats.")
                || host.contains("busuanzi") || host.contains("statcounter") || host.contains("histats")
                || host.contains("flagcounter") || host.contains("clustrmaps")) {
            return true;
        }
        // path / query signatures of embedded hit counters (e.g. /@bsn2612?name=bsn2612&theme=…)
        return u.contains("/@bsn") || u.contains("name=bsn") || u.contains("name=busuanzi")
                || (u.contains("getloli.com") && u.contains("/@"));
    }

    /**
     * v7.2ad: builds a list summary for digest-style posts — at least two dated <h1>
     * headings plus a healthy number of links. The first section's label and up to three of
     * its link titles are joined ("12月24日：zxcs备份 · 套娃扑克 · 低价机票"). Returns "" for any
     * other article so regular feeds keep their description summary untouched.
     */
    public static String digestSummary(String cleanHtml) {
        if (cleanHtml == null || cleanHtml.length() == 0) return "";
        try {
            Document d = Jsoup.parseBodyFragment(cleanHtml);
            Elements heads = d.select("h1");
            if (heads.size() < 2) return "";
            Elements links = d.select("a");
            if (links.size() < 8) return "";
            Element first = heads.first();
            String label = first.text() == null ? ""
                    : first.text().replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
            List<String> titles = new ArrayList<String>();
            Element cur = first.nextElementSibling();
            while (cur != null && titles.size() < 3) {
                String tag = cur.tagName().toLowerCase(Locale.US);
                if (tag.equals("h1") || tag.equals("h2")) break;
                Elements a = cur.select("a");
                if (a.size() == 1) {
                    String t = a.first().text();
                    t = t == null ? "" : t.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
                    if (t.length() > 0 && !titles.contains(t)) titles.add(t);
                }
                cur = cur.nextElementSibling();
            }
            if (titles.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            if (label.length() > 0) sb.append(label).append("：");
            for (int i = 0; i < titles.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(titles.get(i));
            }
            String out = sb.toString();
            if (out.length() > 88) out = out.substring(0, 86) + "…";
            return out;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String abs(String url, String base) {
        if (url == null) return null;
        url = url.trim();
        // v7.2al: some feeds (界面新闻) emit a doubled scheme such as "https:https://img..."
        url = RssFetcher.repairUrl(url);
        if (url.startsWith("http://") || url.startsWith("https://")) return url;
        if (url.startsWith("//")) return "https:" + url;
        try {
            return new java.net.URL(new java.net.URL(base), url).toString();
        } catch (Exception e) {
            return url;
        }
    }

    private static final Whitelist CONTENT_WHITELIST;

    static {
        Whitelist w = Whitelist.relaxed();
        w.addTags("figure", "figcaption", "video", "source", "hr", "del", "ins", "mark", "small", "center");
        w.addAttributes("img", "data-src", "data-original", "data-actualsrc", "data-lazy-src",
                "data-original-src", "data-echo", "data-url", "srcset", "alt", "title");
        w.addAttributes("a", "target", "rel");
        w.addAttributes("figure", "class");
        w.addAttributes("div", "class");
        w.addAttributes("span", "class");
        w.addAttributes("p", "class", "style");
        // v5.3.2: keep breadcrumb/category list classes so the cleaner can recognise a
        // single-link category list ("Big Tech") as navigation and drop it.
        w.addAttributes("ul", "class");
        w.addAttributes("ol", "class");
        // v4.3: tables are laid out by the reader's own CSS; keep only structural attributes
        // (fixed width/border/align attributes produced thick 3D outset frames and overflow).
        w.addAttributes("td", "colspan", "rowspan");
        w.addAttributes("th", "colspan", "rowspan");
        w.addProtocols("img", "src", "http", "https", "data");
        w.addProtocols("a", "href", "http", "https", "mailto");
        CONTENT_WHITELIST = w;
    }

    /**
     * v4.3: normalises untidy feed bodies (Word / WeChat / editor exports) so the reader
     * page renders with an even, Smartisan-like rhythm:
     * - drops empty spacer paragraphs / paragraphs that only hold &nbsp; or a line break;
     * - strips inline presentational colours, background colours and font sizes that fight
     *   the reader palette, plus fixed pixel widths/heights and arbitrary text alignment;
     * - un-wraps redundant single-child layout divs, folds consecutive divs that each hold
     *   only text into paragraphs, and splits divs whose only job is a line break;
     * - keeps every image inside a paragraph-less block, removes over-sized inline image
     *   dimensions (also handled for RSS img already) and drops tracking pixels.
     */
    private static void tidyMarkup(Document frag) {
        if (frag == null || frag.body() == null) return;
        // 1) remove invisible filler elements (empty p / div / span with only whitespace or &nbsp;)
        for (Element p : frag.body().select("p, div")) {
            if (p.hasAttr("data-rss-keep")) continue;
            String txt = p.text();
            if (txt == null) txt = "";
            txt = txt.replace('\u00a0', ' ').trim();
            if (txt.length() == 0 && p.select("img").size() == 0
                    && p.select("table").size() == 0 && p.select("video, hr, pre, blockquote, iframe").size() == 0) {
                p.remove();
            }
        }
        // 2) split <div> whose text is separated only by <br> line breaks into paragraphs
        //    (a div that contains any block-level child is left alone; note select() includes
        //    the element itself, so block children are checked explicitly via children()).
        for (Element d : new ArrayList<Element>(frag.body().select("div"))) {
            if (d.hasAttr("data-rss-keep")) continue;
            if (d.select("br").size() == 0) continue;
            if (d.text().replace('\u00a0', ' ').trim().length() == 0) continue;
            boolean hasBlockChild = false;
            Elements kids = d.children();
            for (int i = 0; i < kids.size(); i++) {
                String ct = kids.get(i).tagName().toLowerCase(Locale.US);
                if (ct.equals("div") || ct.equals("p") || ct.equals("table") || ct.equals("img")
                        || ct.equals("ul") || ct.equals("ol") || ct.equals("blockquote") || ct.equals("pre")
                        || ct.equals("h1") || ct.equals("h2") || ct.equals("h3") || ct.equals("h4")
                        || ct.equals("h5") || ct.equals("h6") || ct.equals("figure") || ct.equals("section")
                        || ct.equals("article") || ct.equals("hr") || ct.equals("video")
                        || ct.equals("iframe") || ct.equals("thead") || ct.equals("tbody")) {
                    hasBlockChild = true;
                    break;
                }
            }
            if (hasBlockChild) continue;
            String html = d.html();
            // <br>, <br/>, <br /> → paragraph boundaries
            String[] parts = html.split("(?i)<br\\s*/?>");
            if (parts.length > 1) {
                List<String> outParts = new ArrayList<String>();
                for (String part : parts) {
                    String t = Jsoup.parse(part).text().trim();
                    if (t.length() > 0) outParts.add(part);
                }
                if (outParts.size() > 1) {
                    Document tmp = Jsoup.parseBodyFragment("");
                    org.jsoup.nodes.Element holder = tmp.body();
                    for (String part : outParts) {
                        org.jsoup.nodes.Element p = holder.appendElement("p");
                        p.html(part);
                    }
                    for (Element np : new ArrayList<Element>(holder.children())) {
                        d.before(np.outerHtml());
                    }
                    d.remove();
                }
            }
        }
        // 3) strip inline styling that conflicts with the reader's typography
        for (Element el : frag.body().getAllElements()) {
            String tag = el.tagName().toLowerCase();
            el.removeAttr("data-rss-keep");
            if (el.hasAttr("align")) el.removeAttr("align");
            if (el.hasAttr("background")) el.removeAttr("background");
            if (el.hasAttr("bgcolor")) el.removeAttr("bgcolor");
            if (el.hasAttr("face") || el.hasAttr("size") || el.hasAttr("color")) {
                el.removeAttr("face");
                el.removeAttr("size");
                el.removeAttr("color");
            }
            if (tag.equals("table") || tag.equals("tr") || tag.equals("td") || tag.equals("th")
                    || tag.equals("tbody") || tag.equals("thead") || tag.equals("tfoot")) {
                el.removeAttr("width");
                el.removeAttr("height");
                el.removeAttr("border");
                el.removeAttr("align");
                el.removeAttr("valign");
                el.removeAttr("bgcolor");
                el.removeAttr("frame");
                el.removeAttr("rules");
                el.removeAttr("cellpadding");
                el.removeAttr("cellspacing");
            }
            if (tag.equals("img")) {
                String src = el.attr("src");
                String w = el.attr("width").trim();
                String h = el.attr("height").trim();
                // tracking pixels (1x1 images) are never content
                if (("1".equals(w) || "0".equals(w)) && ("1".equals(h) || "0".equals(h))) {
                    el.remove();
                    continue;
                }
                // v7.2ad: drop visitor-counter / hit-badge decorations from the body
                if (isCounterImage(src)) {
                    Element holder = el.parent();
                    el.remove();
                    // a paragraph that only held the counter must not leave an empty gap
                    if (holder != null && "p".equals(holder.tagName().toLowerCase(Locale.US))
                            && holder.select("img, video, iframe, table, hr").isEmpty()
                            && holder.text().replace('\u00a0', ' ').trim().length() == 0
                            && holder.parent() != null) {
                        holder.remove();
                    }
                    continue;
                }
                // keep only src/alt/title; the CSS sizes images proportionally
                String alt = el.attr("alt");
                String title = el.attr("title");
                List<String> attrs = new ArrayList<String>();
                for (org.jsoup.nodes.Attribute at : el.attributes()) attrs.add(at.getKey());
                for (String k : attrs) el.removeAttr(k);
                if (src != null) el.attr("src", src);
                if (alt != null && alt.length() > 0) el.attr("alt", alt);
                if (title != null && title.length() > 0) el.attr("title", title);
                continue;
            }
            if (el.hasAttr("style")) {
                String style = el.attr("style");
                String cleaned = stripConflictStyles(style, tag);
                if (cleaned.length() == 0) el.removeAttr("style");
                else el.attr("style", cleaned);
            }
        }
        // 4) collapse a div that wraps exactly one block-level child and has no own text
        for (Element d : new ArrayList<Element>(frag.body().select("div, section, article"))) {
            if (d.parent() == null) continue;
            if (d.text().trim().length() > 0 && d.ownText().trim().length() > 0) continue;
            Elements kids = d.children();
            if (kids.size() == 1) {
                Element only = kids.first();
                String t = only.tagName().toLowerCase();
                if (t.equals("div") || t.equals("p") || t.equals("section") || t.equals("article")
                        || t.equals("table") || t.equals("img") || t.equals("figure")
                        || t.equals("ul") || t.equals("ol") || t.equals("blockquote") || t.equals("pre")) {
                    if (d.ownText().trim().length() == 0) {
                        d.replaceWith(only);
                    }
                }
            }
        }
        // 5) remove trailing <br> directly under body
        try {
            Elements bodyKids = frag.body().children();
            for (int i = bodyKids.size() - 1; i >= 0; i--) {
                Element c = bodyKids.get(i);
                if (!"br".equals(c.tagName().toLowerCase())) break;
                c.remove();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Removes inline style declarations that would override the reader's own typography. */
    private static String stripConflictStyles(String style, String tag) {
        if (style == null || style.length() == 0) return "";
        StringBuilder out = new StringBuilder();
        String[] decls = style.split(";");
        for (String decl : decls) {
            int c = decl.indexOf(':');
            if (c <= 0) continue;
            String prop = decl.substring(0, c).trim().toLowerCase(Locale.US);
            String val = decl.substring(c + 1).trim();
            if (prop.length() == 0 || val.length() == 0) continue;
            if (prop.equals("color") || prop.equals("background") || prop.equals("background-color")
                    || prop.equals("background-image") || prop.equals("font-size") || prop.equals("font-family")
                    || prop.equals("font-weight") || prop.equals("line-height") || prop.equals("letter-spacing")
                    || prop.equals("text-align") || prop.equals("text-indent") || prop.equals("word-spacing")
                    || prop.equals("width") || prop.equals("min-width") || prop.equals("max-width")
                    || prop.equals("height") || prop.equals("min-height") || prop.equals("max-height")
                    || prop.equals("padding") || prop.equals("padding-left") || prop.equals("padding-right")
                    || prop.equals("padding-top") || prop.equals("padding-bottom")
                    || prop.equals("margin") || prop.equals("margin-left") || prop.equals("margin-right")
                    || prop.equals("margin-top") || prop.equals("margin-bottom")
                    || prop.equals("border") || prop.equals("border-color") || prop.equals("border-width")
                    || prop.equals("box-shadow") || prop.equals("text-shadow") || prop.equals("float")
                    || prop.equals("display") || prop.equals("position")) {
                continue;
            }
            if (prop.equals("white-space") && !val.contains("pre")) continue;
            if (out.length() > 0) out.append(';');
            out.append(prop).append(':').append(val);
        }
        return out.toString();
    }

    /**
     * Sanitizes article body HTML while resolving relative URLs against base.
     */
    public static String sanitize(String bodyHtml, String base) {
        if (bodyHtml == null) return "";
        String html = bodyHtml;
        // Lazy-loaded images: copy data-src/data-original into src before cleaning.
        try {
            Document frag = Jsoup.parseBodyFragment(html, base);
            for (Element img : frag.select("img")) {
                String src = img.attr("src");
                // v5.3.2: lazy-load attributes seen in the wild (Engadget data-lazy-src, ...)
                String dataSrc = "";
                for (String attr : new String[]{"data-src", "data-original", "data-actualsrc", "data-lazy-src",
                        "data-original-src", "data-echo", "data-url"}) {
                    dataSrc = img.attr(attr).trim();
                    if (dataSrc.length() > 0) break;
                }
                if ((src == null || src.length() == 0 || src.startsWith("data:")) && dataSrc.length() > 0) {
                    img.attr("src", dataSrc);
                }
                img.removeAttr("data-src");
                img.removeAttr("data-original");
                img.removeAttr("data-actualsrc");
                img.removeAttr("data-lazy-src");
                img.removeAttr("data-original-src");
                img.removeAttr("data-echo");
                img.removeAttr("data-url");
                // v4.1: drop fixed pixel dimensions so the image scales proportionally
                // (height:auto in app.css); stale width/height pairs from feeds were
                // stretching images under max-width:100%.
                img.removeAttr("width");
                img.removeAttr("height");
                img.removeAttr("style");
            }
            for (Element a : frag.select("a")) {
                String href = a.attr("href");
                if (href.startsWith("javascript:")) a.removeAttr("href");
            }
            // v4.3: tidy messy feed markup before whitespace cleaning so the reading page
            // keeps a consistent rhythm (see the app.css normalisation rules as well).
            tidyMarkup(frag);
            html = frag.body().html();
        } catch (Exception ignored) {
        }
        try {
            return Jsoup.clean(html, base == null ? "" : base, CONTENT_WHITELIST);
        } catch (Exception e) {
            return "";
        }
    }

    /** Converts HTML to a short plain-text summary. */
    public static String summaryFrom(String html) {
        if (html == null || html.length() == 0) return "";
        String text;
        try {
            text = Jsoup.parse(html).text();
        } catch (Exception e) {
            text = html.replaceAll("<[^>]+>", " ");
        }
        if (text == null) return "";
        text = text.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        if (text.length() > 180) text = text.substring(0, 180) + "…";
        return text;
    }

    public static String plainText(String html) {
        if (html == null || html.length() == 0) return "";
        try {
            String t = Jsoup.parse(html).text();
            return t == null ? "" : t.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        } catch (Exception e) {
            return html.replaceAll("<[^>]+>", " ").trim();
        }
    }

    public static long parseDate(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.length() == 0) return 0L;
        // Normalize: collapse multiple spaces
        s = s.replaceAll("\\s+", " ");
        for (String p : DATE_PATTERNS) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
                f.setLenient(true);
                Date d = f.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {
            }
        }
        // numeric timestamp
        try {
            long v = Long.parseLong(s);
            if (v > 0 && v < 100000000000L) v *= 1000L;
            return v;
        } catch (Exception ignored) {
        }
        return 0L;
    }
}
