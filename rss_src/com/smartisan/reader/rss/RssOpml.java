package com.smartisan.reader.rss;

import android.content.Context;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * v5.5.7: OPML 2.0 export / import for subscriptions.
 * Export writes one top-level outline per subscription in the default group and one folder
 * outline per named category (ordered like the home tab bar). Import accepts nested
 * outlines, maps the nearest folder outline to the feed's category and skips feeds whose
 * xmlUrl is already subscribed.
 */
public final class RssOpml {

    /** One subscription parsed from an OPML file. */
    public static class Entry {
        public String title = "";
        public String xmlUrl = "";
        public String htmlUrl = "";
        public String category = "";
    }

    /** Result counters of an import run. */
    public static class ImportResult {
        public int added;
        public int skipped;
        public int failed;
    }

    private RssOpml() {
    }

    /** Returns the feeds ordered by category tab order followed by any remaining feeds. */
    public static List<RssFeed> orderedFeeds(Context ctx) {
        List<RssFeed> out = new ArrayList<RssFeed>();
        if (ctx == null) return out;
        try {
            RssStore store = RssStore.get(ctx);
            List<RssFeed> feeds = store.getFeeds();
            Set<Long> used = new HashSet<Long>();
            for (String c : store.getCategories()) {
                String cat = RssStore.normalizeCategory(c);
                for (RssFeed f : feeds) {
                    if (f == null) continue;
                    if (cat.equals(RssStore.normalizeCategory(f.category)) && used.add(Long.valueOf(f.id))) {
                        out.add(f);
                    }
                }
            }
            for (RssFeed f : feeds) {
                if (f != null && used.add(Long.valueOf(f.id))) out.add(f);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static String exportXml(Context ctx) {
        return buildXml(orderedFeeds(ctx), System.currentTimeMillis());
    }

    /** Pure builder: grouped OPML document for the given feeds (first-seen category order). */
    public static String buildXml(List<RssFeed> feeds, long now) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<opml version=\"2.0\">\n");
        sb.append("  <head>\n");
        sb.append("    <title>").append(escape("锤子阅读 RSS 订阅")).append("</title>\n");
        String date = "";
        try {
            date = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(new Date(now));
        } catch (Throwable ignored) {
        }
        if (date.length() > 0) sb.append("    <dateCreated>").append(escape(date)).append("</dateCreated>\n");
        sb.append("  </head>\n  <body>\n");

        LinkedHashMap<String, List<RssFeed>> groups = new LinkedHashMap<String, List<RssFeed>>();
        if (feeds != null) {
            for (RssFeed f : feeds) {
                if (f == null || f.url == null || f.url.trim().length() == 0) continue;
                String cat = RssStore.normalizeCategory(f.category);
                List<RssFeed> list = groups.get(cat);
                if (list == null) {
                    list = new ArrayList<RssFeed>();
                    groups.put(cat, list);
                }
                list.add(f);
            }
        }
        // v5.5.7: top-level feeds (default group) are written first, then named folders.
        List<RssFeed> top = groups.get(RssStore.DEFAULT_CATEGORY);
        if (top != null) {
            for (RssFeed f : top) appendFeed(sb, f, "    ");
        }
        for (Map.Entry<String, List<RssFeed>> g : groups.entrySet()) {
            String cat = g.getKey();
            if (cat.length() == 0) continue;
            String c = escape(cat);
            sb.append("    <outline text=\"").append(c).append("\" title=\"").append(c).append("\">\n");
            for (RssFeed f : g.getValue()) appendFeed(sb, f, "      ");
            sb.append("    </outline>\n");
        }
        sb.append("  </body>\n</opml>\n");
        return sb.toString();
    }

    private static void appendFeed(StringBuilder sb, RssFeed f, String indent) {
        String url = f.url == null ? "" : f.url.trim();
        String title = f.title == null ? "" : f.title.trim();
        if (title.length() == 0) title = url;
        sb.append(indent).append("<outline type=\"rss\" text=\"").append(escape(title))
                .append("\" title=\"").append(escape(title))
                .append("\" xmlUrl=\"").append(escape(url)).append("\"");
        if (f.siteUrl != null && f.siteUrl.trim().length() > 0) {
            sb.append(" htmlUrl=\"").append(escape(f.siteUrl.trim())).append("\"");
        }
        sb.append("/>\n");
    }

    /** Escapes XML text / attribute values so titles with quotes or angle brackets survive. */
    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&':
                    b.append("&amp;");
                    break;
                case '<':
                    b.append("&lt;");
                    break;
                case '>':
                    b.append("&gt;");
                    break;
                case '"':
                    b.append("&quot;");
                    break;
                case '\'':
                    b.append("&apos;");
                    break;
                default:
                    if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') b.append(' ');
                    else b.append(c);
            }
        }
        return b.toString();
    }

    /** Parses an OPML document into feed entries, skipping non-http outlines and duplicates. */
    public static List<Entry> parseXml(String xml) {
        if (xml == null) throw new IllegalArgumentException("empty OPML");
        String s = xml;
        if (s.length() > 0 && s.charAt(0) == '\uFEFF') s = s.substring(1);
        if (s.trim().length() == 0) throw new IllegalArgumentException("empty OPML");
        Document doc;
        try {
            doc = Jsoup.parse(s, "", Parser.xmlParser());
        } catch (Throwable t) {
            throw new IllegalArgumentException("invalid XML");
        }
        List<Entry> out = new ArrayList<Entry>();
        Set<String> seen = new HashSet<String>();
        for (Element el : doc.getAllElements()) {
            if (!"outline".equalsIgnoreCase(el.tagName())) continue;
            String rawUrl = attr(el, "xmlUrl");
            if (rawUrl == null || rawUrl.length() == 0) continue;
            String url = normalizeUrl(rawUrl);
            if (url == null) continue;
            if (!seen.add(url)) continue;
            Entry e = new Entry();
            e.xmlUrl = url;
            String title = attr(el, "text");
            if (title == null || title.length() == 0) title = attr(el, "title");
            e.title = title == null ? "" : title;
            String html = attr(el, "htmlUrl");
            e.htmlUrl = html == null ? "" : html;
            e.category = findCategory(el);
            out.add(e);
        }
        return out;
    }

    private static String attr(Element el, String name) {
        if (el == null) return null;
        for (Attribute a : el.attributes()) {
            if (name.equalsIgnoreCase(a.getKey())) {
                String v = a.getValue();
                return v == null ? null : v.trim();
            }
        }
        return null;
    }

    /** Nearest ancestor outline without xmlUrl acts as the folder; its text/title is the category. */
    private static String findCategory(Element el) {
        Element p = el.parent();
        while (p != null) {
            if ("outline".equalsIgnoreCase(p.tagName())) {
                String u = attr(p, "xmlUrl");
                if (u == null || u.length() == 0) {
                    String t = attr(p, "text");
                    if (t == null || t.length() == 0) t = attr(p, "title");
                    return RssStore.normalizeCategory(t == null ? "" : t);
                }
            }
            p = p.parent();
        }
        return "";
    }

    /** Trims and accepts http(s) (+ legacy feed://) URLs; returns null for anything else. */
    public static String normalizeUrl(String raw) {
        if (raw == null) return null;
        String u = raw.trim();
        if (u.length() == 0) return null;
        String lower = u.toLowerCase(Locale.US);
        if (lower.startsWith("feed://")) return "http://" + u.substring(7);
        if (lower.startsWith("http://")) return "http://" + u.substring(7);
        if (lower.startsWith("https://")) return "https://" + u.substring(8);
        return null;
    }

    /** Imports parsed entries into the store; existing xmlUrls are skipped, never duplicated. */
    public static ImportResult importInto(Context ctx, List<Entry> entries) {
        ImportResult res = new ImportResult();
        if (ctx == null || entries == null) return res;
        RssStore store = RssStore.get(ctx);
        for (Entry e : entries) {
            if (e == null || e.xmlUrl == null || e.xmlUrl.length() == 0) {
                res.failed++;
                continue;
            }
            try {
                if (store.findFeedByUrl(e.xmlUrl) != null) {
                    res.skipped++;
                    continue;
                }
                String title = e.title == null || e.title.length() == 0 ? e.xmlUrl : e.title;
                long id = store.addFeed(e.xmlUrl, title, e.htmlUrl == null ? "" : e.htmlUrl, e.category);
                if (id > 0) res.added++;
                else res.failed++;
            } catch (Throwable t) {
                res.failed++;
            }
        }
        return res;
    }
}
