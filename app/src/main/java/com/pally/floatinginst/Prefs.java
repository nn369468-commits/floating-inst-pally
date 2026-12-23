package com.pally.floatinginst;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.URLEncoder;

/** App-wide settings, one place so every entry point agrees on the defaults. */
public final class Prefs {

    public static final String ENGINE_GOOGLE = "google";
    public static final String ENGINE_BING = "bing";
    public static final String ENGINE_DDG = "ddg";
    public static final String DEFAULT_HOME = "https://www.google.com/";
    public static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";

    private static final String PREF = "floating_inst_prefs";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** Load saved values into the process-wide flags. */
    public static void init(Context c) {
        AdBlocker.enabled = adBlock(c);
    }

    public static String engine(Context c) {
        String v = sp(c).getString("engine", ENGINE_GOOGLE);
        return v == null ? ENGINE_GOOGLE : v;
    }

    public static void setEngine(Context c, String v) {
        sp(c).edit().putString("engine", v).apply();
    }

    public static String home(Context c) {
        String v = sp(c).getString("home", DEFAULT_HOME);
        if (v == null || v.trim().isEmpty()) return DEFAULT_HOME;
        return v.trim();
    }

    public static void setHome(Context c, String v) {
        String t = v == null ? "" : v.trim();
        sp(c).edit().putString("home", t.isEmpty() ? DEFAULT_HOME : t).apply();
    }

    public static boolean desktopDefault(Context c) {
        return sp(c).getBoolean("desktop_default", false);
    }

    public static void setDesktopDefault(Context c, boolean on) {
        sp(c).edit().putBoolean("desktop_default", on).apply();
    }

    public static boolean adBlock(Context c) {
        return sp(c).getBoolean("adblock", true);
    }

    public static void setAdBlock(Context c, boolean on) {
        sp(c).edit().putBoolean("adblock", on).apply();
        AdBlocker.enabled = on;
    }

    /** Keep web links inside the floating window instead of handing them to Chrome or another browser. */
    public static boolean openInside(Context c) {
        return sp(c).getBoolean("open_inside", true);
    }

    public static void setOpenInside(Context c, boolean on) {
        sp(c).edit().putBoolean("open_inside", on).apply();
    }

    /** Show a confirmation sheet (file name, size, site) before every download. */
    public static boolean askBeforeDownload(Context c) {
        return sp(c).getBoolean("ask_before_download", true);
    }

    public static void setAskBeforeDownload(Context c, boolean on) {
        sp(c).edit().putBoolean("ask_before_download", on).apply();
    }

    /** "background" keeps the v1.2.2 policy (tapped popups open as a background tab); "block" refuses them all. */
    public static String popupPolicy(Context c) {
        String v = sp(c).getString("popup_policy", "background");
        return "block".equals(v) ? "block" : "background";
    }

    public static boolean popupsBlocked(Context c) {
        return "block".equals(popupPolicy(c));
    }

    public static void setPopupPolicy(Context c, String v) {
        sp(c).edit().putString("popup_policy", "block".equals(v) ? "block" : "background").apply();
    }

    /** Scale for the size of a new floating window (1.0 = the original v1.2.2 size). */
    public static float windowScale(Context c) {
        float f = sp(c).getFloat("window_scale", 1f);
        return Math.max(0.5f, Math.min(1f, f));
    }

    public static void setWindowScale(Context c, float f) {
        sp(c).edit().putFloat("window_scale", Math.max(0.5f, Math.min(1f, f))).apply();
    }

    /** Opacity of the floating windows (1.0 = fully solid). */
    public static float windowOpacity(Context c) {
        float f = sp(c).getFloat("window_opacity", 1f);
        return Math.max(0.4f, Math.min(1f, f));
    }

    public static void setWindowOpacity(Context c, float f) {
        sp(c).edit().putFloat("window_opacity", Math.max(0.4f, Math.min(1f, f))).apply();
    }

    /** 0 = follow the system, 1 = light, 2 = dark. */
    public static int themeMode(Context c) {
        int v = sp(c).getInt("theme_mode", 0);
        return (v == 1 || v == 2) ? v : 0;
    }

    public static void setThemeMode(Context c, int v) {
        sp(c).edit().putInt("theme_mode", (v == 1 || v == 2) ? v : 0).apply();
    }

    /** Target language for "translate page" (the v1.2.2 behaviour was always Arabic). */
    public static String translateTarget(Context c) {
        String v = sp(c).getString("translate_target", "ar");
        return "en".equals(v) ? "en" : "ar";
    }

    public static void setTranslateTarget(Context c, String v) {
        sp(c).edit().putString("translate_target", "en".equals(v) ? "en" : "ar").apply();
    }

    public static boolean dateFix(Context c) {
        return sp(c).getBoolean("date_fix", false);
    }

    public static void setDateFix(Context c, boolean on) {
        sp(c).edit().putBoolean("date_fix", on).apply();
    }

    public static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    public static String searchUrl(Context c, String q) {
        String e = engine(c);
        String enc = enc(q);
        if (ENGINE_BING.equals(e)) return "https://www.bing.com/search?q=" + enc;
        if (ENGINE_DDG.equals(e)) return "https://duckduckgo.com/?q=" + enc;
        return "https://www.google.com/search?q=" + enc;
    }
}
