package app.pocketbench;

import android.content.Context;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import java.util.ArrayList;
import java.util.List;

/** The four tools that appear when the app icon is held down. */
final class Shortcuts {
    private Shortcuts() {}

    static void set(Context c) {
        String[] id = {"image-text", "remove-background", "images-to-pdf", "qr-read"};
        int[] name = {R.string.s_text, R.string.s_cut, R.string.s_pdf, R.string.s_qr}, more = {R.string.l_text, R.string.l_cut, R.string.l_pdf, R.string.l_qr};
        int[] icon = {R.drawable.i_text, R.drawable.i_cut, R.drawable.i_pdf, R.drawable.i_qr};
        List<ShortcutInfo> l = new ArrayList<ShortcutInfo>();
        for (int i = 0; i < id.length; i++) l.add(new ShortcutInfo.Builder(c, id[i]).setShortLabel(c.getString(name[i])).setLongLabel(c.getString(more[i])).setIcon(Icon.createWithResource(c, icon[i])).setIntent(Links.tool(c, id[i])).build());
        try {
            ShortcutManager m = c.getSystemService(ShortcutManager.class);
            if (m != null) m.setDynamicShortcuts(l);
        } catch (RuntimeException e) {
            // some launchers have no shortcuts; the app works without them
        }
    }
}
