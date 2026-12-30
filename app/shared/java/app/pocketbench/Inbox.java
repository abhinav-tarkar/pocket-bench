package app.pocketbench;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Parcelable;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Files handed over by the share sheet or "Open with". The page reads them from https://localhost/_in/<n>. */
public final class Inbox {
    private static final List<Uri> FILES = new ArrayList<Uri>();
    private static final int MOST = 40;

    private Inbox() {}

    /** Returns true when the intent carried at least one file. */
    public static synchronized boolean offer(Context c, Intent i) {
        if (i == null || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return false;
        List<Uri> got = new ArrayList<Uri>();
        try {
            collect(c, i, got);
        } catch (RuntimeException e) {
            return false; // another app sent something broken on purpose or by accident; it must not close this one
        }
        if (got.isEmpty()) return false;
        FILES.clear();
        FILES.addAll(got);
        return true;
    }

    private static void collect(Context c, Intent i, List<Uri> got) {
        String a = i.getAction();
        if (Intent.ACTION_SEND.equals(a)) {
            add(c, got, i.getParcelableExtra(Intent.EXTRA_STREAM));
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(a)) {
            ArrayList<Parcelable> l = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (l != null) for (Parcelable p : l) add(c, got, p);
        } else if (Intent.ACTION_VIEW.equals(a)) {
            add(c, got, i.getData());
        }
    }

    private static void add(Context c, List<Uri> l, Parcelable p) {
        if (p instanceof Uri && l.size() < MOST && foreign((Uri) p, c.getPackageName())) l.add((Uri) p);
    }

    /** Only content:// from other apps. A file:// address, or one of our own, could be a trick to read this app's private files. */
    static boolean foreign(Uri u, String me) {
        return ContentResolver.SCHEME_CONTENT.equals(u.getScheme()) && foreign(u.getAuthority(), me);
    }

    // "10@app.pocketbench.shots" reaches the same provider as "app.pocketbench.shots", so the part before @ is ignored
    static boolean foreign(String authority, String me) {
        if (authority == null) return false;
        String who = authority.substring(authority.lastIndexOf('@') + 1);
        return !who.isEmpty() && !who.equals(me) && !who.startsWith(me + ".");
    }

    /** Name, type and size of each waiting file. */
    public static synchronized String list(Context c) {
        JSONArray out = new JSONArray();
        for (int n = 0; n < FILES.size(); n++) {
            Uri u = FILES.get(n);
            String name = "Shared file " + (n + 1);
            long size = -1;
            Cursor q = null;
            try {
                q = c.getContentResolver().query(u, new String[] {"_display_name", "_size"}, null, null, null);
                if (q != null && q.moveToFirst()) {
                    if (!q.isNull(0)) name = q.getString(0);
                    if (!q.isNull(1)) size = q.getLong(1);
                }
            } catch (RuntimeException e) {
                // some apps do not answer; the file itself may still open
            } finally {
                if (q != null) q.close();
            }
            String type = null;
            try {
                type = c.getContentResolver().getType(u);
            } catch (RuntimeException e) {
                // the page works the type out from the name
            }
            try {
                out.put(new JSONObject().put("n", n).put("name", name).put("type", type == null ? "" : type).put("size", size));
            } catch (JSONException e) {
                // cannot happen: none of the values is a number that JSON lacks
            }
        }
        return out.toString();
    }

    public static InputStream open(Context c, int n) throws FileNotFoundException {
        Uri u;
        synchronized (Inbox.class) {
            if (n < 0 || n >= FILES.size()) throw new FileNotFoundException();
            u = FILES.get(n);
        }
        try {
            InputStream s = c.getContentResolver().openInputStream(u);
            if (s == null) throw new FileNotFoundException();
            return s;
        } catch (SecurityException e) {
            throw new FileNotFoundException();
        }
    }

    public static synchronized void clear() {
        FILES.clear();
    }
}
