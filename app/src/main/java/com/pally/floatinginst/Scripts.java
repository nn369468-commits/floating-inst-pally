package com.pally.floatinginst;

/** Every piece of JavaScript the browser injects or evaluates, in one place. */
final class Scripts {
    private Scripts() {}

    static final String EXT_PATTERN =
            "\\.(apk|apks|xapk|zip|rar|7z|pdf|mp4|mkv|avi|mov|webm|mp3|m4a|wav|ogg|doc|docx|xls|xlsx|ppt|pptx|epub|exe|iso|tar|gz|tgz|obb)([?#]|$)";

    static final String AD_PATTERN =
            "(doubleclick\\.net|googlesyndication\\.com|googleadservices\\.com|adservice\\.google"
                    + "|googletagservices\\.com|googletagmanager\\.com|2mdn\\.net|popads\\.net|propellerads\\.com"
                    + "|adcash\\.com|mgid\\.com|outbrain\\.com|taboola\\.com|criteo\\.|adnxs\\.com|zedo\\.com"
                    + "|adsterra|hilltopads|popcash|exoclick|juicyads|adform\\.net|adsrvr\\.org|pubmatic\\.com"
                    + "|rubiconproject\\.com|openx\\.net|clickadu)";

    /**
     * Normal ad-block mode: blocks window.open popups to ad hosts (and popups fired without a user
     * tap), and turns any window.open or plain link pointing at a file into a download hand-off.
     * It exposes window.PallyJs (download + blocked) to the page.
     */
    static final String SHIELD = "(function(){try{"
            + "if(window.__ps)return;window.__ps=1;"
            + "var FR=/" + EXT_PATTERN + "/i;var AR=/" + AD_PATTERN + "/i;"
            + "function send(u){try{if(window.PallyJs&&window.PallyJs.download)window.PallyJs.download(String(u));}catch(e){}}"
            + "function blk(u){try{if(window.PallyJs&&window.PallyJs.blocked)window.PallyJs.blocked(String(u||''));}catch(e){}}"
            + "var o=window.open;"
            + "window.open=function(u){try{var s=(u==null?'':String(u));"
            + "if(s&&FR.test(s)){send(s);return null;}"
            + "var act=true;try{act=navigator.userActivation?navigator.userActivation.isActive:true;}catch(e){}"
            + "if((s&&AR.test(s))||!act){blk(s);return null;}"
            + "}catch(e){}return o.apply(window,arguments);};"
            + "document.addEventListener('click',function(ev){try{"
            + "var el=ev.target;while(el&&el.tagName&&el.tagName!=='A'&&el.tagName!=='AREA'){el=el.parentNode;}"
            + "if(!el||!el.getAttribute)return;"
            + "var h=el.getAttribute('href')||el.getAttribute('data-href')||el.getAttribute('data-url')||el.getAttribute('data-download')||'';"
            + "if(!h||h.indexOf('javascript:')===0||h.charAt(0)==='#')return;"
            + "if(FR.test(h)){var a=h;try{a=new URL(h,location.href).href;}catch(e){}"
            + "ev.preventDefault();ev.stopPropagation();send(a);}"
            + "}catch(e){}},true);"
            + "}catch(e){}})();";

    /** Stealth mode: no scripts rewritten, no globals — only hides "disable your adblock" banners. */
    static final String STEALTH_CLEAN = "(function(){try{"
            + "var t=(document.body&&document.body.innerText)||'';"
            + "var re=/(ad ?block(er)?|adblock|مانع الإعلانات|حاجب الإعلانات|حجب الإعلانات)/i;"
            + "if(!re.test(t))return;"
            + "var els=document.querySelectorAll('div,p,span,section,aside');"
            + "for(var i=0;i<els.length&&i<600;i++){var e=els[i];var s=(e.innerText||'');"
            + "if(s.length>0&&s.length<200&&re.test(s)&&/(disable|turn off|whitelist|allow|يرجى|قم بإيقاف|عطل|أوقف|اسمح)/i.test(s)){e.style.display='none';}}"
            + "}catch(e){}})();";

