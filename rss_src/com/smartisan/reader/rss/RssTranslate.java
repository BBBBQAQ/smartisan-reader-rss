package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * v5.4: prepares the cleaned article HTML for paragraph-by-paragraph AI translation.
 *
 * Every translatable text block (paragraph, heading, quote, list) gets a {@code data-tr="i"}
 * attribute in document order and its plain text is collected into a list; the article page
 * translates those paragraphs one by one and injects a {@code .rss-tr} block right below the
 * matching source block (via the small JS helper emitted by the article page). Pure JVM
 * (jsoup only) so the behaviour is covered by the regression tests.
 */
public final class RssTranslate {

    /** Attribute stamped on every translatable source block (value = paragraph index). */
    public static final String ATTR = "data-tr";
    /** CSS class of the injected translation block. */
    public static final String CSS_CLASS = "rss-tr";

    /** Result of {@link #prepare(String)}. */
    public static final class Prepared {
        /** HTML with {@code data-tr} attributes added (same visual content). */
        public String html = "";
        /** Plain text of each translatable block, in document order. */
        public final List<String> paragraphs = new ArrayList<String>();
        /** v5.6.7: index of the article title when it was prepended (0), or -1 when absent. */
        public int titleIndex = -1;
    }

    private RssTranslate() {
    }

    /** Prepares the body blocks only (no article title). */
    public static Prepared prepare(String html) {
        return prepare(html, null);
    }

    /**
     * v5.6.7: prepares the article including its title. When the title has meaningful text it
     * becomes paragraph 0 and the title heading in the page is stamped with {@code data-tr="0"};
     * body blocks are numbered from 1 so their translations still land right below them.
     */
    public static Prepared prepare(String html, String title) {
        Prepared p = new Prepared();
        int next = 0;
        String t = cleanText(title);
        if (t.length() > 0 && hasMeaningfulText(t)) {
            p.titleIndex = 0;
            p.paragraphs.add(t);
            next = 1;
        }
        if (html == null) {
            p.html = "";
            return p;
        }
        if (html.trim().length() == 0) {
            p.html = html;
            return p;
        }
        Document doc;
        try {
            doc = Jsoup.parseBodyFragment(html);
        } catch (Throwable t2) {
            p.html = html;
            return p;
        }
        Element body = doc.body();
        if (body == null) {
            p.html = html;
            return p;
        }
        Elements blocks = body.select("p,h2,h3,h4,h5,h6,blockquote,ul,ol");
        int idx = next;
        for (Element el : blocks) {
            if (!isTranslatable(el)) continue;
            String text = cleanText(el.text());
            if (!hasMeaningfulText(text)) continue;
            el.attr(ATTR, String.valueOf(idx));
            p.paragraphs.add(text);
            idx++;
        }
        p.html = body.html();
        return p;
    }

    /**
     * Inserts translation blocks into prepared HTML (used when re-rendering a page that
     * already has cached translations). Blocks are inserted right after their source block,
     * so the reading order is: source paragraph, translation, next source paragraph.
     */
    public static String inject(String html, Map<Integer, String> translations) {
        if (html == null) return "";
        if (translations == null || translations.isEmpty() || html.trim().length() == 0) return html;
        Document doc;
        try {
            doc = Jsoup.parseBodyFragment(html);
        } catch (Throwable t) {
            return html;
        }
        Element body = doc.body();
        if (body == null) return html;
        for (Element el : body.select("[" + ATTR + "]")) {
            int idx;
            try {
                idx = Integer.parseInt(el.attr(ATTR).trim());
            } catch (Throwable t) {
                continue;
            }
            String tr = translations.get(idx);
            if (tr == null || tr.trim().length() == 0) continue;
            Element block = new Element(org.jsoup.parser.Tag.valueOf("div"), "");
            block.attr("class", CSS_CLASS);
            block.attr("data-tr-for", String.valueOf(idx));
            block.text(tr.trim());
            el.after(block);
        }
        return body.html();
    }

