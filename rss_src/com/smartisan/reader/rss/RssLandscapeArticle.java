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
 * v7.2ar: the night palette / typography live in addressable style blocks so a theme or
 * font preference change can be applied to the live page in place ({@link #styleUpdateJs})
 * without reloading the document (no flash, page/scroll position kept).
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

    /** v7.2ar: night-only style block (empty in day mode; always addressable as #rss-dark). */
    static String darkCss(boolean night) {
        if (!night) return "";
        StringBuilder sb = new StringBuilder(2048);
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
        return sb.toString();
    }

    /** v7.2ar: body class carrying the font size class and the night flag. */
    static String bodyClass(Context ctx) {
        return RssPrefs.articleFontClass(ctx) + (RssColors.isNight(ctx) ? " night-rss" : "");
    }

    /** v7.2ar: stylesheet for the current typography + theme preferences (matches buildHtml). */
    static String planCss(Context ctx, RssItem it) {
        RssLayout.Plan plan = RssLayout.parsePlan(it.feedLayoutPlan);
        if (plan == null) plan = RssLayout.defaultPlan();
        String raw = cleaned(it);
        float fs = RssPrefs.listFontScale(RssPrefs.articleFontClass(ctx));
        boolean latin = RssLayout.isLatinDominant(raw);
        return RssLayout.css(plan, RssColors.isNight(ctx), fs,
                RssPrefs.articleFontFamilyCss(ctx),
                RssPrefs.fontWeightCss(RssPrefs.articleFontWeight(ctx)), latin);
    }

    /** v7.2ar: quotes a string as a JavaScript string literal (safe for inline style text). */
    static String jsQuote(String s) {
        if (s == null) return "''";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        sb.append('\'');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\'':
                    sb.append("\\'");
                    break;
                case '"':
                    sb.append("\\\"");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                case '<':
                    // never let a CSS/text payload close the inline <script> block
                    sb.append("\\x3c");
                    break;
                case '>':
                    sb.append("\\x3e");
                    break;
                case '&':
                    sb.append("\\x26");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append("\\x");
                        sb.append(Character.forDigit((c >> 4) & 0xf, 16));
                        sb.append(Character.forDigit(c & 0xf, 16));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('\'');
        return sb.toString();
    }

    /**
     * v7.2ar: JavaScript that re-applies the current typography + night palette to the
     * already loaded document in place: updates the addressable {@code <style>} blocks and
     * the body class, rebuilds the live frosted clone and asks the pager to relayout so a
     * font size / family / weight / theme change is visible immediately without a reload.
     */
    static String styleUpdateJs(Context ctx, RssItem it) {
        if (ctx == null || it == null) return "";
        String planCss = "";
        try {
            planCss = planCss(ctx, it);
        } catch (Throwable ignored) {
        }
        String faceCss = "";
        try {
            faceCss = RssPrefs.articleFontFaceCss(ctx);
        } catch (Throwable ignored) {
        }
        String dark = darkCss(RssColors.isNight(ctx));
        String bodyCls = bodyClass(ctx);
        StringBuilder sb = new StringBuilder(planCss.length() + faceCss.length() + dark.length() + 1024);
        sb.append("(function(){try{");
        sb.append("var st=document.getElementById('rss-plan');if(!st){st=document.createElement('style');st.id='rss-plan';(document.head||document.documentElement).appendChild(st);}st.textContent=")
                .append(jsQuote(planCss)).append(";");
        sb.append("var ft=document.getElementById('rss-fonts');if(ft){ft.textContent=")
                .append(jsQuote(faceCss)).append(";}else if(")
                .append(faceCss.length() > 0 ? "true" : "false")
                .append("){ft=document.createElement('style');ft.id='rss-fonts';(document.head||document.documentElement).appendChild(ft);ft.textContent=")
                .append(jsQuote(faceCss)).append(";}");
        sb.append("var ds=document.getElementById('rss-dark');if(ds){ds.textContent=")
                .append(jsQuote(dark)).append(";}");
        sb.append("if(document.body)document.body.className=").append(jsQuote(bodyCls)).append(";");
        sb.append("try{if(window.__rssLandGlassRebuild)window.__rssLandGlassRebuild();}catch(e){}");
        sb.append("try{if(window.__rssPager&&window.__rssPager.relayout)window.__rssPager.relayout();}catch(e){}");
        sb.append("}catch(e){}})();");
        return sb.toString();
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
        // v7.2ar: the block is always present (empty in day mode) so the live style updater can
        // switch the palette in place without reloading the document.
        sb.append("<style id=\"rss-dark\">").append(darkCss(RssColors.isNight(ctx))).append("</style>");
        sb.append("</head><body class=\"").append(bodyClass(ctx)).append("\">");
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
        // v7.2aw: delegated tap handler for in-article video cards
        sb.append("<script>").append(RssVideo.clickJs()).append("</script>");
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
