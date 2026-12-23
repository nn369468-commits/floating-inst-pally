package com.pally.floatinginst;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

/** Asking Android to make Floating Inst. the default browser (RoleManager on 10+, chooser on 8-9). */
final class DefaultBrowser {

    static final int REQUEST_CODE = 4501;

    private DefaultBrowser() {}

    static boolean isDefault(Context c) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                android.app.role.RoleManager rm =
                        (android.app.role.RoleManager) c.getSystemService(Context.ROLE_SERVICE);
                if (rm != null) return rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER);
            } catch (Exception ignored) {}
        }
        try {
            Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/"))
                    .addCategory(Intent.CATEGORY_BROWSABLE);
            ResolveInfo ri = c.getPackageManager()
                    .resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null
                    && c.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Exception ignored) {
            return false;
        }
    }

    static String status(Context c) {
        return c.getString(isDefault(c)
                ? R.string.default_browser_is_default
                : R.string.default_browser_not_default);
    }

    /**
     * Opens the system UI that makes Floating Inst. the default browser.
     * API 29+: the browser role request, falling back to the Default apps screen.
     * API 26-28: a link chooser with a note to pick Floating Inst. and tap Always.
     */
    static boolean request(Activity a) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                android.app.role.RoleManager rm =
                        (android.app.role.RoleManager) a.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                    Intent i = rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER);
                    a.startActivityForResult(i, REQUEST_CODE);
                    return true;
                }
            } catch (Exception ignored) {}
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName());
                a.startActivity(i);
                return true;
            } catch (Exception ignored) {
                try {
                    a.startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS));
                    return true;
                } catch (Exception ignored2) {}
            }
        }
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/"));
            view.addCategory(Intent.CATEGORY_BROWSABLE);
            a.startActivity(Intent.createChooser(view,
                    a.getString(R.string.default_browser_chooser_title)));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
