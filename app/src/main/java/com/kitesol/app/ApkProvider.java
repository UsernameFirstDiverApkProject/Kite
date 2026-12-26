package com.kitesol.app;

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
 * 1.9.4：只读分享已下载的更新包（update.apk），供系统安装器以 content:// 方式读取。
 * 不导出（exported=false），只能通过带 FLAG_GRANT_READ_URI_PERMISSION 的 URI 临时授权访问。
 */
public final class ApkProvider extends ContentProvider {
    public static final String AUTHORITY = "com.kitesol.app.updates";
    public static final String NAME = "update.apk";

    public static File fileOf(Context c) {
        File dir = new File(c.getCacheDir(), "updates");
        return new File(dir, NAME);
    }

    public static Uri uriOf(Context c) {
        File dir = new File(c.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(NAME).build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        if (uri == null || !NAME.equals(uri.getLastPathSegment())) throw new FileNotFoundException("not found");
        Context c = getContext();
        if (c == null) throw new FileNotFoundException("no context");
        File f = fileOf(c);
        if (!f.exists() || !f.isFile()) throw new FileNotFoundException("not found");
        return f;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && mode.contains("w")) throw new FileNotFoundException("read only");
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolve(uri);
            MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            c.addRow(new Object[]{NAME, f.length()});
            return c;
        } catch (Exception e) {
            return null;
        }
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
}
