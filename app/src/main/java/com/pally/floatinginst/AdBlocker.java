package com.pally.floatinginst;

import android.net.Uri;
import android.webkit.JavascriptInterface;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Request blocker: known ad, tracking and analytics hosts, plus ad-shaped URL paths on
 * subresources. No cosmetic filtering and no downloaded lists, so it stays light and predictable.
 * Every block is counted so the menu can show how many were stopped this session.
 */
public class AdBlocker {
    public static volatile boolean enabled = true;
    private static final AtomicInteger blocked = new AtomicInteger(0);

    public static int blockedCount() { return blocked.get(); }
    public static void noteBlocked() { blocked.incrementAndGet(); }
    public static void resetCount() { blocked.set(0); }

    private static final String[] HOSTS = {
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "adservice.google.com", "googletagservices.com", "googletagmanager.com",
            "google-analytics.com", "analytics.google.com", "2mdn.net",
            "imasdk.googleapis.com", "app-measurement.com",
            "ads.yahoo.com", "advertising.com", "adnxs.com", "adnxs-simple.com",
            "adsrvr.org", "amazon-adsystem.com", "appnexus.com", "bidswitch.net",
            "casalemedia.com", "contextweb.com", "criteo.com", "criteo.net",
            "demdex.net", "exelator.com", "flashtalking.com", "krxd.net",
            "mathtag.com", "media.net", "moatads.com", "openx.net", "outbrain.com",
            "pubmatic.com", "quantserve.com", "rubiconproject.com", "scorecardresearch.com",
            "serving-sys.com", "sharethrough.com", "smartadserver.com", "taboola.com",
            "teads.tv", "triplelift.com", "yieldmo.com", "zedo.com", "33across.com",
            "adform.net", "adcolony.com", "applovin.com", "chartboost.com",
            "inmobi.com", "ironsrc.com", "mopub.com", "startappservice.com",
            "supersonicads.com", "tapjoy.com", "unityads.unity3d.com", "vungle.com",
            "adcash.com", "mgid.com", "popads.net", "propellerads.com", "revcontent.com",
            "zergnet.com", "adroll.com", "bluekai.com", "crwdcntrl.net", "agkn.com",
            "rlcdn.com", "hotjar.com", "mixpanel.com", "segment.io", "amplitude.com",
            "branch.io", "appsflyer.com", "adjust.com", "ads-twitter.com",
            "analytics.twitter.com", "ads.linkedin.com", "connect.facebook.net",
            "adsafeprotected.com", "adkernel.com", "clarity.ms", "dotomi.com",
            "imrworldwide.com", "lijit.com", "freewheel.tv", "spotxchange.com",
            "springserve.com", "tremorhub.com", "aws-ads.com", "adsterra.com",
            "hilltopads.net", "popcash.net", "exoclick.com", "juicyads.com",
            "trafficjunky.com", "ero-advertising.com", "histats.com", "mc.yandex.ru",
            "an.yandex.ru", "counter.yadro.ru", "adhigh.net", "adhood.com",
            "adnium.com", "adspirit.de", "adxpansion.com", "clickadu.com",
            "bidvertiser.com", "infolinks.com", "kontera.com",
            "adbrn.com", "ad-srv.net", "adskeeper.com", "adskeeper.co.uk"
    };

    private static final String[] PREFIXES = {"ads.", "ad.", "track.", "pixel.", "beacon.", "telemetry."};

    /** Ad-shaped paths, blocked on subresources (images, scripts, frames) only. */
    private static final String[] SUB_PATHS = {
            "/ads/", "/ads.js", "/ads.min.js", "/ad.js", "/advertisement", "/advertising/",
            "/ad_banner", "/adbanner", "/banner_ad", "/ad-banner", "/ad_unit", "/adunit",
            "/adsense", "/admanager", "/gampad/", "/openrtb", "/bidder/", "/vast/", "/vast.xml",
            "/vpaid", "/track_pixel", "/tracking/", "/pixel.gif", "/pixel.png", "/pixel.php",
            "/analytics.js", "/gtag/js", "/collect?v=", "/beacon.", "/adwrapper", "/ad_wrapper",
            "/popup_ad", "/interstitial_ad", "/promoted_content"
    };

    /** Strong markers blocked on the main page too: ad redirect chains and ad click-throughs. */
    private static final String[] NAV_PATHS = {
            "/pagead/", "/adserver", "/adservice/", "/adclick", "/popunder", "/popads",
            "/adframe", "/prebid"
    };

    /** True for any blocked subresource URL (host or ad-shaped path). */
    public static boolean isBlocked(String url) {
        if (!enabled || url == null) return false;
        Parsed p = parse(url);
        if (p == null) return false;
        if (hostBlocked(p.host)) return true;
        for (String m : SUB_PATHS) if (p.lowPath.contains(m)) return true;
        return false;
    }

    /** True for an ad host or a strong ad path: main-frame navigations and redirects. */
    public static boolean isBlockedNav(String url) {
        if (!enabled || url == null) return false;
        Parsed p = parse(url);
        if (p == null) return false;
        if (hostBlocked(p.host)) return true;
        for (String m : NAV_PATHS) if (p.lowPath.contains(m)) return true;
        return false;
    }

    private static final class Parsed {
        final String host;
        final String lowPath;

        Parsed(String host, String lowPath) {
            this.host = host;
            this.lowPath = lowPath;
        }
    }

    private static Parsed parse(String url) {
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (host == null) return null;
            String path = u.getPath();
            String query = u.getEncodedQuery();
            String full = (path == null ? "" : path) + (query == null ? "" : "?" + query);
            return new Parsed(host.toLowerCase(Locale.US), full.toLowerCase(Locale.US));
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean hostBlocked(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.US);
        for (String b : HOSTS) {
            if (h.equals(b) || h.endsWith("." + b)) return true;
        }
        for (String p : PREFIXES) {
            if (h.startsWith(p)) return true;
        }
        return false;
    }

    /**
     * The small shim injected into every page while ad block is on: window.open to an ad host is
     * dropped before it can create a popup tab, and the block is sent back to the counter.
     */
    public static final String JS = "(function(){try{"
            + "if(window.__pallyShield)return;window.__pallyShield=true;"
            + "var re=/(doubleclick\\.net|googlesyndication\\.com|googleadservices\\.com|adservice\\.google"
            + "|googletagservices\\.com|googletagmanager\\.com|2mdn\\.net|popads\\.net|propellerads\\.com"
            + "|adcash\\.com|mgid\\.com|outbrain\\.com|taboola\\.com|criteo\\.|adnxs\\.com|zedo\\.com"
            + "|adsterra|hilltopads|popcash|exoclick|juicyads|adform\\.net|adsrvr\\.org|pubmatic\\.com"
            + "|rubiconproject\\.com|openx\\.net|clickadu)/i;"
            + "var o=window.open;"
            + "window.open=function(u){try{var s=(u==null?'':String(u));"
            + "if(s&&re.test(s)){try{if(window.PallyAds&&window.PallyAds.onBlocked)window.PallyAds.onBlocked(s);}"
            + "catch(e){}return null;}"
            + "}catch(e){}return o.apply(window,arguments);};"
            + "}catch(e){}})();";

    /** Receives blocked window.open attempts from the page shim. Counts only; exposes nothing else. */
    public static final class Bridge {
        @JavascriptInterface
        public void onBlocked(String url) {
            noteBlocked();
        }
    }
}
