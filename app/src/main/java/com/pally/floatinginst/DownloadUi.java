package com.pally.floatinginst;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.BidiFormatter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;

/** Shared rows and wording for the downloads sheet and the in-app downloads screen. */
final class DownloadUi {
    private DownloadUi() {}

    static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density);
    }

    static String size(long b) {
        if (b < 1024) return b + " B";
        double k = b / 1024.0;
        if (k < 1024) return String.format(Locale.US, "%.0f KB", k);
        double m = k / 1024.0;
        if (m < 1024) return String.format(Locale.US, "%.1f MB", m);
        return String.format(Locale.US, "%.2f GB", m / 1024.0);
    }

    /** Keeps numbers and Latin file text from reordering inside Arabic sentences. */
    static String iso(String t) {
        return BidiFormatter.getInstance(true).unicodeWrap(t);
    }

    static String status(Context ctx, DownloadItem d) {
        String sz = iso(d.total > 0 ? size(d.done) + " / " + size(d.total) : size(d.done));
        switch (d.state) {
            case DownloadItem.QUEUED: return ctx.getString(R.string.dl_st_queued);
            case DownloadItem.RUNNING:
                return ctx.getString(R.string.dl_st_running) + " " + sz
                        + (d.total > 0 ? " " + iso((int) (d.done * 100 / d.total) + "%") : "");
            case DownloadItem.PAUSED:
                return ctx.getString(R.string.dl_st_paused) + " " + sz
                        + (d.message == null || d.message.isEmpty() ? "" : " - " + d.message);
            case DownloadItem.DONE:
                return ctx.getString(R.string.dl_st_done) + " " + iso(size(d.total > 0 ? d.total : d.done));
            case DownloadItem.CANCELLED: return ctx.getString(R.string.dl_st_cancelled);
            case DownloadItem.CHOICE: return ctx.getString(R.string.dl_cant_resume);
            default:
                return ctx.getString(R.string.dl_st_failed) + ": "
                        + (d.message == null ? "" : d.message);
        }
    }

    static View row(final Context ctx, final DownloadItem d, final Runnable onChange) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.outline(ctx, ctx.getColor(R.color.card2), 16,
                ctx.getColor(R.color.stroke), 1));
        card.setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 9));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(UiKit.iconChip(ctx, R.drawable.ic_download, ctx.getColor(R.color.accent), 30, 16, true));

        TextView name = UiKit.text(ctx, iso(d.name), 12.5f, ctx.getColor(R.color.text), true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        np.setMarginStart(dp(ctx, 10));
        top.addView(name, np);
        card.addView(top);

        if (!DownloadItem.DONE.equals(d.state) && !DownloadItem.CANCELLED.equals(d.state)) {
            ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(1000);
            if (d.total > 0) pb.setProgress((int) (d.done * 1000 / d.total));
            else pb.setIndeterminate(d.active());
            pb.setProgressTintList(ColorStateList.valueOf(ctx.getColor(R.color.accent)));
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(ctx.getColor(R.color.stroke)));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 4));
            pp.setMargins(0, dp(ctx, 9), 0, dp(ctx, 4));
            card.addView(pb, pp);
        }

        LinearLayout bottom = new LinearLayout(ctx);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);

        TextView st = UiKit.text(ctx, status(ctx, d), 11.5f, ctx.getColor(R.color.text_dim), false);
        st.setSingleLine(true);
        st.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sp.setMarginStart(dp(ctx, 2));
        bottom.addView(st, sp);

        final long id = d.id;
        final Runnable changed = () -> { if (onChange != null) onChange.run(); };
        switch (d.state) {
            case DownloadItem.QUEUED:
            case DownloadItem.RUNNING:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_pause, 15,
                        ctx.getColor(R.color.text), () -> { Downloads.pause(ctx, id); changed.run(); }));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> { Downloads.cancel(ctx, id); changed.run(); }));
                break;
            case DownloadItem.PAUSED:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_play, 15,
                        ctx.getColor(R.color.accent), () -> { Downloads.resume(ctx, id); changed.run(); }));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> { Downloads.cancel(ctx, id); changed.run(); }));
                break;
            case DownloadItem.CHOICE:
                bottom.addView(actionText(ctx, ctx.getString(R.string.dl_restart_zero),
                        () -> { Downloads.restart(ctx, id); changed.run(); }));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> { Downloads.cancel(ctx, id); changed.run(); }));
                break;
            case DownloadItem.FAILED:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_reload, 15,
                        ctx.getColor(R.color.text), () -> { Downloads.restart(ctx, id); changed.run(); }));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_close, 15,
                        ctx.getColor(R.color.danger), () -> { Downloads.cancel(ctx, id); changed.run(); }));
                break;
            case DownloadItem.CANCELLED:
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_reload, 15,
                        ctx.getColor(R.color.text), () -> { Downloads.restart(ctx, id); changed.run(); }));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_erase, 15,
                        ctx.getColor(R.color.text_dim), () -> { Downloads.remove(ctx, id); changed.run(); }));
                break;
            case DownloadItem.DONE:
                bottom.addView(actionText(ctx, ctx.getString(R.string.dl_open),
                        () -> DownloadActions.open(ctx, d)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_folder, 15,
                        ctx.getColor(R.color.text), () -> DownloadActions.openFolder(ctx, d)));
                bottom.addView(UiKit.iconButton(ctx, R.drawable.ic_erase, 15,
                        ctx.getColor(R.color.text_dim), () -> { Downloads.remove(ctx, id); changed.run(); }));
                break;
            default:
                break;
        }
        card.addView(bottom);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(ctx, 8);
        card.setLayoutParams(clp);
        if (DownloadItem.DONE.equals(d.state)) {
            card.setOnClickListener(v -> DownloadActions.show(ctx, d));
        }
        return card;
    }

    private static TextView actionText(Context ctx, String label, final Runnable click) {
        TextView t = UiKit.pill(ctx, label, false);
        t.setTextSize(11);
        t.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        t.setOnClickListener(v -> click.run());
        return t;
    }
}