    /**
     * Scans the page for the real file link — href/data-* attributes, onclick and script strings —
     * and reports the page text so the gateway heuristics can run in Java. Returns a JSON string.
     */
    static final String SCAN = "(function(){try{"
            + "var FR=/" + EXT_PATTERN + "/i;"
            + "var out={u:location.href,t:document.title||'',x:((document.body&&document.body.innerText)||'').slice(0,5000),c:[],m:''};"
            + "function add(u,s,l){try{if(!u)return;u=String(u).trim();"
            + "if(!u||u.indexOf('javascript:')===0||u.charAt(0)==='#')return;"
            + "try{u=new URL(u,location.href).href;}catch(e){}"
            + "if(!/^https?:/i.test(u))return;if(!FR.test(u))return;"
            + "for(var i=0;i<out.c.length;i++){if(out.c[i].u===u){if(l&&!out.c[i].l)out.c[i].l=String(l).slice(0,80);return;}}"
            + "if(out.c.length<40)out.c.push({u:u,s:s,l:String(l||'').slice(0,80)});}catch(e){}}"
            + "var els=document.querySelectorAll('a[href],area[href],[data-href],[data-url],[data-download],[data-src],[data-file],[onclick]');"
            + "for(var i=0;i<els.length&&i<2000;i++){var e=els[i];"
            + "var l=e.innerText||e.getAttribute('title')||e.getAttribute('aria-label')||'';"
            + "add(e.getAttribute('href'),'href',l);add(e.getAttribute('data-href'),'data',l);"
            + "add(e.getAttribute('data-url'),'data',l);add(e.getAttribute('data-download'),'data',l);"
            + "add(e.getAttribute('data-src'),'data',l);add(e.getAttribute('data-file'),'data',l);"
            + "var oc=e.getAttribute('onclick')||'';"
            + "var m=oc.match(/['\"](https?:[^'\"]+)['\"]/g)||[];"
            + "for(var k=0;k<m.length;k++)add(m[k].slice(1,-1),'onclick',l);"
            + "var m2=oc.match(/['\"](\\/[^'\"]+)['\"]/g)||[];"
            + "for(var k=0;k<m2.length;k++)add(m2[k].slice(1,-1),'onclick',l);}"
            + "try{var sc=document.querySelectorAll('script');"
            + "for(var i=0;i<sc.length&&i<60;i++){var tx=(sc[i].textContent||'');if(tx.length>120000)tx=tx.slice(0,120000);"
            + "var re=/[\"'](https?:\\/\\/[^\"'\\\\\\s<>]+|\\/[^\"'\\\\\\s<>]*)[\"']/g,mm;"
            + "while((mm=re.exec(tx))!==null){if(FR.test(mm[1]))add(mm[1],'script','');}}}catch(e){}"
            + "var mr=document.querySelector('meta[http-equiv=\"refresh\" i]');"
            + "if(mr){var c=mr.getAttribute('content')||'';var uu=c.match(/url\\s*=\\s*['\"]?([^'\";]+)/i);if(uu)out.m=uu[1];}"
            + "return JSON.stringify(out);}catch(e){return '{}';}})()";

    /** Presses the page's download / skip button (the "tap the download button again" loop). */
    static final String CLICK = "(function(){try{"
            + "var re=/(تحميل|تنزيل|download|تخطي|تخطى|skip)/i;"
            + "var best=null,bestScore=-1;"
            + "var els=document.querySelectorAll('a,button,[role=button],[onclick],input[type=button],input[type=submit],div,span');"
            + "for(var i=0;i<els.length&&i<1500;i++){var e=els[i];"
            + "if(!(e.offsetWidth||e.offsetHeight))continue;"
            + "var t=(e.innerText||e.value||e.getAttribute('title')||e.getAttribute('aria-label')||'').trim();"
            + "if(!t||t.length>40||!re.test(t))continue;"
            + "var sc=10;if(/تحميل|تنزيل|download/i.test(t))sc+=5;if(/skip|تخطي|تخطى/i.test(t))sc-=2;"
            + "if(e.tagName==='A'||e.tagName==='BUTTON'||e.getAttribute('onclick'))sc+=3;"
            + "if(/^\s*(تحميل|download)\s*$/i.test(t))sc+=5;"
            + "if(sc>bestScore){bestScore=sc;best=e;}}"
            + "if(best){best.click();return bestScore;}return 0;}catch(e){return -1;}})()";
}
