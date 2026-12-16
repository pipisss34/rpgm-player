package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Popup update: cek GitHub Releases repo ini maksimal 1x sehari saat launcher
 * dibuka. Tag rilis workflow berbentuk v1.0.<nomor> dan versionName APK
 * 1.0.<nomor> yang sama, jadi cukup bandingkan keduanya. Gagal/offline = diam.
 */
final class UpdateChecker {

    private static final String LATEST =
            "https://api.github.com/repos/pipisss34/rpgm-player/releases/latest";
    private static final long DAY_MS = 24L * 60 * 60 * 1000;
    private static final long RETRY_MS = 60L * 60 * 1000; // percobaan gagal: coba lagi sejam lagi
    private static boolean checking;

    private UpdateChecker() {
    }

    static void check(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences("update", Activity.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (checking
                || now - Prefs.lng(prefs, "last_ok", 0) < DAY_MS
                || now - Prefs.lng(prefs, "last_try", 0) < RETRY_MS) {
            return;
        }
        checking = true;
        prefs.edit().putLong("last_try", now).apply();
        String current = currentVersion(activity);
        new Thread(() -> {
            try {
                JSONObject release = fetchLatest(current);
                prefs.edit().putLong("last_ok", System.currentTimeMillis()).apply();
                String tag = release.optString("tag_name", "");
                if (tag.isEmpty() || compareVersions(tag, current) <= 0) return;
                String notes = release.optString("body", "").trim();
                if (notes.length() > 600) notes = notes.substring(0, 600).trim() + "...";
                String url = apkUrl(release);
                if (url.isEmpty()) url = release.optString("html_url", "");
                String downloadUrl = url;
                String message = "Versi baru " + tag + " sudah tersedia.\n"
                        + "Versi pean sekarang: " + current + "."
                        + (notes.isEmpty() ? "" : "\n\n" + notes);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    UiTheme.showThemed(new AlertDialog.Builder(activity, R.style.GlassDialogTheme)
                            .setTitle("Update tersedia")
                            .setMessage(message)
                            .setPositiveButton("Download", (d, w) -> {
                                if (!downloadUrl.isEmpty()) {
                                    activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                            Uri.parse(downloadUrl)));
                                }
                            })
                            .setNegativeButton("Nanti", null)
                            );
                });
            } catch (Exception ignored) {
                // offline / API GitHub sibuk: tidak mengganggu, coba lagi nanti
            } finally {
                checking = false;
            }
        }, "update-check").start();
    }

    private static JSONObject fetchLatest(String current) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(LATEST).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "RPGM-Player/" + current);
        try {
            if (conn.getResponseCode() != 200) {
                throw new IllegalStateException("HTTP " + conn.getResponseCode());
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            return new JSONObject(sb.toString());
        } finally {
            conn.disconnect();
        }
    }

    private static String apkUrl(JSONObject release) {
        JSONArray assets = release.optJSONArray("assets");
        if (assets == null) return "";
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset != null && asset.optString("name", "").endsWith(".apk")) {
                return asset.optString("browser_download_url", "");
            }
        }
        return "";
    }

    private static String currentVersion(Activity activity) {
        try {
            String v = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionName;
            return v == null || v.isEmpty() ? "1.0.0" : v;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    /** Bandingkan versi titik-angka ("v1.0.25" vs "1.0.24"); >0 kalau a lebih baru. */
    static int compareVersions(String a, String b) {
        String[] pa = a.replaceFirst("^[vV]", "").split("\\.");
        String[] pb = b.replaceFirst("^[vV]", "").split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? leadingNumber(pa[i]) : 0;
            int y = i < pb.length ? leadingNumber(pb[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    private static int leadingNumber(String part) {
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) end++;
        if (end == 0) return 0;
        try {
            return Integer.parseInt(part.substring(0, end));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
