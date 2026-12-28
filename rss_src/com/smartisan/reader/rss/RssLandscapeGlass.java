package com.smartisan.reader.rss;

/**
 * v7.2aa: real-time frosted-glass runtime rendered inside the landscape article page.
 *
 * <p>The AI summary panel itself is a native bottom-docked sheet whose background only draws the
 * milky veil / sheen / rim when the live layer is active. The blurred backdrop is a duplicated
 * clone of the article DOM positioned behind the panel in a fixed, rounded clip window, blurred by
 * the WebView compositor with CSS {@code filter: blur(...)} (widely supported, unlike the flaky
 * {@code backdrop-filter} on some tablet WebViews). The clone is translated in a rAF loop by the
 * document scroll offset (unpaged) or by the pager's live CSS transform (paged fullscreen), so the
 * frosted background follows scrolling and page drags natively at 60fps — no snapshot capture, no
 * stale/mirrored tiles, no per-frame JS bridge calls while live.</p>
 *
 * <p>Native coordinates (panel rect, corner radius, blur sigma, WebView physical width) are passed
 * in physical pixels; the runtime converts them to CSS px with the measured WebView viewport
 * ratio, matching the earlier page-indicator conversion. Only show/hide/ready transitions cross
 * the bridge; while the live layer is hidden the legacy native snapshot fallback is used (old
 * WebViews without CSS filter support, panel animations, fullscreen scene transitions).</p>
 */
final class RssLandscapeGlass {

    private RssLandscapeGlass() {
    }

