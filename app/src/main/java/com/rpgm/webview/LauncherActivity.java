package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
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
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebStorage;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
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
    private static final int REQ_BG = 43;
    private static boolean splashShown; // sekali per proses

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);

    private FrameLayout root;
    private ImageView bgImg;
    private FrameLayout content;
    private TextView topInfo;
    private HorizontalScrollView hsv;
    private View plusSlideCard;
    private WebView comicWeb;
    private View chromeTop;
    private View chromeNav;

    private List<GameStore.Game> games = new ArrayList<>();
    private final java.util.Set<String> missing = new java.util.HashSet<>();
    private final List<FrameLayout> cards = new ArrayList<>();
    private final List<ImageView> thumbs = new ArrayList<>();
    private final List<ImageView> arts = new ArrayList<>();
    private final List<TextView> badges = new ArrayList<>();
    private final List<View> playBtns = new ArrayList<>();
    private final List<View> titleViews = new ArrayList<>();
    private String relinkId;
    private int cur = -1;
    private int cardW, gap, slideOffset;
    private boolean touching;
    private int lastOrientation;
    private long lastRecreateAt;
    // Navigasi semua tema: 0 Beranda, 1 Game, 2 Jelajah
    private int navPage = 0;
    private String navQuery = "";
    private final List<TextView> navViews = new ArrayList<>();

    private int dp(float v) {
        return UiTheme.dp(this, v);
    }

    private void ioRun(Runnable r) {
        try {
            io.execute(r);
        } catch (RuntimeException ignored) {
            // executor sudah shutdown saat recreate/destroy
        }
    }

    private UiTheme.Def def() {
        return UiTheme.def(this);
    }

    // ---------------------------------------------------------------- UI dasar

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CrashLog.install(this);
        try {
            applyOrientation();
        } catch (Throwable ignored) {
        }
        lastOrientation = getResources().getConfiguration().orientation;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        try {
            buildUi();
        } catch (Throwable e) {
            // StackOverflowError/Error lain juga tidak boleh mematikan launcher.
            buildFallbackUi(e);
        }
        if (!splashShown) {
            splashShown = true;
            try {
                showLauncherSplash();
            } catch (RuntimeException | OutOfMemoryError ignored) {
            }
        }
        try {
            UpdateChecker.check(this);
        } catch (Throwable ignored) {
        }
        CrashLog.showIfAny(this, () -> {
            getSharedPreferences("ui", MODE_PRIVATE).edit().clear().apply();
            recreate();
        });
    }

    /** UI darurat bila tema/visual gagal dibangun: launcher tetap terbuka. */
    private void buildFallbackUi(Throwable cause) {
        try {
            root = new FrameLayout(this);
            root.setBackgroundColor(Color.rgb(238, 242, 250));
            content = new FrameLayout(this);
            root.addView(content, new FrameLayout.LayoutParams(-1, -1));
            bgImg = new ImageView(this);
            topInfo = new TextView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(dp(28), dp(28), dp(28), dp(28));
            TextView t = new TextView(this);
            t.setText("Tampilan launcher gagal dimuat.\nReset tampilan untuk kembali ke tema awal.");
            t.setTextColor(Color.rgb(20, 24, 40));
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            box.addView(t);
            TextView reset = new TextView(this);
            reset.setText("RESET TAMPILAN");
            reset.setTextColor(Color.WHITE);
            reset.setBackgroundColor(Color.rgb(40, 90, 200));
            reset.setGravity(Gravity.CENTER);
            reset.setPadding(dp(28), dp(14), dp(28), dp(14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = dp(18);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            reset.setLayoutParams(lp);
            reset.setOnClickListener(v -> {
                getSharedPreferences("ui", MODE_PRIVATE).edit().clear().apply();
                recreate();
            });
            box.addView(reset);
            root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            setContentView(root);
        } catch (RuntimeException | OutOfMemoryError ignored) {
        }
    }

    /** Orientasi launcher saja dari setting; game tidak diubah. */
    private void applyOrientation() {
        int o = UiTheme.orientation(this);
        setRequestedOrientation(o == 1 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                : o == 2 ? ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    private boolean portrait() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
    }

    @Override
    public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (cfg.orientation != lastOrientation
                && cfg.orientation != Configuration.ORIENTATION_UNDEFINED) {
            lastOrientation = cfg.orientation;
            long now = System.currentTimeMillis();
            if (now - lastRecreateAt > 1200) {
                lastRecreateAt = now;
                recreate();
            }
        }
    }

    private void buildUi() {
        UiTheme.Def d = def();
        root = new FrameLayout(this);
        root.setBackground(UiTheme.background(this));

        // background: cover game terpilih, transparan 25%
        bgImg = new ImageView(this);
        bgImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgImg.setAlpha(UiTheme.bgIconAlpha(this) / 100f);
        bgImg.setVisibility(UiTheme.bgIconOn(this) ? View.VISIBLE : View.GONE);
        root.addView(bgImg, new FrameLayout.LayoutParams(-1, -1));

        // running teks miring (tema Windows 10/95: view-nya sendiri yang diam)
        root.addView(new UiTheme.RunningText(this, "RPGM PLAYER  ✦  RPG MAKER MV / MZ  ✦  "),
                new FrameLayout.LayoutParams(-1, -1));

        content = new FrameLayout(this);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -1);
        cl.topMargin = dp(anime() || comic() || brutal() ? 76 : portrait() ? 64 : 126);
        cl.bottomMargin = dp(anime() || comic() || brutal() ? 0 : portrait() ? 68 : 34);
        root.addView(content, cl);

        if (anime() || comic() || brutal()) {
            // Bar atas ditulis biasa seperti Anime (nav + profil + gerigi)
            buildAnimeChrome();
            return;
        }
        // ---- bar atas: gerigi + profil | judul tengah | info + (+)
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(portrait() ? 8 : 14), dp(10), dp(portrait() ? 8 : 14), 0);

        TextView gear = topBtn("⚙");
        gear.setContentDescription("Pengaturan");
        gear.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto, this::pickBg, this::applyBgSettings));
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
        View badge = UiTheme.profileBadge(this, photo, UiTheme.nickname(this), portrait() ? 0.72f : 0.92f);
        badge.setContentDescription("Profil player");
        badge.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto, this::pickBg, this::applyBgSettings));
        LinearLayout.LayoutParams prl = new LinearLayout.LayoutParams(-2, -2);
        prl.leftMargin = dp(8);
        badge.setLayoutParams(prl);
        top.addView(badge);

        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        int brandColor = d.text;
        if (UiTheme.theme(this) == UiTheme.WIN95
                || UiTheme.theme(this) == UiTheme.COMIC) {
            int tc = UiTheme.textColorPref(this);
            brandColor = tc != 0 ? UiTheme.readable(tc, Color.rgb(18, 18, 32))
                    : Color.WHITE;
        }
        UiTheme.DisplayText brand = new UiTheme.DisplayText(this, "✕ RPGM PLAYER",
                portrait() ? 14 : 17, brandColor, true, true);
        brand.setPadding(dp(portrait() ? 16 : 38), dp(11), dp(portrait() ? 16 : 38), dp(12));
        brand.setBackground(UiTheme.brand(this));
        top.addView(brand);

        View spacer2 = new View(this);
        top.addView(spacer2, new LinearLayout.LayoutParams(0, 1, 1f));

        topInfo = new TextView(this);
        topInfo.setTextColor(d.text);
        topInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        topInfo.setGravity(Gravity.CENTER);
        topInfo.setPadding(dp(26), dp(9), dp(26), dp(9));
        topInfo.setBackground(UiTheme.slanted(this, false));
        if (portrait()) topInfo.setVisibility(View.GONE);
        top.addView(topInfo);

        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        UiTheme.enter(this, top, 0);

        // ---- navigasi Beranda/Game/Jelajah (semua tema, gaya ikut tema)
        if (!portrait()) {
            LinearLayout nav = new LinearLayout(this);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.setGravity(Gravity.CENTER);
            String[] menus = {"Beranda", "Game", "Jelajah"};
            for (int i = 0; i < menus.length; i++) {
                TextView m = navLabel(menus[i], i);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
                if (i > 0) nlp.leftMargin = dp(12);
                nav.addView(m, nlp);
            }
            FrameLayout.LayoutParams nflp = new FrameLayout.LayoutParams(-2, -2,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            nflp.topMargin = dp(74);
            root.addView(nav, nflp);
            UiTheme.enter(this, nav, 1);
            updateNav();
        } else {
            LinearLayout nav = new LinearLayout(this);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.setGravity(Gravity.CENTER);
            nav.setPadding(dp(10), dp(6), dp(10), dp(10));
            if (brutal()) nav.setBackgroundColor(Color.rgb(255, 230, 0));
            else nav.setBackground(UiTheme.panel(this, false));
            String[] menus = {"Beranda", "Game", "Jelajah"};
            for (int i = 0; i < menus.length; i++) {
                nav.addView(navLabel(menus[i], i),
                        new LinearLayout.LayoutParams(0, -2, 1f));
            }
            root.addView(nav, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            UiTheme.enter(this, nav, 1);
            updateNav();
        }

        // ---- strip footer bawah (landscape saja; portrait diganti nav)
        TextView footer = new TextView(this);
        String nick = UiTheme.nickname(this);
        footer.setText("✦  RPGM Player" + (nick.isEmpty() ? "" : "  ·  " + nick));
        footer.setTextColor(d.text);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(6), 0, dp(6));
        footer.setBackground(UiTheme.footer(this));
        UiTheme.styleText(this, footer, false, false);
        if (!portrait()) {
            root.addView(footer, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            UiTheme.enter(this, footer, 1);
        }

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
        UiTheme.DisplayText welcome = new UiTheme.DisplayText(this,
                nick.isEmpty() ? "Selamat datang" : "Selamat datang, " + nick,
                24, d.text, true, false);
        welcome.setOrnament(anime());
        welcome.setPadding(dp(20), dp(16), dp(20), 0);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-2, -2);
        wlp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(welcome, wlp);
        UiTheme.DisplayText sub = new UiTheme.DisplayText(this, "RPGM PLAYER",
                13, d.sub, true, true);
        sub.setPadding(dp(16), dp(6), dp(16), 0);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(sub, slp);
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
        if (comicWeb != null) { comicWeb.destroy(); comicWeb = null; }
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
        super.onDestroy();
    }

    private GameStore.Game current() {
        return (cur >= 0 && cur < games.size()) ? games.get(cur) : null;
    }

    private void refresh() {
        if (root == null || content == null || topInfo == null || bgImg == null) return;
        int sw = root.getWidth(), sh = root.getHeight();
        if (sw <= 0 || sh <= 0) {
            root.post(this::refresh);
            return;
        }
        String keepId = current() != null ? current().id
                : Prefs.str(getSharedPreferences("launcher", MODE_PRIVATE), "last", null);
        games = GameStore.load(this);
        cards.clear();
        thumbs.clear();
        arts.clear();
        badges.clear();
        playBtns.clear();
        titleViews.clear();
        missing.clear();
        cur = -1;
        if (comicWeb != null) { comicWeb.destroy(); comicWeb = null; }
        content.removeAllViews();
        updateComicChrome();
        try {
            topInfo.setText(games.size() + " game");
        } catch (RuntimeException ignored) {
        }

        if (games.isEmpty()) {
            bgImg.setImageDrawable(null);
            content.addView(emptyPanel(), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            return;
        }
        int mode = UiTheme.listMode(this);
        if (navPage == 0) buildHome(sw, sh, keepId);
        else if (navPage == 2) buildSearch(sw, sh, keepId);
        else if (comic()) buildComic(sw, sh, keepId);
        else if (brutal()) buildBrutal(sw, sh, keepId);
        else if (anime() && mode == 0) buildAnime(sw, sh, keepId);
        else if (mode == 1) buildList(sw, sh);
        else if (mode == 2) buildGrid(sw, sh);
        else buildSlide(sw, sh, keepId);

        // sampul yang belum ada + deteksi folder hilang
        for (int i = 0; i < games.size(); i++) {
            final GameStore.Game g = games.get(i);
            final int idx = i;
            if (!GameCovers.file(this, g.id).isFile() || GameCovers.needsTitle(this, g.id)
                    || GameCovers.needsIcon(this, g.id)) {
                ioRun(() -> {
                    try {
                        SafGameSource s = new SafGameSource(this, Uri.parse(g.uri), g.rootDoc);
                        if (GameCovers.ensure(this, g, s)) ui.post(() -> onCoverReady(g.id, idx));
                    } catch (RuntimeException ignored) {
                    }
                });
            }
            ioRun(() -> {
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
        ioRun(this::updateDynamicShortcuts);
    }

    private View emptyPanel() {
        UiTheme.Def d = def();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(portrait() ? 20 : 36), dp(26), dp(portrait() ? 20 : 36), dp(26));
        box.setBackground(UiTheme.slanted(this, false));
        TextView t = new TextView(this);
        t.setText("Belum ada game.\n\nTap \"+ TAMBAH GAME\", lalu pilih folder game\n"
                + "(yang berisi index.html, atau yang punya subfolder www).\n"
                + "Game tidak disalin; dibaca langsung dari folder itu.");
        t.setTextColor(d.text);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        box.addView(t);
        View add = playButton("+  TAMBAH GAME");
        add.setOnClickListener(v -> pickFolder());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(16);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        add.setLayoutParams(lp);
        box.addView(add);
        return box;
    }

    private UiTheme.DisplayText playButton(String text) {
        UiTheme.DisplayText t = new UiTheme.DisplayText(this, text, 16,
                UiTheme.onPrimary(this), true, true);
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
        return coverView(g, dp(200));
    }

    /** Cover di-decode seukuran tampilan (maxW px), bukan selalu 640. */
    private ImageView coverView(GameStore.Game g, int maxW) {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // siku 0 radius
        Bitmap t = GameCovers.load(this, g.id, Math.max(dp(96), maxW));
        if (t != null) iv.setImageBitmap(t);
        return iv;
    }

    private UiTheme.DisplayText titleView(String title, float sp) {
        UiTheme.DisplayText t = new UiTheme.DisplayText(this, title, sp,
                def().text, true, false);
        t.setMaxLines(2);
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

    private boolean anime() {
        return UiTheme.theme(this) == UiTheme.MANGA;
    }

    private boolean comic() {
        return UiTheme.theme(this) == UiTheme.COMIC;
    }

    private boolean brutal() {
        return UiTheme.theme(this) == UiTheme.BRUTAL;
    }

    /** Bar atas tema Anime ala UI Genshin: + biru | menu teks | profil + Menu. */
    private void buildAnimeChrome() {
        content.setPadding(0, 0, 0, 0);
        LinearLayout top = new LinearLayout(this);
        if (brutal()) top.setBackgroundColor(Color.rgb(255, 230, 0));
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(comic() && !portrait() ? 24 : 16),
                dp(comic() && !portrait() ? 18 : 12),
                dp(comic() && !portrait() ? 24 : 16),
                dp(comic() && !portrait() ? 10 : 4));

        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(brutal() || comic() ? Color.rgb(17, 17, 17)
                : UiTheme.onPrimary(this));
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, comic() ? 22 : 26);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(comic() ? comicHard(999, Color.WHITE,
                Color.rgb(17, 17, 17), 3f, 3.5f)
                : UiTheme.panel(this, !brutal()));
        plus.setContentDescription("Tambah game");
        plus.setOnClickListener(v -> pickFolder());
        Glass.pressFx(plus);
        top.addView(plus, new LinearLayout.LayoutParams(dp(comic() ? 42 : 48), dp(comic() ? 42 : 48)));

        TextView gear = new TextView(this);
        gear.setText("⚙");
        gear.setTextColor(def().text);
        gear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(comic() ? comicHard(999, Color.WHITE,
                Color.rgb(17, 17, 17), 3f, 3.5f)
                : UiTheme.panel(this, false));
        gear.setContentDescription("Pengaturan");
        gear.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto, this::pickBg, this::applyBgSettings));
        Glass.pressFx(gear);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(comic() ? 42 : 48), dp(comic() ? 42 : 48));
        glp.leftMargin = dp(comic() ? 12 : 10);
        top.addView(gear, glp);

        View spacer = new View(this);
        top.addView(spacer, comic()
                ? new LinearLayout.LayoutParams(dp(16), 1)
                : new LinearLayout.LayoutParams(0, 1, 1f));
        if (!portrait()) {
            String[] menus = {"Beranda", "Game", "Jelajah"};
            for (int i = 0; i < menus.length; i++) {
                final int page = i;
                TextView m = new TextView(this);
                m.setText(menus[i]);
                m.setTextSize(TypedValue.COMPLEX_UNIT_SP, comic() ? 18 : 16);
                if (comic()) m.setTypeface(Typeface.create(
                        "sans-serif-black", Typeface.NORMAL));
                m.setPadding(dp(comic() ? 14 : 22), dp(comic() ? 4 : 10),
                        dp(comic() ? 14 : 22), dp(comic() ? 6 : 10));
                m.setContentDescription(menus[i]);
                m.setOnClickListener(v -> goPage(page));
                Glass.pressFx(m);
                navViews.add(m);
                top.addView(m);
            }
            updateNav();
        }
        View spacer2 = new View(this);
        top.addView(spacer2, new LinearLayout.LayoutParams(0, 1, 1f));

        View badge = UiTheme.profileBadge(this, GlobalSettings.photo(this),
                UiTheme.nickname(this), portrait() ? 0.72f : 0.88f);
        badge.setContentDescription("Profil player");
        badge.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto, this::pickBg, this::applyBgSettings));
        top.addView(badge);

        TextView menu = new TextView(this);
        menu.setText(comic() ? "Menu" : "☰ Menu");
        menu.setTextColor(brutal() || comic() ? Color.rgb(17, 17, 17)
                : UiTheme.onPrimary(this));
        UiTheme.styleText(this, menu, true, brutal());
        menu.setTextSize(TypedValue.COMPLEX_UNIT_SP, comic() ? 16 : 15);
        menu.setGravity(Gravity.CENTER);
        menu.setPadding(dp(comic() ? 20 : 22), dp(comic() ? 8 : 12),
                dp(comic() ? 20 : 22), dp(comic() ? 8 : 12));
        menu.setBackground(comic() ? comicHard(999, Color.WHITE,
                Color.rgb(17, 17, 17), 3.5f, 4f)
                : UiTheme.panel(this, !brutal()));
        menu.setContentDescription("Pengaturan");
        menu.setOnClickListener(v -> GlobalSettings.show(this, this::recreate, this::pickPhoto, this::pickBg, this::applyBgSettings));
        Glass.pressFx(menu);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
        mlp.leftMargin = dp(comic() ? 12 : 10);
        top.addView(menu, mlp);

        topInfo = new TextView(this);
        topInfo.setVisibility(View.GONE);
        if (brutal() && UiTheme.runningOn(this)) {
            // Header kuning + bar running text hitam teks kuning
            // monospace uppercase bergerak kanan-ke-kiri, persis situs.
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.VERTICAL);
            head.addView(top, new LinearLayout.LayoutParams(-1, -2));
            head.addView(new BrutalMarquee(),
                    new LinearLayout.LayoutParams(-1, dp(30)));
            chromeTop = head;
            root.addView(head, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
            FrameLayout.LayoutParams clb =
                    (FrameLayout.LayoutParams) content.getLayoutParams();
            clb.topMargin = dp(96);
            content.setLayoutParams(clb);
            UiTheme.enter(this, head, 0);
        } else {
            chromeTop = top;
            root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
            UiTheme.enter(this, top, 0);
        }
        if (portrait()) {
            // Nav bawah portrait: Beranda / Game / Jelajah tetap terjangkau
            LinearLayout nav = new LinearLayout(this);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.setGravity(Gravity.CENTER);
            nav.setPadding(dp(10), dp(6), dp(10), dp(10));
            if (comic()) nav.setBackgroundColor(Color.WHITE);
            else nav.setBackground(UiTheme.panel(this, false));
            String[] menus = {"Beranda", "Game", "Jelajah"};
            for (int i = 0; i < menus.length; i++) {
                final int page = i;
                TextView m = new TextView(this);
                m.setText(menus[i]);
                m.setGravity(Gravity.CENTER);
                m.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                m.setPadding(dp(8), dp(10), dp(8), dp(10));
                m.setContentDescription(menus[i]);
                m.setOnClickListener(v -> goPage(page));
                Glass.pressFx(m);
                navViews.add(m);
                nav.addView(m, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            updateNav();
            chromeNav = nav;
            root.addView(nav, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            // konten tidak tertutup nav bawah
            FrameLayout.LayoutParams cl2 = (FrameLayout.LayoutParams) content.getLayoutParams();
            cl2.bottomMargin = dp(64);
            content.setLayoutParams(cl2);
        }
        setContentView(root);
    }

    /** Label navigasi Beranda/Game/Jelajah bergaya tema aktif. */
    private TextView navLabel(String text, int page) {
        TextView m = new TextView(this);
        m.setText(text);
        m.setGravity(Gravity.CENTER);
        m.setTextSize(TypedValue.COMPLEX_UNIT_SP, portrait() ? 15 : 16);
        m.setPadding(dp(26), dp(9), dp(26), dp(9));
        m.setContentDescription(text);
        m.setOnClickListener(v -> goPage(page));
        Glass.pressFx(m);
        navViews.add(m);
        return m;
    }

    /**
     * Halaman Game tema Comic = HTML contoh Mas full-screen di WebView
     * (header/nav-nya sudah ada di HTML itu), chrome native disembunyikan.
     * Beranda/Jelajah tetap halaman aplikasi dengan chrome native.
     */
    /**
     * Halaman Game Comic digambar sampai ke tepi layar (area poni kamera
     * ikut terisi desk gelap contoh), halaman lain tetap mode biasa.
     * Mengembalikan true bila mode berubah; ukuran root baru berlaku
     * sesudah layout berikutnya, jadi refresh diulang sekali.
     */
    private boolean comicCutout(boolean on) {
        if (Build.VERSION.SDK_INT < 28 || root == null) return false;
        android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
        int want = on ? 1 : 0; // SHORT_EDGES : DEFAULT
        if (lp.layoutInDisplayCutoutMode == want) return false;
        lp.layoutInDisplayCutoutMode = want;
        getWindow().setAttributes(lp);
        final int w0 = root.getWidth(), h0 = root.getHeight();
        final android.view.ViewTreeObserver vto = root.getViewTreeObserver();
        final android.view.ViewTreeObserver.OnGlobalLayoutListener[] l =
                new android.view.ViewTreeObserver.OnGlobalLayoutListener[1];
        l[0] = () -> {
            if (root.getWidth() != w0 || root.getHeight() != h0) {
                if (root.getViewTreeObserver().isAlive()) {
                    root.getViewTreeObserver().removeOnGlobalLayoutListener(l[0]);
                }
                ui.post(this::refresh);
            }
        };
        vto.addOnGlobalLayoutListener(l[0]);
        ui.postDelayed(() -> {
            if (root.getViewTreeObserver().isAlive()) {
                root.getViewTreeObserver().removeOnGlobalLayoutListener(l[0]);
            }
        }, 800);
        return true;
    }

    private void updateComicChrome() {
        boolean web = comic() && navPage == 1 && !games.isEmpty();
        comicCutout(web);
        if (chromeTop != null) chromeTop.setVisibility(web ? View.GONE : View.VISIBLE);
        if (chromeNav != null) chromeNav.setVisibility(web ? View.GONE : View.VISIBLE);
        if (bgImg != null) {
            bgImg.setVisibility(!web && UiTheme.bgIconOn(this)
                    ? View.VISIBLE : View.GONE);
        }
        FrameLayout.LayoutParams cl =
                (FrameLayout.LayoutParams) content.getLayoutParams();
        if (web) {
            cl.topMargin = 0;
            cl.bottomMargin = 0;
        } else {
            cl.topMargin = dp(anime() || comic() || brutal() ? 76
                    : portrait() ? 64 : 126);
            cl.bottomMargin = dp(portrait() && (anime() || comic() || brutal())
                    ? 64 : anime() || comic() || brutal() ? 0
                    : portrait() ? 68 : 34);
        }
        content.setLayoutParams(cl);
    }

    private void goPage(int page) {
        if (navPage == page) return;
        navPage = page;
        updateNav();
        refresh();
    }

    private void updateNav() {
        for (int i = 0; i < navViews.size(); i++) {
            TextView m = navViews.get(i);
            boolean sel = i == navPage;
            if (brutal()) {
                // Tab situs: non-aktif putih shadow 5, aktif oranye
                // teks putih shadow 2, monospace uppercase, siku.
                m.setBackground(sel ? UiTheme.activePanel(this)
                        : UiTheme.panel(this, false));
                m.setTextColor(sel ? Color.WHITE : Color.rgb(17, 17, 17));
                UiTheme.styleText(this, m, true, true);
                m.setPaintFlags(m.getPaintFlags()
                        & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            } else if (anime() || comic()) {
                m.setTextColor(comic() ? Color.rgb(17, 17, 17)
                        : sel ? UiTheme.readable(UiTheme.accent(this),
                        Color.rgb(244, 246, 250)) : def().text);
                UiTheme.styleText(this, m, sel, false);
                m.setPaintFlags(sel
                        ? m.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG
                        : m.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            } else {
                // label panel miring ikut tema; Comic jadi label pop miring
                m.setBackground(UiTheme.slanted(this, sel));
                m.setTextColor(sel ? UiTheme.onPrimary(this) : def().text);
                UiTheme.styleText(this, m, true, true);
                if (UiTheme.theme(this) == UiTheme.COMIC) {
                    m.setRotation(sel ? -4f : -2f);
                    m.setScaleX(sel ? 1.08f : 1f);
                    m.setScaleY(sel ? 1.08f : 1f);
                }
            }
        }
    }

    /** Pilih game: cur diganti DULU agar refresh tidak kembali ke game lama. */
    private void selectGame(int idx, boolean toGamePage) {
        if (idx < 0 || idx >= games.size()) return;
        GameStore.Game g = games.get(idx);
        if (missing.contains(g.id)) {
            showMissingDialog(g);
            return;
        }
        cur = idx;
        getSharedPreferences("launcher", MODE_PRIVATE).edit()
                .putString("last", g.id).apply();
        if (toGamePage) {
            navPage = 1;
            updateNav();
        }
        refresh();
    }

    private TextView pillButton(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(primary ? UiTheme.onPrimary(this) : def().text);
        UiTheme.styleText(this, t, true, brutal());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(13), dp(20), dp(13));
        t.setBackground(UiTheme.panel(this, primary));
        Glass.pressFx(t);
        return t;
    }

    private View infoCard(String title, String body) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(14), dp(18), dp(14));
        c.setBackground(UiTheme.panel(this, false));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(def().text);
        UiTheme.styleText(this, t, true, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        c.addView(t);
        TextView b = new TextView(this);
        b.setText(body);
        b.setTextColor(def().sub);
        UiTheme.styleText(this, b, false, false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setPadding(0, dp(4), 0, 0);
        c.addView(b);
        return c;
    }


    private int selIndex(String keepId) {
        int sel = 0;
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).id.equals(keepId)) sel = i;
        }
        cur = sel;
        return sel;
    }

    private void padGameLists() {
        while (cards.size() < games.size()) {
            cards.add(null); thumbs.add(null); arts.add(null);
            badges.add(null); playBtns.add(null); titleViews.add(null);
        }
    }

    /** Kartu pilihan game (Beranda/Jelajah): ketuk pilih + masuk halaman Game. */
    private View gameCard(int idx, int coverH) {
        GameStore.Game g = games.get(idx);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(10), dp(10), dp(10), dp(12));
        c.setBackground(brutal() && idx == cur ? UiTheme.activePanel(this)
                : UiTheme.panel(this, false));
        if (UiTheme.theme(this) == UiTheme.COMIC) {
            // kartu miring bergantian ala kartu READY referensi pop
            c.setRotation(idx % 2 == 0 ? -1.6f : 1.6f);
        }
        FrameLayout fw = new FrameLayout(this);
        ImageView iv = coverView(g, dp(360));
        if (!brutal()) roundClip(iv, dp(14));
        fw.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        fw.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        if (idx == cur) {
            View ring = new View(this);
            GradientDrawable rg = new GradientDrawable();
            rg.setColor(Color.TRANSPARENT);
            rg.setCornerRadius(brutal() ? 0 : dp(14));
            rg.setStroke(dp(3), brutal() ? Color.rgb(17, 17, 17)
                    : UiTheme.readable(UiTheme.accent(this),
                    Color.rgb(244, 246, 250)));
            ring.setBackground(rg);
            fw.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        }
        c.addView(fw, new LinearLayout.LayoutParams(-1, coverH));
        UiTheme.DisplayText t = titleView(g.title, 15);
        t.setCenter(false);
        t.setPadding(dp(4), dp(8), dp(4), 0);
        c.addView(t);
        TextView e = engineView(g);
        e.setPadding(dp(4), dp(2), dp(4), 0);
        c.addView(e);
        if (brutal() && idx == cur) {
            TextView lab = brutalChip("TERPILIH");
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
            llp.topMargin = dp(8);
            llp.leftMargin = dp(4);
            c.addView(lab, llp);
        }
        c.setContentDescription(g.title);
        c.setOnClickListener(v -> selectGame(idx, true));
        c.setOnLongClickListener(v -> {
            showGameMenu(g);
            return true;
        });
        Glass.pressFx(c);
        padGameLists();
        cards.set(idx, fw);
        thumbs.set(idx, iv);
        badges.set(idx, badge);
        titleViews.set(idx, t);
        return c;
    }

    /** Beranda: home pilihan semua game (semua tema). */
    private void buildHome(int sw, int sh, String keepId) {
        int sel = selIndex(keepId);
        boolean port = portrait();
        ScrollView sv = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(port ? 14 : 28), dp(4), dp(port ? 14 : 28), dp(18));
        sv.addView(page);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(22), dp(12), dp(22), dp(12));
        head.setBackground(UiTheme.slanted(this, false));
        if (UiTheme.theme(this) == UiTheme.COMIC) head.setRotation(-1f);
        UiTheme.DisplayText h = new UiTheme.DisplayText(this, "Beranda",
                24, def().text, true, false);
        h.setCenter(false);
        h.setOrnament(anime());
        head.addView(h);
        TextView sub = new TextView(this);
        sub.setText(games.size() + " game terdaftar · ketuk game untuk membuka halamannya");
        sub.setTextColor(def().sub);
        UiTheme.styleText(this, sub, false, false);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setPadding(0, dp(4), 0, 0);
        head.addView(sub);
        page.addView(head, new LinearLayout.LayoutParams(
                port ? -1 : Math.round(sw * 0.55f), -2));
        View headGap = new View(this);
        page.addView(headGap, new LinearLayout.LayoutParams(-1, dp(16)));
        int colsN = port ? 2 : 3;
        int coverH = port ? dp(150) : dp(170);
        for (int r = 0; r < games.size(); r += colsN) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < colsN; k++) {
                int idx = r + k;
                if (idx < games.size()) {
                    View card = gameCard(idx, coverH);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    if (k > 0) lp.leftMargin = dp(14);
                    row.addView(card, lp);
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rlp.topMargin = dp(14);
            page.addView(row, rlp);
        }
        TextView add = pillButton("+  Tambah game", true);
        add.setOnClickListener(v -> pickFolder());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
        alp.topMargin = dp(16);
        page.addView(add, alp);
        UiTheme.enter(this, page, 0);
        showBackground(games.get(sel));
    }

    /** Jelajah: cari game terdaftar berdasarkan judul/engine (semua tema). */
    private void buildSearch(int sw, int sh, String keepId) {
        int sel = selIndex(keepId);
        boolean port = portrait();
        ScrollView sv = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(port ? 14 : 28), dp(4), dp(port ? 14 : 28), dp(18));
        sv.addView(page);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(22), dp(12), dp(22), dp(12));
        head.setBackground(UiTheme.slanted(this, false));
        if (UiTheme.theme(this) == UiTheme.COMIC) head.setRotation(-1f);
        UiTheme.DisplayText h = new UiTheme.DisplayText(this, "Jelajah",
                24, def().text, true, false);
        h.setCenter(false);
        h.setOrnament(anime());
        head.addView(h);
        page.addView(head, new LinearLayout.LayoutParams(
                port ? -1 : Math.round(sw * 0.55f), -2));
        EditText q = new EditText(this);
        q.setHint("Cari judul atau engine game…");
        q.setSingleLine(true);
        q.setText(navQuery);
        q.setSelection(q.getText().length());
        q.setTextColor(def().text);
        q.setHintTextColor(def().sub);
        UiTheme.styleText(this, q, false, false);
        q.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        q.setPadding(dp(20), dp(14), dp(20), dp(14));
        q.setBackground(UiTheme.panel(this, false));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
        qlp.topMargin = dp(12);
        page.addView(q, qlp);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = dp(14);
        page.addView(results, rlp);
        Runnable fill = () -> {
            results.removeAllViews();
            String needle = navQuery.trim().toLowerCase(java.util.Locale.ROOT);
            int found = 0;
            for (int i = 0; i < games.size(); i++) {
                GameStore.Game g = games.get(i);
                if (!needle.isEmpty()
                        && !g.title.toLowerCase(java.util.Locale.ROOT).contains(needle)
                        && !g.engine.toLowerCase(java.util.Locale.ROOT).contains(needle)) {
                    continue;
                }
                found++;
                View card = gameCard(i, port ? dp(120) : dp(140));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        port ? -1 : Math.round(sw * 0.55f), -2);
                if (found > 1) lp.topMargin = dp(12);
                results.addView(card, lp);
            }
            if (found == 0) {
                TextView empty = new TextView(this);
                empty.setText("Tidak ada game yang cocok dengan \"" + navQuery.trim()
                        + "\". Coba kata lain, atau tambah game baru dari Beranda.");
                empty.setTextColor(def().sub);
                UiTheme.styleText(this, empty, false, false);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                empty.setPadding(dp(18), dp(14), dp(18), dp(14));
                empty.setBackground(UiTheme.panel(this, false));
                results.addView(empty);
            }
        };
        fill.run();
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s2, int a, int b, int c) { }
            public void onTextChanged(CharSequence s2, int a, int b, int c) {
                navQuery = s2.toString();
                fill.run();
            }
            public void afterTextChanged(android.text.Editable e) { }
        });
        UiTheme.enter(this, page, 0);
        showBackground(games.get(sel));
    }

    /** Tema Anime ala UI Genshin: hero banner + artwork + pill menu + info. */
    private void buildAnime(int sw, int sh, String keepId) {
        int sel = 0;
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).id.equals(keepId)) sel = i;
        }
        cur = sel;
        GameStore.Game g = games.get(sel);
        boolean port = portrait();

        ScrollView sv = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(port ? 14 : 28), dp(2), dp(port ? 14 : 28), dp(18));
        sv.addView(page);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        // ---- hero banner: gradasi SVG + cover kanan + judul kiri
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(UiTheme.hero(this, port));
        int heroH = port ? dp(300) : Math.max(dp(230), Math.round(sh * 0.40f));
        int heroW = sw - dp(port ? 28 : 56);
        int artW = Math.round(heroW * (port ? 0.50f : 0.42f));
        ImageView art = coverView(g, Math.max(artW, heroH));
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundClip(art, dp(18));
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(
                artW, heroH - dp(36), Gravity.END | Gravity.CENTER_VERTICAL);
        alp.rightMargin = dp(18);
        hero.addView(art, alp);
        LinearLayout htext = new LinearLayout(this);
        htext.setOrientation(LinearLayout.VERTICAL);
        htext.setGravity(Gravity.CENTER_VERTICAL);
        htext.setPadding(dp(30), dp(20), dp(10), dp(20));
        UiTheme.DisplayText brand = new UiTheme.DisplayText(this, "RPGM PLAYER",
                13, Color.argb(235, 255, 240, 205), true, true);
        brand.setCenter(false);
        brand.setOrnament(true);
        htext.addView(brand);
        UiTheme.DisplayText htitle = new UiTheme.DisplayText(this, g.title,
                port ? 24 : 32, Color.WHITE, true, false);
        htitle.setCenter(false);
        htitle.setMaxLines(3);
        htitle.setPadding(0, dp(8), 0, 0);
        htext.addView(htitle);
        TextView hengine = new TextView(this);
        hengine.setText(g.engine.isEmpty() ? "Game web" : g.engine);
        hengine.setTextColor(Color.argb(230, 220, 240, 255));
        UiTheme.styleText(this, hengine, false, false);
        hengine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hengine.setPadding(0, dp(6), 0, 0);
        htext.addView(hengine);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                Math.max(dp(120), heroW - artW - dp(18)), -1);
        hero.addView(htext, hlp);
        hero.setOnClickListener(v -> play(g));
        hero.setOnLongClickListener(v -> {
            showGameMenu(g);
            return true;
        });
        page.addView(hero, new LinearLayout.LayoutParams(-1, heroH));
        UiTheme.enter(this, hero, 0);

        // ---- kolom bawah
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(port ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = dp(18);
        page.addView(cols, clp);

        // kiri: artwork vertikal game lain (slide pilih game)
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        UiTheme.DisplayText leftTitle = new UiTheme.DisplayText(this, "Artworks  >",
                17, def().text, true, false);
        leftTitle.setCenter(false);
        left.addView(leftTitle);
        HorizontalScrollView hsv2 = new HorizontalScrollView(this);
        hsv2.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(0, dp(10), 0, dp(6));
        hsv2.addView(strip);
        left.addView(hsv2);
        for (int i = 0; i < games.size(); i++) {
            final int idx = i;
            GameStore.Game gg = games.get(i);
            FrameLayout card = new FrameLayout(this);
            ImageView iv = coverView(gg, dp(220));
            roundClip(iv, dp(16));
            card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            TextView badge = badgeView();
            card.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            if (i == sel) {
                View ring = new View(this);
                GradientDrawable rg = new GradientDrawable();
                rg.setColor(Color.TRANSPARENT);
                rg.setCornerRadius(dp(16));
                rg.setStroke(dp(3), UiTheme.accent(this));
                ring.setBackground(rg);
                card.addView(ring, new FrameLayout.LayoutParams(-1, -1));
            }
            int aw = port ? dp(104) : dp(128);
            LinearLayout.LayoutParams alp2 = new LinearLayout.LayoutParams(aw, Math.round(aw * 1.38f));
            alp2.rightMargin = dp(12);
            card.setLayoutParams(alp2);
            card.setContentDescription(gg.title);
            card.setOnClickListener(v -> {
                if (idx == cur && !missing.contains(gg.id)) play(gg);
                else selectGame(idx, true);
            });
            card.setOnLongClickListener(v -> {
                showGameMenu(gg);
                return true;
            });
            strip.addView(card);
            cards.add(card);
            thumbs.add(iv);
            arts.add(null);
            badges.add(badge);
            playBtns.add(null);
            TextView tv = new TextView(this);
            tv.setText(gg.title);
            titleViews.add(tv);
        }
        cols.addView(left, new LinearLayout.LayoutParams(
                port ? -1 : 0, -2, port ? 0 : 1.25f));

        // tengah: pill menu bertumpuk
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        UiTheme.DisplayText midTitle = new UiTheme.DisplayText(this, "Menu Game",
                17, def().text, true, false);
        midTitle.setCenter(false);
        mid.addView(midTitle);
        TextView play = pillButton("▶  Mulai game", true);
        play.setOnClickListener(v -> play(g));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = dp(10);
        mid.addView(play, plp);
        playBtns.set(sel, play);
        LinearLayout plugin = pluginButton(g, 14);
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(-1, -2);
        pmlp.topMargin = dp(10);
        mid.addView(plugin, pmlp);
        TextView cfg = pillButton("Pengaturan per game", false);
        cfg.setOnClickListener(v -> showGameMenu(g));
        LinearLayout.LayoutParams cglp = new LinearLayout.LayoutParams(-1, -2);
        cglp.topMargin = dp(10);
        mid.addView(cfg, cglp);
        TextView add = pillButton("+  Tambah game", false);
        add.setOnClickListener(v -> pickFolder());
        LinearLayout.LayoutParams adlp = new LinearLayout.LayoutParams(-1, -2);
        adlp.topMargin = dp(10);
        mid.addView(add, adlp);
        LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                port ? -1 : 0, -2, port ? 0 : 1f);
        if (port) mlp2.topMargin = dp(18);
        else {
            mlp2.leftMargin = dp(22);
            mlp2.rightMargin = dp(22);
        }
        cols.addView(mid, mlp2);

        // kanan: kartu info putih
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        View info1 = infoCard(g.engine.isEmpty() ? "Game web" : g.engine,
                "Engine game terpilih. Ketuk hero untuk langsung main, "
                        + "tahan untuk menu per game.");
        right.addView(info1, new LinearLayout.LayoutParams(-1, -2));
        View info2 = infoCard(games.size() + " game terdaftar",
                "Pilih artwork di kiri untuk ganti game. Folder hilang "
                        + "ditandai abu-abu, ketuk untuk cari folder lagi.");
        LinearLayout.LayoutParams i2lp = new LinearLayout.LayoutParams(-1, -2);
        i2lp.topMargin = dp(12);
        right.addView(info2, i2lp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                port ? -1 : 0, -2, port ? 0 : 1f);
        if (port) rlp.topMargin = dp(18);
        cols.addView(right, rlp);

        UiTheme.enter(this, cols, 1);
        showBackground(g);
    }


    /** Kotak statistik outline hitam ala referensi NFT: nilai + label. */
    private View brutalStat(String value, String label) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(8), dp(10), dp(8), dp(10));
        c.setBackground(UiTheme.panel(this, false));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(Color.BLACK);
        v.setGravity(Gravity.CENTER);
        UiTheme.styleText(this, v, true, true);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        c.addView(v);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(def().sub);
        l.setGravity(Gravity.CENTER);
        UiTheme.styleText(this, l, false, true);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        c.addView(l);
        return c;
    }

    /** Chip engine hitam teks kuning. */
    /** Chip hitam teks kuning monospace uppercase, siku, shadow 4. */
    private TextView brutalChip(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.rgb(255, 230, 0));
        UiTheme.styleText(this, t, true, true);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(6), dp(14), dp(6));
        android.graphics.drawable.LayerDrawable bg =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{
                                rectBg(Color.rgb(17, 17, 17), 0),
                                rectBg(Color.rgb(17, 17, 17), 3)});
        bg.setLayerInset(0, dp(4), dp(4), 0, 0);
        bg.setLayerInset(1, 0, 0, dp(4), dp(4));
        t.setBackground(bg);
        return t;
    }

    private GradientDrawable rectBg(int color, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(0);
        if (strokeDp > 0) g.setStroke(dp(strokeDp), Color.rgb(17, 17, 17));
        return g;
    }

    /**
     * Halaman Game Neo Brutalism persis situs report-link: latar krem
     * grid, kartu putih siku border 3 hard shadow 5, cover border
     * hitam, chip engine hitam teks kuning, statistik kotak putih,
     * Mulai mint shadow 4, daftar terpilih oranye shadow 2.
     * Portrait bertumpuk seperti ponsel referensi; landscape kartu
     * utama kiri, statistik+menu tengah, grid daftar kanan.
     */
    private void buildBrutal(int sw, int sh, String keepId) {
        int sel = selIndex(keepId);
        GameStore.Game g = games.get(sel);
        boolean port = portrait();

        ScrollView sv = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(port ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        page.setPadding(dp(port ? 16 : 24), dp(6), dp(port ? 16 : 24), dp(20));
        sv.addView(page);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        padGameLists();

        // ---- kartu utama: cover besar + judul + chip engine
        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(14), dp(14), dp(14), dp(16));
        main.setBackground(UiTheme.panel(this, false));
        FrameLayout coverBox = new FrameLayout(this);
        int coverH = port ? dp(300) : Math.max(dp(220), Math.round(sh * 0.42f));
        ImageView art = coverView(g, dp(560));
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Brutal siku 0 radius: cover tanpa clip membulat
        coverBox.addView(art, new FrameLayout.LayoutParams(-1, -1));
        View coverRing = new View(this);
        GradientDrawable crg = new GradientDrawable();
        crg.setColor(Color.TRANSPARENT);
        crg.setCornerRadius(0);
        crg.setStroke(dp(3), Color.rgb(17, 17, 17));
        coverRing.setBackground(crg);
        coverBox.addView(coverRing, new FrameLayout.LayoutParams(-1, -1));
        TextView artBadge = badgeView();
        coverBox.addView(artBadge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        coverBox.setContentDescription(g.title);
        coverBox.setOnClickListener(v -> play(g));
        coverBox.setOnLongClickListener(v -> { showGameMenu(g); return true; });
        Glass.pressFx(coverBox);
        main.addView(coverBox, new LinearLayout.LayoutParams(-1, coverH));
        UiTheme.DisplayText title = titleView(g.title, port ? 23 : 25);
        title.setCenter(false);
        title.setPadding(dp(4), dp(12), dp(4), 0);
        main.addView(title);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.CENTER_VERTICAL);
        chipRow.setPadding(dp(2), dp(10), dp(2), 0);
        chipRow.addView(brutalChip(g.engine.isEmpty() ? "GAME WEB" : g.engine));
        TextView hint = new TextView(this);
        hint.setText("Ketuk cover = main");
        hint.setTextColor(def().sub);
        UiTheme.styleText(this, hint, false, false);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(dp(12), 0, 0, 0);
        chipRow.addView(hint);
        main.addView(chipRow);

        // ---- statistik + menu
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        String eng = g.engine.isEmpty() ? "WEB" : g.engine.replace("RPG Maker ", "");
        String[][] rows = {{"ENGINE", eng}, {"STATUS", "READY"},
                {"GAME", (sel + 1) + "/" + games.size()}};
        for (int r = 0; r < rows.length; r++) {
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (r > 0) slp.leftMargin = dp(10);
            stats.addView(brutalStat(rows[r][1], rows[r][0]), slp);
        }
        mid.addView(stats);
        TextView play = pillButton("▶  Mulai game", true);
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        play.setOnClickListener(v -> play(g));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = dp(14);
        mid.addView(play, plp);
        TextView plugin = pillButton("Plugin Manager  BETA", false);
        plugin.setOnClickListener(v -> openPluginManager(g));
        LinearLayout.LayoutParams pglp = new LinearLayout.LayoutParams(-1, -2);
        pglp.topMargin = dp(10);
        mid.addView(plugin, pglp);
        TextView cfg = pillButton("Pengaturan per game", false);
        cfg.setOnClickListener(v -> showGameMenu(g));
        LinearLayout.LayoutParams cglp = new LinearLayout.LayoutParams(-1, -2);
        cglp.topMargin = dp(10);
        mid.addView(cfg, cglp);
        TextView add = pillButton("+  Tambah game", false);
        add.setOnClickListener(v -> pickFolder());
        LinearLayout.LayoutParams adlp = new LinearLayout.LayoutParams(-1, -2);
        adlp.topMargin = dp(10);
        mid.addView(add, adlp);

        // ---- grid daftar game: kartu item outline hitam
        LinearLayout gridCol = new LinearLayout(this);
        gridCol.setOrientation(LinearLayout.VERTICAL);
        UiTheme.DisplayText gridTitle = new UiTheme.DisplayText(this,
                "Daftar Game", 19, Color.BLACK, true, false);
        gridTitle.setCenter(false);
        gridTitle.setPadding(dp(4), 0, dp(4), dp(10));
        gridCol.addView(gridTitle);
        int colsN = 2;
        int itemCoverH = port ? dp(120) : dp(100);
        for (int r = 0; r < games.size(); r += colsN) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < colsN; k++) {
                int idx = r + k;
                if (idx >= games.size()) {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                GameStore.Game gg = games.get(idx);
                boolean isSel = idx == sel;
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(dp(9), dp(9), dp(9), dp(11));
                // terpilih oranye shadow 2 (tertekan), selain itu putih
                item.setBackground(isSel ? UiTheme.activePanel(this)
                        : UiTheme.panel(this, false));
                FrameLayout thumbBox = new FrameLayout(this);
                ImageView iv = coverView(gg, dp(300));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                // siku 0 radius
                thumbBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                View ring = new View(this);
                GradientDrawable rg = new GradientDrawable();
                rg.setColor(Color.TRANSPARENT);
                rg.setCornerRadius(0);
                rg.setStroke(dp(3), Color.rgb(17, 17, 17));
                ring.setBackground(rg);
                thumbBox.addView(ring, new FrameLayout.LayoutParams(-1, -1));
                TextView badge = badgeView();
                thumbBox.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
                item.addView(thumbBox, new LinearLayout.LayoutParams(-1, itemCoverH));
                UiTheme.DisplayText tt = titleView(gg.title, 14);
                tt.setCenter(false);
                tt.setPadding(dp(3), dp(8), dp(3), 0);
                item.addView(tt);
                TextView ee = engineView(gg);
                ee.setTextColor(Color.rgb(50, 50, 50));
                ee.setPadding(dp(3), dp(2), dp(3), 0);
                item.addView(ee);
                if (isSel) {
                    TextView lab = new TextView(this);
                    lab.setText("TERPILIH");
                    lab.setTextColor(Color.rgb(255, 230, 0));
                    UiTheme.styleText(this, lab, true, true);
                    lab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    lab.setGravity(Gravity.CENTER);
                    lab.setPadding(dp(10), dp(4), dp(10), dp(4));
                    lab.setBackgroundColor(Color.rgb(17, 17, 17));
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
                    llp.topMargin = dp(8);
                    llp.leftMargin = dp(3);
                    item.addView(lab, llp);
                }
                item.setContentDescription(gg.title);
                item.setOnClickListener(v -> {
                    if (idx == cur && !missing.contains(gg.id)) play(gg);
                    else selectGame(idx, true);
                });
                item.setOnLongClickListener(v -> { showGameMenu(gg); return true; });
                Glass.pressFx(item);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (k > 0) ilp.leftMargin = dp(12);
                row.addView(item, ilp);
                cards.set(idx, thumbBox);
                thumbs.set(idx, iv);
                badges.set(idx, badge);
                titleViews.set(idx, tt);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rlp.topMargin = dp(12);
            gridCol.addView(row, rlp);
        }
        arts.set(sel, art);
        playBtns.set(sel, play);

        if (port) {
            page.addView(main, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
            mlp.topMargin = dp(16);
            page.addView(mid, mlp);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
            glp.topMargin = dp(20);
            page.addView(gridCol, glp);
        } else {
            page.addView(main, new LinearLayout.LayoutParams(0, -2, 1.15f));
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, -2, 1f);
            mlp.leftMargin = dp(20);
            page.addView(mid, mlp);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, -2, 1.35f);
            glp.leftMargin = dp(20);
            page.addView(gridCol, glp);
        }
        UiTheme.enter(this, main, 0);
        UiTheme.enter(this, mid, 1);
        UiTheme.enter(this, gridCol, 2);
        showBackground(g);
    }

    /** Menu teks miring pop ala menu NecroDancer; utama kuning + panah. */
    /** Drawable contoh Comic: isi + border ink + hard shadow offset. */
    private LayerDrawable comicHard(float radiusDp, int fill, int border,
                                    float borderDp, float shadowDp) {
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(Color.rgb(17, 17, 17));
        shadow.setCornerRadius(dp(radiusDp));
        GradientDrawable main = new GradientDrawable();
        main.setColor(fill);
        main.setCornerRadius(dp(radiusDp));
        main.setStroke(dp(borderDp), border);
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{shadow, main});
        int sh = dp(shadowDp);
        layers.setLayerInset(0, sh, sh, 0, 0);
        layers.setLayerInset(1, 0, 0, sh, sh);
        return layers;
    }

    /**
     * Halaman Game tema Comic = HTML contoh Mas
     * (assets/comic.html, salinan persis
     * Manga_Game_Launcher_-_CAKMAN.html) dimuat apa adanya di WebView.
     * Tampilan/CSS/layout contoh TIDAK diubah; yang disuntik hanya data
     * nyata (daftar game, title screen, profil, kutipan ikonik) dan
     * sambungan tombol ke fungsi aplikasi lewat JavascriptInterface.
     */
    private void buildComic(int sw, int sh, String keepId) {
        final int sel = selIndex(keepId);
        padGameLists();
        final WebView w = new WebView(this);
        comicWeb = w;
        w.setBackgroundColor(Color.rgb(30, 26, 34)); // --desk-bg contoh
        w.setVisibility(View.INVISIBLE); // tampil sesudah data tersuntik
        android.webkit.WebSettings ws = w.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        // Skala viewport saja (layout/CSS contoh tidak diubah): frame
        // contoh diskalakan muat utuh satu layar, tanpa scroll.
        // Tanpa useWideViewPort, meta viewport suntikan diabaikan
        // WebView dan halaman jadi lebih tinggi dari layar (bisa
        // di-scroll, frame kepotong) seperti screenshot Mas v1.0.39.
        ws.setUseWideViewPort(true);
        // Overview mode mengecilkan halaman melebihi hitungan viewport
        // (frame kecil di tengah, desk mendominasi seperti v1.0.40).
        ws.setLoadWithOverviewMode(false);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final int viewport = comicViewport(sw, sh);
        final float dens = getResources().getDisplayMetrics().density;
        final int cssH = portrait() ? 1480 : 718;
        final int layoutW = Math.round(viewport * dens);
        final int layoutH = Math.round(cssH * dens);
        // Hanya daftar game yang boleh digeser; halaman tidak boleh ikut bergeser.
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (x != 0 || y != 0) v.scrollTo(0, 0);
        });
        w.addJavascriptInterface(new ComicBridge(), "ComicBridge");
        final boolean[] injected = {false};
        final Runnable inject = () -> {
            if (injected[0] || comicWeb != w) return;
            injected[0] = true;
            ioRun(() -> {
                final String payload = comicPayload(sel, sw, sh);
                ui.post(() -> {
                    if (comicWeb != w) return;
                    w.evaluateJavascript(comicInjectJs(payload),
                            v -> w.setVisibility(View.VISIBLE));
                    w.evaluateJavascript("(innerWidth+'x'+innerHeight"
                            + "+' dpr='+devicePixelRatio)", r ->
                            android.widget.Toast.makeText(this,
                            "Comic css " + r + " layout " + layoutW + "x"
                            + layoutH + " vp " + viewport,
                            android.widget.Toast.LENGTH_LONG).show());
                });
            });
        };
        w.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url,
                    android.graphics.Bitmap favicon) {
                // Meta viewport skala dipasang sedini mungkin, sebelum
                // layout pertama, supaya frame langsung muat utuh.
                view.evaluateJavascript(
                        "(function(){var m=document.querySelector("
                        + "'meta[name=viewport]');if(m)m.setAttribute("
                        + "'content','width=" + viewport + "');})();", null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                inject.run();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                // Hanya asset contoh yang boleh dimuat sebagai halaman.
                return url == null
                        || !url.startsWith("file:///android_asset/");
            }
        });
        // Ukuran WebView dibuat PERSIS viewport CSS x density, jadi
        // device-width = viewport yang dihitung (tidak bergantung pada
        // meta viewport yang bisa diabaikan WebView). Hasil render
        // lalu diskalakan ke layar dari sisi aplikasi (pivot 0,0);
        // HTML/CSS contoh tidak diubah.
        w.setPivotX(0);
        w.setPivotY(0);
        w.setScaleX(sw / (float) layoutW);
        w.setScaleY(sh / (float) layoutH);
        content.addView(w, new FrameLayout.LayoutParams(layoutW, layoutH));
        // Meta viewport harus sudah benar SEBELUM halaman di-parse.
        // Menyetelnya dari onPageStarted gagal diam-diam (head belum
        // ada, querySelector null) sehingga WebView memakai
        // width=device-width dan memicu layout mobile bertumpuk yang
        // kepotong (screenshot v1.0.41). Jadi HTML contoh dibaca dari
        // asset, HANYA atribut content meta viewport diganti di memori,
        // lalu dimuat; file comic.html di asset tidak diubah.
        String html = null;
        try (InputStream in = getAssets().open("comic.html")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            html = bo.toString("UTF-8").replace(
                    "content=\"width=device-width, initial-scale=1.0\"",
                    "content=\"width=" + viewport + "\"");
        } catch (Throwable ignored) { }
        if (html != null) {
            w.loadDataWithBaseURL("file:///android_asset/comic.html",
                    html, "text/html", "UTF-8", null);
        } else {
            w.loadUrl("file:///android_asset/comic.html");
        }
        // Gambar/font contoh dari jaringan bisa menunda onPageFinished;
        // suntik data tetap jalan, JS-nya menunggu DOM siap sendiri.
        ui.postDelayed(inject, 2500);
        ui.postDelayed(() -> {
            if (comicWeb == w) w.setVisibility(View.VISIBLE);
        }, 5000);
        showBackground(games.get(sel));
    }

    /**
     * Lebar viewport CSS agar seluruh frame contoh muat utuh satu
     * layar tanpa scroll. Landscape: frame contoh maks 1220px lebar,
     * tinggi total ~718px (686 + padding body 32), jadi viewport
     * 1252 dan WebView diskalakan sumbu X-nya (buildComic) sampai
     * frame memenuhi lebar layar, padding desk tinggal 16px contoh.
     * Portrait: susunan tegak contoh tingginya ~1480px CSS dan
     * breakpoint-nya maks 720px, jadi viewport = 1480 x rasio layar
     * dibatasi 480..720 supaya tinggi yang terlihat cukup dan
     * susunan portrait contoh tetap yang dipakai.
     */
    private int comicViewport(int sw, int sh) {
        float ratio = sw / (float) Math.max(1, sh);
        if (portrait()) {
            return Math.max(480, Math.min(720,
                    (int) Math.ceil(1480f * ratio)));
        }
        return Math.min(1252, (int) Math.ceil(718f * ratio));
    }

    /** Data nyata untuk disuntik ke HTML contoh, menggantikan dummy-nya. */
    private String comicPayload(int sel, int sw, int sh) {
        try {
            org.json.JSONObject d = new org.json.JSONObject();
            d.put("active", sel);
            d.put("viewport", comicViewport(sw, sh));
            d.put("fit", !portrait());
            String nick = UiTheme.nickname(this);
            d.put("nickname", nick.isEmpty() ? "CAKMAN" : nick.toUpperCase());
            Bitmap photo = GlobalSettings.photo(this);
            d.put("photo", photo != null ? dataUri(photo, true) : "");
            org.json.JSONArray gs = new org.json.JSONArray();
            for (GameStore.Game g : games) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("title", g.title);
                o.put("engine", g.engine.isEmpty() ? "Game web" : g.engine);
                Bitmap art = GameCovers.load(this, g.id, 1000);
                // Thumbnail DAFTAR = ikon asli game; title screen hanya untuk latar.
                Bitmap thumb = GameCovers.loadIcon(this, g.id, 320);
                if (thumb == null) thumb = GameCovers.load(this, g.id, 320);
                o.put("artwork", art != null ? dataUri(art, false) : "");
                o.put("thumb", thumb != null ? dataUri(thumb, false) : "");
                o.put("missing", missing.contains(g.id));
                gs.put(o);
            }
            d.put("games", gs);
            org.json.JSONArray qs = new org.json.JSONArray();
            for (String[] q : COMIC_QUOTES) {
                org.json.JSONArray pair = new org.json.JSONArray();
                pair.put(q[0]);
                pair.put(q[1]);
                qs.put(pair);
            }
            for (String[] q : comicQuotesExtra()) {
                org.json.JSONArray pair = new org.json.JSONArray();
                pair.put(q[0]);
                pair.put(q[1]);
                qs.put(pair);
            }
            d.put("quotes", qs);
            return d.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String dataUri(Bitmap b, boolean png) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(png ? Bitmap.CompressFormat.PNG
                    : Bitmap.CompressFormat.JPEG, 82, out);
            return "data:image/" + (png ? "png" : "jpeg") + ";base64,"
                    + android.util.Base64.encodeToString(out.toByteArray(),
                    android.util.Base64.NO_WRAP);
        } catch (RuntimeException | OutOfMemoryError e) {
            return "";
        }
    }

    /**
     * Suntikan data + sambungan tombol. Hanya mengganti isi elemen dan
     * data array games contoh; CSS/layout contoh tidak disentuh.
     */
    private static String comicInjectJs(String payload) {
        return "(function(){var D=" + payload + ";"
            + "function attempt(){"
            + "if(window.__comicInjected)return;"
            + "var panel=document.querySelector('.daftar-panel');"
            + "if(!panel||typeof games==='undefined'||typeof selectGame!=='function')"
            + "{setTimeout(attempt,200);return;}"
            + "window.__comicInjected=true;"
            // skala viewport saja: pasang lebar hitungan aplikasi.
            // Tanpa koreksi pelebaran otomatis: koreksi itu kebablasan
            // dan mengecilkan frame di tengah layar (v1.0.40).
            + "var m=document.querySelector('meta[name=viewport]');"
            + "if(m&&D.viewport>0)m.setAttribute('content','width='+D.viewport);"
            + "document.documentElement.style.overflow='hidden';"
            + "document.body.style.overflow='hidden';"
            // Landscape: frame rapat ke atas (tanpa padding ganda html+body)
            // dan tinggi layar WebView disesuaikan dengan tinggi frame.
            + "if(D.fit){var de=document.documentElement,bd=document.body;"
            + "de.style.paddingTop='0';de.style.paddingBottom='0';"
            + "de.style.minHeight='0';bd.style.minHeight='0';"
            + "de.style.alignItems='flex-start';bd.style.alignItems='flex-start';"
            + "var fitTry=0;function fit(){var fw=document.querySelector('.launcher-wrapper');"
            + "if(!fw||!window.ComicBridge||!ComicBridge.fit)return;"
            + "var h=fw.getBoundingClientRect().height;if(h>0)ComicBridge.fit(Math.round(h));}"
            + "setTimeout(fit,300);setTimeout(fit,1200);window.addEventListener('load',fit);}"
            + "function esc(t){return String(t).replace(/&/g,'&amp;')"
            + ".replace(/</g,'&lt;').replace(/>/g,'&gt;');}"
            + "function lines(t){var w=String(t).toUpperCase().split(/\\s+/)"
            + ".filter(Boolean);if(!w.length)return['GAME'];"
            + "var n=Math.min(3,Math.ceil(w.length/2)),out=[],per=Math.ceil(w.length/n);"
            + "for(var i=0;i<w.length;i+=per)out.push(esc(w.slice(i,i+per).join(' ')));"
            + "return out;}"
            + "var lastQ=-1;"
            + "function quoteFor(g){var n;do{n=Math.floor(Math.random()*D.quotes.length);}"
            + "while(n===lastQ&&D.quotes.length>1);lastQ=n;"
            + "g.quoteHtml=esc(D.quotes[n][0]).toUpperCase();"
            + "g.author='- '+esc(D.quotes[n][1]).toUpperCase();}"
            // data dummy contoh diganti data game nyata
            + "games.length=0;"
            + "D.games.forEach(function(g,i){var o={id:i,titleLines:lines(g.title),"
            + "engine:g.engine,artwork:g.artwork,thumb:g.thumb,missing:!!g.missing,"
            + "shortName:g.title};quoteFor(o);games.push(o);});"
            // profil nyata menggantikan avatar/nickname contoh
            + "var badge=document.getElementById('profileBtn');"
            + "if(badge){var spans=badge.querySelectorAll('span');"
            + "if(spans.length)spans[spans.length-1].textContent=D.nickname;"
            + "if(D.photo){var aw=badge.querySelector('.avatar-wrap');"
            + "if(aw)aw.innerHTML='<img src=\"'+D.photo+'\" alt=\"\" "
            + "style=\"width:100%;height:100%;object-fit:cover;display:block\">';}}"
            // kartu DAFTAR dibangun ulang dengan markup contoh yang sama
            + "panel.querySelectorAll('.daftar-card').forEach(function(e){e.remove();});"
            + "var longAt=0;"
            + "games.forEach(function(g,i){"
            + "var card=document.createElement('button');"
            + "card.className='daftar-card'+(i===D.active?' active':'');"
            + "card.id='cardGame'+i;card.dataset.game=i;"
            + "var wrap=document.createElement('div');wrap.className='daftar-thumb-wrap';"
            + "var img=document.createElement('img');img.className='daftar-thumb';"
            + "img.alt=g.shortName;if(g.thumb)img.src=g.thumb;"
            + "img.onerror=function(){this.style.opacity='0';};"
            + "if(g.missing)img.style.filter='grayscale(1)';"
            + "var bd=document.createElement('span');bd.className='daftar-badge';"
            + "bd.textContent='GAME '+(i+1);"
            + "wrap.appendChild(img);wrap.appendChild(bd);"
            + "var lab=document.createElement('div');lab.className='daftar-label';"
            + "lab.textContent=g.shortName;"
            + "card.appendChild(wrap);card.appendChild(lab);"
            + "var timer=null;"
            + "card.addEventListener('touchstart',function(){"
            + "timer=setTimeout(function(){longAt=Date.now();ComicBridge.menu(i);},550);"
            + "},{passive:true});"
            + "['touchend','touchmove','touchcancel'].forEach(function(ev){"
            + "card.addEventListener(ev,function(){clearTimeout(timer);},{passive:true});});"
            + "card.addEventListener('click',function(){"
            + "if(Date.now()-longAt<600)return;"
            + "if(games[i].missing){ComicBridge.missing(i);return;}"
            + "if(i===activeGameIndex){ComicBridge.play(i);return;}"
            + "quoteFor(games[i]);selectGame(i);ComicBridge.select(i);});"
            + "panel.appendChild(card);});"
            // game aktif awal diterapkan tanpa toast contoh
            + "var a=games[D.active];activeGameIndex=D.active;"
            + "document.getElementById('gameTitle').innerHTML="
            + "a.titleLines.map(function(l){return '<span class=\"line\">'+l+'</span>';}).join('');"
            + "document.getElementById('gameEngineText').textContent=a.engine;"
            + "var ts=document.getElementById('tsArtwork');"
            + "if(a.artwork){ts.src=a.artwork;ts.style.opacity='1';}"
            + "else{ts.removeAttribute('src');ts.style.opacity='0';}"
            + "document.getElementById('quoteText').innerHTML=a.quoteHtml;"
            + "document.getElementById('quoteAuthor').textContent=a.author;"
            // tombol contoh disambungkan ke fungsi nyata (clone membuang
            // handler dummy contoh, tampilan elemen tidak berubah)
            + "function rewire(el,fn){if(!el)return;var n=el.cloneNode(true);"
            + "el.parentNode.replaceChild(n,el);"
            + "n.addEventListener('click',function(e){e.stopPropagation();fn();});return n;}"
            + "rewire(document.getElementById('playBtn'),function(){ComicBridge.playCurrent();});"
            + "rewire(document.getElementById('quickAddBtn'),function(){ComicBridge.addGame();});"
            + "rewire(document.getElementById('settingsBtn'),function(){ComicBridge.settings();});"
            + "rewire(document.getElementById('profileBtn'),function(){ComicBridge.profile();});"
            + "rewire(document.getElementById('menuBtn'),function(){ComicBridge.settings();});"
            + "document.querySelectorAll('.action-item').forEach(function(b){"
            + "var t=b.dataset.modal;rewire(b,function(){"
            + "if(t==='plugin')ComicBridge.plugin();"
            + "else if(t==='pergame')ComicBridge.perGame();"
            + "else ComicBridge.addGame();});});"
            + "document.querySelectorAll('.nav-link').forEach(function(l){"
            + "var tab=l.dataset.tab;"
            + "l.classList.toggle('active',tab==='Game');"
            + "rewire(l,function(){"
            + "if(tab==='Beranda')ComicBridge.nav(0);"
            + "else if(tab==='Jelajah')ComicBridge.nav(2);});});"
            // ketuk bubble = kutipan ikonik lain
            + "document.addEventListener('click',function(e){"
            + "var bub=document.getElementById('speechBubble');if(!bub)return;"
            + "var r=bub.getBoundingClientRect();"
            + "if(e.clientX>=r.left&&e.clientX<=r.right"
            + "&&e.clientY>=r.top&&e.clientY<=r.bottom){"
            + "var g=games[activeGameIndex];quoteFor(g);"
            + "document.getElementById('quoteText').innerHTML=g.quoteHtml;"
            + "document.getElementById('quoteAuthor').textContent=g.author;}});"
            // cover selesai dibuat / folder hilang sesudah halaman tampil
            + "window.__comicCover=function(i,uri,th){if(!games[i]||!uri)return;"
            + "games[i].artwork=uri;"
            + "if(th)games[i].thumb=th;else if(!games[i].thumb)games[i].thumb=uri;"
            + "var c=document.getElementById('cardGame'+i);"
            + "if(c){var im=c.querySelector('.daftar-thumb');"
            + "if(im){im.src=games[i].thumb;im.style.opacity='1';}}"
            + "if(i===activeGameIndex){var t=document.getElementById('tsArtwork');"
            + "t.src=uri;t.style.opacity='1';}};"
            + "window.__comicMissing=function(i){if(!games[i])return;"
            + "games[i].missing=true;"
            + "var c=document.getElementById('cardGame'+i);"
            + "if(c){var im=c.querySelector('.daftar-thumb');"
            + "if(im)im.style.filter='grayscale(1)';}};"
            + "}"
            + "attempt();})();";
    }

    /** Jembatan tombol HTML contoh ke fungsi aplikasi yang nyata. */
    private class ComicBridge {
        /** Tinggi frame (px CSS) dari halaman: tinggi WebView = frame + margin atas/bawah 16. */
        @JavascriptInterface
        public void fit(int frameCss) {
            ui.post(() -> {
                final WebView w = comicWeb;
                if (w == null || root == null || root.getHeight() <= 0 || frameCss < 200) return;
                final float dens = getResources().getDisplayMetrics().density;
                final int layoutH = Math.round((frameCss + 32) * dens);
                android.view.ViewGroup.LayoutParams lp = w.getLayoutParams();
                if (lp == null || Math.abs(lp.height - layoutH) < 2) return;
                lp.height = layoutH;
                w.setLayoutParams(lp);
                w.setPivotY(0);
                w.setScaleY(root.getHeight() / (float) layoutH);
            });
        }

        @JavascriptInterface
        public void playCurrent() {
            ui.post(() -> LauncherActivity.this.play(current()));
        }

        @JavascriptInterface
        public void play(int idx) {
            ui.post(() -> {
                if (idx >= 0 && idx < games.size()) LauncherActivity.this.play(games.get(idx));
            });
        }

        @JavascriptInterface
        public void select(int idx) {
            ui.post(() -> {
                if (idx < 0 || idx >= games.size()) return;
                cur = idx;
                getSharedPreferences("launcher", MODE_PRIVATE).edit()
                        .putString("last", games.get(idx).id).apply();
                showBackground(games.get(idx));
            });
        }

        @JavascriptInterface
        public void menu(int idx) {
            ui.post(() -> {
                if (idx >= 0 && idx < games.size()) showGameMenu(games.get(idx));
            });
        }

        @JavascriptInterface
        public void missing(int idx) {
            ui.post(() -> {
                if (idx >= 0 && idx < games.size()) {
                    showMissingDialog(games.get(idx));
                }
            });
        }

        @JavascriptInterface
        public void plugin() {
            ui.post(() -> openPluginManager(current()));
        }

        @JavascriptInterface
        public void perGame() {
            ui.post(() -> {
                if (current() != null) showGameMenu(current());
            });
        }

        @JavascriptInterface
        public void addGame() {
            ui.post(LauncherActivity.this::pickFolder);
        }

        @JavascriptInterface
        public void settings() {
            ui.post(() -> GlobalSettings.show(LauncherActivity.this,
                    LauncherActivity.this::recreate,
                    LauncherActivity.this::pickPhoto,
                    LauncherActivity.this::pickBg,
                    LauncherActivity.this::applyBgSettings));
        }

        @JavascriptInterface
        public void profile() {
            settings();
        }

        @JavascriptInterface
        public void nav(int page) {
            ui.post(() -> goPage(page));
        }
    }

    // ---- mode slide (ala Arena)
    private void buildSlide(int sw, int sh, String keepId) {
        int availH = sh - dp(portrait() ? 64 : 126) - dp(portrait() ? 68 : 34);
        int cardH = portrait() ? Math.min(Math.round(availH * 0.94f), dp(640))
                : Math.round(availH * 0.92f);
        cardW = portrait() ? Math.round(sw * 0.88f)
                : Math.min(Math.round(sw * 0.52f), dp(560));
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
        int iconSize = Math.min(dp(portrait() ? 150 : 168),
                Math.round(cardH * (portrait() ? 0.34f : 0.44f)));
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
        if (UiTheme.theme(this) == UiTheme.COMIC) iconBox.setRotation(2f);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(iconSize, iconSize,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        c.addView(iconBox, ilp);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(34), iconSize + dp(10), dp(34), dp(18));
        UiTheme.DisplayText label = titleView("Tambah game", portrait() ? 18 : 20);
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
        View add = playButton("Tambah game");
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
        int iconSize = Math.min(dp(portrait() ? 150 : 168),
                Math.round(cardH * (portrait() ? 0.34f : 0.44f)));
        int overlap = Math.round(iconSize * 0.34f);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        plp.topMargin = overlap;
        c.addView(panel, plp);

        // artwork karakter: cover game menonjol di sisi kanan kartu
        ImageView art = coverView(g, Math.max(dp(240), Math.round(cardW * 0.6f)));
        roundClip(art, dp(18));
        if (UiTheme.theme(this) == UiTheme.COMIC) {
            // artwork karakter miring ala kartu READY referensi pop
            art.setRotation(-2.5f);
            art.setBackground(UiTheme.panel(this, false));
            art.setPadding(dp(5), dp(5), dp(5), dp(5));
        }
        art.setAlpha(0.97f);
        FrameLayout.LayoutParams artLp = new FrameLayout.LayoutParams(
                Math.round(cardW * (portrait() ? 0.58f : 0.46f)),
                Math.round(cardH * (portrait() ? 0.52f : 0.84f)),
                Gravity.END | (portrait() ? Gravity.TOP : Gravity.BOTTOM));
        artLp.topMargin = overlap;
        artLp.rightMargin = dp(10);
        artLp.bottomMargin = dp(10);
        c.addView(art, artLp);
        // scrim gradasi dari warna panel agar teks di kiri tetap terbaca
        View scrim = new View(this);
        GradientDrawable sg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{UiTheme.effectivePanel(def()),
                        Color.TRANSPARENT});
        sg.setCornerRadius(dp(18));
        scrim.setBackground(sg);
        FrameLayout.LayoutParams scLp = new FrameLayout.LayoutParams(
                Math.round(cardW * (portrait() ? 0.58f : 0.46f)),
                Math.round(cardH * (portrait() ? 0.52f : 0.84f)),
                Gravity.END | (portrait() ? Gravity.TOP : Gravity.BOTTOM));
        scLp.topMargin = overlap;
        scLp.rightMargin = dp(10);
        scLp.bottomMargin = dp(10);
        c.addView(scrim, scLp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(34), overlap + iconSize - overlap + dp(10),
                dp(34) + (portrait() ? 0 : Math.round(cardW * 0.30f)), dp(18));

        UiTheme.DisplayText title = titleView(g.title, portrait() ? 18 : 20);
        box.addView(title);
        TextView engine = engineView(g);
        engine.setGravity(Gravity.CENTER);
        engine.setPadding(0, dp(3), 0, dp(12));
        box.addView(engine);
        View spacer = new View(this);
        box.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1f));
        View play = playButton("Mulai game");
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
        ImageView iv = coverView(g, iconSize);
        roundClip(iv, dp(16));
        iconBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = dp(8);
        iconBox.addView(badge, blp);
        if (UiTheme.theme(this) == UiTheme.COMIC) iconBox.setRotation(2f);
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
        c.setContentDescription("Tambah game");
        c.setOnClickListener(v -> pickFolder());
        plusSlideCard = c;
        return c;
    }

    /**
     * Database kutipan ikonik MC + villain anime/komik terkenal untuk
     * bubble chat tema Comic: {kutipan pendek, karakter}.
     */
    private static java.util.List<String[]> comicExtraCache;

    /** Database kata ikonik tambahan: assets/comic_quotes.txt, satu baris "frasa<TAB>karakter". */
    private java.util.List<String[]> comicQuotesExtra() {
        if (comicExtraCache != null) return comicExtraCache;
        java.util.List<String[]> out = new java.util.ArrayList<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(getAssets().open("comic_quotes.txt"), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                int t = line.indexOf('\t');
                if (t <= 0 || t >= line.length() - 1) continue;
                out.add(new String[]{line.substring(0, t).trim(), line.substring(t + 1).trim()});
            }
        } catch (Exception ignored) {
        }
        comicExtraCache = out;
        return out;
    }

    private static final String[][] COMIC_QUOTES = {
            {"Dattebayo!", "Naruto"},
            {"I am atomic.", "Shadow"},
            {"Plus Ultra!", "All Might"},
            {"Bankai!", "Ichigo"},
            {"Gomu Gomu no...!", "Luffy"},
            {"Domain Expansion.", "Gojo"},
            {"Omae wa mou shindeiru.", "Kenshiro"},
            {"Yare yare daze.", "Jotaro"},
            {"Shinzo wo sasageyo!", "Erwin"},
            {"I am the bone of my sword.", "Archer"},
            {"People die when they are killed.", "Shirou"},
            {"El Psy Kongroo.", "Okabe"},
            {"Henshin!", "Kamen Rider"},
            {"It's morphin time!", "Power Rangers"},
            {"Why so serious?", "Joker"},
            {"I am inevitable.", "Thanos"},
            {"Muda muda muda!", "Dio"},
            {"Za Warudo!", "Dio"},
            {"All according to keikaku.", "Light"},
            {"This isn't even my final form!", "Frieza"},
            {"Kamehameha!", "Goku"},
            {"Rasengan!", "Naruto"},
            {"Getsuga Tensho!", "Ichigo"},
            {"One For All!", "Deku"},
            {"I am Gundam.", "Setsuna"},
            {"Excalibur!", "Saber"},
            {"Nico Nico Nii!", "Nico"},
            {"With great power comes great responsibility.", "Uncle Ben"},
            {"I am vengeance. I am the night.", "Batman"},
            {"Avengers, assemble!", "Captain America"},
    };
    /**
     * Bar running text Neo Brutalism persis situs: latar hitam, teks
     * kuning monospace uppercase bergerak kanan-ke-kiri linear
     * ~70dp/detik. Hormati setting running on/off (bar disembunyikan
     * di chrome) + motion off (teks diam).
     */
    private class BrutalMarquee extends View {
        private final android.graphics.Paint paint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final String text = "⚡ PILIH GAME DAN MULAI BERMAIN. "
                + "PLUGIN MANAGER BETA TERSEDIA DI MENU GAME! ⚡   ";

        BrutalMarquee() {
            super(LauncherActivity.this);
            paint.setTypeface(Typeface.create("monospace", Typeface.BOLD));
            paint.setTextSize(dp(13));
            paint.setLetterSpacing(0.06f);
            paint.setColor(Color.rgb(255, 230, 0));
        }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            cv.drawColor(Color.rgb(17, 17, 17));
            float tw = paint.measureText(text);
            if (tw <= 0) return;
            float off = UiTheme.motion(LauncherActivity.this)
                    ? (android.os.SystemClock.uptimeMillis() * dp(70) / 1000f) % tw
                    : 0f;
            float y = getHeight() / 2f
                    - (paint.descent() + paint.ascent()) / 2f;
            for (float x = -off; x < getWidth(); x += tw) {
                cv.drawText(text, x, y, paint);
            }
            if (UiTheme.motion(LauncherActivity.this) && isAttachedToWindow()
                    && isShown()
                    && getWindowVisibility() == VISIBLE
                    && getVisibility() == VISIBLE) {
                postInvalidateDelayed(33);
            }
        }

        @Override protected void onWindowVisibilityChanged(int v) {
            super.onWindowVisibilityChanged(v);
            if (v == VISIBLE) invalidate();
        }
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
        if (!UiTheme.bgIconOn(this)) {
            bgImg.setVisibility(View.GONE);
            return;
        }
        bgImg.setVisibility(View.VISIBLE);
        bgImg.setAlpha(UiTheme.bgIconAlpha(this) / 100f);
        final String id = g.id;
        final int blur = UiTheme.bgIconBlur(this);
        ioRun(() -> {
            Bitmap b = GameCovers.load(this, id, 960);
            if (b != null && blur > 0) b = blurBitmap(b, blur);
            final Bitmap out = b;
            ui.post(() -> {
                if (current() != null && current().id.equals(id)) {
                    bgImg.setImageBitmap(out);
                }
            });
        });
    }

    /** Blur programatik: downscale + box blur berulang, aman semua API. */
    private static Bitmap blurBitmap(Bitmap src, int radius) {
        try {
            return blurBitmapInner(src, radius);
        } catch (RuntimeException | OutOfMemoryError e) {
            return src;
        }
    }

    private static Bitmap blurBitmapInner(Bitmap src, int radius) {
        int scale = Math.max(2, radius / 2);
        int w = Math.max(8, src.getWidth() / scale);
        int h = Math.max(8, src.getHeight() / scale);
        Bitmap small = Bitmap.createScaledBitmap(src, w, h, true);
        int r = Math.max(1, radius / 3);
        for (int pass = 0; pass < 3; pass++) {
            small = boxBlur(small, r, true);
            small = boxBlur(small, r, false);
        }
        return Bitmap.createScaledBitmap(small, src.getWidth(), src.getHeight(), true);
    }

    private static Bitmap boxBlur(Bitmap src, int r, boolean horizontal) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                long a = 0, rr = 0, gg = 0, bb = 0;
                int n = 0;
                for (int k = -r; k <= r; k++) {
                    int xx = horizontal ? Math.max(0, Math.min(w - 1, x + k)) : x;
                    int yy = horizontal ? y : Math.max(0, Math.min(h - 1, y + k));
                    int c = px[yy * w + xx];
                    a += Color.alpha(c);
                    rr += Color.red(c);
                    gg += Color.green(c);
                    bb += Color.blue(c);
                    n++;
                }
                out[y * w + x] = Color.argb((int) (a / n), (int) (rr / n),
                        (int) (gg / n), (int) (bb / n));
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
    }

    /** Terapkan pengaturan background langsung tanpa recreate. */
    private void applyBgSettings() {
        root.setBackground(UiTheme.background(this));
        GameStore.Game g = current();
        if (g != null) showBackground(g);
        else {
            bgImg.setVisibility(UiTheme.bgIconOn(this) ? View.VISIBLE : View.GONE);
            bgImg.setAlpha(UiTheme.bgIconAlpha(this) / 100f);
        }
    }

    private void pickBg() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_BG);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Pemilih gambar tidak tersedia di perangkat ini",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---- mode daftar ke bawah
    private void buildList(int sw, int sh) {
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(portrait() ? 12 : 28), dp(6), dp(portrait() ? 12 : 28), dp(16));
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
        row.setPadding(dp(portrait() ? 12 : 24), dp(8), dp(portrait() ? 10 : 20), dp(8));
        FrameLayout coverBox = new FrameLayout(this);
        if (UiTheme.theme(this) == UiTheme.COMIC) coverBox.setRotation(-2f);
        ImageView iv = coverView(g, dp(240));
        coverBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        coverBox.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        row.addView(coverBox, new LinearLayout.LayoutParams(dp(portrait() ? 92 : 150), dp(portrait() ? 92 : 104)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(16), 0, 0, 0);
        UiTheme.DisplayText title = titleView(g.title, 17);
        title.setCenter(false);
        texts.addView(title);
        texts.addView(engineView(g));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        UiTheme.DisplayText play = playButton(portrait() ? "Mulai" : "Mulai game");
        if (portrait()) play.setPadding(dp(16), dp(11), dp(16), dp(11));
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
        arts.add(null);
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
        grid.setPadding(dp(portrait() ? 12 : 24), dp(6), dp(portrait() ? 12 : 24), dp(16));
        sv.addView(grid);
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        int cols = portrait() ? 2 : Math.max(3, sw / dp(170));
        int cellW = (sw - dp(portrait() ? 24 : 48) - dp(12) * (cols - 1)) / cols;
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
        if (UiTheme.theme(this) == UiTheme.COMIC) {
            coverBox.setRotation(idx % 2 == 0 ? -1.8f : 1.8f);
        }
        coverBox.setBackground(UiTheme.panel(this, false));
        ImageView iv = coverView(g, dp(240));
        coverBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = badgeView();
        coverBox.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        box.addView(coverBox, new LinearLayout.LayoutParams(-1, Math.round(cellW * 1.05f)));
        UiTheme.DisplayText title = titleView(g.title, 13);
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
        arts.add(null);
        badges.add(badge);
        playBtns.add(null);
        titleViews.add(title);
        return c;
    }

    // ---------------------------------------------------------------- status game

    private void onCoverReady(String id, int idx) {
        if (idx >= games.size() || !games.get(idx).id.equals(id)) return;
        Bitmap t = GameCovers.load(this, id, dp(300));
        if (t != null) {
            if (idx < thumbs.size() && thumbs.get(idx) != null) {
                thumbs.get(idx).setImageBitmap(t);
            }
            if (idx < arts.size() && arts.get(idx) != null) {
                arts.get(idx).setImageBitmap(t);
            }
            if (comicWeb != null) {
                final WebView w = comicWeb;
                ioRun(() -> {
                    Bitmap big = GameCovers.load(this, id, 1000);
                    if (big == null) return;
                    final String uri = dataUri(big, false);
                    Bitmap ic = GameCovers.loadIcon(this, id, 320);
                    final String iuri = ic != null ? dataUri(ic, false) : "";
                    ui.post(() -> {
                        if (comicWeb == w) {
                            w.evaluateJavascript("window.__comicCover&&__comicCover("
                                    + idx + "," + org.json.JSONObject.quote(uri) + ","
                                    + org.json.JSONObject.quote(iuri) + ")",
                                    null);
                        }
                    });
                });
            }
        }
        if (idx == cur) showBackground(games.get(idx));
    }

    private void markMissing(String id, int idx) {
        if (idx >= games.size() || !games.get(idx).id.equals(id)) return;
        missing.add(id);
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(0f);
        if (idx < thumbs.size() && thumbs.get(idx) != null) {
            thumbs.get(idx).setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        }
        if (idx < arts.size() && arts.get(idx) != null) {
            arts.get(idx).setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        }
        if (idx < badges.size() && badges.get(idx) != null) {
            badges.get(idx).setVisibility(View.VISIBLE);
        }
        if (idx < cards.size() && cards.get(idx) != null) {
            cards.get(idx).setAlpha(idx == cur ? 0.6f : 0.45f);
        }
        if (comicWeb != null) {
            comicWeb.evaluateJavascript(
                    "window.__comicMissing&&__comicMissing(" + idx + ")", null);
        }
        if (idx < titleViews.size()
                && titleViews.get(idx) instanceof UiTheme.DisplayText) {
            ((UiTheme.DisplayText) titleViews.get(idx))
                    .setTextColor(Color.rgb(150, 150, 158));
        }
        if (idx < playBtns.size() && playBtns.get(idx) != null) {
            if (playBtns.get(idx) instanceof UiTheme.DisplayText) {
                ((UiTheme.DisplayText) playBtns.get(idx)).setText("Folder hilang");
            } else if (playBtns.get(idx) instanceof TextView) {
                ((TextView) playBtns.get(idx)).setText("Folder hilang");
            }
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
            String last = Prefs.str(getSharedPreferences("launcher", MODE_PRIVATE), "last", null);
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
                    SafGameSource.clearCache(this, Uri.parse(g.uri), g.rootDoc);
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
        if (req == REQ_BG) {
            if (res != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData();
            ioRun(() -> {
                boolean ok = saveCustomBg(uri);
                ui.post(() -> {
                    Toast.makeText(this, ok ? "Background custom disimpan"
                            : "Gagal membaca gambar", Toast.LENGTH_SHORT).show();
                    if (ok) {
                        UiTheme.prefs(this).edit().putInt("bgMode", 1).apply();
                        applyBgSettings();
                    }
                });
            });
            return;
        }
        if (req == REQ_PHOTO) {
            if (res != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData();
            ioRun(() -> {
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
        ioRun(() -> {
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
                if (!old.uri.equals(g.uri) || !old.rootDoc.equals(g.rootDoc)) {
                    SafGameSource.clearCache(this, Uri.parse(old.uri), old.rootDoc);
                }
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
            // Bangun cache indeks folder (termasuk img/pictures raksasa) sekarang
            // di background, supaya start pertama tidak menunggu pemindaian SAF.
            ioRun(s::prewarm);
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

    /** Salin gambar background custom ke internal (maks 1600px). */
    private boolean saveCustomBg(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            Bitmap bm = BitmapFactory.decodeStream(in);
            if (bm == null) return false;
            int max = 1600;
            if (bm.getWidth() > max || bm.getHeight() > max) {
                float f = max / (float) Math.max(bm.getWidth(), bm.getHeight());
                bm = Bitmap.createScaledBitmap(bm,
                        Math.max(1, Math.round(bm.getWidth() * f)),
                        Math.max(1, Math.round(bm.getHeight() * f)), true);
            }
            try (FileOutputStream out = new FileOutputStream(
                    UiTheme.customBgFile(this))) {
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
