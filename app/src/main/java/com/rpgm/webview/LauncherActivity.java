package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebStorage;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Layar utama bergaya "Game Space" (landscape): latar belakang = gambar judul game yang sedang dipilih,
 * deretan kartu game di bawah (geser, otomatis berhenti di tengah), tombol aksi di kiri.
 */
public class LauncherActivity extends Activity {

    private static final int REQ_PICK = 41;
    private static final int BASE = Color.rgb(12, 12, 20);
    private static final int ACCENT = Color.rgb(255, 216, 102);

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> big = new LruCache<>(4);

    private FrameLayout root;
    private ImageView bgA, bgB, front;
    private HorizontalScrollView hsv;
    private LinearLayout strip;
    private LinearLayout info;
    private TextView tvEngine, tvTitle, tvEmpty;

    private List<GameStore.Game> games = new ArrayList<>();
    private final java.util.Set<String> missing = new java.util.HashSet<>();
    private final List<TextView> badges = new ArrayList<>();
    private TextView playPill;
    private String relinkId; // game yang sedang dicarikan folder pengganti
    private final List<FrameLayout> cards = new ArrayList<>();
    private final List<ImageView> thumbs = new ArrayList<>();
    private final List<View> sheens = new ArrayList<>();
    private int cur = -1;
    private int cardW, cardH, gap;
    private boolean touching;

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    // ---------------------------------------------------------------- UI

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        root = new FrameLayout(this);
        root.setBackgroundColor(BASE);

        bgA = bg();
        bgB = bg();
        bgB.setAlpha(0f);
        front = bgA;
        root.addView(bgA);
        root.addView(bgB);

