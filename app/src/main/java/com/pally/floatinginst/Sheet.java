package com.pally.floatinginst;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** A floating card used for the window menu and every list dialog, in the app's own design. */
final class Sheet {

    private final Context context;
    private final Dialog dialog;
    private final LinearLayout body;

    private Sheet(Context c, Dialog d, LinearLayout body) {
        this.context = c;
        this.dialog = d;
        this.body = body;
    }

    static Sheet open(Context c, float widthFraction, float heightFraction, int gravity) {
        final Dialog dialog = new Dialog(c, android.R.style.Theme_Translucent_NoTitleBar);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(c.getColor(R.color.scrim));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.outline(c, c.getColor(R.color.card), 22, c.getColor(R.color.stroke), 1));
        int pad = UiKit.dp(c, 6);
        card.setPadding(pad, pad, pad, pad);
        card.setClickable(true);
        card.setElevation(UiKit.dp(c, 8));

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        int screenH = c.getResources().getDisplayMetrics().heightPixels;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                (int) (screenW * widthFraction), (int) (screenH * heightFraction), gravity);
        int margin = UiKit.dp(c, 10);
        lp.setMargins(margin, margin, margin, margin);
        root.addView(card, lp);

        root.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(root);
        dialog.show();
        Window shown = dialog.getWindow();
        if (shown != null) {
            shown.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }
        return new Sheet(c, dialog, body);
    }

    LinearLayout body() {
        return body;
    }

    void dismiss() {
        try {
            if (dialog.isShowing()) dialog.dismiss();
        } catch (Exception ignored) {}
    }

    void focusInput(final View input) {
        if (input == null) return;
        input.post(() -> {
            try {
                input.requestFocus();
                InputMethodManager imm = (InputMethodManager)
                        context.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            } catch (Exception ignored) {}
        });
    }
}
