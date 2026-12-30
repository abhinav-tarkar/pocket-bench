package app.pocketbench;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.Profile;
import androidx.webkit.ProfileStore;
import androidx.webkit.WebViewFeature;
import com.getcapacitor.Bridge;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebChromeClient;
import com.getcapacitor.BridgeWebViewClient;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Capacitor shows the website stored in the app. This class adds saving, sharing, several cores and safe restarts. */
public final class MainActivity extends BridgeActivity implements Native.Host {
    private final Picker picker = new Picker();
    private boolean crashed;
    private WebView web;
    private Native phone;

    @Override protected void onCreate(Bundle saved) {
        SplashScreen.installSplashScreen(this);
        SharedPreferences p = getSharedPreferences("shell", MODE_PRIVATE);
        crashed = p.getBoolean("crashed", false);
        p.edit().putBoolean("crashed", false).apply();
        if (saved == null) Inbox.offer(this, getIntent());
        allowCores();
        super.onCreate(saved);
        EdgeToEdge.enable(this);
        if (getBridge() == null) return; // no WebView on this phone: Capacitor shows its own message
        web = getBridge().getWebView();
        phone = new Native(this);
        web.addJavascriptInterface(phone, "PBApp");
        getBridge().setWebViewClient(new Client(getBridge()));
        web.setWebChromeClient(new Chrome(getBridge()));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back(); }
        });
        // PBApp is only visible to pages loaded after it was added, so the page starts here
        web.loadUrl(Shell.START + (saved == null ? Links.hash(getIntent()) : saved.getString("hash", "")));
    }

    /** Lets the page use several processor cores, where the phone's WebView is new enough. The page checks the result itself. */
    private static void allowCores() {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) && WebViewFeature.isFeatureSupported(WebViewFeature.CROSS_ORIGIN_ISOLATED_ALLOWLIST)) {
                ProfileStore.getInstance().getOrCreateProfile(Profile.DEFAULT_PROFILE_NAME).setCrossOriginIsolatedAllowlist(Collections.singleton("https://" + Shell.HOST));
            }
        } catch (RuntimeException e) {
            // one core is used instead
        }
    }

    private final class Client extends BridgeWebViewClient {
        Client(Bridge b) { super(b); }

        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!Shell.ours(u)) return "https".equals(u.getScheme()) || "http".equals(u.getScheme()) ? Shell.none(403, "Blocked") : null;
            WebResourceResponse a = Shell.inbox(getApplicationContext(), r);
            if (a != null) return a;
            a = super.shouldInterceptRequest(v, r);
            if (a == null) return Shell.none(404, "Not Found");
            Map<String, String> h = new HashMap<>();
            if (a.getResponseHeaders() != null) h.putAll(a.getResponseHeaders());
            h.putAll(Shell.headers(getApplicationContext()));
            h.put("Document-Isolation-Policy", "isolate-and-require-corp"); // with allowCores(), this opens several cores
            a.setResponseHeaders(h);
            return a;
        }

        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            if (v != web) return true;
            SharedPreferences p = getSharedPreferences("shell", MODE_PRIVATE);
            long now = System.currentTimeMillis();
            int times = now - p.getLong("at", 0) < 60000 ? p.getInt("times", 0) + 1 : 1;
            p.edit().putBoolean("crashed", true).putInt("times", times).putLong("at", now).commit();
            web = null;
            if (times > 3) finish(); // it keeps failing: stop instead of restarting for ever
            else if (!isFinishing()) recreate();
            return true;
        }
    }

    private final class Chrome extends BridgeWebChromeClient {
        Chrome(Bridge b) { super(b); }

        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            return picker.show(MainActivity.this, cb, p);
        }
    }

    private void back() {
        if (web == null) {
            finish();
            return;
        }
        web.evaluateJavascript("!!(window.PB_BACK&&PB_BACK())", done -> {
            if ("true".equals(done) || web == null) return;
            if (web.canGoBack()) web.goBack();
            else moveTaskToBack(true);
        });
    }

    @Override public void onDestroy() {
        if (phone != null) phone.close();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (web == null) return; // Capacitor also calls this once while starting
        setIntent(i);
        if (Inbox.offer(this, i)) Native.call(web, "PB_INBOX", "");
        String h = Links.hash(i);
        if (!h.isEmpty()) web.evaluateJavascript("location.hash='" + h + "'", null);
    }

    @Override public void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        String u = web == null ? null : web.getUrl();
        int i = u == null ? -1 : u.indexOf('#');
        if (i >= 0) b.putString("hash", u.substring(i));
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        if (!picker.result(this, request, code, data)) super.onActivityResult(request, code, data);
    }

    @Override public void onRequestPermissionsResult(int request, String[] p, int[] got) {
        if (request == Native.ASK_SAVE) Native.call(web, "PB_ALLOW", String.valueOf(got.length > 0 && got[0] == PackageManager.PERMISSION_GRANTED));
        else super.onRequestPermissionsResult(request, p, got);
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Native.call(web, "PB_TRIM", String.valueOf(level));
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Native.call(web, "PB_DARK", String.valueOf((c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES));
    }

    // ---------- Native.Host ----------
    @Override public Activity activity() { return this; }
    @Override public String kind() { return "full"; }
    @Override public boolean crashed() { boolean c = crashed; crashed = false; return c; }
    @Override public void state(String json) { WidgetNews.push(getApplicationContext(), json); }

    @Override public void bars(int colour, boolean darkIcons) {
        if (web == null) return;
        ((View) web.getParent()).setBackgroundColor(colour);
        getWindow().getDecorView().setBackgroundColor(colour);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), web);
        c.setAppearanceLightStatusBars(darkIcons);
        c.setAppearanceLightNavigationBars(darkIcons);
    }
}
