package com.sabahatfaizan.tutorcall;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;

import com.getcapacitor.BridgeActivity;

// Copied over Capacitor's generated MainActivity by the APK build.
// Normal screens keep Android's own status and navigation bars (the page is padded so nothing hides behind them);
// calls go full-screen with the screen kept on. The page switches between the two through "TCNative.bars".
// Also gives the page a small "TCNative" helper for app updates: its build number, downloading the newest APK
// from this repo's latest-apk release, and opening the browser or the Downloads app. The phone's Back button is
// handed to the page first, so it steps back through screens instead of closing the app.
public class MainActivity extends BridgeActivity {
    private static final String APK_PREFIX = "https://github.com/sabahatfaizan/tutor-call/releases/download/latest-apk/";

    private boolean immersive = false;
    private boolean lightBars = false;
    private int barColour = 0xFF0A0F14;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Draw edge to edge on every Android version, then pad the content by the bars ourselves.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        final View content = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(content, new androidx.core.view.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat insets) {
                if (immersive) {
                    v.setPadding(0, 0, 0, 0);
                    return insets;
                }
                Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return WindowInsetsCompat.CONSUMED;
            }
        });
        if (getBridge() != null) {
            WebView web = getBridge().getWebView();
            if (web != null) {
                web.getSettings().setMediaPlaybackRequiresUserGesture(false);
                web.getSettings().setTextZoom(100);   // the app's own text sizes, whatever the phone's font scale
                web.setBackgroundColor(0xFF000000);
                web.addJavascriptInterface(new Updater(), "TCNative");
            }
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                WebView w = getBridge() != null ? getBridge().getWebView() : null;
                if (w == null) { moveTaskToBack(true); return; }
                w.evaluateJavascript("(function(){try{return window.__back?window.__back():false}catch(e){return false}})()",
                    new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String v) {
                            if (!"true".equals(v)) moveTaskToBack(true);
                        }
                    });
            }
        });
        applyBars();
        ViewCompat.requestApplyInsets(content);
        cleanOldApks();
    }

    @SuppressWarnings("deprecation")
    private void applyBars() {
        Window win = getWindow();
        win.setBackgroundDrawable(new ColorDrawable(barColour));
        try {
            win.setStatusBarColor(barColour);
            win.setNavigationBarColor(barColour);
        } catch (Exception ignored) { }
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(win, win.getDecorView());
        if (c == null) return;
        c.setAppearanceLightStatusBars(lightBars);
        c.setAppearanceLightNavigationBars(lightBars);
        if (immersive) {
            c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsetsCompat.Type.systemBars());
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            c.show(WindowInsetsCompat.Type.systemBars());
            win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        View content = findViewById(android.R.id.content);
        if (content != null) ViewCompat.requestApplyInsets(content);
    }

    // Removes update files left from earlier builds once they are installed.
    private void cleanOldApks() {
        try {
            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) return;
            File[] files = dir.listFiles();
            if (files == null) return;
            int mine = new Updater().build();
            for (File f : files) {
                String n = f.getName();
                if (n.startsWith("whatsup-") && n.endsWith(".apk")) {
                    try {
                        int v = Integer.parseInt(n.substring(8, n.length() - 4));
                        if (v <= mine) f.delete();
                    } catch (NumberFormatException ignored) {
                        f.delete();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private class Updater {
        @SuppressWarnings("deprecation")
        @JavascriptInterface
        public int build() {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                long v = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
                return (int) v;
            } catch (Exception e) {
                return 0;
            }
        }

        // Returns the download id, or -1 when it could not start. Only this repo's release files are allowed.
        @JavascriptInterface
        public long startDownload(String url, String name) {
            try {
                if (url == null || !url.startsWith(APK_PREFIX)) return -1;
                String safe = name == null ? "whatsup-update.apk" : name.replaceAll("[^A-Za-z0-9._-]", "_");
                if (!safe.endsWith(".apk")) safe = safe + ".apk";
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir != null) {
                    File old = new File(dir, safe);
                    if (old.exists()) old.delete();
                }
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                req.setTitle("WhatsUp update");
                req.setDescription("Downloading the new version");
                req.setMimeType("application/vnd.android.package-archive");
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalFilesDir(MainActivity.this, Environment.DIRECTORY_DOWNLOADS, safe);
                return dm.enqueue(req);
            } catch (Exception e) {
                return -1;
            }
        }

        @JavascriptInterface
        public String downloadStatus(long id) {
            Cursor c = null;
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                c = dm.query(new DownloadManager.Query().setFilterById(id));
                if (c == null || !c.moveToFirst()) return "{\"status\":\"unknown\"}";
                int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                long got = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                int reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                String s;
                if (st == DownloadManager.STATUS_SUCCESSFUL) s = "success";
                else if (st == DownloadManager.STATUS_FAILED) s = "failed";
                else if (st == DownloadManager.STATUS_PAUSED) s = "paused";
                else if (st == DownloadManager.STATUS_PENDING) s = "pending";
                else if (st == DownloadManager.STATUS_RUNNING) s = "running";
                else s = "unknown";
                return "{\"status\":\"" + s + "\",\"downloaded\":" + got + ",\"total\":" + total + ",\"reason\":" + reason + "}";
            } catch (Exception e) {
                return "{\"status\":\"unknown\"}";
            } finally {
                if (c != null) c.close();
            }
        }

        // The phone's Downloads app, where tapping the finished APK installs it.
        @JavascriptInterface
        public void openDownloads() {
            try {
                Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception ignored) {
            }
        }

        // Fallback: let the phone's browser download the APK. https links only.
        @JavascriptInterface
        public void openUrl(String url) {
            try {
                if (url == null || !url.startsWith("https://")) return;
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception ignored) {
            }
        }

        // The page tells us which look the phone's bars should have. immersive = full-screen call (bars hidden,
        // screen kept on); otherwise the normal Android status and navigation bars are shown, like any other app.
        @JavascriptInterface
        public void bars(final boolean immersiveMode, final String colour, final boolean lightBackground) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { barColour = Color.parseColor(colour); } catch (Exception ignored) { }
                    immersive = immersiveMode;
                    lightBars = lightBackground;
                    applyBars();
                }
            });
        }

        // Back at the very first screen: send the app to the background (like WhatsApp), keeping everything as it is.
        @JavascriptInterface
        public void minimize() {
            runOnUiThread(new Runnable() {
                @Override public void run() { moveTaskToBack(true); }
            });
        }
    }


    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyBars();
    }
}
