package pl.przystole.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.*;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.TextView;
import java.io.File;
import java.net.*;
import java.util.*;

public final class MainActivity extends Activity {
    private WebView screen;
    private TurnNarrator narrator;
    private volatile LocalTableServer server;
    private volatile boolean destroyed;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        narrator = new TurnNarrator(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        screen = new WebView(this);
        narrator.setSpeakingListener(speaking -> {
            if (onTableScreen()) screen.evaluateJavascript("window.onCompanionVoice && window.onCompanionVoice("+speaking+")", null);
        });
        screen.addJavascriptInterface(new GuideVoice(), "PrzyStoleVoice");
        screen.setBackgroundColor(0xff131733);
        WebSettings settings = screen.getSettings();
        settings.setJavaScriptEnabled(true); settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false); settings.setAllowContentAccess(false);
        settings.setTextZoom(100);
        screen.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                LocalTableServer local = server;
                return local == null || !"http".equals(r.getUrl().getScheme()) || !"127.0.0.1".equals(r.getUrl().getHost())
                      || r.getUrl().getPort() != local.port();
            }
        });
        setContentView(screen); screen.requestFocus();
        new Thread(() -> {
            try {
                LocalTableServer local = new LocalTableServer(new File(getFilesDir(), "stol-v1.bin"),
                    name -> getAssets().open("web/" + name), this::lanAddress, 8787);
                synchronized (this) {
                    if (destroyed) { local.close(); return; }
                    server = local;
                    local.start((name, makao, effect) -> runOnUiThread(() -> { if (!destroyed) narrator.turn(name, makao, effect); }));
                }
                runOnUiThread(() -> { if (!destroyed) screen.loadUrl(local.localHostUrl()); });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (destroyed) return;
                    TextView text = new TextView(this); text.setTextColor(0xfff9f0d7); text.setTextSize(24);
                    text.setPadding(48,48,48,48); text.setText("Nie udało się otworzyć stołu.\n" + e.getMessage()); setContentView(text);
                });
            }
        }, "przy-stole-start").start();
    }
    public final class GuideVoice {
        @JavascriptInterface public void read(int ticket, String line) {
            runOnUiThread(() -> {
                if (!onTableScreen()) return;
                narrator.readGuide(ticket, line, (id, spoken) -> {
                    if (onTableScreen()) screen.evaluateJavascript("window.onGuideSpeech && window.onGuideSpeech("+id+","+spoken+")",null);
                });
            });
        }
        @JavascriptInterface public void stop() { runOnUiThread(() -> { if (onTableScreen()) narrator.stopGuide(); }); }
        @JavascriptInterface public boolean speaking() { return narrator.isSpeaking(); }
    }
    private boolean onTableScreen() {
        if (destroyed || server == null || screen == null || screen.getUrl() == null) return false;
        android.net.Uri uri = android.net.Uri.parse(screen.getUrl());
        return "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost()) &&
                uri.getPort() == server.port() && "/tv".equals(uri.getPath());
    }
    @Override protected void onStart() {
        super.onStart();
        narrator.start();
    }
    @Override protected void onStop() {
        narrator.stop();
        super.onStop();
    }
    private String lanAddress() {
        try {
            ConnectivityManager cm = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            List<Network> nets = new ArrayList<>();
            Network active = cm.getActiveNetwork(); if (active != null) nets.add(active);
            Collections.addAll(nets, cm.getAllNetworks());
            for (Network net : nets) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                LinkProperties props = cm.getLinkProperties(net);
                if (caps == null || props == null || !(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) continue;
                for (LinkAddress link : props.getLinkAddresses()) {
                    InetAddress ip = link.getAddress();
                    if (ip instanceof Inet4Address && !ip.isLoopbackAddress()) return ip.getHostAddress();
                }
            }
        } catch (RuntimeException ignored) { }
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = nic.getName();
                if (!(name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("ap") || name.startsWith("br"))) continue;
                if (!nic.isUp() || nic.isLoopback()) continue;
                for (InetAddress ip : Collections.list(nic.getInetAddresses()))
                    if (ip instanceof Inet4Address && !ip.isLoopbackAddress()) return ip.getHostAddress();
            }
        } catch (Exception ignored) { }
        return "";
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (screen != null && screen.hasFocus() && (key == KeyEvent.KEYCODE_DPAD_CENTER ||
                key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled())
                screen.evaluateJavascript("(function(){var e=document.activeElement;if(e && e.matches('button:not(:disabled),summary')) e.click();})()", null);
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public void onBackPressed() {
        screen.evaluateJavascript("window.closePanel ? window.closePanel() : false", result -> {
            if (!"true".equals(result) && !destroyed)
                new AlertDialog.Builder(this).setTitle("Zamknąć Przy Stole?")
                    .setMessage("Gra jest zapisana. Możesz do niej wrócić na tym telewizorze.")
                    .setNegativeButton("Graj dalej", null).setPositiveButton("Zamknij", (dialog, button) -> finish()).show();
        });
    }
    @Override protected void onDestroy() {
        synchronized (this) { destroyed = true; if (server != null) server.close(); }
        if (screen != null) screen.destroy();
        super.onDestroy();
    }
}
