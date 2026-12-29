package com.smartisan.reader.rss;

import org.jsoup.nodes.Element;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * v7.2aw: video support shared by the feed parser, the article layout engine and the reader
 * pages.
 *
 * <p>Feeds describe video in several incompatible ways: WordPress posts ship
 * {@code <video poster><source src=...></video>} plus duplicate {@code <enclosure
 * type="video/mp4">} entries (爱范儿), some feeds only carry the enclosure, and others embed a
 * third-party player in an {@code <iframe>} (腾讯视频 / YouTube / 哔哩哔哩). The parser turns all
 * of them into one safe, self-contained card:</p>
 *
 * <pre>{@code
 * <div class="rss-video" data-rss-video="URL" data-rss-poster="POSTER"
 *      data-rss-kind="direct|embed|page" data-rss-label="视频">
 *   <img src="POSTER" alt=""><span class="rss-video-play"></span>
 *   <span class="rss-video-label">视频</span>
 * </div>
 * }</pre>
 *
 * <p>The card never loads or embeds remote markup inside the article WebView. Tapping it calls
 * the page's JavaScript bridge ({@code RssScrollBridge.playVideo} in portrait,
 * {@code RssReader.playVideo} in landscape), which opens {@link RssVideoActivity}: a native
 * player for direct media files and a full-screen WebView player for third-party embeds or
 * video pages.</p>
 */
public final class RssVideo {

    private RssVideo() {
    }

    private static final Pattern GCODES_VIDEO = Pattern.compile(
            "^https?://(?:www\\.)?gcores\\.com/videos/\\d+(?:[/?#].*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BILIBILI_VIDEO = Pattern.compile(
            "^https?://(?:(?:www|m)\\.)?bilibili\\.com/video/(?:BV[0-9A-Za-z]+|av\\d+).*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BILIBILI_SHORT = Pattern.compile(
            "^https?://b23\\.tv/[0-9A-Za-z]+.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern YOUTUBE_VIDEO = Pattern.compile(
            "^https?://(?:(?:www|m)\\.)?(?:youtube\\.com/(?:watch|shorts|live)|youtu\\.be/).*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TENCENT_VIDEO = Pattern.compile(
            "^https?://v\\.qq\\.com/x/(?:page|cover)/.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern YOUKU_VIDEO = Pattern.compile(
            "^https?://v\\.youku\\.com/v_show/.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern VIMEO_VIDEO = Pattern.compile(
            "^https?://(?:www\\.)?vimeo\\.com/\\d+.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern IXIGUA_VIDEO = Pattern.compile(
            "^https?://(?:www\\.)?ixigua\\.com/\\d+.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOUYIN_VIDEO = Pattern.compile(
            "^https?://(?:www\\.)?douyin\\.com/video/\\d+.*$", Pattern.CASE_INSENSITIVE);

