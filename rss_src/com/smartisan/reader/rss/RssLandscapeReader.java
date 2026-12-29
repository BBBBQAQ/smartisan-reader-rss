package com.smartisan.reader.rss;

/**
 * v7.2c: fullscreen paged-reading script for the landscape article pane.
 *
 * Injected into the detail WebView when the pane enters fullscreen. It turns the article
 * into a horizontally paged book spread: the viewport shows two columns (a left and a right
 * page), the title and source line sit flush left across the top, and the rest of the
 * article flows into further spreads to the right. Swiping left advances to the next
 * spread, swiping right goes back; a plain tap is reported to the native side through the
 * {@code RssReader} JavaScript bridge so the top bar can be shown / hidden.
 *
 * {@link #UNPAGED_JS} removes the stylesheet, the page indicator and all listeners again
 * when fullscreen is left, restoring the ordinary scrolling article view.
 */
final class RssLandscapeReader {

    private RssLandscapeReader() {
    }

    static final String UNPAGED_JS =
            "(function(){try{if(window.__rssPager&&window.__rssPager.destroy){window.__rssPager.destroy();}}catch(e){}})();";

    private static final String[] PAGED_LINES = {
            "(function(){",
            "try{",
            "if(window.__rssPager){window.__rssPager.relayout();return;}",
            "var PADX=34,PADT=76,PADB=46,GAP=52;",
            "var content=document.querySelector('.rss-wrapper .content');",
            "if(!content){return;}",
            "var st=document.createElement('style');st.id='rss-paged-style';(document.head||document.documentElement).appendChild(st);",
            "var ind=document.createElement('div');ind.id='rss-page-ind';(document.body||document.documentElement).appendChild(ind);",
            "var W=0,H=0,colW=200,STEP=0,pages=1,page=0,offX=0,transUntil=0;",
            "var dragging=false,sx=0,sy=0,dx=0,t0=0,horiz=false,moved=false,vert=false;",
            "function cssText(){var navB=Math.round(window.__rssBottomInset||0);",
            "return 'html,body{height:100%!important;margin:0!important;padding:0!important;overflow:hidden!important;}'",
            "+'.rss-wrapper{height:100%!important;max-width:none!important;margin:0!important;padding:0!important;overflow:hidden!important;box-sizing:border-box!important;background:transparent!important;}'",
            "+'.rss-wrapper .footer{display:none!important;}'",
            "+'.rss-wrapper .content{height:100%!important;width:100%!important;max-width:none!important;margin:0!important;box-sizing:border-box!important;'",
            "+'padding:'+PADT+'px '+PADX+'px '+(PADB+navB)+'px '+PADX+'px!important;'",
            "+'column-width:'+colW+'px!important;-webkit-column-width:'+colW+'px!important;'",
            "+'column-gap:'+GAP+'px!important;-webkit-column-gap:'+GAP+'px!important;'",
            "+'column-fill:auto!important;-webkit-column-fill:auto!important;'",
            "+'column-rule:0!important;-webkit-column-rule:0!important;'",
            "+'transition:transform .3s cubic-bezier(.2,.7,.2,1);will-change:transform;}'",
            "+'.rss-wrapper .content .rss-title{text-align:left!important;margin:0 0 10px!important;padding:0!important;}'",
            "+'.rss-wrapper .content .rss-author{text-align:left!important;margin:0 0 14px!important;}'",
            "+'.rss-wrapper .content img,.rss-wrapper .content figure,.rss-wrapper .content pre,.rss-wrapper .content blockquote,.rss-wrapper .content table{break-inside:avoid!important;-webkit-column-break-inside:avoid!important;}'",
            "+'.rss-wrapper .content h2,.rss-wrapper .content h3{break-after:avoid!important;}'",
            "+'.rss-wrapper .content img{max-height:48vh!important;width:auto!important;height:auto!important;max-width:100%!important;display:block!important;margin:8px auto!important;}'",
            // v7.2au: the cover image must NOT keep width:100% in the paged view. WebView 124 fails to
            // paint border-radius on a replaced element whose width:100% is shrunk by max-height, so
            // the cover rendered with square corners in landscape (and again after rotating back to
            // landscape). width:auto yields the same on-screen size for large covers (height-limited
            // by 48vh) and keeps the 12px rounded corners.
            "+'.rss-wrapper .content figure.rss-cover img{width:auto!important;max-width:100%!important;height:auto!important;max-height:48vh!important;display:block!important;margin:8px auto!important;border-radius:12px!important;}'",
            "+'#rss-page-ind{position:fixed;left:0;right:0;bottom:'+(12+navB)+'px;text-align:center;font:12px/1.4 sans-serif;letter-spacing:.1em;color:rgba(128,128,128,.72);pointer-events:none;z-index:2147483647;}';",
            "}",
            "function apply(anim){",
            "content.style.transition=anim?'transform .3s cubic-bezier(.2,.7,.2,1)':'none';",
            "transUntil=anim?(Date.now()+340):0;",
            "content.style.transform='translate3d('+(-page*STEP)+'px,0,0)';",
            "}",
            "function updateInd(){ind.textContent=(page+1)+' / '+pages;try{if(window.RssReader&&window.RssReader.onPagerPage)window.RssReader.onPagerPage(page+1,pages);}catch(e){}}",
            "function countColumns(){",
            "var maxR=0;",
            "var kids=content.children;",
            "for(var i=0;i<kids.length;i++){",
            "var r=kids[i].getBoundingClientRect();",
            "if(r.width>0||r.height>0){if(r.right>maxR)maxR=r.right;}",
            "}",
            "var sw=content.scrollWidth;",
            "if(sw>maxR)maxR=sw;",
            "var inner=maxR-PADX;",
            "if(inner<=0)return 1;",
            "return Math.max(1,Math.round((inner+GAP)/(colW+GAP)));",
            "}",
            "function measure(){",
            "W=window.innerWidth;H=window.innerHeight;",
            "if(W<=0||H<=0)return;",
            "try{window.scrollTo(0,0);}catch(e){}",
            "colW=Math.max(120,Math.floor((W-2*PADX-GAP)/2));",
            "STEP=2*(colW+GAP);",
            "st.textContent=cssText();",
            "content.style.transition='none';",
            "content.style.transform='translate3d(0,0,0)';",
            "void content.offsetWidth;",
            "var cols=countColumns();",
            "pages=Math.max(1,Math.ceil(cols/2));",
            "if(page>pages-1)page=pages-1;",
            "if(page<0)page=0;",
            "apply(false);",
            "updateInd();",
            "}",
            "function onStart(e){",
            "if(e.touches.length!==1)return;",
            "dragging=true;horiz=false;moved=false;vert=false;",
            "sx=e.touches[0].clientX;sy=e.touches[0].clientY;dx=0;t0=Date.now();",
            "}",
            "function onMove(e){",
            "if(!dragging)return;",
            "var t=e.touches[0];var mx=t.clientX-sx;var my=t.clientY-sy;",
            "if(!horiz&&!vert){",
            "if(Math.abs(mx)>6&&Math.abs(mx)>Math.abs(my)){horiz=true;}",
            "else if(Math.abs(my)>10){vert=true;dragging=false;return;}",
            "}",
            "if(horiz){",
            "if(e.cancelable)e.preventDefault();",
            "dx=mx;moved=true;",
            "var base=-page*STEP;",
            "var off=base+dx;",
            "if((page===0&&dx>0)||(page>=pages-1&&dx<0)){off=base+dx*0.3;}",
            "content.style.transition='none';",
            "transUntil=0;",
            "offX=off;",
            "content.style.transform='translate3d('+off+'px,0,0)';",
            "}",
            "}",
            "function onEnd(e){",
            "if(!dragging)return;",
            "dragging=false;",
            "var dt=Math.max(1,Date.now()-t0);",
            "if(!horiz){",
            "if(!moved&&Math.abs(dx)<8&&dt<500){",
            // v7.2aw: a tap on a video card opens the player; do not also toggle the menu
            "var vt=e&&e.target;if(vt&&vt.closest&&vt.closest('.rss-video')){dx=0;moved=false;horiz=false;return;}",
            "try{if(window.RssReader&&window.RssReader.onTap)window.RssReader.onTap();}catch(err){}",
            "}",
            "return;",
            "}",
            "var vel=Math.abs(dx)/dt;",
            "if((dx<-STEP*0.12||(vel>0.45&&dx<-24))&&page<pages-1){page++;}",
            "else if((dx>STEP*0.12||(vel>0.45&&dx>24))&&page>0){page--;}",
            "apply(true);",
            "updateInd();",
            "dx=0;moved=false;horiz=false;",
            "}",
            "function onCancel(){",
            "if(!dragging)return;",
            "dragging=false;",
            "if(horiz){apply(true);}",
            "dx=0;moved=false;horiz=false;",
            "}",
            "document.addEventListener('touchstart',onStart,{passive:true});",
            "document.addEventListener('touchmove',onMove,{passive:false});",
            "document.addEventListener('touchend',onEnd,{passive:true});",
            "document.addEventListener('touchcancel',onCancel,{passive:true});",
            "var rz=0;",
            "window.addEventListener('resize',function(){clearTimeout(rz);rz=setTimeout(function(){measure();},80);});",
            "window.__rssPager={",
            "cur:function(){return page;},",
            "pages:function(){return pages;},",
            "curX:function(){try{if(transUntil>Date.now()){var st=getComputedStyle(content).transform;if(st&&st!=='none'){var m3=st.indexOf('matrix3d');if(m3===0)return parseFloat(st.substring(9,st.length-1).split(',')[12])||0;var m=st.indexOf('matrix(');if(m===0)return parseFloat(st.substring(7,st.length-1).split(',')[4])||0;}}}catch(e){}try{if(dragging)return offX;}catch(e){}return -page*STEP;},",
            "relayout:function(){measure();},",
            "go:function(p){if(p<0)p=0;if(p>pages-1)p=pages-1;page=p;apply(true);updateInd();},",
            "next:function(){this.go(page+1);},",
            "prev:function(){this.go(page-1);},",
            "destroy:function(){",
            "try{",
            "document.removeEventListener('touchstart',onStart,{passive:true});",
            "document.removeEventListener('touchmove',onMove,{passive:false});",
            "document.removeEventListener('touchend',onEnd,{passive:true});",
            "document.removeEventListener('touchcancel',onCancel,{passive:true});",
            "}catch(err){}",
            "if(st&&st.parentNode)st.parentNode.removeChild(st);",
            "if(ind&&ind.parentNode)ind.parentNode.removeChild(ind);",
            "content.style.transition='';content.style.transform='';",
            "window.__rssPager=null;",
            "}",
            "};",
            "measure();",
            "setTimeout(measure,120);",
            "setTimeout(measure,400);",
            "}catch(e){}",
            "})();"
    };

    static String pagedJs() {
        StringBuilder sb = new StringBuilder(4096);
        for (String line : PAGED_LINES) sb.append(line);
        return sb.toString();
    }
}