        // scrim kiri dan bawah supaya teks terbaca di atas gambar apa pun
        View left = new View(this);
        left.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.argb(170, 12, 12, 20), Color.argb(90, 12, 12, 20), Color.argb(0, 12, 12, 20)}));
        root.addView(left, new FrameLayout.LayoutParams(-1, -1));
        View bottom = new View(this);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(0, 12, 12, 20), Color.argb(185, 12, 12, 20)}));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM);
        bl.height = Math.round(getResources().getDisplayMetrics().heightPixels * 0.62f);
        root.addView(bottom, bl);

        // bar atas
        TextView brand = new TextView(this);
        brand.setText("RPGM PLAYER");
        brand.setTextColor(ACCENT);
        brand.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        brand.setLetterSpacing(0.12f);
        brand.setPadding(dp(16), dp(8), dp(16), dp(8));
        brand.setBackground(Glass.drawable(this, 30, false));
        FrameLayout.LayoutParams brl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        brl.setMargins(dp(28), dp(20), 0, 0);
        root.addView(brand, brl);

        TextView add = pill("+  TAMBAH GAME", true);
        add.setOnClickListener(v -> pickFolder());
        FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        al.setMargins(0, dp(14), dp(24), 0);
        root.addView(add, al);

        // panel info kiri
        info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setBackground(Glass.drawable(this, 28, false));
        info.setPadding(dp(22), dp(18), dp(22), dp(18));
        info.setGravity(Gravity.START | Gravity.BOTTOM);
        tvEngine = new TextView(this);
        tvEngine.setTextColor(ACCENT);
        tvEngine.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvEngine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvEngine.setLetterSpacing(0.1f);
        info.addView(tvEngine);
        tvTitle = new TextView(this);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        tvTitle.setMaxLines(2);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        tvTitle.setShadowLayer(8f, 0f, 2f, Color.BLACK);
        tvTitle.setPadding(0, dp(2), 0, dp(12));
        info.addView(tvTitle);

        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        TextView play = pill("▶  MAINKAN", true);
        playPill = play;
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        play.setPadding(dp(28), dp(12), dp(28), dp(12));
        play.setOnClickListener(v -> play(current()));
        acts.addView(play);
        acts.addView(smallPill("PENGATURAN", v -> {
            GameStore.Game g = current();
            if (g != null) GameConfigDialog.show(this, g, this::refresh);
        }));
        acts.addView(smallPill("PINTASAN", v -> pin(current())));
        acts.addView(smallPill("HAPUS", v -> showDeleteMenu(current())));
        info.addView(acts);

        FrameLayout.LayoutParams il = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.BOTTOM);
        il.setMargins(dp(28), 0, 0, 0);
        root.addView(info, il);

        // deretan kartu
        hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        hsv.addView(strip, new FrameLayout.LayoutParams(-2, -1));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        root.addView(hsv, hl);

        tvEmpty = new TextView(this);
        tvEmpty.setText("Belum ada game.\n\nTap \"+ TAMBAH GAME\", lalu pilih folder game\n"
                + "(yang berisi index.html, atau yang punya subfolder www).\n"
                + "Game tidak disalin; dibaca langsung dari folder itu.");
        tvEmpty.setTextColor(Color.argb(220, 255, 255, 255));
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvEmpty.setPadding(dp(28), dp(22), dp(28), dp(22));
        tvEmpty.setBackground(Glass.drawable(this, 28, false));
        root.addView(tvEmpty, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        hsv.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) touching = true;
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                touching = false;
                ui.removeCallbacks(snap);
                ui.postDelayed(snap, 120);
            }
            return false;
        });
        hsv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            int i = indexAt(x);
            if (i != cur) setFocus(i);
            ui.removeCallbacks(snap);
            if (!touching) ui.postDelayed(snap, 140);
        });

        setContentView(root);
        UpdateChecker.check(this);
    }

    private ImageView bg() {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        return v;
    }

    private TextView pill(String text, boolean accent) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(18), dp(9), dp(18), dp(9));
        t.setTextColor(accent ? Color.rgb(20, 20, 30) : Color.WHITE);
        t.setBackground(Glass.drawable(this, 30, accent));
        t.setElevation(dp(6));
        Glass.pressFx(t);
        return t;
    }

    private TextView smallPill(String text, View.OnClickListener l) {
        TextView t = pill(text, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(8);
        lp.gravity = Gravity.CENTER_VERTICAL;
        t.setLayoutParams(lp);
        return t;
    }

    // ---------------------------------------------------------------- daftar & fokus

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
        super.onDestroy();
    }

    private GameStore.Game current() {
        return (cur >= 0 && cur < games.size()) ? games.get(cur) : null;
    }

    private int step() {
        return cardW + gap;
    }

    private int indexAt(int scrollX) {
        if (games.isEmpty()) return -1;
        int i = Math.round(scrollX / (float) step());
        return Math.max(0, Math.min(games.size() - 1, i));
    }

    private final Runnable snap = new Runnable() {
        @Override
        public void run() {
            if (touching || cur < 0) return;
            int target = cur * step();
            if (Math.abs(hsv.getScrollX() - target) > 2) hsv.smoothScrollTo(target, 0);
        }
    };

    private void refresh() {
        int sw = root.getWidth(), sh = root.getHeight();
        if (sw <= 0 || sh <= 0) {
            root.post(this::refresh);
            return;
        }
        String keepId = current() != null ? current().id
                : getSharedPreferences("launcher", MODE_PRIVATE).getString("last", null);
        games = GameStore.load(this);
        strip.removeAllViews();
        cards.clear();
        thumbs.clear();
        sheens.clear();
        badges.clear();
        missing.clear();
        big.evictAll();
        cur = -1;

        boolean empty = games.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        info.setVisibility(empty ? View.GONE : View.VISIBLE);
        hsv.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            front.setImageDrawable(null);
            return;
        }

        cardH = Math.round(sh * 0.30f);
        cardW = Math.round(cardH * 1.45f);
        gap = dp(14);
        int side = (sw - cardW) / 2;
        info.setPadding(dp(22), dp(18), dp(22), dp(18));
        ((FrameLayout.LayoutParams) info.getLayoutParams()).bottomMargin = cardH + dp(44);
        info.setLayoutParams(info.getLayoutParams());
        hsv.setPadding(0, 0, 0, dp(20));
        hsv.setClipToPadding(false);

        View lead = new View(this);
        strip.addView(lead, new LinearLayout.LayoutParams(side - gap, 1));
        int start = 0;
        for (int i = 0; i < games.size(); i++) {
            GameStore.Game g = games.get(i);
            if (g.id.equals(keepId)) start = i;
            strip.addView(card(g, i));
        }
        View tail = new View(this);
        strip.addView(tail, new LinearLayout.LayoutParams(side, 1));

        final int st = start;
        hsv.post(() -> {
            hsv.scrollTo(st * step(), 0);
            setFocus(st);
        });

        // buat sampul yang belum ada, lalu perbarui tampilan
        for (int i = 0; i < games.size(); i++) {
            final GameStore.Game g = games.get(i);
            final int idx = i;
            if (GameCovers.file(this, g.id).isFile()) continue;
            io.execute(() -> {
                try {
                    SafGameSource s = new SafGameSource(this, Uri.parse(g.uri), g.rootDoc);
                    if (GameCovers.ensure(this, g, s)) ui.post(() -> onCoverReady(g.id, idx));
                } catch (RuntimeException ignored) {
                }
            });
        }
        // deteksi folder game yang sudah tidak ada / izinnya dicabut:
        // kartu otomatis abu-abu + badge, tanpa menghapus dari daftar
        for (int i = 0; i < games.size(); i++) {
            final GameStore.Game g = games.get(i);
            final int idx = i;
            io.execute(() -> {
                boolean ok;
                try {
                    SafGameSource s = new SafGameSource(this, Uri.parse(g.uri), g.rootDoc);
                    ok = s.length("/index.html") >= 0;
                } catch (RuntimeException e) {
                    ok = false;
                }
                if (!ok) ui.post(() -> markMissing(g.id, idx));
            });
        }
        io.execute(this::updateDynamicShortcuts);
    }

    private void onCoverReady(String id, int idx) {
        if (idx >= thumbs.size() || idx >= games.size() || !games.get(idx).id.equals(id)) return;
        Bitmap t = GameCovers.load(this, id, 640);
        if (t != null) {
            thumbs.get(idx).setImageBitmap(t);
            thumbs.get(idx).setTag(null);
        }
        if (idx == cur) showBackground(games.get(idx), true);
    }

    private FrameLayout card(GameStore.Game g, int idx) {
        FrameLayout c = new FrameLayout(this);
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(190, 70, 80, 130), Color.argb(190, 30, 32, 54)});
        shape.setCornerRadius(dp(20));
        shape.setStroke(Math.max(1, dp(1)), Color.argb(110, 255, 255, 255));
        c.setBackground(shape);
        c.setClipToOutline(true);
        c.setElevation(dp(8));

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        c.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        Bitmap t = GameCovers.load(this, g.id, 640);
        if (t != null) iv.setImageBitmap(t);
        else {
            TextView ch = new TextView(this);
            ch.setText(g.title.isEmpty() ? "?" : g.title.substring(0, 1).toUpperCase());
            ch.setTextColor(Color.argb(160, 255, 255, 255));
            ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
            ch.setTypeface(Typeface.DEFAULT_BOLD);
            c.addView(ch, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        TextView cap = new TextView(this);
        cap.setText(g.title);
        cap.setTextColor(Color.WHITE);
        cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        cap.setSingleLine();
        cap.setEllipsize(TextUtils.TruncateAt.END);
        cap.setPadding(dp(10), dp(18), dp(10), dp(8));
        cap.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(0, 20, 24, 40), Color.argb(170, 20, 24, 40)}));
        c.addView(cap, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        // kilau kaca yang menyapu kartu saat kartu jadi fokus
        View sheen = new View(this);
        sheen.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.argb(0, 255, 255, 255), Color.argb(64, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)}));
        sheen.setAlpha(0f);
        FrameLayout.LayoutParams shp = new FrameLayout.LayoutParams(Math.round(cardW * 0.55f), -1);
        c.addView(sheen, shp);
        sheens.add(sheen);
        // badge folder hilang (tampil setelah deteksi selesai)
        TextView badge = new TextView(this);
        badge.setText("FOLDER TIDAK DITEMUKAN");
        badge.setTextColor(Color.WHITE);
        badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.argb(215, 90, 90, 98));
        badgeBg.setCornerRadius(dp(20));
        badgeBg.setStroke(Math.max(1, dp(1)), Color.argb(160, 255, 255, 255));
        badge.setBackground(badgeBg);
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        blp.topMargin = dp(10);
        c.addView(badge, blp);
        badges.add(badge);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
        lp.rightMargin = gap;
        c.setLayoutParams(lp);
        c.setScaleX(0.88f);
        c.setScaleY(0.88f);
        c.setAlpha(0.65f);
        c.setOnClickListener(v -> {
            if (idx == cur) play(g);
            else hsv.smoothScrollTo(idx * step(), 0);
        });
        c.setOnLongClickListener(v -> {
            if (idx != cur) hsv.smoothScrollTo(idx * step(), 0);
            showDeleteMenu(g);
            return true;
        });
        cards.add(c);
        thumbs.add(iv);
        return c;
    }

    private void setFocus(int i) {
        if (i < 0 || i >= games.size() || i == cur) return;
        cur = i;
        GameStore.Game g = games.get(i);
        for (int k = 0; k < cards.size(); k++) {
            boolean on = k == i;
            boolean miss = missing.contains(games.get(k).id);
            cards.get(k).animate().scaleX(on ? 1f : 0.88f).scaleY(on ? 1f : 0.88f)
                    .alpha(miss ? (on ? 0.55f : 0.4f) : (on ? 1f : 0.65f)).setDuration(160).start();
            cards.get(k).setForeground(on ? ring() : null);
        }
        if (i < sheens.size()) {
            View sheen = sheens.get(i);
            sheen.animate().cancel();
            sheen.setTranslationX(-cardW * 0.7f);
            sheen.setAlpha(1f);
            sheen.animate().translationX(cardW * 1.1f).alpha(0f).setDuration(750).start();
        }
        tvTitle.setText(g.title);
        updateInfoState();
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("last", g.id).apply();
        showBackground(g, false);
    }

    private GradientDrawable ring() {
        GradientDrawable r = new GradientDrawable();
        r.setCornerRadius(dp(20));
        r.setStroke(dp(2), Color.argb(235, 255, 240, 200));
        r.setColor(Color.TRANSPARENT);
        return r;
    }

    private void showBackground(GameStore.Game g, boolean force) {
        final String id = g.id;
        Bitmap bm = big.get(id);
        if (bm == null) {
            io.execute(() -> {
                Bitmap b = GameCovers.load(this, id, 1280);
                ui.post(() -> {
                    if (b != null) big.put(id, b);
                    if (current() != null && current().id.equals(id)) applyBackground(b);
                });
            });
            return;
        }
        applyBackground(bm);
    }

    private void applyBackground(Bitmap bm) {
        ImageView nxt = front == bgA ? bgB : bgA;
        nxt.setImageBitmap(blurred(bm));
        nxt.animate().cancel();
        front.animate().cancel();
        nxt.setAlpha(0f);
        nxt.animate().alpha(1f).setDuration(380).start();
        front.animate().alpha(0f).setDuration(380).start();
        front = nxt;
        // zoom sangat pelan supaya latar terasa hidup di balik kaca
        nxt.setScaleX(1.04f);
        nxt.setScaleY(1.04f);
        android.animation.ObjectAnimator sx =
                android.animation.ObjectAnimator.ofFloat(nxt, "scaleX", 1.04f, 1.12f);
        android.animation.ObjectAnimator sy =
                android.animation.ObjectAnimator.ofFloat(nxt, "scaleY", 1.04f, 1.12f);
        sx.setDuration(14000);
        sy.setDuration(14000);
        sx.setStartDelay(400);
        sy.setStartDelay(400);
        sx.start();
        sy.start();
    }

    /** Blur murah: kecilkan bitmap, ImageView meregangkannya lagi jadi lembut. */
    private static Bitmap blurred(Bitmap bm) {
        if (bm == null) return null;
        try {
            int w = Math.max(24, bm.getWidth() / 10);
            int h = Math.max(24, bm.getHeight() / 10);
            Bitmap small = Bitmap.createScaledBitmap(bm, w, h, true);
            return Bitmap.createScaledBitmap(small, bm.getWidth(), bm.getHeight(), true);
        } catch (RuntimeException e) {
            return bm;
        }
    }

    // ---------------------------------------------------------------- aksi

    private void markMissing(String id, int idx) {
        if (idx >= games.size() || !games.get(idx).id.equals(id)) return;
        missing.add(id);
        // abu-abu: sampul grayscale, kartu redup, badge tampil
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(0f);
        if (idx < thumbs.size()) {
            thumbs.get(idx).setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        }
        if (idx < badges.size()) badges.get(idx).setVisibility(View.VISIBLE);
        if (idx < cards.size()) cards.get(idx).setAlpha(idx == cur ? 0.55f : 0.4f);
        if (idx == cur) updateInfoState();
    }

    private void updateInfoState() {
        GameStore.Game g = current();
        boolean miss = g != null && missing.contains(g.id);
        tvTitle.setTextColor(miss ? Color.rgb(170, 170, 178) : Color.WHITE);
        tvEngine.setText(miss ? "FOLDER TIDAK DITEMUKAN"
                : (g == null || g.engine.isEmpty() ? "GAME WEB" : g.engine.toUpperCase()));
        if (playPill != null) {
            playPill.setText(miss ? "FOLDER HILANG" : "▶  MAINKAN");
            playPill.setAlpha(miss ? 0.45f : 1f);
        }
    }

    private void showMissingDialog(GameStore.Game g) {
        new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle(g.title)
                .setMessage("Folder game ini tidak ditemukan. Mungkin sudah dipindah, "
                        + "dihapus, atau izin foldernya dicabut.\n\n"
                        + "Cari & pilih folder game yang baru (data simpanan dan "
                        + "pengaturan tetap dipakai), atau hapus game ini dari daftar.")
                .setPositiveButton("Cari & pilih folder", (d, w) -> {
                    relinkId = g.id;
                    pickFolder();
                })
                .setNeutralButton("Hapus game", (d, w) -> confirmRemove(g))
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void play(GameStore.Game g) {
        if (g == null) return;
        if (missing.contains(g.id)) {
            showMissingDialog(g);
            return;
        }
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_GAME_ID, g.id);
        startActivity(i);
    }

    private void pin(GameStore.Game g) {
        if (g == null) return;
        if (Build.VERSION.SDK_INT < 26) {
            Toast.makeText(this, "Pintasan layar utama butuh Android 8+", Toast.LENGTH_LONG).show();
            return;
        }
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) {
            Toast.makeText(this, "Launcher HP ini tidak mendukung pintasan", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            sm.requestPinShortcut(shortcutFor(g, 192), null);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Gagal membuat pintasan", Toast.LENGTH_LONG).show();
        }
    }

    private ShortcutInfo shortcutFor(GameStore.Game g, int iconSize) {
        Intent i = new Intent(this, MainActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.putExtra(MainActivity.EXTRA_GAME_ID, g.id);
        Bitmap cover = GameCovers.load(this, g.id, 400);
        Icon icon = cover != null ? Icon.createWithBitmap(GameCovers.square(cover, iconSize))
                : Icon.createWithResource(this, R.mipmap.ic_launcher);
        return new ShortcutInfo.Builder(this, "game_" + g.id)
                .setShortLabel(g.title.length() > 12 ? g.title.substring(0, 12) : g.title)
                .setLongLabel(g.title)
                .setIcon(icon)
                .setIntent(i)
                .build();
    }

    /** Tahan ikon aplikasi di layar utama: pintasan ke 4 game terakhir di daftar. */
    private void updateDynamicShortcuts() {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null) return;
            List<ShortcutInfo> l = new ArrayList<>();
            List<GameStore.Game> gl = GameStore.load(this);
            String last = getSharedPreferences("launcher", MODE_PRIVATE).getString("last", null);
            // game terakhir dipilih lebih dulu
            for (GameStore.Game g : gl) if (g.id.equals(last) && l.size() < 4) l.add(shortcutFor(g, 128));
            for (GameStore.Game g : gl) if (!g.id.equals(last) && l.size() < 4) l.add(shortcutFor(g, 128));
            sm.setDynamicShortcuts(l);
        } catch (RuntimeException ignored) {
        }
    }

    private void showDeleteMenu(GameStore.Game g) {
        if (g == null) return;
        String[] items = {"Hapus data simpanan game...", "Hapus dari daftar"};
        new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle(g.title)
                .setItems(items, (d, w) -> {
                    if (w == 0) confirmWipe(g);
                    else confirmRemove(g);
                })
                .show();
    }

    private void confirmWipe(GameStore.Game g) {
        new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle("Hapus data simpanan?")
                .setMessage("Semua save game dan pengaturan milik \"" + g.title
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
        getSharedPreferences("trans_" + g.id, MODE_PRIVATE).edit().clear().apply();
        try {
            WebStorage.getInstance().deleteOrigin("https://" + g.host());
        } catch (RuntimeException ignored) {
        }
    }

    private void confirmRemove(GameStore.Game g) {
        new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle("Hapus dari daftar?")
                .setMessage("Game dihapus dari daftar. File di foldermu tetap ada. Data simpanan ikut dihapus.")
                .setPositiveButton("Hapus", (d, w) -> {
                    wipeData(g);
                    GameCovers.delete(this, g.id);
                    GameStore.remove(this, g.id);
                    try {
                        getContentResolver().releasePersistableUriPermission(Uri.parse(g.uri),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } catch (RuntimeException ignored) {
                    }
                    cur = -1;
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
        // Plugin Manager perlu MENULIS ke folder game (plugins.js, file plugin
        // baru, backup .bak). Tanpa FLAG_GRANT_WRITE_URI_PERMISSION, izin yang
        // tersimpan hanya baca dan semua simpan Plugin Manager gagal.
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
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
        if (req != REQ_PICK) return;
        if (res != RESULT_OK || data == null || data.getData() == null) {
            relinkId = null;
            return;
        }
        final Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (RuntimeException ignored) {
        }
        Toast.makeText(this, "Memeriksa folder...", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            SafGameSource s = SafGameSource.probe(this, tree);
            if (s == null) {
                relinkId = null;
                ui.post(() -> new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                        .setTitle("Game tidak ditemukan")
                        .setMessage("Folder itu tidak berisi index.html (dan tidak ada subfolder www yang berisi "
                                + "index.html). Pilih folder yang berisi file game RPG Maker.")
                        .setPositiveButton("OK", null)
                        .show());
                return;
            }
            GameStore.Game old = relinkId != null ? GameStore.find(this, relinkId) : null;
            relinkId = null;
            GameStore.Game g = new GameStore.Game();
            g.uri = tree.toString();
            g.rootDoc = s.rootDocId();
            if (old != null) {
                // relink: id dipertahankan supaya save, pengaturan tombol,
                // cache terjemahan, dan pintasan tetap nyambung
                g.id = old.id;
                g.title = old.title;
                g.engine = detectEngine(s);
                if (g.engine.isEmpty()) g.engine = old.engine;
                GameCovers.delete(this, g.id);
                GameCovers.ensure(this, g, s);
                GameStore.put(this, g);
                if (!old.uri.equals(g.uri)) {
                    try {
                        getContentResolver().releasePersistableUriPermission(Uri.parse(old.uri),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } catch (RuntimeException ignored) {
                    }
                }
            } else {
                g.id = GameStore.makeId(g.uri, g.rootDoc);
                g.engine = detectEngine(s);
                g.title = readTitle(s, tree);
                GameCovers.ensure(this, g, s);
                GameStore.put(this, g);
            }
            final boolean relinked = old != null;
            getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("last", g.id).apply();
            ui.post(() -> {
                cur = -1;
                refresh();
                Toast.makeText(this, (relinked ? "Folder diganti: " : "Ditambahkan: ") + g.title,
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private static String detectEngine(GameSource s) {
        if (s.length("/js/rmmz_core.js") >= 0) return "RPG Maker MZ";
        if (s.length("/js/rpg_core.js") >= 0) return "RPG Maker MV";
        return "";
    }

    private String readTitle(GameSource s, Uri tree) {
        org.json.JSONObject sys = GameCovers.readSystem(s);
        if (sys != null) {
            String t = sys.optString("gameTitle", "").trim();
            if (!t.isEmpty()) return t;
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
