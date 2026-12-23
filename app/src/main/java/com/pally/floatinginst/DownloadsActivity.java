package com.pally.floatinginst;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The in-app downloads screen: opened from the menu, the notification and Settings. */
public class DownloadsActivity extends Activity {
    private LinearLayout list;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean visible;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeMode.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        try {
            registerReceiver(receiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
        } catch (Exception ignored) {}
        refresh();
        h.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        visible = false;
        h.removeCallbacks(tick);
        try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        super.onPause();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!visible) return;
            refresh();
            h.postDelayed(this, 1000);
        }
    };

    private View build() {
        int pad = UiKit.dp(this, 14);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 14), pad, UiKit.dp(this, 4));
        header.addView(UiKit.iconButton(this, R.drawable.ic_back, 20, getColor(R.color.text), this::finish));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = UiKit.text(this, getString(R.string.menu_downloads), 18, getColor(R.color.text), true);
        TextView sub = UiKit.text(this, getString(R.string.downloads_folder_value), 11.5f,
                getColor(R.color.text_dim), false);
        sub.setPadding(0, UiKit.dp(this, 2), 0, 0);
        titles.addView(title);
        titles.addView(sub);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(UiKit.dp(this, 8));
        header.addView(titles, tp);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, UiKit.dp(this, 8), pad, UiKit.dp(this, 26));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        content.addView(list);
        return root;
    }

    private void refresh() {
        if (list == null) return;
        List<DownloadItem> items = Downloads.list(this);
        list.removeAllViews();
        if (items.isEmpty()) {
            list.addView(UiKit.empty(this, getString(R.string.dl_empty)));
            return;
        }
        for (DownloadItem d : items) list.addView(DownloadUi.row(this, d, this::refresh));
    }
}
