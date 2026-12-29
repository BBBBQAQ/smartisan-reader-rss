package com.smartisan.reader.rss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v7.2ak: curated Chinese RSS / Atom feeds shown in the add-subscription dialog.
 *
 * A first-time user opening "添加订阅" otherwise faces only an empty link field. This is a
 * small hand-picked reading list grouped by topic (科技数码 / 商业深度 / 极客工具 / 编程技术 /
 * 生活文化 / 设计美学); every entry carries a short description and its direct feed address so the
 * recommendation is self-explanatory. Pure JVM so the data can be unit-tested on the desktop.
 */
public final class RssRecommends {

    /** One recommended feed: title, one-line description and direct RSS / Atom URL. */
    public static final class Feed {
        public final String category;
        public final String title;
        public final String desc;
        public final String url;

        Feed(String category, String title, String desc, String url) {
            this.category = category;
            this.title = title;
            this.desc = desc;
            this.url = url;
        }
    }

    /** A topic group holding its recommended feeds in display order. */
    public static final class Category {
        public final String name;
        public final List<Feed> feeds;

        Category(String name, List<Feed> feeds) {
            this.name = name;
            this.feeds = Collections.unmodifiableList(feeds);
        }
    }

    private static final List<Category> CATEGORIES = build();

    private RssRecommends() {
    }

    /** All recommendation groups, in display order (immutable). */
    public static List<Category> categories() {
        return CATEGORIES;
    }

    /** Total number of recommended feeds across every group. */
    public static int totalFeeds() {
        int n = 0;
        for (int i = 0; i < CATEGORIES.size(); i++) n += CATEGORIES.get(i).feeds.size();
        return n;
    }

