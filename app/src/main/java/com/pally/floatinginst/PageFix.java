package com.pally.floatinginst;

/** JS shim that makes date/time inputs and select menus usable inside the floating WebView. */
final class PageFix {

    private PageFix() {}

    static final String JS = """
            (function(){
              if (window.__instFixOn) return; window.__instFixOn = true;
              function fixDates(){
                var list = document.querySelectorAll('input[type=date],input[type=datetime-local],input[type=time],input[type=month],input[type=week]');
                for (var i = 0; i < list.length; i++) {
                  var el = list[i];
                  if (el.getAttribute('data-inst-done')) continue;
                  el.setAttribute('data-inst-done', '1');
                  try {
                    var t = document.createElement('input');
                    t.type = 'text';
                    t.value = el.value || '';
                    t.placeholder = el.getAttribute('placeholder') || el.type;
                    t.className = el.className;
                    if (el.getAttribute('style')) t.setAttribute('style', el.getAttribute('style'));
                    t.setAttribute('data-inst-kind', el.type);
                    el.style.display = 'none';
                    el.parentNode.insertBefore(t, el);
                    var sync = function(){
                      try {
                        el.value = t.value;
                        el.dispatchEvent(new Event('input', {bubbles:true}));
                        el.dispatchEvent(new Event('change', {bubbles:true}));
                      } catch (e) {}
                    };
                    t.addEventListener('input', sync);
                    t.addEventListener('change', sync);
                  } catch (e) {}
                }
              }
              function fixSelects(){
                var sels = document.querySelectorAll('select:not([data-inst-done])');
                for (var i = 0; i < sels.length; i++) {
                  var s = sels[i];
                  s.setAttribute('data-inst-done', '1');
                  s.addEventListener('click', function(e){
                    var el = e.currentTarget;
                    if (!el || el.size >= 2) return;
                    el.size = Math.min(Math.max(el.options.length, 2), 8);
                    var close = function(){
                      el.size = 0;
                      el.removeEventListener('change', close);
                      el.removeEventListener('blur', close);
                    };
                    el.addEventListener('change', close);
                    el.addEventListener('blur', close);
                  }, true);
                  s.addEventListener('change', function(e){
                    try { e.currentTarget.dispatchEvent(new Event('input', {bubbles:true})); } catch (err) {}
                  });
                }
              }
              function run(){ try { fixDates(); fixSelects(); } catch (e) {} }
              if (document.readyState !== 'loading') run(); else document.addEventListener('DOMContentLoaded', run);
              window.addEventListener('load', run);
              try {
                var timer = null;
                var mo = new MutationObserver(function(){
                  if (timer) return;
                  timer = setTimeout(function(){ timer = null; run(); }, 400);
                });
                mo.observe(document.documentElement, {childList:true, subtree:true});
              } catch (e) {}
            })();
            """;
}