    /** True when the block is prose that should be translated as one unit. */
    private static boolean isTranslatable(Element el) {
        if (el == null) return false;
        String tag = el.tagName().toLowerCase(java.util.Locale.US);
        if (el.hasClass("rss-cap") || el.hasClass("rss-media") || el.hasClass("rss-table-wrap")
                || el.hasClass("rss-code-wrap") || el.hasClass("rss-video")
                || !el.select(".rss-video").isEmpty()) {
            return false;
        }
        if (!el.select("figcaption").isEmpty() || !el.select(".rss-cap").isEmpty()) {
            // a wrapper that merely contains a caption/image is not prose
            if (el.text().replace('\u00a0', ' ').trim().length() == 0) return false;
        }
        // never translate anything inside code, pre, figure, table or caption blocks
        for (Element parent : el.parents()) {
            String pt = parent.tagName().toLowerCase(java.util.Locale.US);
            if (pt.equals("pre") || pt.equals("code") || pt.equals("figure") || pt.equals("table")
                    || pt.equals("figcaption") || parent.hasClass("rss-cap")
                    || parent.hasClass("rss-video")) {
                return false;
            }
        }
        if (tag.equals("p")) {
            // paragraphs inside a quote/list are covered by the enclosing block
            for (Element parent : el.parents()) {
                String pt = parent.tagName().toLowerCase(java.util.Locale.US);
                if (pt.equals("blockquote") || pt.equals("li") || pt.equals("td") || pt.equals("th")) return false;
            }
            return true;
        }
        if (tag.equals("blockquote") || tag.equals("ul") || tag.equals("ol")) {
            // only the outermost quote/list block
            for (Element parent : el.parents()) {
                String pt = parent.tagName().toLowerCase(java.util.Locale.US);
                if (pt.equals("blockquote") || pt.equals("li") || pt.equals("ul") || pt.equals("ol")) return false;
            }
            return true;
        }
        if (tag.equals("h2") || tag.equals("h3") || tag.equals("h4") || tag.equals("h5") || tag.equals("h6")) {
            for (Element parent : el.parents()) {
                String pt = parent.tagName().toLowerCase(java.util.Locale.US);
                if (pt.equals("blockquote") || pt.equals("li")) return false;
            }
            return true;
        }
        return false;
    }

    private static String cleanText(String s) {
        if (s == null) return "";
        return s.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
    }

    /** At least two letters/digits, so punctuation-only or icon-only blocks are skipped. */
    private static boolean hasMeaningfulText(String t) {
        if (t == null || t.length() == 0) return false;
        int meaningful = 0;
        for (int i = 0; i < t.length(); i++) {
            if (Character.isLetterOrDigit(t.charAt(i))) meaningful++;
        }
        return meaningful >= 2;
    }

    // ---- v5.5.5: persisted AI caches ----

    /**
     * Stable signature of the AI settings that produced a cached translation or summary.
     * Only cache entries whose stored signature still matches are reused, so switching the
     * endpoint / model / prompt invalidates old results without a manual cache purge.
     */
    public static String cacheSig(String url, String model, String prompt) {
        String s = (url == null ? "" : url.trim()) + "\n"
                + (model == null ? "" : model.trim()) + "\n"
                + (prompt == null ? "" : prompt.trim());
        return s.length() + ":" + Integer.toHexString(s.hashCode());
    }

    /** v5.5.5: stable stamp of the paragraph list, so edited article text drops stale translations. */
    public static String paragraphsSig(java.util.List<String> paragraphs) {
        if (paragraphs == null || paragraphs.isEmpty()) return "0";
        StringBuilder sb = new StringBuilder();
        for (String p : paragraphs) {
            String s = p == null ? "" : p;
            sb.append(s.length()).append(':').append(s.hashCode()).append(';');
        }
        return paragraphs.size() + ":" + Integer.toHexString(sb.toString().hashCode());
    }

    /** Serializes a paragraph translation map (index -> text) into a compact JSON object. */
    public static String encodeMap(Map<Integer, String> map) {
        if (map == null || map.isEmpty()) return "";
        try {
            java.util.List<Integer> keys = new ArrayList<Integer>();
            for (Map.Entry<Integer, String> e : map.entrySet()) {
                if (e.getKey() == null || e.getKey() < 0) continue;
                String v = e.getValue();
                if (v == null || v.trim().length() == 0) continue;
                keys.add(e.getKey());
            }
            if (keys.isEmpty()) return "";
            java.util.Collections.sort(keys);
            org.json.JSONObject o = new org.json.JSONObject();
            for (Integer k : keys) o.put(String.valueOf(k), map.get(k));
            return o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Parses a persisted translation map; returns an empty map when the cache is unusable. */
    public static Map<Integer, String> decodeMap(String json) {
        Map<Integer, String> out = new java.util.HashMap<Integer, String>();
        if (json == null || json.trim().length() == 0) return out;
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                int idx;
                try {
                    idx = Integer.parseInt(k.trim());
                } catch (Throwable t) {
                    continue;
                }
                String v = o.optString(k, "");
                if (idx >= 0 && v != null && v.trim().length() > 0) out.put(idx, v);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
