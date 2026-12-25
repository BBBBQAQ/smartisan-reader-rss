package com.smartisan.reader.rss;

import android.content.Context;
import android.text.TextUtils;

/**
 * v7.2: light-weight article renderer for the landscape detail pane.
 *
 * Reuses the same rule typography plan, reading preferences and night palette as the
 * portrait article page so the right-hand pane keeps the exact reading style. The pane
 * does not need the AI / translation pipeline; it only builds the static document.
 * v7.2c: fullscreen paged reading (two-column book spreads, left-aligned title, swipe
 * paging) is injected separately by {@link RssLandscapeReader}.
 */
final class RssLandscapeArticle {

    private RssLandscapeArticle() {
    }

    /** v7.2s: cleaned article HTML (rule plan applied) shared by buildHtml / buildPlain. */
    private static String cleaned(RssItem it) {
        if (it == null) return "";
        RssLayout.Plan plan = RssLayout.parsePlan(it.feedLayoutPlan);
        if (plan == null) plan = RssLayout.defaultPlan();
        String raw = it.content != null && it.content.trim().length() > 0 ? it.content : it.rawContent;
        if (raw == null) raw = "";
        try {
            raw = RssLayout.apply(plan, raw, it.title, it.feedTitle, it.link, it.author, it.image);
        } catch (Throwable ignored) {
        }
        return raw;
    }

    /** v7.2s: plain text of the cleaned article, used by the landscape AI summary panel. */
    static String buildPlain(Context ctx, RssItem it) {
        if (it == null) return "";
        try {
            return RssParser.plainText(cleaned(it));
        } catch (Throwable ignored) {
            return "";
        }
    }

