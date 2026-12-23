package com.pally.floatinginst;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Invisible trampoline for links and web searches opened from other apps.
 * It draws no UI: it hands the URL to FloatingService and finishes at once, so no window flashes.
 */
public class OpenLinkActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeMode.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        handle(getIntent());
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
        finish();
        overridePendingTransition(0, 0);
    }

    private void handle(Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String url = null;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
            url = intent.getData().toString();
        } else if (Intent.ACTION_WEB_SEARCH.equals(action)) {
            String q = intent.getStringExtra(android.app.SearchManager.QUERY);
            if (q == null) q = intent.getStringExtra("query");
            if (q == null && intent.getData() != null) q = intent.getData().toString();
            if (q != null && !q.trim().isEmpty()) url = Prefs.searchUrl(this, q.trim());
        }
        if (url == null || url.trim().isEmpty()) return;
        String target = url.trim();

        if (!Settings.canDrawOverlays(this)) {
            // No overlay permission yet: open the home screen, which shows the permission card.
            try {
                Intent home = new Intent(this, MainActivity.class)
                        .setAction(Intent.ACTION_VIEW)
                        .setData(Uri.parse(target))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(home);
            } catch (Exception ignored) {}
            return;
        }

        String finalUrl = FloatingWindow.toUrl(this, target);
        Intent i = new Intent(this, FloatingService.class)
                .setAction(FloatingService.ACTION_NEW)
                .putExtra(FloatingService.EXTRA_URL, finalUrl);
        try {
            startForegroundService(i);
        } catch (Exception ignored) {}
    }
}
