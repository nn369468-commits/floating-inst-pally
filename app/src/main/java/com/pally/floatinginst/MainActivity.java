package com.pally.floatinginst;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Home: the hero, permission setup, address entry, quick links and the open-window list. */
public class MainActivity extends Activity {

    private TextView overlayStatus;
    private View btnOverlay;
    private EditText homeAddress;
    private LinearLayout listWindows;
    private TextView emptyWindows;
    private TextView windowsLabel;
    private TextView defaultBrowserStatus;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeMode.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        setContentView(buildUi());
        requestRuntimePermissions();
        handleExternalIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExternalIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean granted = Settings.canDrawOverlays(this);
        overlayStatus.setText(granted ? R.string.overlay_granted : R.string.overlay_needed);
        btnOverlay.setVisibility(granted ? View.GONE : View.VISIBLE);
        homeAddress.setText(Prefs.home(this));
        refreshWindowList();
        refreshDefaultBrowser();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == DefaultBrowser.REQUEST_CODE) {
            refreshDefaultBrowser();
            Toast.makeText(this, DefaultBrowser.status(this), Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshDefaultBrowser() {
        if (defaultBrowserStatus != null) {
            defaultBrowserStatus.setText(DefaultBrowser.status(this));
        }
    }

    private View buildUi() {
        int pad = UiKit.dp(this, 16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, pad, pad, UiKit.dp(this, 28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---------------------------------------------------------------- hero
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackgroundResource(R.drawable.bg_hero);
        hero.setElevation(UiKit.dp(this, 6));
        hero.setPadding(pad, UiKit.dp(this, 16), pad, UiKit.dp(this, 18));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout mark = new LinearLayout(this);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(UiKit.round(this, 0x33FFFFFF, 12));
        ImageView markIcon = new ImageView(this);
        markIcon.setImageResource(R.drawable.ic_globe);
        markIcon.setColorFilter(Color.WHITE);
        mark.addView(markIcon, new LinearLayout.LayoutParams(UiKit.dp(this, 19), UiKit.dp(this, 19)));
        heroTop.addView(mark, new LinearLayout.LayoutParams(UiKit.dp(this, 36), UiKit.dp(this, 36)));

        LinearLayout heroTexts = new LinearLayout(this);
        heroTexts.setOrientation(LinearLayout.VERTICAL);
        TextView name = UiKit.text(this, getString(R.string.app_name), 21, Color.WHITE, true);
        TextView tag = UiKit.text(this, getString(R.string.tagline), 12, 0xD9FFFFFF, false);
        tag.setPadding(0, UiKit.dp(this, 3), 0, 0);
        heroTexts.addView(name);
        heroTexts.addView(tag);
        LinearLayout.LayoutParams htp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        htp.setMarginStart(UiKit.dp(this, 11));
        heroTop.addView(heroTexts, htp);

        heroTop.addView(UiKit.iconButton(this, R.drawable.ic_download, 19, Color.WHITE,
                () -> startActivity(new Intent(this, DownloadsActivity.class))));
        heroTop.addView(UiKit.iconButton(this, R.drawable.ic_settings, 19, Color.WHITE,
                () -> startActivity(new Intent(this, SettingsActivity.class))));
        hero.addView(heroTop);
        content.addView(hero);

        // ---------------------------------------------------- permission card
        LinearLayout permission = UiKit.card(this);
        permission.addView(UiKit.text(this, getString(R.string.overlay_title), 14,
                getColor(R.color.text), true));
        overlayStatus = UiKit.text(this, getString(R.string.overlay_needed), 12.5f,
                getColor(R.color.text_dim), false);
        overlayStatus.setPadding(0, UiKit.dp(this, 6), 0, 0);
        overlayStatus.setLineSpacing(UiKit.dp(this, 3), 1f);
        permission.addView(overlayStatus);

        btnOverlay = UiKit.button(this, getString(R.string.grant_overlay), true);
        btnOverlay.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, UiKit.dp(this, 12), 0, 0);
        permission.addView(btnOverlay, gp);

        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, UiKit.dp(this, 14), 0, 0);
        content.addView(permission, plp);

        // ------------------------------------------------- default browser card
        LinearLayout browserCard = UiKit.card(this);
        browserCard.addView(UiKit.text(this, getString(R.string.default_browser_title), 14,
                getColor(R.color.text), true));
        defaultBrowserStatus = UiKit.text(this, DefaultBrowser.status(this), 12.5f,
                getColor(R.color.text_dim), false);
        defaultBrowserStatus.setPadding(0, UiKit.dp(this, 6), 0, 0);
        defaultBrowserStatus.setLineSpacing(UiKit.dp(this, 3), 1f);
        browserCard.addView(defaultBrowserStatus);

        View btnDefaultBrowser = UiKit.button(this, getString(R.string.default_browser_make), true);
        btnDefaultBrowser.setOnClickListener(v -> {
            if (!DefaultBrowser.request(this)) {
                Toast.makeText(this, R.string.default_browser_failed, Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams dbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dbp.setMargins(0, UiKit.dp(this, 12), 0, 0);
        browserCard.addView(btnDefaultBrowser, dbp);

        LinearLayout.LayoutParams bclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bclp.setMargins(0, UiKit.dp(this, 14), 0, 0);
        content.addView(browserCard, bclp);

        // ---------------------------------------------------- address + open
        homeAddress = UiKit.input(this, getString(R.string.url_hint));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, UiKit.dp(this, 14), 0, 0);
        content.addView(homeAddress, ap);

        TextView open = UiKit.button(this, getString(R.string.open_window), true);
        open.setOnClickListener(v -> {
            openFloating(homeAddress.getText().toString());
            moveTaskToBack(true);
        });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, UiKit.dp(this, 10), 0, 0);
        content.addView(open, op);

        homeAddress.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_NULL) {
                openFloating(homeAddress.getText().toString());
                moveTaskToBack(true);
                return true;
            }
            return false;
        });

        // ------------------------------------------------------- quick links
        content.addView(UiKit.section(this, getString(R.string.quick_links)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String[][] quickLinks = {
                {"Google", "https://www.google.com"},
                {"YouTube", "https://m.youtube.com"},
                {"Wikipedia", "https://ar.wikipedia.org"}
        };
        for (String[] link : quickLinks) {
            TextView pill = UiKit.pill(this, link[0], false);
            pill.setOnClickListener(v -> {
                openFloating(link[1]);
                moveTaskToBack(true);
            });
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            pp.setMargins(UiKit.dp(this, 3), 0, UiKit.dp(this, 3), 0);
            row.addView(pill, pp);
        }
        content.addView(row);

        // ---------------------------------------------------------- windows
        windowsLabel = UiKit.section(this, getString(R.string.open_windows));
        content.addView(windowsLabel);

        emptyWindows = UiKit.empty(this, getString(R.string.no_windows));
        content.addView(emptyWindows);

        listWindows = new LinearLayout(this);
        listWindows.setOrientation(LinearLayout.VERTICAL);
        content.addView(listWindows);

        TextView tip = UiKit.text(this, getString(R.string.tip_drag), 11.5f,
                getColor(R.color.text_dim), false);
        tip.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 20), UiKit.dp(this, 4), 0);
        tip.setLineSpacing(UiKit.dp(this, 3), 1f);
        content.addView(tip);

        return root;
    }

    private void requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    private void handleExternalIntent(Intent intent) {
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
        } else if (Intent.ACTION_SEND.equals(action)) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null) url = text.trim();
        }
        if (url != null && !url.isEmpty()) {
            if (openFloating(url)) finish();
        }
    }

    private boolean openFloating(String input) {
        if (!Settings.canDrawOverlays(this)) {
            overlayStatus.setText(R.string.overlay_needed);
            btnOverlay.setVisibility(View.VISIBLE);
            Toast.makeText(this, R.string.overlay_needed, Toast.LENGTH_LONG).show();
            return false;
        }
        String url = (input == null || input.trim().isEmpty())
                ? Prefs.home(this)
                : FloatingWindow.toUrl(this, input.trim());
        Intent i = new Intent(this, FloatingService.class)
                .setAction(FloatingService.ACTION_NEW)
                .putExtra(FloatingService.EXTRA_URL, url);
        startForegroundService(i);
        return true;
    }

    private void refreshWindowList() {
        listWindows.removeAllViews();
        FloatingService svc = FloatingService.instance;
        int count = svc == null ? 0 : svc.windows.size();
        if (windowsLabel != null) windowsLabel.setText(getString(R.string.windows_count, count));
        emptyWindows.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        if (svc == null) return;
        for (final FloatingWindow w : svc.windows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row);
            row.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 6), UiKit.dp(this, 8));

            row.addView(UiKit.iconChip(this, R.drawable.ic_globe, getColor(R.color.accent), 30, 16, true));

            TextView t = UiKit.text(this, w.currentTitle(), 13, getColor(R.color.text), false);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tp.setMarginStart(UiKit.dp(this, 10));
            tp.setMarginEnd(UiKit.dp(this, 6));
            row.addView(t, tp);

            TextView show = UiKit.pill(this, getString(R.string.bring_front), false);
            show.setOnClickListener(v -> {
                w.bringToFront();
                moveTaskToBack(true);
            });
            row.addView(show);

            row.addView(UiKit.iconButton(this, R.drawable.ic_close, 15, getColor(R.color.danger), () -> {
                w.destroy();
                refreshWindowList();
            }));

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiKit.dp(this, 6);
            listWindows.addView(row, rlp);
        }
    }
}
