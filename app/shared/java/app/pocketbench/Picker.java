package app.pocketbench;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import java.util.LinkedHashSet;
import java.util.Set;

/** The file button: the phone's own file list, plus the camera when a picture is wanted. */
public final class Picker {
    public static final int REQUEST = 7101;
    private ValueCallback<Uri[]> waiting;
    private Uri shot;

    public boolean show(Activity a, ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams p) {
        finish(null);
        waiting = cb;
        Set<String> types = types(p.getAcceptTypes());
        boolean pictures = types.isEmpty(), many = p.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;
        for (String t : types) if (t.startsWith("image/")) pictures = true;
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType(types.size() == 1 ? types.iterator().next() : "*/*");
        if (types.size() > 1) pick.putExtra(Intent.EXTRA_MIME_TYPES, types.toArray(new String[types.size()]));
        pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many);
        Intent ask = Intent.createChooser(pick, "Choose a file");
        shot = null;
        if (pictures) {
            shot = Shots.fresh(a);
            Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, shot);
            cam.setClipData(ClipData.newRawUri("", shot));
            cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ask.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[] {cam});
        }
        try {
            a.startActivityForResult(ask, REQUEST);
            return true;
        } catch (ActivityNotFoundException e) {
            waiting = null;
            return false;
        }
    }

    /** ".pdf,image/*" as a set of types. Empty means any file, also when one ending is unknown to this phone. */
    static Set<String> types(String[] accept) {
        Set<String> out = new LinkedHashSet<String>();
        if (accept == null) return out;
        for (String group : accept) for (String raw : group.split(",")) {
            String t = raw.trim().toLowerCase(java.util.Locale.ROOT);
            if (t.isEmpty()) continue;
            if (t.startsWith(".")) t = MimeTypeMap.getSingleton().getMimeTypeFromExtension(t.substring(1));
            if (t == null || t.equals("*/*")) return new LinkedHashSet<String>();
            out.add(t);
        }
        return out;
    }

    /** Call from onActivityResult. Returns false when the result belongs to someone else. */
    public boolean result(Activity a, int request, int code, Intent data) {
        if (request != REQUEST) return false;
        Uri[] got = null;
        if (code == Activity.RESULT_OK) {
            if (data != null && data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                ClipData c = data.getClipData();
                java.util.List<Uri> l = new java.util.ArrayList<Uri>();
                for (int i = 0; i < c.getItemCount(); i++) if (safe(a, c.getItemAt(i).getUri())) l.add(c.getItemAt(i).getUri());
                if (!l.isEmpty()) got = l.toArray(new Uri[l.size()]);
            } else if (data != null && safe(a, data.getData())) {
                got = new Uri[] {data.getData()};
            }
            java.io.File f = shot == null ? null : Shots.file(a, shot);
            if (got == null && f != null && f.length() > 0) got = new Uri[] {shot};
        }
        finish(got);
        return true;
    }

    // Any app can offer itself as a file list. One that answers with the address of our own private files gets nothing.
    private boolean safe(Activity a, Uri u) {
        return u != null && (u.equals(shot) || Inbox.foreign(u, a.getPackageName()));
    }

    private void finish(Uri[] got) {
        ValueCallback<Uri[]> w = waiting;
        waiting = null;
        if (w != null) w.onReceiveValue(got);
    }
}
