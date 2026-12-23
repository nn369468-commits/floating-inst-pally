package com.pally.floatinginst;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Keeps the saved downloads in step with the system DownloadManager. */
public class DownloadReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(action)) {
            Downloads.syncFromSystem(context);
        } else if (DownloadManager.ACTION_NOTIFICATION_CLICKED.equals(action)) {
            try {
                Intent i = new Intent(context, DownloadsActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
            } catch (Exception ignored) {}
        }
    }
}
