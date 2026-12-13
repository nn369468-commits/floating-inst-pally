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

/** One design language for every screen: tokens, radii, rows and buttons. */
final class UiKit {

    private static final int PRESS = 0x2E808080;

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

    static GradientDrawable gradient(Context c, int from, int to, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static RippleDrawable ripple(Context c, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(PRESS), content, null);
    }

    /** A rounded press state with an invisible fill, for rows that carry no surface of their own. */
    static RippleDrawable press(Context c, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(PRESS),
                round(c, Color.TRANSPARENT, radiusDp), round(c, Color.BLACK, radiusDp));
    }

    static RippleDrawable pressCircle(Context c) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.BLACK);
        return new RippleDrawable(ColorStateList.valueOf(PRESS), round(c, Color.TRANSPARENT, 400), mask);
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
        float box = Math.max(32f, sizeDp + 14f);
        ImageView v = icon(c, res, sizeDp, tint);
        int p = dp(c, (box - sizeDp) / 2f);
        v.setPadding(p, p, p, p);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, box), dp(c, box)));
        v.setBackground(pressCircle(c));
        if (click != null) v.setOnClickListener(x -> click.run());
        return v;
    }

    /** A small rounded tile holding one line icon. */
    static LinearLayout iconChip(Context c, int res, int tint, float boxDp, float iconDp, boolean soft) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(round(c, col(c, soft ? R.color.accent_soft : R.color.card2), boxDp * 0.34f));
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        box.addView(iv, new LinearLayout.LayoutParams(dp(c, iconDp), dp(c, iconDp)));
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(c, boxDp), dp(c, boxDp)));
        return box;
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
        row.setPadding(dp(c, 6), dp(c, 6), dp(c, 8), dp(c, 6));
        row.setBackground(press(c, 14));

        row.addView(iconChip(c, iconRes, col(c, R.color.text), 30, 17, false));

        TextView t = text(c, label, 13.5f, col(c, R.color.text), false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(dp(c, 11));
        tp.setMarginEnd(dp(c, 8));
        row.addView(t, tp);

        if (check != null) row.addView(check);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 1);
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> {
            if (click != null) click.run();
        });
        return row;
    }

    static View listRow(Context c, int iconRes, String primary, String secondary, final Runnable click) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 6), dp(c, 9), dp(c, 6), dp(c, 9));
        row.setBackground(press(c, 14));

        if (iconRes != 0) row.addView(iconChip(c, iconRes, col(c, R.color.accent), 30, 16, true));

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
            s.setPadding(0, dp(c, 2), 0, 0);
            texts.addView(s);
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(iconRes != 0 ? dp(c, 11) : dp(c, 5));
        row.addView(texts, tp);

        if (click != null) row.setOnClickListener(v -> click.run());
        wrap.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View line = new View(c);
        line.setBackgroundColor(col(c, R.color.stroke));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f)));
        lp.setMargins(dp(c, 46), 0, dp(c, 12), 0);
        wrap.addView(line, lp);

        return wrap;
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
        lp.setMargins(dp(c, 14), dp(c, 4), dp(c, 14), dp(c, 4));
        parent.addView(line, lp);
    }

    /** A screen title inside a sheet. */
    static TextView sectionTitle(Context c, String s) {
        TextView t = text(c, s, 16.5f, col(c, R.color.text), true);
        t.setPadding(dp(c, 6), dp(c, 10), dp(c, 6), dp(c, 8));
        return t;
    }

    /** A small label above a group of rows or inside a card. */
    static TextView section(Context c, String s) {
        TextView t = text(c, s, 10.5f, col(c, R.color.text_dim), true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(c, 10), dp(c, 14), dp(c, 10), dp(c, 4));
        return t;
    }

    static TextView empty(Context c, String s) {
        TextView t = text(c, s, 12.5f, col(c, R.color.text_dim), false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 26), dp(c, 16), dp(c, 26));
        return t;
    }

    static TextView pill(Context c, String label, boolean on) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setTextSize(13);
        t.setTextColor(on ? col(c, R.color.on_accent) : col(c, R.color.text));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(c, 8), dp(c, 9), dp(c, 8), dp(c, 9));
        t.setBackground(on ? ripple(c, round(c, col(c, R.color.accent), 13))
                : ripple(c, outline(c, col(c, R.color.card2), 13, col(c, R.color.stroke), 1)));
        return t;
    }

    static TextView button(Context c, String label, boolean primary) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(primary ? col(c, R.color.on_accent) : col(c, R.color.text));
        t.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13));
        t.setBackground(primary ? ripple(c, round(c, col(c, R.color.accent), 16))
                : ripple(c, outline(c, col(c, R.color.card2), 16, col(c, R.color.stroke), 1)));
        return t;
    }

    static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(13.5f);
        e.setTextColor(col(c, R.color.text));
        e.setHintTextColor(col(c, R.color.text_dim));
        e.setSingleLine(true);
        e.setBackground(outline(c, col(c, R.color.input), 15, col(c, R.color.stroke), 1));
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        return e;
    }

    static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(outline(c, col(c, R.color.card), 20, col(c, R.color.stroke), 1));
        int p = dp(c, 14);
        box.setPadding(p, p, p, p);
        return box;
    }
}
