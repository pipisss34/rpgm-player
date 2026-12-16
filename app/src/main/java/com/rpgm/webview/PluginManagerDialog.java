package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plugin Manager (BETA) setara Plugin Manager RPG Maker PC sejauh masuk
 * akal di Android: daftar plugin js/plugins.js, ON/OFF, urutan naik/turun,
 * deskripsi/author/version dari header file plugin, detail @help, dan edit
 * parameter sesuai @type (boolean, select/combo, number, note, teks).
 *
 * Semua hasil disimpan ke overlay aplikasi
 * files/plugin-overlay/<gameId>/ (plugins.js + file plugin yang dibuat/
 * diedit), yang disajikan MainActivity menggantikan file aslinya saat game
 * jalan. File asli di folder game TIDAK diubah. Perubahan belum tersimpan
 * hanya ada di memori sampai tombol Simpan ditekan; berlaku saat game
 * dibuka (ulang).
 */
final class PluginManagerDialog {

    private static final String PLUGINS_JS = "/js/plugins.js";
    private static final String PLUGINS_DIR = "/js/plugins";
    private static final int MAX_EDIT_BYTES = 200 * 1024;
    private static final int MAX_HEADER_BYTES = 256 * 1024;

    private static final String TEMPLATE =
            "/*:\n" +
            " * @plugindesc Plugin baru (dibuat dari Plugin Manager)\n" +
            " * @author Player\n" +
            " *\n" +
            " * @help\n" +
            " * Tulis kode plugin di sini.\n" +
            " */\n" +
            "(function () {\n" +
            "    'use strict';\n" +
            "})();\n";

    private PluginManagerDialog() {
    }

    // ------------------------------------------------------------ model

    private static final class Param {
        String name, text, desc, type = "text", def = "", on, off;
        final List<String[]> options = new ArrayList<>(); // [label, value]
    }

    private static final class Plugin {
        String name;
        boolean status;
        String description = "";
        final LinkedHashMap<String, String> parameters = new LinkedHashMap<>();
        // dari header file plugin (dimuat malas)
        boolean headerLoaded;
        String plugindesc = "", author = "", version = "", help = "";
        final List<Param> params = new ArrayList<>();
    }

    private static final class State {
        Activity a;
        GameSource src;
        String gameId;
        String prefix, suffix;
        final List<Plugin> plugins = new ArrayList<>();
        boolean dirty;
        LinearLayout listBox;
        EditText search;
    }

    // ------------------------------------------------------------ overlay

    static File overlayDir(Context c, String gameId) {
        return new File(new File(c.getFilesDir(), "plugin-overlay"), gameId);
    }

    /** File overlay untuk path game (/js/plugins.js, /js/plugins/X.js), null bila bukan. */
    static File overlayFile(Context c, String gameId, String rel) {
        if (gameId == null || rel == null) return null;
        String r = rel.toLowerCase(Locale.ROOT);
        if (r.equals(PLUGINS_JS)) return new File(overlayDir(c, gameId), "plugins.js");
        if (r.startsWith(PLUGINS_DIR + "/") && r.endsWith(".js")
                && !rel.substring(PLUGINS_DIR.length() + 1).contains("/")) {
            return new File(new File(overlayDir(c, gameId), "plugins"),
                    rel.substring(PLUGINS_DIR.length() + 1));
        }
        return null;
    }

