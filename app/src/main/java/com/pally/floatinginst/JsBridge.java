package com.pally.floatinginst;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;

/**
 * The only bridge a page can call: report a direct file link (window.open / file anchor) or a
 * blocked popup. Both hop to the main thread; nothing else about the app is exposed.
 */
public final class JsBridge {
    public interface Callback {
        void onDownloadLink(String url);
        void onBlockedPopup(String url);
    }

    private final Callback handler;
    private final Handler main = new Handler(Looper.getMainLooper());

    public JsBridge(Callback h) { this.handler = h; }

    @JavascriptInterface
    public void download(final String url) {
        if (url == null) return;
        main.post(() -> handler.onDownloadLink(url));
    }

    @JavascriptInterface
    public void blocked(final String url) {
        main.post(() -> handler.onBlockedPopup(url == null ? "" : url));
    }
}
