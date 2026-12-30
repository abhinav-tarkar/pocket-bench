package app.pocketbench;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.WebView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** What the page can ask the phone to do, as window.PBApp. The page is only ever our own files, so no other site can call it. */
public final class Native {
    public static final int ASK_SAVE = 7102;
    private static final String FOLDER = "Pocket Bench";

    /** The screen that holds the page. */
    public interface Host {
        Activity activity();
        /** "light" or "full". */
        String kind();
        /** True once after Android had to close the page to free memory. */
        boolean crashed();
        /** The page's news for the widget, as JSON. */
        void state(String json);
        /** Colour behind the status and navigation bars. */
        void bars(int colour, boolean darkIcons);
    }

    private static final class Save {
        OutputStream out;
        Uri uri;
        File file;
        long bytes;
    }

    private final Host host;
    private final Context app;
    private static final int MOST = 8;
    private final Map<String, Save> open = new HashMap<String, Save>();
    private final Set<String> ours = Collections.synchronizedSet(new HashSet<String>());
    private int next = 0;

    public Native(Host h) {
        host = h;
        app = h.activity().getApplicationContext();
    }

    @JavascriptInterface public String info() {
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(m);
        JSONObject o = new JSONObject();
        try {
            PackageInfo p = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            // phones report a little less than is on the box, so a "4 GB" phone says about 3.7
            o.put("version", p.versionName).put("code", p.versionCode).put("kind", host.kind())
                .put("mem", Math.round(m.totalMem / 1e9 * 10) / 10.0).put("low", am.isLowRamDevice())
                .put("android", Build.VERSION.RELEASE).put("crash", host.crashed())
                .put("dark", (app.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
        return o.toString();
    }

    // ---------- saving into Downloads/Pocket Bench ----------

    /** Returns "id:<n>", "ask" while the permission question is on screen, or "no:<reason>". */
    @JavascriptInterface public synchronized String saveBegin(String name) {
        if (Build.VERSION.SDK_INT < 29 && app.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            ui(new Runnable() { @Override public void run() {
                host.activity().requestPermissions(new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, ASK_SAVE);
            }});
            return "ask";
        }
        if (open.size() >= MOST) return "no:Too many files are being saved at once.";
        String n = tidy(name);
        Save s = new Save();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put("_display_name", n);
                v.put("mime_type", type(n));
                v.put("relative_path", Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
                v.put("is_pending", 1);
                s.uri = app.getContentResolver().insert(Uri.parse("content://media/external/downloads"), v);
                if (s.uri == null) return "no:Android did not allow a new file.";
                s.out = app.getContentResolver().openOutputStream(s.uri);
            } else {
                File d = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER);
                if (!d.isDirectory() && !d.mkdirs()) return "no:The Downloads folder could not be opened.";
                s.file = free(d, n);
                s.out = new FileOutputStream(s.file);
            }
            if (s.out == null) throw new IOException();
        } catch (IOException e) {
            drop(s);
            return "no:The file could not be created.";
        } catch (RuntimeException e) {
            drop(s);
            return "no:The file could not be created.";
        }
        String id = String.valueOf(++next);
        open.put(id, s);
        return "id:" + id;
    }

    @JavascriptInterface public synchronized boolean saveChunk(String id, String b64) {
        Save s = open.get(id);
        if (s == null) return false;
        try {
            byte[] b = Base64.decode(b64, Base64.DEFAULT);
            s.out.write(b);
            s.bytes += b.length;
            return true;
        } catch (IOException e) {
            saveCancel(id);
            return false;
        }
    }

    /** Checks the size, makes the file visible and returns its address, or "" when it is not complete. */
    @JavascriptInterface public synchronized String saveEnd(String id, String size) {
        Save s = open.remove(id);
        if (s == null) return "";
        try {
            s.out.flush();
            s.out.close();
            s.out = null;
            if (s.bytes != Long.parseLong(size)) throw new IOException("short file");
            if (s.uri != null) {
                ContentValues v = new ContentValues();
                v.put("is_pending", 0);
                app.getContentResolver().update(s.uri, v, null, null);
            } else {
                s.uri = scan(s.file);
            }
        } catch (IOException e) {
            drop(s);
            return "";
        } catch (RuntimeException e) {
            drop(s);
            return "";
        }
        String u = s.uri == null ? "saved" : s.uri.toString();
        ours.add(u);
        return u;
    }

    /** Removes files that were never finished, when the page goes away in the middle of saving. */
    public synchronized void close() {
        for (Save s : open.values()) drop(s);
        open.clear();
    }

    @JavascriptInterface public synchronized void saveCancel(String id) {
        Save s = open.remove(id);
        if (s != null) drop(s);
    }

    private void drop(Save s) {
        try {
            if (s.out != null) s.out.close();
        } catch (IOException e) {
            // already broken
        }
        try {
            if (s.uri != null) app.getContentResolver().delete(s.uri, null, null);
        } catch (RuntimeException e) {
            // Android clears unfinished files by itself after a week
        }
        if (s.file != null) s.file.delete();
    }

    private Uri scan(File f) {
        final Uri[] got = new Uri[1];
        final CountDownLatch done = new CountDownLatch(1);
        MediaScannerConnection.scanFile(app, new String[] {f.getPath()}, null, new MediaScannerConnection.OnScanCompletedListener() {
            @Override public void onScanCompleted(String path, Uri u) {
                got[0] = u;
                done.countDown();
            }
        });
        try {
            done.await(4, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return got[0];
    }

    static File free(File dir, String n) {
        File f = new File(dir, n);
        int dot = n.lastIndexOf('.');
        String a = dot > 0 ? n.substring(0, dot) : n, b = dot > 0 ? n.substring(dot) : "";
        for (int i = 1; f.exists(); i++) f = new File(dir, a + " (" + i + ")" + b);
        return f;
    }

    /** A safe file name: no folders, no hidden files, no characters that Android refuses. */
    static String tidy(String n) {
        n = n == null ? "" : n.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "-").trim();
        while (n.startsWith(".")) n = n.substring(1);
        if (n.length() > 120) {
            int dot = n.lastIndexOf('.');
            String end = dot > 0 && n.length() - dot <= 10 ? n.substring(dot) : "";
            n = n.substring(0, 120 - end.length()) + end;
        }
        return n.isEmpty() ? "file" : n;
    }

    // An unknown ending is stored as plain bytes, because Android would otherwise add a second ending to the name
    static String type(String n) {
        int dot = n.lastIndexOf('.');
        String t = dot < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(dot + 1).toLowerCase(java.util.Locale.ROOT));
        return t == null ? "application/octet-stream" : t;
    }

    // ---------- opening and sharing what was just saved ----------

    @JavascriptInterface public boolean open(String uri) {
        if (!ours.contains(uri) || !uri.startsWith("content://")) return false;
        Uri u = Uri.parse(uri);
        String t = app.getContentResolver().getType(u);
        return go(new Intent(Intent.ACTION_VIEW).setDataAndType(u, t).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Open with");
    }

    @JavascriptInterface public boolean share(String json) {
        ArrayList<Uri> l = new ArrayList<Uri>();
        String type = null;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                String s = a.getString(i);
                if (!ours.contains(s) || !s.startsWith("content://")) continue;
                Uri u = Uri.parse(s);
                String t = app.getContentResolver().getType(u);
                l.add(u);
                type = type == null || type.equals(t) ? t : "*/*";
            }
        } catch (JSONException e) {
            return false;
        }
        if (l.isEmpty()) return false;
        Intent i = new Intent(l.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE).setType(type == null ? "*/*" : type);
        if (l.size() == 1) i.putExtra(Intent.EXTRA_STREAM, l.get(0));
        else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, l);
        ClipData c = ClipData.newRawUri("", l.get(0));
        for (int n = 1; n < l.size(); n++) c.addItem(new ClipData.Item(l.get(n)));
        i.setClipData(c);
        return go(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share");
    }

