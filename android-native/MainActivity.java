package com.sabahatfaizan.tutorcall;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import com.getcapacitor.BridgeActivity;

// Copied over Capacitor's generated MainActivity by the APK build.
// Normal screens keep Android's own status and navigation bars (the page is padded so nothing hides behind them);
// calls go full-screen with the screen kept on. The page switches between the two through "TCNative.bars".
// Also gives the page a small "TCNative" helper for app updates: its build number, downloading the newest APK
// from this repo's latest-apk release inside the app (no Downloads app, no notification), and opening Android's
// installer for it straight away. Each new download first deletes every older update file, and the app clears
// leftovers when it starts. The phone's Back button is handed to the page first, so it steps back through screens
// instead of closing the app.
public class MainActivity extends BridgeActivity {
    private static final String APK_PREFIX = "https://github.com/sabahatfaizan/tutor-call/releases/download/latest-apk/";

    private boolean immersive = false;
    private boolean lightBars = false;
    private boolean screenOn = false;   // keep the screen awake (during calls)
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
        } else {
            c.show(WindowInsetsCompat.Type.systemBars());
        }
        if (immersive || screenOn) win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        View content = findViewById(android.R.id.content);
        if (content != null) ViewCompat.requestApplyInsets(content);
    }

    // Update files live in the app's private cache, not in Downloads. Always at most one is kept.
    private static long dlId = 0;
    private static String dlStatus = "unknown"; // running, success or failed
    private static long dlDownloaded = 0;
    private static long dlTotal = -1;
    private static int dlReason = 0;
    private static File dlFile = null;

    private File updatesDir() {
        File dir = new File(getCacheDir(), "updates");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    // Removes update files left from earlier builds once they are installed (and any half-finished ones).
    private void cleanOldApks() {
        try {
            int mine = new Updater().build();
            File[] dirs = new File[] { updatesDir(), getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) };
            for (File dir : dirs) {
                if (dir == null) continue;
                File[] files = dir.listFiles();
                if (files == null) continue;
                for (File f : files) {
                    String n = f.getName();
                    if (n.endsWith(".part")) { f.delete(); continue; }
                    if (n.startsWith("whatsup-") && n.endsWith(".apk")) {
                        try {
                            int v = Integer.parseInt(n.substring(8, n.length() - 4));
                            if (v <= mine) f.delete();
                        } catch (NumberFormatException ignored) {
                            f.delete();
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    // Opens Android's installer for the finished file. Returns null when it opened, or a short message for the
    // page to show. If the app is not yet allowed to install apps, the phone's page for that opens instead.
    private String launchInstaller(File apk) {
        try {
            if (apk == null || !apk.exists()) return "The downloaded file is missing. Download it again.";
            final Intent intent;
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                runOnUiThread(new Runnable() { @Override public void run() { try { startActivity(intent); } catch (Exception ignored) { } } });
                return "Allow WhatsUp to install apps in the page that opened, then come back and tap Install.";
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apk);
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            runOnUiThread(new Runnable() { @Override public void run() { try { startActivity(intent); } catch (Exception ignored) { } } });
            return null;
        } catch (Exception e) {
            return "Android could not open the installer (" + e.getClass().getSimpleName() + ").";
        }
    }

    private void runDownload(final long id, final String url, final File target) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                int reason = 0;
                for (int attempt = 1; attempt <= 3 && !ok; attempt++) {
                    HttpURLConnection conn = null;
                    File part = new File(target.getPath() + ".part");
                    try {
                        synchronized (MainActivity.class) {
                            if (dlId != id) return; // a newer download replaced this one
                            dlDownloaded = 0;
                            dlTotal = -1;
                        }
                        conn = (HttpURLConnection) new URL(url).openConnection();
                        conn.setConnectTimeout(15000);
                        conn.setReadTimeout(20000);
                        conn.setInstanceFollowRedirects(true);
                        conn.setRequestProperty("User-Agent", "WhatsUpApp");
                        int code = conn.getResponseCode();
                        if (code != 200) { reason = code; throw new IOException("HTTP " + code); }
                        long total = conn.getContentLengthLong();
                        synchronized (MainActivity.class) { if (dlId == id) dlTotal = total; }
                        InputStream in = conn.getInputStream();
                        FileOutputStream out = new FileOutputStream(part);
                        try {
                            byte[] buf = new byte[32 * 1024];
                            long got = 0;
                            int n;
                            while ((n = in.read(buf)) != -1) {
                                out.write(buf, 0, n);
                                got += n;
                                synchronized (MainActivity.class) {
                                    if (dlId != id) return;
                                    dlDownloaded = got;
                                }
                            }
                            if (total > 0 && got != total) throw new IOException("Short file");
                        } finally {
                            try { out.close(); } catch (Exception ignored) { }
                            try { in.close(); } catch (Exception ignored) { }
                        }
                        if (target.exists()) { //noinspection ResultOfMethodCallIgnored
                            target.delete();
                        }
                        if (!part.renameTo(target)) throw new IOException("Could not save the file");
                        ok = true;
                    } catch (Exception e) {
                        if (reason == 0) reason = (e instanceof java.io.FileNotFoundException || String.valueOf(e.getMessage()).contains("ENOSPC")) ? 1006 : -1;
                        //noinspection ResultOfMethodCallIgnored
                        part.delete();
                        try { Thread.sleep(1500); } catch (InterruptedException ignored) { }
                    } finally {
                        if (conn != null) conn.disconnect();
                    }
                }
                synchronized (MainActivity.class) {
                    if (dlId != id) return;
                    dlStatus = ok ? "success" : "failed";
                    dlReason = ok ? 0 : reason;
                    if (ok) dlFile = target;
                }
                if (ok) launchInstaller(target);   // straight into Android's installer, no Downloads app
            }
        }).start();
    }

    private OutputStream saveOut = null;
    private String saveWhere = "";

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
        // Every older update file is deleted first, so the new one replaces them.
        @JavascriptInterface
        public long startDownload(String url, String name) {
            try {
                if (url == null || !url.startsWith(APK_PREFIX)) return -1;
                String safe = name == null ? "whatsup-update.apk" : name.replaceAll("[^A-Za-z0-9._-]", "_");
                if (!safe.endsWith(".apk")) safe = safe + ".apk";
                File dir = updatesDir();
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
                File target = new File(dir, safe);
                long id = System.currentTimeMillis();
                synchronized (MainActivity.class) {
                    dlId = id;
                    dlStatus = "running";
                    dlDownloaded = 0;
                    dlTotal = -1;
                    dlReason = 0;
                    dlFile = null;
                }
                runDownload(id, url, target);
                return id;
            } catch (Exception e) {
                return -1;
            }
        }

        @JavascriptInterface
        public String downloadStatus(long id) {
            synchronized (MainActivity.class) {
                if (id != dlId) return "{\"status\":\"unknown\"}";
                return "{\"status\":\"" + dlStatus + "\",\"downloaded\":" + dlDownloaded + ",\"total\":" + dlTotal + ",\"reason\":" + dlReason + "}";
            }
        }

        // Opens the installer for the update that was downloaded last. Returns "" when it opened, else a message.
        @JavascriptInterface
        public String installUpdate() {
            File apk;
            synchronized (MainActivity.class) { apk = "success".equals(dlStatus) ? dlFile : null; }
            if (apk == null) return "The update is not downloaded yet.";
            String problem = launchInstaller(apk);
            return problem == null ? "" : problem;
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

        // Keeps the screen awake while a call is on, without hiding the phone's bars.
        @JavascriptInterface
        public void screenOn(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override public void run() { screenOn = on; applyBars(); }
            });
        }

        // Back at the very first screen: send the app to the background (like WhatsApp), keeping everything as it is.
        @JavascriptInterface
        public void minimize() {
            runOnUiThread(new Runnable() {
                @Override public void run() { moveTaskToBack(true); }
            });
        }

        // ---- saving a backup file (the page sends it in chunks) ----
        @JavascriptInterface
        public boolean saveOpen(String name) {
            try {
                saveClose();
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (u == null) return false;
                    saveOut = getContentResolver().openOutputStream(u);
                    saveWhere = "Downloads";
                } else {
                    File d = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    if (d == null) return false;
                    d.mkdirs();
                    File f = new File(d, name);
                    saveOut = new FileOutputStream(f);
                    saveWhere = f.getAbsolutePath();
                }
                return saveOut != null;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public boolean saveChunk(String base64) {
            try {
                if (saveOut == null) return false;
                saveOut.write(android.util.Base64.decode(base64, android.util.Base64.DEFAULT));
                return true;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public String saveClose() {
            String where = saveWhere;
            try { if (saveOut != null) { saveOut.flush(); saveOut.close(); } } catch (Exception ignored) { }
            saveOut = null;
            return where;
        }
    }


    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyBars();
    }
}
