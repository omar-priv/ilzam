package com.ilzam.study;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * يخدم ملفات التطبيق لتطبيق الكاميرا (صورة) وللمشاركة (نسخة احتياطية).
 * مسارات: content://com.ilzam.study.shots/<اسم الصورة>  و  .../backup/<اسم الملف>
 */
public class ShotProvider extends ContentProvider {

    public static final String AUTH = "com.ilzam.study.shots";

    public static Uri uriFor(Context c, String name) {
        return new Uri.Builder().scheme("content").authority(AUTH).appendPath(name).build();
    }

    public static Uri backupUri(Context c, String name) {
        return new Uri.Builder().scheme("content").authority(AUTH)
                .appendPath("backup").appendPath(name).build();
    }

    private File resolve(Uri uri) {
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.size() >= 2 && "backup".equals(seg.get(0))) {
            File d = Backup.dir(getContext());
            return new File(d, seg.get(1));
        }
        String name = uri.getLastPathSegment();
        return new File(Photos.dir(getContext()), name == null ? "" : name);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        String p = uri.getLastPathSegment();
        if (p != null && p.toLowerCase().endsWith(".zip")) return "application/zip";
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f = resolve(uri);
        String[] cols = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor mc = new MatrixCursor(cols, 1);
        mc.addRow(new Object[]{f.getName(), f.length()});
        return mc;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        return ParcelFileDescriptor.open(f,
                ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_READ_WRITE);
    }
}
