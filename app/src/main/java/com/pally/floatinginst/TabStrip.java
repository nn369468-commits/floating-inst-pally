package com.pally.floatinginst;

import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds the rounded tab chips shown above the navigation row. */
final class TabStrip {
    interface Listener {
        void onSelect(int index);
        void onClose(int index);
    }

    private TabStrip() {}

    /** Chip label: page title, else host, else "new page". */
    static String label(Context ctx, String title, String url) {
        if (title != null && !title.isEmpty()) return title;
        if (url != null && !url.isEmpty()) {
            String h = Uri.parse(url).getHost();
            if (h != null) return h;
        }
        return ctx.getString(R.string.new_tab);
    }

    /** Returns the active chip (so the caller can scroll to it). */
    static View bind(Context ctx, LinearLayout strip, String[] labels, int active,
                     float density, Listener l) {
        strip.removeAllViews();
        View activeChip = null;
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean on = i == active;

            LinearLayout chip = new LinearLayout(ctx);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, (int) (30 * density));
            clp.setMarginEnd((int) (5 * density));
            chip.setLayoutParams(clp);
            chip.setPadding((int) (11 * density), 0, (int) (5 * density), 0);

            TextView label = new TextView(ctx);
            label.setText(labels[i]);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setMaxWidth((int) (118 * density));
            label.setTextSize(11.5f);
            label.setTextColor(ctx.getColor(on ? R.color.on_accent : R.color.text_dim));
            chip.addView(label);

            if (labels.length > 1) {
                ImageView x = new ImageView(ctx);
                x.setImageResource(R.drawable.ic_close);
                x.setColorFilter(ctx.getColor(on ? R.color.on_accent : R.color.text_dim));
                x.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int box = (int) (18 * density);
                LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(box, box);
                xlp.setMarginStart((int) (6 * density));
                x.setPadding((int) (3 * density), (int) (3 * density), (int) (3 * density), (int) (3 * density));
                x.setContentDescription(ctx.getString(R.string.tab_close));
                if (l != null) {
                    final int ci = idx;
                    x.setOnClickListener(v -> l.onClose(ci));
                }
                chip.addView(x, xlp);
            }

            if (l != null) {
                final int si = idx;
                chip.setOnClickListener(v -> l.onSelect(si));
            }
            strip.addView(chip);
            if (on) activeChip = chip;
        }
        return activeChip;
    }
}
