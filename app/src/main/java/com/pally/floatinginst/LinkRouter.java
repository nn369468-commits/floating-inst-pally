package com.pally.floatinginst;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Routes URLs the WebView should not load itself: external apps, intent:// links, market links and
 * browser-only schemes. With «open links inside the browser» on (the default) anything that points
 * at a web page stays in the floating window, even an intent:// aimed at Chrome.
 */
public final class LinkRouter {
    private LinkRouter() {}

    /** Returns true when the URL was consumed here and the WebView must not load it. */
    public static boolean handle(Context ctx, WebView web, String url) {
        if (url == null) return false;
        String trimmed = url.trim();
        if (trimmed.isEmpty()) return false;
        String lower = trimmed.toLowerCase(Locale.US);

        if (lower.startsWith("http://") || lower.startsWith("https://")) return false;
        if (lower.startsWith("about:") || lower.startsWith("data:")
                || lower.startsWith("javascript:") || lower.startsWith("blob:")
                || lower.startsWith("file:")) return false;

        if (lower.startsWith("intent:")) return handleIntent(ctx, web, trimmed);

        String asWeb = webUrlFromBrowserScheme(trimmed);
        if (asWeb != null) {
            if (web != null) {
                web.loadUrl(asWeb);
                return true;
            }
            return false;
        }
        if (isBrowserInternal(lower)) {
            if (web != null) unsupported(ctx, trimmed);
            return true;
        }

        if (lower.startsWith("market://details")) {
            String pkg = Uri.parse(trimmed).getQueryParameter("id");
            if (pkg != null) {
                openMarket(ctx, pkg);
                return true;
            }
        }

        // tel:, mailto:, sms:, geo:, whatsapp:, tg:, fb:, etc. stay with their own apps.
        try {
            FloatingService.minimizeAll(ctx);
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(trimmed));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            unsupported(ctx, trimmed);
        }
        return true;
    }

    private static boolean handleIntent(Context ctx, WebView web, String url) {
        Intent i;
        try {
            i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
        } catch (Exception e) {
            return true;
        }
        if (i == null) return true;
        String data = i.getDataString();
        String fallback = i.getStringExtra("browser_fallback_url");
        boolean inside = Prefs.openInside(ctx);
        boolean webData = isWeb(data);

        // Keep web links inside: an intent:// that carries an http(s) address (Chrome Custom Tabs,
        // "open in app" banners, ad redirects) loads in the floating window instead of leaving.
        if (inside && web != null && (webData || isWeb(fallback))) {
            String target = webData ? data : fallback;
            try {
                web.loadUrl(target);
                return true;
            } catch (Exception ignored) {}
        }

        try {
            FloatingService.minimizeAll(ctx);
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            i.setSelector(null);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (ActivityNotFoundException e) {
            if (isWeb(fallback) && web != null) {
                web.loadUrl(fallback);
                return true;
            }
            if (i.getPackage() != null) openMarket(ctx, i.getPackage());
            else unsupported(ctx, url);
        } catch (Exception e) {
            unsupported(ctx, url);
        }
        return true;
    }

    private static boolean isWeb(String u) {
        if (u == null) return false;
        String l = u.toLowerCase(Locale.US);
        return l.startsWith("http://") || l.startsWith("https://");
    }

    private static final String[] WRAPPER_SCHEMES = {
            "googlechrome://", "googlechromes://", "microsoft-edge://",
            "samsunginternet://", "brave://"
    };

    /** googlechrome://example.com and friends carry the web address in the rest of the string. */
    private static String webUrlFromBrowserScheme(String url) {
        String lower = url.toLowerCase(Locale.US);
        if (lower.startsWith("microsoft-edge:")) {
            String rest = url.substring("microsoft-edge:".length());
            if (isWeb(rest)) return rest;
        }
        for (String s : WRAPPER_SCHEMES) {
            if (lower.startsWith(s)) {
                String rest = url.substring(s.length());
                while (rest.startsWith("/")) rest = rest.substring(1);
                if (rest.isEmpty()) return null;
                if (isWeb(rest)) return rest;
                return "https://" + rest;
            }
        }
        return null;
    }

    private static boolean isBrowserInternal(String lower) {
        return lower.startsWith("chrome://") || lower.startsWith("chromium://")
                || lower.startsWith("edge://") || lower.startsWith("opera://")
                || lower.startsWith("firefox://") || lower.startsWith("about://");
    }

    /** Never fail silently: tell the user which scheme no installed app can open. */
    private static void unsupported(Context ctx, String url) {
        String scheme = Uri.parse(url).getScheme();
        try {
            Toast.makeText(ctx, ctx.getString(R.string.unsupported_link,
                    scheme == null ? url : scheme), Toast.LENGTH_LONG).show();
        } catch (Exception ignored) {}
    }

    private static void openMarket(Context ctx, String pkg) {
        try {
            FloatingService.minimizeAll(ctx);
            Intent m = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            m.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(m);
        } catch (Exception e) {
            try {
                Intent w = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + pkg));
                w.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(w);
            } catch (Exception ignored) {}
        }
    }
}
