package com.pally.floatinginst;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewDatabase;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.Consumer;

/** App settings: search engine, start page, default modes, data and about. */
public class SettingsActivity extends Activity {

    private LinearLayout engineRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        setContentView(build());
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int pad = UiKit.dp(this, 10);
        header.setPadding(pad, UiKit.dp(this, 12), pad, UiKit.dp(this, 4));

        header.addView(UiKit.iconButton(this, R.drawable.ic_back, 20, getColor(R.color.text), this::finish));

        TextView title = UiKit.text(this, getString(R.string.settings_title), 18, getColor(R.color.text), true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(UiKit.dp(this, 8));
        header.addView(title, tp);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, 0, pad, UiKit.dp(this, 26));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        content.addView(sectionCard(buildEngineCard(), getString(R.string.settings_engine)));
        content.addView(sectionCard(buildHomeCard(), getString(R.string.settings_home)));
        content.addView(sectionCard(buildModesCard(), getString(R.string.settings_modes)));
        content.addView(sectionCard(buildDataCard(), getString(R.string.settings_data)));
        content.addView(buildAbout());

        return root;
    }

    private View sectionCard(View body, String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.outline(this, getColor(R.color.card), 20, getColor(R.color.stroke), 1));
        card.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12));

        TextView t = UiKit.text(this, title, 12, getColor(R.color.text_dim), true);
        t.setPadding(0, 0, 0, UiKit.dp(this, 8));
        card.addView(t);
        card.addView(body);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 10), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }

    private View buildEngineCard() {
        engineRow = new LinearLayout(this);
        engineRow.setOrientation(LinearLayout.HORIZONTAL);
        fillEngineRow();
        return engineRow;
    }

    private void fillEngineRow() {
        engineRow.removeAllViews();
        String current = Prefs.engine(this);
        String[] ids = {Prefs.ENGINE_GOOGLE, Prefs.ENGINE_BING, Prefs.ENGINE_DDG};
        int[] labels = {R.string.engine_google, R.string.engine_bing, R.string.engine_ddg};
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            TextView pill = UiKit.pill(this, getString(labels[i]), current.equals(id));
            pill.setOnClickListener(v -> {
                Prefs.setEngine(this, id);
                fillEngineRow();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(UiKit.dp(this, 3), 0, UiKit.dp(this, 3), 0);
            engineRow.addView(pill, lp);
        }
    }

    private View buildHomeCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        final EditText input = UiKit.input(this, getString(R.string.url_hint));
        input.setText(Prefs.home(this));
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView save = UiKit.button(this, getString(R.string.save), true);
        save.setOnClickListener(v -> {
            Prefs.setHome(this, input.getText().toString());
            input.setText(Prefs.home(this));
            Toast.makeText(this, R.string.home_saved, Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(save, lp);
        return box;
    }

    private View buildModesCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(toggleRow(getString(R.string.desktop_default), Prefs.desktopDefault(this),
                on -> {
                    Prefs.setDesktopDefault(this, on);
                    Toast.makeText(this, on ? R.string.desktop_on : R.string.desktop_off, Toast.LENGTH_SHORT).show();
                }));
        box.addView(toggleRow(getString(R.string.adblock_default), Prefs.adBlock(this),
                on -> {
                    Prefs.setAdBlock(this, on);
                    Toast.makeText(this, on ? R.string.adblock_on : R.string.adblock_off, Toast.LENGTH_SHORT).show();
                }));
        box.addView(toggleRow(getString(R.string.date_fix_default), Prefs.dateFix(this),
                on -> {
                    Prefs.setDateFix(this, on);
                    Toast.makeText(this, on ? R.string.date_fix_on : R.string.date_fix_off, Toast.LENGTH_SHORT).show();
                }));
        return box;
    }

    private View toggleRow(String label, boolean value, final Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiKit.dp(this, 8), 0, UiKit.dp(this, 8));

        TextView t = UiKit.text(this, label, 13.5f, getColor(R.color.text), false);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(value);
        sw.setOnCheckedChangeListener((button, checked) -> onChange.accept(checked));
        row.addView(sw);
        return row;
    }

    private View buildDataCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView cache = UiKit.button(this, getString(R.string.clear_cache), false);
        cache.setOnClickListener(v -> {
            clearWebData();
            Toast.makeText(this, R.string.cache_cleared, Toast.LENGTH_SHORT).show();
        });
        box.addView(cache, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView history = UiKit.button(this, getString(R.string.menu_clear_history), false);
        history.setOnClickListener(v -> {
            HistoryStore.clear(this);
            Toast.makeText(this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(history, lp);
        return box;
    }

    private void clearWebData() {
        try {
            WebView web = new WebView(this);
            web.clearCache(true);
            web.clearHistory();
            web.destroy();
        } catch (Exception ignored) {}
        try {
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
        } catch (Exception ignored) {}
        try {
            WebStorage.getInstance().deleteAllData();
        } catch (Exception ignored) {}
        try {
            WebViewDatabase.getInstance(this).clearFormData();
        } catch (Exception ignored) {}
    }

    private View buildAbout() {
        String version = "1.1.0";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {}

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 18), UiKit.dp(this, 6), 0);

        TextView t = UiKit.text(this, getString(R.string.settings_about), 12, getColor(R.color.text_dim), true);
        box.addView(t);

        TextView v = UiKit.text(this, getString(R.string.about_version, version, getPackageName()),
                12.5f, getColor(R.color.text_dim), false);
        v.setPadding(0, UiKit.dp(this, 6), 0, 0);
        box.addView(v);
        return box;
    }
}
