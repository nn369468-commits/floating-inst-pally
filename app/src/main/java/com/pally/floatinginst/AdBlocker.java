package com.pally.floatinginst;

import android.net.Uri;

import java.util.Locale;

/**
 * Host-based request blocker: known ad, tracking and analytics hosts only.
 * No cosmetic filtering and no downloaded lists, so it stays light and predictable.
 */
public class AdBlocker {
    public static volatile boolean enabled = true;

    private static final String[] HOSTS = {
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "adservice.google.com", "googletagservices.com", "googletagmanager.com",
            "google-analytics.com", "analytics.google.com", "2mdn.net",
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

    private static final String[] PREFIXES = {"ads.", "ad.", "track.", "pixel.", "beacon."};

    /** A copy of the blocked host list, for the settings screen. */
    public static String[] hosts() {
        return HOSTS.clone();
    }

    public static boolean isBlocked(String url) {
        if (!enabled || url == null) return false;
        String host;
        try {
            host = Uri.parse(url).getHost();
        } catch (Exception e) {
            return false;
        }
        if (host == null) return false;
        host = host.toLowerCase(Locale.US);
        for (String h : HOSTS) {
            if (host.equals(h) || host.endsWith("." + h)) return true;
        }
        for (String p : PREFIXES) {
            if (host.startsWith(p)) return true;
        }
        return false;
    }
}
