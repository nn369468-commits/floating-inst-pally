package com.pally.floatinginst;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** The downloads screen: one card per transfer, refreshed once a second while open. */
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
            DownloadsDialog d = new DownloadsDialog(ctx);
            d.open();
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

    private int dp(int v) { return (int) (v * ctx.getResources().getDisplayMetrics().density); }

    static String size(long b) {
        if (b < 1024) return b + " B";
        double k = b / 1024.0;
        if (k < 1024) return String.format(Locale.US, "%.0f KB", k);
        double m = k / 1024.0;
        if (m < 1024) return String.format(Locale.US, "%.1f MB", m);
        return String.format(Locale.US, "%.2f GB", m / 1024.0);
    }

    /** Keeps numbers and Latin file text from reordering inside Arabic sentences. */
    private static String iso(String t) {
        return android.text.BidiFormatter.getInstance(true).unicodeWrap(t);
    }

    private String status(DownloadItem d) {
        String sz = iso(d.total > 0 ? size(d.done) + " / " + size(d.total) : size(d.done));
        switch (d.state) {
            case DownloadItem.QUEUED: return ctx.getString(R.string.dl_st_queued);
            case DownloadItem.RUNNING:
                return ctx.getString(R.string.dl_st_running) + " " + sz
                        + (d.total > 0 ? " " + iso((int) (d.done * 100 / d.total) + "%") : "");
            case DownloadItem.PAUSED:
                return ctx.getString(R.string.dl_st_paused) + " " + sz
                        + (d.message.isEmpty() ? "" : " - " + iso(d.message));
            case DownloadItem.DONE: return ctx.getString(R.string.dl_st_done) + " " + iso(size(d.total > 0 ? d.total : d.done));
            case DownloadItem.CANCELLED: return ctx.getString(R.string.dl_st_cancelled);
            case DownloadItem.CHOICE: return ctx.getString(R.string.dl_cant_resume);
            default: return ctx.getString(R.string.dl_st_failed) + ": " + iso(d.message)
                    + (d.done > 0 ? " - " + iso(size(d.done)) : "");
        }
    }

    /** The list view with the given rows (used by the preview render; no live data). */
    static View previewList(Context ctx, List<DownloadItem> rows) {
        DownloadsDialog d = new DownloadsDialog(ctx);
        d.fill(rows);
        return d.list;
    }

    private void refresh() { fill(Downloads.list(ctx)); }

    private void fill(List<DownloadItem> items) {
        list.removeAllViews();
        if (items.isEmpty()) {
            list.addView(UiKit.empty(ctx, ctx.getString(R.string.dl_empty)));
            return;
        }
        for (DownloadItem d : items) list.addView(row(d));
    }

    private View row(DownloadItem d) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.outline(ctx, ctx.getColor(R.color.card2), 16, ctx.getColor(R.color.stroke), 1));
        card.setPadding(dp(12), dp(11), dp(12), dp(9));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(UiKit.iconChip(ctx, R.drawable.ic_download, ctx.getColor(R.color.accent), 30, 16, true));

        TextView name = UiKit.text(ctx, iso(d.name), 12.5f, ctx.getColor(R.color.text), true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        np.setMarginStart(dp(10));
        top.addView(name, np);
        card.addView(top);

        if (!DownloadItem.DONE.equals(d.state) && !DownloadItem.CANCELLED.equals(d.state)) {
            ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(1000);
            if (d.total > 0) pb.setProgress((int) (d.done * 1000 / d.total));
            else pb.setIndeterminate(d.active());
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(ctx.getColor(R.color.accent)));
            pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(ctx.getColor(R.color.stroke)));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
            pp.setMargins(0, dp(9), 0, dp(4));
            card.addView(pb, pp);
        }

        LinearLayout bottom = new LinearLayout(ctx);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);

        TextView st = UiKit.text(ctx, status(d), 11.5f, ctx.getColor(R.color.text_dim), false);
        st.setSingleLine(true);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sp.setMarginStart(dp(2));
        bottom.addView(st, sp);

        final long id = d.id;
        switch (d.state) {
            case DownloadItem.QUEUED:
            case DownloadItem.RUNNING:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_pause, 15,
                        ctx.getColor(R.color.text), () -> Downloads.pause(ctx, id)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> Downloads.cancel(ctx, id)));
                break;
            case DownloadItem.PAUSED:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_play, 15,
                        ctx.getColor(R.color.accent), () -> Downloads.resume(ctx, id)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> Downloads.cancel(ctx, id)));
                break;
            case DownloadItem.CHOICE:
                bottom.addView(actionText(ctx.getString(R.string.dl_restart_zero), () -> Downloads.restart(ctx, id)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> Downloads.cancel(ctx, id)));
                break;
            case DownloadItem.FAILED:
                if (d.done > 0 && !d.validator.isEmpty()) {
                    bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_play, 15,
                            ctx.getColor(R.color.accent), () -> Downloads.resume(ctx, id)));
                }
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_reload, 15,
                        ctx.getColor(R.color.text), () -> Downloads.restart(ctx, id)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> Downloads.cancel(ctx, id)));
                break;
            case DownloadItem.CANCELLED:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_reload, 15,
                        ctx.getColor(R.color.text), () -> Downloads.restart(ctx, id)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_erase, 15,
                        ctx.getColor(R.color.text_dim), () -> Downloads.remove(ctx, id)));
                break;
            case DownloadItem.DONE:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_folder, 15,
                        ctx.getColor(R.color.text), () -> openFile(d)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_erase, 15,
                        ctx.getColor(R.color.text_dim), () -> Downloads.remove(ctx, id)));
                break;
            default: break;
        }
        card.addView(bottom);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(8);
        card.setLayoutParams(clp);
        return card;
    }

    private TextView actionText(String label, final Runnable click) {
        TextView t = UiKit.pill(ctx, label, false);
        t.setTextSize(11);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setOnClickListener(v -> click.run());
        return t;
    }

    private void openFile(DownloadItem d) {
        try {
            if (d.savedUri.startsWith("content:")) {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(Uri.parse(d.savedUri), d.mime);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                ctx.startActivity(i);
            } else {
                Toast.makeText(ctx, ctx.getString(R.string.dl_saved_in, d.name), Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(ctx, R.string.dl_no_app, Toast.LENGTH_LONG).show();
        }
    }
}