    private boolean go(final Intent i, final String title) {
        ui(new Runnable() { @Override public void run() {
            try {
                host.activity().startActivity(Intent.createChooser(i, title));
            } catch (ActivityNotFoundException e) {
                // the chooser itself tells the person that no app can open it
            }
        }});
        return true;
    }

    // ---------- small things ----------

    @JavascriptInterface public void copy(final String text) {
        ui(new Runnable() { @Override public void run() {
            ((ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Pocket Bench", text));
        }});
    }

    @JavascriptInterface public String inbox() { return Inbox.list(app); }

    @JavascriptInterface public void inboxDone() { Inbox.clear(); }

    @JavascriptInterface public void state(String json) {
        if (json != null && json.length() < 2000) host.state(json);
    }

    @JavascriptInterface public void bars(final String hex, final boolean darkIcons) {
        if (!hex.matches("#[0-9a-fA-F]{6}")) return;
        ui(new Runnable() { @Override public void run() { host.bars(Color.parseColor(hex), darkIcons); }});
    }

    private void ui(Runnable r) { host.activity().runOnUiThread(r); }

    /** Runs a function of the page if it is there. */
    public static void call(WebView w, String fn, String arg) {
        if (w != null) w.evaluateJavascript("window." + fn + "&&" + fn + "(" + arg + ")", null);
    }
}