    private static final String[] LINES = {
            "(function(){",
            "try{if(window.__rssLandGlass&&window.__rssLandGlass.destroy)window.__rssLandGlass.destroy();}catch(e){}",
            "var ST={outer:null,blur:null,doc:null,holder:null,wrap:null,content:null,visible:false,ready:false,ticking:false,gen:0,lastYp:-1,lastXp:0,lastScrollY:-1,lastX:-1,lastW:-1,lastH:-1,lastPaged:null,cssPerPx:0.01,geoM:0,obs:null,rebuildTimer:null};",
            "var initTries=0;",
            "window.__rssLandGlassLive=false;",
            "window.__rssWebW=window.__rssWebW||0;",
            "function raf(fn){if(window.requestAnimationFrame)requestAnimationFrame(fn);else setTimeout(fn,16);}",
            "function cssW(){var w=window.innerWidth||0;if(!w&&document.documentElement)w=document.documentElement.clientWidth||0;return w;}",
            "function cssH(){var h=window.innerHeight||0;if(!h&&document.documentElement)h=document.documentElement.clientHeight||0;return h;}",
            "function curScrollY(){return window.scrollY||window.pageYOffset||0;}",
            "function curPagerX(){try{if(window.__rssPager&&window.__rssPager.curX)return window.__rssPager.curX()||0;}catch(e){}return 0;}",
            "function physScale(){var cw=cssW();return (window.__rssWebW>0&&cw>0)?(window.__rssWebW/cw):(window.devicePixelRatio||1);}",
            "function pageBg(){try{var b=getComputedStyle(document.body).backgroundColor;if(b&&b!=='transparent'&&b!=='rgba(0, 0, 0, 0)')return b;var h=getComputedStyle(document.documentElement).backgroundColor;if(h&&h!=='transparent'&&h!=='rgba(0, 0, 0, 0)')return h;}catch(e){}var c=(document.body&&document.body.className)||'';return c.indexOf('night')>=0?'rgb(27,27,27)':'rgb(255,255,255)';}",
            "function sendEvent(evt){try{if(window.RssReader&&window.RssReader.onGlassEvent)window.RssReader.onGlassEvent(evt,curScrollY()*physScale(),curPagerX()*physScale());}catch(e){}}",
            "function supportsFilter(){try{var st=document.createElement('div').style;if(typeof st.filter!=='undefined')return true;if(typeof st.webkitFilter!=='undefined')return true;if(window.CSS&&CSS.supports)return CSS.supports('filter','blur(1px)')||CSS.supports('-webkit-filter','blur(1px)');}catch(e){}return false;}",
            "function injectStyle(){if(document.getElementById('rss-land-glass-style'))return;var st=document.createElement('style');st.id='rss-land-glass-style';st.textContent='#rss-land-glass{position:fixed;display:none;overflow:hidden;pointer-events:none;z-index:2147482000;left:0;top:0;width:0;height:0;background:transparent;transform:translateZ(0);-webkit-transform:translateZ(0);isolation:isolate;}#rss-land-glass-blur{position:fixed;left:0;top:0;width:10px;height:10px;overflow:hidden;pointer-events:none;filter:blur(14px);-webkit-filter:blur(14px);will-change:transform;transform:translateZ(0);-webkit-transform:translateZ(0);}#rss-land-glass-holder{margin:0;padding:0;pointer-events:none;}#rss-land-glass-doc{position:absolute;left:0;top:0;width:100%;pointer-events:none;will-change:transform;}#rss-land-glass-doc *{pointer-events:none !important;}';try{(document.head||document.documentElement).appendChild(st);}catch(e){}}",
            "function ensureDom(){if(ST.outer&&ST.outer.parentNode)return true;if(!document.querySelector('.rss-wrapper'))return false;var outer=document.createElement('div');outer.id='rss-land-glass';outer.setAttribute('aria-hidden','true');var blur=document.createElement('div');blur.id='rss-land-glass-blur';var doc=document.createElement('div');doc.id='rss-land-glass-doc';blur.appendChild(doc);outer.appendChild(blur);var parent=document.body||document.documentElement;parent.appendChild(outer);ST.outer=outer;ST.blur=blur;ST.doc=doc;return true;}",
            "function copyBodyStyles(el){try{var cs=getComputedStyle(document.body);var props=['fontFamily','fontSize','fontWeight','fontStyle','fontVariant','lineHeight','letterSpacing','wordSpacing','color','textAlign','textIndent','textTransform','whiteSpace','direction'];for(var i=0;i<props.length;i++){var v=cs[props[i]];if(v)el.style[props[i]]=v;}el.style.margin='0';el.style.padding='0';el.style.border='0';}catch(e){}}",
            "function sanitize(root){try{var junk=root.querySelectorAll('script,iframe,video,audio,canvas,object,embed,noscript,link');for(var j=junk.length-1;j>=0;j--){if(junk[j].parentNode)junk[j].parentNode.removeChild(junk[j]);}var ids=root.querySelectorAll('[id]');for(var k=0;k<ids.length;k++){ids[k].removeAttribute('id');}var f=root.querySelectorAll('a,button,input,select,textarea');for(var n=0;n<f.length;n++){f[n].setAttribute('tabindex','-1');}}catch(e){}}",
            "function buildClone(){var src=document.querySelector('.rss-wrapper');if(!src||!ST.doc)return false;var holder=document.createElement('div');holder.id='rss-land-glass-holder';try{holder.className=document.body.className||'';}catch(e){}copyBodyStyles(holder);var wrap=src.cloneNode(true);sanitize(wrap);holder.appendChild(wrap);ST.doc.innerHTML='';ST.doc.appendChild(holder);ST.holder=holder;ST.wrap=wrap;ST.content=wrap.querySelector('.content');if(ST.content){ST.content.style.transition='none';ST.content.style.webkitTransition='none';}ST.lastScrollY=-1;ST.lastX=-1;ST.lastPaged=null;return true;}",
            "function applyDocMetrics(){if(!ST.holder)return;var w=cssW(),h=cssH(),paged=!!(window.__rssPager);if(w>0)ST.holder.style.width=w+'px';if(paged){ST.holder.style.height=h+'px';ST.holder.style.minHeight=h+'px';}else{ST.holder.style.height='auto';ST.holder.style.minHeight='0';}var bg=pageBg();ST.holder.style.background=bg;if(ST.outer)ST.outer.style.background=bg;if(ST.blur)ST.blur.style.background=bg;if(ST.content){ST.content.style.transition='none';}}",
            "function syncFrame(force){if(!ST.doc)return;var y=curScrollY(),x=curPagerX();var hasPager=!!(window.__rssPager&&window.__rssPager.curX);var w=cssW(),h=cssH();var modeChanged=false;if(force||w!==ST.lastW||h!==ST.lastH||hasPager!==ST.lastPaged){modeChanged=(hasPager!==ST.lastPaged);ST.lastW=w;ST.lastH=h;ST.lastPaged=hasPager;applyDocMetrics();}if(force||Math.abs(y-ST.lastScrollY)>0.01||modeChanged){ST.lastScrollY=y;ST.doc.style.transform='translate3d(0,'+(-y)+'px,0)';}if(force||Math.abs(x-ST.lastX)>0.01||modeChanged){ST.lastX=x;if(!ST.content&&ST.wrap)ST.content=ST.wrap.querySelector('.content');if(ST.content){if(hasPager)ST.content.style.transform='translate3d('+x+'px,0,0)';else ST.content.style.transform='';}}}",
            "function show(lPx,tPx,wPx,hPx,radPx,blurPx,webPx){if(!ensureDom())return;if(!ST.wrap){if(!buildClone())return;}var cw=cssW();var r=(webPx>0&&cw>0)?(cw/webPx):(1/(window.devicePixelRatio||1));ST.cssPerPx=r;if(webPx>0)window.__rssWebW=webPx;var L=lPx*r,T=tPx*r,W=wPx*r,Hh=hPx*r,R=radPx*r,Bl=blurPx*r;if(!(Bl>=1))Bl=14;var M=Math.ceil(Bl*3.2);var o=ST.outer,b=ST.blur;o.style.left=L+'px';o.style.top=T+'px';o.style.width=W+'px';o.style.height=Hh+'px';o.style.borderRadius=R+'px '+R+'px 0px 0px';o.style.display='block';o.style.transition='none';b.style.transition='none';b.style.width=(cw+2*M)+'px';b.style.height=(cssH()+2*M)+'px';b.style.transform='translate3d('+(-M-L)+'px,'+(-M-T)+'px,0)';var flt='blur('+Bl+'px)';b.style.webkitFilter=flt;b.style.filter=flt;ST.doc.style.left=M+'px';ST.doc.style.top=M+'px';ST.geoM=M;ST.visible=true;window.__rssLandGlassLive=true;syncFrame(true);var g=++ST.gen;raf(function(){raf(function(){if(g===ST.gen&&ST.visible)sendEvent('live');});});}",
            "function place(lPx,tPx,wPx,hPx,radPx,blurPx,webPx){if(!ST.outer||!ST.visible)return false;var cw=cssW(),ch=cssH();var r=(webPx>0&&cw>0)?(cw/webPx):(ST.cssPerPx||(1/(window.devicePixelRatio||1)));ST.cssPerPx=r;if(webPx>0)window.__rssWebW=webPx;var L=lPx*r,T=tPx*r,W=wPx*r,Hh=hPx*r,R=radPx*r,Bl=blurPx*r;if(!(Bl>=1))Bl=14;var M=Math.ceil(Bl*3.2);var o=ST.outer,b=ST.blur;if(o.style.left===L+'px'&&o.style.top===T+'px'&&o.style.width===W+'px'&&o.style.height===Hh+'px')return true;if(o.style.transition&&o.style.transition!=='none'){o.style.transition='none';b.style.transition='none';}ST.geoM=M;o.style.left=L+'px';o.style.top=T+'px';o.style.width=W+'px';o.style.height=Hh+'px';o.style.borderRadius=R+'px '+R+'px 0px 0px';b.style.width=(cw+2*M)+'px';b.style.height=(ch+2*M)+'px';b.style.transform='translate3d('+(-M-L)+'px,'+(-M-T)+'px,0)';var flt='blur('+Bl+'px)';b.style.webkitFilter=flt;b.style.filter=flt;ST.doc.style.left=M+'px';ST.doc.style.top=M+'px';return true;}",
            "function animRect(dHpx,durMs,ease){try{if(!ST.outer||!ST.blur||!ST.visible)return false;var cw=cssW(),ch=cssH();var r=ST.cssPerPx||((window.__rssWebW>0&&cw>0)?(window.__rssWebW/cw):(window.devicePixelRatio||1));var dH=dHpx*r;var o=ST.outer,b=ST.blur;var cur=o.getBoundingClientRect();var curT=cur.top,curH=cur.height,curL=cur.left;var newT=curT-dH,newH=curH+dH;if(newH<1)newH=1;if(newT<0)newT=0;var M=ST.geoM||Math.ceil(14*2*3.2);o.style.transition='top '+durMs+'ms '+ease+',height '+durMs+'ms '+ease;b.style.transition='transform '+durMs+'ms '+ease;o.style.top=newT+'px';o.style.height=newH+'px';b.style.width=(cw+2*M)+'px';b.style.height=(ch+2*M)+'px';b.style.transform='translate3d('+(-M-curL)+'px,'+(-M-newT)+'px,0)';return true;}catch(e){return false;}}",
            "function hide(){ST.visible=false;window.__rssLandGlassLive=false;if(ST.outer)ST.outer.style.display='none';ST.lastYp=-1;var g=++ST.gen;raf(function(){raf(function(){if(g===ST.gen&&!ST.visible)sendEvent('hidden');});});}",
            "function tick(){try{if(ST.visible)syncFrame(false);if(!window.__rssLandGlassLive){var s=physScale();var yp=curScrollY()*s;var xp=curPagerX()*s;if(Math.abs(yp-ST.lastYp)>=1||Math.abs(xp-ST.lastXp)>=1){ST.lastYp=yp;ST.lastXp=xp;try{if(window.RssReader&&window.RssReader.onGlassScroll)window.RssReader.onGlassScroll(yp,xp);}catch(e){}}}}catch(e){}raf(tick);}",
            "function startTick(){if(ST.ticking)return;ST.ticking=true;tick();}",
            "function watch(){try{var root=document.querySelector('.rss-wrapper .content');if(!root||!window.MutationObserver)return;if(ST.obs)ST.obs.disconnect();ST.obs=new MutationObserver(function(muts){var rel=false;if(muts){for(var i=0;i<muts.length;i++){var m=muts[i];if(m.type==='attributes'&&m.target===root&&(m.attributeName==='style'||m.attributeName==='class'))continue;rel=true;break;}}if(!rel)return;if(ST.rebuildTimer)clearTimeout(ST.rebuildTimer);ST.rebuildTimer=setTimeout(function(){try{if(buildClone()){applyDocMetrics();syncFrame(true);}}catch(e){}},160);});ST.obs.observe(root,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['src','style','class']});}catch(e){}}",
            "function init(){injectStyle();if(!supportsFilter()){sendEvent('unsupported');startTick();return;}var ok=false;try{ok=ensureDom()&&buildClone();if(ok){applyDocMetrics();watch();}}catch(e){ok=false;}if(!ok){if(++initTries<30){setTimeout(init,90);}return;}ST.ready=true;startTick();sendEvent('ready');}",
            "window.__rssLandGlassShow=show;",
            "window.__rssLandGlassPlace=place;",
            "window.__rssLandGlassAnim=animRect;",
            "window.__rssLandGlassHide=hide;",
            "window.__rssLandGlassRefresh=function(){try{if(ST.visible)syncFrame(true);}catch(e){}};",
            "window.__rssLandGlassRebuild=function(){try{if(buildClone()){applyDocMetrics();syncFrame(true);}}catch(e){}};",
            "window.__rssLandGlass={destroy:function(){try{if(ST.obs)ST.obs.disconnect();if(ST.rebuildTimer)clearTimeout(ST.rebuildTimer);if(ST.outer&&ST.outer.parentNode)ST.outer.parentNode.removeChild(ST.outer);}catch(e){}ST.outer=null;ST.blur=null;ST.doc=null;ST.holder=null;ST.wrap=null;ST.content=null;ST.visible=false;window.__rssLandGlassLive=false;}};",
            "setTimeout(init,30);",
            "})();"
    };

    static String runtimeJs() {
        StringBuilder sb = new StringBuilder(8192);
        for (String line : LINES) sb.append(line).append('\n');
        return sb.toString();
    }
}
