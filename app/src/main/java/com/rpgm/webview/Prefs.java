package com.rpgm.webview;

import android.content.SharedPreferences;

/**
 * Baca SharedPreferences aman tipe. Downgrade/upgrade versi bisa meninggalkan
 * nilai dengan tipe berbeda; getInt/getString bawaan melempar
 * ClassCastException yang mematikan aplikasi. Di sini semua jatuh ke default.
 */
final class Prefs {

    private Prefs() {
    }

    static String str(SharedPreferences p, String k, String def) {
        try {
            String v = p.getString(k, def);
            return v == null ? def : v;
        } catch (RuntimeException e) {
            return def;
        }
    }

    static int integer(SharedPreferences p, String k, int def) {
        try {
            return p.getInt(k, def);
        } catch (RuntimeException e) {
            return def;
        }
    }

    static boolean bool(SharedPreferences p, String k, boolean def) {
        try {
            return p.getBoolean(k, def);
        } catch (RuntimeException e) {
            return def;
        }
    }

    static long lng(SharedPreferences p, String k, long def) {
        try {
            return p.getLong(k, def);
        } catch (RuntimeException e) {
            return def;
        }
    }

    static float flt(SharedPreferences p, String k, float def) {
        try {
            return p.getFloat(k, def);
        } catch (RuntimeException e) {
            return def;
        }
    }
}
