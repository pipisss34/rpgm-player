package com.rpgm.webview;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Daftar game yang sudah ditambahkan (disimpan di SharedPreferences "games"). */
final class GameStore {

    static final class Game {
        String id;       // "g" + hex, dipakai sebagai nama host / folder data / prefs
        String uri;      // tree URI folder pilihan
        String rootDoc;  // document id akar game (folder pilihan atau subfolder www)
        String title;
        String engine;

        String host() {
            return id + ".appassets.androidplatform.net";
        }
    }

    private static final String PREF = "games";
    private static final String KEY = "list";

    private GameStore() {
    }

    static String makeId(String uri, String rootDoc) {
        return "g" + String.format(Locale.ROOT, "%08x", (uri + "|" + rootDoc).hashCode());
    }

    static synchronized List<Game> load(Context ctx) {
        List<Game> out = new ArrayList<>();
        String raw = Prefs.str(ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE), KEY, "[]");
        try {
            JSONArray a = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < a.length(); i++) {
                try {
                    JSONObject o = a.getJSONObject(i);
                    Game g = new Game();
                    g.id = o.getString("id");
                    g.uri = o.getString("uri");
                    g.rootDoc = o.getString("root");
                    g.title = o.optString("title", "Game");
                    g.engine = o.optString("engine", "");
                    if (g.id != null && g.uri != null && g.rootDoc != null) out.add(g);
                } catch (JSONException ignored) {
                    // satu entri rusak tidak membuang seluruh daftar game
                }
            }
        } catch (JSONException | RuntimeException ignored) {
        }
        return out;
    }

    private static void save(Context ctx, List<Game> list) {
        JSONArray a = new JSONArray();
        try {
            for (Game g : list) {
                JSONObject o = new JSONObject();
                o.put("id", g.id);
                o.put("uri", g.uri);
                o.put("root", g.rootDoc);
                o.put("title", g.title);
                o.put("engine", g.engine);
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply();
    }

    static synchronized Game find(Context ctx, String id) {
        if (id == null) return null;
        for (Game g : load(ctx)) if (g.id.equals(id)) return g;
        return null;
    }

    /** Tambah game; bila sudah ada (folder sama) diperbarui. */
    static synchronized void put(Context ctx, Game g) {
        List<Game> l = load(ctx);
        boolean found = false;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id.equals(g.id)) {
                l.set(i, g);
                found = true;
            }
        }
        if (!found) l.add(g);
        save(ctx, l);
    }

    static synchronized void remove(Context ctx, String id) {
        List<Game> l = load(ctx);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(id)) l.remove(i);
        save(ctx, l);
    }
}
