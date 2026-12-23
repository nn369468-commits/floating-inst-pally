package com.pally.floatinginst;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * What a finished download can do: open with the system chooser, share, reveal the Download folder,
 * or delete the saved file. Tapping a finished row in the downloads list opens these choices.
 */
final class DownloadActions {
    private DownloadActions() {}

    static void show(final Context ctx, final DownloadItem d) {
        final Sheet sheet = Sheet.open(ctx, 0.9f, 0.5f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(ctx, ctx.getString(R.string.dl_actions_title)));

        TextView sub = UiKit.text(ctx, d.name, 12f, ctx.getColor(R.color.text_dim), false);
        sub.setPadding(UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6), UiKit.dp(ctx, 10));
        body.addView(sub);

        addButton(body, UiKit.button(ctx, ctx.getString(R.string.dl_action_open), true),
                () -> { sheet.dismiss(); open(ctx, d); });
        addButton(body, UiKit.button(ctx, ctx.getString(R.string.dl_action_share), false),
                () -> { sheet.dismiss(); share(ctx, d); });
        addButton(body, UiKit.button(ctx, ctx.getString(R.string.dl_action_folder), false),
                () -> { sheet.dismiss(); openFolder(ctx, d); });
        addButton(body, UiKit.button(ctx, ctx.getString(R.string.dl_action_delete), false),
                () -> { sheet.dismiss(); confirmDelete(ctx, d); });
    }

    private static void addButton(LinearLayout body, TextView button, Runnable click) {
        button.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(UiKit.dp(button.getContext(), 8), UiKit.dp(button.getContext(), 4),
                UiKit.dp(button.getContext(), 8), UiKit.dp(button.getContext(), 4));
        body.addView(button, lp);
    }

    /** Opens the file with the system chooser (FileProvider / MediaStore content URI, read grant). */
    static void open(Context ctx, DownloadItem d) {
        Uri uri = Downloads.uriFor(ctx, d);
        if (uri == null) {
            Toast.makeText(ctx, R.string.dl_file_missing, Toast.LENGTH_LONG).show();
            return;
        }
        String mime = d.mime == null || d.mime.isEmpty() ? "application/octet-stream" : d.mime;
        FloatingService.minimizeAll(ctx);
        Intent view = new Intent(Intent.ACTION_VIEW);
        view.setDataAndType(uri, mime);
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            Intent chooser = Intent.createChooser(view, ctx.getString(R.string.dl_action_open));
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(chooser);
        } catch (Exception e) {
            Toast.makeText(ctx, R.string.dl_no_app, Toast.LENGTH_LONG).show();
        }
    }

    static void share(Context ctx, DownloadItem d) {
        Uri uri = Downloads.uriFor(ctx, d);
        if (uri == null) {
            Toast.makeText(ctx, R.string.dl_file_missing, Toast.LENGTH_LONG).show();
            return;
        }
        String mime = d.mime == null || d.mime.isEmpty() ? "application/octet-stream" : d.mime;
        FloatingService.minimizeAll(ctx);
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(ClipData.newRawUri(d.name, uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            Intent chooser = Intent.createChooser(send, ctx.getString(R.string.dl_action_share));
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(chooser);
        } catch (Exception e) {
            Toast.makeText(ctx, R.string.dl_no_app, Toast.LENGTH_LONG).show();
        }
    }

    /** Opens the public Downloads folder in the system file picker; falls back to a file manager. */
    static void openFolder(Context ctx, DownloadItem d) {
        openDownloadsFolder(ctx);
    }

    /** Same folder open, without needing a row (used from Settings). */
    static void openDownloadsFolder(Context ctx) {
        FloatingService.minimizeAll(ctx);
        Uri folder = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload");
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(folder, "vnd.android.document/directory");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (tryStart(ctx, i)) return;

        Uri root = Uri.parse("content://com.android.externalstorage.documents/root/primary");
        Intent i2 = new Intent(Intent.ACTION_VIEW);
        i2.setDataAndType(root, "vnd.android.document/directory");
        i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (tryStart(ctx, i2)) return;

        Toast.makeText(ctx, R.string.dl_no_folder_app, Toast.LENGTH_LONG).show();
    }

    private static boolean tryStart(Context ctx, Intent i) {
        try {
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void confirmDelete(final Context ctx, final DownloadItem d) {
        try {
            AlertDialog dialog = new AlertDialog.Builder(ctx)
                    .setTitle(R.string.dl_delete_title)
                    .setMessage(ctx.getString(R.string.dl_delete_msg, d.name))
                    .setPositiveButton(R.string.delete, (x, y) -> {
                        boolean ok = Downloads.deleteFile(ctx, d.id);
                        Toast.makeText(ctx, ok ? R.string.dl_deleted : R.string.dl_delete_failed,
                                Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            }
            dialog.show();
        } catch (Exception ignored) {}
    }
}
