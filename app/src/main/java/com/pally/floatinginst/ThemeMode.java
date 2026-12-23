package com.pally.floatinginst;

import android.content.Context;
import android.content.res.Configuration;

/** Applies the saved light/dark/system theme to every activity and the floating-window service. */
final class ThemeMode {
    private ThemeMode() {}

    static Context wrap(Context base) {
        if (base == null) return null;
        try {
            int mode = Prefs.themeMode(base);
            if (mode == 0) return base;
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            int night = mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
            return base.createConfigurationContext(cfg);
        } catch (Exception e) {
            return base;
        }
    }
}
