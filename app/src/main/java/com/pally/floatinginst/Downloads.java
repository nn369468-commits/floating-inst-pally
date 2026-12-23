package com.pally.floatinginst;

import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.webkit.CookieManager;

import org.json.JSONArray;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * App-facing download list over Android's system DownloadManager. Downloads are enqueued in the
 * system service, so they keep going when the floating window closes, when FloatingService stops
 * or when this app's process is gone; the system notification shows their real progress.
 */
final class Downloads {
    private static final String PREF = "downloads";
    private static final String KEY = "items";
    private static final int MAX_ROWS = 50;

    private static final Object LOCK = new Object();
    private static final List<DownloadItem> items = new ArrayList<>();
    private static Context app;
    private static boolean loaded = false;
    private static long lastSave = 0;

    private Downloads() {}

    private static DownloadManager dm() {
        return (DownloadManager) app.getSystemService(Context.DOWNLOAD_SERVICE);
    }

    // ---------- list ----------

    static List<DownloadItem> list(Context ctx) {
        synchronized (LOCK) {
            init(ctx);
            syncAllLocked();
            List<DownloadItem> out = new ArrayList<>();
            for (DownloadItem d : items) out.add(d.copy());
            return out;
        }
    }

    static boolean hasActive(Context ctx) {
        synchronized (LOCK) {
            init(ctx);
            syncAllLocked();
            for (DownloadItem d : items) if (d.active()) return true;
            return false;
        }
    }

    /** Refresh every saved row from the system DownloadManager. */
    static void syncFromSystem(Context ctx) {
        synchronized (LOCK) {
            init(ctx);
            syncAllLocked();
            save(true);
        }
    }

