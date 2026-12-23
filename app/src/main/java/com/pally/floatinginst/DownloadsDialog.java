package com.pally.floatinginst;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;

import java.util.List;

/** The downloads sheet shown from the floating window menu; refreshed once a second while open. */
final class DownloadsDialog {
    private final Context ctx;
    private final LinearLayout list;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Sheet sheet;
    private boolean open;

    private DownloadsDialog(Context ctx) {
        this.ctx = ctx;
        list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
    }

    static void show(Context ctx) {
        try {
            new DownloadsDialog(ctx).open();
        } catch (Exception ignored) {}
    }

    private void open() {
        sheet = Sheet.open(ctx, 0.94f, 0.84f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(ctx, ctx.getString(R.string.menu_downloads)));
        body.addView(list);
        sheet.setOnDismiss(() -> open = false);
        open = true;
        refresh();
        h.postDelayed(tick, 1000);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!open) return;
            refresh();
            h.postDelayed(this, 1000);
        }
    };

    private void refresh() {
        fill(Downloads.list(ctx));
    }

    private void fill(List<DownloadItem> items) {
        list.removeAllViews();
        if (items.isEmpty()) {
            list.addView(UiKit.empty(ctx, ctx.getString(R.string.dl_empty)));
            return;
        }
        for (DownloadItem d : items) list.addView(DownloadUi.row(ctx, d, this::refresh));
    }
}
