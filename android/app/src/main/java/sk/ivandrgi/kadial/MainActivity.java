package sk.ivandrgi.kadial;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONArray;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

/**
 * Kadiaľ: webová appka z assets v okne WebView.
 * Most KadialAndroid dopĺňa pripomienky (kedy vyraziť a kedy overiť meškanie)
 * a otvorenie oficiálnej tabule zastávky priamo v appke (BoardActivity).
 */
public class MainActivity extends Activity {

    static final String HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + HOST + "/index.html";

    private FrameLayout root;
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? 0xFF111315 : 0xFFEEF0EC;

        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        Ui.edgeToEdge(this, root, bg, night);
        web.setBackgroundColor(bg);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Bridge(), "KadialAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                return asset(u.getPath());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (HOST.equals(u.getHost())) return false;
                openLink(u);
                return true;
            }
        });

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(START_URL);
        }
    }

    /** Tabule DPB / kdejemhd otvorí v appke, ostatné odkazy v prehliadači. */
    private void openLink(Uri u) {
        if (BoardActivity.allowed(u)) {
            startActivity(new Intent(this, BoardActivity.class).putExtra(BoardActivity.EXTRA_URL, u.toString()));
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (ActivityNotFoundException ignored) {
        }
    }

    /** Späť: zavrie okno, vráti o obrazovku späť, až potom zavrie appku. */
    private void goBack() {
        web.evaluateJavascript("(window.kBack && window.kBack()) ? 1 : 0", v -> {
            if (!"1".equals(v)) finish();
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        goBack(); // Android 12 a starší
    }

    /** Tabule, ktoré si otvoril v appke (zastávka → číslo na imhd.sk), odovzdá webovej časti. */
    @Override
    protected void onResume() {
        super.onResume();
        String map = BoardActivity.learned(this);
        if (web != null && map.length() > 2) {
            web.evaluateJavascript("window.kImhd && window.kImhd(" + map + ")", null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            root.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }

    private WebResourceResponse asset(String path) {
        if (path == null || path.isEmpty() || path.equals("/")) path = "/index.html";
        String name = path.substring(1);
        if (name.contains("..")) return notFound();
        try {
            InputStream in = getAssets().open(name);
            WebResourceResponse r = new WebResourceResponse(mime(name), "utf-8", in);
            r.setResponseHeaders(Collections.singletonMap("Cache-Control", "no-cache"));
            return r;
        } catch (IOException e) {
            return notFound();
        }
    }

    private static WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private static String mime(String name) {
        if (name.endsWith(".html")) return "text/html";
        if (name.endsWith(".js")) return "text/javascript";
        if (name.endsWith(".json")) return "application/json";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".webmanifest")) return "application/manifest+json";
        return "text/plain";
    }

    /** Volania z JavaScriptu (window.KadialAndroid). Bežia mimo hlavného vlákna. */
    private class Bridge {
        /**
         * Naplánuje pripomienky: JSON pole {at: čas v ms, title, text, url}.
         * Vráti "ok", "inexact" (presný čas nie je povolený), "perm" (treba povoliť upozornenia) alebo "err".
         */
        @JavascriptInterface
        public String schedule(String json) {
            try {
                String r = Reminders.schedule(MainActivity.this, new JSONArray(json));
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    runOnUiThread(() -> requestPermissions(
                            new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7));
                    return "perm";
                }
                return r;
            } catch (Exception e) {
                return "err";
            }
        }

        @JavascriptInterface
        public void cancelAll() {
            Reminders.cancelAll(MainActivity.this);
        }

        /** Otvorí nastavenie „Budíky a pripomienky“ pre Kadiaľ (Android 12+). */
        @JavascriptInterface
        public void exactSettings() {
            runOnUiThread(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + getPackageName())));
                    }
                } catch (ActivityNotFoundException ignored) {
                }
            });
        }

        @JavascriptInterface
        public void openBoard(String url) {
            runOnUiThread(() -> openLink(Uri.parse(url)));
        }
    }
}