    private static void init(Context ctx) {
        if (loaded) return;
        app = ctx.getApplicationContext();
        loaded = true;
        try {
            JSONArray a = new JSONArray(prefs().getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) items.add(DownloadItem.fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) {}
        // Anything still marked active without a mirrored system download is left over from the
        // old in-process transfer and can only be restarted.
        for (DownloadItem d : items) {
            if (d.active() && d.dmId == 0) {
                d.state = DownloadItem.PAUSED;
                d.message = app.getString(R.string.dl_interrupted);
            }
        }
        try { app.stopService(new android.content.Intent(app, DownloadService.class)); } catch (Exception ignored) {}
        syncAllLocked();
        save(true);
    }

    private static SharedPreferences prefs() {
        return app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static void save(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastSave < 1000) return;
        lastSave = now;
        try {
            JSONArray a = new JSONArray();
            for (DownloadItem d : items) a.put(d.toJson());
            prefs().edit().putString(KEY, a.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static DownloadItem find(long id) {
        for (DownloadItem d : items) if (d.id == id) return d;
        return null;
    }

    // ---------- system sync ----------

    private static void syncAllLocked() {
        DownloadManager m = dm();
        if (m == null) return;
        boolean changed = false;
        for (DownloadItem d : items) {
            if (d.dmId == 0) continue;
            if (DownloadItem.DONE.equals(d.state) || DownloadItem.CANCELLED.equals(d.state)) continue;
            if (syncOneLocked(m, d)) changed = true;
        }
        if (changed) save(false);
    }

    private static boolean syncOneLocked(DownloadManager m, DownloadItem d) {
        Cursor c = null;
        try {
            c = m.query(new DownloadManager.Query().setFilterById(d.dmId));
            if (c == null) return false;
            if (!c.moveToFirst()) {
                if (d.active()) {
                    d.state = DownloadItem.FAILED;
                    d.message = app.getString(R.string.dl_hint_missing);
                    d.dmId = 0;
                    return true;
                }
                return false;
            }
            int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            String before = d.state + "/" + d.done + "/" + d.total + "/" + d.message + "/" + d.savedUri;
            if (total >= 0) d.total = total;
            if (done >= 0) d.done = done;
            switch (status) {
                case DownloadManager.STATUS_PENDING:
                    d.state = DownloadItem.QUEUED;
                    d.message = "";
                    break;
                case DownloadManager.STATUS_RUNNING:
                    d.state = DownloadItem.RUNNING;
                    d.message = "";
                    break;
                case DownloadManager.STATUS_PAUSED:
                    d.state = DownloadItem.PAUSED;
                    d.message = app.getString(R.string.dl_paused_by_system);
                    break;
                case DownloadManager.STATUS_SUCCESSFUL:
                    d.state = DownloadItem.DONE;
                    d.message = "";
                    if (d.total <= 0) d.total = d.done;
                    d.done = d.total;
                    String uri = resolveSavedUri(m, c, d);
                    if (uri != null && !uri.isEmpty()) d.savedUri = uri;
                    break;
                case DownloadManager.STATUS_FAILED:
                    d.state = DownloadItem.FAILED;
                    d.message = failureMessage(c);
                    break;
                default:
                    break;
            }
            String after = d.state + "/" + d.done + "/" + d.total + "/" + d.message + "/" + d.savedUri;
            return !before.equals(after);
        } catch (Exception ignored) {
            return false;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) {}
        }
    }

    private static String resolveSavedUri(DownloadManager m, Cursor c, DownloadItem d) {
        try {
            int idx = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
            String local = idx >= 0 ? c.getString(idx) : null;
            if (local != null && !local.isEmpty()) return local;
        } catch (Exception ignored) {}
        try {
            Uri u = m.getUriForDownloadedFile(d.dmId);
            if (u != null) return u.toString();
        } catch (Exception ignored) {}
        try {
            File f = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), d.name);
            if (f.exists()) return f.getAbsolutePath();
        } catch (Exception ignored) {}
        return "";
    }

    private static String failureMessage(Cursor c) {
        int reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
        switch (reason) {
            case DownloadManager.ERROR_INSUFFICIENT_SPACE: return app.getString(R.string.dl_hint_space);
            case DownloadManager.ERROR_DEVICE_NOT_FOUND: return app.getString(R.string.dl_hint_storage);
            case DownloadManager.ERROR_FILE_ALREADY_EXISTS: return app.getString(R.string.dl_file_exists);
            case DownloadManager.ERROR_CANNOT_RESUME: return app.getString(R.string.dl_cant_resume);
            case DownloadManager.ERROR_FILE_ERROR: return app.getString(R.string.dl_hint_storage);
            case DownloadManager.ERROR_UNKNOWN:
            case DownloadManager.ERROR_TIMEOUT:
            case DownloadManager.ERROR_CONNECT:
            case DownloadManager.ERROR_HTTP_DATA_ERROR:
            case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                return app.getString(R.string.dl_hint_network);
            default:
                if (reason >= 400 && reason <= 599) {
                    String hint = (reason == 401 || reason == 403) ? app.getString(R.string.dl_hint_denied)
                            : (reason == 404 || reason == 410) ? app.getString(R.string.dl_hint_missing) : "";
                    return "HTTP " + reason + (hint.isEmpty() ? "" : " - " + hint);
                }
                return app.getString(R.string.dl_st_failed) + " (" + reason + ")";
        }
    }

    // ---------- actions ----------

    static long enqueue(Context ctx, String url, String userAgent, String referer, String name, String mime) {
        DownloadItem d = new DownloadItem();
        synchronized (LOCK) {
            init(ctx);
            d.id = System.currentTimeMillis() * 1000 + (long) (Math.random() * 1000);
            d.url = url;
            d.userAgent = userAgent == null ? "" : userAgent;
            d.referer = referer == null ? "" : referer;
            d.name = name;
            d.mime = mime;
            d.time = System.currentTimeMillis();
            items.add(0, d);
            trim();
            save(true);
        }
        start(ctx, d.id);
        return d.id;
    }

    private static void trim() {
        while (items.size() > MAX_ROWS) {
            int idx = -1;
            for (int i = items.size() - 1; i >= 0; i--) {
                DownloadItem it = items.get(i);
                if (!it.active() && !DownloadItem.DONE.equals(it.state)) { idx = i; break; }
            }
            if (idx < 0) return;
            items.remove(idx);
        }
    }

    private static void start(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null || d.dmId != 0) return;
            DownloadManager m = dm();
            if (m == null) {
                d.state = DownloadItem.FAILED;
                d.message = ctx.getString(R.string.dl_hint_storage);
                save(true);
                return;
            }
            try {
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(d.url));
                String name = uniqueName(d.name);
                d.name = name;
                req.setTitle(name);
                req.setMimeType(d.mime);
                String host = Uri.parse(d.url).getHost();
                req.setDescription(host == null ? "" : host);
                if (!d.userAgent.isEmpty()) req.addRequestHeader("User-Agent", d.userAgent);
                if (!d.referer.isEmpty()) req.addRequestHeader("Referer", d.referer);
                try {
                    String ck = CookieManager.getInstance().getCookie(d.url);
                    if (ck != null && !ck.isEmpty()) req.addRequestHeader("Cookie", ck);
                } catch (Exception ignored) {}
                req.setAllowedOverMetered(true);
                req.setAllowedOverRoaming(true);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                long dmId = m.enqueue(req);
                d.dmId = dmId;
                d.state = DownloadItem.QUEUED;
                d.message = "";
                d.done = 0;
                d.total = -1;
                d.savedUri = "";
            } catch (Exception e) {
                d.state = DownloadItem.FAILED;
                d.message = e.getClass().getSimpleName()
                        + (e.getMessage() != null ? ": " + e.getMessage() : "");
                d.dmId = 0;
            }
            save(true);
        }
    }

    private static String uniqueName(String name) {
        try {
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File f = new File(dir, name);
            if (!f.exists()) return name;
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            String ext = dot > 0 ? name.substring(dot) : "";
            for (int i = 1; i < 1000; i++) {
                String candidate = base + " (" + i + ")" + ext;
                if (!new File(dir, candidate).exists()) return candidate;
            }
        } catch (Exception ignored) {}
        return name;
    }

    /** Stops the system download (no public pause in DownloadManager); resuming starts it over. */
    static void pause(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null) return;
            boolean wasActive = d.active();
            if (d.dmId != 0) {
                try {
                    DownloadManager m = dm();
                    if (m != null) m.remove(d.dmId);
                } catch (Exception ignored) {}
                d.dmId = 0;
            }
            if (wasActive) {
                d.state = DownloadItem.PAUSED;
                d.message = app.getString(R.string.dl_paused_hint);
                save(true);
            }
        }
    }

    static void resume(Context ctx, long id) {
        boolean restart;
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null || d.active()) return;
            if (!DownloadItem.PAUSED.equals(d.state) && !DownloadItem.FAILED.equals(d.state)) return;
            if (d.dmId != 0) {
                // System-paused (waiting for the network): the download is still queued in DownloadManager.
                d.state = DownloadItem.QUEUED;
                d.message = "";
                save(true);
                return;
            }
            d.done = 0;
            d.total = -1;
            d.message = "";
            d.savedUri = "";
            restart = true;
        }
        if (restart) start(ctx, id);
    }

    /** Start again from zero. */
    static void restart(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null || d.active()) return;
            if (d.dmId != 0) {
                try {
                    DownloadManager m = dm();
                    if (m != null) m.remove(d.dmId);
                } catch (Exception ignored) {}
                d.dmId = 0;
            }
            d.done = 0;
            d.total = -1;
            d.message = "";
            d.savedUri = "";
            save(true);
        }
        start(ctx, id);
    }

    /** Stops the system download and clears the partial file; the row stays so it can be retried. */
    static void cancel(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null) return;
            boolean wasDone = DownloadItem.DONE.equals(d.state);
            if (d.dmId != 0) {
                try {
                    DownloadManager m = dm();
                    if (m != null) m.remove(d.dmId);
                } catch (Exception ignored) {}
                d.dmId = 0;
            }
            if (!wasDone) {
                d.state = DownloadItem.CANCELLED;
                d.done = 0;
                d.total = -1;
                d.message = "";
                d.savedUri = "";
                save(true);
            }
        }
    }

    static void remove(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null) return;
            if (d.dmId != 0 && !DownloadItem.DONE.equals(d.state)) {
                try {
                    DownloadManager m = dm();
                    if (m != null) m.remove(d.dmId);
                } catch (Exception ignored) {}
            }
            items.remove(d);
            save(true);
        }
    }

    /** A readable content URI for a finished download: the system URI, or the file provider for a path. */
    static Uri uriFor(Context ctx, DownloadItem d) {
        if (d == null || d.savedUri == null || d.savedUri.isEmpty()) return null;
        try {
            if (d.savedUri.startsWith("content:")) return Uri.parse(d.savedUri);
            String path = d.savedUri.startsWith("file:") ? Uri.parse(d.savedUri).getPath() : d.savedUri;
            if (path == null || path.isEmpty()) return null;
            return FileShareProvider.getUriForFile(ctx, new File(path));
        } catch (Exception e) {
            return null;
        }
    }

    /** Deletes the saved file and its row. Returns false when the file could not be removed. */
    static boolean deleteFile(Context ctx, long id) {
        synchronized (LOCK) {
            init(ctx);
            DownloadItem d = find(id);
            if (d == null) return false;
            boolean removed = false;
            if (d.dmId != 0) {
                try {
                    DownloadManager m = dm();
                    if (m != null) removed = m.remove(d.dmId) > 0;
                } catch (Exception ignored) {}
            }
            if (!removed) {
                String uri = d.savedUri == null ? "" : d.savedUri;
                if (uri.isEmpty()) {
                    removed = true;
                } else if (uri.startsWith("content:")) {
                    try {
                        app.getContentResolver().delete(Uri.parse(uri), null, null);
                        removed = true;
                    } catch (Exception e) {
                        removed = false;
                    }
                } else {
                    String path = uri.startsWith("file:") ? Uri.parse(uri).getPath() : uri;
                    try {
                        File f = new File(path == null ? "" : path);
                        removed = !f.exists() || f.delete();
                    } catch (Exception e) {
                        removed = false;
                    }
                }
            }
            if (!removed) return false;
            items.remove(d);
            save(true);
            return true;
        }
    }
}
