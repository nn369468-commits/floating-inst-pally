package com.pally.floatinginst;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The per-window menu: a rounded card of grouped, icon-led rows. */
final class WindowMenu {

    interface Host {
        void goBack();
        void goForward();
        void reload();
        void copyLink();
        void translate();
        boolean desktop();
        void setDesktop(boolean on);
        boolean adBlock();
        void setAdBlock(boolean on);
        int blockedCount();
        boolean openInside();
        void setOpenInside(boolean on);
        void jumpToDownload();
        boolean stealthAds();
        void setStealthAds(boolean on);
        void showHistory();
        void clearHistory();
        void openSettings();
        void openDownloads();
        void newWindow();
        void showWindows();
        void showQuickLinks();
        void saveBookmark();
        void showBookmarks();
        boolean dateFix();
        void setDateFix(boolean on);
        void toastMsg(int res);
    }

    private WindowMenu() {}

    static void show(final Context c, final Host host) {
        final Sheet sheet = Sheet.open(c, 0.9f, 0.92f, Gravity.TOP | Gravity.END);
        LinearLayout body = sheet.body();

        body.addView(header(c));

        body.addView(UiKit.section(c, c.getString(R.string.section_nav)));
        body.addView(UiKit.menuRow(c, R.drawable.ic_back, c.getString(R.string.menu_back), null,
                () -> { sheet.dismiss(); host.goBack(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_forward, c.getString(R.string.menu_forward), null,
                () -> { sheet.dismiss(); host.goForward(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_reload, c.getString(R.string.menu_reload), null,
                () -> { sheet.dismiss(); host.reload(); }));

        UiKit.divider(c, body);

        body.addView(UiKit.section(c, c.getString(R.string.section_page)));
        body.addView(UiKit.menuRow(c, R.drawable.ic_copy, c.getString(R.string.menu_copy_link), null,
                () -> { sheet.dismiss(); host.copyLink(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_translate, c.getString(R.string.menu_translate), null,
                () -> { sheet.dismiss(); host.translate(); }));

        final ImageView insideCheck = UiKit.checkMark(c);
        UiKit.checked(insideCheck, host.openInside());
        body.addView(UiKit.menuRow(c, R.drawable.ic_download, c.getString(R.string.menu_jump_download), null,
                () -> { sheet.dismiss(); host.jumpToDownload(); }));

        body.addView(UiKit.menuRow(c, R.drawable.ic_globe, c.getString(R.string.menu_open_inside), insideCheck,
                () -> {
                    boolean on = !host.openInside();
                    host.setOpenInside(on);
                    UiKit.checked(insideCheck, on);
                    host.toastMsg(on ? R.string.open_inside_on : R.string.open_inside_off);
                }));

        final ImageView desktopCheck = UiKit.checkMark(c);
        UiKit.checked(desktopCheck, host.desktop());
        body.addView(UiKit.menuRow(c, R.drawable.ic_desktop, c.getString(R.string.menu_desktop), desktopCheck,
                () -> {
                    boolean on = !host.desktop();
                    host.setDesktop(on);
                    UiKit.checked(desktopCheck, on);
                    host.toastMsg(on ? R.string.desktop_on : R.string.desktop_off);
                }));

        final ImageView adCheck = UiKit.checkMark(c);
        UiKit.checked(adCheck, host.adBlock());
        final View[] adRow = new View[1];
        adRow[0] = UiKit.menuRow(c, R.drawable.ic_shield, adLabel(c, host), adCheck,
                () -> {
                    boolean on = !host.adBlock();
                    host.setAdBlock(on);
                    UiKit.checked(adCheck, on);
                    relabel(adRow[0], adLabel(c, host));
                    host.toastMsg(on ? R.string.adblock_on : R.string.adblock_off);
                });
        body.addView(adRow[0]);

        final ImageView stealthCheck = UiKit.checkMark(c);
        UiKit.checked(stealthCheck, host.stealthAds());
        body.addView(UiKit.menuRow(c, R.drawable.ic_shield, c.getString(R.string.menu_stealth_ads), stealthCheck,
                () -> {
                    boolean on = !host.stealthAds();
                    host.setStealthAds(on);
                    UiKit.checked(stealthCheck, on);
                    host.toastMsg(on ? R.string.stealth_on : R.string.stealth_off);
                }));

        final ImageView fixCheck = UiKit.checkMark(c);
        UiKit.checked(fixCheck, host.dateFix());
        body.addView(UiKit.menuRow(c, R.drawable.ic_calendar, c.getString(R.string.menu_date_fix), fixCheck,
                () -> {
                    boolean on = !host.dateFix();
                    host.setDateFix(on);
                    UiKit.checked(fixCheck, on);
                    host.toastMsg(on ? R.string.date_fix_on : R.string.date_fix_off);
                }));

        UiKit.divider(c, body);

        body.addView(UiKit.section(c, c.getString(R.string.section_save)));
        body.addView(UiKit.menuRow(c, R.drawable.ic_star, c.getString(R.string.menu_bookmarks_save), null,
                () -> { sheet.dismiss(); host.saveBookmark(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_star_on, c.getString(R.string.menu_bookmarks), null,
                () -> { sheet.dismiss(); host.showBookmarks(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_link, c.getString(R.string.quick_links), null,
                () -> { sheet.dismiss(); host.showQuickLinks(); }));

        UiKit.divider(c, body);

        body.addView(UiKit.section(c, c.getString(R.string.section_app)));
        body.addView(UiKit.menuRow(c, R.drawable.ic_history, c.getString(R.string.menu_history), null,
                () -> { sheet.dismiss(); host.showHistory(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_download, c.getString(R.string.menu_downloads), null,
                () -> { sheet.dismiss(); host.openDownloads(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_window_new, c.getString(R.string.menu_new_window), null,
                () -> { sheet.dismiss(); host.newWindow(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_windows, c.getString(R.string.open_windows), null,
                () -> { sheet.dismiss(); host.showWindows(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_settings, c.getString(R.string.menu_settings), null,
                () -> { sheet.dismiss(); host.openSettings(); }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_erase, c.getString(R.string.menu_clear_history), null,
                () -> { sheet.dismiss(); host.clearHistory(); }));

        body.addView(footer(c));
    }

    /** The ad-block row label carries the blocked count while it is on. */
    private static String adLabel(Context c, Host host) {
        if (!host.adBlock()) return c.getString(R.string.menu_adblock_off);
        return c.getString(R.string.menu_adblock_count, host.blockedCount());
    }

    private static void relabel(View row, String text) {
        try {
            if (row instanceof LinearLayout) {
                LinearLayout ll = (LinearLayout) row;
                for (int i = 0; i < ll.getChildCount(); i++) {
                    View ch = ll.getChildAt(i);
                    if (ch instanceof TextView) {
                        ((TextView) ch).setText(text);
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static LinearLayout header(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiKit.dp(c, 8), UiKit.dp(c, 4), UiKit.dp(c, 8), UiKit.dp(c, 10));

        row.addView(UiKit.iconChip(c, R.drawable.ic_globe, c.getColor(R.color.accent), 36, 19, true));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = UiKit.text(c, c.getString(R.string.app_name), 14, c.getColor(R.color.text), true);
        TextView sub = UiKit.text(c, c.getString(R.string.menu_title), 11.5f, c.getColor(R.color.text_dim), false);
        sub.setPadding(0, UiKit.dp(c, 2), 0, 0);
        texts.addView(title);
        texts.addView(sub);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(UiKit.dp(c, 11));
        row.addView(texts, tp);
        return row;
    }

    private static TextView footer(Context c) {
        TextView t = UiKit.text(c, c.getString(R.string.design_by), 10.5f, c.getColor(R.color.text_dim), false);
        t.setTypeface(Typeface.DEFAULT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, UiKit.dp(c, 16), 0, UiKit.dp(c, 6));
        return t;
    }
}
