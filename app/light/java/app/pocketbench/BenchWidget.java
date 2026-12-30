package app.pocketbench;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONException;
import org.json.JSONObject;

/** Home-screen widget: four tools and one line of news. It only reads a saved line of text and never starts the page or the AI. */
public final class BenchWidget extends AppWidgetProvider {
    private static final String REFRESH = "app.pocketbench.REFRESH";
    private static final int[] SPOTS = {R.id.w_text, R.id.w_cut, R.id.w_pdf, R.id.w_qr};
    private static final String[] TOOLS = {"image-text", "remove-background", "images-to-pdf", "qr-read"};

    static void save(Context c, String json) {
        c.getSharedPreferences("widget", Context.MODE_PRIVATE).edit().putString("state", json).apply();
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        draw(c, m, m.getAppWidgetIds(new ComponentName(c, BenchWidget.class)));
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c, m, ids); }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { draw(c, m, new int[] {id}); }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (REFRESH.equals(i.getAction())) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            draw(c, m, m.getAppWidgetIds(new ComponentName(c, BenchWidget.class)));
        }
    }

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        String[] line = lines(c);
        for (int id : ids) {
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
            for (int k = 0; k < SPOTS.length; k++) {
                v.setOnClickPendingIntent(SPOTS[k], PendingIntent.getActivity(c, 10 + k, Links.tool(c, TOOLS[k]), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                v.setViewVisibility(SPOTS[k], k < 2 || w >= 180 ? View.VISIBLE : View.GONE);
            }
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(c, "app.pocketbench.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.w_title, PendingIntent.getActivity(c, 1, home, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.w_refresh, PendingIntent.getBroadcast(c, 2, new Intent(REFRESH).setClass(c, BenchWidget.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            v.setTextViewText(R.id.w_line1, line[0]);
            v.setTextViewText(R.id.w_line2, line[1]);
            v.setViewVisibility(R.id.w_head, h >= 100 ? View.VISIBLE : View.GONE);
            v.setViewVisibility(R.id.w_news, h >= 140 ? View.VISIBLE : View.GONE);
            m.updateAppWidget(id, v);
        }
    }

    /** What the page last reported, and the free space right now. */
    static String[] lines(Context c) {
        String last = "", ai = "AI tools built in";
        int made = 0;
        try {
            JSONObject o = new JSONObject(c.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("state", "{}"));
            last = o.optString("last", "");
            made = o.optInt("made", 0);
            ai = o.optString("ai", ai);
        } catch (JSONException e) {
            // keep the plain text
        }
        String room = Formatter.formatShortFileSize(c, c.getFilesDir().getUsableSpace()) + " free";
        return new String[] {ai + " · " + room, last.isEmpty() ? "Pick a tool to start" : "Last used: " + last + (made > 0 ? " · " + made + (made == 1 ? " file saved" : " files saved") : "")};
    }
}
