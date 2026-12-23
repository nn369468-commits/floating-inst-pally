package com.pally.floatinginst;

import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reads the page scan, scores the file links and decides whether a page is a download gateway. */
final class DownloadHelper {
    private DownloadHelper() {}

    interface Pick { void onPick(String url); }

    static final Pattern FILE_URL = Pattern.compile(
            ".*\\.(apk|apks|xapk|zip|rar|7z|pdf|mp4|mkv|avi|mov|webm|mp3|m4a|wav|ogg|doc|docx|xls|xlsx|ppt|pptx|epub|exe|iso|tar|gz|tgz|obb)([?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    static boolean isFileUrl(String url) {
        return url != null && FILE_URL.matcher(url).matches();
    }

    static final class Cand {
        String url = "";
        String src = "";
        String label = "";
        int score = 0;

        String host() {
            try { return Uri.parse(url).getHost(); } catch (Exception e) { return null; }
        }
    }

    static final class Scan {
        String pageUrl = "";
        String title = "";
        String text = "";
        String meta = "";
        final List<Cand> cands = new ArrayList<>();
        boolean gateway = false;
    }

    static Scan parse(String json) {
        Scan s = new Scan();
        if (json == null) return s;
        try {
            String raw = json;
            if (raw.length() > 1 && raw.charAt(0) == '"') {
                Object v = new JSONTokener(raw).nextValue();
                raw = String.valueOf(v);
            }
            JSONObject o = new JSONObject(raw);
            s.pageUrl = o.optString("u", "");
            s.title = o.optString("t", "");
            s.text = o.optString("x", "");
            s.meta = o.optString("m", "");
            JSONArray arr = o.optJSONArray("c");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.optJSONObject(i);
                    if (c == null) continue;
                    Cand k = new Cand();
                    k.url = c.optString("u", "");
                    k.src = c.optString("s", "");
                    k.label = c.optString("l", "");
                    if (!k.url.isEmpty()) s.cands.add(k);
                }
            }
        } catch (Exception ignored) {}
        score(s);
        s.gateway = detectGateway(s);
        return s;
    }

    private static void score(Scan s) {
        String pageHost = null;
        try { pageHost = Uri.parse(s.pageUrl).getHost(); } catch (Exception ignored) {}
        String lh = pageHost == null ? "" : pageHost.toLowerCase(Locale.US);
        for (Cand c : s.cands) {
            int sc = 2;
            String label = (c.label == null ? "" : c.label).toLowerCase(Locale.US);
            String u = c.url.toLowerCase(Locale.US);
            if (label.contains("تحميل") || label.contains("تنزيل") || label.contains("download") || label.contains("رابط")) sc += 3;
            if (u.matches(".*\\.(apk|apks|xapk|zip|rar|7z|pdf|exe|iso|tar|gz|tgz|obb|epub)([?#].*)?$")) sc += 2;
            if ("href".equals(c.src)) sc += 1;
            String ch = c.host();
            if (ch != null && ch.toLowerCase(Locale.US).equals(lh)) sc += 1;
            if (ch != null && AdBlocker.hostBlocked(ch)) sc -= 10;
            c.score = sc;
        }
        Collections.sort(s.cands, (a, b) -> Integer.compare(b.score, a.score));
    }

    private static final String[] STRONG_TEXT = {
            "تحميل الملف", "رابط التحميل", "تحميل مباشر", "اضغط هنا للتحميل", "تحميل الآن",
            "تنزيل الملف", "تنزيل مباشر", "download now", "direct download", "download file",
            "free download", "start download", "click here to download", "download link"
    };
    private static final String[] TIMER_WORDS = {
            "انتظر", "الرجاء الانتظار", "ثانية", "ثواني", "countdown", "seconds", "wait "
    };
    private static final String[] SKIP_WORDS = {"تخطي", "تخطى", "skip ad", "skip"};

    private static boolean detectGateway(Scan s) {
        if (!s.cands.isEmpty()) return true;
        if (s.meta != null && !s.meta.isEmpty()) return true;
        String txt = (s.text == null ? "" : s.text).toLowerCase(Locale.US);
        String ttl = (s.title == null ? "" : s.title).toLowerCase(Locale.US);
        boolean strong = false;
        for (String w : STRONG_TEXT) {
            if (txt.contains(w) || ttl.contains(w)) { strong = true; break; }
        }
        boolean titled = ttl.contains("تحميل") || ttl.contains("تنزيل") || ttl.contains("download");
        if (!strong && !titled) return false;
        boolean timer = false;
        for (String w : TIMER_WORDS) {
            if (txt.contains(w)) { timer = true; break; }
        }
        if (!timer && txt.matches("(?s).*\\b\\d{1,2}\\s*(s|sec|ث|ثانية|ثواني)\\b.*")) timer = true;
        boolean skip = false;
        for (String w : SKIP_WORDS) {
            if (txt.contains(w)) { skip = true; break; }
        }
        // A page whose title names the file ("Download X.apk") plus a download word counts too.
        boolean fileInTitle = ttl.matches("(?s).*\\.(apk|zip|rar|7z|pdf|mp4|mkv|exe|docx?|xlsx?|epub)\\b.*");
        return timer || skip || (titled && fileInTitle);
    }

    static String fileName(String url) {
        try {
            String p = Uri.parse(url).getPath();
            if (p != null) {
                int i = p.lastIndexOf('/');
                if (i >= 0 && i < p.length() - 1) return p.substring(i + 1);
            }
        } catch (Exception ignored) {}
        return url;
    }

    static void showPicker(Context ctx, List<Cand> all, final Pick pick) {
        final Sheet sheet = Sheet.open(ctx, 0.92f, 0.6f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(ctx, ctx.getString(R.string.dl_pick_title)));
        int n = Math.min(all.size(), 12);
        for (int i = 0; i < n; i++) {
            final Cand c = all.get(i);
            String host = c.host();
            String sub = (c.label == null || c.label.isEmpty() ? "" : c.label + " · ") + (host == null ? "" : host);
            body.addView(UiKit.listRow(ctx, R.drawable.ic_download, fileName(c.url), sub, () -> {
                sheet.dismiss();
                pick.onPick(c.url);
            }));
        }
    }
}
