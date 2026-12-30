package app.pocketbench;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/** One screen that shows the website stored inside the app. */
public final class MainActivity extends Activity implements Native.Host {
    private FrameLayout root;
    private WebView web;
    private final Picker picker = new Picker();
    private boolean crashed;
    private Native phone;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        root = new FrameLayout(this);
        root.setBackgroundColor(night() ? 0xFF0F1013 : Color.WHITE);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                int[] c = cutout(i);
                v.setPadding(Math.max(i.getSystemWindowInsetLeft(), c[0]), Math.max(i.getSystemWindowInsetTop(), c[1]), Math.max(i.getSystemWindowInsetRight(), c[2]), Math.max(i.getSystemWindowInsetBottom(), c[3]));
                return i.consumeSystemWindowInsets();
            }
        });
        setContentView(root);
        bars(night() ? 0xFF0F1013 : Color.WHITE, !night());
        SharedPreferences p = getSharedPreferences("shell", MODE_PRIVATE);
        crashed = p.getBoolean("crashed", false);
        long now = System.currentTimeMillis();
        int times = now - p.getLong("at", 0) < 60000 ? p.getInt("times", 0) : 0;
        p.edit().putBoolean("crashed", false).apply();
        if (crashed && times >= 3) {
            stop("Android closed the page several times. Close other apps, or update “Android System WebView” in the Play Store, then open Pocket Bench again.");
            return;
        }
        String hash = saved == null ? "" : saved.getString("hash", "");
        if (saved == null) {
            Inbox.offer(this, getIntent());
            hash = Links.hash(getIntent());
        }
        try {
            start(hash);
            if (saved == null) Shortcuts.set(this);
        } catch (RuntimeException e) {
            // Android throws here while WebView is being updated, or when it is switched off
            stop("“Android System WebView” is missing, switched off or being updated. Turn it on or wait a minute, then open Pocket Bench again.");
        }
    }

    private void start(String hash) {
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        phone = new Native(this);
        web.addJavascriptInterface(phone, "PBApp");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                return picker.show(MainActivity.this, cb, p);
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(Shell.START + hash);
    }

    private final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            return Shell.serve(getApplicationContext(), r);
        }

        // Android 7 and later call this one, earlier versions are not supported
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (Shell.ours(u)) return false;
            if (r.hasGesture() && u.getScheme() != null && u.getScheme().matches("https?|mailto|tel|sms|upi|geo")) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE));
                } catch (RuntimeException e) {
                    // nothing on this phone opens it
                }
            }
            return true;
        }

        // Android stopped the page, nearly always to free memory. Start it again instead of closing the whole app.
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            if (v != web) return true;
            SharedPreferences p = getSharedPreferences("shell", MODE_PRIVATE);
            long now = System.currentTimeMillis();
            int times = now - p.getLong("at", 0) < 60000 ? p.getInt("times", 0) + 1 : 1;
            p.edit().putBoolean("crashed", true).putInt("times", times).putLong("at", now).commit();
            root.removeView(v);
            v.destroy();
            web = null;
            if (!isFinishing()) recreate();
            return true;
        }
    }

    private void stop(String text) {
        root.removeAllViews();
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18);
        t.setTextColor(night() ? Color.WHITE : 0xFF15151A);
        t.setGravity(Gravity.CENTER);
        int d = Math.round(28 * getResources().getDisplayMetrics().density);
        t.setPadding(d, d, d, d);
        root.addView(t, new FrameLayout.LayoutParams(-1, -1));
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (Inbox.offer(this, i)) Native.call(web, "PB_INBOX", "");
        String h = Links.hash(i);
        if (!h.isEmpty() && web != null) web.evaluateJavascript("location.hash='" + h + "'", null);
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        String u = web == null ? null : web.getUrl();
        int i = u == null ? -1 : u.indexOf('#');
        if (i >= 0) b.putString("hash", u.substring(i));
    }

    @Override public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        // an open search box closes first, then the tool, then the app goes to the background with its work kept
        web.evaluateJavascript("!!(window.PB_BACK&&PB_BACK())", new ValueCallback<String>() {
            @Override public void onReceiveValue(String done) {
                if ("true".equals(done) || web == null) return;
                if (web.canGoBack()) web.goBack();
                else moveTaskToBack(true);
            }
        });
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        if (!picker.result(this, request, code, data)) super.onActivityResult(request, code, data);
    }

    @Override public void onRequestPermissionsResult(int request, String[] p, int[] got) {
        if (request == Native.ASK_SAVE) Native.call(web, "PB_ALLOW", String.valueOf(got.length > 0 && got[0] == PackageManager.PERMISSION_GRANTED));
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Native.call(web, "PB_TRIM", String.valueOf(level));
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Native.call(web, "PB_DARK", String.valueOf(night()));
    }

    @Override protected void onDestroy() {
        if (phone != null) phone.close();
        if (web != null) {
            root.removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private boolean night() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    // The camera hole, on Android 9 and later. Read this way because the build tools here are older than that.
    private static int[] cutout(WindowInsets i) {
        int[] o = new int[4];
        if (Build.VERSION.SDK_INT < 28) return o;
        try {
            Object c = WindowInsets.class.getMethod("getDisplayCutout").invoke(i);
            if (c == null) return o;
            String[] n = {"getSafeInsetLeft", "getSafeInsetTop", "getSafeInsetRight", "getSafeInsetBottom"};
            for (int k = 0; k < 4; k++) o[k] = (Integer) c.getClass().getMethod(n[k]).invoke(c);
        } catch (ReflectiveOperationException e) {
            // the page is then only as wide as the bars allow
        }
        return o;
    }

    // ---------- Native.Host ----------
    @Override public Activity activity() { return this; }
    @Override public String kind() { return "light"; }
    @Override public boolean crashed() { boolean c = crashed; crashed = false; return c; }
    @Override public void state(String json) { BenchWidget.save(getApplicationContext(), json); }

    @Override public void bars(int colour, boolean darkIcons) {
        root.setBackgroundColor(colour);
        getWindow().setStatusBarColor(colour);
        getWindow().setNavigationBarColor(Build.VERSION.SDK_INT >= 26 ? colour : Color.BLACK);
        // 0x10 is dark icons on the navigation bar, from Android 8
        root.setSystemUiVisibility(darkIcons ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10 : 0);
    }
}