    public static boolean isHttp(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.US);
        return u.startsWith("http://") || u.startsWith("https://");
    }

    /** Resolves a possibly relative URL against {@code base}; returns "" when unusable. */
    public static String absUrl(String raw, String base) {
        if (raw == null) return "";
        String u = raw.trim();
        if (u.length() == 0) return "";
        if (u.startsWith("//")) return "https:" + u;
        if (isHttp(u)) return u;
        if (base == null || base.length() == 0) return "";
        try {
            return RssFetcher.resolve(base, u);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** Normalised identity of a media URL (scheme, query and fragment ignored). */
    public static String normKey(String url) {
        if (url == null) return "";
        String u = url.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        u = u.replaceAll("^https?://", "").replaceAll("^//", "");
        if (u.startsWith("www.")) u = u.substring(4);
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u.toLowerCase(Locale.US);
    }

    private static boolean hasVideoExt(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.US);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        return u.endsWith(".mp4") || u.endsWith(".m4v") || u.endsWith(".webm")
                || u.endsWith(".m3u8") || u.endsWith(".mov") || u.endsWith(".ogv")
                || u.endsWith(".mkv") || u.endsWith(".flv") || u.endsWith(".3gp");
    }

    public static boolean isVideoType(String type) {
        return type != null && type.trim().toLowerCase(Locale.US).startsWith("video/");
    }

    /** True when {@code url} points at a playable media resource. */
    public static boolean isPlayable(String url, String typeHint) {
        if (!isHttp(url)) return false;
        if (isVideoType(typeHint)) return true;
        return hasVideoExt(url);
    }

    /**
     * Extracts the direct media URL of a {@code <video>} element: its own {@code src}, the
     * first video {@code <source>}, or a playable anchor fallback some feeds leave inside it.
     */
    public static String videoSource(Element video, String base) {
        if (video == null) return "";
        String src = video.attr("src").trim();
        String type = video.attr("type").trim();
        if (src.length() > 0) {
            String abs = absUrl(src, base);
            if (isPlayable(abs, type)) return abs;
        }
        for (Element s : video.select("source")) {
            String ss = s.attr("src").trim();
            if (ss.length() == 0) continue;
            String st = s.attr("type").trim();
            String abs = absUrl(ss, base);
            if (isPlayable(abs, st)) return abs;
        }
        for (Element a : video.select("a[href]")) {
            String href = a.attr("href").trim();
            String abs = absUrl(href, base);
            if (isPlayable(abs, "")) return abs;
        }
        return "";
    }

    /**
     * Recognises a known third-party video player iframe. Returns {@code {url, label}} or null
     * for every other iframe (which stays blocked as before).
     */
    public static String[] embedInfo(String rawSrc) {
        if (rawSrc == null) return null;
        String u = rawSrc.trim();
        if (u.startsWith("//")) u = "https:" + u;
        if (!isHttp(u)) return null;
        String low = u.toLowerCase(Locale.US);
        if (low.contains("v.qq.com/") && (low.contains("player.html") || low.contains("/iframe/")
                || low.contains("/txp/iframe") || low.contains("/preview.html"))) {
            return new String[]{u, "腾讯视频"};
        }
        if (low.contains("youtube.com/embed/") || low.contains("youtube-nocookie.com/embed/")) {
            return new String[]{u, "YouTube"};
        }
        if (low.contains("player.bilibili.com/player.html")
                || low.contains("bilibili.com/blackboard/")) {
            return new String[]{u, "哔哩哔哩"};
        }
        if (low.contains("player.youku.com/embed/")) {
            return new String[]{u, "优酷"};
        }
        if (low.contains("player.vimeo.com/video/")) {
            return new String[]{u, "Vimeo"};
        }
        return null;
    }

    /** True when the URL is a video page rather than a direct media file. */
    public static boolean isVideoPageUrl(String url) {
        if (!isHttp(url)) return false;
        String u = url.trim();
        return GCODES_VIDEO.matcher(u).matches()
                || BILIBILI_VIDEO.matcher(u).matches()
                || BILIBILI_SHORT.matcher(u).matches()
                || YOUTUBE_VIDEO.matcher(u).matches()
                || TENCENT_VIDEO.matcher(u).matches()
                || YOUKU_VIDEO.matcher(u).matches()
                || VIMEO_VIDEO.matcher(u).matches()
                || IXIGUA_VIDEO.matcher(u).matches()
                || DOUYIN_VIDEO.matcher(u).matches();
    }

    /** Short provider label shown on a video-page card. */
    public static String pageLabel(String url) {
        if (url == null) return "视频";
        String u = url.trim();
        if (GCODES_VIDEO.matcher(u).matches()) return "机核视频";
        if (BILIBILI_VIDEO.matcher(u).matches() || BILIBILI_SHORT.matcher(u).matches()) return "哔哩哔哩";
        if (YOUTUBE_VIDEO.matcher(u).matches()) return "YouTube";
        if (TENCENT_VIDEO.matcher(u).matches()) return "腾讯视频";
        if (YOUKU_VIDEO.matcher(u).matches()) return "优酷";
        if (VIMEO_VIDEO.matcher(u).matches()) return "Vimeo";
        if (IXIGUA_VIDEO.matcher(u).matches()) return "西瓜视频";
        if (DOUYIN_VIDEO.matcher(u).matches()) return "抖音";
        return "视频";
    }

    private static String escAttr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String escText(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Builds the reader card element (used by the layout engine's safety net). */
    public static Element cardElement(String baseUri, String url, String poster, String kind, String label) {
        String k = kind == null || kind.length() == 0 ? "direct" : kind;
        String l = label == null || label.trim().length() == 0 ? "视频" : label.trim();
        Element d = new Element(org.jsoup.parser.Tag.valueOf("div"), baseUri == null ? "" : baseUri);
        // NOTE: jsoup's addClass() on a fresh element prepends a space in this version, so set
        // the class attribute explicitly to keep the markup tidy (class="rss-video").
        d.attr("class", "rss-video");
        d.attr("data-rss-video", url == null ? "" : url.trim());
        if (isHttp(poster)) d.attr("data-rss-poster", poster.trim());
        d.attr("data-rss-kind", k);
        d.attr("data-rss-label", l);
        if (isHttp(poster)) {
            Element img = new Element(org.jsoup.parser.Tag.valueOf("img"), baseUri == null ? "" : baseUri);
            img.attr("src", poster.trim());
            img.attr("alt", "");
            d.appendChild(img);
        }
        Element play = new Element(org.jsoup.parser.Tag.valueOf("span"), baseUri == null ? "" : baseUri);
        play.attr("class", "rss-video-play");
        d.appendChild(play);
        Element lab = new Element(org.jsoup.parser.Tag.valueOf("span"), baseUri == null ? "" : baseUri);
        lab.attr("class", "rss-video-label");
        lab.text(l);
        d.appendChild(lab);
        return d;
    }

    /** Builds the card as an HTML string (used when prepending enclosure / page cards). */
    public static String cardHtml(String url, String poster, String kind, String label) {
        if (!isHttp(url)) return "";
        String k = kind == null || kind.length() == 0 ? "direct" : kind;
        String l = label == null || label.trim().length() == 0 ? "视频" : label.trim();
        StringBuilder sb = new StringBuilder(320);
        sb.append("<div class=\"rss-video\" data-rss-video=\"").append(escAttr(url.trim())).append("\"");
        if (isHttp(poster)) sb.append(" data-rss-poster=\"").append(escAttr(poster.trim())).append("\"");
        sb.append(" data-rss-kind=\"").append(escAttr(k)).append("\"");
        sb.append(" data-rss-label=\"").append(escAttr(l)).append("\">");
        if (isHttp(poster)) {
            sb.append("<img src=\"").append(escAttr(poster.trim())).append("\" alt=\"\">");
        }
        sb.append("<span class=\"rss-video-play\"></span>");
        sb.append("<span class=\"rss-video-label\">").append(escText(l)).append("</span>");
        sb.append("</div>");
        return sb.toString();
    }

    /**
     * Delegated click runtime injected into both article templates.
     *
     * <p>v7.2ax: a tap on a {@code .rss-video} card now plays the video <em>inline</em> inside
     * the article WebView instead of jumping to {@link RssVideoActivity}: direct media files
     * expand to a native {@code <video controls playsinline>} element, embeds (and video-page
     * links with a known iframe player such as 哔哩哔哩 / YouTube / 腾讯视频) expand to an
     * {@code <iframe>}. An inline player keeps a small "全屏" button that still opens the native
     * fullscreen player, and a "×" button that stops playback and restores the poster card.
     * Unknown video pages (e.g. 机核) keep the old fullscreen jump as fallback.</p>
     */
    public static String clickJs() {
        return "(function(){try{"
                + "if(window.__rssVideoClick)return;window.__rssVideoClick=true;"
                + "function emb(u){try{"
                + "var m=u.match(/bilibili\\.com\\/video\\/(BV[0-9A-Za-z]+)/i);"
                + "if(m)return 'https://player.bilibili.com/player.html?bvid='+m[1]+'&page=1&high_quality=1&autoplay=1';"
                + "m=u.match(/bilibili\\.com\\/video\\/av(\\d+)/i);"
                + "if(m)return 'https://player.bilibili.com/player.html?aid='+m[1]+'&page=1&high_quality=1&autoplay=1';"
                + "m=u.match(/(?:youtube\\.com\\/watch\\?[^#]*v=|youtu\\.be\\/|youtube\\.com\\/shorts\\/|youtube\\.com\\/live\\/)([0-9A-Za-z_-]{11})/i);"
                + "if(m)return 'https://www.youtube.com/embed/'+m[1]+'?autoplay=1&playsinline=1';"
                + "m=u.match(/v\\.qq\\.com\\/x\\/cover\\/[^\\/]+\\/([0-9A-Za-z]+)\\.html/i);"
                + "if(m)return 'https://v.qq.com/txp/iframe/player.html?vid='+m[1]+'&autoplay=1';"
                + "m=u.match(/v\\.qq\\.com\\/x\\/page\\/([0-9A-Za-z]+)\\.html/i);"
                + "if(m)return 'https://v.qq.com/txp/iframe/player.html?vid='+m[1]+'&autoplay=1';"
                + "m=u.match(/v\\.youku\\.com\\/v_show\\/id_([0-9A-Za-z=]+)/i);"
                + "if(m)return 'https://player.youku.com/embed/'+m[1]+'?autoplay=1';"
                + "m=u.match(/vimeo\\.com\\/(\\d+)/i);"
                + "if(m)return 'https://player.vimeo.com/video/'+m[1]+'?autoplay=1';"
                + "}catch(e){}return '';}"
                + "function isGcores(u){return /^https?:\\/\\/(?:www\\.)?gcores\\.com\\/videos\\/\\d+/i.test(u);}"
                + "function has(el,c){return (' '+(el.className||'')+' ').indexOf(' '+c+' ')>-1;}"
                + "function cardOf(el){while(el&&el!==document){if(el.getAttribute&&el.getAttribute('data-rss-video'))return el;el=el.parentNode;}return null;}"
                + "function restore(card){"
                + "while(card.firstChild)card.removeChild(card.firstChild);"
                + "card.className='rss-video';"
                + "var p=card.getAttribute('data-rss-poster')||'';"
                + "if(p){var im=document.createElement('img');im.src=p;im.alt='';card.appendChild(im);}"
                + "var pl=document.createElement('span');pl.className='rss-video-play';card.appendChild(pl);"
                + "var lb=document.createElement('span');lb.className='rss-video-label';lb.textContent=card.getAttribute('data-rss-label')||'\\u89c6\\u9891';card.appendChild(lb);}"
                + "function stop(card){"
                + "var v=card.querySelector('video');if(v){try{v.pause();v.removeAttribute('src');v.load();}catch(e){}}"
                + "var fr=card.querySelector('iframe');if(fr){try{fr.src='about:blank';}catch(e){}}"
                + "restore(card);}"
                + "function addBtns(card,wrap){"
                + "var x=document.createElement('span');x.className='rss-inline-btn rss-inline-close';x.textContent='\\u00d7';"
                + "var f=document.createElement('span');f.className='rss-inline-btn rss-inline-full';f.textContent='\\u5168\\u5c4f';"
                + "wrap.appendChild(x);wrap.appendChild(f);card.appendChild(wrap);}"
                + "function openFrame(card,src,doc){try{"
                + "while(card.firstChild)card.removeChild(card.firstChild);"
                + "card.className='rss-video rss-video-active';"
                + "var wrap=document.createElement('div');wrap.className='rss-inline-wrap';"
                + "var el=document.createElement('iframe');el.className='rss-inline-frame';"
                + "el.setAttribute('allowfullscreen','allowfullscreen');el.setAttribute('webkitallowfullscreen','webkitallowfullscreen');"
                + "el.setAttribute('allow','autoplay; fullscreen; encrypted-media; picture-in-picture');"
                + "el.setAttribute('frameborder','0');el.setAttribute('scrolling','no');"
                + "if(doc){el.srcdoc=doc;}else{el.src=src;}"
                + "wrap.appendChild(el);addBtns(card,wrap);return true;}catch(e){return false;}}"
                + "function gdoc(d){try{"
                + "var cfg=JSON.stringify({vid:String(d.vid||''),playauth:String(d.playauth||'')}).replace(/</g,'\\\\u003c');"
                + "return '<!DOCTYPE html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">'"
                + "+'<link rel=\"stylesheet\" href=\"https://g.alicdn.com/de/prismplayer/2.13.2/skins/default/aliplayer-min.css\">'"
                + "+'<style>html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden}#rssp{width:100%;height:100%}</style></head>'"
                + "+'<body><div id=\"rssp\"></div>'"
                + "+'<script src=\"https://g.alicdn.com/de/prismplayer/2.13.2/aliplayer-min.js\"><\\/script>'"
                + "+'<script>(function(){try{var c='+cfg+';new Aliplayer({id:\"rssp\",width:\"100%\",height:\"100%\",vid:c.vid,playauth:c.playauth,useH5Prism:true,loadDataTimeout:10,encryptType:1,autoplay:true,defaultDefinition:\"SD\"});}catch(e){}})();<\\/script>'"
                + "+'</body></html>';}catch(e){return '';}}"
                + "function play(card){try{"
                + "var u=card.getAttribute('data-rss-video')||'';"
                + "if(!/^https?:\\/\\//i.test(u))return false;"
                + "var p=card.getAttribute('data-rss-poster')||'';"
                + "var k=card.getAttribute('data-rss-kind')||'direct';"
                + "var src=u;"
                + "if(k==='page'){"
                + "if(isGcores(u)){"
                + "var b=window.RssReader||window.RssScrollBridge;"
                + "if(b&&b.resolveGcores){"
                + "var tok='g'+new Date().getTime()+Math.floor(Math.random()*100000);"
                + "card.setAttribute('data-rss-resolving',tok);"
                + "var lb=card.querySelector('.rss-video-label');if(lb)lb.textContent='\\u52a0\\u8f7d\\u4e2d\\u2026';"
                + "b.resolveGcores(u,tok);return true;}"
                + "return false;}"
                + "src=emb(u);if(!src)return false;k='embed';}"
                + "if(k==='direct'){"
                + "while(card.firstChild)card.removeChild(card.firstChild);"
                + "card.className='rss-video rss-video-active';"
                + "var wrap=document.createElement('div');wrap.className='rss-inline-wrap';"
                + "var el=document.createElement('video');el.className='rss-inline-video';"
                + "el.setAttribute('controls','controls');el.setAttribute('playsinline','playsinline');"
                + "el.setAttribute('webkit-playsinline','webkit-playsinline');el.setAttribute('preload','metadata');"
                + "el.setAttribute('autoplay','autoplay');if(p)el.setAttribute('poster',p);el.src=src;"
                + "wrap.appendChild(el);addBtns(card,wrap);return true;}"
                + "return openFrame(card,src,'');"
                + "}catch(e){return false;}}"
                + "window.RssVideoInline={"
                + "resolve:function(tok,json){try{"
                + "var card=document.querySelector('.rss-video[data-rss-resolving=\"'+tok+'\"]');"
                + "if(!card)return;"
                + "card.removeAttribute('data-rss-resolving');"
                + "var d=null;try{d=JSON.parse(json);}catch(e){}"
                + "if(d&&d.vid&&d.playauth){var doc=gdoc(d);if(doc&&openFrame(card,'',doc))return;}"
                + "restore(card);"
                + "var b=window.RssReader||window.RssScrollBridge;"
                + "if(b&&b.playVideo)b.playVideo(card.getAttribute('data-rss-video')||'',card.getAttribute('data-rss-poster')||'',card.getAttribute('data-rss-label')||'\\u89c6\\u9891',card.getAttribute('data-rss-kind')||'page');"
                + "}catch(e){}},"
                + "fail:function(tok){try{var card=document.querySelector('.rss-video[data-rss-resolving=\"'+tok+'\"]');"
                + "if(!card)return;card.removeAttribute('data-rss-resolving');restore(card);}catch(e){}}};"
                + "document.addEventListener('click',function(ev){try{"
                + "var el=ev.target;if(!el)return;"
                + "var x=null,f=null;"
                + "if(el.closest){x=el.closest('.rss-inline-close');f=el.closest('.rss-inline-full');}"
                + "if(x){ev.preventDefault();ev.stopPropagation();var c1=x.parentNode;var k1=cardOf(c1);if(k1)stop(k1);return;}"
                + "if(f){ev.preventDefault();ev.stopPropagation();var k2=cardOf(f.parentNode);"
                + "if(k2){var b0=window.RssReader||window.RssScrollBridge;"
                + "if(b0&&b0.playVideo)b0.playVideo(k2.getAttribute('data-rss-video')||'',k2.getAttribute('data-rss-poster')||'',k2.getAttribute('data-rss-label')||'\\u89c6\\u9891',k2.getAttribute('data-rss-kind')||'direct');}return;}"
                + "var card=cardOf(el);"
                + "if(card){"
                + "if(has(card,'rss-video-active'))return;"
                + "if(card.getAttribute('data-rss-resolving'))return;"
                + "ev.preventDefault();ev.stopPropagation();"
                + "if(play(card))return;"
                + "var b=window.RssReader||window.RssScrollBridge;"
                + "if(b&&b.playVideo)b.playVideo(card.getAttribute('data-rss-video')||'',card.getAttribute('data-rss-poster')||'',card.getAttribute('data-rss-label')||'\\u89c6\\u9891',card.getAttribute('data-rss-kind')||'direct');"
                + "}else if(el.closest){"
                + "var a=el.closest('a[href]');"
                + "if(a){var au=a.getAttribute('href')||'';"
                + "if(/^https?:\\/\\//i.test(au)&&(emb(au)||isGcores(au))){"
                + "ev.preventDefault();ev.stopPropagation();"
                + "var c=document.createElement('div');c.className='rss-video';"
                + "c.setAttribute('data-rss-video',au);c.setAttribute('data-rss-kind','page');"
                + "c.setAttribute('data-rss-label',isGcores(au)?'\\u673a\\u6838\\u89c6\\u9891':'\\u89c6\\u9891');"
                + "var pim=a.querySelector('img');if(pim&&pim.getAttribute('src'))c.setAttribute('data-rss-poster',pim.getAttribute('src'));"
                + "var par=a.parentNode;if(!par)return;par.replaceChild(c,a);"
                + "if(play(c))return;par.replaceChild(a,c);}"
                + "}}"
                + "}catch(e){}},true);"
                + "}catch(e){}})();";
    }
}