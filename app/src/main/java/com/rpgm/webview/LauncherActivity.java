package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebStorage;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Launcher RPGM Player (landscape). Tema awal "Arena": panel miring,
 * kartu game besar di tengah, gerigi setting global, profil player.
 * Background = cover game terpilih transparan 25% + running teks miring
 * (kecuali tema Windows 10/95). Splash di sini KHUSUS buka launcher;
 * splash loading game (SplashView) tidak diubah.
 */
public class LauncherActivity extends Activity {

    private static final int REQ_PICK = 41;
    private static final int REQ_PHOTO = 42;
    private static boolean splashShown; // sekali per proses

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);

    private FrameLayout root;
    private ImageView bgImg;
    private FrameLayout content;
    private TextView topInfo;
    private HorizontalScrollView hsv;
    private View plusSlideCard;

    private List<GameStore.Game> games = new ArrayList<>();
    private final java.util.Set<String> missing = new java.util.HashSet<>();
    private final List<FrameLayout> cards = new ArrayList<>();
    private final List<ImageView> thumbs = new ArrayList<>();
    private final List<TextView> badges = new ArrayList<>();
    private final List<TextView> playBtns = new ArrayList<>();
    private final List<TextView> titleViews = new ArrayList<>();
    private String relinkId;
    private int cur = -1;
    private int cardW, gap, slideOffset;
    private boolean touching;

    private int dp(float v) {
        return UiTheme.dp(this, v);
    }

    private UiTheme.Def def() {
        return UiTheme.def(this);
    }

    // ---------------------------------------------------------------- UI dasar

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        buildUi();
        if (!splashShown) {
            splashShown = true;
            showLauncherSplash();
        }
        UpdateChecker.check(this);
    }

    private void buildUi() {
        UiTheme.Def d = def();
        root = new FrameLayout(this);
        root.setBackground(UiTheme.background(this));

        // background: cover game terpilih, transparan 25%
        bgImg = new ImageView(this);
        bgImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgImg.setAlpha(0.25f);
        root.addView(bgImg, new FrameLayout.LayoutParams(-1, -1));

        // running teks miring (tema Windows 10/95: view-nya sendiri yang diam)
        root.addView(new UiTheme.RunningText(this, "RPGM PLAYER  ✦  RPG MAKER MV / MZ  ✦  "),
                new FrameLayout.LayoutParams(-1, -1));

        content = new FrameLayout(this);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -1);
        cl.topMargin = dp(72);
        cl.bottomMargin = dp(34);
        root.addView(content, cl);

        // ---- bar atas: gerigi + profil | judul tengah | info + (+)
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(14), dp(10), dp(14), 0);

        TextView gear = topBtn("⚙");
        gear.setContentDescription("Pengaturan");
        gear.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto));
        top.addView(gear);

        if (UiTheme.plusPos(this) == 1) {
            TextView plus = topBtn("+");
            plus.setContentDescription("Tambah game");
            plus.setOnClickListener(v -> pickFolder());
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
            pl.leftMargin = dp(8);
            plus.setLayoutParams(pl);
            top.addView(plus);
        }

        // badge profil ala nameplate dekat gerigi
        Bitmap photo = GlobalSettings.photo(this);
        View badge = UiTheme.profileBadge(this, photo, UiTheme.nickname(this), 0.92f);
        badge.setContentDescription("Profil player");
        badge.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto));
        LinearLayout.LayoutParams prl = new LinearLayout.LayoutParams(-2, -2);
        prl.leftMargin = dp(8);
        badge.setLayoutParams(prl);
        top.addView(badge);

        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView brand = new TextView(this);
        brand.setText("✕ RPGM PLAYER");
        brand.setTextColor(d.text);
        UiTheme.styleText(this, brand, true, true);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        brand.setLetterSpacing(0.08f);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(dp(38), dp(11), dp(38), dp(12));
        brand.setBackground(UiTheme.brand(this));
        if (UiTheme.theme(this) == UiTheme.WIN95) brand.setTextColor(Color.WHITE);
        if (UiTheme.theme(this) == UiTheme.PERSONA) brand.setTextColor(Color.WHITE);
        top.addView(brand);

        View spacer2 = new View(this);
        top.addView(spacer2, new LinearLayout.LayoutParams(0, 1, 1f));

        topInfo = new TextView(this);
        topInfo.setTextColor(d.text);
        topInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        topInfo.setGravity(Gravity.CENTER);
        topInfo.setPadding(dp(26), dp(9), dp(26), dp(9));
        topInfo.setBackground(UiTheme.slanted(this, false));
        top.addView(topInfo);

        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        UiTheme.enter(this, top, 0);

        // ---- strip footer bawah
        TextView footer = new TextView(this);
        String nick = UiTheme.nickname(this);
        footer.setText("✦  RPGM Player" + (nick.isEmpty() ? "" : "  ·  " + nick));
        footer.setTextColor(d.text);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(6), 0, dp(6));
        footer.setBackground(UiTheme.footer(this));
        UiTheme.styleText(this, footer, false, false);
        root.addView(footer, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        UiTheme.enter(this, footer, 1);

        setContentView(root);
    }

    private TextView topBtn(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(def().text);
        UiTheme.styleText(this, t, true, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(6), dp(20), dp(6));
        t.setBackground(UiTheme.slanted(this, false));
        Glass.pressFx(t);
        return t;
    }

    /** Splash khusus buka launcher: badge profil + selamat datang. */
    private void showLauncherSplash() {
        UiTheme.Def d = def();
        FrameLayout splash = new FrameLayout(this);
        splash.setBackground(UiTheme.background(this));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        Bitmap photo = GlobalSettings.photo(this);
        View badge = UiTheme.profileBadge(this, photo, UiTheme.nickname(this), 1.7f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(badge, blp);
        String nick = UiTheme.nickname(this);
        TextView welcome = new TextView(this);
        welcome.setText(nick.isEmpty() ? "Selamat datang" : "Selamat datang, " + nick);
        welcome.setTextColor(d.text);
        UiTheme.styleText(this, welcome, true, false);
        welcome.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        welcome.setGravity(Gravity.CENTER);
        welcome.setPadding(0, dp(16), 0, 0);
        box.addView(welcome);
        TextView sub = new TextView(this);
        sub.setText("RPGM PLAYER");
        sub.setTextColor(d.sub);
        UiTheme.styleText(this, sub, true, true);
        sub.setLetterSpacing(0.3f);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, 0);
        box.addView(sub);
        splash.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        splash.setOnClickListener(v -> root.removeView(splash));
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        UiTheme.enter(this, box, 0);
        ui.postDelayed(() -> {
            if (UiTheme.motion(this)) {
                splash.animate().alpha(0f).setDuration(350)
                        .withEndAction(() -> root.removeView(splash)).start();
            } else {
                root.removeView(splash);
            }
        }, 1500);
    }

    // ---------------------------------------------------------------- daftar game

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

    private void refresh() {
        int sw = root.getWidth(), sh = root.getHeight();
        if (sw <= 0 || sh <= 0) {
            root.post(this::refresh);
            return;
        }
        String keepId = current() != null ? current().id
                : getSharedPreferences("launcher", MODE_PRIVATE).getString("last", null);
        games = GameStore.load(this);
        cards.clear();
        thumbs.clear();
        badges.clear();
        playBtns.clear();
        titleViews.clear();
        missing.clear();
        cur = -1;
        content.removeAllViews();
        topInfo.setText(games.size() + " game");

        if (games.isEmpty()) {
            bgImg.setImageDrawable(null);
            content.addView(emptyPanel(), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            return;
        }
        int mode = UiTheme.listMode(this);
        if (mode == 1) buildList(sw, sh);
        else if (mode == 2) buildGrid(sw, sh);
        else buildSlide(sw, sh, keepId);

        // sampul yang belum ada + deteksi folder hilang
        for (int i = 0; i < games.size(); i++) {
            final GameStore.Game g = games.get(i);
            final int idx = i;
            if (!GameCovers.file(this, g.id).isFile()) {
                io.execute(() -> {
                    try {
                        SafGameSource s = new SafGameSource(this, Uri.parse(g.uri), g.rootDoc);
                        if (GameCovers.ensure(this, g, s)) ui.post(() -> onCoverReady(g.id, idx));
                    } catch (RuntimeException ignored) {
                    }
                });
            }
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

    private View emptyPanel() {
        UiTheme.Def d = def();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(36), dp(26), dp(36), dp(26));
        box.setBackground(UiTheme.slanted(this, false));
        TextView t = new TextView(this);
        t.setText("Belum ada game.\n\nTap \"+ TAMBAH GAME\", lalu pilih folder game\n"
                + "(yang berisi index.html, atau yang punya subfolder www).\n"
                + "Game tidak disalin; dibaca langsung dari folder itu.");
        t.setTextColor(d.text);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        box.addView(t);
        TextView add = playButton("+  TAMBAH GAME");
        add.setOnClickListener(v -> pickFolder());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(16);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        add.setLayoutParams(lp);
        box.addView(add);
        return box;
    }

    private TextView playButton(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(UiTheme.onPrimary(this));
        UiTheme.styleText(this, t, true, true);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(44), dp(13), dp(44), dp(13));
        t.setBackground(UiTheme.slanted(this, true));
        Glass.pressFx(t);
        return t;
    }

    /** Tombol Plugin Manager (BETA kecil di atas tulisan), ikut tema aktif. */
    private LinearLayout pluginButton(GameStore.Game g, float sp) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(5), dp(18), dp(7));
        b.setBackground(UiTheme.slanted(this, false));
        TextView beta = new TextView(this);
        beta.setText("BETA");
        beta.setTextColor(UiTheme.accent(this));
        beta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        beta.setLetterSpacing(0.3f);
        beta.setGravity(Gravity.CENTER);
        UiTheme.styleText(this, beta, true, false);
        b.addView(beta);
        TextView label = new TextView(this);
        label.setText("Plugin Manager");
        label.setTextColor(def().text);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        label.setGravity(Gravity.CENTER);
        UiTheme.styleText(this, label, true, true);
        b.addView(label);
        b.setContentDescription("Plugin Manager beta");
        b.setOnClickListener(v -> openPluginManager(g));
        Glass.pressFx(b);
        return b;
    }

    private void openPluginManager(GameStore.Game g) {
        if (g == null) return;
        if (missing.contains(g.id)) {
            showMissingDialog(g);
            return;
        }
        PluginManagerDialog.show(this,
                new SafGameSource(this, Uri.parse(g.uri), g.rootDoc), g.id);
    }

    private TextView badgeView() {
        TextView badge = new TextView(this);
        badge.setText("FOLDER TIDAK DITEMUKAN");
        badge.setTextColor(Color.WHITE);
        badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(220, 90, 90, 98));
        bg.setCornerRadius(dp(20));
        badge.setBackground(bg);
        badge.setVisibility(View.GONE);
        return badge;
    }

    private ImageView coverView(GameStore.Game g) {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundClip(iv, dp(12));
        Bitmap t = GameCovers.load(this, g.id, 640);
        if (t != null) iv.setImageBitmap(t);
        return iv;
    }

    private TextView titleView(String title, float sp) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(def().text);
        UiTheme.styleText(this, t, true, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private TextView engineView(GameStore.Game g) {
        TextView t = new TextView(this);
        t.setText(g.engine.isEmpty() ? "Game web" : g.engine);
        t.setTextColor(def().sub);
        UiTheme.styleText(this, t, false, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        return t;
    }

    // ---- mode slide (ala Arena)
    private void buildSlide(int sw, int sh, String keepId) {
        int availH = sh - dp(72) - dp(34);
        int cardH = Math.round(availH * 0.92f);
        cardW = Math.min(Math.round(sw * 0.52f), dp(560));
        gap = dp(18);
        slideOffset = UiTheme.plusPos(this) == 0 ? 1 : 0;

        hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        hsv.addView(strip, new FrameLayout.LayoutParams(-2, -1));
        content.addView(hsv, new FrameLayout.LayoutParams(-1, -1));

        int side = (sw - cardW) / 2;
        strip.addView(new View(this), new LinearLayout.LayoutParams(Math.max(0, side - gap), 1));
        if (slideOffset == 1) strip.addView(plusCard(cardH));
        int start = 0;
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).id.equals(keepId)) start = i;
            strip.addView(slideCard(games.get(i), i, cardH));
        }
        strip.addView(new View(this), new LinearLayout.LayoutParams(side, 1));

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
            int slot = slotAt(x);
            if (slideOffset == 1 && slot == 0) setFocusPlus();
            else setFocus(slot - slideOffset);
            ui.removeCallbacks(snap);
            if (!touching) ui.postDelayed(snap, 140);
        });

        for (int i = 0; i < strip.getChildCount(); i++) {
            UiTheme.enter(this, strip.getChildAt(i), i);
        }
        final int st = start;
        hsv.post(() -> {
            hsv.scrollTo((st + slideOffset) * step(), 0);
            setFocus(st);
        });
    }

    private FrameLayout plusCard(int cardH) {
        FrameLayout c = new FrameLayout(this);
        View panel = new View(this);
        panel.setBackground(UiTheme.slanted(this, false));
        int iconSize = Math.min(dp(168), Math.round(cardH * 0.44f));
        int overlap = Math.round(iconSize * 0.34f);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        plp.topMargin = overlap;
        c.addView(panel, plp);
        // ikon + persegi setara ikon cover game, overlap di atas kartu
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(UiTheme.coverFrame(this));
        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(UiTheme.accent(this));
        UiTheme.styleText(this, plus, true, false);
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 52);
        plus.setGravity(Gravity.CENTER);
        iconBox.addView(plus, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(iconSize, iconSize,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        c.addView(iconBox, ilp);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(34), iconSize + dp(10), dp(34), dp(18));
        TextView label = titleView("Tambah game", 20);
        label.setGravity(Gravity.CENTER);
        box.addView(label);
        TextView sub = new TextView(this);
        sub.setText("Pilih folder game");
        sub.setTextColor(def().sub);
        UiTheme.styleText(this, sub, false, false);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(3), 0, dp(12));
        box.addView(sub);
        View spacer = new View(this);
        box.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView add = playButton("Tambah game");
        add.setOnClickListener(v -> pickFolder());
        box.addView(add, new LinearLayout.LayoutParams(-1, -2));
        c.addView(box, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
        lp.rightMargin = gap;
        c.setLayoutParams(lp);
        c.setScaleX(0.94f);
        c.setScaleY(0.94f);
        c.setAlpha(0.96f);
        c.setContentDescription("Tambah game");
        c.setOnClickListener(v -> pickFolder());
        plusSlideCard = c;
        return c;
    }

    private FrameLayout slideCard(GameStore.Game g, int idx, int cardH) {
        FrameLayout c = new FrameLayout(this);
        // panel kartu; ikon cover menonjol keluar di atasnya (overlap ala Arena)
        View panel = new View(this);
        panel.setBackground(UiTheme.slanted(this, false));
        int iconSize = Math.min(dp(168), Math.round(cardH * 0.44f));
        int overlap = Math.round(iconSize * 0.34f);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        plp.topMargin = overlap;
        c.addView(panel, plp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(34), overlap + iconSize - overlap + dp(10), dp(34), dp(18));

        TextView title = titleView(g.title, 20);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView engine = engineView(g);
        engine.setGravity(Gravity.CENTER);
        engine.setPadding(0, dp(3), 0, dp(12));
        box.addView(engine);
        View spacer = new View(this);
        box.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView play = playButton("Mulai game");
        play.setOnClickListener(v -> play(g));
        box.addView(play, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout plugin = pluginButton(g, 14);
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(-1, -2);
        pmlp.topMargin = dp(8);
        box.addView(plugin, pmlp);
        c.addView(box, new FrameLayout.LayoutParams(-1, -1));

        // ikon cover persegi membulat, overlap di atas kartu
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(UiTheme.coverFrame(this));
        iconBox.setPadding(dp(4), dp(4), dp(4), dp(4));
        ImageView iv = coverView(g);
        roundClip(iv, dp(16));
        iconBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = dp(8);
        iconBox.addView(badge, blp);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(iconSize, iconSize,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        c.addView(iconBox, ilp);

        // tombol menu ⋮ panel kecil kanan atas kartu
        TextView menu = new TextView(this);
        menu.setText("\u22ee");
        menu.setTextColor(def().text);
        UiTheme.styleText(this, menu, true, false);
        menu.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        menu.setGravity(Gravity.CENTER);
        menu.setPadding(dp(16), dp(4), dp(16), dp(8));
        menu.setBackground(UiTheme.slanted(this, false));
        menu.setContentDescription("Menu game");
        menu.setOnClickListener(v -> showGameMenu(g));
        Glass.pressFx(menu);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.END);
        mlp.topMargin = overlap + dp(6);
        mlp.rightMargin = dp(6);
        c.addView(menu, mlp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
        lp.rightMargin = gap;
        c.setLayoutParams(lp);
        c.setScaleX(0.94f);
        c.setScaleY(0.94f);
        c.setAlpha(0.96f);
        c.setOnClickListener(v -> {
            if (missing.contains(g.id)) showMissingDialog(g);
            else if (idx == cur) play(g);
            else hsv.smoothScrollTo((idx + slideOffset) * step(), 0);
        });
        c.setOnLongClickListener(v -> {
            showGameMenu(g);
            return true;
        });
        cards.add(c);
        thumbs.add(iv);
        badges.add(badge);
        playBtns.add(play);
        titleViews.add(title);
        return c;
    }

    /** Potong gambar jadi sudut membulat. */
    private static void roundClip(ImageView iv, final int radius) {
        iv.setClipToOutline(true);
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
    }

    private int step() {
        return cardW + gap;
    }

    /** Slot slide terdekat, TERMASUK kartu + di slot 0 bila ada. */
    private int slotAt(int scrollX) {
        int max = games.size() + slideOffset - 1;
        int slot = Math.round(scrollX / (float) step());
        return Math.max(0, Math.min(max, slot));
    }

    private final Runnable snap = new Runnable() {
        @Override
        public void run() {
            if (touching || hsv == null) return;
            // snap ke slot terdekat termasuk kartu +; jangan paksa balik
            // ke game pertama saat user menggeser ke tambah game.
            int target = slotAt(hsv.getScrollX()) * step();
            if (Math.abs(hsv.getScrollX() - target) > 2) {
                if (UiTheme.motion(LauncherActivity.this)) hsv.smoothScrollTo(target, 0);
                else hsv.scrollTo(target, 0);
            }
        }
    };

    private void setFocusPlus() {
        if (cur == -2) return;
        cur = -2;
        topInfo.setText("Tambah game");
        if (plusSlideCard != null) {
            if (UiTheme.motion(this)) {
                plusSlideCard.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160).start();
            } else {
                plusSlideCard.setScaleX(1f);
                plusSlideCard.setScaleY(1f);
                plusSlideCard.setAlpha(1f);
            }
        }
        for (int k = 0; k < cards.size(); k++) {
            boolean miss = missing.contains(games.get(k).id);
            float al = miss ? 0.6f : 0.96f;
            if (UiTheme.motion(this)) {
                cards.get(k).animate().scaleX(0.94f).scaleY(0.94f).alpha(al)
                        .setDuration(160).start();
            } else {
                cards.get(k).setScaleX(0.94f);
                cards.get(k).setScaleY(0.94f);
                cards.get(k).setAlpha(al);
            }
        }
    }

    private void setFocus(int i) {
        if (i < 0 || i >= games.size() || i == cur) return;
        cur = i;
        if (plusSlideCard != null) {
            plusSlideCard.setScaleX(0.94f);
            plusSlideCard.setScaleY(0.94f);
            plusSlideCard.setAlpha(0.96f);
        }
        GameStore.Game g = games.get(i);
        for (int k = 0; k < cards.size(); k++) {
            boolean on = k == i;
            boolean miss = missing.contains(games.get(k).id);
            float sc = on ? 1f : 0.94f;
            float al = miss ? (on ? 0.72f : 0.6f) : (on ? 1f : 0.96f);
            if (UiTheme.motion(this)) {
                cards.get(k).animate().scaleX(sc).scaleY(sc).alpha(al).setDuration(160).start();
            } else {
                cards.get(k).setScaleX(sc);
                cards.get(k).setScaleY(sc);
                cards.get(k).setAlpha(al);
            }
        }
        topInfo.setText(g.engine.isEmpty() ? games.size() + " game" : g.engine);
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putString("last", g.id).apply();
        showBackground(g);
    }

    private void showBackground(GameStore.Game g) {
        final String id = g.id;
        io.execute(() -> {
            Bitmap b = GameCovers.load(this, id, 1280);
            ui.post(() -> {
                if (current() != null && current().id.equals(id)) bgImg.setImageBitmap(b);
            });
        });
    }

    // ---- mode daftar ke bawah
    private void buildList(int sw, int sh) {
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(28), dp(6), dp(28), dp(16));
        sv.addView(list);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        if (UiTheme.plusPos(this) == 0) list.addView(addRow());
        for (int i = 0; i < games.size(); i++) list.addView(listRow(games.get(i), i));
        for (int i = 0; i < list.getChildCount(); i++) UiTheme.enter(this, list.getChildAt(i), i);
        if (!games.isEmpty()) {
            cur = 0;
            showBackground(games.get(0));
        }
    }

    private View addRow() {
        TextView t = new TextView(this);
        t.setText("+   Tambah game");
        t.setTextColor(UiTheme.accent(this));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(16), dp(20), dp(16));
        t.setBackground(UiTheme.slanted(this, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> pickFolder());
        return t;
    }

    private FrameLayout listRow(GameStore.Game g, int idx) {
        FrameLayout c = new FrameLayout(this);
        c.setBackground(UiTheme.slanted(this, false));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(8), dp(20), dp(8));
        FrameLayout coverBox = new FrameLayout(this);
        ImageView iv = coverView(g);
        coverBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        coverBox.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        row.addView(coverBox, new LinearLayout.LayoutParams(dp(120), dp(72)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(16), 0, 0, 0);
        TextView title = titleView(g.title, 17);
        texts.addView(title);
        texts.addView(engineView(g));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView play = playButton("Mulai game");
        play.setOnClickListener(v -> play(g));
        row.addView(play);
        LinearLayout plugin = pluginButton(g, 13);
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(-2, -2);
        pmlp.leftMargin = dp(10);
        row.addView(plugin, pmlp);
        c.addView(row, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        c.setOnClickListener(v -> {
            if (missing.contains(g.id)) showMissingDialog(g);
            else play(g);
        });
        c.setOnLongClickListener(v -> {
            showGameMenu(g);
            return true;
        });
        cards.add(c);
        thumbs.add(iv);
        badges.add(badge);
        playBtns.add(play);
        titleViews.add(title);
        return c;
    }

    // ---- mode tabel/grid ala PPSSPP
    private void buildGrid(int sw, int sh) {
        ScrollView sv = new ScrollView(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(24), dp(6), dp(24), dp(16));
        sv.addView(grid);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        int cols = Math.max(3, sw / dp(170));
        int cellW = (sw - dp(48) - dp(12) * (cols - 1)) / cols;
        int total = games.size() + (UiTheme.plusPos(this) == 0 ? 1 : 0);
        LinearLayout row = null;
        for (int n = 0; n < total; n++) {
            if (n % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                rlp.bottomMargin = dp(12);
                row.setLayoutParams(rlp);
                grid.addView(row);
            }
            View cell;
            if (UiTheme.plusPos(this) == 0 && n == 0) cell = plusCell(cellW);
            else {
                int idx = n - (UiTheme.plusPos(this) == 0 ? 1 : 0);
                cell = gridCell(games.get(idx), idx, cellW);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cellW, -2);
            if (n % cols != cols - 1) lp.rightMargin = dp(12);
            cell.setLayoutParams(lp);
            row.addView(cell);
        }
        if (!games.isEmpty()) {
            cur = 0;
            for (int r = 0; r < grid.getChildCount(); r++) {
            android.view.View rowV = grid.getChildAt(r);
            if (rowV instanceof LinearLayout) {
                LinearLayout rl = (LinearLayout) rowV;
                for (int cc = 0; cc < rl.getChildCount(); cc++) {
                    UiTheme.enter(this, rl.getChildAt(cc), r * 4 + cc);
                }
            }
        }
        showBackground(games.get(0));
        }
    }

    private View plusCell(int cellW) {
        FrameLayout c = new FrameLayout(this);
        c.setBackground(UiTheme.slanted(this, false));
        TextView plus = new TextView(this);
        plus.setText("+\nTambah game");
        plus.setTextColor(UiTheme.accent(this));
        plus.setTypeface(Typeface.DEFAULT_BOLD);
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        plus.setGravity(Gravity.CENTER);
        c.addView(plus, new FrameLayout.LayoutParams(-1, Math.round(cellW * 0.72f)));
        c.setOnClickListener(v -> pickFolder());
        return c;
    }

    private FrameLayout gridCell(GameStore.Game g, int idx, int cellW) {
        FrameLayout c = new FrameLayout(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        FrameLayout coverBox = new FrameLayout(this);
        coverBox.setBackground(UiTheme.panel(this, false));
        ImageView iv = coverView(g);
        coverBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        coverBox.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        box.addView(coverBox, new LinearLayout.LayoutParams(-1, Math.round(cellW * 0.72f)));
        TextView title = titleView(g.title, 13);
        title.setGravity(Gravity.CENTER);
        title.setPadding(dp(4), dp(6), dp(4), 0);
        box.addView(title);
        LinearLayout plugin = pluginButton(g, 11);
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(-1, -2);
        pmlp.topMargin = dp(6);
        box.addView(plugin, pmlp);
        c.addView(box, new FrameLayout.LayoutParams(-1, -2));
        c.setOnClickListener(v -> {
            if (missing.contains(g.id)) showMissingDialog(g);
            else play(g);
        });
        c.setOnLongClickListener(v -> {
            showGameMenu(g);
            return true;
        });
        cards.add(c);
        thumbs.add(iv);
        badges.add(badge);
        playBtns.add(null);
        titleViews.add(title);
        return c;
    }

    // ---------------------------------------------------------------- status game

    private void onCoverReady(String id, int idx) {
        if (idx >= thumbs.size() || idx >= games.size() || !games.get(idx).id.equals(id)) return;
        Bitmap t = GameCovers.load(this, id, 640);
        if (t != null) thumbs.get(idx).setImageBitmap(t);
        if (idx == cur) showBackground(games.get(idx));
    }

    private void markMissing(String id, int idx) {
        if (idx >= games.size() || !games.get(idx).id.equals(id)) return;
        missing.add(id);
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(0f);
        if (idx < thumbs.size()) {
            thumbs.get(idx).setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        }
        if (idx < badges.size()) badges.get(idx).setVisibility(View.VISIBLE);
        if (idx < cards.size()) cards.get(idx).setAlpha(idx == cur ? 0.6f : 0.45f);
        if (idx < titleViews.size() && titleViews.get(idx) != null) {
            titleViews.get(idx).setTextColor(Color.rgb(150, 150, 158));
        }
        if (idx < playBtns.size() && playBtns.get(idx) != null) {
            playBtns.get(idx).setText("Folder hilang");
            playBtns.get(idx).setAlpha(0.45f);
        }
    }

    private void showMissingDialog(GameStore.Game g) {
        UiTheme.showThemed(new AlertDialog.Builder(this, R.style.GlassDialogTheme)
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
                );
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

    private void updateDynamicShortcuts() {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null) return;
            List<ShortcutInfo> l = new ArrayList<>();
            List<GameStore.Game> gl = GameStore.load(this);
            String last = getSharedPreferences("launcher", MODE_PRIVATE).getString("last", null);
            for (GameStore.Game g : gl) if (g.id.equals(last) && l.size() < 4) l.add(shortcutFor(g, 128));
            for (GameStore.Game g : gl) if (!g.id.equals(last) && l.size() < 4) l.add(shortcutFor(g, 128));
            sm.setDynamicShortcuts(l);
        } catch (RuntimeException ignored) {
        }
    }

    private void showGameMenu(GameStore.Game g) {
        if (g == null) return;
        String[] items = {"Pengaturan game", "Plugin Manager (beta)", "Buat pintasan",
                "Hapus data simpanan game...", "Hapus dari daftar"};
        UiTheme.showThemed(new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle(g.title)
                .setItems(items, (d, w) -> {
                    if (w == 0) GameConfigDialog.show(this, g, this::refresh);
                    else if (w == 1) openPluginManager(g);
                    else if (w == 2) pin(g);
                    else if (w == 3) confirmWipe(g);
                    else confirmRemove(g);
                })
                );
    }

    private void confirmWipe(GameStore.Game g) {
        UiTheme.showThemed(new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                .setTitle("Hapus data simpanan?")
                .setMessage("Semua save game dan pengaturan milik \"" + g.title
                        + "\" di aplikasi ini akan dihapus. File game di foldermu tidak disentuh.")
                .setPositiveButton("Hapus", (d, w) -> {
                    wipeData(g);
                    Toast.makeText(this, "Data simpanan dihapus", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Batal", null));
    }

    private void wipeData(GameStore.Game g) {
        deleteRec(new File(new File(getFilesDir(), "nodefs"), g.id));
        deleteRec(PluginManagerDialog.overlayDir(this, g.id));
        getSharedPreferences("pad_" + g.id, MODE_PRIVATE).edit().clear().apply();
        getSharedPreferences("trans_" + g.id, MODE_PRIVATE).edit().clear().apply();
        try {
            WebStorage.getInstance().deleteOrigin("https://" + g.host());
        } catch (RuntimeException ignored) {
        }
    }

    private void confirmRemove(GameStore.Game g) {
        UiTheme.showThemed(new AlertDialog.Builder(this, R.style.GlassDialogTheme)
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
                );
    }

    private static void deleteRec(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRec(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    // ---------------------------------------------------------------- tambah game & foto

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Pemilih folder tidak tersedia di perangkat ini", Toast.LENGTH_LONG).show();
        }
    }

    private void pickPhoto() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PHOTO);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Pemilih foto tidak tersedia di perangkat ini", Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PHOTO) {
            if (res != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData();
            io.execute(() -> {
                boolean ok = savePhoto(uri);
                ui.post(() -> {
                    Toast.makeText(this, ok ? "Foto profil disimpan" : "Gagal membaca foto",
                            Toast.LENGTH_SHORT).show();
                    if (ok) recreate();
                });
            });
            return;
        }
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
                ui.post(() -> UiTheme.showThemed(new AlertDialog.Builder(this, R.style.GlassDialogTheme)
                        .setTitle("Game tidak ditemukan")
                        .setMessage("Folder itu tidak berisi index.html (dan tidak ada subfolder www yang berisi "
                                + "index.html). Pilih folder yang berisi file game RPG Maker.")
                        .setPositiveButton("OK", null)));
                return;
            }
            GameStore.Game old = relinkId != null ? GameStore.find(this, relinkId) : null;
            relinkId = null;
            GameStore.Game g = new GameStore.Game();
            g.uri = tree.toString();
            g.rootDoc = s.rootDocId();
            if (old != null) {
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

    /** Salin foto pilihan ke internal (diperkecil), supaya tetap ada walau file asli dipindah. */
    private boolean savePhoto(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            Bitmap bm = BitmapFactory.decodeStream(in);
            if (bm == null) return false;
            int max = 512;
            if (bm.getWidth() > max || bm.getHeight() > max) {
                float f = max / (float) Math.max(bm.getWidth(), bm.getHeight());
                bm = Bitmap.createScaledBitmap(bm,
                        Math.max(1, Math.round(bm.getWidth() * f)),
                        Math.max(1, Math.round(bm.getHeight() * f)), true);
            }
            try (FileOutputStream out = new FileOutputStream(GlobalSettings.photoFile(this))) {
                return bm.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
        } catch (Exception e) {
            return false;
        }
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
