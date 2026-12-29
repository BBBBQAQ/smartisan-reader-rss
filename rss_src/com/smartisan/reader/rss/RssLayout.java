package com.smartisan.reader.rss;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * v4.7: article layout engine (minimal edition).
 *
 * The reader only keeps three things from the original feed HTML:
 * 1) the title (centered, rendered by RssArticleActivity),
 * 2) the author (centered, rendered by RssArticleActivity),
 * 3) the body text and its images (cleaned of noise and placeholders).
 *
 * The per-feed plan is produced only by the deterministic rule analysis
 * ({@link #analyzeRule}): it describes which cleanup masks apply plus a few typography
 * hints. Old stored plans stay readable: unknown fields are ignored, and legacy plans
 * written by the removed AI layer (source != "rule") fall back to the default plan.
 */
public final class RssLayout {

    public static final int VER = 2;

    /** v5.0: 10 recognised content types. They only steer typography and protection, never rewrite text. */
    public static final String[] CONTENT_TYPES = {
            "news", "article", "review", "tutorial", "interview", "gallery", "video", "podcast", "mixed", "unknown"
    };
    public static final String[] CONTENT_TYPE_LABELS = {
            "新闻资讯", "普通文章", "产品评测", "教程指南", "访谈", "图集", "视频", "播客/音频", "混合内容", "未知"
    };

    // Legacy style names are still parsed/serialised by Plan for compatibility with stored
    // plans and the regression tests, but v5.3 only renders the unified rule typography.
    public static final String[] HEADING_STYLES = {"standard", "accent", "serif"};
    public static final String[] QUOTE_STYLES = {"bar", "soft", "plain"};
    public static final String[] IMAGE_STYLES = {"full", "rounded", "border"};
    public static final String[] TABLE_STYLES = {"line", "striped", "minimal"};
    public static final String[] DIVIDER_STYLES = {"line", "dots", "space"};

    // cleanup mask bits
    public static final int M_NONE = 0;
    public static final int M_DUPLICATE_TITLE = 1;
    public static final int M_FIRST_PARAGRAPH = 1 << 1;
    public static final int M_FIRST_IMAGE = 1 << 2;
    public static final int M_LAST_IMAGE = 1 << 3;
    public static final int M_RELATED = 1 << 4;
    public static final int M_PROMO = 1 << 5;
    public static final int M_AUTHOR_CARD = 1 << 6;
    public static final int M_NAV = 1 << 7;
    public static final int M_TAGS = 1 << 8;
    public static final int M_EMPTY = 1 << 9;
    public static final int M_HR = 1 << 10;
    public static final int M_LINKS = 1 << 11;
    /** v4.7: drop embedded-media placeholders such as "&lt;内嵌内容，请前往机核查看&gt;". */
    public static final int M_PLACEHOLDER = 1 << 12;
    /** v4.7: unwrap trailing "<a>查看全文</a>" / "阅读原文" links left in feed excerpts. */
    public static final int M_READMORE = 1 << 13;

    /** Always-on cleanup: obviously non-content blocks (byline lines are only dropped when they match the strict meta pattern). */
    public static final int M_DEFAULT = M_DUPLICATE_TITLE | M_FIRST_PARAGRAPH | M_RELATED | M_PROMO
            | M_AUTHOR_CARD | M_NAV | M_TAGS | M_EMPTY | M_PLACEHOLDER | M_READMORE;
    /** A per-feed (or default) layout plan. */
    public static final class Plan {
        public int ver = VER;
        public int fontSize = 1;
        public int density = 1;
        public String headingStyle = "standard";
        public String quoteStyle = "bar";
        public String imageStyle = "rounded";
        public String tableStyle = "line";
        public String dividerStyle = "line";
        /** -1 means "use the built-in default mask". */
        public int mask = -1;
        public String intro = "";
        /** always "rule"; only rule-based plans are produced since v5.1. */
        public String source = "rule";
        public long created;
        public long analyzedAt;
        public String contentType = "unknown";
    }

    private RssLayout() {
    }

    public static Plan defaultPlan() {
        Plan p = new Plan();
        p.mask = -1;
        p.source = "rule";
        p.contentType = "unknown";
        p.analyzedAt = System.currentTimeMillis();
        return p;
    }

    public static String contentTypeLabel(String type) {
        String t = type == null ? "unknown" : type;
        for (int i = 0; i < CONTENT_TYPES.length; i++) {
            if (CONTENT_TYPES[i].equals(t)) return CONTENT_TYPE_LABELS[i];
        }
        return CONTENT_TYPE_LABELS[CONTENT_TYPE_LABELS.length - 1];
    }

    public static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static String clip(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String pick(String v, String[] allowed, String def) {
        if (v != null) {
            String s = v.trim().toLowerCase(Locale.US);
            for (String a : allowed) {
                if (a.equals(s)) return a;
            }
        }
        return def;
    }

    // ------------------------------------------------------------------ plan JSON

    /**
     * v6.0: true when the stored JSON is a rule-based plan. Legacy AI-era plans (no source or
     * source other than "rule") return false so callers can drop them from storage / UI.
     */
    public static boolean isRulePlan(String json) {
        if (json == null) return false;
        String s = json.trim();
        int a = s.indexOf('{');
        int b = s.lastIndexOf('}');
        if (a < 0 || b <= a) return false;
        try {
            JSONObject o = new JSONObject(s.substring(a, b + 1));
            return "rule".equalsIgnoreCase(o.optString("source", ""));
        } catch (Throwable t) {
            return false;
        }
    }

    public static Plan parsePlan(String json) {
        if (json == null) return null;
        String s = json.trim();
        if (s.length() == 0) return null;
        int a = s.indexOf('{');
        int b = s.lastIndexOf('}');
        if (a < 0 || b <= a) return null;
        s = s.substring(a, b + 1);
        try {
            JSONObject o = new JSONObject(s);
            // v5.1: plans written by the removed AI layer (or raw AI output without a source)
            // are ignored as a whole; only rule plans ("source":"rule") are honoured.
            if (!"rule".equalsIgnoreCase(o.optString("source", ""))) {
                return defaultPlan();
            }
            Plan p = new Plan();
            p.ver = VER;
            p.fontSize = clamp(o.optInt("fontSize", 1), 0, 3);
            p.density = clamp(o.optInt("density", 1), 0, 2);
            p.headingStyle = pick(o.optString("headingStyle", "standard"), HEADING_STYLES, "standard");
            p.quoteStyle = pick(o.optString("quoteStyle", "bar"), QUOTE_STYLES, "bar");
            p.imageStyle = pick(o.optString("imageStyle", "rounded"), IMAGE_STYLES, "rounded");
            p.tableStyle = pick(o.optString("tableStyle", "line"), TABLE_STYLES, "line");
            p.dividerStyle = pick(o.optString("dividerStyle", "line"), DIVIDER_STYLES, "line");
            p.mask = -1;
            // v5.0 fields (rules / keep / remove / confidence / model ...) are ignored on read
            JSONObject c = o.optJSONObject("cleanup");
            if (c != null) {
                int m = 0;
                if (c.optBoolean("duplicateTitle", true)) m |= M_DUPLICATE_TITLE;
                if (c.optBoolean("firstParagraph", false)) m |= M_FIRST_PARAGRAPH;
                if (c.optBoolean("firstImage", false)) m |= M_FIRST_IMAGE;
                if (c.optBoolean("lastImage", false)) m |= M_LAST_IMAGE;
                if (c.optBoolean("related", true)) m |= M_RELATED;
                if (c.optBoolean("promo", true)) m |= M_PROMO;
                if (c.optBoolean("authorCard", true)) m |= M_AUTHOR_CARD;
                if (c.optBoolean("nav", true)) m |= M_NAV;
                if (c.optBoolean("tags", true)) m |= M_TAGS;
                if (c.optBoolean("empty", true)) m |= M_EMPTY;
                if (c.optBoolean("hr", false)) m |= M_HR;
                if (c.optBoolean("links", false)) m |= M_LINKS;
                if (c.optBoolean("placeholder", true)) m |= M_PLACEHOLDER;
                if (c.optBoolean("readMore", true)) m |= M_READMORE;
                p.mask = m;
            }
            p.intro = clip(o.optString("intro", ""), 80);
            p.source = "rule";
            p.created = System.currentTimeMillis();
            p.analyzedAt = o.optLong("analyzedAt", 0L);
            p.contentType = pick(o.optString("contentType", "unknown"), CONTENT_TYPES, "unknown");
            if (p.analyzedAt <= 0) p.analyzedAt = p.created;
            return p;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String toJson(Plan p) {
        if (p == null) return "";
        try {
            JSONObject o = new JSONObject();
            o.put("ver", VER);
            o.put("fontSize", clamp(p.fontSize, 0, 3));
            o.put("density", clamp(p.density, 0, 2));
            o.put("headingStyle", pick(p.headingStyle, HEADING_STYLES, "standard"));
            o.put("quoteStyle", pick(p.quoteStyle, QUOTE_STYLES, "bar"));
            o.put("imageStyle", pick(p.imageStyle, IMAGE_STYLES, "rounded"));
            o.put("tableStyle", pick(p.tableStyle, TABLE_STYLES, "line"));
            o.put("dividerStyle", pick(p.dividerStyle, DIVIDER_STYLES, "line"));
            int m = p.mask < 0 ? M_DEFAULT : p.mask;
            JSONObject c = new JSONObject();
            c.put("duplicateTitle", (m & M_DUPLICATE_TITLE) != 0);
            c.put("firstParagraph", (m & M_FIRST_PARAGRAPH) != 0);
            c.put("firstImage", (m & M_FIRST_IMAGE) != 0);
            c.put("lastImage", (m & M_LAST_IMAGE) != 0);
            c.put("related", (m & M_RELATED) != 0);
            c.put("promo", (m & M_PROMO) != 0);
            c.put("authorCard", (m & M_AUTHOR_CARD) != 0);
            c.put("nav", (m & M_NAV) != 0);
            c.put("tags", (m & M_TAGS) != 0);
            c.put("empty", (m & M_EMPTY) != 0);
            c.put("hr", (m & M_HR) != 0);
            c.put("links", (m & M_LINKS) != 0);
            c.put("placeholder", (m & M_PLACEHOLDER) != 0);
            c.put("readMore", (m & M_READMORE) != 0);
            o.put("cleanup", c);
            o.put("intro", p.intro == null ? "" : p.intro);
            o.put("source", "rule");
            o.put("analyzedAt", p.analyzedAt > 0 ? p.analyzedAt : p.created);
            o.put("contentType", pick(p.contentType, CONTENT_TYPES, "unknown"));
            return o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String join(List<String> list, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(s);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ cleanup

    private static final Set<String> CANDIDATE_TAGS = new HashSet<String>(Arrays.asList(
            "div", "section", "p", "ul", "ol", "dl", "aside", "nav", "header", "footer", "figure",
            "form", "h1", "h2", "h3", "h4", "h5", "h6"));

    private static final Set<String> NAV_TOKENS = new HashSet<String>(Arrays.asList(
            "nav", "navbar", "navigation", "nav-links", "menu", "menubar", "breadcrumb", "breadcrumbs",
            "pagination", "pager", "paging", "page-nav", "post-nav", "share", "share-box", "sharebar",
            "share-buttons", "social", "social-share", "toolbar", "sidebar", "comment", "comments",
            "comment-list", "disqus", "subscribe", "follow", "site-header", "site-footer", "topbar",
            "bottombar", "footer-nav", "site-nav", "top-nav", "entry-nav", "post-navigation"));

    private static final Set<String> RELATED_TOKENS = new HashSet<String>(Arrays.asList(
            "related", "related-posts", "related-articles", "related-posts-list", "recommend",
            "recommendations", "recommend-list", "more-articles", "read-more", "yarpp-related",
            "crp_related", "related-content", "you-may-also-like"));

    private static final Set<String> PROMO_TOKENS = new HashSet<String>(Arrays.asList(
            "promo", "promotion", "advert", "advertisement", "ads", "ad", "sponsor", "sponsored",
            "share", "share-box", "sharebar", "qrcode", "qr-code", "qr_code", "reward", "donate",
            "follow", "subscribe", "newsletter", "copyright", "statement", "disclaimer", "banner"));

    private static final Set<String> AUTHOR_TOKENS = new HashSet<String>(Arrays.asList(
            "author", "author-box", "author-card", "author-info", "author-bio", "bio", "profile",
            "vcard", "about-author", "writer", "byline", "post-author"));

    private static final Set<String> TAG_TOKENS = new HashSet<String>(Arrays.asList(
            "tags", "tag-list", "post-tags", "entry-tags", "article-tags", "tagcloud", "keywords",
            "categories", "cat-links", "post-categories", "tag-links"));

    // v7.2bh: a long unbreakable ASCII run (file path, identifier, bare URL) inside a CJK
    // paragraph makes justified text stretch the surrounding glyphs; such paragraphs are
    // switched to left alignment like the existing long-link paragraphs.
    private static final Pattern LONG_ASCII_TOKEN_RE = Pattern.compile("[A-Za-z0-9_\\-./:%#@?=&+~]{24,}");

    private static final Pattern RELATED_RE = Pattern.compile(
            "(相关阅读|相关文章|相关推荐|延伸阅读|推荐阅读|猜你喜欢|热门文章|热门推荐|往期回顾|往期精选|更多精彩"
                    + "|你可能还喜欢|精彩推荐|阅读推荐|好文推荐|新闻精选|更多新闻|相关新闻|热点推荐|精彩内容"
                    + "|related\\s*(posts?|articles?|reading|stories)"
                    + "|you\\s+may\\s+also\\s+like|recommended|more\\s+from|see\\s+also)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern PROMO_RE = Pattern.compile(
            // v5.6.15: bare "扫码"/"扫一扫" also appears in ordinary instructions ("扫码登录小米账号"),
            // so only the follow/join call-to-action shapes count as promo.
            "(扫码(?:关注|进群|加群|入群|加入|添加|领取|下载|购买|咨询|报名|领券|抽奖|送|回复|解锁|备注)"
                    + "|扫一扫(?:关注|下载|领取|加入|添加|进群|加群)|微信扫一扫|长按识别|长按二维码|识别二维码"
                    + "|关注我们|关注公众号|微信公众号|微信搜索"
                    + "|点击上方|点击下方|点击蓝字|点击关注|点个?赞|点赞|在看|分享到|转发到|转发给|朋友圈"
                    + "|版权声明|版权归|本文为.{0,12}原创|转载请联系|未经授权|侵删|免责声明|广告合作|商务合作"
                    + "|投稿邮箱|加入我们|关注作者|订阅我们|星标|置顶公众号|subscribe|follow\\s+us|newsletter"
                    + "|sponsored|advertisement)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v5.6.15: Discourse RSS footer line ("2 个帖子 - 2 位参与者" / "2 posts - 2 participants"). */
    private static final Pattern POSTS_SUMMARY_RE = Pattern.compile(
            "^\\s*\\d+\\s*个帖子\\s*[-–—~·]\\s*\\d+\\s*位参与者\\s*$"
                    + "|^\\s*\\d+\\s*posts?\\s*[-–—~·]\\s*\\d+\\s*participants?\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v4.7: trailing promo lines used by several Chinese sites ("关注少数派小红书…", "简单、好用…为你呈现"). */
    private static final Pattern PROMO_TAIL_RE = Pattern.compile(
            "^(>|&gt;)?\\s*(关注.{0,12}(小红书|公众号|微博|视频号|抖音|B站|Twitter|X|Telegram|YouTube)"
                    + "|.{0,20}为你呈现|.{0,12}专注的写作软件|本文责编|责编\\s*[:：]|本文作者|本文首发于|首发于|版权归.{0,12}所有)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern PROMO_HEAD_RE = Pattern.compile(
            "^(版权声明|免责声明|声明|转载|本文为|本文首发|本文来自|本文系|原创声明|特别声明|投稿|商务合作|广告|赞助|题图|封面图)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v4.7: editorial boilerplate placed before the body by platforms such as Matrix (少数派). */
    private static final Pattern PROMO_LEAD_RE = Pattern.compile(
            "^(Matrix\\s*首页推荐|Matrix\\s*是少数派的写作社区|Matrix\\s*周报|文章代表作者个人观点|本文代表作者个人观点|仅对标题和排版略作修改)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v5.0: platform intro boilerplate that starts mid-sentence in excerpt feeds (e.g. "除了首页时间流…Matrix周报…"). */
    private static final Pattern PROMO_LEAD_ANY_RE = Pattern.compile(
            "(Matrix\\s*首页推荐|Matrix\\s*是少数派的写作社区|Matrix\\s*社区|Matrix\\s*周报|仅对标题和排版略作修改)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern AUTHOR_CARD_RE = Pattern.compile(
            "(作者简介|关于作者|作者介绍|本文作者|作者系|作者现居|作者是.{0,10}(独立|资深|自由|专栏|记者|编辑))",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern TAG_RE = Pattern.compile(
            "^(标签|tags?|分类|归档|keywords|关键词)\\s*[:：]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern META_RE = Pattern.compile(
            "^(文|作者|撰文|来源|编辑|责编|编译|校对|审核|排版|制图|图片|题图|封面|记者|实习生|通讯员|原文|原标题"
                    + "|首发|发表于|本文|版权|声明|出品|监制|策划|统筹|撰文|采访|口述|整理)\\s*[|｜:：/／\\s]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern JUNK_IMG_RE = Pattern.compile(
            "(qrcode|qr[_-]?code|erweima|二维码|扫码|smiley|emoji|emoticon|avatar|headimg|logo|banner|advert"
                    + "|sponsor|promo|/ads?/|_ad[._-]|/share[_-]|share[_-]|follow|weixin|wechat|wx[_-]"
                    + "|blank\\.gif|spacer\\.gif|pixel\\.gif|1x1\\.|img-placeholder|placeholder\\.(png|gif|jpg|svg)"
                    + "|/ui/logo/|icon-?\\d{1,3}\\.(png|gif)|author_profile|author-avatar|profile_image)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v5.1: alt text is a content description — only unambiguous decoration words are junk there. */
    private static final Pattern ALT_JUNK_RE = Pattern.compile(
            "(qrcode|qr\\s*code|erweima|二维码|扫码|avatar|头像|emoji|表情|spacer|tracking\\s*pixel)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** v4.7: tiny thumbnail crops served by image CDNs (avatars, icons). */
    private static final Pattern TINY_IMG_RE = Pattern.compile(
            "(/!\\d{1,2}x\\d{1,2}r?/|/w/\\d{1,2}/|/h_\\d{1,2},|[,/]w_\\d{1,2}(,|/)|[,/]h_\\d{1,2}(,|/)|[?&]w=\\d{1,2}([&,]|$))",
            Pattern.CASE_INSENSITIVE);

    /** v5.1: English byline ("By Lawrence Bonk", "by Emma Roth"). Name words start with a capital letter. */
    private static final Pattern EN_BYLINE_RE = Pattern.compile(
            "^\\s*(?:[Bb]y|[Ww]ritten\\s+[Bb]y|[Pp]osted\\s+[Bb]y|[Ww]ords\\s+[Bb]y)\\s+[A-Z][\\p{L}.'\\-]+(?:\\s+[A-Z][\\p{L}.'\\-]+){1,3}\\b");

    /** v5.1: English date stamps ("Dec. 16, 2026", "Nov 24, 2026", "16 December 2026"). */
    private static final Pattern EN_DATE_RE = Pattern.compile(
            "\\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:,)?\\s+\\d{4}\\b"
                    + "|\\b\\d{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?,?\\s+\\d{4}\\b");

    /** v5.1: English clock stamps ("12:10 pm EST", "4:09 PM UTC"). */
    private static final Pattern EN_TIME_RE = Pattern.compile(
            "\\b\\d{1,2}:\\d{2}(?:\\s*[aApP]\\.?[mM]\\.?)?(?:\\s*(?:EST|EDT|PST|PDT|CST|CDT|MST|MDT|UTC|GMT|BST|CET|CEST))?\\b");

    /** v5.1: English author bio ("is a news writer who covers ..."). */
    private static final Pattern EN_BIO_RE = Pattern.compile(
            "\\b(?:is|was)\\s+(?:a|an|the)?\\s*(?:(?:senior|staff|news|tech|features?|opinion|freelance|contributing|associate|deputy|chief|award-winning)\\s+)?"
                    + "(?:writer|reporter|editor|journalist|correspondent|columnist|contributor|producer)\\b",
            Pattern.CASE_INSENSITIVE);

    /** v5.1: anchored bio card: "Emma Roth is a news writer who covers ..." (name first, so prose is not hit). */
    private static final Pattern EN_BIO_CARD_RE = Pattern.compile(
            "^[A-Z][\\p{L}.'\\-]+(?:\\s+[A-Z][\\p{L}.'\\-]+){1,2}\\s+(?:is|was)\\s+(?:a|an|the)?\\s*"
                    + "(?:(?:senior|staff|news|tech|features?|opinion|freelance|contributing|associate|deputy|chief|award-winning)\\s+)?"
                    + "(?:writer|reporter|editor|journalist|correspondent|columnist|contributor|producer)\\b");

    /** v5.1: class/id tokens of standalone byline / timestamp / meta elements. */
    private static final Set<String> META_TOKENS = new HashSet<String>(Arrays.asList(
            "byline", "byline-timestamp", "byline-author", "byline-by", "timestamp", "dateline",
            "publish-time", "publish-date", "pub-date", "post-date", "post-meta", "entry-meta",
            "article-meta", "article-date", "post-timestamp", "article-timestamp", "meta-date", "meta-time"));

    // ------------------------------------------------------------------ v7.0 header roles & cover
    // 50-feed survey (zh/en, 14 domains): feeds either ship full HTML or only an excerpt
    // (full text fetched from the article page). In both cases the reading page must keep the
    // five core roles — cover, author, title/subtitle, section headings, body — and drop page
    // chrome (ads, promos, share, related, comments, newsletter, tags, author cards).
    private static final Set<String> SUBTITLE_TOKENS = new HashSet<String>(Arrays.asList(
            "subtitle", "sub-title", "standfirst", "stand-first", "lede", "dek", "deck", "summary",
            "excerpt", "abstract", "article-sub", "post-sub", "entry-sub", "article-subtitle",
            "post-subtitle", "entry-subtitle", "subheadline", "article-intro", "post-intro",
            "entry-intro", "article__subtitle", "post__subtitle", "article-intro-text"));

    private static final Set<String> BYLINE_TOKENS = new HashSet<String>(Arrays.asList(
            "byline", "byline-name", "byline__name", "byline-author", "bylines", "bylinewrapper",
            "byline-wrapper", "author-name", "author__name", "author", "author-name-link", "writer",
            "reporter", "entry-author", "post-author", "article-author", "article__author", "vcard", "fn"));

    private static final Pattern COVER_CLASS_RE = Pattern.compile(
            "(?i)(cover|hero|lead-image|leadimage|featured-image|featured-media|post-thumbnail|wp-post-image"
                    + "|main-image|feature-image|hero-image)");

    private static final Pattern BYLINE_DATE_RE = Pattern.compile(
            "(?i)\\s*(?:\\d{1,2}\\s+)?(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+\\d{1,2},?\\s+\\d{4}.*$"
                    + "|\\s*\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?.*$"
                    + "|\\s*\\d{1,2}:\\d{2}.*$");

    private static final Pattern BYLINE_META_ONLY_RE = Pattern.compile(
            "(?i)^(published|updated|posted|last\\s+updated|date|time|reading\\s+time|\\d+\\s*min\\s*read"
                    + "|发布|发布时间|更新|更新时间|日期|时间|阅读时间|阅读|分享|share)\\s*$");

    private static final Pattern SYMBOL_ONLY_RE = Pattern.compile("^[\\s·•\\-—_|｜~～*※#◆◇■□▲△▼▽★☆·]+$");

    private static final Pattern NAV_LINE_RE = Pattern.compile(
            "^(上一篇|下一篇|返回首页|返回列表|返回顶部|回到顶部|返回文章列表|上一篇\\s*[:：]|下一篇\\s*[:：])");

    /** v4.7: embedded-media / "view on site" placeholders left in feed bodies. */
    private static final Pattern PLACEHOLDER_RE = Pattern.compile(
            "^(<|&lt;|＜)?\\s*(内嵌内容|嵌入内容|此处.{0,8}(内容|视频|音频)|视频加载中|无法显示.{0,8}|请前往.{0,12}查看|请点击.{0,8}查看|点击查看原图|查看大图)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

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

    private static boolean attached(Element el, Element body) {
        Element p = el;
        int guard = 0;
        while (p != null && guard++ < 200) {
            if (p == body) return true;
            p = p.parent();
        }
        return false;
    }

    private static Set<String> tokens(Element el) {
        Set<String> out = new HashSet<String>();
        String cls = el.attr("class");
        if (cls != null && cls.length() > 0) {
            for (String t : cls.trim().split("\\s+")) {
                if (t.length() > 0) out.add(t.toLowerCase(Locale.US));
            }
        }
        String id = el.attr("id");
        if (id != null && id.trim().length() > 0) out.add(id.trim().toLowerCase(Locale.US));
        return out;
    }

    private static boolean hasToken(Set<String> toks, Set<String> set) {
        for (String t : toks) {
            if (set.contains(t)) return true;
        }
        return false;
    }

    /**
     * v5.1: compound class tokens ("byline-text-wrap", "duet--article--article-byline",
     * "byline-timestamp") match a known keyword only as a whole dash/underscore segment.
     * Tokens naming layout containers (content/body/entry/main/...) are never split so an
     * article wrapper such as "author-content" cannot be mistaken for an author card.
     */
    private static boolean hasSegmentToken(Set<String> toks, Set<String> set) {
        for (String t : toks) {
            if (set.contains(t)) return true;
            if (t.indexOf('-') < 0 && t.indexOf('_') < 0) continue;
            String[] parts = t.split("[-_]+");
            boolean blocked = false;
            for (String part : parts) {
                if (part.equals("content") || part.equals("body") || part.equals("entry")
                        || part.equals("main") || part.equals("page") || part.equals("layout")
                        || part.equals("grid") || part.equals("list")) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) continue;
            for (String part : parts) {
                if (part.length() >= 3 && set.contains(part)) return true;
            }
        }
        return false;
    }


    private static double linkRatio(Element el) {
        int total = el.text().replace('\u00a0', ' ').trim().length();
        if (total <= 0) return 0;
        int link = 0;
        for (Element a : el.select("a")) {
            link += a.text().replace('\u00a0', ' ').trim().length();
        }
        return Math.min(1.0, (double) link / total);
    }

    private static boolean isHeadingLike(Element el) {
        String tag = el.tagName().toLowerCase(Locale.US);
        if (tag.length() == 2 && tag.charAt(0) == 'h' && tag.charAt(1) >= '1' && tag.charAt(1) <= '6') return true;
        if (tag.equals("strong") || tag.equals("b") || tag.equals("p") || tag.equals("div")) {
            // no block children
            for (Element c : el.children()) {
                if (isBlockTag(c.tagName().toLowerCase(Locale.US))) return false;
            }
            return true;
        }
        return false;
    }

    private static boolean isBlockTag(String tag) {
        return tag.equals("div") || tag.equals("p") || tag.equals("table") || tag.equals("ul") || tag.equals("ol")
                || tag.equals("blockquote") || tag.equals("pre") || tag.equals("h1") || tag.equals("h2")
                || tag.equals("h3") || tag.equals("h4") || tag.equals("h5") || tag.equals("h6")
                || tag.equals("section") || tag.equals("article") || tag.equals("figure") || tag.equals("hr")
                || tag.equals("video") || tag.equals("iframe");
    }

    private static boolean isJunkImage(Element img) {
        String src = img.attr("src");
        // v5.1: strong signals live in the URL / class / id; alt text is a content description
        // ("A blue Photoshop app logo.") and must never be enough on its own to drop a photo.
        String strong = src + " " + img.attr("class") + " " + img.attr("id");
        if (JUNK_IMG_RE.matcher(strong).find()) return true;
        if (ALT_JUNK_RE.matcher(img.attr("alt")).find()) return true;
        if (TINY_IMG_RE.matcher(src).find()) return true;
        String w = img.attr("width").trim();
        String h = img.attr("height").trim();
        try {
            if (w.length() > 0 && h.length() > 0) {
                int iw = Integer.parseInt(w.replaceAll("[^0-9]", ""));
                int ih = Integer.parseInt(h.replaceAll("[^0-9]", ""));
                if (iw <= 36 && ih <= 36) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * v5.0: true when an image is a cover/lead image (banner-like position but still a real
     * article image). Cover images are protected; only clear ad/QR/avatar junk is removed.
     * v5.1: the sanitizer strips img class/id, so the wrapper container (lead-image-holder,
     * gallery-image-holder, entry-image, ...) is checked too.
     */
    private static boolean isCoverImage(Element img) {
        if (img == null) return false;
        if (hasImageToken(img.attr("class") + " " + img.attr("id"))) return true;
        Element p = img.parent();
        int up = 0;
        while (p != null && up++ < 3) {
            String tag = p.tagName().toLowerCase(Locale.US);
            if (tag.equals("body")) break;
            if (p.hasClass("rss-cover")) return true;
            // only small wrappers count: a whole article container must not turn every image into a cover
            if (p.select("img").size() <= 2 && p.text().replace('\u00a0', ' ').trim().length() <= 120) {
                if (hasImageToken(p.attr("class") + " " + p.attr("id"))) return true;
            }
            p = p.parent();
        }
        return false;
    }

    private static boolean hasImageToken(String raw) {
        if (raw == null || raw.length() == 0) return false;
        String meta = raw.toLowerCase(Locale.US);
        return meta.contains("cover") || meta.contains("hero") || meta.contains("lead-image")
                || meta.contains("leadimage") || meta.contains("gallery-image") || meta.contains("entry-image")
                || meta.contains("feature") || meta.contains("headline") || meta.contains("main-image")
                || meta.contains("hero-image") || meta.contains("thumb") || meta.contains("wp-post-image")
                || meta.contains("featured-image") || meta.contains("featured-media")
                || meta.contains("post-thumbnail") || meta.contains("article-image") || meta.contains("banner");
    }

    /** v5.0: a figure/figcaption or a text caption directly below an image is protected. */
    private static boolean hasCaption(Element el) {
        if (el == null) return false;
        if (el.select("figcaption").size() > 0) return true;
        if (el.hasClass("rss-cap") || el.select(".rss-cap").size() > 0) return true;
        Element parent = el.parent();
        if (parent != null && "figure".equals(parent.tagName().toLowerCase(Locale.US))
                && parent.select("figcaption").size() > 0) return true;
        // v5.1: credit / caption wrappers next to the image (Engadget credit-image-wrap, Verge caption)
        Element p = el;
        int up = 0;
        while (p != null && up++ < 2) {
            Element nx = p.nextElementSibling();
            if (nx != null) {
                String cls = (nx.attr("class") + " " + nx.attr("id")).toLowerCase(Locale.US);
                String nt = nx.text().replace('\u00a0', ' ').trim();
                if (nx.hasClass("rss-cap")) return true;
                if (nt.length() > 0 && nt.length() <= 200
                        && (cls.contains("caption") || cls.contains("credit") || cls.contains("figcaption"))) {
                    return true;
                }
            }
            p = p.parent();
        }
        return false;
    }

    /** v5.0: protected structures that a medium/low-confidence cleanup must never remove. */
    private static boolean isProtectedContent(Element el) {
        if (el == null) return true;
        if (el.hasClass("rss-cap") || el.hasClass("rss-cover") || el.hasClass("rss-subtitle")
                || el.hasClass("rss-byline")) return true;
        if (el.select("table,pre,code,blockquote,video,audio,iframe,figcaption").size() > 0) return true;
        String t = el.text().replace('\u00a0', ' ').trim();
        if (t.length() >= 200) return true;
        int longParas = 0;
        for (Element p : el.select("p")) {
            if (p.text().replace('\u00a0', ' ').trim().length() >= 60) longParas++;
        }
        return longParas >= 2;
    }

    /** v5.0: a container looks like a noise block (short text, high link density, no protected child). */
    private static boolean isNoiseContainer(Element el) {
        if (el == null) return false;
        if (isProtectedContent(el)) return false;
        String t = el.text().replace('\u00a0', ' ').trim();
        if (t.length() == 0) return true;
        if (t.length() > 600) return false;
        int links = el.select("a").size();
        if (links >= 2 && linkRatio(el) >= 0.5) return true;
        if (el.select("img").size() > 0 && t.length() <= 120) return true;
        return t.length() <= 160;
    }

    private static boolean isNavLike(Element el, String tag, String t, Set<String> toks) {
        if (tag.equals("nav") || tag.equals("aside")) return !isProtectedContent(el);
        if (hasToken(toks, NAV_TOKENS) || hasSegmentToken(toks, NAV_TOKENS)) {
            return (t.length() <= 400 || el.select("a").size() >= 2) && !isProtectedContent(el);
        }
        if (t.length() > 140) return false;
        int links = el.select("a").size();
        if (links >= 3 && linkRatio(el) >= 0.55 && t.length() <= 80) return true;
        if (links >= 2 && linkRatio(el) >= 0.72 && t.length() <= 120) return true;
        if (links >= 1 && t.length() <= 40 && NAV_LINE_RE.matcher(t).find()) return true;
        return false;
    }

    private static boolean isRelated(Element el, String tag, String t, Set<String> toks) {
        if (hasToken(toks, RELATED_TOKENS) || hasSegmentToken(toks, RELATED_TOKENS))
            return t.length() <= 500 && !isProtectedContent(el);
        for (String tk : toks) {
            if (tk.contains("related") || tk.contains("recommend"))
                return t.length() <= 500 && !isProtectedContent(el);
        }
        if (t.length() > 500) return false;
        if (RELATED_RE.matcher(t).find()) {
            int links = el.select("a").size();
            String head = t.length() > 60 ? t.substring(0, 60) : t;
            boolean headHit = RELATED_RE.matcher(head).find();
            // v7.0: a short article that merely ends with "更多精彩..." must not be deleted;
            // require the related phrase at the top or a link-dense block.
            if (links >= 1 && (headHit || linkRatio(el) >= 0.45) && !isProtectedContent(el)) return true;
            if (t.length() <= 30 && isHeadingLike(el)) return true;
        }
        return false;
    }

    private static boolean isPromo(Element el, String tag, String t, Set<String> toks) {
        if (hasToken(toks, PROMO_TOKENS)) {
            // v5.0: copyright/statement/disclaimer containers are low-confidence, not auto-deleted
            String cls = (el.attr("class") + " " + el.attr("id")).toLowerCase(Locale.US);
            if (cls.contains("copyright") || cls.contains("statement") || cls.contains("disclaimer")) {
                return false;
            }
            return t.length() <= 400 && !isProtectedContent(el);
        }
        if (t.length() == 0) return false;
        // v5.6.15: a list that mixes one promo item with ordinary items must not be removed as a
        // whole; let the per-item pass drop only the promo line.
        if (tag.equals("ul") || tag.equals("ol")) {
            Elements lis = el.select("li");
            if (lis.size() > 1) {
                boolean allPromo = true;
                for (Element li : lis) {
                    String lt = li.text().replace('\u00a0', ' ').trim();
                    if (lt.length() == 0 || lt.length() > 100 || !PROMO_RE.matcher(lt).find()) {
                        allPromo = false;
                        break;
                    }
                }
                if (!allPromo) return false;
            }
        }
        // follow / scan blocks are usually short standalone lines; keep long prose intact
        if (t.length() <= 100 && PROMO_RE.matcher(t).find() && !isProtectedContent(el)) return true;
        if (t.length() <= 200 && PROMO_HEAD_RE.matcher(t).find() && !isProtectedContent(el)) return true;
        if (t.length() <= 120 && PROMO_TAIL_RE.matcher(t).find() && !isProtectedContent(el)) return true;
        if (t.length() <= 60 && el.select("img").size() > 0 && PROMO_RE.matcher(t).find()
                && !isProtectedContent(el)) return true;
        return false;
    }

    private static boolean isAuthorCard(Element el, String t, Set<String> toks) {
        if (hasSegmentToken(toks, AUTHOR_TOKENS)) {
            if (t.length() <= 80) return true;
            if (t.length() <= 320 && el.select("img").size() >= 1) return true;
            if (t.length() <= 320 && AUTHOR_CARD_RE.matcher(t).find()) return true;
            if (t.length() <= 400 && EN_BIO_RE.matcher(t).find()) return true;
        }
        if (t.length() <= 300 && AUTHOR_CARD_RE.matcher(t).find()
                && (el.select("img").size() >= 1 || t.contains("简介") || t.contains("介绍"))) {
            return true;
        }
        // short "作者简介：..." / "关于作者：..." paragraph without a container class
        if (t.length() <= 160 && t.contains("简介") && AUTHOR_CARD_RE.matcher(t).find()) return true;
        // v5.1: English bio card: "Emma Roth is a news writer who covers ..." (avatar optional)
        if (t.length() <= 320 && EN_BIO_CARD_RE.matcher(t).find()) return true;
        return false;
    }

    /** v5.1: an author card that does not need the DOM noise second check. */
    private static boolean isStrongAuthorCard(Element el, String t, Set<String> toks) {
        if (hasSegmentToken(toks, AUTHOR_TOKENS) && t.length() <= 320) return true;
        if (t.length() <= 320 && EN_BIO_CARD_RE.matcher(t).find()) return true;
        if (t.length() <= 300 && AUTHOR_CARD_RE.matcher(t).find()) return true;
        return false;
    }

    /** v5.1: photo credit lines ("Unsplash/Rubaitul Azad", "Photo: ... via Getty Images"). */
    private static final Pattern CREDIT_RE = Pattern.compile(
            "^(?:(?:photo|image|picture|illustration|graphic|credit|source|via)\\s*[:：]"
                    + "|(?:圖像來源|圖片來源|图片来源|图像来源|圖片説明|图片说明|image source|image caption)\\s*[,，:：])\\s*\\S",
            Pattern.CASE_INSENSITIVE);

    /** v5.1: credit wrapper class / id tokens (Engadget credit-image-wrap, gallery-image-credit). */
    private static final Set<String> CREDIT_TOKENS = new HashSet<String>(Arrays.asList(
            "credit", "image-credit", "photo-credit", "gallery-image-credit", "image-caption", "caption",
            "media-caption", "photo-caption", "image-source", "photo-source", "copyright"));

    private static boolean isCreditLine(Element el, String t) {
        if (t.length() == 0 || t.length() > 120) return false;
        if (el.select("img,table,video,pre,ul,ol,blockquote").size() > 0) return false;
        // a caption block that wraps <cite> is the photo caption and stays with the image
        if (el.select("cite").size() > 0) return false;
        String tag = el.tagName().toLowerCase(Locale.US);
        if (tag.equals("figcaption") || tag.equals("cite")) return false;
        // a block sitting directly under a photo inside the same wrapper is the caption
        Element parent = el.parent();
        if (parent != null && parent.select("img").size() > 0) return false;
        if (CREDIT_RE.matcher(t).find()) return true;
        Set<String> toks = tokens(el);
        if (hasSegmentToken(toks, CREDIT_TOKENS)) return true;
        return false;
    }

    private static boolean isTags(Element el, String t, Set<String> toks) {
        if (hasToken(toks, TAG_TOKENS)) return t.length() <= 200;
        if (t.length() > 160) return false;
        String head = t.length() > 24 ? t.substring(0, 24) : t;
        return TAG_RE.matcher(head).find();
    }

    private static boolean isReadMoreLine(Element el, String tag, String t) {
        if (t.length() == 0 || t.length() > 20) return false;
        String s = t.replaceAll("[\\s»«›‹→>＞…·.。!！]+", "");
        if (s.length() == 0 || s.length() > 14) return false;
        String low = s.toLowerCase(Locale.US);
        boolean name = low.equals("阅读原文") || low.equals("查看原文") || low.equals("点击查看")
                || low.equals("点击阅读原文") || low.equals("阅读全文") || low.equals("继续阅读")
                || low.equals("阅读更多") || low.equals("原文链接") || low.equals("查看全文")
                || low.equals("阅读完整话题") || low.equals("阅读完整主题") || low.equals("查看完整话题")
                || low.equals("阅读完整帖子") || low.equals("readthefulltopic") || low.equals("readfulltopic")
                || low.equals("readmore") || low.equals("continuereading");
        if (!name) return false;
        if ("a".equals(tag)) return true;
        if (!"p".equals(tag) && !"div".equals(tag) && !"span".equals(tag)) return false;
        Elements kids = el.children();
        return kids.size() == 1 && "a".equals(kids.first().tagName().toLowerCase(Locale.US));
    }

    private static boolean isPlaceholder(Element el, String t) {
        if (t.length() == 0 || t.length() > 60) return false;
        if (el.select("img,video,iframe,table,pre").size() > 0) return false;
        String s = t.replace('\u00a0', ' ').trim();
        if (!PLACEHOLDER_RE.matcher(s).find()) return false;
        // a whole block that only holds the placeholder (typically wrapped in <p> inside <figure>)
        return true;
    }

    private static boolean isEmptyFiller(Element el, String tag, String t) {
        if (t.length() == 0) {
            return el.select("img,table,video,iframe,hr,pre,svg,canvas,audio").size() == 0;
        }
        String tight = t.replaceAll("[\\s\u00a0\u3000]+", "");
        if (tight.length() > 0 && tight.length() <= 3 && SYMBOL_ONLY_RE.matcher(tight).matches()
                && el.select("img,table,video,iframe,pre,svg,canvas,audio").size() == 0) {
            return true;
        }
        return false;
    }

    private static boolean isLinkList(Element el, String tag, String t) {
        if (!tag.equals("ul") && !tag.equals("ol") && !tag.equals("div") && !tag.equals("p")) return false;
        int links = el.select("a").size();
        if (links < 2) return false;
        return t.length() <= 160 && linkRatio(el) >= 0.85;
    }

    /** v5.3.2: category / tag / breadcrumb style hrefs ("/category/big-tech/", "?cat=5"). */
    private static final Pattern CRUMB_HREF_RE = Pattern.compile(
            "/(?:categor(?:y|ies)|tag|tags|topic|topics|section|sections|channel|channels|rubric|archive)(?:/|$|\\?|#)"
                    + "|(?:^|[?&])(?:cat|category|tag|topic|section)=", Pattern.CASE_INSENSITIVE);

    /**
     * v5.3.2: a one-link category list left in the body by article extractors
     * (Engadget: &lt;ul class="breadcrumbs"&gt;&lt;li&gt;&lt;a href="/category/big-tech/"&gt;Big Tech&lt;/a&gt;).
     * Only a short, link-only ul/ol/dl pointing at a category/tag URL qualifies, so ordinary
     * single-item lists in the prose are never touched.
     */
    private static boolean isCategoryCrumb(Element el, String tag, String t) {
        if (!tag.equals("ul") && !tag.equals("ol") && !tag.equals("dl")) return false;
        if (t.length() == 0 || t.length() > 40) return false;
        if (el.select("img,table,video,iframe,pre,blockquote").size() > 0) return false;
        Elements links = el.select("a");
        if (links.size() != 1) return false;
        if (linkRatio(el) < 0.85) return false;
        String href = links.first().attr("href");
        if (href.length() == 0) return false;
        return CRUMB_HREF_RE.matcher(href).find();
    }

    private static boolean isDuplicateTitle(Element el, String t, String nt) {
        if (t.length() < 4 || nt.length() < 4) return false;
        if (t.equals(nt)) return true;
        if (nt.length() >= 6 && (t.startsWith(nt) || nt.startsWith(t))) {
            return Math.abs(t.length() - nt.length()) <= 8;
        }
        return false;
    }

    /**
     * v5.1: duplicate-title detection that also works for titles nested in a wrapper
     * (&lt;div class="news-article"&gt;&lt;h1&gt;Title&lt;/h1&gt;&lt;p&gt;subtitle&lt;/p&gt;&lt;/div&gt;).
     * Returns true when the block itself is the title, or when its leading heading element
     * is the article title. Only the leading part is examined so a real section heading
     * further down is never touched.
     */
    private static boolean isDuplicateTitleBlock(Element el, String nt) {
        if (el == null || nt.length() < 4) return false;
        String t = el.text().replace('\u00a0', ' ').trim();
        if (isDuplicateTitle(el, norm(t), nt)) return true;
        // the duplicate title may be nested a few wrappers deep (Verge "standard-lede > div > h1")
        Element h = findNestedTitleHeading(el, nt);
        if (h != null) return true;
        // look at the leading heading-like children (h1..h6, strong, b) of this block
        Elements heads = el.children();
        for (int i = 0; i < heads.size() && i < 3; i++) {
            Element c = heads.get(i);
            String tag = c.tagName().toLowerCase(Locale.US);
            if (!isHeadingTag(tag) && !tag.equals("strong") && !tag.equals("b") && !tag.equals("p")) continue;
            if (c.select("img,table,video,pre,blockquote").size() > 0) continue;
            String nht = norm(c.text());
            if (nht.length() < 4 || Math.abs(nht.length() - nt.length()) > 12) continue;
            if (isDuplicateTitle(c, nht, nt)) return true;
            // a paragraph that only wraps a <strong>/<b> run equal to the title
            if (c.select("strong,b").size() > 0) {
                String nst = norm(c.select("strong,b").first().text());
                if (nst.length() >= 4 && isDuplicateTitle(c, nst, nt)) return true;
            }
        }
        return false;
    }

    private static boolean isHeadingTag(String tag) {
        return tag.length() == 2 && tag.charAt(0) == 'h' && tag.charAt(1) >= '1' && tag.charAt(1) <= '6';
    }

    /** v5.1: first descendant heading (h1..h6) whose text equals the article title. */
    private static Element findNestedTitleHeading(Element el, String nt) {
        if (el == null || nt.length() < 4) return null;
        for (Element h : el.select("h1,h2,h3")) {
            if (h == el) continue;
            if (h.select("img,table,video,pre,blockquote").size() > 0) continue;
            String nht = norm(h.text());
            if (nht.length() < 4 || Math.abs(nht.length() - nt.length()) > 12) continue;
            if (isDuplicateTitle(h, nht, nt)) return h;
        }
        return null;
    }

    /**
     * v5.1: removes the duplicate title heading found inside a top-of-body container and
     * keeps the rest of the container (subtitle, byline, body). Returns true when something
     * was removed. If the container is nothing but the duplicate title, the caller removes
     * the whole block.
     */
    private static boolean stripNestedDuplicateTitle(Element el, String nt) {
        if (el == null || nt.length() < 4) return false;
        // 1) a nested heading (any depth) that equals the title
        Element nh = findNestedTitleHeading(el, nt);
        if (nh != null) {
            nh.remove();
            return true;
        }
        // 2) a direct heading child that equals the title
        for (Element h : new ArrayList<Element>(el.children())) {
            if (!isHeadingTag(h.tagName().toLowerCase(Locale.US))) continue;
            if (h.select("img,table,video,pre,blockquote").size() > 0) continue;
            String nht = norm(h.text());
            if (nht.length() < 4 || Math.abs(nht.length() - nt.length()) > 12) continue;
            if (isDuplicateTitle(h, nht, nt)) {
                h.remove();
                return true;
            }
        }
        // 3) a leading <p>/<div> whose whole text is the title
        for (Element h : new ArrayList<Element>(el.children())) {
            String tag = h.tagName().toLowerCase(Locale.US);
            if (!tag.equals("p") && !tag.equals("div")) continue;
            if (h.select("img,table,video,pre,blockquote").size() > 0) continue;
            String nht = norm(h.text());
            if (nht.length() < 4 || Math.abs(nht.length() - nt.length()) > 12) continue;
            if (isDuplicateTitle(h, nht, nt)) {
                h.remove();
                return true;
            }
        }
        return false;
    }

    private static boolean isMetaLine(Element el, String t) {
        if (t.length() == 0 || t.length() > 60) return false;
        if (el.select("img,table,video,pre,ul,ol,blockquote").size() > 0) return false;
        // a byline is a short line with at most one link (author name)
        if (el.select("a").size() > 1) return false;
        if (META_RE.matcher(t).find()) return true;
        if (t.contains("点击蓝字") || t.contains("点击上方") || t.startsWith("↑") || t.startsWith("▲")) return true;
        // v5.1: English byline / dateline ("By Lawrence Bonk", "by Emma Roth")
        if (EN_BYLINE_RE.matcher(t).find()) return true;
        // v5.1: English date + clock stamp ("Dec. 16, 2026 12:10 pm EST", "Nov 24, 2026, 4:09 PM UTC")
        boolean date = EN_DATE_RE.matcher(t).find();
        if (date && EN_TIME_RE.matcher(t).find()) return true;
        if (date && t.length() <= 24) return true;
        // v5.1: explicit byline / timestamp class or id
        if (hasSegmentToken(tokens(el), META_TOKENS)) return true;
        return false;
    }

    private static boolean isImageOnly(Element el) {
        if (el == null) return false;
        String tag = el.tagName().toLowerCase(Locale.US);
        if (tag.equals("img")) return true;
        if (!el.text().replace('\u00a0', ' ').trim().isEmpty()) return false;
        if (el.select("table,video,pre,blockquote,iframe,hr").size() > 0) return false;
        return el.select("img").size() > 0;
    }

    /**
     * v5.0: wraps loose text nodes (direct children of body or of block containers) in <p> so
     * every downstream rule (promo / meta / duplicate title) can see them as blocks.
     */
    private static void wrapLooseText(Element body) {
        if (body == null) return;
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (!attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            // v5.6.15: a list item's inline content must stay in one piece. Wrapping each loose
            // text node separately split mixed markup ("<strong>term</strong>：note" or
            // "prefix <strong>name</strong>, rest") into several paragraphs; wrap the whole
            // inline content of the item in a single <p> instead.
            if (tag.equals("li")) {
                if (el.select("p,div,ul,ol,dl,table,blockquote,pre,figure,section").size() > 0) continue;
                boolean itemText = false;
                for (Node n : new ArrayList<Node>(el.childNodes())) {
                    if (n instanceof TextNode && !((TextNode) n).isBlank()) {
                        itemText = true;
                        break;
                    }
                }
                if (!itemText) continue;
                Element ip = new Element(org.jsoup.parser.Tag.valueOf("p"), el.baseUri());
                for (Node n : new ArrayList<Node>(el.childNodes())) ip.appendChild(n);
                el.appendChild(ip);
                continue;
            }
            if (!tag.equals("div") && !tag.equals("section") && !tag.equals("article")
                    && !tag.equals("blockquote") && !tag.equals("td") && !tag.equals("th")
                    && !tag.equals("figure") && !tag.equals("body")) {
                continue;
            }
            // v5.0: loose text nodes directly under any block container are wrapped in <p>,
            // even when the container also holds other block elements (text is never dropped)
            boolean hasText = false;
            for (Node n : new ArrayList<Node>(el.childNodes())) {
                if (n instanceof TextNode && !((TextNode) n).isBlank()) {
                    hasText = true;
                    break;
                }
            }
            if (!hasText) continue;
            for (Node n : new ArrayList<Node>(el.childNodes())) {
                if (!(n instanceof TextNode)) continue;
                TextNode tn = (TextNode) n;
                if (tn.isBlank()) continue;
                Element p = new Element(org.jsoup.parser.Tag.valueOf("p"), el.baseUri());
                tn.replaceWith(p);
                p.appendChild(tn);
            }
        }
    }

    /**
     * v5.6.15: flattens Discourse / Onebox preview cards into a linked paragraph
     * ("Title — description"). Keeps the link, drops the giant avatar thumbnail, the
     * duplicate site header and the h3 heading so it reads as a normal link line.
     */
    private static void normalizeOneboxes(Element body) {
        if (body == null) return;
        for (Element aside : new ArrayList<Element>(body.getElementsByTag("aside"))) {
            if (!attached(aside, body) || !aside.hasClass("onebox")) continue;
            String href = "";
            String title = "";
            Elements tl = aside.select("h3 a[href]");
            if (tl.size() > 0) {
                href = tl.first().attr("href").trim();
                title = tl.first().text().replace('\u00a0', ' ').trim();
            }
            if (href.length() == 0) {
                Elements al = aside.select("a[href]");
                if (al.size() > 0) {
                    href = al.first().attr("href").trim();
                    title = al.first().text().replace('\u00a0', ' ').trim();
                }
            }
            if (!href.startsWith("http://") && !href.startsWith("https://")) continue;
            String desc = "";
            Elements ps = aside.select("article p");
            if (ps.size() > 0) desc = ps.first().text().replace('\u00a0', ' ').trim();
            if (title.length() == 0) title = href;
            Element p = new Element(org.jsoup.parser.Tag.valueOf("p"), body.baseUri());
            p.addClass("rss-onebox");
            Element a = new Element(org.jsoup.parser.Tag.valueOf("a"), body.baseUri());
            a.attr("href", href).attr("target", "_blank");
            a.text(title);
            p.appendChild(a);
            if (desc.length() > 0) p.appendChild(new TextNode(" — " + desc, body.baseUri()));
            aside.replaceWith(p);
        }
    }

    /** v5.0: fills lazy-loaded image attributes into src, resolves srcset and relative URLs. */
    private static void normalizeImages(Element body, String baseUrl) {
        if (body == null) return;
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            String src = img.attr("src").trim();
            if (src.length() == 0 || src.startsWith("data:") || src.startsWith("about:")) {
                String[] lazy = {"data-src", "data-original", "data-actualsrc", "data-lazy-src",
                        "data-original-src", "data-echo", "data-url"};
                for (String attr : lazy) {
                    String v = img.attr(attr).trim();
                    if (v.length() > 0) {
                        src = v;
                        img.attr("src", v);
                        break;
                    }
                }
            }
            if (src.length() == 0) {
                String srcset = img.attr("srcset").trim();
                if (srcset.length() > 0) {
                    String best = null;
                    int bestW = -1;
                    for (String part : srcset.split(",")) {
                        String s = part.trim();
                        if (s.length() == 0) continue;
                        String[] bits = s.split("\\s+");
                        String url = bits[0];
                        int w = 1;
                        if (bits.length > 1) {
                            String d = bits[1].toLowerCase(Locale.US);
                            if (d.endsWith("w") || d.endsWith("x")) {
                                try {
                                    w = (int) Float.parseFloat(d.substring(0, d.length() - 1)) * (d.endsWith("x") ? 100 : 1);
                                } catch (Throwable ignored) {
                                }
                            }
                        }
                        if (w > bestW) {
                            bestW = w;
                            best = url;
                        }
                    }
                    if (best != null) {
                        src = best;
                        img.attr("src", best);
                    }
                }
            }
            if (src.length() == 0) continue;
            if (src.startsWith("//")) {
                img.attr("src", "https:" + src);
            } else if (src.startsWith("data:")) {
                // keep data URIs as-is
            } else if (baseUrl != null && baseUrl.length() > 0 && !src.startsWith("http://") && !src.startsWith("https://")) {
                try {
                    img.attr("src", RssFetcher.resolve(baseUrl, src));
                } catch (Throwable ignored) {
                }
            }
            // v7.2az: some feeds (e.g. qbitai) inline megabyte-sized PNGs as data: URIs.
            // Storing those in SQLite and handing them to the WebView inflates a single article
            // to >1MB of HTML, so drop oversized inline images but keep tiny icons/sprites.
            if (src.startsWith("data:") && src.length() > 65536) {
                Element par = img.parent();
                img.remove();
                if (par != null && "figure".equals(par.tagName())
                        && par.getElementsByTag("img").isEmpty()
                        && par.text().trim().length() == 0) {
                    par.remove();
                }
                continue;
            }
            // strip srcset once src is decided (avoids the WebView picking a stale candidate)
            img.removeAttr("srcset");
            img.removeAttr("data-src");
            img.removeAttr("data-original");
            img.removeAttr("data-actualsrc");
            img.removeAttr("data-lazy-src");
            img.removeAttr("data-original-src");
            img.removeAttr("data-echo");
        }
        // links: resolve relative hrefs too so external links still work
        for (Element a : new ArrayList<Element>(body.getElementsByTag("a"))) {
            String href = a.attr("href").trim();
            if (href.length() == 0) continue;
            String low = href.toLowerCase(Locale.US);
            if (low.startsWith("javascript:") || low.startsWith("vbscript:")) {
                a.removeAttr("href");
                continue;
            }
            if (baseUrl != null && baseUrl.length() > 0 && !low.startsWith("http://") && !low.startsWith("https://")
                    && !low.startsWith("mailto:") && !low.startsWith("#")) {
                try {
                    a.attr("href", RssFetcher.resolve(baseUrl, href));
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** v5.0: strips dangerous markup/attributes/URLs right before rendering. */
    private static void sanitizeHtml(Element body) {
        if (body == null) return;
        // dangerous elements
        for (Element el : new ArrayList<Element>(body.select("script,style,noscript,object,embed,form,input,button,textarea,select,link,meta,base,svg"))) {
            if (attached(el, body)) el.remove();
        }
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            for (Attribute at : new ArrayList<Attribute>(el.attributes().asList())) {
                String key = at.getKey().toLowerCase(Locale.US);
                String val = at.getValue() == null ? "" : at.getValue().trim();
                String lowVal = val.toLowerCase(Locale.US);
                if (key.startsWith("on")) {
                    el.removeAttr(at.getKey());
                    continue;
                }
                if (key.equals("srcdoc") || key.equals("formaction") || key.equals("xlink:href")) {
                    el.removeAttr(at.getKey());
                    continue;
                }
                if ((key.equals("href") || key.equals("src") || key.equals("action") || key.equals("poster")
                        || key.equals("data") || key.equals("srcset")) && isDangerousUrl(lowVal)) {
                    el.removeAttr(at.getKey());
                    continue;
                }
                if (key.equals("style")) {
                    String s = lowVal.replaceAll("\\s+", "");
                    if (s.contains("expression(") || s.contains("javascript:") || s.contains("vbscript:")
                            || s.contains("behavior:") || s.contains("@import")) {
                        el.removeAttr(at.getKey());
                    }
                }
            }
        }
        // v5.3: every feed's own presentation (inline style / align / width / height / colors)
        // is dropped after cleanup: the reader stylesheet is the single source of layout truth.
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            el.removeAttr("style");
            el.removeAttr("align");
            el.removeAttr("bgcolor");
            el.removeAttr("face");
            el.removeAttr("color");
            el.removeAttr("size");
            if (!"img".equals(el.tagName().toLowerCase(Locale.US))) {
                el.removeAttr("width");
                el.removeAttr("height");
            }
        }
    }

    private static boolean isDangerousUrl(String low) {
        if (low == null) return false;
        String s = low.replaceAll("[\\s\\u0000-\\u001f]+", "");
        return s.startsWith("javascript:") || s.startsWith("vbscript:") || s.startsWith("data:text/html")
                || s.startsWith("data:application/") || s.startsWith("data:text/javascript");
    }

    // ------------------------------------------------------------------ v5.4 image captions

    /** Caption container class tokens observed in the wild (Ifanr, WordPress, WeChat mirrors ...). */
    private static final Set<String> CAPTION_TOKENS = new HashSet<String>(Arrays.asList(
            "caption", "image-caption", "photo-caption", "img-caption", "pic-caption", "picture-caption",
            "figure-caption", "figcaption", "media-caption", "gallery-caption", "img-desc", "pic-desc",
            "image-desc", "photo-desc", "image-description", "photo-description", "image-source",
            "photo-source", "img-source", "pic-source", "image-credit", "photo-credit", "img-credit",
            "pic-credit", "editor-image-source", "editor-image-caption", "imgCaption",
            // v5.3.2: short photo-credit lines (Engadget "gallery-image-credit" -> "LinkedIn")
            "gallery-image-credit", "credit-line", "image-credit-line", "photo-credit-line",
            "gallery-credit", "media-credit", "slide-credit"));

    /** Short CJK/EN caption lead-ins ("图｜", "图：", "图片来源：", "Photo:", "Credit:"). */
    private static final Pattern CAPTION_LEAD_RE = Pattern.compile(
            "^(?:(?:图片?|配图|题图|头图|插图|海报|图注|示意图|资料图)(?:来源|标注|说明|注)?\\s*[:：｜|]"
                    + "|(?:image|photo|picture|illustration|credit|source|via|fig\\.?)\\s*[:：|｜.]\\s*\\S)",
            Pattern.CASE_INSENSITIVE);

    /** A trailing caption-like fragment: "（图自：xxx）", "（摄影：xxx）", "(Image: xxx)". */
    private static final Pattern CAPTION_TAIL_RE = Pattern.compile(
            "^\\(?(?:图(?:片|源|自|为)?|摄影|拍摄|供图|来源|资料图|配图)\\s*[:：\\/／|｜]"
                    + "|^\\(?(?:image|photo|picture|credit)\\s*[:：/]",
            Pattern.CASE_INSENSITIVE);

    private static boolean hasCaptionToken(Element el) {
        if (el == null) return false;
        return hasSegmentToken(tokens(el), CAPTION_TOKENS);
    }

    /** True for a short line that reads like a caption (lead-in prefix or trailing credit note). */
    private static boolean looksLikeCaptionText(String t) {
        if (t == null) return false;
        String s = t.trim();
        if (s.length() == 0 || s.length() > 100) return false;
        if (CAPTION_LEAD_RE.matcher(s).find()) return true;
        if (s.length() <= 60 && CAPTION_TAIL_RE.matcher(s).find()) return true;
        return false;
    }

    /** The block that holds the image (and nothing else), used to find the sibling right below it. */
    private static Element imageBlock(Element img) {
        Element blk = img;
        for (int k = 0; k < 3; k++) {
            Element par = blk.parent();
            if (par == null) break;
            String ptag = par.tagName().toLowerCase(Locale.US);
            if (ptag.equals("body") || ptag.equals("article") || ptag.equals("section")
                    || ptag.equals("li") || ptag.equals("td") || ptag.equals("blockquote")) break;
            if (par.text().replace('\u00a0', ' ').trim().length() > 0) break;
            if (par.select("img").size() != 1) break;
            blk = par;
        }
        return blk;
    }

    /**
     * v5.4: marks the text that directly explains an image (figure/figcaption, caption-class
     * blocks, and short caption-like lines sitting right under an image) with {@code rss-cap}
     * so the stylesheet can render it small and centered under the picture.
     */
    private static void markImageCaptions(Element body) {
        if (body == null) return;
        // 1) semantic captions and caption-classed blocks anywhere in the body
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (!attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (tag.equals("figcaption")) {
                el.addClass("rss-cap");
                continue;
            }
            if (tag.equals("img") || tag.equals("figure") || tag.equals("body")) continue;
            if (el.hasClass("wp-caption-text") || el.hasClass("wp-caption")) {
                el.addClass("rss-cap");
                continue;
            }
            if (!hasCaptionToken(el)) continue;
            if (el.select("img,figure,table,video,iframe,pre,ul,ol").size() > 0) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 160) continue;
            el.addClass("rss-cap");
        }
        // 2) a short caption-like line right below an image block (no caption class at all)
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            if (inVideoCard(img)) continue;
            Element blk = imageBlock(img);
            if (blk.hasClass("rss-cap")) continue;
            Element sib = blk.nextElementSibling();
            int guard = 0;
            while (sib != null && guard++ < 3) {
                String stag = sib.tagName().toLowerCase(Locale.US);
                if (stag.equals("br") || stag.equals("hr")) {
                    sib = sib.nextElementSibling();
                    continue;
                }
                break;
            }
            if (sib == null) continue;
            String stag = sib.tagName().toLowerCase(Locale.US);
            if (stag.equals("img") || stag.equals("figure") || stag.equals("table") || stag.equals("ul")
                    || stag.equals("ol") || stag.equals("pre") || stag.equals("blockquote")
                    || stag.equals("h1") || stag.equals("h2") || stag.equals("h3") || stag.equals("h4")
                    || stag.equals("h5") || stag.equals("h6") || stag.equals("article")) continue;
            if (sib.select("img,figure,table,video,iframe,pre,ul,ol,blockquote,a").size() > 0) continue;
            if (sib.hasClass("rss-cap")) continue;
            String t = sib.text().replace('\u00a0', ' ').trim();
            if (!looksLikeCaptionText(t)) continue;
            sib.addClass("rss-cap");
            // tighten the picture's bottom gap so the caption hugs it
            if (blk.tagName().equalsIgnoreCase("p")) blk.addClass("rss-cap-before");
        }
    }

    /**
     * v5.3.2: text of an element ignoring caption subtrees ({@code .rss-cap}), so a picture
     * wrapper that holds only the image plus its credit/caption still counts as image-only.
     */
    private static String textWithoutCaptions(Element el) {
        if (el == null) return "";
        if (el.hasClass("rss-cap")) return "";
        if (el.select(".rss-cap").size() == 0) return el.text().replace('\u00a0', ' ').trim();
        Element copy = el.clone();
        for (Element cap : copy.getElementsByClass("rss-cap")) {
            cap.remove();
        }
        return copy.text().replace('\u00a0', ' ').trim();
    }

    /**
     * v5.3: rewrites the cleaned body of every feed into the same reading skeleton so the
     * reader stylesheet (not the source markup) decides how an article looks:
     * - body headings never compete with the page title (h1 -> h2);
     * - every image sits inside a {@code <figure>} (bare {@code <img>}, {@code <p><img></p>},
     *   {@code <div><img></div>} and link-wrapped images all become the same block);
     * - a caption directly below an image is moved into that image's {@code <figure>}.
     */
    private static void canonicalizeHtml(Element body) {
        if (body == null) return;
        for (Element h : new ArrayList<Element>(body.getElementsByTag("h1"))) {
            if (!attached(h, body)) continue;
            h.tagName("h2");
        }
        // v5.3.1: a paragraph that is entirely bold (or a bold lead-in line) is a section
        // lead-in written as body text; tag it so the stylesheet can give it heading presence.
        for (Element p : new ArrayList<Element>(body.getElementsByTag("p"))) {
            if (!attached(p, body)) continue;
            String pt = p.text().replace('\u00a0', ' ').trim();
            if (pt.length() == 0 || pt.length() > 48) continue;
            if (p.select("img,table,video,iframe,pre,ul,ol,blockquote,a").size() > 0) continue;
            if (p.hasClass("rss-cap") || p.hasClass("subtitle") || p.hasClass("standfirst")
                    || p.hasClass("lede") || p.hasClass("dek") || p.hasClass("summary")) continue;
            Elements kids = p.children();
            if (kids.size() == 0) continue;
            boolean allBold = true;
            boolean hasBold = false;
            for (Element k : kids) {
                String kt = k.tagName().toLowerCase(Locale.US);
                if (kt.equals("strong") || kt.equals("b")) {
                    hasBold = true;
                    continue;
                }
                if (k.text().replace('\u00a0', ' ').trim().length() == 0) continue;
                allBold = false;
                break;
            }
            // v5.6.13: a paragraph whose only children are <br> (or empty spans) is not a bold
            // lead-in; require at least one real <strong>/<b> child before promoting it.
            if (!allBold || !hasBold) continue;
            // a bold paragraph ending with sentence punctuation is emphasis prose, not a heading
            if (pt.endsWith("。") || pt.endsWith(".") || pt.endsWith("！") || pt.endsWith("!")
                    || pt.endsWith("？") || pt.endsWith("?")) continue;
            p.addClass("rss-subhead");
        }
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            // v7.2aw: keep video card posters out of figure wrapping
            if (inVideoCard(img)) continue;
            Element par = img.parent();
            if (par != null && "figure".equals(par.tagName().toLowerCase(Locale.US)) && attached(par, body)) continue;
            // leave images inside tables / code / text links alone: a <figure> there would break the host block
            Element anc = img.parent();
            boolean skip = false;
            for (int k = 0; k < 6 && anc != null && anc != body; k++, anc = anc.parent()) {
                String at = anc.tagName().toLowerCase(Locale.US);
                if (at.equals("table") || at.equals("td") || at.equals("th") || at.equals("pre") || at.equals("code")) {
                    skip = true;
                    break;
                }
                if (at.equals("a") && anc.text().replace('\u00a0', ' ').trim().length() > 0) {
                    skip = true;
                    break;
                }
            }
            if (skip) continue;
            // an inline image sitting in a paragraph with text keeps its place (the stylesheet still rounds it)
            Element p0 = img.parent();
            if (p0 != null && p0 != body && textWithoutCaptions(p0).length() > 0) continue;
            // climb to the outermost text-less wrapper that holds only this image
            Element blk = img;
            for (int k = 0; k < 4; k++) {
                Element up = blk.parent();
                if (up == null || up == body) break;
                String ut = up.tagName().toLowerCase(Locale.US);
                if (ut.equals("body") || ut.equals("figure") || ut.equals("li") || ut.equals("td")
                        || ut.equals("th") || ut.equals("blockquote")) break;
                if (textWithoutCaptions(up).length() > 0) break;
                if (up.select("img").size() != 1) break;
                if (up.select("table,video,pre,blockquote,iframe,hr,ul,ol").size() > 0) break;
                blk = up;
            }
            Element fig = new Element(org.jsoup.parser.Tag.valueOf("figure"), body.baseUri());
            if (blk == img) {
                img.replaceWith(fig);
                fig.appendChild(img);
            } else {
                Element up = blk.parent();
                if (up == null) continue;
                blk.before(fig);
                for (Node n : new ArrayList<Node>(blk.childNodes())) fig.appendChild(n);
                blk.remove();
            }
        }
        // a caption right below an image block belongs inside the same <figure>
        for (Element cap : new ArrayList<Element>(body.getElementsByClass("rss-cap"))) {
            if (!attached(cap, body)) continue;
            if ("figcaption".equals(cap.tagName().toLowerCase(Locale.US))) continue;
            Element par = cap.parent();
            if (par != null && "figure".equals(par.tagName().toLowerCase(Locale.US))) continue;
            Element prev = cap.previousElementSibling();
            int guard = 0;
            while (prev != null && guard++ < 3) {
                String pt = prev.tagName().toLowerCase(Locale.US);
                if (pt.equals("br") || pt.equals("hr")) {
                    prev = prev.previousElementSibling();
                    continue;
                }
                break;
            }
            if (prev == null || !"figure".equals(prev.tagName().toLowerCase(Locale.US))) continue;
            if (prev.select("img").size() == 0) continue;
            if (prev.select(".rss-cap").size() > 0) continue;
            cap.remove();
            prev.appendChild(cap);
        }
    }

    /**
     * v7.2bg: keeps the visual hierarchy of section headings consistent across feeds. Some
     * sources start their body at {@code <h3>} (or deeper) instead of {@code <h2>}; without
     * promotion the top-level section heading would render smaller than a later {@code <h2>}.
     * Shift every heading up so the shallowest heading in the body is always {@code <h2>}.
     */
    private static void normalizeHeadingLevels(Element body) {
        if (body == null) return;
        int min = 7;
        for (Element h : body.select("h1,h2,h3,h4,h5,h6")) {
            if (!attached(h, body)) continue;
            String tag = h.tagName().toLowerCase(Locale.US);
            if (tag.length() != 2) continue;
            int lvl = tag.charAt(1) - '0';
            if (lvl >= 1 && lvl <= 6 && lvl < min) min = lvl;
        }
        if (min > 6 || min <= 2) return;
        int delta = min - 2;
        for (Element h : new ArrayList<Element>(body.select("h1,h2,h3,h4,h5,h6"))) {
            if (!attached(h, body)) continue;
            String tag = h.tagName().toLowerCase(Locale.US);
            if (tag.length() != 2) continue;
            int lvl = tag.charAt(1) - '0';
            if (lvl < 1 || lvl > 6) continue;
            int nl = lvl - delta;
            if (nl < 2) nl = 2;
            if (nl > 6) nl = 6;
            if (nl != lvl) h.tagName("h" + nl);
        }
    }

    /**
     * v7.2bg: exact duplicate prose paragraphs (feeds that repeat the lede at the top and
     * bottom, newsletter boilerplate printed twice, repeated promo lines) are kept only once.
     * List items, table cells, quotes and captions are left alone: repeated short labels there
     * are structural, not duplication.
     */
    private static void dedupeParagraphs(Element body) {
        if (body == null) return;
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (Element p : new ArrayList<Element>(body.getElementsByTag("p"))) {
            if (!attached(p, body)) continue;
            if (p.select("img,video,iframe,table,pre").size() > 0) continue;
            Element par = p.parent();
            String pt = par == null ? "" : par.tagName().toLowerCase(Locale.US);
            if (pt.equals("li") || pt.equals("td") || pt.equals("th") || pt.equals("blockquote")
                    || pt.equals("figcaption") || pt.equals("figure")) continue;
            String t = p.text().replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
            if (t.length() < 40) continue;
            if (!seen.add(t)) p.remove();
        }
    }

    /** v5.0: wraps tables / pre blocks so narrow screens can scroll them horizontally. */
    private static void wrapScrollables(Element body) {
        if (body == null) return;
        for (Element t : new ArrayList<Element>(body.getElementsByTag("table"))) {
            if (!attached(t, body)) continue;
            Element parent = t.parent();
            if (parent != null && ("div".equals(parent.tagName().toLowerCase(Locale.US))
                    && parent.hasClass("rss-table-wrap"))) continue;
            t.wrap("<div class=\"rss-table-wrap\"></div>");
        }
        for (Element pre : new ArrayList<Element>(body.getElementsByTag("pre"))) {
            if (!attached(pre, body)) continue;
            Element parent = pre.parent();
            if (parent != null && "div".equals(parent.tagName().toLowerCase(Locale.US))
                    && parent.hasClass("rss-code-wrap")) continue;
            pre.wrap("<div class=\"rss-code-wrap\"></div>");
        }
    }

    /** v7.2aw: true when the element lives inside a reader video card (.rss-video). */
    private static boolean inVideoCard(Element el) {
        Element cur = el;
        for (int i = 0; i < 8 && cur != null; i++, cur = cur.parent()) {
            if (cur.hasClass("rss-video")) return true;
        }
        return false;
    }

    /**
     * v5.0: replaces unplayable audio with a readable fallback block (title + original link).
     * v7.2aw: a surviving {@code <video>} element becomes a playable reader video card.
     */
    private static void fallbackMedia(Element body) {
        if (body == null) return;
        for (Element m : new ArrayList<Element>(body.select("video"))) {
            if (!attached(m, body)) continue;
            String src = RssVideo.videoSource(m, body.baseUri());
            String poster = RssVideo.absUrl(m.attr("poster"), body.baseUri());
            if (RssVideo.isHttp(src)) {
                m.replaceWith(RssVideo.cardElement(body.baseUri(), src, poster, "direct", "视频"));
            } else {
                m.remove();
            }
        }
        for (Element m : new ArrayList<Element>(body.select("audio"))) {
            if (!attached(m, body)) continue;
            String src = m.attr("src").trim();
            String poster = m.attr("poster").trim();
            String title = m.attr("title").trim();
            if (src.length() == 0) {
                Elements sources = m.select("source");
                if (sources.size() > 0) src = sources.first().attr("src").trim();
            }
            // keep playable direct sources (mp3/m4a) with their poster; only fall back when
            // the element carries no usable source at all (typical for RSS feeds)
            boolean usable = src.startsWith("http://") || src.startsWith("https://");
            if (usable && !poster.isEmpty()) {
                // leave as is: WebView can show the poster/controls
                continue;
            }
            String label = title.length() > 0 ? title : "音频";
            Element box = new Element(org.jsoup.parser.Tag.valueOf("div"), body.baseUri());
            box.addClass("rss-media");
            Element a = new Element(org.jsoup.parser.Tag.valueOf("a"), body.baseUri());
            a.attr("href", usable ? src : (poster.length() > 0 ? poster : "#"));
            a.text("▶ " + label + (usable ? "（点击播放/查看原始链接）" : "（当前来源未提供可播放地址，点击查看原始内容）"));
            box.appendChild(a);
            m.replaceWith(box);
        }
    }

    // ------------------------------------------------------------------ v7.0 role normalization

    private static boolean nearTop(Element el, Element body, int maxTopIndex) {
        if (el == null || body == null) return false;
        Element cur = el;
        int guard = 0;
        while (cur != null && cur.parent() != null && cur.parent() != body && guard++ < 20) cur = cur.parent();
        if (cur == null || cur.parent() != body) return false;
        int idx = 0;
        for (Element sib : body.children()) {
            if (sib == cur) return idx < maxTopIndex;
            idx++;
        }
        return false;
    }

    private static String imageKey(String url) {
        if (url == null) return "";
        String u = url.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        u = u.replaceAll("^https?://", "").replaceAll("^//", "");
        if (u.startsWith("www.")) u = u.substring(4);
        return u;
    }

    private static String imageHost(String key) {
        if (key == null) return "";
        int slash = key.indexOf('/');
        String host = slash >= 0 ? key.substring(0, slash) : key;
        if (host.startsWith("www.")) host = host.substring(4);
        return host.toLowerCase(Locale.US);
    }

    /**
     * v7.1b: normalised file stem of an image URL. Strips the extension (including chained
     * ".jpg.webp") and trailing resize/variant suffixes such as ".640" / ".1200", "-1024x576",
     * "-1920-80", "@2x", "-scaled". IGN serves the same screenshot as ".../<name>_5dp1.jpg"
     * (enclosure) and ".../<name>_5dp1.640.jpg" / "..._5dp1.1200.jpg" (body / og:image), so
     * the raw URLs differ while the asset is identical.
     */
    private static String imageStem(String key) {
        if (key == null) return "";
        int slash = key.lastIndexOf('/');
        String base = (slash >= 0 ? key.substring(slash + 1) : key).toLowerCase(Locale.US);
        for (int i = 0; i < 2; i++) {
            String next = base.replaceAll("\\.(jpe?g|png|webp|gif|avif|bmp|jfif|tiff?)$", "");
            if (next.equals(base)) break;
            base = next;
        }
        for (int i = 0; i < 4; i++) {
            // Only unambiguous resize/variant markers are stripped: "1024x576", "w640", "@2x",
            // futurecdn "-1920-80", a dot-size suffix ".640" / ".1200" (IGN) and named variants.
            // A bare "_0122" is an identifier (The Verge photo sequence numbers), not a size —
            // stripping it would merge distinct frames, so single dash/underscore numbers stay.
            String next = base.replaceAll(
                    "(?:[._@-]\\d{2,4}x\\d{2,4}|[._-](?:w|h)\\d{2,4}|@\\d+x|-\\d{2,4}-\\d{2,4}|\\.\\d{2,4}|[._-](?:small|medium|large|thumb|thumbnail|scaled|resized|original|default|preview|full|sm|md|lg|xl))$",
                    "");
            if (next.equals(base)) break;
            base = next;
        }
        // v7.2ax: Engadget serves the same gallery asset as "<name>-<id>.jpg" inside the article
        // and as "l-<name>-<id>.jpg" (large variant) in the feed enclosure / og:image. Strip the
        // leading "l-" size prefix so the cover and the in-body lead image collapse into one
        // figure instead of showing the same picture twice at the top of the article.
        String noL = base.replaceAll("^l-", "");
        if (!noL.equals(base) && noL.length() >= 12) base = noL;
        return base;
    }

    private static boolean sameImageUrl(String a, String b) {
        String ka = imageKey(a);
        String kb = imageKey(b);
        if (ka.length() > 6 && ka.equals(kb)) return true;
        // same asset served under different size paths: BBC "/news/1024/branded/.../<uuid>.jpg"
        // vs "/ace/ws/640/.../<uuid>.jpg.webp"
        String ua = uuidKey(ka);
        String ub = uuidKey(kb);
        if (ua.length() >= 16 && ua.equals(ub)) return true;
        // v7.1b: same host + same normalised file stem (IGN enclosure vs ".640.jpg" body image,
        // WordPress "-1024x576" variants, CDN ".webp" copies). Require a reasonably long stem so
        // generic names like "image" or "1" never collapse distinct pictures.
        String ha = imageHost(ka);
        String hb = imageHost(kb);
        if (ha.length() == 0 || !ha.equals(hb)) return false;
        String sa = imageStem(ka);
        String sb = imageStem(kb);
        return sa.length() >= 12 && sa.equals(sb);
    }

    private static String uuidKey(String key) {
        if (key == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})")
                .matcher(key);
        return m.find() ? m.group(1) : "";
    }

    private static boolean isUsableCover(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.US);
        if (u.length() < 8 || u.startsWith("data:") || u.startsWith("about:") || u.startsWith("javascript:")) return false;
        if (u.endsWith(".svg") || u.contains(".svg?")) return false;
        if (u.matches("(?i).*(qrcode|qr[_-]?code|erweima|avatar|headimg|emoji|emoticon|spacer|pixel\\.gif|blank\\.gif|/logo|logo\\.|/icon|icon-\\d|/ui/|profile_image|author_profile).*")) return false;
        if (TINY_IMG_RE.matcher(u).find()) return false;
        return true;
    }

    private static String cleanByline(String s) {
        if (s == null) return "";
        String t = s.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        if (t.length() == 0) return "";
        t = t.replaceAll("(?i)^(published|updated|posted|last\\s+updated)\\s+", "");
        // v7.0: strip dates/times before truncating to the name pattern, otherwise "Dec" is
        // swallowed as part of the author name ("By Lawrence Bonk Dec. 16, 2026").
        t = t.replaceAll("\\s*[|｜·•]\\s*(?:\\d{4}[-/.年].*|\\d{1,2}:\\d{2}.*)$", "").trim();
        t = t.replaceAll("\\s*\\d{1,2}:\\d{2}.*$", "").trim();
        java.util.regex.Matcher dm = BYLINE_DATE_RE.matcher(t);
        if (dm.find()) t = t.substring(0, dm.start()).trim();
        java.util.regex.Matcher m = EN_BYLINE_RE.matcher(t);
        if (m.find()) t = t.substring(0, m.end());
        t = t.replaceAll("(?i)^(written|posted|words|edited)?\\s*by\\s+", "");
        t = t.replaceAll("^(文|作者|撰文|记者|编辑|责编|责任编辑|编译|策划)\\s*[|｜:：/／]\\s*", "");
        t = t.replaceAll("^(作者|撰文|文|by|author)\\s*[:：]?\\s*", "").trim();
        t = t.replaceAll("\\s*[|｜·•]\\s*$", "").trim();
        if (t.length() > 60) t = t.substring(0, 60).trim();
        return t;
    }

    private static boolean sameAuthor(String a, String b) {
        if (a == null || b == null) return false;
        String na = norm(a).toLowerCase(Locale.US);
        String nb = norm(b).toLowerCase(Locale.US);
        if (na.length() < 2 || nb.length() < 2) return false;
        return na.equals(nb) || na.contains(nb) || nb.contains(na);
    }

    /** v7.0: text-shaped byline lines near the top ("编译｜林绮蓓", "By Jane Doe"). */
    private static final Pattern BYLINE_TEXT_RE = Pattern.compile(
            "^(?:作者|撰文|文|编译|策划|编辑|责编|记者|通讯员|摄影|By|Written by|Words by|Text by|Posted by|Reporting by|Interview by)\\s*[|｜:：/／]\\s*\\S.{0,50}$",
            Pattern.CASE_INSENSITIVE);
    /** v7.0: credit/role meta lines ("策划｜Tina", "Edited by ...") that are not body prose. */
    private static final Pattern CREDIT_ROLE_RE = Pattern.compile(
            "^(?:策划|编辑|责编|责任编辑|审校|校对|排版|设计|监制|制片|出品|统筹|摄影|记者|撰文|编译|来源|原标题|文章来源|本文|图片|制图|视觉|美编|视频|剪辑|运营|审核|作者|编辑&制图|Edited by|Produced by|Illustration by|Photography by|Graphics by|Design by)\\s*[|｜:：/／]",
            Pattern.CASE_INSENSITIVE);

    /** v7.0: short production/credit lines ("总监制丨…", "(责编：…)", "分享让更多人看到…"). */
    private static final Pattern CREDIT_TAIL_RE = Pattern.compile(
            "^(?:(?:总监制|监制|总编辑|主编|统筹|策划|制片人?|出品人?|编辑[&＆]?制图|编辑|责编|责任编辑|校对|审校|审核|视觉|设计|制作|摄影|记者|撰文|作者|来源|原标题|题图)\\s*[丨|｜:：/／]"
                    + "|\\(?（?(?:责编|编辑|责任编辑)[:：]"
                    + "|分享让更多人看到|分享到|推荐阅读|相关阅读|延伸阅读|【[^】]{0,8}编辑[:：]"
                    + "|\\d+\\s*min(?:ute)?s?\\s+read$)",
            Pattern.CASE_INSENSITIVE);

    private static boolean isCreditTail(Element el, String tag, String t) {
        if (!(tag.equals("p") || tag.equals("div") || tag.equals("span"))) return false;
        if (t.length() == 0 || t.length() > 80) return false;
        if (el.select("img,table,video,iframe,pre,blockquote,figure").size() > 0) return false;
        if (el.select("a").size() > 2) return false;
        if (isProtectedContent(el)) return false;
        return CREDIT_TAIL_RE.matcher(t).find();
    }

    /**
     * v7.0: recognises the header roles inside the feed/page HTML and marks them with canonical
     * classes so the stylesheet and cleanup can protect them:
     *  - .rss-subtitle : standfirst / dek / lede near the top
     *  - .rss-byline   : author line (kept when the feed has no author; deduped otherwise)
     *  - .rss-cover    : cover / lead image (from item image or cover-like first image)
     */
    private static void markRoles(Element body, String title, String author, String coverUrl) {
        if (body == null) return;
        String feedAuthor = author == null ? "" : author.trim();
        // 1) subtitle
        Element sub = null;
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (!(tag.equals("p") || tag.equals("div") || tag.equals("span") || tag.equals("h2") || tag.equals("h3"))) continue;
            if (el.hasClass("rss-cover")) continue;
            boolean has = el.hasClass("rss-subtitle") || hasSegmentToken(tokens(el), SUBTITLE_TOKENS);
            if (!has) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() < 8 || t.length() > 260) continue;
            if (el.select("img,table,video,pre,figure,iframe,ul,ol").size() > 0) continue;
            if (el.getElementsByTag("p").size() > (tag.equals("p") ? 1 : 0)) continue;
            if (!nearTop(el, body, 3)) continue;
            el.addClass("rss-subtitle");
            sub = el;
            break;
        }
        // 2) byline
        Element byline = null;
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (!(tag.equals("p") || tag.equals("div") || tag.equals("span"))) continue;
            if (el.hasClass("rss-subtitle") || el.hasClass("rss-cover")) continue;
            if (el == sub) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            boolean textBy = t.length() <= 80 && BYLINE_TEXT_RE.matcher(t).matches();
            boolean has = el.hasClass("rss-byline") || hasSegmentToken(tokens(el), BYLINE_TOKENS)
                    || hasSegmentToken(tokens(el), META_TOKENS) || textBy;
            if (!has) continue;
            if (t.length() < 2 || t.length() > 140) continue;
            if (el.select("img,table,video,pre,ul,ol,blockquote,article,figure").size() > 0) continue;
            if (el.select("a").size() > 3) continue;
            if (!nearTop(el, body, 4)) continue;
            if (el.getElementsByTag("p").size() > (tag.equals("p") ? 1 : 0)) continue;
            // an author bio card is not a byline
            if (t.length() > 80 && (EN_BIO_RE.matcher(t).find() || AUTHOR_CARD_RE.matcher(t).find())) continue;
            String cleaned = cleanByline(t);
            if (cleaned.length() < 2 || cleaned.length() > 60) continue;
            if (BYLINE_META_ONLY_RE.matcher(cleaned).matches()) continue;
            if (EN_DATE_RE.matcher(cleaned).find() && cleaned.replaceAll("[^\\p{L}]", "").length() <= 12) continue;
            el.empty();
            el.appendText(cleaned);
            // drop old byline/meta classes so only the canonical role class remains
            // (jsoup 1.7.3 caches classNames, so attr("class", ...) would leave a stale cache)
            for (String oc : new ArrayList<String>(el.classNames())) el.removeClass(oc);
            el.addClass("rss-byline");
            byline = el;
            break;
        }
        if (byline != null && feedAuthor.length() > 0 && sameAuthor(feedAuthor, byline.text())) {
            byline.remove();
            byline = null;
        }
        // 2b) credit/role meta lines at the top ("策划｜Tina", "Edited by ...") are not body prose
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            if (el.hasClass("rss-byline") || el.hasClass("rss-subtitle") || el.hasClass("rss-cover")) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (!(tag.equals("p") || tag.equals("div") || tag.equals("span"))) continue;
            if (el.select("img,table,figure,video,ul,ol,blockquote").size() > 0) continue;
            if (el.getElementsByTag("p").size() > (tag.equals("p") ? 1 : 0)) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 || t.length() > 80) continue;
            if (!nearTop(el, body, 6)) continue;
            if (CREDIT_ROLE_RE.matcher(t).find() || BYLINE_TEXT_RE.matcher(t).matches()) el.remove();
        }
        // 3) cover
        String cover = coverUrl == null ? "" : coverUrl.trim();
        if (cover.length() > 0 && !isUsableCover(cover)) cover = "";
        Element target = null;
        // v7.2ax: when the item cover is the same picture as a video card's poster, the card
        // already shows it (with its play badge); inserting a separate cover figure would
        // print the same image twice at the top of the article.
        boolean coverInVideo = false;
        if (cover.length() > 0) {
            for (Element img : body.getElementsByTag("img")) {
                if (!attached(img, body)) continue;
                // v7.2aw: a video card poster is not the article cover
                if (inVideoCard(img)) {
                    if (sameImageUrl(img.attr("src"), cover)) coverInVideo = true;
                    continue;
                }
                if (sameImageUrl(img.attr("src"), cover)) { target = img; break; }
            }
        }
        // v7.2bg: when the cover picture is already the poster of a video card, a plain inline
        // copy of the same picture (gcores ships both) would print it twice. Drop the copy and
        // skip the separate cover figure; the card keeps showing the picture.
        if (coverInVideo) {
            target = null;
            for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
                if (!attached(img, body) || inVideoCard(img)) continue;
                if (!sameImageUrl(img.attr("src"), cover)) continue;
                Element par = img.parent();
                img.remove();
                if (par != null && par != body && "figure".equals(par.tagName().toLowerCase(Locale.US))
                        && par.select("img").isEmpty()) {
                    par.remove();
                }
            }
        }
        if (target == null) {
            for (Element img : body.getElementsByTag("img")) {
                if (!attached(img, body)) continue;
                if (inVideoCard(img)) continue;
                if (!nearTop(img, body, 4)) continue;
                if (isJunkImage(img)) continue;
                Element par = img.parent();
                String raw = img.attr("class") + " " + img.attr("id") + " "
                        + (par == null ? "" : par.attr("class") + " " + par.attr("id"));
                if (COVER_CLASS_RE.matcher(raw).find()) { target = img; break; }
            }
        }
        if (target != null) {
            Element fig = target.parent();
            if (fig == null || !"figure".equals(fig.tagName().toLowerCase(Locale.US))) {
                Element nf = new Element(org.jsoup.parser.Tag.valueOf("figure"), body.baseUri());
                nf.addClass("rss-cover");
                target.replaceWith(nf);
                nf.appendChild(target);
                fig = nf;
            } else {
                fig.addClass("rss-cover");
            }
            String src = target.attr("src");
            for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
                if (img == target || !attached(img, body)) continue;
                if (inVideoCard(img)) continue;
                if (!sameImageUrl(img.attr("src"), src)) continue;
                Element f = img.parent();
                if (f != null && f != body && "figure".equals(f.tagName().toLowerCase(Locale.US))) f.remove();
                else img.remove();
            }
        } else if (cover.length() > 0 && !coverInVideo) {
            Element nf = new Element(org.jsoup.parser.Tag.valueOf("figure"), body.baseUri());
            nf.addClass("rss-cover");
            Element img = new Element(org.jsoup.parser.Tag.valueOf("img"), body.baseUri());
            img.attr("src", cover);
            img.attr("alt", "");
            nf.appendChild(img);
            // insert after subtitle / byline when they are top-level, so reading order stays
            // title -> subtitle -> author -> cover -> body
            Element anchorEl = null;
            for (Element ch : body.children()) {
                if (ch.hasClass("rss-subtitle") || ch.hasClass("rss-byline")) anchorEl = ch;
            }
            if (anchorEl != null) anchorEl.after(nf);
            else body.prependChild(nf);
        }
        // 4) a cover figure nested inside an otherwise empty <p> would break block margins
        for (Element fig : new ArrayList<Element>(body.select("figure.rss-cover"))) {
            if (!attached(fig, body)) continue;
            Element par = fig.parent();
            if (par == null || !"p".equals(par.tagName().toLowerCase(Locale.US))) continue;
            String rest = par.text().replace('\u00a0', ' ').trim();
            if (rest.length() > 0 && par.select("figure").size() != 1) continue;
            par.before(fig);
            if (par.text().trim().length() == 0 && par.select("img,video,iframe").isEmpty()) par.remove();
        }
    }

    private static void cleanup(Element body, Plan plan, String title, String baseUrl) {
        cleanup(body, plan, title, baseUrl, null, null);
    }

    private static void cleanup(Element body, Plan plan, String title, String baseUrl, String author, String coverUrl) {
        int mask = plan.mask < 0 ? M_DEFAULT : plan.mask;
        // v4.7: placeholders and "read more" links are part of the minimal output; keep them on
        // even for old plans that predate those bits.
        mask |= M_PLACEHOLDER | M_READMORE;

        // v5.0: loose text nodes become paragraphs, images get lazy/srcset/relative handling
        wrapLooseText(body);
        // v5.6.15: Discourse oneboxes (link preview cards in forum posts) are <aside> blocks with
        // a 256px avatar and an <h3> title; flatten them into a single linked paragraph so the
        // link text and summary survive without a giant logo or heading hijacking the page.
        normalizeOneboxes(body);
        // v5.6.15: Discourse RSS footer ("2 个帖子 - 2 位参与者" / "2 posts - 2 participants").
        for (Element fe : new ArrayList<Element>(body.select("p, div, small, span"))) {
            if (fe == body || !attached(fe, body)) continue;
            String ft = fe.text().replace('\u00a0', ' ').trim();
            if (ft.length() == 0 || ft.length() > 40) continue;
            if (POSTS_SUMMARY_RE.matcher(ft).matches()) fe.remove();
        }
        // v5.6.13: Draft.js editors (gcores and similar) shape paragraphs as nested div wrappers
        // (div.public-DraftStyleDefault-block inside block wrappers). Promote the leaf wrappers to
        // real paragraphs so the stylesheet's p rules (spacing, alignment, font size) apply.
        for (Element d : new ArrayList<Element>(body.getElementsByClass("public-DraftStyleDefault-block"))) {
            if (!attached(d, body)) continue;
            boolean leaf = true;
            for (Element ch : d.children()) {
                String ct = ch.tagName().toLowerCase(Locale.US);
                if (ct.equals("div") || ct.equals("p") || ct.equals("ul") || ct.equals("ol")
                        || ct.equals("figure") || ct.equals("table") || ct.equals("pre")
                        || ct.equals("blockquote") || ct.equals("img") || ct.equals("section")) {
                    leaf = false;
                    break;
                }
            }
            if (!leaf) continue;
            Element p = new Element(org.jsoup.parser.Tag.valueOf("p"), d.baseUri());
            p.html(d.html());
            d.replaceWith(p);
        }
        // v5.6.13: carousel chrome left in static markup by gallery widgets (slick pager digits,
        // arrows and the "1 / 3" counter) is not article content.
        for (Element e : new ArrayList<Element>(body.select("button.slick-arrow, ul.slick-dots, .gallery_indexOf, .originalPage_labels, .originalPage_btmTags"))) {
            e.remove();
        }
        normalizeImages(body, baseUrl);
        // v7.2al: host-scoped cleanups for the curated feeds (prompt footer, byline pairs,
        // share QR, low-res gallery images ...) before header roles and the generic passes
        try {
            RssSites.clean(body, baseUrl, title, author, coverUrl);
        } catch (Throwable ignored) {
        }
        // v7.0: mark header roles (subtitle / byline / cover) before any noise or meta cleanup
        markRoles(body, title, author, coverUrl);

        // 2) junk images: QR codes, emoji, avatars, logos, banners, tracking pixels.
        // v5.0: never delete a figure/figcaption with the image, never delete a cover image.
        for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
            if (!attached(img, body)) continue;
            if (inVideoCard(img)) continue;
            if (isJunkImage(img) && !isCoverImage(img) && !hasCaption(img)) {
                Element p = img.parent();
                img.remove();
                if (p != null && "a".equals(p.tagName().toLowerCase(Locale.US))
                        && p.text().trim().length() == 0 && p.select("img").size() == 0) {
                    p.remove();
                }
            }
        }
        // 3) unwrap links that only wrap an image (image banners / linked thumbnails)
        for (Element a : new ArrayList<Element>(body.getElementsByTag("a"))) {
            if (!attached(a, body)) continue;
            if (a.text().replace('\u00a0', ' ').trim().length() == 0 && a.children().size() == 1
                    && "img".equals(a.child(0).tagName().toLowerCase(Locale.US))) {
                a.replaceWith(a.child(0));
            }
        }
        // 3b) "查看全文 / 阅读原文" links left in feed excerpts (often the whole tail)
        if ((mask & M_READMORE) != 0) {
            for (Element a : new ArrayList<Element>(body.getElementsByTag("a"))) {
                if (!attached(a, body)) continue;
                String t = a.text().replace('\u00a0', ' ').trim();
                if (!isReadMoreLine(a, "a", t)) continue;
                Element p = a.parent();
                a.remove();
                if (p != null && !p.equals(body) && p.text().replace('\u00a0', ' ').trim().length() == 0
                        && p.select("img,table,video,iframe").size() == 0) {
                    p.remove();
                }
            }
        }
        // 4a0) v5.0: leading <hr> / separator blocks must not block the top-of-body scans.
        // Runs unconditionally: a leading divider carries no content and would otherwise
        // terminate every top-of-body scan below.
        trimLeadingEmpty(body);
        // 4a) duplicate title / meta byline at the very top
        String nt = norm(title);
        Elements top = body.children();
        int checked = 0;
        for (int i = 0; i < top.size() && checked < 5; i++) {
            Element el = top.get(i);
            if (!attached(el, body)) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            if (t.length() == 0 && el.select("img,table,video,pre,hr").size() == 0) {
                el.remove();
                continue;
            }
            checked++;
            // v7.0: header roles are never meta noise; a byline duplicating the feed author is dropped
            if (el.hasClass("rss-subtitle") || el.hasClass("rss-cover") || el.hasClass("rss-video")) continue;
            if (el.hasClass("rss-byline")) {
                if (author != null && author.trim().length() > 0 && sameAuthor(author, t)) {
                    el.remove();
                    continue;
                }
                continue;
            }
            if ((mask & M_DUPLICATE_TITLE) != 0 && nt.length() >= 4 && isDuplicateTitle(el, norm(t), nt)) {
                el.remove();
                continue;
            }
            // v5.1: the duplicate title is often wrapped together with a subtitle/byline
            // (Engadget "news-article", Verge "standard-lede"). Strip the heading only.
            if ((mask & M_DUPLICATE_TITLE) != 0 && nt.length() >= 4 && isDuplicateTitleBlock(el, nt)) {
                stripNestedDuplicateTitle(el, nt);
                String rest = el.text().replace('\u00a0', ' ').trim();
                if (rest.length() == 0 && el.select("img,table,video,pre,hr").size() == 0) {
                    el.remove();
                    continue;
                }
            }
            if ((mask & M_FIRST_PARAGRAPH) != 0 && checked <= 2 && isMetaLine(el, t)) {
                el.remove();
                continue;
            }
        }
        // 4a3) v5.1: English byline / timestamp / meta lines nested inside a top-of-body
        // container (the 4a scan only sees direct children of body). Applies only to short
        // blocks near the top so real prose is never touched.
        if ((mask & M_FIRST_PARAGRAPH) != 0) {
            int visited = 0;
            for (Element el : new ArrayList<Element>(body.getAllElements())) {
                if (el == body || !attached(el, body)) continue;
                if (++visited > 60) break;
                String tag = el.tagName().toLowerCase(Locale.US);
                if (!tag.equals("div") && !tag.equals("span") && !tag.equals("p")) continue;
                if (el.select("img,table,video,pre,ul,ol,blockquote").size() > 0) continue;
                if (el.hasClass("rss-subtitle") || el.hasClass("rss-byline") || el.hasClass("rss-cover")
                        || el.hasClass("rss-video") || inVideoCard(el)) continue;
                String t = el.text().replace('\u00a0', ' ').trim();
                if (t.length() == 0 || t.length() > 60) continue;
                if (el.select("a").size() > 1) continue;
                if (!isMetaLine(el, t)) continue;
                // only remove when the block is not the whole container of real prose
                if (el.select("p").size() > 0) continue;
                el.remove();
            }
        }
        // 4a4) v5.1: an opening paragraph repeated verbatim at the top (Verge renders the lede
        // twice: once as the standfirst and once in the lede block). Keep the first occurrence.
        if ((mask & M_EMPTY) != 0) {
            String prevP = null;
            int seen = 0;
            for (Element el : new ArrayList<Element>(body.getAllElements())) {
                if (el == body || !attached(el, body)) continue;
                if (!"p".equals(el.tagName().toLowerCase(Locale.US))) continue;
                if (el.select("img,table,video,pre,blockquote").size() > 0) continue;
                String t = el.text().replace('\u00a0', ' ').trim();
                if (t.length() < 40) continue;
                if (seen++ > 6) break;
                String npt = norm(t);
                if (prevP != null && npt.equals(prevP)) {
                    el.remove();
                    continue;
                }
                prevP = npt;
            }
        }
        // 4a2) platform boilerplate lines at the very top (e.g. Matrix intro, "仅对标题和排版略作修改")
        if ((mask & M_PROMO) != 0) {
            // v5.0: a feed excerpt may be a bare text node (no block wrapper); drop it when it is
            // platform boilerplate and nothing else precedes it
            boolean bareLead = true;
            boolean hadNonBlankText = false;
            for (Node n : body.childNodes()) {
                if (n instanceof TextNode) {
                    if (!((TextNode) n).isBlank()) hadNonBlankText = true;
                } else if (n instanceof Element) {
                    bareLead = false;
                    break;
                }
            }
            // only drop a bare boilerplate lead when real text follows it; otherwise the whole
            // excerpt would vanish (apply() would have to fall back to the raw text)
            boolean textAfter = false;
            for (Element pe : body.getAllElements()) {
                if (pe == body) continue;
                if (pe.text().replace('\u00a0', ' ').trim().length() > 0) {
                    textAfter = true;
                    break;
                }
            }
            if (bareLead && hadNonBlankText && textAfter) {
                String t0 = body.text().replace('\u00a0', ' ').trim();
                if (t0.length() > 0 && t0.length() <= 300
                        && (PROMO_LEAD_RE.matcher(t0).find() || PROMO_LEAD_ANY_RE.matcher(t0).find())
                        && (t0.length() <= 200 || PROMO_LEAD_RE.matcher(t0).find())) {
                    for (Node n : new ArrayList<Node>(body.childNodes())) {
                        if (n instanceof TextNode && !((TextNode) n).isBlank()) n.remove();
                    }
                }
            }
            for (int i = 0; i < 6; i++) {
                Element first = firstLeafBlockAfterRoles(body);
                if (first == null) break;
                String ft = first.tagName().toLowerCase(Locale.US);
                if (ft.equals("hr")) {
                    first.remove();
                    continue;
                }
                if (!ft.equals("p") && !ft.equals("div") && !ft.equals("h2") && !ft.equals("h3")
                        && !ft.equals("blockquote")) break;
                if (first.select("img,table,video,iframe,pre").size() > 0) break;
                String t = first.text().replace('\u00a0', ' ').trim();
                if (t.length() == 0 || t.length() > 300) break;
                if (!PROMO_LEAD_RE.matcher(t).find() && !PROMO_LEAD_ANY_RE.matcher(t).find()) break;
                // v5.0: only drop short boilerplate blocks; never a real prose paragraph that
                // merely mentions Matrix in passing
                if (t.length() > 200 && !PROMO_LEAD_RE.matcher(t).find()) break;
                first.remove();
            }
        }
        // 4b) related-reading heading followed by a list of links
        if ((mask & M_RELATED) != 0) {
            top = body.children();
            for (int i = 0; i < top.size(); i++) {
                Element el = top.get(i);
                if (!attached(el, body)) continue;
                String t = el.text().replace('\u00a0', ' ').trim();
                if (t.length() <= 40 && RELATED_RE.matcher(t).find() && isHeadingLike(el)) {
                    Element nx = el.nextElementSibling();
                    el.remove();
                    int cnt = 0;
                    while (nx != null && cnt < 4) {
                        Element next = nx.nextElementSibling();
                        String ntag = nx.tagName().toLowerCase(Locale.US);
                        String ntx = nx.text().replace('\u00a0', ' ').trim();
                        boolean listy = ntag.equals("ul") || ntag.equals("ol") || ntag.equals("dl")
                                || (ntx.length() < 400 && nx.select("a").size() >= 2 && linkRatio(nx) > 0.5);
                        if (!listy) break;
                        nx.remove();
                        nx = next;
                        cnt++;
                    }
                }
            }
        }
        // 4c) v5.0: first/last image positions never delete by position alone. Only a leading
        // cover banner explicitly marked as such (and without a caption) is dropped here.
        trimLeadingEmpty(body);
        if ((mask & M_FIRST_IMAGE) != 0) {
            Element first = firstBlock(body);
            if (first != null && isImageOnly(first) && !hasCaption(first)
                    && first.select("img[class*=cover],img[class*=hero],img[class*=lead],img[class*=banner]").size() > 0
                    && body.text().replace('\u00a0', ' ').trim().length() > 20) {
                first.remove();
            }
        }
        if ((mask & M_LAST_IMAGE) != 0) {
            Element last = lastBlock(body);
            if (last != null && isImageOnly(last) && !hasCaption(last)
                    && last.select("img[class*=banner],img[class*=promo],img[class*=advert]").size() > 0
                    && body.text().replace('\u00a0', ' ').trim().length() > 20) {
                last.remove();
            }
        }
        // 4d) deep scan for noise blocks
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (!CANDIDATE_TAGS.contains(tag)) continue;
            if (el.hasClass("rss-cap") || el.hasClass("rss-cover") || el.hasClass("rss-subtitle")
                    || el.hasClass("rss-byline")) continue;
            Set<String> toks = tokens(el);
            String t = el.text().replace('\u00a0', ' ').trim();
            if ((mask & M_READMORE) != 0 && isReadMoreLine(el, tag, t)) {
                el.remove();
                continue;
            }
            if ((mask & M_PLACEHOLDER) != 0 && isPlaceholder(el, t)) {
                el.remove();
                continue;
            }
            // v5.1: mask bits gate every cleanup; weaker signals still need the DOM second check
            if ((mask & M_NAV) != 0 && isCategoryCrumb(el, tag, t)) {
                el.remove();
                continue;
            }
            if ((mask & M_NAV) != 0 && isNavLike(el, tag, t, toks)) {
                el.remove();
                continue;
            }
            if ((mask & M_RELATED) != 0 && isRelated(el, tag, t, toks)) {
                el.remove();
                continue;
            }
            if ((mask & M_PROMO) != 0 && isPromo(el, tag, t, toks)) {
                el.remove();
                continue;
            }
            if ((mask & M_PROMO) != 0 && isCreditTail(el, tag, t)) {
                el.remove();
                continue;
            }
            if ((mask & M_AUTHOR_CARD) != 0 && isAuthorCard(el, t, toks)
                    && (isStrongAuthorCard(el, t, toks) || isNoiseContainer(el))) {
                el.remove();
                continue;
            }
            if ((mask & M_TAGS) != 0 && isTags(el, t, toks)) {
                el.remove();
                continue;
            }
            if ((mask & M_LINKS) != 0 && isLinkList(el, tag, t) && isNoiseContainer(el)) {
                el.remove();
                continue;
            }
            if ((mask & M_HR) != 0 && tag.equals("hr")) {
                el.remove();
                continue;
            }
            if ((mask & M_EMPTY) != 0 && isEmptyFiller(el, tag, t)) {
                el.remove();
                continue;
            }
        }
        // 4d2) v5.1: image credit / caption lines left behind when the image was removed,
        // and exact duplicate images (same src repeated inside a gallery wrapper).
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            if (tag.equals("img") || tag.equals("figure") || tag.equals("figcaption")) continue;
            String t = el.text().replace('\u00a0', ' ').trim();
            Set<String> toks = tokens(el);
            boolean creditBox = hasSegmentToken(toks, CREDIT_TOKENS);
            if (el.select("img").size() > 0) {
                // a wrapper that holds both the photo and its credit link: keep the photo,
                // drop the bare credit anchor (otherwise it renders as a stray text line)
                if (creditBox) {
                    for (Element a : new ArrayList<Element>(el.select("a"))) {
                        if (!attached(a, body)) continue;
                        if (a.select("img").size() > 0) continue;
                        String at = a.text().replace('\u00a0', ' ').trim();
                        if (at.length() == 0 || at.length() > 100) continue;
                        // v5.3.2: an anchor explicitly classed as a credit/caption
                        // ("gallery-image-credit") becomes the picture's caption (small,
                        // centered under the image) instead of being thrown away.
                        if (hasCaptionToken(a) || hasSegmentToken(tokens(a), CREDIT_TOKENS)) {
                            Element sp = new Element(org.jsoup.parser.Tag.valueOf("span"), body.baseUri());
                            String cls = a.attr("class").trim();
                            if (cls.length() > 0) sp.attr("class", cls);
                            sp.text(at);
                            a.replaceWith(sp);
                        } else {
                            a.remove();
                        }
                    }
                }
                continue;
            }
            if (tag.equals("figcaption")) continue;
            if (el.hasClass("rss-cap")) continue;
            if (el.select("cite").size() > 0) continue;
            if (isCreditLine(el, t)) {
                el.remove();
            }
        }
        {
            Set<String> seenSrc = new HashSet<String>();
            for (Element img : new ArrayList<Element>(body.getElementsByTag("img"))) {
                if (!attached(img, body)) continue;
                if (inVideoCard(img)) continue;
                String src = img.attr("src").trim();
                if (src.length() == 0) continue;
                if (!seenSrc.add(src)) img.remove();
            }
        }
        // 4e) trailing promo / credit lines (short standalone paragraphs at the end)
        if ((mask & M_PROMO) != 0) {
            for (int i = 0; i < 4; i++) {
                Element last = lastBlock(body);
                if (last == null) break;
                String lt = last.tagName().toLowerCase(Locale.US);
                if (!lt.equals("p") && !lt.equals("div") && !lt.equals("h2") && !lt.equals("h3")) break;
                String t = last.text().replace('\u00a0', ' ').trim();
                if (t.length() == 0 || t.length() > 120) break;
                if (last.select("img,table,video,iframe,pre").size() > 0) break;
                boolean hit = PROMO_TAIL_RE.matcher(t).find()
                        || (t.length() <= 100 && PROMO_RE.matcher(t).find());
                if (!hit) break;
                last.remove();
            }
        }
        // v5.4: mark image captions (small, centered under the picture) before the final tidy
        // so the caption class is already present when empty wrappers are dropped.
        markImageCaptions(body);
        // v5.3: unify the cleaned markup of every feed into the same reading skeleton
        // (h1 -> h2, plain images -> figure, captions inside figure, no inline styling).
        canonicalizeHtml(body);
        // v7.2bg: consistent section-heading hierarchy and exact-duplicate paragraph removal
        normalizeHeadingLevels(body);
        dedupeParagraphs(body);
        // 5) final tidy: drop wrappers left empty after removals; unwrap figure that only
        // wraps a placeholder-free single image? (keep figures: they are semantic captions)
        for (Element el : new ArrayList<Element>(body.getAllElements())) {
            if (el == body || !attached(el, body)) continue;
            String tag = el.tagName().toLowerCase(Locale.US);
            // v5.6.15: drop headings left empty after anchors/noise were stripped (<h2><a name></a></h2>)
            if (tag.length() == 2 && tag.charAt(0) == 'h' && tag.charAt(1) >= '1' && tag.charAt(1) <= '6') {
                if (el.text().replace('\u00a0', ' ').trim().length() == 0
                        && el.select("img,table,video,iframe,hr,pre,svg,canvas,audio").size() == 0) {
                    el.remove();
                }
                continue;
            }
            if (tag.equals("p") || tag.equals("div") || tag.equals("span") || tag.equals("section")
                    || tag.equals("li") || tag.equals("a") || tag.equals("figure") || tag.equals("ul")
                    || tag.equals("ol") || tag.equals("table")) {
                // v7.2ba: .rss-video-play is an empty span drawn purely by CSS (the play
                // disc on a posterless video card); the empty-tag sweep must keep it.
                if (!el.hasClass("rss-video-play")
                        && el.text().replace('\u00a0', ' ').trim().length() == 0
                        && el.select("img,table,video,iframe,hr,pre,svg,canvas,audio").size() == 0) {
                    el.remove();
                }
                continue;
            }
            // v7.2ax: Engadget wraps its lead image in <figure><source></source><source></source>
            // <img/></figure>; jsoup keeps empty <source>/<track> stubs that serve no purpose
            if (tag.equals("source") || tag.equals("track")) {
                if (el.attr("src").trim().length() == 0) el.remove();
            }
        }
        // v5.0: table/code wrappers, media fallback and HTML safety run after cleanup
        wrapScrollables(body);
        markUrlParagraphs(body);
        fallbackMedia(body);
        sanitizeHtml(body);
    }

    /**
     * v5.6.11: a paragraph holding a long unbreakable URL cannot be justified without
     * stretching its CJK glyphs across the line; leave those paragraphs left-aligned.
     */
    private static void markUrlParagraphs(Element body) {
        if (body == null) return;
        for (Element a : body.select("a")) {
            if (!attached(a, body)) continue;
            String t = a.text() == null ? "" : a.text().replace('\u00a0', ' ').trim();
            if (t.length() < 24 || t.indexOf(' ') >= 0 || t.indexOf('\u3000') >= 0) continue;
            if (t.indexOf("://") < 0 && !t.startsWith("www.") && t.indexOf('.') < 0) continue;
            Element par = a.parent();
            while (par != null && par != body && !"p".equals(par.tagName().toLowerCase(Locale.US))) {
                par = par.parent();
            }
            if (par == null || par == body) continue;
            par.addClass("rss-url");
        }
        // v7.2bh: also cover plain-text long ASCII tokens (not wrapped in <a>): paths, code
        // identifiers and bare URLs inside CJK prose would otherwise stretch justified lines.
        for (Element p : new ArrayList<Element>(body.getElementsByTag("p"))) {
            if (!attached(p, body)) continue;
            if (p.hasClass("rss-url") || p.hasClass("rss-cap") || p.hasClass("rss-subtitle")
                    || p.hasClass("rss-byline") || p.hasClass("rss-author") || p.hasClass("rss-tr")
                    || p.hasClass("rss-cap-before")) continue;
            String t = p.text();
            if (t == null || t.length() < 24) continue;
            if (LONG_ASCII_TOKEN_RE.matcher(t).find()) p.addClass("rss-url");
        }
    }

    /** v5.0: drop leading divider / empty paragraphs that would otherwise block top-of-body scans. */
    private static void trimLeadingEmpty(Element body) {
        for (int i = 0; i < 6; i++) {
            Elements kids = body.children();
            if (kids.isEmpty()) break;
            Element first = kids.first();
            String ft = first.tagName().toLowerCase(Locale.US);
            if (ft.equals("hr") || ft.equals("br")) {
                first.remove();
                continue;
            }
            if (ft.equals("p") && first.text().replace('\u00a0', ' ').trim().length() == 0
                    && first.select("img,table,video,pre,iframe").size() == 0) {
                first.remove();
                continue;
            }
            break;
        }
    }

    /** v7.0: first content block after the header role blocks (subtitle / byline / cover). */
    private static Element firstBlockAfterRoles(Element body) {
        for (Element el : body.children()) {
            if (el.hasClass("rss-byline") || el.hasClass("rss-subtitle") || el.hasClass("rss-cover")) continue;
            if (el.text().replace('\u00a0', ' ').trim().length() > 0 || el.select("img").size() > 0) return el;
        }
        return null;
    }

    /**
     * v7.0: descends through leading wrapper containers to the first real text block, so a
     * platform promo paragraph wrapped inside the article container (e.g. sspai Matrix intro)
     * is still seen as the leading block and removed.
     */
    private static Element firstLeafBlockAfterRoles(Element body) {
        Element cur = firstBlockAfterRoles(body);
        int guard = 0;
        while (cur != null && guard++ < 6) {
            String tag = cur.tagName().toLowerCase(Locale.US);
            if (!(tag.equals("div") || tag.equals("section") || tag.equals("article"))) break;
            Element child = null;
            for (Element ch : cur.children()) {
                if (ch.hasClass("rss-byline") || ch.hasClass("rss-subtitle") || ch.hasClass("rss-cover")) continue;
                if (ch.text().replace('\u00a0', ' ').trim().length() > 0 || ch.select("img").size() > 0) {
                    child = ch;
                    break;
                }
            }
            if (child == null) break;
            cur = child;
        }
        return cur;
    }

    private static Element firstBlock(Element body) {
        Elements kids = body.children();
        for (int i = 0; i < kids.size(); i++) {
            Element el = kids.get(i);
            if (el.text().replace('\u00a0', ' ').trim().length() > 0 || el.select("img").size() > 0) return el;
        }
        return null;
    }

    private static Element lastBlock(Element body) {
        Elements kids = body.children();
        for (int i = kids.size() - 1; i >= 0; i--) {
            Element el = kids.get(i);
            if (el.text().replace('\u00a0', ' ').trim().length() > 0 || el.select("img").size() > 0) return el;
        }
        return null;
    }

    // ------------------------------------------------------------------ render

    /**
     * v6.0: true when the visible article text is mostly Latin script (English etc.), used to
     * give Latin reading a slightly wider paragraph rhythm. CJK-dominant text returns false.
     */
    public static boolean isLatinDominant(String content) {
        if (content == null || content.length() == 0) return false;
        String t;
        try {
            t = Jsoup.parseBodyFragment(content).text();
        } catch (Throwable e) {
            t = content;
        }
        if (t == null || t.length() == 0) return false;
        int latin = 0, cjk = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) latin++;
            else if (c >= 0x4E00 && c <= 0x9FFF) cjk++;
        }
        int letters = latin + cjk;
        if (letters < 120) return false;
        return latin * 10 >= letters * 6 && cjk * 10 <= letters * 3;
    }

    /**
     * v5.6.12: adds native lazy-loading hints to article images right before they enter the
     * WebView. Off-screen pictures are then requested only as the reader scrolls; WebViews
     * without lazy-loading support simply ignore the extra attributes.
     */
    public static String lazyImages(String html) {
        if (html == null || html.length() == 0) return "";
        try {
            return html.replaceAll("(?i)<img\\b(?![^>]*\\bloading=)", "<img loading=\"lazy\" decoding=\"async\"");
        } catch (Throwable t) {
            return html;
        }
    }

    /**
     * Cleans the article body according to the plan. Returns the inner HTML of the reading
     * container (without the page chrome): only body text and images, no AI-authored blocks.
     */
    public static String apply(Plan plan, String content, String title, String feedTitle, String feedUrl) {
        return apply(plan, content, title, feedTitle, feedUrl, null, null);
    }

    /**
     * v7.0: full entry point. {@code author} is the feed author shown by the reader header and
     * {@code coverUrl} the item cover image (enclosure / media / first feed image); the cleaner
     * uses them to keep exactly one author line and one cover, without duplicating either.
     */
    public static String apply(Plan plan, String content, String title, String feedTitle, String feedUrl,
                               String author, String coverUrl) {
        if (content == null || content.trim().length() == 0) return "";
        if (plan == null) plan = defaultPlan();
        // v7.2al: repair malformed cover URLs cached from buggy feeds (e.g. jiemian),
        // drop site promo artwork that some feeds ship as the item image (tmtpost /tkrss/)
        // and show only the display name when an RSS author embeds a mailbox.
        coverUrl = RssSites.cleanCover(RssFetcher.repairUrl(coverUrl), feedUrl);
        author = RssSites.cleanAuthor(author, feedUrl);
        Element body;
        try {
            Document frag = Jsoup.parseBodyFragment(content, feedUrl == null ? "" : feedUrl);
            body = frag.body();
        } catch (Throwable t) {
            return content;
        }
        if (body == null) return content;
        try {
            cleanup(body, plan, title, feedUrl, author, coverUrl);
        } catch (Throwable ignored) {
        }
        String out = body.html();
        // v5.0 safety net: cleanup must never empty an article. When every block was judged
        // noise but the original had visible text (e.g. an excerpt that is all platform
        // boilerplate), keep the original text so the reader never sees a blank page.
        if (out.trim().length() == 0 && content.replaceAll("<[^>]+>", "").trim().length() > 0) {
            try {
                Document frag2 = Jsoup.parseBodyFragment(content, feedUrl == null ? "" : feedUrl);
                Element body2 = frag2.body();
                if (body2 != null) {
                    // drop only the trailing "查看全文 / 阅读原文" link, keep the excerpt text
                    for (Element a : new ArrayList<Element>(body2.getElementsByTag("a"))) {
                        String at = a.text().replace('\u00a0', ' ').trim();
                        if (isReadMoreLine(a, "a", at)) a.remove();
                    }
                    // v5.0: the fallback excerpt may still open with platform boilerplate
                    // (e.g. a Matrix feed item whose whole excerpt is the platform intro).
                    // Remove the boilerplate sentences only; never the whole text.
                    stripPromoLeadText(body2);
                    sanitizeHtml(body2);
                    out = body2.html();
                }
            } catch (Throwable ignored) {
                return content;
            }
        }
        return out;
    }


    /**
     * v5.0: removes leading platform-boilerplate sentences from a fallback excerpt (used only
     * by apply()'s safety net when cleanup emptied the article). Boilerplate sentences are
     * dropped until the first sentence that no longer matches; the remainder is kept as-is so
     * the reader never sees an empty page and no platform promo survives.
     */
    private static void stripPromoLeadText(Element body) {
        if (body == null) return;
        String t = body.text().replace('\u00a0', ' ').trim();
        if (t.length() == 0) return;
        if (!PROMO_LEAD_RE.matcher(t).find() && !PROMO_LEAD_ANY_RE.matcher(t).find()) return;
        List<String> sents = new ArrayList<String>();
        int start = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '!' || c == '?') {
                sents.add(t.substring(start, i + 1).trim());
                start = i + 1;
            }
        }
        if (start < t.length()) sents.add(t.substring(start).trim());
        int cut = 0;
        for (String sen : sents) {
            if (sen.length() == 0) { cut++; continue; }
            boolean promo = PROMO_LEAD_RE.matcher(sen).find() || PROMO_LEAD_ANY_RE.matcher(sen).find();
            if (!promo) break;
            cut++;
        }
        // the last boilerplate sentence may end with the actual excerpt after a separator
        if (cut > 0 && cut <= sents.size()) {
            int idx = cut - 1;
            String last = sents.get(idx);
            String[] marks = {"文章代表作者个人观点", "仅对标题和排版略作修改", "展示来自用户的最真实的体验和观点"};
            for (String mk : marks) {
                int k = last.indexOf(mk);
                if (k >= 0) {
                    String tail = last.substring(k + mk.length()).replaceAll("^[\\.。…\\s]+", "").trim();
                    if (tail.length() >= 6) {
                        sents.set(idx, tail);
                        cut = idx;
                    }
                    break;
                }
            }
        }
        if (cut <= 0) return;
        StringBuilder sb = new StringBuilder();
        for (int i = cut; i < sents.size(); i++) sb.append(sents.get(i));
        String rest = sb.toString().replaceAll("^[\\.。…\\s]+", "").trim();
        if (rest.length() == 0) return;
        body.html("");
        Element p = new Element(org.jsoup.parser.Tag.valueOf("p"), body.baseUri());
        p.text(rest);
        body.appendChild(p);
    }

    // ------------------------------------------------------------------ plan CSS

    private static String px(float v) {
        float r = Math.round(v * 10f) / 10f;
        if (r == Math.round(r)) return String.valueOf((int) r);
        return String.valueOf(r);
    }

    /** v7.2bh: rounds a base spacing value (px at fontScale 1) for the current reader font size. */
    private static int sc(int v, float scale) {
        return Math.round(v * scale);
    }

    /**
     * Typography baseline shared by every article: a clear hierarchy of weight and size so
     * the page reads comfortably without looking noisy.
     */
    private static void appendBaseTypography(StringBuilder sb, boolean night, float fontScale, boolean latin) {
        String headCol = night ? "#ededed" : "#343434";
        String strongCol = night ? "#e6e6e6" : "#222222";
        String accent = night ? "#7fa3f0" : "#4067cc";
        // v7.2bf: Latin-dominant articles use a Latin-first stack so Roboto (present on Android)
        // renders the prose instead of CJK font Latin glyphs; CJK articles keep the system CJK stack.
        String bodyFont = latin
                ? "Roboto,\"Helvetica Neue\",\"Noto Sans\",Arial,sans-serif"
                : "-apple-system,\"HarmonyOS Sans SC\",\"Noto Sans SC\",\"PingFang SC\",\"Helvetica Neue\",Roboto,sans-serif";
        sb.append("body{font-family:").append(bodyFont).append(";}")
                .append("body{font-weight:400;-webkit-font-smoothing:antialiased;}")
                .append(".rss-wrapper .content{font-weight:400;letter-spacing:0.1px;}")
                .append(".rss-wrapper .content h1{font-weight:700 !important;letter-spacing:0.2px;color:").append(headCol).append(" !important;}")
                .append(".rss-wrapper .content h2{font-weight:700 !important;letter-spacing:0.2px;color:").append(headCol).append(" !important;}")
                .append(".rss-wrapper .content h3{font-weight:700 !important;letter-spacing:0.1px;color:").append(headCol).append(" !important;}")
                .append(".rss-wrapper .content h4{font-weight:700 !important;color:").append(headCol).append(" !important;}")
                .append(".rss-wrapper .content h5,.rss-wrapper .content h6{font-weight:700 !important;color:").append(headCol).append(" !important;}")
                .append(".rss-wrapper .content p{font-weight:400;}")
                .append(".rss-wrapper .content strong,.rss-wrapper .content b{font-weight:600 !important;color:").append(strongCol).append(" !important;}")
                .append(".rss-wrapper .content blockquote{font-weight:400;}")
                .append(".rss-wrapper .content figcaption{font-weight:400;}")
                .append(".rss-wrapper .content .rss-author{letter-spacing:0.2px;}")
                .append(".rss-wrapper .content a{font-weight:400;}")
                .append(".rss-wrapper .content .rss-author a{color:").append(accent).append(" !important;text-decoration:none;}");
    }

    /**
     * Stylesheet implementing the plan's typography. Emitted inside a {@code <style id="rss-plan">}
     * tag after app.css so it always wins over the base rules.
     *
     * @param fontScale reader font class scale (0.875 / 1 / 1.125 / 1.25)
     */
    public static String css(Plan plan, boolean night, float fontScale) {
        return css(plan, night, fontScale, null, 0, false);
    }

    /** v6.0: stylesheet with reading preferences (font family / weight). */
    public static String css(Plan plan, boolean night, float fontScale, String fontFamily, int fontWeight) {
        return css(plan, night, fontScale, fontFamily, fontWeight, false);
    }

    /**
     * v6.0: full stylesheet with reading preferences.
     *
     * @param fontFamily CSS font-family stack for the body (null/empty = built-in system stack)
     * @param fontWeight CSS font-weight for body text (0 = default 400)
     * @param latin      true when the article is written mainly in a Latin script (wider paragraph gaps)
     */
    public static String css(Plan plan, boolean night, float fontScale, String fontFamily, int fontWeight, boolean latin) {
        if (fontScale <= 0) fontScale = 1f;
        // v5.3: one canonical reading style for every feed. Legacy per-feed plan fields
        // (fontSize / density / headingStyle / quoteStyle / tableStyle / imageStyle /
        // dividerStyle / contentType) stay in the stored JSON for compatibility but no
        // longer change the rendered typography, so every subscription reads the same.
        final float basePx = 16f;
        final float baseLh = 26f;
        // v7.2bh: spacing, captions, code and table type scale with the reader font size so the
        // rhythm stays proportional at every step (13 / 14 / 16 / 18 / 20px body copy).
        final int margin = Math.round(14 * fontScale);
        final int listGap = Math.round(7 * fontScale);
        float p = basePx * fontScale;
        float lh = baseLh * fontScale;
        String textCol = night ? "#b8b8b8" : "#525252";
        String headCol = night ? "#ededed" : "#343434";
        String strongCol = night ? "#e6e6e6" : "#222222";
        String quoteCol = night ? "#a0a0a0" : "#6b6b6b";
        String accent = night ? "#7fa3f0" : "#4067cc";
        // v5.6.11: auxiliary text (byline, captions) raised to meet WCAG AA contrast in both modes
        String faint = night ? "#9a9a9a" : "#6f6f6f";
        String borderCol = night ? "#3a3a3a" : "#e8e8e8";
        // v7.2bh: inline links were #4c75da (4.32:1 on white, below WCAG AA 4.5:1) and relied on
        // colour alone; a darker ink plus a thin underline restores contrast and makes links
        // recognisable while scanning long articles.
        String linkCol = night ? "#7fa3f0" : "#3f66cc";
        String linkRule = night ? "rgba(127,163,240,.55)" : "rgba(63,102,204,.45)";

        StringBuilder sb = new StringBuilder(2048);
        appendBaseTypography(sb, night, fontScale, latin);
        sb.append(".rss-wrapper .content a{color:").append(linkCol)
                .append(" !important;text-decoration:underline !important;text-decoration-thickness:1px !important;text-underline-offset:3px !important;text-decoration-color:")
                .append(linkRule).append(" !important;}")
                .append(".rss-wrapper .content a img{text-decoration:none !important;}");
        // ---- v6.0 reading preferences: article font family / weight / top whitespace / latin rhythm ----
        String ff = fontFamily == null ? "" : fontFamily.trim();
        if (ff.length() > 0) {
            sb.append("body,.rss-wrapper .content,.rss-wrapper .content p,.rss-wrapper .content div,")
                    .append(".rss-wrapper .content li,.rss-wrapper .content blockquote{font-family:").append(ff).append(" !important;}");
            // v5.6.6: Source Han CJK glyphs advance exactly 1em and feel cramped in Chinese text;
            // add a touch of tracking to body copy and headings so the page breathes.
            sb.append(".rss-wrapper .content,.rss-wrapper .content p,.rss-wrapper .content div,")
                    .append(".rss-wrapper .content li,.rss-wrapper .content blockquote,")
                    .append(".rss-wrapper .content figcaption{letter-spacing:0.04em;}");
            sb.append(".rss-wrapper .content h1,.rss-wrapper .content h2,")
                    .append(".rss-wrapper .content h3{letter-spacing:0.02em;}");
        }
        int fw = fontWeight > 0 ? fontWeight : 400;
        if (fw != 400) {
            sb.append(".rss-wrapper .content p,.rss-wrapper .content li,.rss-wrapper .content blockquote,")
                    .append(".rss-wrapper .content div,.rss-wrapper .content p.subtitle,.rss-wrapper .content p.standfirst,")
                    .append(".rss-wrapper .content p.lede,.rss-wrapper .content p.dek,.rss-wrapper .content p.summary")
                    .append("{font-weight:").append(fw).append(" !important;}");
        }
        // breathing room between the top bar and the article title
        sb.append(".rss-wrapper{padding-top:28px !important;}");
        sb.append(".rss-wrapper .content h1{margin-top:4px !important;}");
        // base rhythm (canonical: 16px / 26px, paragraph gap 14px)
        sb.append(".rss-wrapper .content{font-size:").append(px(p)).append("px;line-height:").append(px(lh)).append("px;}");
        int pMargin = latin ? Math.max(16, margin + 6) : margin;
        int pLh = latin ? 3 : 0;
        sb.append(".rss-wrapper .content p{font-size:").append(px(p)).append("px !important;line-height:")
                .append(px(lh + pLh)).append("px !important;margin:").append(pMargin).append("px 0 !important;color:")
                .append(textCol).append(" !important;}");
        if (latin) {
            // v6.0: English paragraphs get a slightly wider leading and clearer word spacing
            sb.append(".rss-wrapper .content p{letter-spacing:0.1px;word-spacing:0.6px;margin:")
                    .append(pMargin).append("px 0 !important;}");
            sb.append(".rss-wrapper .content li{line-height:").append(px(lh + pLh)).append("px !important;margin:")
                    .append(Math.max(4, pMargin / 2)).append("px 0 !important;}");
        }
        sb.append(".rss-wrapper .content div{font-size:").append(px(p)).append("px;line-height:").append(px(lh)).append("px;}");
        sb.append(".rss-wrapper .content p:first-child,.rss-wrapper .content div:first-child{margin-top:0 !important;}");
        sb.append(".rss-wrapper .content ul,.rss-wrapper .content ol{font-size:").append(px(p)).append("px !important;line-height:")
                .append(px(lh)).append("px !important;margin:").append(Math.max(4, margin - 2)).append("px 0 !important;}");
        sb.append(".rss-wrapper .content li{font-size:").append(px(p)).append("px !important;line-height:")
                .append(px(lh)).append("px !important;margin:").append(listGap).append("px 0 !important;color:")
                .append(textCol).append(" !important;}");
        if (!latin) {
            // v5.6.11: CJK paragraphs align to both edges — with uniform-width glyphs ragged
            // right edges look untidy; Latin articles keep natural left alignment.
            sb.append(".rss-wrapper .content p,.rss-wrapper .content li,.rss-wrapper .content blockquote p")
                    .append("{text-align:justify !important;text-justify:inter-ideograph !important;}")
                    .append(".rss-wrapper .content p.rss-url{text-align:left !important;}");
        }
        sb.append(".rss-wrapper .content strong,.rss-wrapper .content b{color:").append(strongCol).append(" !important;}");
        // title block: centered title, centered author line, then body
        // v7.2bh: 24px title against 20px h2 — a 1px difference left the headline visually
        // level with section headings.
        sb.append(".rss-wrapper .content h1{font-size:").append(px(24f * fontScale))
                .append("px !important;line-height:").append(px(33f * fontScale))
                .append("px !important;margin:").append(sc(6, fontScale)).append("px 0 ").append(sc(14, fontScale))
                .append("px !important;text-align:center !important;color:")
                .append(headCol).append(" !important;}");
        sb.append(".rss-wrapper .content .rss-author,.rss-wrapper .content .rss-byline{font-size:").append(px(13f * fontScale))
                .append("px !important;line-height:").append(px(19f * fontScale))
                .append("px !important;margin:0 0 24px !important;text-align:center !important;color:")
                .append(faint).append(" !important;}");
        // v6.0: subtitle / standfirst / lede paragraphs are clearly distinct from body copy:
        // a slightly larger size, the title's text color, a medium weight and a thin rule under
        // the header block, so the deck reads as part of the heading rather than as body text.
        String subCol = night ? "#c4c4c4" : "#5c5c5c";
        String subRule = night ? "#3a3a3a" : "#e4e4e4";
        String subSel = ".rss-wrapper .content p.subtitle,.rss-wrapper .content p.standfirst,.rss-wrapper .content p.lede,"
                + ".rss-wrapper .content p.dek,.rss-wrapper .content p.summary,.rss-wrapper .content .rss-subtitle";
        sb.append(subSel).append("{font-size:").append(px(Math.max(p + 1f, p * 1.08f)))
                .append("px !important;line-height:").append(px(lh * 1.3f))
                .append("px !important;color:").append(subCol)
                .append(" !important;margin:").append(Math.max(10, margin)).append("px 0 !important;}")
                .append(subSel).append("{font-weight:500 !important;letter-spacing:0.2px;text-align:center !important;}")
                .append(".rss-wrapper .content h1 + p.subtitle,.rss-wrapper .content h1 + p.standfirst,"
                        + ".rss-wrapper .content h1 + p.lede,.rss-wrapper .content h1 + p.dek,.rss-wrapper .content h1 + p.summary,"
                        + ".rss-wrapper .content h1 + .rss-subtitle,"
                        + ".rss-wrapper .content .rss-author + p.subtitle,.rss-wrapper .content .rss-author + p.standfirst,"
                        + ".rss-wrapper .content .rss-author + p.lede,.rss-wrapper .content .rss-author + p.dek,"
                        + ".rss-wrapper .content .rss-author + p.summary,.rss-wrapper .content .rss-author + .rss-subtitle,"
                        + ".rss-wrapper .content .rss-byline + .rss-subtitle{")
                .append("margin-top:-2px !important;padding-bottom:16px !important;border-bottom:1px solid ")
                .append(subRule).append(" !important;margin-bottom:").append(Math.max(18, margin + 6)).append("px !important;}");
        // headings: one canonical step down per level (no per-feed accent / serif variants)
        // v5.3.1: section headings must stand clearly apart from body copy — larger type, heavier
        // weight, tighter tracking and an accent bar on the left of every heading level.
        String headAccent = night ? "#7fa3f0" : "#4067cc";
        sb.append(".rss-wrapper .content h2{font-size:").append(px(20f * fontScale)).append("px !important;line-height:")
                .append(px(28f * fontScale)).append("px !important;margin:").append(sc(30, fontScale)).append("px 0 ")
                .append(sc(12, fontScale)).append("px !important;"
                        + "padding-left:11px !important;border-left:3px solid ").append(headAccent)
                .append(" !important;letter-spacing:0.2px !important;}");
        sb.append(".rss-wrapper .content h3{font-size:").append(px(18f * fontScale)).append("px !important;line-height:")
                .append(px(26f * fontScale)).append("px !important;margin:").append(sc(24, fontScale)).append("px 0 ")
                .append(sc(10, fontScale)).append("px !important;"
                        + "padding-left:10px !important;border-left:2.5px solid ").append(headAccent)
                .append(" !important;letter-spacing:0.1px !important;}");
        // v5.6.11: lower heading levels stay at or above body size (16px) so the hierarchy never inverts
        sb.append(".rss-wrapper .content h4{font-size:").append(px(17f * fontScale)).append("px !important;line-height:")
                .append(px(25f * fontScale)).append("px !important;margin:").append(sc(20, fontScale)).append("px 0 ")
                .append(sc(8, fontScale)).append("px !important;"
                        + "padding-left:9px !important;border-left:2px solid ").append(headAccent)
                .append(" !important;}");
        sb.append(".rss-wrapper .content h5,.rss-wrapper .content h6{font-size:").append(px(16.5f * fontScale)).append("px !important;line-height:")
                .append(px(24f * fontScale)).append("px !important;margin:").append(sc(18, fontScale)).append("px 0 ")
                .append(sc(8, fontScale)).append("px !important;"
                        + "padding-left:9px !important;border-left:2px solid ").append(headAccent)
                .append(" !important;}");
        // v5.3.1: a bold-only paragraph acts as a section lead-in, never as body copy
        sb.append(".rss-wrapper .content p.rss-subhead{font-size:").append(px(17f * fontScale))
                .append("px !important;line-height:").append(px(26f * fontScale))
                .append("px !important;margin:").append(sc(22, fontScale)).append("px 0 ").append(sc(10, fontScale))
                .append("px !important;color:").append(headCol)
                .append(" !important;font-weight:600 !important;letter-spacing:0.1px !important;}");
        // blockquote: one canonical quiet quote (left hairline, no background)
        sb.append(".rss-wrapper .content blockquote,.rss-wrapper .content blockquote p{font-size:")
                .append(px(Math.max(13f, p - 1f))).append("px !important;line-height:")
                .append(px(Math.max(21f, lh - 2f))).append("px !important;color:").append(quoteCol).append(" !important;}");
        sb.append(".rss-wrapper .content blockquote{background:transparent !important;border:0 !important;border-left:2px solid ")
                .append(night ? "#4a4a4a" : "#dcdcdc").append(" !important;padding:2px 0 2px 14px !important;margin:")
                .append(margin + 4).append("px 0 !important;}");
        // images
        // v6.0: every article image uses the same rounded corners regardless of the plan's legacy
        // imageStyle (full / border are no longer rendered as square or outlined cards).
        sb.append(".rss-wrapper .content img{border:0 !important;border-radius:10px !important;margin:")
                .append(margin + 2).append("px auto !important;padding:0 !important;background:transparent !important;}");
        sb.append(".rss-wrapper .content figure{margin:").append(margin + 2).append("px 0 !important;text-align:center !important;}");
        // v5.3: inside a figure the picture carries no extra vertical margin (the figure owns the gap)
        sb.append(".rss-wrapper .content figure img{margin:0 auto !important;}");
        // v7.0: cover image — full column width, rounded, a little more air above/below
        sb.append(".rss-wrapper .content figure.rss-cover{margin:16px 0 20px !important;}")
                .append(".rss-wrapper .content figure.rss-cover img{width:100% !important;max-width:100% !important;height:auto !important;display:block !important;border-radius:12px !important;margin:0 auto !important;}")
                .append(".rss-wrapper .content figure.rss-cover figcaption{margin-top:8px !important;}")
                .append(".rss-wrapper .content .rss-subtitle{display:block !important;}");
        // v5.3: generic containers never add their own top gap, so every feed has the same rhythm
        sb.append(".rss-wrapper .content section,.rss-wrapper .content article,.rss-wrapper .content main,"
                + ".rss-wrapper .content header,.rss-wrapper .content footer{margin:0 !important;padding:0 !important;}");
        // v6.0: captions are small, centered under the image (figcaption + common caption classes)
        // v5.4: .rss-cap is added by markImageCaptions() to every caption the cleaner recognises
        // (figcaption, caption-classed blocks, short caption-like lines right under an image).
        String capSel = ".rss-wrapper .content figcaption,.rss-wrapper .content .rss-cap,"
                + ".rss-wrapper .content p.caption,.rss-wrapper .content p.image-caption,"
                + ".rss-wrapper .content p.photo-caption,.rss-wrapper .content p.figcaption,"
                + ".rss-wrapper .content .wp-caption-text,.rss-wrapper .content .caption,"
                + ".rss-wrapper .content .gallery-image-credit,.rss-wrapper .content .image-credit";
        // v5.4.1: every caption is a full-width centered block: the caption text is always
        // centered under the picture (never left-aligned by the p{text-align:left} base rule),
        // the block itself spans the column and its inner paragraph drops its body margins.
        // v7.2bh: captions scale with the body size (13px at default, never below 12px) so they
        // no longer look tiny next to 18–20px text.
        int capPx = Math.max(12, Math.round(13f * fontScale));
        int capLh = Math.round(capPx * 1.45f);
        sb.append(capSel).append("{display:block !important;width:auto !important;font-size:").append(capPx)
                .append("px !important;line-height:").append(capLh).append("px !important;color:")
                .append(faint).append(" !important;margin:6px 0 0 !important;padding:0 !important;text-align:center !important;text-indent:0 !important;}")
                .append(capSel.replace(",", " *,")).append(" *{font-size:").append(capPx)
                .append("px !important;line-height:").append(capLh)
                .append("px !important;text-align:center !important;margin:0 !important;padding:0 !important;}")
                .append(".rss-wrapper .content p.caption:empty,.rss-wrapper .content figcaption:empty,.rss-wrapper .content .rss-cap:empty{display:none !important;}")
                // an image directly followed by its caption keeps the caption tight under it
                .append(".rss-wrapper .content img + .rss-cap,.rss-wrapper .content figure + .rss-cap{margin-top:4px !important;}")
                .append(".rss-wrapper .content .rss-cap-before{margin-bottom:0 !important;}")
                .append(".rss-wrapper .content .rss-cap-before img{margin-bottom:4px !important;}");
        // tables: one canonical minimal style (horizontal hairlines only, no vertical grid)
        // v7.2bh: app.css pins th/td to 14px !important; override with a size that follows the
        // reader font class and a comfortable 1.55 line-height for multi-line cells.
        int tblPx = Math.max(13, Math.round(14.5f * fontScale));
        String tblLine = night ? "#333333" : "#ececec";
        String tblHead = night ? "#4a4a4a" : "#d0d0d0";
        sb.append(".rss-wrapper .content th,.rss-wrapper .content td{border:0 !important;border-bottom:1px solid ")
                .append(tblLine).append(" !important;padding:9px 10px !important;background:transparent !important;font-size:")
                .append(tblPx).append("px !important;line-height:1.55 !important;}")
                .append(".rss-wrapper .content th{border-bottom:1px solid ").append(tblHead)
                .append(" !important;background:transparent !important;color:").append(headCol)
                .append(" !important;font-weight:600 !important;}");
        // v5.0: scrollable table / code wrappers (narrow screens scroll horizontally instead of squashing)
        sb.append(".rss-wrapper .content .rss-table-wrap{overflow-x:auto !important;-webkit-overflow-scrolling:touch;margin:")
                .append(margin + 2).append("px 0 !important;}");
        // v5.6.11: app.css turned thead/tbody/tr into fixed-width display:table blocks, which made
        // every row its own table and let a nowrap cell paint over the next column. Restore the
        // real row groups inside the scroll wrapper so columns align and cells stay separate.
        sb.append(".rss-wrapper .content .rss-table-wrap table{display:table !important;width:auto !important;min-width:100% !important;margin:0 !important;table-layout:auto !important;}")
                .append(".rss-wrapper .content .rss-table-wrap thead{display:table-header-group !important;width:auto !important;table-layout:auto !important;}")
                .append(".rss-wrapper .content .rss-table-wrap tbody{display:table-row-group !important;width:auto !important;table-layout:auto !important;}")
                .append(".rss-wrapper .content .rss-table-wrap tr{display:table-row !important;width:auto !important;table-layout:auto !important;}")
                .append(".rss-wrapper .content .rss-table-wrap th,.rss-wrapper .content .rss-table-wrap td{white-space:nowrap !important;word-break:normal !important;overflow-wrap:normal !important;}");
        sb.append(".rss-wrapper .content .rss-code-wrap{overflow-x:auto !important;-webkit-overflow-scrolling:touch;margin:")
                .append(margin + 2).append("px 0 !important;background:").append(night ? "#242424" : "#f5f5f5").append(" !important;border-radius:6px !important;}")
                .append(".rss-wrapper .content .rss-code-wrap pre{margin:0 !important;white-space:pre !important;word-wrap:normal !important;overflow-wrap:normal !important;background:transparent !important;}")
                .append(".rss-wrapper .content pre code{white-space:pre !important;word-wrap:normal !important;overflow-wrap:normal !important;}");
        // v7.2bh: app.css pins code to 13.5px/22px !important; follow the reader font class instead
        int codePx = Math.max(12, Math.round(14f * fontScale));
        int codeLh = Math.round(codePx * 1.6f);
        sb.append(".rss-wrapper .content code,.rss-wrapper .content kbd,.rss-wrapper .content samp{font-size:")
                .append(codePx).append("px !important;line-height:").append(codeLh).append("px !important;}")
                .append(".rss-wrapper .content pre{font-size:").append(codePx).append("px !important;line-height:")
                .append(codeLh).append("px !important;}");
        // v5.0: media fallback block
        sb.append(".rss-wrapper .content .rss-media{margin:").append(margin + 2).append("px 0 !important;padding:10px 12px !important;border:1px solid ")
                .append(borderCol).append(" !important;border-radius:8px !important;background:").append(night ? "#222222" : "#f7f7f7").append(" !important;text-align:center !important;}")
                .append(".rss-wrapper .content .rss-media a{font-size:").append(px(Math.max(13f, p - 1f))).append("px !important;color:").append(accent).append(" !important;text-decoration:none !important;}");
        // v7.2aw: in-article video card (poster + play badge); tapping opens RssVideoActivity
        sb.append(".rss-wrapper .content .rss-video{position:relative !important;display:block !important;width:100% !important;height:0 !important;padding:56.25% 0 0 0 !important;margin:")
                .append(margin + 4).append("px 0 !important;border-radius:12px !important;overflow:hidden !important;background:#18181a !important;cursor:pointer !important;break-inside:avoid !important;-webkit-column-break-inside:avoid !important;}")
                .append(".rss-wrapper .content .rss-video img{position:absolute !important;left:0 !important;top:0 !important;width:100% !important;height:100% !important;max-width:none !important;max-height:none !important;min-height:0 !important;margin:0 !important;padding:0 !important;object-fit:cover !important;display:block !important;border-radius:inherit !important;opacity:1 !important;}")
                .append(".rss-wrapper .content .rss-video .rss-video-play{position:absolute !important;left:50% !important;top:50% !important;width:56px !important;height:56px !important;margin:-28px 0 0 -28px !important;border-radius:50% !important;background:rgba(0,0,0,.44) !important;box-shadow:inset 0 0 0 1px rgba(255,255,255,.35) !important;display:block !important;}")
                .append(".rss-wrapper .content .rss-video .rss-video-play::after{content:'' !important;position:absolute !important;left:50% !important;top:50% !important;width:0 !important;height:0 !important;margin:-9px 0 0 -5px !important;border-style:solid !important;border-width:9px 0 9px 15px !important;border-color:transparent transparent transparent #ffffff !important;}")
                .append(".rss-wrapper .content .rss-video .rss-video-label{position:absolute !important;left:12px !important;bottom:10px !important;display:inline-block !important;color:#ffffff !important;font-size:12px !important;line-height:1.2 !important;letter-spacing:.02em !important;padding:4px 9px !important;border-radius:10px !important;background:rgba(0,0,0,.55) !important;text-align:left !important;}");
        // v7.2ax: in-place playback inside the article page (video / iframe expand in the card)
        sb.append(".rss-wrapper .content .rss-video.rss-video-active{cursor:default !important;background:#000000 !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-wrap{position:absolute !important;left:0 !important;top:0 !important;right:0 !important;bottom:0 !important;display:block !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-video{position:absolute !important;left:0 !important;top:0 !important;width:100% !important;height:100% !important;max-width:none !important;max-height:none !important;min-height:0 !important;margin:0 !important;padding:0 !important;background:#000000 !important;display:block !important;border-radius:inherit !important;object-fit:contain !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-frame{position:absolute !important;left:0 !important;top:0 !important;width:100% !important;height:100% !important;border:0 !important;display:block !important;border-radius:inherit !important;background:#000000 !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-btn{position:absolute !important;top:8px !important;z-index:3 !important;display:inline-block !important;color:#ffffff !important;font-size:12px !important;line-height:1 !important;padding:6px 10px !important;border-radius:12px !important;background:rgba(0,0,0,.55) !important;box-shadow:inset 0 0 0 1px rgba(255,255,255,.25) !important;cursor:pointer !important;-webkit-tap-highlight-color:transparent !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-close{right:8px !important;font-size:13px !important;padding:6px 9px !important;}")
                .append(".rss-wrapper .content .rss-video .rss-inline-full{right:44px !important;}");
        // v6.0: Latin-script rhythm wins over the base paragraph margins
        if (latin) {
            sb.append(".rss-wrapper .content p{margin:").append(pMargin).append("px 0 !important;}")
                    .append(".rss-wrapper .content p.subtitle,.rss-wrapper .content p.standfirst,.rss-wrapper .content p.lede,")
                    .append(".rss-wrapper .content p.dek,.rss-wrapper .content p.summary,.rss-wrapper .content .rss-subtitle{margin-top:")
                    .append(Math.max(10, margin + 4)).append("px !important;margin-bottom:")
                    .append(Math.max(18, pMargin + 4)).append("px !important;}");
        }
        // v5.4: AI translation blocks (injected right below each translated source block).
        // They read as a distinct but quiet layer: slightly smaller type, a 2px accent
        // hairline on the left and a faint tinted background, tuned for both day and night.
        String trText = night ? "#c2c2c2" : "#4a4a4a";
        String trBar = night ? "#4b6cb0" : "#4067cc";
        String trBg = night ? "#22262e" : "#f3f6fc";
        // v5.6.7: the "AI 译文" caption was dropped; the tinted block and accent hairline are
        // enough to set the translation apart from the source text.
        sb.append(".rss-wrapper .content .rss-tr{font-size:").append(px(Math.max(13f, p - 1f)))
                .append("px !important;line-height:").append(px(Math.max(22f, lh - 2f)))
                .append("px !important;color:").append(trText)
                .append(" !important;margin:-4px 0 ").append(Math.max(14, margin)).append("px 0 !important;")
                .append("padding:8px 12px 8px 13px !important;border-left:2px solid ").append(trBar)
                .append(" !important;background:").append(trBg).append(" !important;border-radius:0 6px 6px 0 !important;")
                .append("text-align:left !important;text-indent:0 !important;}")
                .append(".rss-wrapper .content .rss-tr.rss-tr-pending{color:").append(faint).append(" !important;}")
                .append(".rss-wrapper .content .rss-tr.rss-tr-error{color:").append(night ? "#b98f89" : "#9c6259").append(" !important;cursor:pointer !important;-webkit-tap-highlight-color:transparent !important;}")
                .append(".rss-wrapper .content .rss-tr.rss-tr-error:active{opacity:.6 !important;}")
                .append(".rss-wrapper .content .rss-tr p{margin:0 !important;padding:0 !important;font-size:")
                .append(px(Math.max(13f, p - 1f))).append("px !important;line-height:")
                .append(px(Math.max(22f, lh - 2f))).append("px !important;color:").append(trText).append(" !important;}");
        // v7.1q: the pending placeholder breathes gently (the block itself animates in / out
        // in JS) so a translation that is still being generated reads as a quiet active state.
        sb.append(".rss-wrapper .content .rss-tr .rss-tr-txt{display:inline-block;animation:rssTrBreathe 1.8s ease-in-out infinite;}")
                .append("@keyframes rssTrBreathe{0%,100%{opacity:.45}50%{opacity:1}}");
        return sb.toString();
    }

    // ------------------------------------------------------------------ rule-based analysis

    /** True when a paragraph is a promo / nav / meta / symbol line that should not skew density stats. */
    private static boolean isNoiseForStats(Element el, String t) {
        if (SYMBOL_ONLY_RE.matcher(t).matches()) return true;
        if (t.length() <= 140 && PROMO_RE.matcher(t).find()) return true;
        if (t.length() <= 60 && META_RE.matcher(t).find()) return true;
        if (t.length() <= 160 && TAG_RE.matcher(t.length() > 24 ? t.substring(0, 24) : t).find()) return true;
        if (t.length() <= 40 && NAV_LINE_RE.matcher(t).find()) return true;
        if (t.length() <= 20 && el.select("a").size() == 1 && linkRatio(el) >= 0.6) return true;
        return false;
    }

    /**
     * Structural heuristics over the latest articles of a feed: picks typography styles that
     * suit the feed's markup and only enables the cleanups whose noise patterns were actually
     * observed. Used as the fallback plan and as the base when AI is not configured.
     */
    public static Plan analyzeRule(String feedTitle, String feedUrl, List<RssItem> samples) {
        Plan p = new Plan();
        p.source = "rule";
        // v5.3: typography is a single reader-wide style; the legacy per-feed style fields keep
        // their default values so every stored plan renders identically.
        p.fontSize = 1;
        p.density = 1;
        p.headingStyle = "standard";
        p.quoteStyle = "bar";
        p.imageStyle = "rounded";
        p.tableStyle = "line";
        p.dividerStyle = "line";
        int n = 0, headings = 0, quotes = 0, imgs = 0, tables = 0, tableRows = 0, hrs = 0, paras = 0, paraChars = 0;
        int cDup = 0, cRel = 0, cPromo = 0, cAuth = 0, cNav = 0, cTags = 0, cMeta = 0;
        int cHr = 0, cLinks = 0, cEdgeImg = 0, cPlaceholder = 0, cReadMore = 0;
        if (samples != null) {
            for (RssItem it : samples) {
                if (it == null || it.content == null || it.content.trim().length() == 0) continue;
                Element body;
                try {
                    body = Jsoup.parseBodyFragment(it.content, feedUrl == null ? "" : feedUrl).body();
                } catch (Throwable t) {
                    continue;
                }
                if (body == null) continue;
                n++;
                headings += body.select("h2,h3,h4,h5,h6").size();
                quotes += body.select("blockquote").size();
                imgs += body.select("img").size();
                Elements tbs = body.select("table");
                tables += tbs.size();
                for (Element tb : tbs) tableRows += tb.select("tr").size();
                hrs += body.select("hr").size();
                for (Element pe : body.select("p")) {
                    String tx = pe.text().replace('\u00a0', ' ').trim();
                    // only count real prose paragraphs (>= 18 chars, not noise blocks) for density
                    if (tx.length() >= 18 && !isNoiseForStats(pe, tx)) {
                        paras++;
                        paraChars += tx.length();
                    }
                }
                boolean fDup = false, fRel = false, fPromo = false, fAuth = false, fNav = false, fTag = false, fMeta = false;
                boolean fHr = false, fLinks = false, fEdgeImg = false, fPlaceholder = false, fReadMore = false;
                if (body.select("hr").size() > 0) fHr = true;
                for (Element ae : body.select("a")) {
                    if (isReadMoreLine(ae, "a", ae.text().replace('\u00a0', ' ').trim())) {
                        fLinks = true;
                        fReadMore = true;
                    }
                }
                String nt = norm(it.title);
                Elements top = body.children();
                int checked = 0;
                for (int i = 0; i < top.size() && checked < 5; i++) {
                    Element el = top.get(i);
                    String t = el.text().replace('\u00a0', ' ').trim();
                    if (t.length() == 0) continue;
                    checked++;
                    if (nt.length() >= 4 && (isDuplicateTitle(el, norm(t), nt) || isDuplicateTitleBlock(el, nt))) fDup = true;
                    if (checked <= 2 && isMetaLine(el, t)) fMeta = true;
                    if (t.length() <= 40 && RELATED_RE.matcher(t).find() && isHeadingLike(el)) fRel = true;
                }
                for (Element el : body.getAllElements()) {
                    if (el == body) continue;
                    String tag = el.tagName().toLowerCase(Locale.US);
                    if (!CANDIDATE_TAGS.contains(tag)) continue;
                    Set<String> toks = tokens(el);
                    String t = el.text().replace('\u00a0', ' ').trim();
                    if (!fNav && isNavLike(el, tag, t, toks)) fNav = true;
                    if (!fRel && isRelated(el, tag, t, toks)) fRel = true;
                    if (!fPromo && (isPromo(el, tag, t, toks) || isReadMoreLine(el, tag, t))) fPromo = true;
                    if (!fAuth && isAuthorCard(el, t, toks)) fAuth = true;
                    if (!fTag && isTags(el, t, toks)) fTag = true;
                    if (!fLinks && isLinkList(el, tag, t)) fLinks = true;
                    if (!fPlaceholder && isPlaceholder(el, t)) fPlaceholder = true;
                }
                Element fb = firstBlock(body);
                if (fb != null && isImageOnly(fb) && body.text().replace('\u00a0', ' ').trim().length() > 20) fEdgeImg = true;
                Element lb = lastBlock(body);
                if (lb != null && isImageOnly(lb) && body.text().replace('\u00a0', ' ').trim().length() > 20) fEdgeImg = true;
                if (fDup) cDup++;
                if (fRel) cRel++;
                if (fPromo) cPromo++;
                if (fAuth) cAuth++;
                if (fNav) cNav++;
                if (fTag) cTags++;
                if (fMeta) cMeta++;
                if (fHr) cHr++;
                if (fLinks) cLinks++;
                if (fEdgeImg) cEdgeImg++;
                if (fPlaceholder) cPlaceholder++;
                if (fReadMore) cReadMore++;
            }
        }
        // The conservative default cleanups always stay on (a feed plan must never clean less
        // than the baseline); observed noise patterns only add the stricter extras.
        int mask = M_DEFAULT;
        if (n > 0) {
            if (cMeta * 2 >= n) mask |= M_FIRST_PARAGRAPH;
            if (cHr * 2 >= n) mask |= M_HR;
            if (cLinks * 2 >= n) mask |= M_LINKS;
            // v5.0: first/last images are never deleted by position alone. The bit is only set
            // when a clear banner-like cover was observed; cleanup() still keeps captioned images.
            if (cEdgeImg * 2 >= n) mask |= M_FIRST_IMAGE | M_LAST_IMAGE;
        }
        // v5.3: no per-feed style switching. Structural stats only feed the cleanup mask and
        // the descriptive intro; typography stays the single canonical reading style.
        // v5.0: program-side content type detection over the feed samples
        String ct = detectContentTypeFeed(feedTitle, samples);
        p.contentType = ct;
        StringBuilder sb = new StringBuilder("规则方案：");
        if (n == 0) sb.append("暂无足够文章，使用统一排版");
        else {
            sb.append("统一排版 · 保留标题、作者与正文图文");
        }
        List<String> cleaned = new ArrayList<String>();
        if ((mask & M_PROMO) != 0) cleaned.add("推广");
        if ((mask & M_RELATED) != 0) cleaned.add("相关推荐");
        if ((mask & M_NAV) != 0) cleaned.add("导航");
        if ((mask & M_AUTHOR_CARD) != 0) cleaned.add("作者卡片");
        if ((mask & M_TAGS) != 0) cleaned.add("标签");
        if ((mask & M_FIRST_PARAGRAPH) != 0) cleaned.add("署名行");
        if ((mask & M_HR) != 0) cleaned.add("分隔线");
        if ((mask & M_LINKS) != 0) cleaned.add("链接列表");
        if ((mask & M_PLACEHOLDER) != 0) cleaned.add("占位内容");
        if ((mask & M_READMORE) != 0) cleaned.add("阅读全文链接");
        if (!cleaned.isEmpty()) sb.append(" · 清理").append(join(cleaned, "/"));
        p.intro = clip(sb.toString(), 80);
        p.analyzedAt = System.currentTimeMillis();
        return p;
    }

    // ------------------------------------------------------------------ v5.0 content type detection

    private static final Pattern CT_REVIEW_RE = Pattern.compile(
            "(评测|测评|上手|体验|开箱|对比|横评|review|hands[- ]on|tested|comparison|benchmark)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_TUTORIAL_RE = Pattern.compile(
            "(教程|指南|入门|如何|怎么|怎样|步骤|实操|手把手|配置|搭建|安装|tutorial|guide|how\\s+to|step[- ]by[- ]step|walkthrough)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_INTERVIEW_RE = Pattern.compile(
            "(专访|访谈|对话|问答|采访|聊了聊|聊一聊|interview|q&a|conversation)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_NEWS_RE = Pattern.compile(
            "(发布|宣布|据悉|消息|快讯|财报|融资|收购|上市|新品|今日|本周|breaking|announces|launches|reports|earnings)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_GALLERY_RE = Pattern.compile(
            "(图集|组图|图赏|摄影|相册|gallery|photos|in\\s+pictures|slideshow)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_VIDEO_RE = Pattern.compile(
            "(视频|观看|播放|video|watch|youtube|vlog)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CT_PODCAST_RE = Pattern.compile(
            "(播客|音频|电台|podcast|episode|listen)", Pattern.CASE_INSENSITIVE);

    /** v5.0: program-side content type for a single article. */
    public static String detectContentType(String title, String content, String feedUrl) {
        String t = title == null ? "" : title;
        String plain = RssParser.plainText(content == null ? "" : content);
        Element body = null;
        try {
            if (content != null && content.trim().length() > 0) {
                body = Jsoup.parseBodyFragment(content, feedUrl == null ? "" : feedUrl).body();
            }
        } catch (Throwable ignored) {
        }
        int scoreReview = 0, scoreTutorial = 0, scoreInterview = 0, scoreNews = 0;
        int scoreGallery = 0, scoreVideo = 0, scorePodcast = 0, scoreArticle = 0;
        if (CT_REVIEW_RE.matcher(t).find()) scoreReview += 4;
        if (CT_TUTORIAL_RE.matcher(t).find()) scoreTutorial += 4;
        if (CT_INTERVIEW_RE.matcher(t).find()) scoreInterview += 4;
        // v5.0: news keywords in the title are weak evidence (many titles contain "发布"/"今日");
        // they only matter for short items, otherwise article/review/tutorial signals win
        if (CT_NEWS_RE.matcher(t).find()) scoreNews += 1;
        if (CT_GALLERY_RE.matcher(t).find()) scoreGallery += 4;
        if (CT_VIDEO_RE.matcher(t).find()) scoreVideo += 2;
        if (CT_PODCAST_RE.matcher(t).find()) scorePodcast += 4;
        if (body != null) {
            int imgs = body.select("img").size();
            int tables = body.select("table").size();
            int pre = body.select("pre").size();
            int code = body.select("pre,code").size();
            int quotes = body.select("blockquote").size();
            int lists = body.select("ol,ul").size();
            int media = body.select("video,audio,iframe").size();
            int vcards = body.select(".rss-video").size();
            if (tables >= 1) scoreReview += 3;
            if (imgs >= 8 && plain.length() < 600) scoreGallery += 4;
            if (imgs >= 12) scoreGallery += 2;
            if (pre >= 1 || code >= 3) scoreTutorial += 3;
            if (lists >= 2) scoreTutorial += 1;
            if (quotes >= 2) scoreInterview += 2;
            if (media >= 1) {
                if (body.select("audio").size() >= 1) scorePodcast += 3;
                if (body.select("video").size() >= 1) scoreVideo += 3;
            }
            // v7.2aw: reader video cards (converted from <video> / enclosures / embeds)
            if (vcards >= 1) scoreVideo += 3;
            // Q/A pattern in text
            if (plain.length() > 0) {
                int q = 0;
                for (String line : plain.split("[。！？!?\\n]")) {
                    String l = line.trim();
                    if (l.startsWith("问") || l.startsWith("答") || l.startsWith("Q") || l.startsWith("A")
                            || l.startsWith("Q:") || l.startsWith("A:")) q++;
                }
                if (q >= 3) scoreInterview += 3;
            }
            // review: numbers / spec-like short lines
            if (plain.length() > 300) {
                int nums = 0;
                for (int i = 0; i < plain.length() && nums < 30; i++) {
                    if (Character.isDigit(plain.charAt(i))) nums++;
                }
                if (nums >= 12) scoreReview += 1;
            }
            if (plain.length() >= 800) scoreArticle += 2;
            else if (plain.length() >= 300) scoreArticle += 1;
            // v5.0: short bulletins (typically 派早报 / news flashes) count as news; longer
            // bodies are ordinary articles even when the title contains "发布"/"今日"
            if (plain.length() >= 60 && plain.length() < 300) scoreNews += 1;
            if (imgs >= 2 && plain.length() > 300) scoreArticle += 1;
        }
        int best = scoreArticle;
        String bestType = scoreArticle > 0 ? "article" : "unknown";
        if (scoreReview > best) { best = scoreReview; bestType = "review"; }
        if (scoreTutorial > best) { best = scoreTutorial; bestType = "tutorial"; }
        if (scoreInterview > best) { best = scoreInterview; bestType = "interview"; }
        if (scoreNews > best) { best = scoreNews; bestType = "news"; }
        if (scoreGallery > best) { best = scoreGallery; bestType = "gallery"; }
        if (scoreVideo > best) { best = scoreVideo; bestType = "video"; }
        if (scorePodcast > best) { best = scorePodcast; bestType = "podcast"; }
        // mixed: several strong signals at once (e.g. review + gallery)
        int strong = 0;
        if (scoreReview >= 4) strong++;
        if (scoreTutorial >= 4) strong++;
        if (scoreInterview >= 4) strong++;
        if (scoreGallery >= 4) strong++;
        if (scoreNews >= 3) strong++;
        if (strong >= 3) return "mixed";
        return bestType;
    }

    /** v5.0: feed-level content type: majority of sample types, ties resolved to "mixed". */
    public static String detectContentTypeFeed(String feedTitle, List<RssItem> samples) {
        if (samples == null || samples.isEmpty()) return "unknown";
        int[] counts = new int[CONTENT_TYPES.length];
        int n = 0;
        for (RssItem it : samples) {
            if (it == null || it.content == null || it.content.trim().length() == 0) continue;
            String ct = detectContentType(it.title, it.content, null);
            for (int i = 0; i < CONTENT_TYPES.length; i++) {
                if (CONTENT_TYPES[i].equals(ct)) {
                    counts[i]++;
                    break;
                }
            }
            n++;
        }
        if (n == 0) return "unknown";
        int best = 0, bestIdx = CONTENT_TYPES.length - 1;
        for (int i = 0; i < CONTENT_TYPES.length; i++) {
            if (counts[i] > best) {
                best = counts[i];
                bestIdx = i;
            }
        }
        // a majority (> 50%) is required for a feed-level type; a tie or plurality is "mixed"
        if (best * 2 <= n && best < n) return "mixed";
        return CONTENT_TYPES[bestIdx];
    }
}
