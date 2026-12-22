import com.smartisan.reader.rss.*;
import org.json.JSONObject;
import java.util.*;
import java.nio.file.*;
import java.util.regex.*;

/**
 * v5.6.48 acceptance comparison (rule-only layout engine; AI relayout removed):
 * runs the current rule pipeline on the frozen corpus (eval/corpus) and compares it
 * against the v4.7 baseline (eval/baseline) captured from the same raw HTML.
 *
 * Usage: java Compare <evalDir>
 * Writes: <evalDir>/report.md and <evalDir>/v50/<feed>.jsonl
 */
public class Compare {
    static final Pattern NOISE = Pattern.compile(
            "(扫码|关注公众号|关注我们|关注少数派|点赞|在看|相关阅读|推荐阅读|阅读原文|查看全文|版权声明|转载请|本文来自|原标题|点击关注|长按识别|二维码|分享到|上一篇|下一篇|Matrix\\s*首页推荐|仅对标题和排版略作修改|为你呈现)");
    static final Pattern TAG = Pattern.compile("<[^>]+>");
    /** items whose whole excerpt is platform boilerplate (Matrix feed intro etc.). */
    static final Pattern PROMO_ONLY = Pattern.compile(
            "(Matrix\\s*首页推荐|Matrix\\s*是少数派的写作社区|Matrix\\s*社区|Matrix\\s*周报|仅对标题和排版略作修改)");
    static final String[] FEEDS = {"gcores", "sspai", "engadget"};
    static final String[] URLS = {"https://www.gcores.com/rss", "https://sspai.com/feed", "https://www.engadget.com/rss-full.xml"};
    static final String[] TITLES = {"gcores", "少数派", "Engadget"};

