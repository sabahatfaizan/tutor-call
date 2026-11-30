package com.sabahatfaizan.tutorcall;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.io.File;

import com.getcapacitor.BridgeActivity;

// Copied over Capacitor's generated MainActivity by the APK build.
// Keeps the screen on, hides the status and navigation bars so the call looks full-screen,
// and lets the tutor's clips play with sound.
// Also gives the page a small "TCNative" helper for app updates: its build number, downloading the newest APK
// from this repo's latest-apk release, and opening the browser or the Downloads app.
public class MainActivity extends BridgeActivity {
    private static final String APK_PREFIX = "https://github.com/sabahatfaizan/tutor-call/releases/download/latest-apk/";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (getBridge() != null) {
            WebView web = getBridge().getWebView();
            if (web != null) {
                web.getSettings().setMediaPlaybackRequiresUserGesture(false);
                web.setBackgroundColor(0xFF000000);
                web.addJavascriptInterface(new Updater(), "TCNative");
            }
        }
        hideBars();
        cleanOldApks();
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
                req.setTitle("What's Up update");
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
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @SuppressWarnings("deprecation")
    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
}
