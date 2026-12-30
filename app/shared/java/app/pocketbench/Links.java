package app.pocketbench;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Turns pocketbench://tool/<id> into the page address "#<id>", and back. Anything else is ignored. */
public final class Links {
    private Links() {}

    /** Returns "" when the address does not name a tool. */
    public static String hash(Intent i) {
        if (i == null || i.getData() == null) return "";
        return hash(i.getData().toString());
    }

    public static String hash(String address) {
        String p = "pocketbench://tool/";
        if (address == null || !address.startsWith(p)) return "";
        String id = address.substring(p.length());
        return id.matches("[a-z0-9-]{1,40}") ? "#" + id : "";
    }

    /** An intent that opens one tool. The class is named, so no other app can receive it. */
    public static Intent tool(Context c, String id) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse("pocketbench://tool/" + id))
            .setClassName(c, "app.pocketbench.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
