package com.pally.floatinginst;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewDatabase;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.function.Consumer;

/** Every app setting in one place: downloads, links and windows, page modes, look, quick links and data. */
public class SettingsActivity extends Activity {

    private LinearLayout quickLinksBox;
    private TextView defaultBrowserStatus;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeMode.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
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

    private View build() {
        int pad = UiKit.dp(this, 14);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 14), pad, UiKit.dp(this, 4));

        header.addView(UiKit.iconButton(this, R.drawable.ic_back, 20, getColor(R.color.text), this::finish));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = UiKit.text(this, getString(R.string.settings_title), 18, getColor(R.color.text), true);
        TextView sub = UiKit.text(this, getString(R.string.tagline), 11.5f, getColor(R.color.text_dim), false);
        sub.setPadding(0, UiKit.dp(this, 2), 0, 0);
        titles.addView(title);
        titles.addView(sub);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(UiKit.dp(this, 8));
        header.addView(titles, tp);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, 0, pad, UiKit.dp(this, 26));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        content.addView(sectionCard(buildEngineCard(), getString(R.string.settings_engine)));
        content.addView(sectionCard(buildHomeCard(), getString(R.string.settings_home)));
        content.addView(sectionCard(buildDownloadCard(), getString(R.string.settings_downloads)));
        content.addView(sectionCard(buildLinksWindowsCard(), getString(R.string.settings_links_windows)));
        content.addView(sectionCard(buildDefaultBrowserCard(), getString(R.string.default_browser_title)));
        content.addView(sectionCard(buildModesCard(), getString(R.string.settings_modes)));
        content.addView(sectionCard(buildAppearanceCard(), getString(R.string.settings_appearance)));
        content.addView(sectionCard(buildQuickLinksCard(), getString(R.string.settings_quick_links)));
        content.addView(sectionCard(buildDataCard(), getString(R.string.settings_data)));
        content.addView(buildAbout());

        return root;
    }

    private View sectionCard(View body, String title) {
        LinearLayout card = UiKit.card(this);

        TextView t = UiKit.text(this, title, 11, getColor(R.color.text_dim), true);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, 0, 0, UiKit.dp(this, 9));
        card.addView(t);
        card.addView(body);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 12), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }

    // ------------------------------------------------------------ search + home

    private View buildEngineCard() {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final String[] ids = {Prefs.ENGINE_GOOGLE, Prefs.ENGINE_BING, Prefs.ENGINE_DDG};
        final int[] labels = {R.string.engine_google, R.string.engine_bing, R.string.engine_ddg};
        fillPills(row, Prefs.engine(this), ids, labels, id -> Prefs.setEngine(this, id));
        return row;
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
        lp.setMargins(0, UiKit.dp(this, 9), 0, 0);
        box.addView(save, lp);
        return box;
    }

    // ------------------------------------------------------------ downloads

    private View buildDownloadCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(toggleRow(getString(R.string.ask_before_download), Prefs.askBeforeDownload(this),
                on -> {
                    Prefs.setAskBeforeDownload(this, on);
                    Toast.makeText(this, on ? R.string.ask_download_on : R.string.ask_download_off,
                            Toast.LENGTH_SHORT).show();
                }));

        TextView listBtn = UiKit.button(this, getString(R.string.settings_open_downloads), true);
        listBtn.setOnClickListener(v -> startActivity(new Intent(this, DownloadsActivity.class)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(listBtn, lp);

        TextView folderBtn = UiKit.button(this, getString(R.string.open_downloads_folder_short), false);
        folderBtn.setOnClickListener(v -> DownloadActions.openDownloadsFolder(this));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(folderBtn, lp2);

        TextView info = UiKit.text(this, getString(R.string.downloads_folder_value), 11.5f,
                getColor(R.color.text_dim), false);
        info.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 8), UiKit.dp(this, 4), 0);
        box.addView(info);
        return box;
    }

    // ------------------------------------------------------------ links + windows

    private View buildLinksWindowsCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(toggleRow(getString(R.string.open_inside_default), Prefs.openInside(this),
                on -> {
                    Prefs.setOpenInside(this, on);
                    Toast.makeText(this, on ? R.string.open_inside_on : R.string.open_inside_off,
                            Toast.LENGTH_SHORT).show();
                }));

        LinearLayout popupsRow = new LinearLayout(this);
        popupsRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] popupIds = {"background", "block"};
        final int[] popupLabels = {R.string.popups_background, R.string.popups_block};
        fillPills(popupsRow, Prefs.popupPolicy(this), popupIds, popupLabels,
                id -> Prefs.setPopupPolicy(this, id));
        box.addView(labelRow(getString(R.string.popups_policy)));
        box.addView(popupsRow);

        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] sizeIds = {"0.7", "0.85", "1.0"};
        final int[] sizeLabels = {R.string.win_size_small, R.string.win_size_medium, R.string.win_size_large};
        fillPills(sizeRow, Float.toString(Prefs.windowScale(this)), sizeIds, sizeLabels,
                id -> Prefs.setWindowScale(this, Float.parseFloat(id)));
        box.addView(labelRow(getString(R.string.window_size)));
        box.addView(sizeRow);

        LinearLayout opacityRow = new LinearLayout(this);
        opacityRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] opIds = {"1.0", "0.9", "0.8", "0.7"};
        final int[] opLabels = {R.string.opacity_100, R.string.opacity_90, R.string.opacity_80, R.string.opacity_70};
        fillPills(opacityRow, Float.toString(Prefs.windowOpacity(this)), opIds, opLabels, id -> {
            float v = Float.parseFloat(id);
            Prefs.setWindowOpacity(this, v);
            FloatingService.applyOpacity(this, v);
        });
        box.addView(labelRow(getString(R.string.window_opacity)));
        box.addView(opacityRow);
        return box;
    }

    // ------------------------------------------------------------ default browser

    private View buildDefaultBrowserCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        defaultBrowserStatus = UiKit.text(this, DefaultBrowser.status(this), 12.5f,
                getColor(R.color.text_dim), false);
        defaultBrowserStatus.setLineSpacing(UiKit.dp(this, 3), 1f);
        box.addView(defaultBrowserStatus);

        TextView make = UiKit.button(this, getString(R.string.default_browser_make), true);
        make.setOnClickListener(v -> {
            if (!DefaultBrowser.request(this)) {
                Toast.makeText(this, R.string.default_browser_failed, Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 10), 0, 0);
        box.addView(make, lp);

        TextView help = UiKit.text(this, getString(R.string.default_browser_help), 12f,
                getColor(R.color.text_dim), false);
        help.setPadding(0, UiKit.dp(this, 10), 0, 0);
        help.setLineSpacing(UiKit.dp(this, 3), 1f);
        box.addView(help);
        return box;
    }

    private TextView labelRow(String label) {
        TextView t = UiKit.text(this, label, 12.5f, getColor(R.color.text), false);
        t.setPadding(0, UiKit.dp(this, 10), 0, UiKit.dp(this, 2));
        return t;
    }

    // ------------------------------------------------------------ page modes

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

        TextView adList = UiKit.button(this,
                getString(R.string.adblock_list_row, AdBlocker.hosts().length), false);
        adList.setOnClickListener(v -> showAdBlockList());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(0, UiKit.dp(this, 6), 0, 0);
        box.addView(adList, alp);

        box.addView(toggleRow(getString(R.string.date_fix_default), Prefs.dateFix(this),
                on -> {
                    Prefs.setDateFix(this, on);
                    Toast.makeText(this, on ? R.string.date_fix_on : R.string.date_fix_off, Toast.LENGTH_SHORT).show();
                }));

        LinearLayout translateRow = new LinearLayout(this);
        translateRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] trIds = {"ar", "en"};
        final int[] trLabels = {R.string.translate_ar, R.string.translate_en};
        fillPills(translateRow, Prefs.translateTarget(this), trIds, trLabels,
                id -> Prefs.setTranslateTarget(this, id));
        box.addView(labelRow(getString(R.string.translate_to)));
        box.addView(translateRow);
        return box;
    }

    private void showAdBlockList() {
        try {
            String[] hosts = AdBlocker.hosts();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < hosts.length; i++) {
                if (i > 0) sb.append('\n');
                sb.append(hosts[i]);
            }
            new AlertDialog.Builder(this)
                    .setTitle(R.string.adblock_list_title)
                    .setMessage(sb.toString())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------ appearance

    private View buildAppearanceCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] ids = {"0", "1", "2"};
        final int[] labels = {R.string.theme_system, R.string.theme_light, R.string.theme_dark};
        fillPills(themeRow, String.valueOf(Prefs.themeMode(this)), ids, labels, id -> {
            Prefs.setThemeMode(this, Integer.parseInt(id));
            recreate();
        });
        box.addView(themeRow);
        return box;
    }

    // ------------------------------------------------------------ quick links

    private View buildQuickLinksCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        quickLinksBox = new LinearLayout(this);
        quickLinksBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(quickLinksBox);

        final EditText name = UiKit.input(this, getString(R.string.quick_link_name));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(name, nlp);

        final EditText url = UiKit.input(this, getString(R.string.quick_link_url));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(url, ulp);

        TextView add = UiKit.button(this, getString(R.string.quick_link_add), true);
        add.setOnClickListener(v -> {
            String u = url.getText().toString().trim();
            if (u.isEmpty()) return;
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
            String n = name.getText().toString().trim();
            if (n.isEmpty()) n = u;
            DataStore.addLink(this, n, u);
            name.setText("");
            url.setText("");
            Toast.makeText(this, R.string.link_added, Toast.LENGTH_SHORT).show();
            fillQuickLinks();
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(0, UiKit.dp(this, 9), 0, 0);
        box.addView(add, alp);

        fillQuickLinks();
        return box;
    }

    private void fillQuickLinks() {
        if (quickLinksBox == null) return;
        quickLinksBox.removeAllViews();
        List<DataStore.Item> items = DataStore.links(this);
        if (items.isEmpty()) {
            quickLinksBox.addView(UiKit.text(this, getString(R.string.links_empty), 12,
                    getColor(R.color.text_dim), false));
            return;
        }
        for (final DataStore.Item it : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, UiKit.dp(this, 6), 0, UiKit.dp(this, 6));
            TextView t = UiKit.text(this, it.name + "\n" + it.url, 12.5f, getColor(R.color.text), false);
            t.setSingleLine(false);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(t, tp);
            row.addView(UiKit.iconButton(this, R.drawable.ic_close, 15, getColor(R.color.danger), () -> {
                DataStore.removeLink(this, it.url);
                Toast.makeText(this, R.string.removed_entry, Toast.LENGTH_SHORT).show();
                fillQuickLinks();
            }));
            quickLinksBox.addView(row);
        }
    }

    // ------------------------------------------------------------ data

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

        TextView bookmarks = UiKit.button(this, getString(R.string.clear_bookmarks), false);
        bookmarks.setOnClickListener(v -> {
            DataStore.clearBookmarks(this);
            Toast.makeText(this, R.string.bookmarks_cleared, Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(0, UiKit.dp(this, 8), 0, 0);
        box.addView(bookmarks, lp2);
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

    // ------------------------------------------------------------ shared rows

    private LinearLayout pillRow(final String current, final String[] ids, final int[] labels,
                                 final Consumer<String> onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        fillPills(row, current, ids, labels, onPick);
        return row;
    }

    private void fillPills(final LinearLayout row, final String current, final String[] ids,
                           final int[] labels, final Consumer<String> onPick) {
        row.removeAllViews();
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            TextView pill = UiKit.pill(this, getString(labels[i]), current.equals(id));
            pill.setOnClickListener(v -> {
                onPick.accept(id);
                fillPills(row, id, ids, labels, onPick);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(UiKit.dp(this, 3), 0, UiKit.dp(this, 3), 0);
            row.addView(pill, lp);
        }
    }

    private View toggleRow(String label, boolean value, final Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiKit.dp(this, 7), 0, UiKit.dp(this, 7));

        TextView t = UiKit.text(this, label, 13.5f, getColor(R.color.text), false);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(value);
        sw.setThumbTintList(ColorStateList.valueOf(getColor(R.color.accent)));
        sw.setTrackTintList(ColorStateList.valueOf(getColor(R.color.accent_soft)));
        sw.setOnCheckedChangeListener((button, checked) -> onChange.accept(checked));
        row.addView(sw);
        return row;
    }

    private View buildAbout() {
        String version = "1.2.3";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {}

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 18), UiKit.dp(this, 6), 0);

        TextView t = UiKit.text(this, getString(R.string.settings_about), 11, getColor(R.color.text_dim), true);
        t.setLetterSpacing(0.08f);
        box.addView(t);

        TextView v = UiKit.text(this, getString(R.string.about_version, version, getPackageName()),
                12.5f, getColor(R.color.text_dim), false);
        v.setPadding(0, UiKit.dp(this, 6), 0, 0);
        box.addView(v);

        TextView design = UiKit.text(this, getString(R.string.design_by), 11.5f,
                getColor(R.color.text_dim), false);
        design.setPadding(0, UiKit.dp(this, 8), 0, 0);
        box.addView(design);
        return box;
    }
}
