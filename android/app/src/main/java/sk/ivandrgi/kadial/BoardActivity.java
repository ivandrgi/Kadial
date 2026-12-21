package sk.ivandrgi.kadial;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;

import org.json.JSONObject;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

/**
 * Oficiálna zastávková tabuľa (imhd.sk / DPB) alebo kdejemhd.sk, zobrazená priamo ich stránkou.
 * Appka z nej nič nečíta – len ju ukáže v správnej chvíli.
 */
public class BoardActivity extends Activity {

    static final String EXTRA_URL = "url";

    private WebView web;
    private String geoOrigin;
    private GeolocationPermissions.Callback geoCallback;

    /** Zapamätané tabule: {"Hodžovo nám.": 83, …} */
    static String learned(Context c) {
        return c.getSharedPreferences("kadial", Context.MODE_PRIVATE).getString("imhd", "{}");
    }

    /** Keď si v tabuli imhd.sk vyberieš zastávku, zapamätá si jej názov a číslo (st=…). */
    private void remember(String url, String title) {
        try {
            Uri u = Uri.parse(url);
            if (u.getHost() == null || !u.getHost().endsWith("imhd.sk")) return;
            if (u.getPath() == null || !u.getPath().endsWith("/online-zastavkova-tabula")) return;
            String st = u.getQueryParameter("st");
            if (st == null || !st.matches("\\d{1,6}") || title == null) return;
            int dot = title.indexOf(" • ");
            if (dot <= 0) return;
            String name = title.substring(0, dot).trim();
            SharedPreferences sp = getSharedPreferences("kadial", Context.MODE_PRIVATE);
            JSONObject m = new JSONObject(sp.getString("imhd", "{}"));
            if (m.optInt(name, -1) == Integer.parseInt(st)) return;
            m.put(name, Integer.parseInt(st));
            sp.edit().putString("imhd", m.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static boolean allowed(Uri u) {
        if (u == null || !"https".equals(u.getScheme()) || u.getHost() == null) return false;
        String h = u.getHost();
        return h.equals("imhd.sk") || h.equals("www.imhd.sk")
                || h.equals("kdejemhd.sk") || h.equals("www.kdejemhd.sk");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? 0xFF111315 : 0xFFEEF0EC;
        int ink = night ? 0xFFECEEF0 : 0xFF15181C;
        int acc = night ? 0xFFFB923C : 0xFFC2410C;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView bar = new TextView(this);
        bar.setText("‹  Späť do Kadiaľa");
        bar.setTextColor(acc);
        bar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(16);
        bar.setPadding(pad, 0, pad, 0);
        bar.setMinHeight(dp(48));
        bar.setOnClickListener(v -> close());
        bar.setContentDescription("Späť do Kadiaľa");
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        TextView note = new TextView(this);
        note.setText("Tabuľa naživo – priamo zo stránky prevádzkovateľa");
        note.setTextColor(ink);
        note.setAlpha(0.7f);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        note.setPadding(pad, 0, pad, dp(6));
        root.addView(note);

        web = new WebView(this);
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        Ui.edgeToEdge(this, root, bg, night);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setGeolocationEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                remember(view.getUrl(), title);
            }

            // „Najbližšia zastávka“ na tabuli imhd.sk potrebuje polohu – opýta sa raz.
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (!allowed(Uri.parse(origin))) {
                    cb.invoke(origin, false, false);
                    return;
                }
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    geoOrigin = origin;
                    geoCallback = cb;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, 8);
                }
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                remember(url, view.getTitle());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (allowed(u)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (ActivityNotFoundException ignored) {
                }
                return true;
            }
        });

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }

        load(getIntent());
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != 8 || geoCallback == null) return;
        boolean ok = false;
        for (int r : res) ok |= r == PackageManager.PERMISSION_GRANTED;
        geoCallback.invoke(geoOrigin, ok, false);
        geoCallback = null;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        load(intent);
    }

    private void load(Intent intent) {
        String url = intent == null ? null : intent.getStringExtra(EXTRA_URL);
        Uri u = url == null ? null : Uri.parse(url);
        if (!allowed(u)) {
            close();
            return;
        }
        web.loadUrl(u.toString());
    }

    private void goBack() {
        if (web != null && web.canGoBack()) web.goBack();
        else close();
    }

    /** Späť do Kadiaľa – aj keď sa tabuľa otvorila z upozornenia. */
    private void close() {
        if (isTaskRoot()) {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        goBack(); // Android 12 a starší
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