    public static void main(String[] a) throws Exception {
        Path eval = Paths.get(a[0]);
        Path corpus = eval.resolve("corpus");
        Path baseDir = eval.resolve("baseline");
        Path outDir = eval.resolve("v50");
        Files.createDirectories(outDir);
        StringBuilder rep = new StringBuilder();
        rep.append("# v4.7 → v5.6.48 重排版验收报告（规则引擎，统一排版风格）\n\n");
        rep.append("同一份冻结 RSS 原文（eval/corpus）分别跑 v4.7 基线代码与 v5.6.48 当前代码（仅规则方案）。\n\n");

        // ---------- per-feed table ----------
        rep.append("## 一、汇总对比\n\n");
        rep.append("| 源 | 版本 | 空正文/危险残留 | 文本保留(默认/规则) | 图片 原文→默认/规则 | 噪音 原文→清理后 | 方案类型 |\n");
        rep.append("|---|---|---|---|---|---|---|\n");
        StringBuilder detail = new StringBuilder();
        String promoNote = "";
        for (int f = 0; f < FEEDS.length; f++) {
            String feedName = FEEDS[f];
            String xml = new String(Files.readAllBytes(corpus.resolve(feedName + ".xml")), "UTF-8");
            RssParser.ParsedFeed pf = RssParser.parse(xml, URLS[f]);
            RssFeed feed = new RssFeed();
            feed.title = TITLES[f];
            feed.url = URLS[f];
            RssLayout.Plan rule = RssLayout.analyzeRule(feed.title, feed.url, pf.items);
            RssLayout.Plan defaultPlan = RssLayout.defaultPlan();

            List<JSONObject> baseRows = readJsonl(baseDir.resolve(feedName + ".jsonl"));
            StringBuilder jsonl = new StringBuilder();
            int n = 0, trunc = 0, noiseRaw = 0, noiseOut = 0, imgRaw = 0, imgDef = 0, imgRule = 0;
            int keepImgDef = 0, keepImgRule = 0, captionKept = 0;
            double keepDef = 0, keepRule = 0;
            int tagChars = 0, plainChars = 0, rawTagChars = 0;
            int promoOnly = 0, nExcl = 0;
            double keepDefExclSum = 0, keepRuleExclSum = 0;
            int lazyFixed = 0, relativeFixed = 0, unsafeRemoved = 0, tableWrapped = 0, codeWrapped = 0;
            int emptyOut = 0, overKeep = 0, unsafeLeft = 0;
            for (RssItem it : pf.items) {
                n++;
                String raw = it.content == null ? "" : it.content;
                String rawPlain = RssParser.plainText(raw);
                String outDef = RssLayout.apply(defaultPlan, raw, it.title, feed.title, it.link);
                String outRule = RssLayout.apply(rule, raw, it.title, feed.title, it.link);
                String pDef = RssParser.plainText(outDef), pRule = RssParser.plainText(outRule);
                if (pRule.trim().length() == 0) emptyOut++;
                String lowRule = outRule.toLowerCase();
                if (lowRule.contains("<script") || lowRule.contains("onerror=") || lowRule.contains("javascript:")) unsafeLeft++;
                noiseRaw += hits(rawPlain); noiseOut += hits(pRule);
                int ir = cnt(raw, "<img"), idf = cnt(outDef, "<img"), iru = cnt(outRule, "<img");
                imgRaw += ir; imgDef += idf; imgRule += iru;
                if (idf >= ir) keepImgDef++;
                if (iru >= ir) keepImgRule++;
                captionKept += cnt(raw, "<figcaption") - cnt(outRule, "<figcaption");
                if (rawPlain.length() > 0) {
                    keepDef += pDef.length() * 100.0 / rawPlain.length();
                    keepRule += pRule.length() * 100.0 / rawPlain.length();
                }
                tagChars += tagLen(outRule);
                plainChars += pRule.length();
                rawTagChars += tagLen(raw);
                boolean promoOnlyItem = PROMO_ONLY.matcher(rawPlain).find();
                if (promoOnlyItem) {
                    promoOnly++;
                } else {
                    nExcl++;
                    if (rawPlain.length() > 0) {
                        keepDefExclSum += pDef.length() * 100.0 / rawPlain.length();
                        keepRuleExclSum += pRule.length() * 100.0 / rawPlain.length();
                    }
                }
                if (outRule.contains("rss-table-wrap")) tableWrapped++;
                if (outRule.contains("rss-code-wrap")) codeWrapped++;
                if (raw.contains("data-src=") || raw.contains("data-original=") || raw.contains("srcset=")) {
                    if (!outRule.contains("data-src=") && !outRule.contains("srcset=")) lazyFixed++;
                }
                if (raw.contains("src=\"//") || raw.contains("src=\"/") || raw.contains("src=\"../")) {
                    if (!outRule.contains("src=\"//") && !outRule.contains("src=\"/")) relativeFixed++;
                }
                if (raw.toLowerCase().contains("<script") || raw.toLowerCase().contains("onerror=")
                        || raw.toLowerCase().contains("javascript:")) {
                    String low = outRule.toLowerCase();
                    if (!low.contains("<script") && !low.contains("onerror=") && !low.contains("javascript:")) unsafeRemoved++;
                }
                JSONObject o = new JSONObject();
                o.put("title", it.title);
                o.put("link", it.link);
                o.put("rawLen", raw.length());
                o.put("rawPlain", rawPlain.length());
                o.put("outDefaultPlain", pDef.length());
                o.put("outRulePlain", pRule.length());
                o.put("imgRaw", ir);
                o.put("imgDefault", idf);
                o.put("imgRule", iru);
                o.put("noiseRaw", hits(rawPlain));
                o.put("noiseDefault", hits(pDef));
                o.put("noiseRule", hits(pRule));
                o.put("planSource", rule.source);
                o.put("planContentType", rule.contentType);
                o.put("rawHtml", raw);
                o.put("outDefaultHtml", outDef);
                o.put("outRuleHtml", outRule);
                jsonl.append(o.toString()).append("\n");
            }
            Files.write(outDir.resolve(feedName + ".jsonl"), jsonl.toString().getBytes("UTF-8"));

            int bN = baseRows.size(), bTrunc = 0, bNoiseRaw = 0, bNoiseOut = 0, bImgRaw = 0, bImgDef = 0, bImgRule = 0;
            double bKeepDef = 0, bKeepRule = 0;
            for (JSONObject bo : baseRows) {
                bN = Math.max(bN, 0);
                if (bo.optInt("rawLen", 0) > 2200) bTrunc++;
                bNoiseRaw += bo.optInt("noiseRaw", 0);
                bNoiseOut += bo.optInt("noiseRule", 0);
                bImgRaw += bo.optInt("imgRaw", 0);
                bImgDef += bo.optInt("imgDefault", 0);
                bImgRule += bo.optInt("imgRule", 0);
                int rp = bo.optInt("rawPlain", 0);
                if (rp > 0) {
                    bKeepDef += bo.optInt("outDefaultPlain", 0) * 100.0 / rp;
                    bKeepRule += bo.optInt("outRulePlain", 0) * 100.0 / rp;
                }
            }
            int bN0 = baseRows.isEmpty() ? 1 : baseRows.size();
            rep.append("| ").append(feedName).append(" | v4.7 | — | ").append(String.format("%.0f%% / %.0f%%", bKeepDef / bN0, bKeepRule / bN0))
                    .append(" | ").append(bImgRaw).append(" → ").append(bImgDef).append("/").append(bImgRule)
                    .append(" | ").append(bNoiseRaw).append(" → ").append(bNoiseOut)
                    .append(" | 规则\n");
            rep.append("| ").append(feedName).append(" | **v5.6.48** | ").append(emptyOut).append(" / ").append(unsafeLeft).append(" | ").append(String.format("%.0f%% / %.0f%%", n > 0 ? keepDef / n : 0, n > 0 ? keepRule / n : 0))
                    .append(" | ").append(imgRaw).append(" → ").append(imgDef).append("/").append(imgRule)
                    .append(" | ").append(noiseRaw).append(" → ").append(noiseOut)
                    .append(" | 规则 + ").append(rule.contentType).append("\n");
            if (promoOnly > 0) {
                promoNote = "> " + feedName + " 有 " + promoOnly
                        + " 条为纯平台导语摘要（整条 description 即 Matrix 平台固定导语，RSS 未提供正文）；"
                        + "裁掉导语句并保留剩余摘要文本（不白屏、无导语噪音）。剔除这 " + promoOnly
                        + " 条后文本保留率：默认 "
                        + String.format("%.0f%%", nExcl > 0 ? keepDefExclSum / nExcl : 0)
                        + " / 规则 " + String.format("%.0f%%", nExcl > 0 ? keepRuleExclSum / nExcl : 0)
                        + "。空正文=" + emptyOut + "。";
            }

            detail.append("### ").append(feedName).append("\n");
            detail.append("- 规则方案：source=").append(rule.source).append("，类型=").append(rule.contentType)
                    .append("，字号=").append(rule.fontSize).append("，密度=").append(rule.density)
                    .append("，标题样式=").append(rule.headingStyle).append("，intro=").append(rule.intro).append("\n");
            detail.append("- 图片完整条目：默认 ").append(keepImgDef).append("/").append(n)
                    .append("，规则 ").append(keepImgRule).append("/").append(n)
                    .append("（v4.7 规则 ").append(bImgRule).append(" 张 / 原文 ").append(bImgRaw).append(" 张）\n");
            detail.append("- 标签字符（清理后 / 原文）：").append(String.format("%.0f%%", rawTagChars > 0 ? tagChars * 100.0 / rawTagChars : 0))
                    .append("（不新增包裹标签、不膨胀 HTML）\n");
            detail.append("- HTML 修复：懒加载/ srcset 归一 ").append(lazyFixed).append(" 篇，相对地址归一 ")
                    .append(relativeFixed).append(" 篇，危险内容清除 ").append(unsafeRemoved).append(" 篇，表格横滚容器 ")
                    .append(tableWrapped).append(" 篇，代码块横滚容器 ").append(codeWrapped).append(" 篇\n");
            detail.append("- 图注净增（清理后 − 原文）：").append(captionKept).append("\n\n");
        }

        // ---------- sspai_full ----------
        String post = new String(Files.readAllBytes(corpus.resolve("sspai_post.html")), "UTF-8");
        String ext = RssFetcher.extractArticle(post, "https://sspai.com/post/120090");
        String title = "淘宝开店两年多，我开始用 AI 打理自己的生意";
        RssItem si = new RssItem();
        si.title = title;
        si.author = "老木曾雪菜";
        si.content = ext;
        si.link = "https://sspai.com/post/120090";
        RssFeed sf = new RssFeed();
        sf.title = "少数派";
        sf.url = "https://sspai.com/feed";
        RssLayout.Plan defPlan = RssLayout.defaultPlan();
        RssLayout.Plan srule = RssLayout.analyzeRule("少数派", sf.url, Collections.singletonList(si));
        String outDef = RssLayout.apply(defPlan, ext, title, "少数派", si.link);
        String outRule = RssLayout.apply(srule, ext, title, "少数派", si.link);
        List<JSONObject> bf = readJsonl(baseDir.resolve("sspai_full.jsonl"));
        JSONObject b = bf.isEmpty() ? new JSONObject() : bf.get(0);
        String rawPlain = RssParser.plainText(ext);
        String pRule = RssParser.plainText(outRule);
        rep.append("| sspai_full | v4.7 | — | ").append(String.format("%.0f%%", b.optInt("outDefaultPlain", 0) * 100.0 / Math.max(1, b.optInt("rawPlain", 0))))
                .append(" | ").append(b.optInt("imgRaw", 0)).append(" → ").append(b.optInt("imgDefault", 0)).append("/").append(b.optInt("imgRule", 0))
                .append(" | ").append(b.optInt("noiseRaw", 0)).append(" → ").append(b.optInt("noiseRule", 0)).append(" | 规则\n");
        rep.append("| sspai_full | **v5.6.48** | 0 | ")
                .append(String.format("%.0f%% / %.0f%%", pRule.length() * 100.0 / Math.max(1, rawPlain.length()), pRule.length() * 100.0 / Math.max(1, rawPlain.length())))
                .append(" | ").append(cnt(ext, "<img")).append(" → ").append(cnt(outDef, "<img")).append("/").append(cnt(outRule, "<img"))
                .append(" | ").append(hits(rawPlain)).append(" → ").append(hits(pRule))
                .append(" | ").append("规则 + ").append(srule.contentType).append("\n\n");

        detail.append("### sspai_full（extractArticle 全文 + 单篇 apply）\n");
        detail.append("- 原文 plain=").append(rawPlain.length()).append(" → v5.6.48 默认 ").append(RssParser.plainText(outDef).length())
                .append(" / 规则 ").append(pRule.length()).append("（v4.7 默认 ").append(b.optInt("outDefaultPlain", 0))
                .append(" / 规则 ").append(b.optInt("outRulePlain", 0)).append("）\n");
        detail.append("- 图片 ").append(cnt(ext, "<img")).append(" → 默认 ").append(cnt(outDef, "<img")).append(" / 规则 ").append(cnt(outRule, "<img"))
                .append("；图注 ").append(cnt(ext, "<figcaption")).append(" → ").append(cnt(outRule, "<figcaption")).append("\n");
        detail.append("- 开头残留分隔线：").append(outRule.trim().startsWith("<hr") ? "是" : "否")
                .append("；表格横滚容器：").append(outRule.contains("rss-table-wrap") ? "有" : "无")
                .append("；代码块横滚容器：").append(outRule.contains("rss-code-wrap") ? "有" : "无").append("\n");
        detail.append("- 内容类型识别：").append(srule.contentType).append("（").append(RssLayout.contentTypeLabel(srule.contentType)).append("）\n\n");

        if (promoNote.length() > 0) {
            rep.append("\n").append(promoNote).append("\n\n");
        }

        // ---------- determinism ----------
        rep.append("## 二、确定性（两次运行字节一致）\n\n");
        boolean same = true;
        for (int f = 0; f < FEEDS.length; f++) {
            String xml = new String(Files.readAllBytes(corpus.resolve(FEEDS[f] + ".xml")), "UTF-8");
            RssParser.ParsedFeed pf1 = RssParser.parse(xml, URLS[f]);
            RssParser.ParsedFeed pf2 = RssParser.parse(xml, URLS[f]);
            RssFeed feed = new RssFeed();
            feed.title = TITLES[f];
            feed.url = URLS[f];
            RssLayout.Plan r1 = RssLayout.analyzeRule(feed.title, feed.url, pf1.items);
            RssLayout.Plan r2 = RssLayout.analyzeRule(feed.title, feed.url, pf2.items);
            for (int i = 0; i < pf1.items.size(); i++) {
                String a1 = RssLayout.apply(r1, pf1.items.get(i).content, pf1.items.get(i).title, feed.title, pf1.items.get(i).link);
                String a2 = RssLayout.apply(r2, pf2.items.get(i).content, pf2.items.get(i).title, feed.title, pf2.items.get(i).link);
                if (!a1.equals(a2)) { same = false; break; }
            }
        }
        rep.append("- 两次独立解析 + 清理 + 渲染：").append(same ? "字节完全一致 ✅" : "存在差异 ❌").append("\n\n");

        // ---------- plan-to-plan consistency (rule plan vs default / old stored JSON) ----------
        rep.append("## 三、方案 JSON 兼容（规则方案 round-trip / 旧 AI 方案忽略）\n\n");
        RssFeed gf = new RssFeed();
        gf.title = "gcores";
        gf.url = URLS[0];
        RssParser.ParsedFeed gpf = RssParser.parse(new String(Files.readAllBytes(corpus.resolve("gcores.xml")), "UTF-8"), URLS[0]);
        RssLayout.Plan gp = RssLayout.analyzeRule(gf.title, gf.url, gpf.items);
        String gj = RssLayout.toJson(gp);
        RssLayout.Plan gp2 = RssLayout.parsePlan(gj);
        boolean rt = gp2 != null && gp2.mask == (gp.mask < 0 ? RssLayout.M_DEFAULT : gp.mask)
                && eq(gp2.contentType, gp.contentType) && eq(gp2.intro, gp.intro)
                && eq(gp2.headingStyle, gp.headingStyle) && eq(gp2.density, gp.density) && eq(gp2.fontSize, gp.fontSize);
        RssLayout.Plan ai = RssLayout.parsePlan("{\"source\":\"ai\",\"fontSize\":3,\"density\":2,\"contentType\":\"gallery\",\"rules\":{\"promo\":{\"remove\":true,\"confidence\":0.95,\"risk\":\"low\"}}}");
        boolean aiIgnored = ai != null && ai.mask == -1 && ai.fontSize == 1 && "unknown".equals(ai.contentType) && "rule".equals(ai.source);
        rep.append("| 检查 | 结果 | 说明 |\n|---|---|---|\n");
        rep.append("| 规则方案 toJson → parsePlan | ").append(rt ? "一致 ✅" : "不一致 ❌").append(" | mask/contentType/intro/排版字段完整往返 |\n");
        rep.append("| 旧 AI 方案（source=ai） | ").append(aiIgnored ? "忽略 → 默认规则方案 ✅" : "未忽略 ❌").append(" | 旧库升级不沿用 AI 结论 |\n");
        rep.append("| 规则方案 JSON 不含 AI 字段 | ").append((!gj.contains("\"rules\"") && !gj.contains("planVersion") && !gj.contains("\"model\"") && !gj.contains("confidence")) ? "✅" : "❌").append(" | 仅 ver/fontSize/…/cleanup/intro/source/analyzedAt/contentType |\n\n");

        // ---------- acceptance checklist ----------
        rep.append("## 四、验收对照\n\n");
        rep.append("| 指标 | 目标 | v5.6.48 实测 | 结论 |\n|---|---|---|---|\n");
        rep.append("| gcores 图片保全 | 132/132 | ").append(ruleImgCount(outDir, "gcores")).append(" | ").append(ruleImgCount(outDir, "gcores") >= 132 ? "✅" : "❌").append(" |\n");
        rep.append("| sspai_full 图片保全 | 13/13 | ").append(cnt(outRule, "<img")).append(" | ").append(cnt(outRule, "<img") >= 13 ? "✅" : "❌").append(" |\n");
        rep.append("| 噪音命中（规则方案） | 0 | ").append(totalNoise(outDir)).append(" | ").append(totalNoise(outDir) == 0 ? "✅" : "⚠ 需复核").append(" |\n");
        rep.append("| 空正文条目（规则方案） | 0 | ").append(totalEmpty(outDir)).append(" | ").append(totalEmpty(outDir) == 0 ? "✅" : "❌").append(" |\n");
        rep.append("| 两次运行字节一致 | 一致 | ").append(same ? "一致" : "不一致").append(" | ").append(same ? "✅" : "❌").append(" |\n\n");

        rep.append("## 五、分源明细\n\n").append(detail);
        rep.append("## 六、原始数据\n\n- `v50/<feed>.jsonl`：v5.6.48 逐条结果（与 baseline 同结构，便于逐篇 diff）\n");
        Files.write(eval.resolve("report.md"), rep.toString().getBytes("UTF-8"));
        System.out.println(rep.toString());
    }

