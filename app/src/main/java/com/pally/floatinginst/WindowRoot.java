package com.pally.floatinginst;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;

/** Root of the floating window layout: wires the compact back/forward/reload row to the live WebView. */
public class WindowRoot extends FrameLayout {

    public WindowRoot(Context c) {
        super(c);
    }

    public WindowRoot(Context c, AttributeSet a) {
        super(c, a);
    }

    public WindowRoot(Context c, AttributeSet a, int defStyle) {
        super(c, a, defStyle);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        wire(R.id.btnNavBack, 0);
        wire(R.id.btnNavForward, 1);
        wire(R.id.btnNavReload, 2);
    }

    private WebView current() {
        View container = findViewById(R.id.webContainer);
        if (!(container instanceof FrameLayout)) return null;
        FrameLayout frame = (FrameLayout) container;
        for (int i = 0; i < frame.getChildCount(); i++) {
            View v = frame.getChildAt(i);
            if (v instanceof WebView) return (WebView) v;
        }
        return null;
    }

    private void wire(int id, final int action) {
        View v = findViewById(id);
        if (v == null) return;
        v.setOnClickListener(x -> {
            WebView w = current();
            if (w == null) return;
            if (action == 0) {
                if (w.canGoBack()) w.goBack();
            } else if (action == 1) {
                if (w.canGoForward()) w.goForward();
            } else {
                w.reload();
            }
        });
    }
}
