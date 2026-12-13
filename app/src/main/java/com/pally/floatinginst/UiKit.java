package com.pally.floatinginst;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small, dependency-free view helpers that keep every screen on the same design. */
final class UiKit {

    private UiKit() {}

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static int col(Context c, int res) {
        return c.getColor(res);
    }

    static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static GradientDrawable outline(Context c, int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable d = round(c, fill, radiusDp);
        d.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return d;
    }

    static RippleDrawable ripple(Context c, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x33808080), content, null);
    }

    static ImageView icon(Context c, int res, float sizeDp, int tint) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    static ImageView iconButton(Context c, int res, float sizeDp, int tint, final Runnable click) {
        ImageView v = icon(c, res, sizeDp, tint);
        int p = dp(c, 6);
        v.setPadding(p, p, p, p);
        float box = sizeDp + 12;
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, box), dp(c, box)));
        v.setBackground(ripple(c, round(c, Color.TRANSPARENT, box / 2f)));
        v.setOnClickListener(x -> click.run());
        return v;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static View menuRow(Context c, int iconRes, String label, ImageView check, final Runnable click) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 11), dp(c, 11), dp(c, 11), dp(c, 11));
        row.setBackground(ripple(c, round(c, Color.TRANSPARENT, 14)));

        row.addView(icon(c, iconRes, 19, col(c, R.color.text)));

        TextView t = text(c, label, 13.5f, col(c, R.color.text), false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(dp(c, 10));
        tp.setMarginEnd(dp(c, 10));
        row.addView(t, tp);

        if (check != null) row.addView(check);

        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> {
            if (click != null) click.run();
        });
        return row;
    }

    static View listRow(Context c, int iconRes, String primary, String secondary, final Runnable click) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 11), dp(c, 10), dp(c, 11), dp(c, 10));
        row.setBackground(ripple(c, round(c, Color.TRANSPARENT, 14)));

        if (iconRes != 0) row.addView(icon(c, iconRes, 17, col(c, R.color.text_dim)));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView p = text(c, primary, 13f, col(c, R.color.text), false);
        p.setSingleLine(true);
        p.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(p);
        if (secondary != null && !secondary.isEmpty()) {
            TextView s = text(c, secondary, 11f, col(c, R.color.text_dim), false);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(s);
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(iconRes != 0 ? dp(c, 10) : 0);
        row.addView(texts, tp);

        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> {
            if (click != null) click.run();
        });
        return row;
    }

    static ImageView checkMark(Context c) {
        ImageView v = icon(c, R.drawable.ic_check, 17, col(c, R.color.accent));
        v.setVisibility(View.INVISIBLE);
        return v;
    }

    static void checked(ImageView v, boolean on) {
        if (v != null) v.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
    }

    static void divider(Context c, LinearLayout parent) {
        View line = new View(c);
        line.setBackgroundColor(col(c, R.color.stroke));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.8f)));
        lp.setMargins(dp(c, 12), dp(c, 5), dp(c, 12), dp(c, 5));
        parent.addView(line, lp);
    }

    static TextView sectionTitle(Context c, String s) {
        TextView t = text(c, s, 11.5f, col(c, R.color.text_dim), true);
        t.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 6));
        return t;
    }

    static TextView empty(Context c, String s) {
        TextView t = text(c, s, 12.5f, col(c, R.color.text_dim), false);
        t.setPadding(dp(c, 12), dp(c, 14), dp(c, 12), dp(c, 14));
        return t;
    }

    static TextView pill(Context c, String label, boolean on) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(13);
        t.setTextColor(on ? col(c, R.color.on_accent) : col(c, R.color.text));
        t.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
        t.setBackground(on ? ripple(c, round(c, col(c, R.color.accent), 14))
                : ripple(c, outline(c, Color.TRANSPARENT, 14, col(c, R.color.stroke), 1)));
        return t;
    }

    static TextView button(Context c, String label, boolean primary) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(13.5f);
        t.setTextColor(primary ? col(c, R.color.on_accent) : col(c, R.color.text));
        t.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        t.setBackground(primary ? ripple(c, round(c, col(c, R.color.accent), 16))
                : ripple(c, outline(c, Color.TRANSPARENT, 16, col(c, R.color.stroke), 1)));
        t.setOnClickListener(null);
        return t;
    }

    static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(13.5f);
        e.setTextColor(col(c, R.color.text));
        e.setHintTextColor(col(c, R.color.text_dim));
        e.setSingleLine(true);
        e.setBackground(outline(c, col(c, R.color.input), 16, col(c, R.color.stroke), 1));
        e.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        return e;
    }
}
