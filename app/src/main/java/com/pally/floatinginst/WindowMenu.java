package com.pally.floatinginst;

import android.content.Context;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** The per-window menu: every action one tap away, in the app's own card design. */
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
        final Sheet sheet = Sheet.open(c, 0.76f, 0.86f, Gravity.TOP | Gravity.END);
        LinearLayout body = sheet.body();

        body.addView(UiKit.menuRow(c, R.drawable.ic_back, c.getString(R.string.menu_back), null, () -> {
            sheet.dismiss();
            host.goBack();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_forward, c.getString(R.string.menu_forward), null, () -> {
            sheet.dismiss();
            host.goForward();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_reload, c.getString(R.string.menu_reload), null, () -> {
            sheet.dismiss();
            host.reload();
        }));

        UiKit.divider(c, body);

        body.addView(UiKit.menuRow(c, R.drawable.ic_copy, c.getString(R.string.menu_copy_link), null, () -> {
            sheet.dismiss();
            host.copyLink();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_translate, c.getString(R.string.menu_translate), null, () -> {
            sheet.dismiss();
            host.translate();
        }));

        UiKit.divider(c, body);

        final ImageView desktopCheck = UiKit.checkMark(c);
        UiKit.checked(desktopCheck, host.desktop());
        body.addView(UiKit.menuRow(c, R.drawable.ic_desktop, c.getString(R.string.menu_desktop), desktopCheck, () -> {
            boolean on = !host.desktop();
            host.setDesktop(on);
            UiKit.checked(desktopCheck, on);
            host.toastMsg(on ? R.string.desktop_on : R.string.desktop_off);
        }));

        final ImageView adCheck = UiKit.checkMark(c);
        UiKit.checked(adCheck, host.adBlock());
        body.addView(UiKit.menuRow(c, R.drawable.ic_shield, c.getString(R.string.adblock_default), adCheck, () -> {
            boolean on = !host.adBlock();
            host.setAdBlock(on);
            UiKit.checked(adCheck, on);
            host.toastMsg(on ? R.string.adblock_on : R.string.adblock_off);
        }));

        final ImageView fixCheck = UiKit.checkMark(c);
        UiKit.checked(fixCheck, host.dateFix());
        body.addView(UiKit.menuRow(c, R.drawable.ic_calendar, c.getString(R.string.menu_date_fix), fixCheck, () -> {
            boolean on = !host.dateFix();
            host.setDateFix(on);
            UiKit.checked(fixCheck, on);
            host.toastMsg(on ? R.string.date_fix_on : R.string.date_fix_off);
        }));

        UiKit.divider(c, body);

        body.addView(UiKit.menuRow(c, R.drawable.ic_history, c.getString(R.string.menu_history), null, () -> {
            sheet.dismiss();
            host.showHistory();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_erase, c.getString(R.string.menu_clear_history), null, () -> {
            sheet.dismiss();
            host.clearHistory();
        }));

        UiKit.divider(c, body);

        body.addView(UiKit.menuRow(c, R.drawable.ic_settings, c.getString(R.string.menu_settings), null, () -> {
            sheet.dismiss();
            host.openSettings();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_download, c.getString(R.string.menu_downloads), null, () -> {
            sheet.dismiss();
            host.openDownloads();
        }));

        UiKit.divider(c, body);

        body.addView(UiKit.menuRow(c, R.drawable.ic_window_new, c.getString(R.string.menu_new_window), null, () -> {
            sheet.dismiss();
            host.newWindow();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_windows, c.getString(R.string.open_windows), null, () -> {
            sheet.dismiss();
            host.showWindows();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_link, c.getString(R.string.quick_links), null, () -> {
            sheet.dismiss();
            host.showQuickLinks();
        }));

        UiKit.divider(c, body);

        body.addView(UiKit.menuRow(c, R.drawable.ic_star, c.getString(R.string.menu_bookmarks_save), null, () -> {
            sheet.dismiss();
            host.saveBookmark();
        }));
        body.addView(UiKit.menuRow(c, R.drawable.ic_star_on, c.getString(R.string.menu_bookmarks), null, () -> {
            sheet.dismiss();
            host.showBookmarks();
        }));
    }
}