    private static byte[] readFile(File f) {
        if (f == null || !f.isFile()) return null;
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean writeFile(File f, byte[] bytes) {
        try {
            File par = f.getParentFile();
            if (par != null) par.mkdirs();
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(bytes);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static void deleteRec(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRec(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toByteArray();
    }

    private static byte[] readSrc(GameSource src, String rel) {
        try (InputStream in = src.open(rel)) {
            return in == null ? null : readAll(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Baca file game: overlay didahulukan, lalu file asli. */
    private static byte[] readGame(State s, String rel) {
        byte[] b = readFile(overlayFile(s.a, s.gameId, rel));
        return b != null ? b : readSrc(s.src, rel);
    }

    // ------------------------------------------------------------ parse plugins.js

    /** Pisah prefix/suffix di sekitar array [...] dan parse tiap entri objek. */
    private static boolean parsePluginsJs(State s, String raw) {
        int open = raw.indexOf('[');
        int close = raw.lastIndexOf(']');
        if (open < 0 || close <= open) return false;
        s.prefix = raw.substring(0, open + 1);
        s.suffix = raw.substring(close);
        s.plugins.clear();
        int i = open + 1;
        while (i < close) {
            while (i < close && (Character.isWhitespace(raw.charAt(i)) || raw.charAt(i) == ',')) i++;
            if (i >= close || raw.charAt(i) != '{') break;
            int end = matchBrace(raw, i);
            if (end < 0 || end > close) break;
            try {
                JSONObject o = new JSONObject(raw.substring(i, end + 1));
                Plugin p = new Plugin();
                p.name = o.optString("name", "");
                p.status = o.optBoolean("status", false);
                p.description = o.optString("description", "");
                JSONObject params = o.optJSONObject("parameters");
                if (params != null) {
                    Iterator<String> keys = params.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        p.parameters.put(k, params.optString(k, ""));
                    }
                }
                if (!p.name.isEmpty()) s.plugins.add(p);
            } catch (JSONException ignored) {
            }
            i = end + 1;
        }
        return true;
    }

    private static int matchBrace(String s, int start) {
        int depth = 0;
        boolean inStr = false, esc = false;
        for (int i = start; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (inStr) {
                if (esc) esc = false;
                else if (ch == '\\') esc = true;
                else if (ch == '"') inStr = false;
            } else if (ch == '"') inStr = true;
            else if (ch == '{') depth++;
            else if (ch == '}' && --depth == 0) return i;
        }
        return -1;
    }

    private static String buildPluginsJs(State s) {
        StringBuilder sb = new StringBuilder(s.prefix);
        for (int i = 0; i < s.plugins.size(); i++) {
            Plugin p = s.plugins.get(i);
            if (i > 0) sb.append(",\n");
            sb.append("\n{\"name\":").append(JSONObject.quote(p.name))
                    .append(",\"status\":").append(p.status)
                    .append(",\"description\":").append(JSONObject.quote(p.description))
                    .append(",\"parameters\":{");
            boolean first = true;
            for (Map.Entry<String, String> e : p.parameters.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(JSONObject.quote(e.getKey())).append(':')
                        .append(JSONObject.quote(e.getValue() == null ? "" : e.getValue()));
            }
            sb.append("}}");
        }
        if (!s.plugins.isEmpty()) sb.append('\n');
        sb.append(s.suffix);
        return sb.toString();
    }

    private static boolean saveOverlay(State s) {
        File f = overlayFile(s.a, s.gameId, PLUGINS_JS);
        return f != null && writeFile(f, buildPluginsJs(s).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------ parse header plugin

    private static String pluginFileRel(String name) {
        return PLUGINS_DIR + "/" + (name.endsWith(".js") ? name : name + ".js");
    }

    /** Muat @plugindesc/@author/@help/@param dari blok komentar /*: ... *\/ pertama. */
    private static void loadHeader(State s, Plugin p) {
        if (p.headerLoaded) return;
        p.headerLoaded = true;
        byte[] raw = readGame(s, pluginFileRel(p.name));
        if (raw == null) return;
        String text = new String(raw, 0, Math.min(raw.length, MAX_HEADER_BYTES),
                StandardCharsets.UTF_8);
        int start = text.indexOf("/*:");
        if (start < 0) return;
        int end = text.indexOf("*/", start);
        if (end < 0) return;
        String block = text.substring(start + 3, end);
        // buang awalan " * " tiap baris
        String[] lines = block.split("\n", -1);
        Param cur = null;
        StringBuilder help = null;
        String pendingOption = null;
        for (String ln : lines) {
            String line = ln.replaceFirst("^\\s*\\* ?", "").replaceFirst("^\\s+", "");
            if (line.startsWith("@")) {
                help = null;
                int sp = line.indexOf(' ');
                String tag = sp < 0 ? line.substring(1) : line.substring(1, sp);
                String val = sp < 0 ? "" : line.substring(sp + 1).trim();
                if (cur != null && pendingOption != null
                        && !"option".equals(tag) && !"value".equals(tag)) {
                    cur.options.add(new String[]{pendingOption, pendingOption});
                    pendingOption = null;
                }
                switch (tag) {
                    case "plugindesc": p.plugindesc = val; break;
                    case "author": p.author = val; break;
                    case "version": p.version = val; break;
                    case "help":
                        help = new StringBuilder(val);
                        break;
                    case "param":
                        cur = new Param();
                        cur.name = val;
                        p.params.add(cur);
                        pendingOption = null;
                        break;
                    case "text": if (cur != null) cur.text = val; break;
                    case "desc": if (cur != null) cur.desc = val; break;
                    case "type": if (cur != null) cur.type = val.isEmpty() ? "text" : val; break;
                    case "default": if (cur != null) cur.def = val; break;
                    case "on": if (cur != null) cur.on = val; break;
                    case "off": if (cur != null) cur.off = val; break;
                    case "option": pendingOption = val; break;
                    case "value":
                        if (cur != null && pendingOption != null) {
                            cur.options.add(new String[]{pendingOption, val});
                            pendingOption = null;
                        }
                        break;
                    default:
                        // @target/@base/@orderAfter/@parent/@min/@max dll: abaikan
                        break;
                }
            } else if (help != null) {
                if (help.length() > 0) help.append('\n');
                help.append(line);
            }
        }
        if (cur != null && pendingOption != null) {
            cur.options.add(new String[]{pendingOption, pendingOption});
        }
        if (help != null) p.help = help.toString().trim();
        // @help bisa muncul sebelum @param; tangani blok kedua bila help kosong
        if (p.help.isEmpty()) {
            int h = block.indexOf("@help");
            if (h >= 0) {
                String rest = block.substring(h + 5);
                StringBuilder hb = new StringBuilder();
                for (String ln : rest.split("\n", -1)) {
                    String line = ln.replaceFirst("^\\s*\\* ?", "");
                    if (line.trim().startsWith("@")) break;
                    if (hb.length() > 0) hb.append('\n');
                    hb.append(line);
                }
                p.help = hb.toString().trim();
            }
        }
    }

    // ------------------------------------------------------------ UI bantu

    private static int dp(Activity a, float v) {
        return UiTheme.dp(a, v);
    }

    private static TextView text(Activity a, String t, float sp, boolean bold, int color) {
        TextView v = new TextView(a);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        UiTheme.styleText(a, v, bold, false);
        return v;
    }

    /** Judul dialog: tulisan BETA kecil di atas judul. */
    private static View titleView(Activity a, String title) {
        UiTheme.Def d = UiTheme.def(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 22), dp(a, 14), dp(a, 22), dp(a, 2));
        TextView beta = text(a, "BETA", 10, true, UiTheme.accent(a));
        beta.setLetterSpacing(0.3f);
        box.addView(beta);
        box.addView(text(a, title, 19, true, d.text));
        return box;
    }

    private static Button smallButton(Activity a, String label) {
        Button b = new Button(a);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(a, 12), dp(a, 6), dp(a, 12), dp(a, 6));
        b.setBackground(UiTheme.panel(a, false));
        b.setTextColor(UiTheme.def(a).text);
        UiTheme.styleText(a, b, true, false);
        return b;
    }

    // ------------------------------------------------------------ dialog utama

    static void show(Activity a, GameSource src, String gameId) {
        State s = new State();
        s.a = a;
        s.src = src;
        s.gameId = gameId;
        byte[] rawBytes = readGame(s, PLUGINS_JS);
        if (rawBytes == null) {
            Toast.makeText(a, "File js/plugins.js tidak ditemukan di game ini",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (!parsePluginsJs(s, new String(rawBytes, StandardCharsets.UTF_8))) {
            Toast.makeText(a, "js/plugins.js tidak bisa dibaca", Toast.LENGTH_LONG).show();
            return;
        }
        UiTheme.Def d = UiTheme.def(a);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 16), dp(a, 6), dp(a, 16), dp(a, 8));

        s.search = new EditText(a);
        s.search.setHint("Cari plugin...");
        s.search.setSingleLine();
        s.search.setTextColor(d.text);
        s.search.setHintTextColor(d.sub);
        s.search.setBackground(UiTheme.panel(a, false));
        s.search.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));
        UiTheme.styleText(a, s.search, false, false);
        box.addView(s.search);

        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(a, 8), 0, dp(a, 2));
        Button add = smallButton(a, "+ Tambah plugin");
        add.setOnClickListener(v -> showAddDialog(s));
        actions.addView(add);
        Button reset = smallButton(a, "Reset ke asli");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
        rlp.leftMargin = dp(a, 8);
        reset.setLayoutParams(rlp);
        reset.setOnClickListener(v -> confirmReset(s));
        actions.addView(reset);
        box.addView(actions);

        s.listBox = new LinearLayout(a);
        s.listBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(s.listBox);
        rebuildList(s);

        TextView tip = text(a, "Ketuk plugin untuk detail, bantuan, dan parameter. "
                + "Urutan berpengaruh: plugin di atas dimuat lebih dulu. "
                + "Hasil disimpan ke overlay aplikasi, file asli game tidak diubah. "
                + "Berlaku saat game dibuka (ulang).", 12, false, d.sub);
        tip.setPadding(dp(a, 4), dp(a, 12), dp(a, 4), 0);
        box.addView(tip);

        s.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int i, int j, int k) { }
            @Override public void onTextChanged(CharSequence c, int i, int j, int k) {
                rebuildList(s);
            }
            @Override public void afterTextChanged(Editable e) { }
        });

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setCustomTitle(titleView(a, "Plugin Manager"))
                .setView(sv)
                .setPositiveButton("Simpan", (dlg, w) -> {
                    if (!s.dirty) return;
                    if (saveOverlay(s)) {
                        Toast.makeText(a, "Plugin disimpan ke overlay. Berlaku saat game dibuka (ulang).",
                                Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(a, "Gagal menyimpan overlay plugin", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Batal", null));
    }

    private static void rebuildList(State s) {
        Activity a = s.a;
        UiTheme.Def d = UiTheme.def(a);
        s.listBox.removeAllViews();
        String q = s.search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < s.plugins.size(); i++) {
            final int idx = i;
            Plugin p = s.plugins.get(i);
            loadHeader(s, p);
            String desc = !p.plugindesc.isEmpty() ? p.plugindesc : p.description;
            if (!q.isEmpty() && !p.name.toLowerCase(Locale.ROOT).contains(q)
                    && !desc.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown++;

            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(UiTheme.panel(a, false));
            row.setPadding(dp(a, 14), dp(a, 8), dp(a, 10), dp(a, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(a, 8);
            row.setLayoutParams(lp);

            LinearLayout txt = new LinearLayout(a);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            txt.addView(text(a, (idx + 1) + ". " + p.name, 15, true, d.text));
            if (!desc.isEmpty()) txt.addView(text(a, desc, 12, false, d.sub));
            String meta = (p.author.isEmpty() ? "" : p.author)
                    + (p.version.isEmpty() ? "" : (p.author.isEmpty() ? "" : "  ·  ") + "v" + p.version);
            if (!meta.isEmpty()) txt.addView(text(a, meta, 11, false, d.sub));
            row.addView(txt);

            Button up = smallButton(a, "↑");
            up.setEnabled(idx > 0);
            up.setAlpha(idx > 0 ? 1f : 0.35f);
            up.setOnClickListener(v -> {
                Collections.swap(s.plugins, idx, idx - 1);
                s.dirty = true;
                rebuildList(s);
            });
            row.addView(up);
            Button down = smallButton(a, "↓");
            down.setEnabled(idx < s.plugins.size() - 1);
            down.setAlpha(idx < s.plugins.size() - 1 ? 1f : 0.35f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
            dlp.leftMargin = dp(a, 4);
            down.setLayoutParams(dlp);
            down.setOnClickListener(v -> {
                Collections.swap(s.plugins, idx, idx + 1);
                s.dirty = true;
                rebuildList(s);
            });
            row.addView(down);

            Switch sw = new Switch(a);
            sw.setChecked(p.status);
            sw.setOnCheckedChangeListener((b, on) -> {
                p.status = on;
                s.dirty = true;
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
            slp.leftMargin = dp(a, 6);
            sw.setLayoutParams(slp);
            row.addView(sw);

            row.setOnClickListener(v -> showDetail(s, p));
            s.listBox.addView(row);
        }
        if (shown == 0) {
            TextView v = text(a, s.plugins.isEmpty()
                    ? "Tidak ada plugin di game ini." : "Tidak ada plugin yang cocok.",
                    14, false, d.sub);
            v.setPadding(dp(a, 4), dp(a, 14), dp(a, 4), dp(a, 6));
            s.listBox.addView(v);
        }
    }

    // ------------------------------------------------------------ detail + parameter

    private static void showDetail(State s, Plugin p) {
        Activity a = s.a;
        UiTheme.Def d = UiTheme.def(a);
        loadHeader(s, p);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 6), dp(a, 18), dp(a, 8));

        String desc = !p.plugindesc.isEmpty() ? p.plugindesc : p.description;
        if (!desc.isEmpty()) box.addView(text(a, desc, 14, false, d.text));
        String meta = (p.author.isEmpty() ? "" : "Author: " + p.author)
                + (p.version.isEmpty() ? "" : (p.author.isEmpty() ? "" : "\n") + "Version: " + p.version)
                + "\nStatus: " + (p.status ? "ON" : "OFF");
        TextView metaV = text(a, meta, 12, false, d.sub);
        metaV.setPadding(0, dp(a, 6), 0, 0);
        box.addView(metaV);

        if (!p.help.isEmpty()) {
            TextView h = text(a, "BANTUAN", 12, true, UiTheme.accent(a));
            h.setPadding(0, dp(a, 16), 0, dp(a, 4));
            box.addView(h);
            TextView help = text(a, p.help, 13, false, d.text);
            help.setTypeface(Typeface.MONOSPACE);
            box.addView(help);
        }

        // editor parameter: [param, view pembaca nilai]
        final List<Param> editParams = new ArrayList<>();
        final List<java.util.function.Supplier<String>> readers = new ArrayList<>();
        if (!p.params.isEmpty()) {
            TextView h = text(a, "PARAMETER", 12, true, UiTheme.accent(a));
            h.setPadding(0, dp(a, 16), 0, dp(a, 2));
            box.addView(h);
        }
        for (Param prm : p.params) {
            String value = p.parameters.containsKey(prm.name)
                    ? p.parameters.get(prm.name) : prm.def;
            String label = prm.text != null && !prm.text.isEmpty() ? prm.text : prm.name;
            TextView lab = text(a, label, 14, true, d.text);
            lab.setPadding(0, dp(a, 12), 0, 0);
            box.addView(lab);
            if (prm.desc != null && !prm.desc.isEmpty()) {
                box.addView(text(a, prm.desc, 12, false, d.sub));
            }
            editParams.add(prm);
            String type = prm.type.toLowerCase(Locale.ROOT);
            if (type.equals("boolean")) {
                Switch sw = new Switch(a);
                sw.setChecked("true".equalsIgnoreCase(value));
                sw.setText(sw.isChecked()
                        ? (prm.on != null ? prm.on : "ON") : (prm.off != null ? prm.off : "OFF"));
                sw.setTextColor(d.text);
                UiTheme.styleText(a, sw, false, false);
                sw.setOnCheckedChangeListener((b, on) -> sw.setText(on
                        ? (prm.on != null ? prm.on : "ON") : (prm.off != null ? prm.off : "OFF")));
                box.addView(sw);
                readers.add(() -> sw.isChecked() ? "true" : "false");
            } else if ((type.equals("select") || type.equals("combo")) && !prm.options.isEmpty()) {
                List<String> labels = new ArrayList<>();
                int sel = 0;
                for (int i = 0; i < prm.options.size(); i++) {
                    labels.add(prm.options.get(i)[0]);
                    if (prm.options.get(i)[1].equals(value)) sel = i;
                }
                Spinner sp = new Spinner(a);
                ArrayAdapter<String> ad = new ArrayAdapter<>(a,
                        android.R.layout.simple_spinner_item, labels);
                ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                sp.setAdapter(ad);
                sp.setSelection(sel);
                sp.setBackground(UiTheme.panel(a, false));
                box.addView(sp);
                readers.add(() -> prm.options.get(sp.getSelectedItemPosition())[1]);
            } else {
                EditText ed = new EditText(a);
                ed.setText(value);
                ed.setTextColor(d.text);
                ed.setHintTextColor(d.sub);
                ed.setBackground(UiTheme.panel(a, false));
                ed.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 9));
                UiTheme.styleText(a, ed, false, false);
                if (type.equals("number")) {
                    ed.setInputType(InputType.TYPE_CLASS_NUMBER
                            | InputType.TYPE_NUMBER_FLAG_DECIMAL
                            | InputType.TYPE_NUMBER_FLAG_SIGNED);
                    ed.setSingleLine();
                } else if (type.equals("note") || type.startsWith("struct")
                        || type.endsWith("[]")) {
                    ed.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    ed.setSingleLine(false);
                    ed.setMinLines(2);
                } else {
                    ed.setSingleLine();
                }
                if (!type.equals("text") && !type.equals("number") && !type.equals("note")) {
                    TextView raw = text(a, "Tipe " + prm.type + " — edit sebagai teks mentah",
                            11, false, d.sub);
                    box.addView(raw);
                }
                box.addView(ed);
                readers.add(() -> ed.getText().toString());
            }
        }
        if (p.params.isEmpty()) {
            TextView none = text(a, "Plugin ini tidak punya parameter.", 13, false, d.sub);
            none.setPadding(0, dp(a, 14), 0, 0);
            box.addView(none);
        }

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setCustomTitle(titleView(a, p.name))
                .setView(sv)
                .setPositiveButton("Terapkan", (dlg, w) -> {
                    for (int i = 0; i < editParams.size(); i++) {
                        p.parameters.put(editParams.get(i).name, readers.get(i).get());
                    }
                    if (!editParams.isEmpty()) {
                        s.dirty = true;
                        Toast.makeText(a, "Parameter diterapkan. Tekan Simpan di Plugin Manager "
                                + "untuk menyimpan ke overlay.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Edit file", (dlg, w) -> showEditor(s, p))
                .setNegativeButton("Batal", null));
    }

    // ------------------------------------------------------------ edit file / tambah / reset

    private static void showEditor(State s, Plugin p) {
        Activity a = s.a;
        String rel = pluginFileRel(p.name);
        byte[] oldBytes = readGame(s, rel);
        if (oldBytes == null) {
            Toast.makeText(a, "File plugin tidak ditemukan: " + rel, Toast.LENGTH_LONG).show();
            return;
        }
        if (oldBytes.length > MAX_EDIT_BYTES) {
            Toast.makeText(a, "File terlalu besar untuk diedit (>200 KB)", Toast.LENGTH_LONG).show();
            return;
        }
        EditText ed = new EditText(a);
        ed.setText(new String(oldBytes, StandardCharsets.UTF_8));
        ed.setTextColor(UiTheme.def(a).text);
        ed.setTypeface(Typeface.MONOSPACE);
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        ed.setSingleLine(false);
        ed.setGravity(Gravity.TOP);
        ed.setMinHeight(dp(a, 300));
        ScrollView sv = new ScrollView(a);
        sv.addView(ed);
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setCustomTitle(titleView(a, "Edit: " + p.name))
                .setView(sv)
                .setPositiveButton("Simpan ke overlay", (dlg, w) -> {
                    File f = overlayFile(a, s.gameId, rel);
                    if (f != null && writeFile(f,
                            ed.getText().toString().getBytes(StandardCharsets.UTF_8))) {
                        p.headerLoaded = false;
                        p.params.clear();
                        rebuildList(s);
                        Toast.makeText(a, "File plugin disimpan ke overlay, file asli tidak diubah. "
                                + "Berlaku saat game dibuka (ulang).", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(a, "Gagal menyimpan overlay plugin", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Batal", null));
    }

    private static void showAddDialog(State s) {
        Activity a = s.a;
        EditText ed = new EditText(a);
        ed.setSingleLine();
        ed.setHint("Nama plugin (tanpa .js), contoh: AutoWordWrapMZ");
        ed.setTextColor(UiTheme.def(a).text);
        ed.setHintTextColor(UiTheme.def(a).sub);
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setCustomTitle(titleView(a, "Tambah plugin"))
                .setView(ed)
                .setPositiveButton("Buat", (dlg, w) -> {
                    String input = ed.getText().toString().trim();
                    if (input.endsWith(".js")) input = input.substring(0, input.length() - 3);
                    if (!input.matches("[A-Za-z0-9_][A-Za-z0-9_.\\-]*") || input.contains("..")) {
                        Toast.makeText(a, "Nama plugin tidak valid (huruf, angka, _, ., -)",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    for (Plugin p : s.plugins) {
                        if (p.name.equals(input) || p.name.equals(input + ".js")) {
                            Toast.makeText(a, "Plugin sudah ada: " + input, Toast.LENGTH_LONG).show();
                            return;
                        }
                    }
                    File f = overlayFile(a, s.gameId, PLUGINS_DIR + "/" + input + ".js");
                    if (f == null || !writeFile(f, TEMPLATE.getBytes(StandardCharsets.UTF_8))) {
                        Toast.makeText(a, "Gagal membuat file plugin di overlay",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    Plugin p = new Plugin();
                    p.name = input;
                    p.status = true;
                    s.plugins.add(p);
                    s.dirty = true;
                    rebuildList(s);
                    Toast.makeText(a, "Plugin " + input + " dibuat di overlay. Tekan Simpan "
                            + "di Plugin Manager untuk mendaftarkannya.", Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("Batal", null));
    }

    private static void confirmReset(State s) {
        Activity a = s.a;
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setCustomTitle(titleView(a, "Reset ke asli?"))
                .setMessage("Semua perubahan Plugin Manager untuk game ini (overlay plugins.js "
                        + "dan file plugin) dihapus, game kembali memakai plugin aslinya. "
                        + "File asli game memang tidak pernah diubah.")
                .setPositiveButton("Reset", (dlg, w) -> {
                    deleteRec(overlayDir(a, s.gameId));
                    Toast.makeText(a, "Overlay plugin dihapus, plugin asli dipakai lagi.",
                            Toast.LENGTH_LONG).show();
                    show(a, s.src, s.gameId);
                })
                .setNegativeButton("Batal", null));
    }
}
