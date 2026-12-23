package com.pally.floatinginst;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.res.XmlResourceParser;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Framework-only file provider (no androidx): hands files under the folders declared in
 * res/xml/file_paths.xml to other apps through a temporary read grant. It never writes.
 */
public class FileShareProvider extends ContentProvider {

    private static final class Root {
        final String name;
        final File dir;

        Root(String name, File dir) {
            this.name = name;
            this.dir = dir;
        }
    }

    private static List<Root> cachedRoots;

    /** Maps a file inside one of the shared folders to its content:// URI. */
    public static Uri getUriForFile(Context ctx, File file) {
        String authority = ctx.getPackageName() + ".files";
        try {
            File canonical = file.getCanonicalFile();
            for (Root r : roots(ctx)) {
                String base = r.dir.getCanonicalPath();
                String path = canonical.getPath();
                if (path.startsWith(base + File.separator)) {
                    String rel = path.substring(base.length() + 1);
                    Uri.Builder b = new Uri.Builder().scheme("content").authority(authority).appendPath(r.name);
                    for (String seg : rel.split(File.separator)) {
                        if (!seg.isEmpty()) b.appendPath(seg);
                    }
                    return b.build();
                }
            }
        } catch (Exception ignored) {}
        throw new IllegalArgumentException("not in a shared folder: " + file);
    }

    private static synchronized List<Root> roots(Context ctx) {
        if (cachedRoots != null) return cachedRoots;
        List<Root> out = new ArrayList<>();
        try {
            ProviderInfo info = ctx.getPackageManager()
                    .getProviderInfo(new android.content.ComponentName(ctx, FileShareProvider.class),
                            PackageManager.GET_META_DATA);
            int resId = info.metaData == null ? 0 : info.metaData.getInt("android.support.FILE_PROVIDER_PATHS", 0);
            if (resId != 0) {
                XmlResourceParser x = ctx.getResources().getXml(resId);
                int event = x.getEventType();
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        String tag = x.getName();
                        String name = x.getAttributeValue(null, "name");
                        String path = x.getAttributeValue(null, "path");
                        File base = baseDir(ctx, tag);
                        if (base != null && name != null && !name.isEmpty()) {
                            while (path != null && path.endsWith("/") && path.length() > 0) {
                                path = path.substring(0, path.length() - 1);
                            }
                            File dir = (path == null || path.isEmpty() || ".".equals(path))
                                    ? base : new File(base, path);
                            out.add(new Root(name, dir));
                        }
                    }
                    event = x.next();
                }
            }
        } catch (Exception ignored) {}
        cachedRoots = out;
        return out;
    }

    private static File baseDir(Context ctx, String tag) {
        switch (tag) {
            case "files-path": return ctx.getFilesDir();
            case "cache-path": return ctx.getCacheDir();
            case "external-path": return Environment.getExternalStorageDirectory();
            case "external-files-path": return ctx.getExternalFilesDir(null);
            case "external-cache-path": return ctx.getExternalCacheDir();
            default: return null;
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File fileFor(Uri uri) throws FileNotFoundException {
        List<String> segs = uri.getPathSegments();
        if (segs == null || segs.size() < 2) throw new FileNotFoundException("bad uri");
        String rootName = segs.get(0);
        Root root = null;
        for (Root r : roots(getContext())) {
            if (r.name.equals(rootName)) { root = r; break; }
        }
        if (root == null) throw new FileNotFoundException("unknown root");
        File f = root.dir;
        for (int i = 1; i < segs.size(); i++) f = new File(f, segs.get(i));
        try {
            String base = root.dir.getCanonicalPath();
            String canon = f.getCanonicalPath();
            if (!canon.startsWith(base + File.separator)) throw new FileNotFoundException("outside root");
            return new File(canon);
        } catch (java.io.IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && mode.contains("w")) throw new FileNotFoundException("read only");
        File f = fileFor(uri);
        if (!f.exists() || !f.isFile()) throw new FileNotFoundException(uri.toString());
        try {
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (Exception e) {
            throw new FileNotFoundException(e.getMessage());
        }
    }

    @Override
    public String getType(Uri uri) {
        try {
            File f = fileFor(uri);
            String name = f.getName();
            int dot = name.lastIndexOf('.');
            if (dot > 0 && dot < name.length() - 1) {
                String ext = name.substring(dot + 1).toLowerCase(Locale.US);
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (mime == null) mime = DownloadNames.mimeFromExt(ext);
                if (mime != null) return mime;
            }
        } catch (Exception ignored) {}
        return "application/octet-stream";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
                        String sortOrder) {
        File f;
        try {
            f = fileFor(uri);
        } catch (FileNotFoundException e) {
            return null;
        }
        if (projection == null) {
            projection = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        }
        String[] cols = new String[projection.length];
        Object[] vals = new Object[projection.length];
        for (int i = 0; i < projection.length; i++) {
            String col = projection[i];
            cols[i] = col;
            if (OpenableColumns.DISPLAY_NAME.equals(col)) vals[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(col)) vals[i] = f.length();
            else vals[i] = null;
        }
        MatrixCursor c = new MatrixCursor(cols, 1);
        c.addRow(vals);
        return c;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }
}
