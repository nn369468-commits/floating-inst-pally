package com.pally.floatinginst;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.webkit.WebView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Routes URLs the WebView should not load itself: external apps, intent:// links, market links and
 * browser-only schemes. With «open links inside the browser» on (the default) anything that points
 * at a web page stays in the floating window, even an intent:// aimed at Chrome. When Chrome is
 * frozen/disabled by a root freezer app, or any target app is disabled/suspended, a web link loads
 * inside the floating window instead of showing Android's «app not available» dialog.
 */
public final class LinkRouter {
    private static final String CHROME_PKG = "com.android.chrome";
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
            openInside(ctx, web, asWeb);
            return true;
        }
        if (isBrowserInternal(lower)) {
            if (web != null) unsupported(ctx, trimmed);
            return true;
        }

        if (lower.startsWith("market://details")) {
            String pkg = Uri.parse(trimmed).getQueryParameter("id");
            if (pkg != null) {
                openMarket(ctx, web, pkg);
                return true;
            }
        }

        // tel:, mailto:, sms:, geo:, whatsapp:, tg:, fb:, etc. stay with their own apps.
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(trimmed));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (!startExternal(ctx, i)) unsupported(ctx, trimmed);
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
        String target = webData ? data : (isWeb(fallback) ? fallback : null);
        if (target == null && data != null) {
            String wrapped = webUrlFromBrowserScheme(data);
            if (wrapped != null) target = wrapped;
        }

        // Keep web links inside: an intent:// that carries an http(s) address (Chrome Custom Tabs,
        // "open in app" banners, ad redirects) loads in the floating window instead of leaving.
        if (inside && web != null && target != null) {
            try {
                web.loadUrl(target);
                return true;
            } catch (Exception ignored) {}
        }

        try {
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            i.setSelector(null);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        } catch (Exception e) {
            if (target != null) {
                openInside(ctx, web, target);
                return true;
            }
            return true;
        }

        boolean opened = startExternal(ctx, i);
        if (!opened) {
            // An explicit package may be frozen/disabled while another app can still take the scheme.
            String pkg = i.getPackage();
            if (pkg != null && !CHROME_PKG.equals(pkg)) {
                try {
                    i.setPackage(null);
                    opened = startExternal(ctx, i);
                } catch (Exception ignored) {}
            }
        }
        if (opened) return true;

        // Chrome frozen, the target app unavailable or the launch failed: open the web address
        // inside instead of the Android «app not available» dialog.
        if (target != null) {
            openInside(ctx, web, target);
            return true;
        }
        unsupported(ctx, url);
        return true;
    }

    /**
     * Launches another app only when its activity can really open right now: not Chrome (a root
     * freezer may disable it and Android answers with an «app not available» dialog), not a
     * disabled/suspended package, and not Floating Inst. itself. Returns false so the caller can
     * fall back to the floating window.
     */
    private static boolean startExternal(Context ctx, Intent i) {
        try {
            String pkg = i.getPackage();
            if (CHROME_PKG.equals(pkg)) return false;
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null || ri.activityInfo == null) return false;
            String resolvedPkg = ri.activityInfo.packageName;
            if (resolvedPkg == null) return false;
            if (CHROME_PKG.equals(resolvedPkg)) return false;
            if (ctx.getPackageName().equals(resolvedPkg)) return false;
            if (!isPackageUsable(ctx, resolvedPkg)) return false;
            ActivityInfo ai = ri.activityInfo;
            if (!ai.enabled) return false;
            if (ai.applicationInfo != null) {
                if (!ai.applicationInfo.enabled) return false;
                if ((ai.applicationInfo.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) return false;
            }
            FloatingService.minimizeAll(ctx);
            ctx.startActivity(i);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (SecurityException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /** Installed, enabled and not suspended/frozen by the system or a root freezer app. */
    private static boolean isPackageUsable(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS);
            if (ai == null) return false;
            if (!ai.enabled) return false;
            if ((ai.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) return false;
            int state = pm.getApplicationEnabledSetting(pkg);
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Loads a web address in the current floating window, or opens a new floating window if none. */
    private static void openInside(Context ctx, WebView web, String target) {
        if (target == null || target.isEmpty()) return;
        if (web != null) {
            try {
                web.loadUrl(target);
                return;
            } catch (Exception ignored) {}
        }
        try {
            Intent s = new Intent(ctx, FloatingService.class)
                    .setAction(FloatingService.ACTION_NEW)
                    .putExtra(FloatingService.EXTRA_URL, target);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(s);
            else ctx.startService(s);
        } catch (Exception ignored) {}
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

    private static void openMarket(Context ctx, WebView web, String pkg) {
        String webUrl = "https://play.google.com/store/apps/details?id=" + pkg;
        Intent m = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
        m.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (startExternal(ctx, m)) return;
        openInside(ctx, web, webUrl);
    }
}