    /**
     * Short display form of a feed address for the list rows: scheme and trailing slash are
     * dropped ("https://sspai.com/feed" -> "sspai.com/feed"). Never null.
     */
    public static String prettyUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.startsWith("https://")) u = u.substring(8);
        else if (u.startsWith("http://")) u = u.substring(7);
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private static List<Category> build() {
        List<Category> out = new ArrayList<Category>();

        List<Feed> tech = new ArrayList<Feed>();
        tech.add(feed("科技数码", "少数派", "数字生活、效率工具与产品体验", "https://sspai.com/feed"));
        tech.add(feed("科技数码", "爱范儿", "科技、商业与未来生活方式", "https://www.ifanr.com/feed"));
        tech.add(feed("科技数码", "IT之家", "科技新闻与数码产品资讯", "https://www.ithome.com/rss/"));
        tech.add(feed("科技数码", "数字尾巴", "数码体验与品质生活分享", "https://www.dgtle.com/rss/dgtle.xml"));
        tech.add(feed("科技数码", "量子位", "人工智能与前沿科技报道", "https://www.qbitai.com/feed"));
        // v7.2ba: curated additions vetted for live feed, full text and clean layout.
        tech.add(feed("科技数码", "超能网", "硬件评测、DIY 与数码产品深度资讯", "https://www.expreview.com/feed"));
        tech.add(feed("科技数码", "雷锋网", "人工智能与前沿科技产业报道", "https://www.leiphone.com/feed"));
        out.add(new Category("科技数码", tech));

        List<Feed> biz = new ArrayList<Feed>();
        biz.add(feed("商业深度", "虎嗅", "商业、科技与趋势观察", "https://www.huxiu.com/rss/0.xml"));
        biz.add(feed("商业深度", "钛媒体", "科技产业与商业评论", "https://www.tmtpost.com/rss.xml"));
        // v7.2be: jiemian's article pages only serve a 71-char "open the app" stub, so the
        // feed could not be read in full. 36Kr carries complete article bodies in the feed.
        biz.add(feed("商业深度", "36氪", "创投、商业与产业深度报道", "https://www.36kr.com/feed"));
        out.add(new Category("商业深度", biz));

        List<Feed> geek = new ArrayList<Feed>();
        geek.add(feed("极客工具", "奇客 Solidot", "简洁的科技新闻与极客资讯", "https://www.solidot.org/index.rss"));
        geek.add(feed("极客工具", "小众软件", "实用、免费的小工具推荐", "https://www.appinn.com/feed/"));
        geek.add(feed("极客工具", "开源中国", "开源项目与软件技术资讯", "https://www.oschina.net/news/rss"));
        out.add(new Category("极客工具", geek));

        List<Feed> code = new ArrayList<Feed>();
        code.add(feed("编程技术", "阮一峰的网络日志", "科技爱好者周刊与技术随笔", "https://www.ruanyifeng.com/blog/atom.xml"));
        code.add(feed("编程技术", "InfoQ 中文", "软件开发、架构与工程实践", "https://www.infoq.cn/feed"));
        code.add(feed("编程技术", "掘金", "开发者技术分享社区", "https://juejin.cn/rss"));
        code.add(feed("编程技术", "博客园", "一线开发者的技术博客", "https://feed.cnblogs.com/blog/sitehome/rss"));
        code.add(feed("编程技术", "美团技术团队", "美团工程实践、架构与算法技术分享", "https://tech.meituan.com/feed/"));
        code.add(feed("编程技术", "JavaGuide", "Java 后端、系统设计与技术面试指南", "https://javaguide.cn/rss.xml"));
        code.add(feed("编程技术", "张鑫旭", "前端开发、CSS 与 Web 浏览器技术笔记", "https://www.zhangxinxu.com/wordpress/feed/"));
        out.add(new Category("编程技术", code));

        List<Feed> life = new ArrayList<Feed>();
        life.add(feed("生活文化", "机核 GCORES", "游戏、动漫与流行文化", "https://www.gcores.com/rss"));
        // v7.2az: post.smzdm.com/feed/ now answers every request with a 202 anti-bot JS probe,
        // so subscribing to it yields zero articles. Replaced with a stable software/goods feed.
        life.add(feed("生活文化", "异次元软件世界", "实用软件、数字好物与效率工具推荐", "https://feed.iplaysoft.com/"));
        life.add(feed("生活文化", "月光博客", "互联网观察与个人随笔", "https://www.williamlong.info/rss.xml"));
        life.add(feed("生活文化", "游戏陀螺", "游戏产业观察、产品与商业分析", "https://www.youxituoluo.com/feed"));
        life.add(feed("生活文化", "知识分子", "科学、人文与公共议题深度观察", "https://www.zhishifenzi.com/rss"));
        // v7.2bb: curated from 381 live Chinese feeds; only institutional, full-text, clean-layout
        // 生活文化 sources passed the RssParser / RssLayout pipeline review.
        life.add(feed("生活文化", "游研社", "游戏文化深度报道、访谈与行业观察", "https://www.yystv.cn/rss/feed"));
        life.add(feed("生活文化", "理想生活实验室", "设计、生活方式与城市空间美学", "https://www.toodaylab.com/feed"));
        life.add(feed("生活文化", "indienova 独立精神", "独立游戏、创作文化与开发者访谈", "https://indienova.com/feed/"));
        life.add(feed("生活文化", "摄影世界", "摄影器材评测、影像文化与创作分享", "https://www.photoworld.com.cn/feed"));
        out.add(new Category("生活文化", life));

        // v7.2bc / v7.2bd: Chinese design sites offer no usable public RSS, so live, full-text
        // English design feeds (industrial, product, architecture, interiors, visual culture)
        // get their own topic group.
        List<Feed> design = new ArrayList<Feed>();
        design.add(feed("设计美学", "Core77", "工业设计、产品、材料与工艺评论", "https://www.core77.com/feed"));
        design.add(feed("设计美学", "Yanko Design", "概念产品、消费电子与工业设计灵感", "https://www.yankodesign.com/feed/"));
        design.add(feed("设计美学", "Dezeen", "建筑、室内与产品设计资讯", "https://www.dezeen.com/feed/"));
        // v7.2bd: broader design disciplines (architecture, interiors, furniture, visual culture)
        design.add(feed("设计美学", "designboom", "设计、建筑与艺术文化报道", "https://www.designboom.com/feed/"));
        design.add(feed("设计美学", "Wallpaper*", "设计、建筑、室内与时尚美学", "https://www.wallpaper.com/feeds.xml"));
        design.add(feed("设计美学", "Design Milk", "现代家居、家具与生活方式设计", "https://www.design-milk.com/feed/"));
        design.add(feed("设计美学", "DesignObserver", "视觉文化、平面与设计评论", "https://designobserver.com/feed"));
        out.add(new Category("设计美学", design));

        return Collections.unmodifiableList(out);
    }

    private static Feed feed(String category, String title, String desc, String url) {
        return new Feed(category, title, desc, url);
    }

    /** Self-check used by the unit tests: no blanks, https only, no duplicate addresses. */
    public static boolean isValid() {
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < CATEGORIES.size(); i++) {
            Category c = CATEGORIES.get(i);
            if (c.name == null || c.name.trim().length() == 0 || c.feeds.isEmpty()) return false;
            for (int j = 0; j < c.feeds.size(); j++) {
                Feed f = c.feeds.get(j);
                if (f.title == null || f.title.trim().length() == 0) return false;
                if (f.desc == null || f.desc.trim().length() == 0) return false;
                if (f.url == null || !f.url.startsWith("https://")) return false;
                if (!c.name.equals(f.category)) return false;
                if (!seen.add(f.url)) return false;
            }
        }
        return true;
    }
}
