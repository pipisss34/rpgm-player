package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebStorage;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Layar utama: daftar game + tombol tambah folder game (konsep seperti PPSSPP). */
public class LauncherActivity extends Activity {

    private static final int REQ_PICK = 41;
    private static final int BG = Color.rgb(16, 16, 24);
    private static final int CARD = Color.rgb(30, 30, 44);
    private static final int ACCENT = Color.rgb(255, 216, 102);

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private LinearLayout list;

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(28), dp(16), dp(96));

        TextView title = new TextView(this);
        title.setText("RPGM Player");
        title.setTextColor(ACCENT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Pemutar game RPG Maker MV/MZ. Tambahkan folder game dari penyimpanan HP-mu, lalu mainkan.");
        sub.setTextColor(Color.argb(190, 255, 255, 255));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setPadding(0, dp(4), 0, dp(14));
        col.addView(sub);

        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        TextView fab = new TextView(this);
        fab.setText("+  TAMBAH GAME");
        fab.setTextColor(Color.rgb(20, 20, 30));
        fab.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        fab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        fab.setGravity(Gravity.CENTER);
        fab.setPadding(dp(22), dp(14), dp(22), dp(14));
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(ACCENT);
        fg.setCornerRadius(dp(28));
        fab.setBackground(fg);
        fab.setElevation(dp(6));
        fab.setOnClickListener(v -> pickFolder());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, dp(18), dp(22));
        root.addView(fab, lp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- daftar

    private void refresh() {
        list.removeAllViews();
        List<GameStore.Game> games = GameStore.load(this);
        if (games.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("Belum ada game.\n\nTap \"+ TAMBAH GAME\", lalu pilih folder game "
                    + "(folder yang berisi index.html, atau yang punya subfolder www). "
                    + "Game tidak disalin; dibaca langsung dari folder itu.");
            t.setTextColor(Color.argb(200, 255, 255, 255));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setPadding(dp(4), dp(30), dp(4), 0);
            list.addView(t);
            return;
        }
        for (GameStore.Game g : games) list.addView(row(g));
    }

    private View row(GameStore.Game g) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(12));
        r.setBackground(bg);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.bottomMargin = dp(10);
        r.setLayoutParams(rl);

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable ib = new GradientDrawable();
        ib.setColor(Color.rgb(50, 50, 70));
        ib.setCornerRadius(dp(10));
        icon.setBackground(ib);
        icon.setClipToOutline(true);
        r.addView(icon, new LinearLayout.LayoutParams(dp(60), dp(60)));
        loadIcon(g, icon);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
        tl.leftMargin = dp(14);
        r.addView(txt, tl);

        TextView name = new TextView(this);
        name.setText(g.title);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine();
        name.setEllipsize(TextUtils.TruncateAt.END);
        txt.addView(name);

        TextView eng = new TextView(this);
        eng.setText(g.engine.isEmpty() ? "Game web" : g.engine);
        eng.setTextColor(Color.argb(160, 255, 255, 255));
        eng.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txt.addView(eng);

        r.setOnClickListener(v -> play(g));
        r.setOnLongClickListener(v -> {
            showItemMenu(g);
            return true;
        });
        return r;
    }

    private void loadIcon(GameStore.Game g, ImageView iv) {
        io.execute(() -> {
            try {
                SafGameSource s = new SafGameSource(this, Uri.parse(g.uri), g.rootDoc);
                byte[] d = s.readSmall("/icon/icon.png", 2_000_000);
                if (d == null) return;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(d, 0, d.length, o);
                int ss = 1;
                while (o.outWidth / ss > 256) ss *= 2;
                o.inJustDecodeBounds = false;
                o.inSampleSize = ss;
                Bitmap bm = BitmapFactory.decodeByteArray(d, 0, d.length, o);
                if (bm != null) ui.post(() -> iv.setImageBitmap(bm));
            } catch (RuntimeException ignored) {
            }
        });
    }

    private void play(GameStore.Game g) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_GAME_ID, g.id);
        startActivity(i);
    }

    private void showItemMenu(GameStore.Game g) {
        String[] items = {"Mainkan", "Hapus data simpanan game...", "Hapus dari daftar"};
        new AlertDialog.Builder(this)
                .setTitle(g.title)
                .setItems(items, (d, w) -> {
                    if (w == 0) play(g);
                    else if (w == 1) confirmWipe(g);
                    else confirmRemove(g);
                })
                .show();
    }

    private void confirmWipe(GameStore.Game g) {
        new AlertDialog.Builder(this)
                .setTitle("Hapus data simpanan?")
                .setMessage("Semua save game, pengaturan, dan cache terjemahan milik \"" + g.title
                        + "\" di aplikasi ini akan dihapus. File game di foldermu tidak disentuh.")
                .setPositiveButton("Hapus", (d, w) -> {
                    wipeData(g);
                    Toast.makeText(this, "Data simpanan dihapus", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void wipeData(GameStore.Game g) {
        deleteRec(new File(new File(getFilesDir(), "nodefs"), g.id));
        getSharedPreferences("pad_" + g.id, MODE_PRIVATE).edit().clear().apply();
        try {
            WebStorage.getInstance().deleteOrigin("https://" + g.host());
        } catch (RuntimeException ignored) {
        }
    }

    private void confirmRemove(GameStore.Game g) {
        new AlertDialog.Builder(this)
                .setTitle("Hapus dari daftar?")
                .setMessage("Game dihapus dari daftar. File di foldermu tetap ada. Data simpanan ikut dihapus.")
                .setPositiveButton("Hapus", (d, w) -> {
                    wipeData(g);
                    GameStore.remove(this, g.id);
                    try {
                        getContentResolver().releasePersistableUriPermission(Uri.parse(g.uri),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (RuntimeException ignored) {
                    }
                    refresh();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private static void deleteRec(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRec(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    // ---------------------------------------------------------------- tambah game

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Pemilih folder tidak tersedia di perangkat ini", Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (RuntimeException ignored) {
        }
        Toast.makeText(this, "Memeriksa folder...", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            SafGameSource s = SafGameSource.probe(this, tree);
            if (s == null) {
                ui.post(() -> new AlertDialog.Builder(this)
                        .setTitle("Game tidak ditemukan")
                        .setMessage("Folder itu tidak berisi index.html (dan tidak ada subfolder www yang berisi "
                                + "index.html). Pilih folder yang berisi file game RPG Maker.")
                        .setPositiveButton("OK", null)
                        .show());
                return;
            }
            GameStore.Game g = new GameStore.Game();
            g.uri = tree.toString();
            g.rootDoc = s.rootDocId();
            g.id = GameStore.makeId(g.uri, g.rootDoc);
            g.engine = detectEngine(s);
            g.title = readTitle(s, tree);
            GameStore.put(this, g);
            ui.post(() -> {
                refresh();
                Toast.makeText(this, "Ditambahkan: " + g.title, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private static String detectEngine(GameSource s) {
        if (s.length("/js/rmmz_core.js") >= 0) return "RPG Maker MZ";
        if (s.length("/js/rpg_core.js") >= 0) return "RPG Maker MV";
        return "";
    }

    private String readTitle(GameSource s, Uri tree) {
        try (InputStream in = s.open("/data/System.json")) {
            if (in != null) {
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                String txt = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                if (txt.startsWith("﻿")) txt = txt.substring(1);
                String t = new JSONObject(txt).optString("gameTitle", "").trim();
                if (!t.isEmpty()) return t;
            }
        } catch (Exception ignored) {
        }
        try (android.database.Cursor c = getContentResolver().query(
                DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)),
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (RuntimeException ignored) {
        }
        return "Game";
    }
}