    static String buildHtml(Context ctx, RssItem it) {
        if (ctx == null || it == null) return "<html><body></body></html>";
        RssLayout.Plan plan = RssLayout.parsePlan(it.feedLayoutPlan);
        if (plan == null) plan = RssLayout.defaultPlan();
        String raw = cleaned(it);
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<html><head><title></title><meta charset='utf-8'>");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">");
        sb.append("<link rel=\"stylesheet\" type=\"text/css\" href=\"file:///android_asset/css/app.css\">");
        try {
            float fs = RssPrefs.listFontScale(RssPrefs.articleFontClass(ctx));
            boolean latin = RssLayout.isLatinDominant(raw);
            String faceCss = RssPrefs.articleFontFaceCss(ctx);
            if (faceCss.length() > 0) {
                sb.append("<style id=\"rss-fonts\">").append(faceCss).append("</style>");
            }
            sb.append("<style id=\"rss-plan\">")
                    .append(RssLayout.css(plan, RssColors.isNight(ctx), fs,
                            RssPrefs.articleFontFamilyCss(ctx),
                            RssPrefs.fontWeightCss(RssPrefs.articleFontWeight(ctx)), latin))
                    .append("</style>");
        } catch (Throwable ignored) {
        }
        sb.append("<style id=\"rss-img\">.rss-wrapper .content img{height:auto !important;max-width:100% !important;}</style>");
        // v7.2w: landscape AI panel uses pure native blurred snapshot glass. Some tablet WebView
        // builds report CSS.supports('backdrop-filter') yet composite the backdrop unblurred,
        // which made article copy bleed straight through the summary card. No CSS glass layer.
        if (RssColors.isNight(ctx)) {
            sb.append("<style id=\"rss-dark\">");
            sb.append("html,body{background:#1b1b1b !important;color:#c8c8c8 !important;}");
            sb.append(".rss-wrapper{background:#1b1b1b !important;}");
            sb.append(".rss-wrapper .content h1{color:#f2f2f2 !important;}");
            sb.append(".rss-wrapper .content h2,.rss-wrapper .content h3,.rss-wrapper .content h4,.rss-wrapper .content h5,.rss-wrapper .content h6{color:#ededed !important;}");
            sb.append(".rss-wrapper .content p,.rss-wrapper .content div,.rss-wrapper .content li,.rss-wrapper .content ul,.rss-wrapper .content ol{color:#b8b8b8 !important;}");
            sb.append(".rss-wrapper .content strong,.rss-wrapper .content b{color:#e6e6e6 !important;}");
            sb.append(".rss-wrapper .content a{color:#7fa3f0 !important;}");
            sb.append(".rss-wrapper .content blockquote{color:#a0a0a0 !important;border-left-color:#4a4a4a !important;background:transparent !important;}");
            sb.append(".rss-wrapper .content blockquote p{color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .content pre,.rss-wrapper .content code,.rss-wrapper .content kbd,.rss-wrapper .content samp{background:#242424 !important;color:#d0d0d0 !important;}");
            sb.append(".rss-wrapper .content pre code{background:transparent !important;}");
            sb.append(".rss-wrapper .content hr{background:#333333 !important;}");
            sb.append(".rss-wrapper .content th,.rss-wrapper .content td{border-color:#333333 !important;color:#b8b8b8 !important;}");
            sb.append(".rss-wrapper .content th{border-bottom-color:#4a4a4a !important;background:transparent !important;color:#ededed !important;}");
            sb.append(".rss-wrapper .content figcaption,.rss-wrapper .content .rss-cap{color:#9a9a9a !important;}");
            sb.append(".rss-wrapper .content h2,.rss-wrapper .content h3,.rss-wrapper .content h4,.rss-wrapper .content h5,.rss-wrapper .content h6{border-left-color:#7fa3f0 !important;}");
            sb.append(".rss-wrapper .footer{border-top-color:#333 !important;color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .footer h6{color:#a0a0a0 !important;}");
            sb.append(".rss-wrapper .footer a{color:#7fa3f0 !important;}");
            sb.append("img{opacity:.92;}");
            sb.append("</style>");
        }
        sb.append("</head><body class=\"").append(RssPrefs.articleFontClass(ctx))
                .append(RssColors.isNight(ctx) ? " night-rss" : "").append("\">");
        sb.append("<div class=\"rss-wrapper\"><div class=\"content\">");
        String title = it.title == null ? "" : it.title;
        sb.append("<h1 class=\"rss-title\" align=\"center\">").append(escape(title)).append("</h1>");
        String author = RssArticleActivity.cleanAuthor(it.author);
        if (author.length() > 0) {
            sb.append("<p class=\"rss-author\" align=\"center\">").append(escape(author)).append("</p>");
        }
        sb.append(RssLayout.lazyImages(raw));
        sb.append("</div>");
        if (!TextUtils.isEmpty(it.link)) {
            sb.append("<div class=\"footer\"><h6>")
                    .append(escape(it.feedTitle == null ? "RSS" : it.feedTitle))
                    .append("</h6><a href=\"").append(escapeAttr(it.link)).append("\">查看原文</a></div>");
        }
        sb.append("</div>");
        // v7.2f: share the portrait page's .rss-tr runtime so the landscape header's
        // translate button can inject bilingual blocks without reloading the document.
        try {
            sb.append("<script>").append(RssArticleActivity.trRuntimeJs()).append("</script>");
        } catch (Throwable ignored) {
        }
        sb.append("<script>");
        // v7.2w: keep the page-number indicator clear of a right-docked AI panel. l/w/webW are
        // physical px; derive the CSS px scale from the measured document width vs WebView width.
        sb.append("window.__rssLandPageInd=function(l,w,webW){try{");
        sb.append("var ind=document.getElementById('rss-page-ind');if(!ind)return;");
        sb.append("var r=(webW>0)?((document.documentElement.clientWidth||window.innerWidth||webW)/webW):(1/(window.devicePixelRatio||1));");
        sb.append("if(l>0&&w>0){ind.style.left='0px';ind.style.width=(l*r)+'px';ind.style.right='auto';}else{ind.style.width='';ind.style.right='';}");
        sb.append("}catch(e){}};");
        // v7.2aa: live frosted-glass runtime — a cloned article layer clipped + blurred live by
        // the WebView compositor behind the native panel (true 60fps scroll/page tracking).
        sb.append(RssLandscapeGlass.runtimeJs());
        sb.append("</script>");
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String escapeAttr(String s) {
        return escape(s).replace("'", "&#39;");
    }
}