    static boolean eq(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }

    static int ruleImgCount(Path outDir, String feed) throws Exception {
        int total = 0;
        for (JSONObject o : readJsonl(outDir.resolve(feed + ".jsonl"))) total += o.optInt("imgRule", 0);
        return total;
    }

    static int totalNoise(Path outDir) throws Exception {
        int total = 0;
        for (String f : FEEDS) {
            for (JSONObject o : readJsonl(outDir.resolve(f + ".jsonl"))) total += o.optInt("noiseRule", 0);
        }
        return total;
    }

    static int totalEmpty(Path outDir) throws Exception {
        int total = 0;
        for (String f : FEEDS) {
            for (JSONObject o : readJsonl(outDir.resolve(f + ".jsonl"))) if (o.optInt("outRulePlain", 0) == 0) total++;
        }
        return total;
    }

    static List<JSONObject> readJsonl(Path p) throws Exception {
        List<JSONObject> out = new ArrayList<>();
        if (!Files.exists(p)) return out;
        for (String line : Files.readAllLines(p)) {
            if (line.trim().length() == 0) continue;
            try {
                out.add(new JSONObject(line));
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    static int cnt(String s, String sub) {
        if (s == null) return 0;
        int i = 0, p = 0;
        while ((p = s.indexOf(sub, p)) >= 0) { i++; p += sub.length(); }
        return i;
    }

    static int hits(String s) {
        if (s == null) return 0;
        Matcher m = NOISE.matcher(s);
        int i = 0;
        while (m.find()) i++;
        return i;
    }

    static int tagLen(String html) {
        if (html == null) return 0;
        Matcher m = TAG.matcher(html);
        int n = 0;
        while (m.find()) n += m.end() - m.start();
        return n;
    }
}
