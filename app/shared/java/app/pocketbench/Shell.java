package app.pocketbench;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Answers https://localhost/ from the files inside the app. Nothing here touches the network. */
public final class Shell {
    public static final String HOST = "localhost", START = "https://" + HOST + "/";
    static final String PATH = "(/[A-Za-z0-9_][A-Za-z0-9._-]*)+";
    private static Map<String, String> headers;
    private static final Map<String, String> TYPES = new HashMap<String, String>();
    static {
        String[] t = {"html", "text/html", "js", "text/javascript", "css", "text/css", "json", "application/json", "webmanifest", "application/manifest+json", "txt", "text/plain", "md", "text/plain", "png", "image/png", "woff2", "font/woff2", "wasm", "application/wasm"};
        for (int i = 0; i < t.length; i += 2) TYPES.put(t[i], t[i + 1]);
    }

    private Shell() {}

    /** Security headers, written by the website's own build into headers.txt so both always match. */
    public static synchronized Map<String, String> headers(Context c) {
        if (headers == null) {
            Map<String, String> h = new LinkedHashMap<String, String>();
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("public/headers.txt"), "UTF-8"));
                try {
                    for (String l; (l = r.readLine()) != null;) {
                        int i = l.indexOf(": ");
                        if (i > 0) h.put(l.substring(0, i), l.substring(i + 2));
                    }
                } finally {
                    r.close();
                }
            } catch (IOException e) {
                throw new IllegalStateException("headers.txt is missing from the app", e);
            }
            headers = h;
        }
        return new LinkedHashMap<String, String>(headers);
    }

    public static boolean ours(Uri u) {
        return "https".equals(u.getScheme()) && HOST.equals(u.getHost()) && u.getPort() == -1;
    }

    /** A shared file, or null when the address is not one. */
    public static WebResourceResponse inbox(Context c, WebResourceRequest r) {
        String p = r.getUrl().getPath();
        if (!ours(r.getUrl()) || p == null || !p.matches("/_in/\\d{1,3}")) return null;
        try {
            return new WebResourceResponse("application/octet-stream", null, 200, "OK", headers(c), Inbox.open(c, Integer.parseInt(p.substring(5))));
        } catch (IOException e) {
            return none(404, "Not Found");
        }
    }

    /** Any page, script or font of the site. Every other address is refused. */
    public static WebResourceResponse serve(Context c, WebResourceRequest r) {
        Uri u = r.getUrl();
        String s = u.getScheme();
        if (!"https".equals(s) && !"http".equals(s)) return null;
        if (!ours(u)) return none(403, "Blocked");
        WebResourceResponse in = inbox(c, r);
        if (in != null) return in;
        String p = u.getPath();
        if (p == null || p.equals("/") || p.isEmpty()) p = "/index.html";
        if (!"GET".equals(r.getMethod()) || !p.matches(PATH)) return none(404, "Not Found");
        String type = TYPES.get(p.substring(p.lastIndexOf('.') + 1));
        try {
            InputStream f = c.getAssets().open("public" + p);
            return new WebResourceResponse(type == null ? "application/octet-stream" : type, type == null || type.startsWith("image/") || type.startsWith("font/") ? null : "utf-8", 200, "OK", headers(c), f);
        } catch (IOException e) {
            return none(404, "Not Found");
        }
    }

    static WebResourceResponse none(int code, String why) {
        return new WebResourceResponse("text/plain", "utf-8", code, why, new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }
}
