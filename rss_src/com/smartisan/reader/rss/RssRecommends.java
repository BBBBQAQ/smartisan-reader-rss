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
 * 生活文化); every entry carries a short description and its direct feed address so the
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
        out.add(new Category("科技数码", tech));

        List<Feed> biz = new ArrayList<Feed>();
        biz.add(feed("商业深度", "虎嗅", "商业、科技与趋势观察", "https://www.huxiu.com/rss/0.xml"));
        biz.add(feed("商业深度", "钛媒体", "科技产业与商业评论", "https://www.tmtpost.com/rss.xml"));
        biz.add(feed("商业深度", "界面新闻", "财经、商业与城市新闻", "https://a.jiemian.com/index.php?m=article&a=rss"));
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
        out.add(new Category("编程技术", code));

        List<Feed> life = new ArrayList<Feed>();
        life.add(feed("生活文化", "机核 GCORES", "游戏、动漫与流行文化", "https://www.gcores.com/rss"));
        life.add(feed("生活文化", "什么值得买", "消费指南与好物推荐", "https://post.smzdm.com/feed/"));
        life.add(feed("生活文化", "月光博客", "互联网观察与个人随笔", "https://www.williamlong.info/rss.xml"));
        out.add(new Category("生活文化", life));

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
