package com.pally.floatinginst;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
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

/** Home: permission setup, address entry, quick links and the open-window manager. */
public class MainActivity extends Activity {

    private TextView overlayStatus;
    private View btnOverlay;
    private EditText homeAddress;
    private LinearLayout listWindows;
    private TextView emptyWindows;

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
    }

    private View buildUi() {
        int pad = UiKit.dp(this, 16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(pad, UiKit.dp(this, 18), pad, UiKit.dp(this, 4));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView name = UiKit.text(this, getString(R.string.app_name), 22, getColor(R.color.text), true);
        titles.addView(name);
        TextView tag = UiKit.text(this, getString(R.string.tagline), 12.5f, getColor(R.color.text_dim), false);
        tag.setPadding(0, UiKit.dp(this, 2), 0, 0);
        titles.addView(tag);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView settingsButton = UiKit.iconButton(this, R.drawable.ic_settings, 21,
                getColor(R.color.text), () -> startActivity(new Intent(this, SettingsActivity.class)));
        header.addView(settingsButton);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, UiKit.dp(this, 10), pad, UiKit.dp(this, 28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Permission card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.outline(this, getColor(R.color.card), 20, getColor(R.color.stroke), 1));
        card.setPadding(pad, pad, pad, pad);

        TextView cardTitle = UiKit.text(this, getString(R.string.overlay_title), 14.5f, getColor(R.color.text), true);
        card.addView(cardTitle);

        overlayStatus = UiKit.text(this, getString(R.string.overlay_needed), 12.5f, getColor(R.color.text_dim), false);
        overlayStatus.setPadding(0, UiKit.dp(this, 6), 0, 0);
        card.addView(overlayStatus);

        btnOverlay = UiKit.button(this, getString(R.string.grant_overlay), true);
        btnOverlay.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, UiKit.dp(this, 12), 0, 0);
        card.addView(btnOverlay, gp);
        content.addView(card);

        // Address + open
        homeAddress = UiKit.input(this, getString(R.string.url_hint));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, UiKit.dp(this, 16), 0, 0);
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

        // Quick links
        TextView quick = UiKit.text(this, getString(R.string.quick_links), 12, getColor(R.color.text_dim), true);
        quick.setPadding(0, UiKit.dp(this, 20), 0, UiKit.dp(this, 8));
        content.addView(quick);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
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
            pp.setMargins(UiKit.dp(this, 4), 0, UiKit.dp(this, 4), 0);
            row.addView(pill, pp);
        }
        content.addView(row);

        // Open windows
        TextView winTitle = UiKit.text(this, getString(R.string.open_windows), 15, getColor(R.color.text), true);
        winTitle.setPadding(0, UiKit.dp(this, 22), 0, UiKit.dp(this, 6));
        content.addView(winTitle);

        emptyWindows = UiKit.text(this, getString(R.string.no_windows), 12.5f, getColor(R.color.text_dim), false);
        content.addView(emptyWindows);

        listWindows = new LinearLayout(this);
        listWindows.setOrientation(LinearLayout.VERTICAL);
        content.addView(listWindows);

        TextView tip = UiKit.text(this, getString(R.string.tip_drag), 11.5f, getColor(R.color.text_dim), false);
        tip.setPadding(0, UiKit.dp(this, 22), 0, 0);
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
        if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            url = intent.getData().toString();
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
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
        emptyWindows.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        if (svc == null) return;
        for (final FloatingWindow w : svc.windows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 6), UiKit.dp(this, 4), UiKit.dp(this, 6));

            TextView t = UiKit.text(this, w.currentTitle(), 13, getColor(R.color.text), false);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView show = UiKit.pill(this, getString(R.string.bring_front), false);
            show.setOnClickListener(v -> {
                w.bringToFront();
                moveTaskToBack(true);
            });
            row.addView(show);

            ImageView close = UiKit.iconButton(this, R.drawable.ic_close, 15,
                    getColor(R.color.danger), () -> {
                        w.destroy();
                        refreshWindowList();
                    });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMarginStart(UiKit.dp(this, 4));
            row.addView(close, cp);

            listWindows.addView(row);
        }
    }
}
