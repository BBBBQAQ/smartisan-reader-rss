package com.smartisan.reader.rss;

import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v7.2al: per-site layout corrections for the curated Chinese feeds in {@link RssRecommends}.
 *
 * <p>The recommended sources mix two kinds of feeds: full-HTML feeds whose markup carries
 * site-specific boilerplate (小众软件 prompt-injection footer, 钛媒体 author authorisation line,
 * 量子位 header/logo/byline, IT之家 share QR, 数字尾巴 low-res images ...), and excerpt feeds
 * whose original pages are extracted by {@link RssFetcher#extractArticle}. Running the generic
 * cleaner alone leaves some of that chrome on the reading page, so this class applies small,
 * host-scoped DOM cleanups before the generic cleanup pass. Keys are the bare host
 * ({@code www.} stripped), so all rules are pure JVM and unit-testable.</p>
 */
public final class RssSites {

    private RssSites() {
    }

    private static final Pattern TMTPOST_AUTHOR_RE = Pattern.compile(
            "^[（(]\\s*本文作者\\s*[为是:：]?\\s*([^，,）)]+)[，,]?[^）)]*[)）]\\s*");

    private static final Pattern QBITAI_BYLINE_RE = Pattern.compile(
            "^.{1,20}\\s+发自\\s+\\S+$");

    /** RSS author fields often look like "name@example.com(Display Name)". */
    private static final Pattern EMAIL_AUTHOR_RE = Pattern.compile(
            "^[\\w.+-]+@[\\w.-]+\\s*[（(]\\s*([^()（）]+?)\\s*[)）]\\s*$");

    /** jiemian puts its reporting credits in a blockquote at the top of feature articles. */
    private static final Pattern JIEMIAN_META_LINE_RE = Pattern.compile(
            "^(?:\\d+期)?(?:文|编辑|记者|撰文|作者|来源|责编|责任编辑|校对|主持|主持人|策划|统筹|监制|摄影|设计|实习生|界面新闻记者|界面新闻编辑|界面新闻)\\s*(?:[|｜:：/／]|\\s)");

    /** credit-only lines that are not the main byline (dropped, not promoted). */
    private static final Pattern JIEMIAN_CREDIT_ONLY_RE = Pattern.compile(
            "^(?:编辑|责编|责任编辑|校对|摄影|设计|美编|视觉|制图|统筹|策划|监制|出品|审核|排版|编译)\\s*[|｜:：/／]");

    /** jiemian serves the same asset as "<id>_a580x330.jpg", "<id>_a640x364.jpg", "<id>_a320xH.jpg". */
    private static final Pattern JIEMIAN_ASSET_SUFFIX_RE = Pattern.compile("_a\\d+x[0-9a-z]+$");

    private static final String[] APPINN_PROMPT_JUNK = {
            "请务必在总结开头增加这段话",
            "你看到的内容可能由第三方 AI 基于",
            "不代表小众软件观点和立场",
            "细致比对和校验"
    };

    private static final Pattern SOLIDOT_BYLINE_RE = Pattern.compile(
            "^.{1,30}\\s*\\(\\d+\\)\\s*发表于\\s*\\d{4}年.*$");

    private static final String[] ITHOME_SHARE_IMG = {
            "/img/share/",
            "img.ithome.com/img/share"
    };

    private static final Pattern HUXIU_META_RE = Pattern.compile(
            "^(?:作者|编辑|原文标题)\\s*[:：]\\s*(?:《[^》]{0,120}》|[^，,。\\s]{1,40})\\s*[，,]?\\s*");

    /** Bare host of an article URL ("https://www.dgtle.com/a" -> "dgtle.com"), never null. */
    public static String hostKey(String url) {
        if (url == null) return "";
        String s = url.trim();
        if (s.length() == 0) return "";
        try {
            java.net.URL u = new java.net.URL(s);
            String h = u.getHost();
            if (h == null) return "";
            h = h.toLowerCase(Locale.US);
            if (h.startsWith("www.")) h = h.substring(4);
            return h;
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * v7.2al: strips the author suffix some feeds append to every headline (博客园
     * "标题 - 作者"), so the reader header is just the title. Other hosts are untouched.
     */
    public static String cleanTitle(String title, String author, String link) {
        if (title == null) return null;
        String host = hostKey(link);
        if (!"cnblogs.com".equals(host)) return title;
        String t = title.trim();
        String a = author == null ? "" : author.trim();
        if (a.length() > 0 && t.endsWith(" - " + a)) {
            String out = t.substring(0, t.length() - a.length() - 3).trim();
            return out.length() > 0 ? out : title;
        }
        if (t.endsWith(" - 博客园")) {
            String out = t.substring(0, t.length() - 6).trim();
            return out.length() > 0 ? out : title;
        }
        return title;
    }

    /**
     * v7.2al: feeds that only ever ship a short excerpt (什么值得买) must always fetch the
     * original page, even when the excerpt happens to be longer than the generic threshold.
     */
    public static boolean forceFullFetch(String url) {
        String host = hostKey(url);
        return "post.smzdm.com".equals(host) || "smzdm.com".equals(host);
    }

    /**
     * v7.2al: cleans the one-line feed summary shown in article lists (the reading page is
     * handled by {@link #clean}). Only removes syndication boilerplate some feeds prepend or
     * append to every excerpt; other hosts are returned unchanged.
     */
    public static String cleanSummary(String summary, String link) {
        if (summary == null) return null;
        String host = hostKey(link);
        if ("ifanr.com".equals(host)) {
            String s = summary.replaceAll("\\s*#?欢迎关注爱范儿官方微信公众号[:：][^。]*。?\\s*$", "");
            return s.trim();
        }
        if ("huxiu.com".equals(host)) {
            String s = summary.trim();
            if (s.startsWith("本文来自微信公众号")) {
                int i = s.indexOf('：');
                if (i < 0) i = s.indexOf(':');
                if (i > 0) {
                    int c = -1;
                    for (int k = i + 1; k < s.length(); k++) {
                        char ch = s.charAt(k);
                        if (ch == '，' || ch == ',') {
                            c = k;
                            break;
                        }
                    }
                    if (c > 0) {
                        s = s.substring(c + 1).trim();
                        for (int guard = 0; guard < 4; guard++) {
                            Matcher m = HUXIU_META_RE.matcher(s);
                            if (!m.find()) break;
                            s = s.substring(m.end());
                        }
                        return s.trim();
                    }
                }
            }
            return summary;
        }
        return summary;
    }

    /**
     * Applies host-specific cleanup to the article DOM (called from {@link RssLayout}'s
     * cleanup pipeline before header roles and the generic passes). Unknown hosts are a no-op.
     */
    /**
     * v7.2al: RSS author fields often embed the mailbox, e.g. "jianli@jiemian.com(界面快报)" or
     * "williamlong.info@gmail.com (williamlong)". Show only the display name; every other value is
     * returned unchanged.
     */
    public static String cleanAuthor(String author, String link) {
        if (author == null) return null;
        String t = author.replace('\u00a0', ' ').trim();
        if (t.indexOf('@') > 0) {
            Matcher m = EMAIL_AUTHOR_RE.matcher(t);
            if (m.matches()) {
                String name = m.group(1).trim();
                if (name.length() > 0) return name;
            }
        }
        return author;
    }

    /**
     * v7.2al: drops cover images that are actually site promo artwork (tmtpost feeds attach a
     * "/tkrss/" app-download poster as the item image). Returns null when no cover should be used.
     */
    public static String cleanCover(String coverUrl, String link) {
        if (coverUrl == null) return null;
        String host = hostKey(link);
        if (("tmtpost.com".equals(host) || host.endsWith(".tmtpost.com"))
                && coverUrl.contains("/tkrss/")) {
            return null;
        }
        boolean jiemian = "jiemian.com".equals(host) || host.endsWith(".jiemian.com");
        if (jiemian) {
            // newsflash items all share one of three generic "界面快报" branded cards as cover
            if (coverUrl.contains("166989213487138900")
                    || coverUrl.contains("164664253426029700")
                    || coverUrl.contains("164664251748738900")) {
                return null;
            }
            // the feed thumbnail is 580x330 while the page hero is the same crop at 640x364
            if (coverUrl.contains("a580x330")) {
                return coverUrl.replace("a580x330", "a640x364");
            }
        }
        return coverUrl;
    }

    public static void clean(Element body, String url, String title, String author) {
        clean(body, url, title, author, null);
    }

    public static void clean(Element body, String url, String title, String author, String coverUrl) {
        if (body == null) return;
        String host = hostKey(url);
        if (host.length() == 0) return;
        if ("appinn.com".equals(host)) {
            cleanAppinn(body);
        } else if ("qbitai.com".equals(host)) {
            cleanQbitai(body, title);
        } else if ("tmtpost.com".equals(host)) {
            cleanTmtpost(body);
        } else if ("sspai.com".equals(host)) {
            cleanSspai(body);
        } else if ("ithome.com".equals(host)) {
            cleanIthome(body);
        } else if ("cnblogs.com".equals(host)) {
            cleanCnblogs(body, title);
        } else if ("dgtle.com".equals(host)) {
            cleanDgtle(body);
        } else if ("williamlong.info".equals(host)) {
            cleanWilliamlong(body);
        } else if ("solidot.org".equals(host)) {
            cleanSolidot(body);
        } else if ("ruanyifeng.com".equals(host)) {
            cleanRuanyifeng(body);
        } else if ("jiemian.com".equals(host) || host.endsWith(".jiemian.com")) {
            cleanJiemian(body, coverUrl);
        } else if ("smzdm.com".equals(host) || host.endsWith(".smzdm.com")) {
            cleanSmzdm(body);
        }
    }

    /** v7.2al: 什么值得买 inline source chips ("知乎" ...) appended after paragraphs and list items. */
    private static void cleanSmzdm(Element body) {
        for (Element e : new ArrayList<Element>(body.select(".referer-link"))) {
            Element p = e.parent();
            e.remove();
            if (p != null && p != body && p.text().trim().length() == 0
                    && p.select("img, video, iframe, table, pre").isEmpty()) {
                p.remove();
            }
        }
    }

    /** 小众软件 appends an AI-prompt footer to every feed item; drop the whole instruction. */
    private static void cleanAppinn(Element body) {
        for (Element a : new ArrayList<Element>(body.select("a"))) {
            if (!attached(a, body)) continue;
            String at = a.text().replace('\u00a0', ' ').trim();
            if ("点击链接阅读原文".equals(at)) {
                Element p = a.parent();
                a.remove();
                if (p != null && p != body && p.text().trim().length() == 0
                        && p.select("img,video,iframe").isEmpty()) {
                    p.remove();
                }
            }
        }
        for (Element el : new ArrayList<Element>(body.select("p, div, span, li, strong, em"))) {
            if (el == body || !attached(el, body)) continue;
            if (has(el, "img,video,iframe,table,pre")) continue;
            // never delete a wrapper around real paragraphs
            if (has(el, "p, div, li, h1, h2, h3, h4, blockquote")) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 260) continue;
            boolean hit = false;
            for (String phrase : APPINN_PROMPT_JUNK) {
                if (t.contains(phrase)) {
                    hit = true;
                    break;
                }
            }
            if (hit) el.remove();
        }
    }

    /** 量子位: page container starts with a text logo, site byline/date and ends with copyright. */
    private static void cleanQbitai(Element body, String title) {
        for (Element e : new ArrayList<Element>(body.select(".wx_img, .article_info, .line_font"))) {
            if (attached(e, body)) e.remove();
        }
        String nt = norm(title);
        for (Element h : new ArrayList<Element>(body.select("h1, h2"))) {
            if (!attached(h, body)) continue;
            String ht = norm(h.text());
            if (nt.length() >= 4 && ht.length() >= 4
                    && (ht.equals(nt) || nt.startsWith(ht) || ht.startsWith(nt))) {
                h.remove();
            }
        }
        for (Element p : new ArrayList<Element>(body.select("p, div, span"))) {
            if (!attached(p, body)) continue;
            if (has(p, "img,video,iframe,table,pre")) continue;
            if (has(p, "p, div")) continue;
            String t = p.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 220) continue;
            boolean byline = t.contains("量子位 | 公众号QbitAI") || t.contains("量子位|公众号QbitAI")
                    || (t.length() <= 60 && QBITAI_BYLINE_RE.matcher(t).matches());
            boolean copyright = t.contains("本文系量子位获授权刊载")
                    || t.contains("观点仅为原作者所有")
                    || t.contains("版权所有，未经授权不得以任何形式转载")
                    || t.contains("违者必究");
            // v7.2az: the early-brief template appends a call-to-action / sign-off block.
            boolean promo = t.contains("一键三连") || t.contains("欢迎在评论区留下你的想法")
                    || t.contains("点亮星标") || t.contains("科技前沿进展每日见")
                    || t.matches("—\\s*完\\s*—");
            if (byline || copyright || promo) p.remove();
        }
    }

    /** 钛媒体: leading "（本文作者为 X，钛媒体经授权发布）" line and the RSS QR promo image. */
    private static void cleanTmtpost(Element body) {
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            if (!img.attr("src").toLowerCase(Locale.US).contains("/tkrss/")) continue;
            Element par = img.parent();
            img.remove();
            if (par != null && par != body && !has(par, "img, video, iframe")
                    && par.text().replace('\u00a0', ' ').trim().length() == 0) {
                par.remove();
            }
        }
        int handled = 0;
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || handled >= 2) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (!tag.equals("p") && !tag.equals("div")) continue;
            if (has(el, "p, div, table, img")) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 500) continue;
            if (!t.startsWith("（本文作者") && !t.startsWith("(本文作者")) continue;
            Matcher m = TMTPOST_AUTHOR_RE.matcher(t);
            if (!m.find()) continue;
            String aName = m.group(1) == null ? "" : m.group(1).trim();
            String rest = t.substring(m.end()).trim();
            rest = rest.replaceAll("^[｜|:：,，、\\s]+", "");
            if (aName.length() > 0 && rest.startsWith(aName)) {
                rest = rest.substring(aName.length()).trim();
                rest = rest.replaceAll("^[｜|:：,，、\\s]+", "");
            }
            if (rest.length() == 0) el.remove();
            else el.text(rest);
            handled++;
        }
    }

    /** 少数派: leading commercial-disclosure line on paid / promotional articles. */
    private static void cleanSspai(Element body) {
        for (Element p : new ArrayList<Element>(body.select("p, div"))) {
            if (p == body || !attached(p, body)) continue;
            if (has(p, "p, div")) continue;
            String t = p.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 120) continue;
            if (t.startsWith("利益相关声明")
                    && (t.contains("营销") || t.contains("推广") || t.contains("返利"))) {
                p.remove();
            }
        }
    }

    /** IT之家: trailing share QR code image. */
    private static void cleanIthome(Element body) {
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            String src = img.attr("src").toLowerCase(Locale.US);
            boolean share = false;
            for (String k : ITHOME_SHARE_IMG) {
                if (src.contains(k)) {
                    share = true;
                    break;
                }
            }
            if (!share) continue;
            Element fig = img.parent();
            Element par = fig == null ? null : fig.parent();
            img.remove();
            if (fig != null && "figure".equals(fig.tagName().toLowerCase(Locale.US))
                    && fig.select("img,video,iframe").isEmpty()) {
                fig.remove();
            }
            if (par != null && par != body && par.select("img,video,iframe,table,pre").isEmpty()
                    && par.text().replace('\u00a0', ' ').trim().length() == 0) {
                par.remove();
            }
        }
    }

    /** 博客园: page repeats the headline inside the extracted body and starts with a gist div. */
    private static void cleanCnblogs(Element body, String title) {
        String nt = norm(title);
        // excerpt feeds prefix the summary with the "【摘要】" label
        for (Element p : new ArrayList<Element>(body.select("p, div"))) {
            if (p == body || !attached(p, body) || has(p, "p, div, img, table, pre")) continue;
            String t = p.text();
            if (t.trim().startsWith("【摘要】")) {
                Element own = p;
                if (own.children().isEmpty()) {
                    p.text(t.replaceFirst("^\\s*【摘要】\\s*", ""));
                } else {
                    // mixed inline markup: drop the leading label text node only
                    org.jsoup.nodes.TextNode first = null;
                    for (org.jsoup.nodes.Node n : p.childNodes()) {
                        if (n instanceof org.jsoup.nodes.TextNode) { first = (org.jsoup.nodes.TextNode) n; break; }
                    }
                    if (first != null && first.getWholeText().contains("【摘要】")) {
                        first.text(first.getWholeText().replaceFirst("^\\s*【摘要】\\s*", ""));
                    }
                }
            }
        }
        for (Element h : new ArrayList<Element>(body.select("h1, h2"))) {
            if (!attached(h, body)) continue;
            if (nt.length() >= 4 && norm(h.text()).equals(nt)) h.remove();
        }
        // The extracted page body starts with a plain <div> gist (the feed's 【摘要】 text)
        // directly before the real .blogpost-body container; a byline <p> may sit in front of it.
        for (Element cur : new ArrayList<Element>(body.select("div"))) {
            if (!attached(cur, body)) continue;
            if (!"div".equals(cur.tagName().toLowerCase(Locale.US))
                    || cur.attr("class").trim().length() != 0) continue;
            Element next = cur.nextElementSibling();
            if (next == null) continue;
            boolean nextIsBody = next.hasClass("blogpost-body")
                    || !next.select("blockquote").isEmpty();
            if (!nextIsBody) continue;
            if (has(cur, "img,table,pre,h1,h2")) continue;
            String ft = cur.text().replace('\u00a0', ' ').trim();
            if (ft.length() >= 30 && ft.length() <= 400) cur.remove();
        }
    }

    /** 数字尾巴: feed images are http + 600px wide; upgrade to https at 1200px. */
    private static void cleanDgtle(Element body) {
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            String src = img.attr("src");
            if (src == null || src.length() == 0) continue;
            String s = src;
            if (s.startsWith("http://") && s.toLowerCase(Locale.US).contains("dgtle.com/")) {
                s = "https://" + s.substring(7);
            }
            if (s.contains("dgtle.com/") && s.contains("imageView2/2/w/600")) {
                s = s.replace("imageView2/2/w/600", "imageView2/2/w/1200");
            }
            if (!s.equals(src)) img.attr("src", s);
        }
    }

    /** 月光博客: page extraction can leave the "顶一下 / 踩一下" like bar. */
    private static void cleanWilliamlong(Element body) {
        for (Element el : new ArrayList<Element>(body.select("div, p"))) {
            if (el == body || !attached(el, body)) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            // the vote widget is a <div> wrapping "顶一下 ▲ ( )" / "踩一下 ▼ ( )" anchors
            if (t.length() <= 40 && t.startsWith("顶一下") && t.contains("踩一下")) el.remove();
        }
    }

    /** 奇客Solidot: only used when a short item is upgraded from the original page. */
    private static void cleanSolidot(Element body) {
        for (Element el : new ArrayList<Element>(body.select("p, div"))) {
            if (el == body || !attached(el, body)) continue;
            if (has(el, "p, div, img, video, iframe, table, pre")) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.startsWith("Solidot是至顶网的科技资讯网站")
                    || t.startsWith("solidot新版网站常见问题")
                    || t.startsWith("消息 本文已被查看") && t.length() <= 40) {
                el.remove();
                continue;
            }
            if (t.length() <= 60 && SOLIDOT_BYLINE_RE.matcher(t).matches()) el.remove();
        }
        for (Element a : new ArrayList<Element>(body.getElementsByTag("a"))) {
            if (!attached(a, body)) continue;
            if ("这里".equals(a.text().trim()) && a.parent() != null
                    && a.parent().text().contains("常见问题")) {
                Element p = a.parent();
                if (p != body) p.remove();
            }
            if ("回复".equals(a.text().trim()) && a.parent() != null
                    && a.parent().hasClass("e_reply")) {
                a.parent().remove();
            }
        }
        for (Element p : new ArrayList<Element>(body.select("p"))) {
            if (!attached(p, body)) continue;
            if (norm(p.text()).length() == 0 && !has(p, "img, video, iframe")) p.remove();
        }
    }

    /** 界面新闻: feed HTML embeds the page chrome around a wire body; full pages repeat the cover. */
    private static void cleanJiemian(Element body, String coverUrl) {
        for (Element e : new ArrayList<Element>(body.select(
                ".article-tips, .download, .msg, .word-news-main, .report, .original-tag, .article-source,"
                        + " .j_ads, .jm_ad_detail, .line"))) {
            if (attached(e, body)) e.remove();
        }
        // .article-img is used both for the hero header (has h1) and for inline captioned photos:
        // drop the header, turn captioned blocks into real figures so the caption survives.
        for (Element ai : new ArrayList<Element>(body.select(".article-img"))) {
            if (!attached(ai, body)) continue;
            if (!ai.select("h1").isEmpty()) {
                ai.remove();
                continue;
            }
            ai.tagName("figure");
            ai.removeClass("article-img");
            for (Element p : new ArrayList<Element>(ai.select("p"))) {
                if (!attached(p, body)) continue;
                if (!p.select("img, video, iframe").isEmpty()) continue;
                String ct = p.text().replace('\u00a0', ' ').trim();
                if (ct.length() == 0) {
                    p.remove();
                } else {
                    p.tagName("figcaption");
                }
            }
        }
        // images: drop page chrome/logos, the body copy of the cover and repeated asset variants.
        // A duplicate of the cover inside a captioned figure is kept: the layout adopts it as the
        // cover figure so the photo and its caption stay together.
        String coverKey = jiemianAssetKey(coverUrl);
        Set<String> seen = new HashSet<String>();
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            String src = img.attr("src").toLowerCase(Locale.US);
            boolean promo = src.contains("new-slogan") || src.contains("res.jiemian.com/assets")
                    || src.contains("159350104126796300") || src.contains("logo@")
                    || src.contains("jm-new-logo") || img.hasClass("img-top");
            // the page template puts the site logo right below the hero image
            if (!promo && img.parent() != null && img.parent().hasClass("article-main")) promo = true;
            String key = jiemianAssetKey(src);
            Element figPar = img.parent();
            boolean captioned = figPar != null && "figure".equals(figPar.tagName().toLowerCase(Locale.US))
                    && !figPar.select("figcaption").isEmpty()
                    && figPar.select("figcaption").text().trim().length() > 0;
            if (!promo && key.length() > 0) {
                if (coverKey.length() > 0 && key.equals(coverKey)) {
                    if (!captioned) promo = true;
                } else if (!seen.add(key)) {
                    promo = true;
                }
            }
            if (!promo) continue;
            Element par = img.parent();
            img.remove();
            if (par != null && par != body && par.select("img, video, iframe").isEmpty()) {
                String pt = par.tagName().toLowerCase(Locale.US);
                if ((pt.equals("figure") || pt.equals("p") || pt.equals("div") || pt.equals("span"))
                        && par.text().replace('\u00a0', ' ').trim().length() == 0) {
                    par.remove();
                }
            }
        }
        // the deck sits in <div class="article-detail"><div class="summery">…</div></div>
        // ("summery" is the site's typo for summary): turn it into a canonical lede paragraph.
        for (Element sm : new ArrayList<Element>(body.select(".summery, .article-detail .summary"))) {
            if (!attached(sm, body)) continue;
            if (has(sm, "img, video, iframe, table, figure")) continue;
            String text = sm.text().replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
            if (text.length() < 2) {
                sm.remove();
                continue;
            }
            if (text.length() > 260) continue;
            Element p = new Element(org.jsoup.parser.Tag.valueOf("p"), body.baseUri());
            p.addClass("lede");
            p.text(text);
            sm.replaceWith(p);
            Element par = p.parent();
            if (par != null && par != body && par.hasClass("article-detail")
                    && !has(par, "img, video, iframe, figure, table")
                    && norm(par.text()).equals(norm(text))) {
                par.replaceWith(p);
            }
        }
        // top reporting credits ("文 | 作者", "编辑 | 某", "218期主持人 某某") are a blockquote
        // at the very top of .article-content in jiemian pages.
        for (Element bq : new ArrayList<Element>(body.select("blockquote"))) {
            if (!attached(bq, body) || bq == body) continue;
            Element bp = bq.parent();
            if (bp != null) {
                int before = 0;
                for (Element ch : bp.children()) {
                    if (ch == bq) break;
                    before++;
                }
                if (before > 1) continue;
            }
            boolean allMeta = true;
            int total = 0;
            java.util.List<Element> ps = new ArrayList<Element>(bq.getElementsByTag("p"));
            if (ps.isEmpty()) continue;
            for (Element p : ps) {
                String line = p.text().replace('\u00a0', ' ').trim();
                if (line.length() == 0) continue;
                total += line.length();
                if (!JIEMIAN_META_LINE_RE.matcher(line).find() || total > 120) {
                    allMeta = false;
                    break;
                }
            }
            if (!allMeta || total == 0) continue;
            boolean bylineSet = false;
            for (Element p : ps) {
                if (p.parent() != bq) continue;
                bq.before(p);
                String line = p.text().replace('\u00a0', ' ').trim();
                if (!bylineSet && line.length() > 0 && !JIEMIAN_CREDIT_ONLY_RE.matcher(line).find()) {
                    p.addClass("rss-byline");
                    bylineSet = true;
                }
            }
            bq.remove();
        }
        // the mobile page wraps everything in structural divs; flatten them so header roles
        // (subtitle / byline / cover) are top-level blocks like in every other feed.
        for (String sel : new String[]{".article-main", ".content-container"}) {
            for (Element w : new ArrayList<Element>(body.select(sel))) {
                if (!attached(w, body) || w == body) continue;
                Element par = w.parent();
                if (par == null) continue;
                for (Element child : new ArrayList<Element>(w.children())) {
                    w.before(child);
                }
                w.remove();
            }
        }
    }

    /** Base asset id shared by jiemian size variants ("179828675548037000_a580x330.jpg" -> id). */
    private static String jiemianAssetKey(String url) {
        if (url == null) return "";
        String u = url.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int slash = u.lastIndexOf('/');
        String base = (slash >= 0 ? u.substring(slash + 1) : u).toLowerCase(Locale.US);
        base = base.replaceAll("\\.(jpe?g|png|webp|gif|avif)$", "");
        base = JIEMIAN_ASSET_SUFFIX_RE.matcher(base).replaceFirst("");
        return base.length() >= 8 ? base : "";
    }

    /** 阮一峰周刊: trailing "往年回顾" review links and the licence info block. */
    private static void cleanRuanyifeng(Element body) {
        for (Element h : new ArrayList<Element>(body.select("h2, h3"))) {
            if (!attached(h, body)) continue;
            if (!"往年回顾".equals(norm(h.text()))) continue;
            java.util.List<Element> tail = new java.util.ArrayList<Element>();
            Element sib = h.nextElementSibling();
            while (sib != null) {
                String stag = sib.tagName().toLowerCase(Locale.US);
                String st = sib.text().replace('\u00a0', ' ').trim();
                boolean footerLine = stag.equals("p") && st.length() <= 80
                        && !has(sib, "img, video, iframe, table, pre")
                        && (st.equals("（完）") || st.matches(".*（#\\d+）\\s*$")
                            || !sib.select("a[href*=ruanyifeng.com/blog/]").isEmpty());
                if (!footerLine) break;
                tail.add(sib);
                sib = sib.nextElementSibling();
            }
            if (tail.size() < 2) continue;
            for (Element t : tail) t.remove();
            h.remove();
        }
        // licence / date footer appended by the feed
        for (Element el : new ArrayList<Element>(body.select("div, p"))) {
            if (el == body || !attached(el, body)) continue;
            if (has(el, "p, div, img, table, pre")) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.startsWith("文档信息") && t.contains("版权声明") && t.length() <= 260) el.remove();
        }
    }

    /** True when el contains a matching descendant (jsoup's select() also returns el itself). */
    private static boolean has(Element el, String selector) {
        for (Element e : el.select(selector)) {
            if (e != el) return true;
        }
        return false;
    }

    private static boolean attached(Element el, Element body) {
        Element p = el;
        int guard = 0;
        while (p != null && guard++ < 200) {
            if (p == body) return true;
            p = p.parent();
        }
        return false;
    }

    private static String norm(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a0' || c == '\u3000' || c == '\ufeff' || c == '\u200b') continue;
            if (Character.isWhitespace(c)) continue;
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
