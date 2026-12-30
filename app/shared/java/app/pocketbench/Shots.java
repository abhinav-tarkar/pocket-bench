package app.pocketbench;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/** Lends the camera app one empty file at a time. Not open to other apps unless we grant that one file. */
public final class Shots extends ContentProvider {
    static File dir(Context c) {
        File d = new File(c.getCacheDir(), "shots");
        d.mkdirs();
        return d;
    }

    /** A new address for one photo. Photos older than an hour are removed first. */
    static Uri fresh(Context c) {
        File[] old = dir(c).listFiles();
        long now = System.currentTimeMillis();
        if (old != null) for (File f : old) if (now - f.lastModified() > 3600000L) f.delete();
        return Uri.parse("content://" + c.getPackageName() + ".shots/photo-" + now + ".jpg");
    }

    static File file(Context c, Uri u) {
        String n = u.getLastPathSegment();
        return n != null && n.matches("photo-\\d{1,19}\\.jpg") ? new File(dir(c), n) : null;
    }

    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri u) { return "image/jpeg"; }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        File f = file(getContext(), u);
        if (f == null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }

    @Override public Cursor query(Uri u, String[] want, String w, String[] a, String s) {
        File f = file(getContext(), u);
        if (want == null) want = new String[] {"_display_name", "_size"};
        MatrixCursor m = new MatrixCursor(want);
        if (f == null) return m;
        Object[] row = new Object[want.length];
        for (int i = 0; i < want.length; i++) row[i] = "_display_name".equals(want[i]) ? f.getName() : "_size".equals(want[i]) ? (Object) f.length() : null;
        m.addRow(row);
        return m;
    }

    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String w, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String w, String[] a) { return 0; }
}
