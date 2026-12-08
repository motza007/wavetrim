package com.pmdeveloper.wavetrim;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public class AppShareProvider extends ContentProvider {
    public static final String AUTHORITY = "com.pmdeveloper.wavetrim.share";
    public static File getExportsDir(Context context) {
        File dir = new File(context.getFilesDir(), "exports");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }
    public static Uri buildUri(String fileName) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("exports").appendPath(fileName).build();
    }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) {
        String s = uri != null ? uri.toString().toLowerCase() : "";
        if (s.endsWith(".pdf")) return "application/pdf";
        if (s.endsWith(".mp4")) return "video/mp4";
        if (s.endsWith(".wav")) return "audio/wav";
        if (s.endsWith(".png")) return "image/png";
        if (s.endsWith(".xlsx")) return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        return "audio/wav";
    }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null) throw new FileNotFoundException("No context");
        String name = uri.getLastPathSegment();
        if (name == null || name.contains("..") || name.contains("/")) throw new FileNotFoundException("Invalid");
        File file = new File(getExportsDir(ctx), name);
        if (!file.exists()) throw new FileNotFoundException(file.getAbsolutePath());
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context ctx = getContext();
        String name = uri.getLastPathSegment();
        long size = 0L;
        if (ctx != null && name != null && !name.contains("..")) {
            File f = new File(getExportsDir(ctx), name);
            if (f.exists()) size = f.length();
        }
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cur = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = name;
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = size;
        }
        cur.addRow(row);
        return cur;
    }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] sa) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] sa) { return 0; }
}
