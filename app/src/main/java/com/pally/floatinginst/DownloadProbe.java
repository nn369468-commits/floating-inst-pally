package com.pally.floatinginst;

import android.os.Handler;
import android.os.Looper;

import java.net.HttpURLConnection;
import java.net.URL;

/** Best-effort Content-Length lookup for the download confirmation sheet. Never blocks the UI. */
final class DownloadProbe {
    private DownloadProbe() {}

    interface Callback { void onSize(long bytes); }

    static void size(final String url, final String userAgent, final String referer, final Callback cb) {
        if (url == null || cb == null) return;
        final Handler main = new Handler(Looper.getMainLooper());
        Thread t = new Thread(() -> {
            long found = -1;
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(3500);
                c.setReadTimeout(3500);
                c.setRequestMethod("HEAD");
                c.setRequestProperty("Accept-Encoding", "identity");
                if (userAgent != null && !userAgent.isEmpty()) c.setRequestProperty("User-Agent", userAgent);
                if (referer != null && !referer.isEmpty()) c.setRequestProperty("Referer", referer);
                int code = c.getResponseCode();
                if (code >= 200 && code < 400) {
                    long len = c.getContentLengthLong();
                    if (len > 0) found = len;
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try { c.disconnect(); } catch (Exception ignored) {}
                }
            }
            final long result = found;
            main.post(() -> cb.onSize(result));
        }, "dl-probe");
        t.setDaemon(true);
        t.start();
    }
}
