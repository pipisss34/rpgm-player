package com.rpgm.webview;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.BounceInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;

/**
 * Bahasa visual launcher per tema. Bukan sekadar ganti warna: tiap tema
 * punya bentuk panel, border, bayangan, dekorasi background, tipografi,
 * dan badge profil sendiri, semua digambar Canvas programatik.
 * Prefs lama (pad/trans/launcher) tidak disentuh; semua di prefs "ui".
 */
final class UiTheme {

    private UiTheme() {
    }

    static final int ARENA = 0, GLASS = 1, WIN10 = 2, BRUTAL = 3, CYBER = 4,
            COMIC = 5, FUN = 6, MANGA = 7, WIN95 = 8;

    static final String[] THEME_NAMES = {
            "Arena", "Liquid Glass", "Flat Windows 10", "Neo Brutalism",
            "Cyberpunk Glitch", "Comic", "Fun", "Anime", "Windows 95"};
    static final String[] LIST_NAMES = {"Slide", "Daftar ke bawah", "Tabel (PPSSPP)"};
    static final String[] PLUS_NAMES = {"Slide paling awal", "Di samping setting"};
    static final String[] PAD_NAMES = {"Sederhana", "Modern flat", "Flat transparan", "Ala MOBA"};
    static final String[] ORIENT_NAMES = {"Landscape", "Portrait", "Otomatis"};
    static final int[] SWATCHES = {
            Color.rgb(0, 200, 230), Color.rgb(255, 216, 102), Color.rgb(255, 90, 120),
            Color.rgb(120, 230, 140), Color.rgb(170, 130, 255), Color.rgb(255, 140, 60),
            Color.rgb(80, 140, 255), Color.rgb(240, 240, 245)};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    // Prefs rusak/tipe berubah antar versi tidak boleh mematikan launcher.
    private static int prefInt(Context c, String k, int def) {
        try { return prefs(c).getInt(k, def); }
        catch (RuntimeException e) { return def; }
    }

    private static boolean prefBool(Context c, String k, boolean def) {
        try { return prefs(c).getBoolean(k, def); }
        catch (RuntimeException e) { return def; }
    }

    static int theme(Context c) {
        return clamp(prefInt(c, "theme", 0), 0, THEME_NAMES.length - 1);
    }

    static int listMode(Context c) {
        return clamp(prefInt(c, "listMode", 0), 0, 2);
    }

    static int plusPos(Context c) {
        return clamp(prefInt(c, "plusPos", 0), 0, 1);
    }

    static int padStyle(Context c) {
        return clamp(prefInt(c, "padStyle", 0), 0, 3);
    }

    /** Orientasi launcher saja: 0 landscape (default), 1 portrait, 2 otomatis. */
    static int orientation(Context c) {
        return clamp(prefInt(c, "orientation", 0), 0, 2);
    }

    static String nickname(Context c) {
        try {
            String n = prefs(c).getString("nickname", "");
            return n == null ? "" : n;
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** UI motion on/off (default on). Off = semua diam, tanpa animasi latar. */
    static boolean motion(Context c) {
        return prefBool(c, "motion", true);
    }

    /** Running teks on/off (default on); Win10/95 tetap tidak tampil. */
    static boolean runningOn(Context c) {
        return prefBool(c, "running", true);
    }

    // ------------------------------------------------------------ background

    static final String[] BG_NAMES = {"Ikut tema", "Custom"};

    /** Mode background launcher: 0 ikut tema (default), 1 gambar custom user. */
    static int bgMode(Context c) {
        return clamp(prefInt(c, "bgMode", 0), 0, 1);
    }

    static File customBgFile(Context c) {
        return new File(c.getFilesDir(), "custom-bg.png");
    }

    static boolean hasCustomBg(Context c) {
        return customBgFile(c).isFile();
    }

    /** Background ikon/cover transparan on/off (default on, 25%). */
    static boolean bgIconOn(Context c) {
        return prefBool(c, "bgIcon", true);
    }

    /** Tingkat transparansi background ikon: persen opacity 0-80. */
    static int bgIconAlpha(Context c) {
        return clamp(prefInt(c, "bgIconAlpha", 25), 0, 80);
    }

    /** Tingkat blur background ikon: 0-25. */
    static int bgIconBlur(Context c) {
        return clamp(prefInt(c, "bgIconBlur", 0), 0, 25);
    }

    /** Warna teks launcher pilihan user; 0 = ikut tema. */
    static int textColorPref(Context c) {
        return prefInt(c, "textColor", 0);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Warna dasar satu tema; bentuk/dekor ada di ThemedDrawable + BgDrawable. */
    static final class Def {
        final int bg, panel, panelEdge, accent;
        int text, sub; // bisa dioverride warna teks pilihan user
        final boolean dark, running, accentEditable;

        Def(int bg, int panel, int panelEdge, int text, int sub, int accent,
            boolean dark, boolean running, boolean accentEditable) {
            this.bg = bg;
            this.panel = panel;
            this.panelEdge = panelEdge;
            this.text = text;
            this.sub = sub;
            this.accent = accent;
            this.dark = dark;
            this.running = running;
            this.accentEditable = accentEditable;
        }
    }

    static Def def(Context c) {
        Def d = defRaw(c);
        int tc = textColorPref(c);
        if (tc != 0) {
            // warna custom berlaku di semua teks, tapi dijaga kontras AA
            // di atas panel tema: putih di panel putih jadi hitam aman,
            // bukan hilang. Pilihan cepat Hitam/Putih/Reset ada di setting.
            int eff = effectivePanel(d);
            d.text = readable(tc, eff);
            int sub = mix(d.text, eff, 0.30f);
            d.sub = contrast(sub, eff) >= 4.5 ? sub : d.text;
        }
        return d;
    }

    private static Def defRaw(Context c) {
        switch (theme(c)) {
            case GLASS:
                return new Def(Color.rgb(16, 18, 34), Color.argb(64, 255, 255, 255),
                        Color.argb(150, 255, 255, 255), Color.WHITE,
                        Color.argb(205, 220, 230, 255), Color.rgb(255, 216, 102),
                        true, true, true);
            case WIN10:
                return new Def(Color.rgb(28, 28, 30), Color.rgb(44, 44, 47),
                        Color.rgb(74, 74, 78), Color.WHITE, Color.rgb(196, 196, 202),
                        Color.rgb(0, 120, 215), true, false, true);
            case BRUTAL: // neo-brutalism NFT: lime terang, kartu putih
                // outline hitam tebal membulat, doodle bintang/hati
                return new Def(Color.rgb(200, 243, 29), Color.WHITE, Color.BLACK,
                        Color.BLACK, Color.rgb(66, 66, 66), Color.rgb(200, 243, 29),
                        false, true, true);
            case CYBER:
                return new Def(Color.rgb(6, 6, 20), Color.argb(225, 12, 14, 38),
                        Color.rgb(0, 240, 255), Color.rgb(232, 252, 255),
                        Color.rgb(255, 90, 220), Color.rgb(0, 240, 255),
                        true, true, true);
            case COMIC: // kertas komik putih/krem, panel putih bingkai hitam,
                // sedikit bayangan hitam offset, aksen pop magenta
                return new Def(Color.rgb(255, 250, 238), Color.WHITE,
                        Color.rgb(9, 9, 13), Color.rgb(14, 14, 18),
                        Color.rgb(72, 58, 82), Color.rgb(255, 15, 143),
                        false, true, true);
            case FUN:
                return new Def(Color.rgb(255, 233, 246), Color.WHITE,
                        Color.rgb(255, 170, 215), Color.rgb(72, 40, 92),
                        Color.rgb(122, 78, 142), Color.rgb(255, 110, 180),
                        false, true, true);
            case MANGA: // Anime ala UI Genshin: abu terang, biru lembut
                return new Def(Color.rgb(238, 240, 243), Color.WHITE,
                        Color.rgb(214, 222, 233), Color.rgb(38, 48, 66),
                        Color.rgb(110, 122, 140), Color.rgb(77, 163, 232),
                        false, true, true);
            case WIN95:
                return new Def(Color.rgb(0, 128, 128), Color.rgb(192, 192, 192),
                        Color.rgb(255, 255, 255), Color.BLACK, Color.rgb(58, 58, 58),
                        Color.rgb(0, 0, 128), false, false, false);
            default: // Arena: perak terang, aksen cyan
                return new Def(Color.rgb(216, 223, 236), Color.rgb(247, 249, 253),
                        Color.rgb(255, 255, 255), Color.rgb(22, 26, 36),
                        Color.rgb(88, 100, 122), Color.rgb(0, 205, 235),
                        false, true, true);
        }
    }


    /** Panel efektif (komposit di atas bg) untuk hitung kontras. */
    static int effectivePanel(Def d) {
        int a = Color.alpha(d.panel);
        if (a >= 250) return d.panel;
        return mix(d.bg, d.panel, a / 255f);
    }

    private static double relLum(int color) {
        double[] ch = {Color.red(color) / 255.0, Color.green(color) / 255.0,
                Color.blue(color) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92
                    : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    static double contrast(int a, int b) {
        double la = relLum(a), lb = relLum(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Warna pilihan user bila kontras AA di atas bg, selain itu hitam/putih aman. */
    static int readable(int preferred, int bg) {
        if (contrast(preferred, bg) >= 4.5) return preferred;
        return contrast(Color.BLACK, bg) >= contrast(Color.WHITE, bg)
                ? Color.BLACK : Color.WHITE;
    }

    /** Latar dialog: selalu solid, turunan panel tema (tidak transparan). */
    static int dialogBg(Context c) {
        Def d = defRaw(c);
        int eff = effectivePanel(d);
        // Glass/Cyber panelnya translusen gelap: jadikan solid gelap pekat
        if (Color.alpha(d.panel) < 250) return mix(eff, Color.BLACK, 0.25f);
        return eff;
    }

    /** Teks dialog: warna custom user, dijaga kontras AA di atas dialogBg. */
    static int dialogText(Context c) {
        int tc = textColorPref(c);
        int bg = dialogBg(c);
        return readable(tc != 0 ? tc : defRaw(c).text, bg);
    }

    static int dialogSub(Context c) {
        int bg = dialogBg(c);
        int t = dialogText(c);
        int sub = mix(t, bg, 0.30f);
        return contrast(sub, bg) >= 4.5 ? sub : t;
    }

    /** Warna aksen aktif: pilihan user, kecuali Windows 95 selalu klasik. */
    static int accent(Context c) {
        Def d = def(c);
        if (!d.accentEditable) return d.accent;
        return prefInt(c, "accent", d.accent);
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    static int lighten(int color, float f) {
        return Color.argb(Color.alpha(color),
                Math.min(255, Math.round(Color.red(color) * f + (f > 1 ? 16 : 0))),
                Math.min(255, Math.round(Color.green(color) * f + (f > 1 ? 16 : 0))),
                Math.min(255, Math.round(Color.blue(color) * f + (f > 1 ? 16 : 0))));
    }

    static int darken(int color, float f) {
        return Color.argb(Color.alpha(color),
                Math.round(Color.red(color) * f),
                Math.round(Color.green(color) * f),
                Math.round(Color.blue(color) * f));
    }

    static int mix(int a, int b, float t) {
        return Color.argb(
                Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private static double lum(int color) {
        return 0.299 * Color.red(color) + 0.587 * Color.green(color)
                + 0.114 * Color.blue(color);
    }

    static int onAccent(int accent) {
        return lum(accent) > 150 ? Color.rgb(20, 22, 30) : Color.WHITE;
    }

    /** Warna teks di atas tombol utama tema aktif. */
    static int onPrimary(Context c) {
        switch (theme(c)) {
            case ARENA:
                return Color.rgb(18, 22, 32); // tombol putih, teks hitam
            case GLASS:
                return onAccent(accent(c));
            case WIN95:
                return Color.BLACK;
            case BRUTAL:
                return Color.BLACK; // tombol lime outline hitam, teks hitam
            case COMIC:
                return Color.rgb(9, 9, 13); // tombol kuning miring, teks hitam
            case MANGA:
                return readable(Color.WHITE, primaryFill(c));
            default:
                return onAccent(accent(c));
        }
    }

    /** Isi tombol utama Anime: aksen digelapkan bila terlalu pucat
     *  terhadap latar terang, agar tombol tidak nyaris tak terlihat. */
    static int primaryFill(Context c) {
        int fill = accent(c);
        int bg = Color.rgb(244, 246, 250);
        for (int i = 0; i < 8 && contrast(fill, bg) < 3.0; i++) {
            fill = darken(fill, 0.82f);
        }
        return fill;
    }

    // ------------------------------------------------------------ tipografi

    static Typeface typeface(Context c, boolean bold) {
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        switch (theme(c)) {
            case ARENA: // condensed tegas ala panel miring
                return Typeface.create("sans-serif-condensed", style);
            case GLASS: // ringan, tenang
                return Typeface.create(bold ? "sans-serif-medium" : "sans-serif-light", style);
            case WIN10: // bersih rata
                return Typeface.create("sans-serif", style);
            case BRUTAL: // hitam pekat
                return Typeface.create("sans-serif-black", style);
            case CYBER:
                return Typeface.create(Typeface.MONOSPACE, style);
            case COMIC: // condensed miring berani
                return Typeface.create("sans-serif-condensed",
                        bold ? Typeface.BOLD_ITALIC : Typeface.ITALIC);
            case FUN: // santai membulat
                return Typeface.create("casual", style);
            case MANGA: // Anime: serif display elegan ala Genshin untuk heading
                return bold ? Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        : Typeface.create("sans-serif", style);
            case WIN95: // rapat kecil klasik
                return Typeface.create("sans-serif", style);
            default:
                return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
        }
    }

    /** Terapkan font + transformasi teks khas tema ke TextView. */
    static void styleText(Context c, TextView t, boolean bold, boolean shout) {
        t.setTypeface(typeface(c, bold));
        int th = theme(c);
        if (shout && (th == BRUTAL || th == CYBER || th == COMIC)) {
            t.setAllCaps(true);
        }
        if (th == COMIC) {
            t.setLetterSpacing(0.02f);
            t.getPaint().setTextSkewX(-0.16f);
        }
        if (th == CYBER) t.setLetterSpacing(0.08f);
        if (th == ARENA) t.setLetterSpacing(0.03f);
        if (th == BRUTAL) t.setLetterSpacing(0.01f);
        if (th == WIN95) t.setLetterSpacing(0f);
    }

    // ------------------------------------------------------------ UI motion

    /**
     * Gerakan masuk khas tema. Motion off / Win95 = diam total.
     * Durasi pendek 150-420ms, easing sesuai karakter tema (panduan
     * Material/Fluent/Apple: motion menjelaskan asal elemen, bukan hiasan).
     */
    static void enter(Context c, View v, int index) {
        boolean port = c.getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        if (v == null) return;
        v.animate().cancel();
        if (!motion(c) || theme(c) == WIN95) {
            v.setAlpha(1f);
            v.setTranslationX(0f);
            v.setTranslationY(0f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setRotation(0f);
            return;
        }
        float d = dp(c, 1);
        long delay = Math.min(index, 8) * 45L;
        android.view.ViewPropertyAnimator a = v.animate().setStartDelay(delay);
        switch (theme(c)) {
            case ARENA: // meluncur miring dari kanan
                v.setAlpha(0f); v.setTranslationX(port ? 0 : 56 * d); v.setTranslationY(port ? 72 * d : -14 * d);
                a.alpha(1f).translationX(0f).translationY(0f).setDuration(340)
                        .setInterpolator(new DecelerateInterpolator(1.6f));
                break;
            case GLASS: // fade + scale lembut
                v.setAlpha(0f); v.setScaleX(0.96f); v.setScaleY(0.96f);
                a.alpha(1f).scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(new DecelerateInterpolator());
                break;
            case WIN10: // fade geser halus
                v.setAlpha(0f); v.setTranslationY(16 * d);
                a.alpha(1f).translationY(0f).setDuration(240)
                        .setInterpolator(new DecelerateInterpolator());
                break;
            case BRUTAL: // geser keras, berhenti mendadak
                v.setAlpha(0f); v.setTranslationX(port ? 0 : -72 * d); v.setTranslationY(port ? 72 * d : 0);
                a.alpha(1f).translationX(0f).translationY(0f).setDuration(170)
                        .setInterpolator(new LinearInterpolator());
                break;
            case CYBER: // muncul dengan jitter glitch singkat
                v.setAlpha(0f); v.setTranslationX(port ? 0 : -18 * d); v.setTranslationY(port ? 56 * d : 0);
                a.alpha(1f).translationX(0f).translationY(0f).setDuration(260)
                        .setInterpolator(new LinearInterpolator())
                        .withEndAction(() -> {
                            if (!motion(c)) return;
                            v.animate().translationX(3 * d).setDuration(45)
                                    .withEndAction(() -> v.animate().translationX(0f)
                                            .setDuration(45).start()).start();
                        });
                break;
            case COMIC: // pop miring: masuk diagonal + overshoot kecil
                v.setAlpha(0f); v.setTranslationX(port ? 0 : 90 * d); v.setTranslationY(port ? 110 * d : 26 * d);
                v.setRotation(port ? -3f : 2.5f); v.setScaleX(0.94f); v.setScaleY(0.94f);
                a.alpha(1f).translationX(0f).translationY(0f).rotation(0f)
                        .scaleX(1f).scaleY(1f).setDuration(320)
                        .setInterpolator(new OvershootInterpolator(1.35f));
                break;
            case FUN: // memantul
                v.setAlpha(0f); v.setTranslationY(42 * d);
                v.setScaleX(0.92f); v.setScaleY(0.92f);
                a.alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(520)
                        .setInterpolator(new BounceInterpolator());
                break;
            case MANGA: // Anime: fade naik lembut ala UI Genshin
                v.setAlpha(0f); v.setTranslationY(26 * d);
                v.setScaleX(0.985f); v.setScaleY(0.985f);
                a.alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(360)
                        .setInterpolator(new DecelerateInterpolator(1.4f));
                break;
            default:
                v.setAlpha(0f);
                a.alpha(1f).setDuration(220)
                        .setInterpolator(new AccelerateDecelerateInterpolator());
                break;
        }
        a.start();
    }

    // ------------------------------------------------------------ drawable tema

    static final int KIND_PANEL = 0, KIND_PRIMARY = 1, KIND_FOOTER = 2, KIND_BRAND = 3,
            KIND_DIALOG = 4;

    /** Panel sesuai bahasa visual tema aktif. */
    static Drawable panel(Context c, boolean accentFill) {
        return new ThemedDrawable(c, accentFill ? KIND_PRIMARY : KIND_PANEL);
    }

    /** Dulu panel miring Arena; sekarang bentuknya ikut tema aktif. */
    static Drawable slanted(Context c, boolean accentFill) {
        return panel(c, accentFill);
    }

    static Drawable footer(Context c) {
        return new ThemedDrawable(c, KIND_FOOTER);
    }

    static Drawable brand(Context c) {
        return new ThemedDrawable(c, KIND_BRAND);
    }

    static Drawable background(Context c) {
        if (bgMode(c) == 1 && hasCustomBg(c)) {
            Bitmap bm = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(customBgFile(c).getAbsolutePath(), o);
                int ss = 1;
                while (Math.max(o.outWidth, o.outHeight) / (ss * 2) >= 1600) ss *= 2;
                o.inJustDecodeBounds = false;
                o.inSampleSize = ss;
                bm = BitmapFactory.decodeFile(customBgFile(c).getAbsolutePath(), o);
            } catch (RuntimeException | OutOfMemoryError ignored) {
            }
            if (bm != null) return new CustomBgDrawable(c, bm);
        }
        return new BgDrawable(c);
    }

    /** Background custom user: gambar penuh + scrim tema agar teks terbaca. */
    private static final class CustomBgDrawable extends Drawable {
        private final Context ctx;
        private final Bitmap bm;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG
                | Paint.FILTER_BITMAP_FLAG);

        CustomBgDrawable(Context ctx, Bitmap bm) {
            this.ctx = ctx;
            this.bm = bm;
        }

        @Override
        public void draw(Canvas cv) {
            Rect b = getBounds();
            float s = Math.max(b.width() / (float) bm.getWidth(),
                    b.height() / (float) bm.getHeight());
            float w = bm.getWidth() * s, h = bm.getHeight() * s;
            cv.drawBitmap(bm, null, new RectF(b.exactCenterX() - w / 2,
                    b.exactCenterY() - h / 2, b.exactCenterX() + w / 2,
                    b.exactCenterY() + h / 2), paint);
            // scrim ikut tema: gelap untuk tema gelap, terang untuk tema terang
            Def d = def(ctx);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(d.dark ? Color.argb(118, 8, 10, 22)
                    : Color.argb(104, 244, 246, 250));
            cv.drawRect(b, paint);
        }

        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Bingkai di belakang ikon cover game. */
    static Drawable coverFrame(Context c) {
        return new ThemedDrawable(c, KIND_PANEL);
    }

    /** Latar hero banner tema Anime (SVG gradasi biru malam). */
    static Drawable hero(final Context c, final boolean portrait) {
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG
                    | Paint.FILTER_BITMAP_FLAG);
            private Bitmap cache;
            private int cw, ch;
            @Override public void draw(Canvas cv) {
              try {
                Rect b = getBounds();
                if (b.width() <= 0 || b.height() <= 0) return;
                // hero utuh (SVG + ornamen) di-cache bitmap per ukuran
                if (cache == null || cache.isRecycled()
                        || cw != b.width() || ch != b.height()) {
                    float s = Math.min(1f, 1920f / Math.max(b.width(), b.height()));
                    cw = b.width();
                    ch = b.height();
                    cache = Bitmap.createBitmap(Math.max(1, Math.round(cw * s)),
                            Math.max(1, Math.round(ch * s)), Bitmap.Config.ARGB_8888);
                    Canvas bc = new Canvas(cache);
                    bc.scale(s, s);
                    drawHero(bc, new Rect(0, 0, cw, ch));
                }
                cv.drawBitmap(cache, null, b, paint);
              } catch (RuntimeException | OutOfMemoryError e) {
                try {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(23, 52, 120));
                    cv.drawRect(getBounds(), paint);
                } catch (RuntimeException ignored) {
                }
              }
            }
            private void drawHero(Canvas cv, Rect b) {
              try {
                float r = dp(c, 22);
                Path clip = new Path();
                clip.addRoundRect(new RectF(b), r, r, Path.Direction.CW);
                cv.save();
                cv.clipPath(clip);
                SvgBg svg = SvgBg.load(c, portrait
                        ? "anime-hero-portrait.svg" : "anime-hero-landscape.svg");
                if (svg != null) {
                    svg.draw(cv, b);
                } else {
                    paint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                            Color.rgb(11, 30, 91), Color.rgb(99, 184, 238),
                            Shader.TileMode.CLAMP));
                    cv.drawRect(b, paint);
                    paint.setShader(null);
                }
                drawHeroOrnaments(c, cv, b, paint);
                cv.restore();
              } catch (RuntimeException | OutOfMemoryError e) {
                try {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(23, 52, 120));
                    cv.drawRect(b, paint);
                } catch (RuntimeException ignored) {
                }
              }
            }
            @Override public void setAlpha(int a) { paint.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Ornamen ala Genshin di card/box hero: bingkai emas-biru, sudut
     *  berukir, bintang empat, emblem lingkaran, daun/gelombang. */
    private static void drawHeroOrnaments(Context c, Canvas cv, Rect b, Paint paint) {
        int gold = Color.rgb(216, 184, 110);
        int pale = Color.argb(225, 240, 226, 188);
        float in = dp(c, 10);
        RectF frame = new RectF(b.left + in, b.top + in, b.right - in, b.bottom - in);
        float r = dp(c, 16);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1, dp(c, 1.6f)));
        paint.setColor(withAlpha(gold, 210));
        cv.drawRoundRect(frame, r, r, paint);
        paint.setStrokeWidth(Math.max(1, dp(c, 1f)));
        paint.setColor(Color.argb(120, 180, 220, 255));
        RectF inner = new RectF(frame.left + dp(c, 5), frame.top + dp(c, 5),
                frame.right - dp(c, 5), frame.bottom - dp(c, 5));
        cv.drawRoundRect(inner, r, r, paint);
        // sudut berukir: lengkung + berlian kecil di empat pojok
        float[][] corners = {{frame.left, frame.top}, {frame.right, frame.top},
                {frame.left, frame.bottom}, {frame.right, frame.bottom}};
        paint.setStyle(Paint.Style.FILL);
        for (float[] cn : corners) {
            float sx = cn[0] == frame.left ? 1 : -1;
            float sy = cn[1] == frame.top ? 1 : -1;
            paint.setColor(withAlpha(gold, 235));
            Path dia = new Path();
            float cx = cn[0] + sx * dp(c, 2), cy = cn[1] + sy * dp(c, 2);
            dia.moveTo(cx, cy - dp(c, 9));
            dia.lineTo(cx + dp(c, 6), cy);
            dia.lineTo(cx, cy + dp(c, 9));
            dia.lineTo(cx - dp(c, 6), cy);
            dia.close();
            cv.drawPath(dia, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(c, 1.8f)));
            paint.setColor(withAlpha(pale, 220));
            Path arc = new Path();
            arc.moveTo(cn[0] + sx * dp(c, 34), cn[1]);
            arc.quadTo(cn[0] + sx * dp(c, 8), cn[1] + sy * dp(c, 8),
                    cn[0], cn[1] + sy * dp(c, 34));
            cv.drawPath(arc, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        // bintang empat di sepanjang bingkai atas/bawah
        paint.setColor(Color.argb(235, 255, 244, 205));
        for (float fx : new float[]{0.18f, 0.5f, 0.82f}) {
            cv.drawPath(star(b.left + b.width() * fx, frame.top, dp(c, 8), 4), paint);
            cv.drawPath(star(b.left + b.width() * fx, frame.bottom, dp(c, 7), 4), paint);
        }
        // emblem lingkaran kiri bawah: cincin emas + bintang empat + titik
        float ex = frame.left + dp(c, 34), ey = frame.bottom - dp(c, 34);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1, dp(c, 2f)));
        paint.setColor(withAlpha(gold, 230));
        cv.drawCircle(ex, ey, dp(c, 17), paint);
        paint.setStrokeWidth(Math.max(1, dp(c, 1f)));
        cv.drawCircle(ex, ey, dp(c, 12.5f), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(240, 255, 244, 205));
        cv.drawPath(star(ex, ey, dp(c, 9), 4), paint);
        // daun/gelombang samar kanan bawah
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1, dp(c, 2.2f)));
        paint.setColor(Color.argb(110, 190, 230, 255));
        for (int i = 0; i < 3; i++) {
            Path wave = new Path();
            float wy = frame.bottom - dp(c, 14 + i * 11);
            wave.moveTo(frame.right - dp(c, 150), wy);
            wave.cubicTo(frame.right - dp(c, 100), wy - dp(c, 16),
                    frame.right - dp(c, 60), wy + dp(c, 12),
                    frame.right - dp(c, 16), wy - dp(c, 6));
            cv.drawPath(wave, paint);
        }
    }

    private static Path parallelogram(Rect b, float slant, float r) {
        // parallelogram dengan sudut membulat kecil (approx via quad)
        Path p = new Path();
        float l = b.left, t = b.top, rr = b.right, bt = b.bottom;
        p.moveTo(l + slant + r, t);
        p.lineTo(rr - r, t);
        p.quadTo(rr, t, rr - slant * (r / Math.max(1, b.height())) - r * 0.4f, t + r);
        p.lineTo(rr - slant + r * 0.4f, bt - r);
        p.quadTo(rr - slant, bt, rr - slant - r, bt);
        p.lineTo(l + r, bt);
        p.quadTo(l, bt, l + slant * (r / Math.max(1, b.height())) + r * 0.4f, bt - r);
        p.lineTo(l + slant - r * 0.4f, t + r);
        p.quadTo(l + slant, t, l + slant + r, t);
        p.close();
        return p;
    }

    private static Path clipped(Rect b, float cut) {
        Path p = new Path();
        p.moveTo(b.left + cut, b.top);
        p.lineTo(b.right, b.top);
        p.lineTo(b.right, b.bottom - cut);
        p.lineTo(b.right - cut, b.bottom);
        p.lineTo(b.left, b.bottom);
        p.lineTo(b.left, b.top + cut);
        p.close();
        return p;
    }

    private static Path diagonalCut(Rect b, float slant) {
        Path p = new Path();
        p.moveTo(b.left + slant, b.top);
        p.lineTo(b.right, b.top);
        p.lineTo(b.right - slant, b.bottom);
        p.lineTo(b.left, b.bottom);
        p.close();
        return p;
    }

    private static Path burst(Rect b, int spikes, float inner) {
        Path p = new Path();
        float cx = b.exactCenterX(), cy = b.exactCenterY();
        float rx = b.width() / 2f, ry = b.height() / 2f;
        for (int i = 0; i < spikes * 2; i++) {
            double a = Math.PI * i / spikes - Math.PI / 2;
            float f = (i % 2 == 0) ? 1f : inner;
            float x = cx + (float) Math.cos(a) * rx * f;
            float y = cy + (float) Math.sin(a) * ry * f;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private static Path star(float cx, float cy, float r, int points) {
        Path p = new Path();
        for (int i = 0; i < points * 2; i++) {
            double a = Math.PI * i / points - Math.PI / 2;
            float f = (i % 2 == 0) ? r : r * 0.45f;
            float x = cx + (float) Math.cos(a) * f;
            float y = cy + (float) Math.sin(a) * f;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private static final class ThemedDrawable extends Drawable {
        private final Context ctx;
        private final int kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ThemedDrawable(Context ctx, int kind) {
            this.ctx = ctx;
            this.kind = kind;
        }

        private float dp(float v) {
            return UiTheme.dp(ctx, v);
        }

        @Override
        public void draw(Canvas canvas) {
            try {
                drawThemed(canvas);
            } catch (RuntimeException | OutOfMemoryError e) {
                try {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(238, 242, 250));
                    canvas.drawRect(getBounds(), paint);
                } catch (RuntimeException ignored) {
                }
            }
        }

        private void drawThemed(Canvas canvas) {
            int th = theme(ctx);
            Def d = def(ctx);
            int acc = accent(ctx);
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            boolean primary = kind == KIND_PRIMARY;
            paint.setShader(null);
            if (kind == KIND_DIALOG) {
                // Panel dialog TIDAK transparan: alas solid penuh dulu,
                // dekorasi tema digambar di atasnya. Latar belakang
                // diredupkan window (dim), bukan menembus panel.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(dialogBg(ctx));
                float r = dp(theme(ctx) == WIN95 || theme(ctx) == WIN10 ? 2 : 18);
                canvas.drawRoundRect(new RectF(b), r, r, paint);
                // bingkai tema tipis di tepi
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1, dp(theme(ctx) == BRUTAL ? 3 : 1.4f)));
                paint.setColor(theme(ctx) == BRUTAL
                        ? Color.BLACK : withAlpha(accent(ctx), 200));
                canvas.drawRoundRect(new RectF(b.left + dp(1), b.top + dp(1),
                        b.right - dp(1), b.bottom - dp(1)), r, r, paint);
                return;
            }
            switch (th) {
                case GLASS: drawGlass(canvas, b, d, acc, primary); break;
                case WIN10: drawWin10(canvas, b, d, acc, primary); break;
                case BRUTAL: drawBrutal(canvas, b, d, acc, primary); break;
                case CYBER: drawCyber(canvas, b, d, acc, primary); break;
                case COMIC: drawComic(canvas, b, d, acc, primary); break;
                case FUN: drawFun(canvas, b, d, acc, primary); break;
                case MANGA: drawManga(canvas, b, d, acc, primary); break;
                case WIN95: drawWin95(canvas, b, d, acc, primary); break;
                default: drawArena(canvas, b, d, acc, primary); break;
            }
            paint.setShader(null);
        }

        private void fill(Canvas cv, Path p, int top, int bot) {
            Rect b = getBounds();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, b.top, 0, b.bottom, top, bot,
                    Shader.TileMode.CLAMP));
            cv.drawPath(p, paint);
            paint.setShader(null);
        }

        private void stroke(Canvas cv, Path p, int color, float widthDp) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(widthDp)));
            paint.setColor(color);
            cv.drawPath(p, paint);
        }

        private void shadow(Canvas cv, Path p, float dx, float dy, int alpha) {
            cv.save();
            cv.translate(dp(dx), dp(dy));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(alpha, 30, 40, 70));
            cv.drawPath(p, paint);
            cv.restore();
        }

        // Arena: parallelogram putih, aksen tipis di tepi kiri-bawah
        private void drawArena(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float slant = Math.min(dp(30), b.height() * 0.42f);
            if (kind == KIND_FOOTER) {
                // strip bertingkat: trapezoid lebar di bawah
                Path p = new Path();
                float inset = b.width() * 0.06f;
                p.moveTo(b.left, b.bottom);
                p.lineTo(b.left, b.top + dp(6));
                p.lineTo(b.left + inset, b.top + dp(6));
                p.lineTo(b.left + inset + dp(26), b.top);
                p.lineTo(b.right - inset - dp(26), b.top);
                p.lineTo(b.right - inset, b.top + dp(6));
                p.lineTo(b.right, b.top + dp(6));
                p.lineTo(b.right, b.bottom);
                p.close();
                fill(cv, p, Color.rgb(252, 253, 255), Color.rgb(224, 231, 243));
                stroke(cv, p, withAlpha(Color.WHITE, 230), 1);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(acc);
                float cx = b.exactCenterX();
                Path tick = new Path();
                tick.moveTo(cx - dp(26), b.top + dp(3));
                tick.lineTo(cx, b.top - dp(1));
                tick.lineTo(cx + dp(26), b.top + dp(3));
                tick.lineTo(cx, b.top + dp(6));
                tick.close();
                cv.drawPath(tick, paint);
                return;
            }
            Path p = parallelogram(b, slant, dp(kind == KIND_BRAND ? 8 : 10));
            shadow(cv, p, 0, 3, 42);
            if (primary) {
                // tombol Mulai: putih lebar, teks hitam, aksen di kiri
                fill(cv, p, Color.WHITE, Color.rgb(232, 238, 248));
            } else {
                fill(cv, p, Color.rgb(253, 254, 255), Color.rgb(228, 235, 246));
            }
            stroke(cv, p, Color.rgb(186, 198, 218), 1.1f);
            // garis aksen cyan mengikuti tepi kiri miring, separuh bawah
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(2, dp(3)));
            paint.setColor(acc);
            cv.drawLine(b.left + slant * 0.32f, b.bottom - dp(5),
                    b.left + slant * 0.78f, b.top + b.height() * 0.42f, paint);
            if (kind == KIND_BRAND) {
                // tingkat bawah panel judul + garis hitam tipis ala X Arena
                paint.setColor(withAlpha(Color.rgb(20, 24, 34), 200));
                paint.setStrokeWidth(Math.max(1, dp(1.6f)));
                cv.drawLine(b.left + slant + dp(14), b.bottom - dp(2),
                        b.right - slant - dp(14), b.bottom - dp(2), paint);
            }
        }

        private void drawGlass(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            // Kaca yang benar: translusen ber-tint cukup pekat agar teks
            // kontras, tepi terang tipis, gradasi lembut. TANPA lengkungan
            // arc specular besar melintasi panel.
            float r = Math.min(dp(24), b.height() / 2f);
            RectF rf = new RectF(b);
            Path p = new Path();
            p.addRoundRect(rf, r, r, Path.Direction.CW);
            shadow(cv, p, 0, 4, 56);
            if (primary) {
                fill(cv, p, withAlpha(lighten(acc, 1.12f), 238), withAlpha(acc, 232));
            } else {
                // tint gelap pekat: teks putih tetap >= 4.5:1 di atas latar apa pun
                fill(cv, p, Color.argb(168, 26, 30, 54), Color.argb(146, 16, 20, 42));
            }
            cv.save();
            cv.clipPath(p);
            // gradasi cahaya sangat lembut dari atas, berhenti sebelum tengah
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, b.top, 0, b.top + b.height() * 0.55f,
                    Color.argb(52, 255, 255, 255), Color.argb(0, 255, 255, 255),
                    Shader.TileMode.CLAMP));
            cv.drawRect(b, paint);
            paint.setShader(null);
            cv.restore();
            // tepi kaca: garis terang tipis keliling + sorot atas 1dp
            stroke(cv, p, Color.argb(150, 255, 255, 255), 1f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1, dp(1.2f)));
            paint.setColor(Color.argb(205, 255, 255, 255));
            float inset = r * 0.72f;
            cv.drawLine(b.left + inset, b.top + dp(1.2f), b.right - inset, b.top + dp(1.2f), paint);
        }

        private void drawWin10(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            Path p = new Path();
            p.addRect(new RectF(b), Path.Direction.CW);
            if (primary) {
                fill(cv, p, acc, darken(acc, 0.92f));
            } else if (kind == KIND_BRAND) {
                fill(cv, p, Color.rgb(38, 38, 41), Color.rgb(38, 38, 41));
            } else {
                fill(cv, p, Color.rgb(47, 47, 50), Color.rgb(42, 42, 45));
            }
            stroke(cv, p, Color.rgb(82, 82, 86), 1);
            // garis aksen bawah (ubin Fluent)
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(primary ? withAlpha(Color.WHITE, 220) : acc);
            cv.drawRect(b.left, b.bottom - dp(3), b.right, b.bottom, paint);
        }

        // Neo Brutalism ala aplikasi NFT: kartu putih membulat outline
        // hitam tebal, bayangan offset hitam keras, tombol lime (aksen
        // user menggantikan lime bila dipilih).
        private void drawBrutal(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float off = dp(5);
            float r = Math.min(dp(20), b.height() / 2.4f);
            RectF inner = new RectF(b.left + dp(1.5f), b.top + dp(1.5f),
                    b.right - off - dp(1.5f), b.bottom - off - dp(1.5f));
            Path p = new Path();
            p.addRoundRect(inner, r, r, Path.Direction.CW);
            // bayangan keras offset hitam, tanpa blur
            cv.save();
            cv.translate(off, off);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.BLACK);
            cv.drawPath(p, paint);
            cv.restore();
            if (primary) fill(cv, p, acc, acc);
            else if (kind == KIND_BRAND) fill(cv, p, acc, acc);
            else fill(cv, p, Color.WHITE, Color.WHITE);
            stroke(cv, p, Color.BLACK, 3f);
            if (!primary && kind != KIND_BRAND && b.height() > dp(90)) {
                // doodle sparkle kecil di pojok kanan atas kartu besar
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.BLACK);
                cv.drawPath(star(inner.right - dp(22), inner.top + dp(22), dp(10), 4), paint);
                paint.setColor(acc);
                cv.drawCircle(inner.right - dp(48), inner.top + dp(20), dp(6), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1, dp(1.8f)));
                paint.setColor(Color.BLACK);
                cv.drawCircle(inner.right - dp(48), inner.top + dp(20), dp(6), paint);
            }
        }

        // Cyberpunk Glitch sederhana: panel gelap sudut potong,
        // bingkai neon aksen user, scanline halus. Tanpa ornamen HUD.
        private void drawCyber(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float cut = Math.min(dp(18), b.height() * 0.30f);
            Path p = clipped(b, cut);
            cv.save();
            cv.translate(dp(2.5f), dp(2.5f));
            stroke(cv, p, withAlpha(Color.rgb(255, 0, 200), 150), 1.4f);
            cv.restore();
            if (primary) {
                fill(cv, p, lighten(acc, 1.08f), darken(acc, 0.88f));
            } else {
                fill(cv, p, Color.argb(238, 13, 14, 38), Color.argb(238, 6, 6, 20));
            }
            if (!primary) {
                cv.save();
                cv.clipPath(p);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(20, 0, 229, 255));
                for (float y = b.top; y < b.bottom; y += dp(6)) {
                    cv.drawRect(b.left, y, b.right, y + dp(1.6f), paint);
                }
                cv.restore();
            }
            stroke(cv, p, acc, 1.8f);
        }

        // Comic pop: panel miring tajam bingkai hitam tebal, bayangan
        // aksen + hitam offset, halftone cyan/magenta, bintang sparkle.
        // Tombol utama kuning miring teks hitam; brand hitam label pop.
        private void drawComic(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float slant = Math.min(dp(38), b.height() * 0.52f);
            Path p = diagonalCut(b, slant);
            // sedikit hover/bayangan hitam offset ala kertas komik
            cv.save();
            cv.translate(dp(5), dp(5));
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.rgb(9, 9, 13));
            cv.drawPath(p, paint);
            cv.restore();
            if (primary) fill(cv, p, Color.rgb(255, 230, 0), Color.rgb(255, 205, 0));
            else fill(cv, p, Color.WHITE, Color.rgb(255, 250, 238));
            cv.save();
            cv.clipPath(p);
            // strip label aksen di tepi atas panel besar
            if (!primary && kind != KIND_BRAND && b.height() > dp(90)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(acc);
                Path strip = new Path();
                strip.moveTo(b.left, b.top);
                strip.lineTo(b.right, b.top);
                strip.lineTo(b.right - slant * 0.35f, b.top + dp(14));
                strip.lineTo(b.left + slant * 0.35f, b.top + dp(14));
                strip.close();
                cv.drawPath(strip, paint);
            }
            // halftone pojok kanan bawah + kiri atas
            paint.setStyle(Paint.Style.FILL);
            float step = dp(10);
            paint.setColor(withAlpha(Color.rgb(0, 190, 220), primary ? 90 : 120));
            for (float y = b.bottom - dp(42); y < b.bottom; y += step) {
                for (float x = b.right - dp(110); x < b.right; x += step) {
                    cv.drawCircle(x, y, dp(2.1f), paint);
                }
            }
            paint.setColor(withAlpha(acc, 110));
            for (float y = b.top + dp(8); y < b.top + dp(40); y += step) {
                for (float x = b.left + slant; x < b.left + slant + dp(80); x += step) {
                    cv.drawCircle(x, y, dp(1.9f), paint);
                }
            }
            // sparkle bintang empat
            paint.setColor(primary ? Color.rgb(255, 15, 143) : Color.rgb(255, 205, 0));
            cv.drawPath(star(b.left + slant + dp(16), b.top + dp(17), dp(9), 4), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(1.5f)));
            paint.setColor(Color.rgb(9, 9, 13));
            cv.drawPath(star(b.left + slant + dp(16), b.top + dp(17), dp(9), 4), paint);
            cv.restore();
            stroke(cv, p, Color.rgb(9, 9, 13), 3f);
        }

        private void drawFun(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float r = Math.min(dp(34), b.height() / 2f);
            Path p = new Path();
            p.addRoundRect(new RectF(b), r, r, Path.Direction.CW);
            shadow(cv, p, 0, 4, 46);
            if (primary) {
                fill(cv, p, lighten(acc, 1.18f), acc);
            } else {
                fill(cv, p, Color.WHITE, mix(Color.WHITE, acc, 0.14f));
            }
            stroke(cv, p, primary ? Color.WHITE : mix(acc, Color.WHITE, 0.35f), 3f);
            cv.save();
            cv.clipPath(p);
            // highlight permen
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(120, 255, 255, 255));
            cv.drawOval(new RectF(b.left + dp(12), b.top + dp(5),
                    b.left + b.width() * 0.55f, b.top + dp(20)), paint);
            // sprinkles
            int[] cols = {acc, Color.rgb(255, 216, 102), Color.rgb(120, 220, 255),
                    Color.rgb(150, 235, 160)};
            for (int i = 0; i < 10; i++) {
                float x = b.left + (i * 67 % Math.max(1, b.width()));
                float y = b.top + (i * 41 % Math.max(1, b.height()));
                paint.setColor(withAlpha(cols[i % cols.length], primary ? 150 : 110));
                cv.save();
                cv.translate(x, y);
                cv.rotate(i * 37);
                cv.drawRoundRect(new RectF(-dp(6), -dp(2), dp(6), dp(2)), dp(2), dp(2), paint);
                cv.restore();
            }
            cv.restore();
        }

        private void drawManga(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            // Tema ANIME ala UI Genshin: kartu putih membulat bersih,
            // bayangan lembut, pill biru untuk tombol utama.
            float r = Math.min(dp(22), b.height() / 2.6f);
            RectF rf = new RectF(b);
            Path path = roundPath(rf, r);
            shadow(cv, path, 0, 4, 34);
            if (primary) {
                fill(cv, path, lighten(primaryFill(ctx), 1.12f), primaryFill(ctx));
            } else {
                fill(cv, path, Color.WHITE, Color.rgb(248, 250, 253));
                stroke(cv, path, Color.rgb(214, 222, 233), 1.4f);
            }
        }

        private Path roundPath(RectF rf, float r) {
            Path p = new Path();
            p.addRoundRect(rf, r, r, Path.Direction.CW);
            return p;
        }

        private float jitter(int i, int seed) {
            int h = (int) ((i * 2654435761L + seed * 40503L) >>> 24);
            return ((h % 5) - 2) * dp(0.9f);
        }

        private void drawWin95(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            // bevel timbul klasik: luar putih/hitam, dalam terang/abu gelap
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(192, 192, 192));
            cv.drawRect(b, paint);
            if (kind == KIND_BRAND) {
                // title bar biru navy
                paint.setColor(Color.rgb(0, 0, 128));
                cv.drawRect(b.left + dp(3), b.top + dp(3), b.right - dp(3),
                        b.bottom - dp(3), paint);
            }
            float w = Math.max(1, dp(1.6f));
            // tepi luar
            paint.setColor(Color.WHITE);
            cv.drawRect(b.left, b.top, b.right, b.top + w, paint);
            cv.drawRect(b.left, b.top, b.left + w, b.bottom, paint);
            paint.setColor(Color.BLACK);
            cv.drawRect(b.left, b.bottom - w, b.right, b.bottom, paint);
            cv.drawRect(b.right - w, b.top, b.right, b.bottom, paint);
            // tepi dalam
            paint.setColor(Color.rgb(223, 223, 223));
            cv.drawRect(b.left + w, b.top + w, b.right - w, b.top + w * 2, paint);
            cv.drawRect(b.left + w, b.top + w, b.left + w * 2, b.bottom - w, paint);
            paint.setColor(Color.rgb(128, 128, 128));
            cv.drawRect(b.left + w, b.bottom - w * 2, b.right - w, b.bottom - w, paint);
            cv.drawRect(b.right - w * 2, b.top + w, b.right - w, b.bottom - w, paint);
            if (primary) {
                // tombol default: bingkai hitam ekstra
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(w);
                paint.setColor(Color.BLACK);
                cv.drawRect(b.left + w * 2.6f, b.top + w * 2.6f,
                        b.right - w * 2.6f, b.bottom - w * 2.6f, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            paint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ------------------------------------------------------------ background

    private static final class BgDrawable extends Drawable {
        private final Context ctx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BgDrawable(Context ctx) {
            this.ctx = ctx;
        }

        private float dp(float v) {
            return UiTheme.dp(ctx, v);
        }

        private boolean port(Rect b) {
            return b.height() > b.width();
        }

        @Override
        public void draw(Canvas cv) {
            try {
                drawBg(cv);
            } catch (RuntimeException | OutOfMemoryError e) {
                try {
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(232, 238, 248));
                    cv.drawRect(getBounds(), paint);
                } catch (RuntimeException ignored) {
                }
            }
        }

        private void drawBg(Canvas cv) {
            int th = theme(ctx);
            Def d = def(ctx);
            int acc = accent(ctx);
            Rect b = getBounds();
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            switch (th) {
                case GLASS: bgGlass(cv, b, d, acc); break;
                case WIN10: bgWin10(cv, b, d, acc); break;
                case BRUTAL: bgBrutal(cv, b, d, acc); break;
                case CYBER: bgCyber(cv, b, d, acc); break;
                case COMIC: bgComic(cv, b, d, acc); break;
                case FUN: bgFun(cv, b, d, acc); break;
                case MANGA: bgManga(cv, b, d, acc); break;
                case WIN95: bgWin95(cv, b, d, acc); break;
                default: bgArena(cv, b, d, acc); break;
            }
            paint.setShader(null);
        }

        private void gradient(Canvas cv, Rect b, int top, int bot) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, b.top, b.width() * 0.4f, b.bottom,
                    top, bot, Shader.TileMode.CLAMP));
            cv.drawRect(b, paint);
            paint.setShader(null);
        }

        // Arena: perak terang, berkas cahaya diagonal, lantai titik perspektif
        private void bgArena(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(238, 242, 250), Color.rgb(198, 208, 228));
            // berkas cahaya diagonal lembut
            for (int i = 0; i < 7; i++) {
                float slant = b.height() * (port(b) ? 0.30f : 0.62f);
                float x = b.width() * (i / 6f) - slant * 0.56f;
                float w = dp(46 + (i % 3) * 38);
                Path p = new Path();
                p.moveTo(x, b.bottom);
                p.lineTo(x + w, b.bottom);
                p.lineTo(x + w + slant, b.top);
                p.lineTo(x + slant, b.top);
                p.close();
                paint.setShader(new LinearGradient(x, 0, x + w + slant, 0,
                        Color.argb(0, 255, 255, 255), Color.argb(0, 255, 255, 255),
                        Shader.TileMode.CLAMP));
                // pita terang dengan tepi memudar: gambar 3 lapis alpha
                paint.setShader(null);
                paint.setColor(Color.argb(20, 255, 255, 255));
                cv.drawPath(p, paint);
                paint.setColor(Color.argb(32, 255, 255, 255));
                cv.save();
                cv.translate(w * 0.22f, 0);
                cv.scale(0.56f, 1f, x, 0);
                cv.drawPath(p, paint);
                cv.restore();
            }
            // lantai perspektif: titik-titik halus makin rapat ke horizon
            float horizon = b.height() * (port(b) ? 0.80f : 0.66f);
            paint.setColor(Color.argb(52, 255, 255, 255));
            for (int row = 0; row < 9; row++) {
                float t = row / 8f;
                float y = horizon + (b.bottom - horizon) * t * t;
                float step = dp(26) + t * dp(64);
                float r = dp(0.9f) + t * dp(1.6f);
                for (float x = step / 2; x < b.width(); x += step) {
                    cv.drawCircle(x, y, r, paint);
                }
            }
            // cahaya horizon
            paint.setShader(new LinearGradient(0, horizon - dp(30), 0, horizon + dp(30),
                    Color.argb(0, 255, 255, 255), Color.argb(0, 255, 255, 255),
                    Shader.TileMode.CLAMP));
            paint.setShader(null);
            paint.setColor(Color.argb(60, 255, 255, 255));
            cv.drawRect(b.left, horizon - dp(1), b.right, horizon + dp(1), paint);
        }

        private void bgGlass(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(22, 24, 48), Color.rgb(8, 10, 22));
            // blob warna lembut di belakang kaca
            float br = Math.min(b.width(), b.height());
            if (port(b)) {
                blob(cv, b.width() * 0.22f, b.height() * 0.14f, br * 0.55f, acc, 120);
                blob(cv, b.width() * 0.85f, b.height() * 0.52f, br * 0.6f,
                        Color.rgb(140, 90, 255), 110);
                blob(cv, b.width() * 0.3f, b.height() * 0.9f, br * 0.5f,
                        Color.rgb(60, 200, 255), 90);
            } else {
                blob(cv, b.width() * 0.18f, b.height() * 0.22f, b.width() * 0.34f, acc, 120);
                blob(cv, b.width() * 0.85f, b.height() * 0.78f, b.width() * 0.38f,
                        Color.rgb(140, 90, 255), 110);
                blob(cv, b.width() * 0.68f, b.height() * 0.12f, b.width() * 0.24f,
                        Color.rgb(60, 200, 255), 90);
            }
            // sheen diagonal
            Path p = new Path();
            p.moveTo(b.width() * 0.1f, b.bottom);
            p.lineTo(b.width() * 0.42f, b.bottom);
            p.lineTo(b.width() * 0.86f, b.top);
            p.lineTo(b.width() * 0.6f, b.top);
            p.close();
            paint.setColor(Color.argb(26, 255, 255, 255));
            cv.drawPath(p, paint);
        }

        private void blob(Canvas cv, float cx, float cy, float r, int color, int alpha) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(cx, cy, r,
                    withAlpha(color, alpha), withAlpha(color, 0), Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, r, paint);
            paint.setShader(null);
        }

        private void bgWin10(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(36, 36, 38), Color.rgb(24, 24, 26));
            if (port(b)) {
                int[] tileCols = {acc, Color.rgb(0, 120, 215), Color.rgb(16, 124, 16)};
                for (int i = 0; i < 3; i++) {
                    float ty = b.height() * (0.08f + i * 0.31f);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(withAlpha(tileCols[i], 46));
                    cv.drawRect(b.width() * 0.06f, ty, b.width() * 0.94f,
                            ty + b.height() * 0.26f, paint);
                    paint.setColor(withAlpha(tileCols[i], 150));
                    cv.drawRect(b.width() * 0.06f, ty + b.height() * 0.26f - dp(3),
                            b.width() * 0.94f, ty + b.height() * 0.26f, paint);
                }
            }
            blob(cv, b.width() * 0.9f, b.height() * 0.05f, b.width() * 0.4f, acc, 56);
            // noise acrylic halus
            paint.setColor(Color.argb(18, 255, 255, 255));
            float step = dp(7);
            for (float y = step; y < b.height(); y += step) {
                for (float x = step; x < b.width(); x += step) {
                    if (((int) (x / step) * 31 + (int) (y / step) * 17) % 3 == 0) {
                        cv.drawRect(x, y, x + 1.4f, y + 1.4f, paint);
                    }
                }
            }
        }

        private void bgBrutal(Canvas cv, Rect b, Def d, int acc) {
            // Latar SVG neo-brutalism (assets/brutal-bg-*.svg): lime
            // terang + doodle bintang/hati/coreta, di-cache bitmap.
            SvgBg svg = SvgBg.load(ctx, port(b)
                    ? "brutal-bg-portrait.svg" : "brutal-bg-landscape.svg");
            if (svg != null) {
                svg.draw(cv, b);
                return;
            }
            // Fallback bila asset gagal: lime + doodle programatik.
            gradient(cv, b, Color.rgb(205, 246, 45), Color.rgb(190, 235, 10));
            paint.setColor(Color.argb(40, 0, 0, 0));
            float step = dp(24);
            for (float y = step / 2; y < b.height() * 0.4f; y += step) {
                for (float x = step / 2; x < b.width() * 0.4f; x += step) {
                    cv.drawCircle(x, y, dp(2.4f), paint);
                }
            }
            stickerStar(cv, b.width() * 0.08f, b.height() * 0.14f, dp(26), Color.WHITE);
            heart(cv, b.width() * 0.92f, b.height() * 0.16f, dp(30), Color.WHITE);
            stickerStar(cv, b.width() * 0.9f, b.height() * 0.86f, dp(22), acc);
            heart(cv, b.width() * 0.1f, b.height() * 0.84f, dp(22), Color.WHITE);
        }

        private void bgCyber(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(10, 8, 30), Color.rgb(4, 4, 14));
            // grid perspektif lantai
            float horizon = b.height() * (port(b) ? 0.74f : 0.62f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f);
            paint.setColor(withAlpha(acc, 66));
            for (int i = -8; i <= 8; i++) {
                cv.drawLine(b.exactCenterX() + i * dp(30), horizon,
                        b.exactCenterX() + i * dp(150), b.bottom, paint);
            }
            for (int row = 0; row < 7; row++) {
                float t = row / 6f;
                float y = horizon + (b.bottom - horizon) * t * t;
                cv.drawLine(b.left, y, b.right, y, paint);
            }
            // grid dinding atas samar
            paint.setColor(withAlpha(acc, 30));
            float step = dp(46);
            for (float x = 0; x < b.width(); x += step) cv.drawLine(x, 0, x, horizon, paint);
            for (float y = 0; y < horizon; y += step) cv.drawLine(0, y, b.width(), y, paint);
            // scanline + bar glitch
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(30, 0, 0, 0));
            for (float y = 0; y < b.height(); y += dp(6)) {
                cv.drawRect(b.left, y, b.right, y + dp(2.4f), paint);
            }
            paint.setColor(withAlpha(Color.rgb(255, 0, 200), 90));
            cv.drawRect(0, b.height() * 0.2f, b.width() * 0.46f, b.height() * 0.2f + dp(3), paint);
            cv.drawRect(b.width() * 0.6f, b.height() * 0.2f + dp(7), b.width() * 0.78f,
                    b.height() * 0.2f + dp(9), paint);
            paint.setColor(withAlpha(acc, 100));
            cv.drawRect(b.width() * 0.52f, b.height() * 0.8f, b.width(), b.height() * 0.8f + dp(3), paint);
            blob(cv, b.width() * 0.5f, horizon, b.width() * 0.4f, acc, 52);
        }

        private void bgComic(Canvas cv, Rect b, Def d, int acc) {
            // Latar SVG pop (assets/comic-bg-*.svg) di-cache bitmap
            // oleh SvgBg; aksen user tampil di panel/badge/tombol.
            SvgBg svg = SvgBg.load(ctx, port(b)
                    ? "comic-bg-portrait.svg" : "comic-bg-landscape.svg");
            if (svg != null) {
                svg.draw(cv, b);
                return;
            }
            // Fallback bila asset gagal: kertas putih + blok pop miring.
            gradient(cv, b, Color.rgb(255, 252, 244), Color.rgb(255, 244, 224));
            Path wedge = new Path();
            wedge.moveTo(b.width() * 0.55f, b.top);
            wedge.lineTo(b.right, b.top);
            wedge.lineTo(b.right, b.height() * 0.55f);
            wedge.lineTo(b.width() * 0.35f, b.bottom);
            wedge.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(0, 229, 255));
            cv.drawPath(wedge, paint);
            Path wedge2 = new Path();
            wedge2.moveTo(b.left, b.height() * 0.72f);
            wedge2.lineTo(b.width() * 0.62f, b.height() * 0.58f);
            wedge2.lineTo(b.right, b.bottom);
            wedge2.lineTo(b.left, b.bottom);
            wedge2.close();
            paint.setColor(Color.rgb(255, 230, 0));
            cv.drawPath(wedge2, paint);
            paint.setColor(Color.argb(90, 9, 9, 13));
            float step = dp(20);
            for (float y = step / 2; y < b.height() * 0.4f; y += step) {
                for (float x = step / 2; x < b.width() * 0.45f; x += step) {
                    cv.drawCircle(x, y, dp(2.6f), paint);
                }
            }
            paint.setColor(Color.rgb(255, 205, 0));
            cv.drawPath(star(b.width() * 0.82f, b.height() * 0.2f, dp(22), 4), paint);
            paint.setColor(acc);
            cv.drawPath(star(b.width() * 0.16f, b.height() * 0.82f, dp(16), 4), paint);
        }

        private void bgFun(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(255, 238, 250), Color.rgb(226, 242, 255));
            int[] cols = {acc, Color.rgb(255, 216, 102), Color.rgb(120, 220, 255),
                    Color.rgb(150, 235, 160), Color.rgb(190, 160, 255)};
            // gelembung
            for (int i = 0; i < 14; i++) {
                float x = (i * 173 % 100) / 100f * b.width();
                float y = (i * 269 % 100) / 100f * b.height();
                float r = dp(16 + (i % 4) * 14);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(withAlpha(cols[i % cols.length], 52));
                cv.drawCircle(x, y, r, paint);
                paint.setColor(Color.argb(110, 255, 255, 255));
                cv.drawCircle(x - r * 0.32f, y - r * 0.32f, r * 0.24f, paint);
            }
            // confetti + bintang
            for (int i = 0; i < (port(b) ? 44 : 26); i++) {
                float x = (i * 211 % 100) / 100f * b.width();
                float y = (i * 157 % 100) / 100f * b.height();
                paint.setColor(withAlpha(cols[i % cols.length], 170));
                if (i % 3 == 0) {
                    cv.drawPath(star(x, y, dp(9), 5), paint);
                } else {
                    cv.save();
                    cv.translate(x, y);
                    cv.rotate(i * 41);
                    cv.drawRoundRect(new RectF(-dp(9), -dp(3), dp(9), dp(3)),
                            dp(3), dp(3), paint);
                    cv.restore();
                }
            }
        }

        private void bgManga(Canvas cv, Rect b, Def d, int acc) {
            // Tema ANIME: latar SVG khusus (assets/anime-bg-*.svg),
            // varian portrait/landscape mengikuti orientasi layar.
            SvgBg svg = SvgBg.load(ctx, port(b)
                    ? "anime-bg-portrait.svg" : "anime-bg-landscape.svg");
            if (svg != null) {
                svg.draw(cv, b);
                return;
            }
            // Fallback bila asset gagal dibaca: abu terang + ornamen samar.
            gradient(cv, b, Color.rgb(243, 244, 247), Color.rgb(232, 235, 240));
            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 10; i++) {
                float x = (i * 197 % 100) / 100f * b.width();
                float y = (i * 149 % 100) / 100f * b.height();
                paint.setStrokeWidth(dp(14 + (i % 3) * 10));
                paint.setColor(Color.argb(52, 190, 198, 212));
                cv.drawCircle(x, y, dp(70 + (i % 4) * 46), paint);
            }
        }

        private void stickerStar(Canvas cv, float cx, float cy, float r, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            cv.drawPath(star(cx, cy, r, 5), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.2f));
            paint.setColor(Color.BLACK);
            cv.drawPath(star(cx, cy, r, 5), paint);
        }

        private void heart(Canvas cv, float cx, float cy, float r, int color) {
            Path p = new Path();
            p.moveTo(cx, cy + r * 0.85f);
            p.cubicTo(cx - r * 1.5f, cy - r * 0.1f, cx - r * 0.72f, cy - r * 1.05f,
                    cx, cy - r * 0.32f);
            p.cubicTo(cx + r * 0.72f, cy - r * 1.05f, cx + r * 1.5f, cy - r * 0.1f,
                    cx, cy + r * 0.85f);
            p.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            cv.drawPath(p, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.2f));
            paint.setColor(Color.BLACK);
            cv.drawPath(p, paint);
        }

        private void bolt(Canvas cv, float cx, float cy, float h, int color) {
            Path p = new Path();
            p.moveTo(cx + h * 0.18f, cy - h / 2);
            p.lineTo(cx - h * 0.34f, cy + h * 0.08f);
            p.lineTo(cx - h * 0.02f, cy + h * 0.08f);
            p.lineTo(cx - h * 0.18f, cy + h / 2);
            p.lineTo(cx + h * 0.34f, cy - h * 0.08f);
            p.lineTo(cx + h * 0.02f, cy - h * 0.08f);
            p.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            cv.drawPath(p, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.2f));
            paint.setColor(Color.BLACK);
            cv.drawPath(p, paint);
        }

        private void bgWin95(Canvas cv, Rect b, Def d, int acc) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(0, 128, 128));
            cv.drawRect(b, paint);
            if (port(b)) {
                for (int i = 0; i < 3; i++) {
                    float wx = b.width() * (0.08f + i * 0.05f);
                    float wy = b.height() * (0.06f + i * 0.32f);
                    float ww = b.width() * 0.84f, wh = b.height() * 0.27f;
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(192, 192, 192));
                    cv.drawRect(wx, wy, wx + ww, wy + wh, paint);
                    paint.setColor(Color.rgb(0, 0, 128));
                    cv.drawRect(wx + dp(3), wy + dp(3), wx + ww - dp(3), wy + dp(24), paint);
                    paint.setColor(Color.WHITE);
                    cv.drawRect(wx, wy, wx + ww, wy + dp(2), paint);
                    cv.drawRect(wx, wy, wx + dp(2), wy + wh, paint);
                    paint.setColor(Color.BLACK);
                    cv.drawRect(wx, wy + wh - dp(2), wx + ww, wy + wh, paint);
                    cv.drawRect(wx + ww - dp(2), wy, wx + ww, wy + wh, paint);
                }
            }
            // dither halus khas desktop lama
            paint.setColor(Color.argb(26, 0, 0, 0));
            float step = dp(6);
            for (float y = 0; y < b.height(); y += step) {
                for (float x = ((int) (y / step) % 2) * step / 2; x < b.width(); x += step) {
                    cv.drawRect(x, y, x + dp(1.6f), y + dp(1.6f), paint);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            paint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }


    // ------------------------------------------------------------ font gambar

    /**
     * Judul/heading digambar Canvas (bukan TextView polos): outline,
     * bayangan offset, gradasi, skew, dan ornamen khas tema, supaya
     * vibes font-nya terasa seperti gambar. Anime memakai serif display
     * elegan ala Genshin (typeface sistem, bukan font berhak cipta).
     */
    static final class DisplayText extends View {
        private String text;
        private final float sp;
        private int color;
        private final boolean bold, shout;
        private boolean center = true;
        private boolean ornament;
        private boolean graffiti;
        private int maxLines = 2;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private java.util.List<String> lines = new java.util.ArrayList<>();

        DisplayText(Context c, String text, float sp, int color, boolean bold,
                boolean shout) {
            super(c);
            this.text = text == null ? "" : text;
            this.sp = sp;
            this.color = color;
            this.bold = bold;
            this.shout = shout;
            setupPaint();
        }

        private void setupPaint() {
            Context c = getContext();
            paint.setTypeface(typeface(c, bold));
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                    sp, c.getResources().getDisplayMetrics()));
            int th = theme(c);
            if (th == COMIC) paint.setTextSkewX(-0.22f);
            else if (th == ARENA) paint.setTextSkewX(-0.12f);
            else if (th == MANGA) paint.setTextSkewX(-0.04f);
            if (th == CYBER || th == BRUTAL) paint.setLetterSpacing(0.06f);
            else if (th == ARENA) paint.setLetterSpacing(0.04f);
            else if (th == MANGA) paint.setLetterSpacing(0.02f);
        }

        void setText(String t) {
            text = t == null ? "" : t;
            requestLayout();
            invalidate();
        }

        String getText() {
            return text;
        }

        void setTextColor(int col) {
            color = col;
            invalidate();
        }

        void setCenter(boolean v) {
            center = v;
            invalidate();
        }

        /** Judul grafiti: miring tajam, outline hitam tebal, bayangan neon. */
        void setGraffiti(boolean v) {
            graffiti = v;
            if (v) paint.setTextSkewX(-0.34f);
            requestLayout();
            invalidate();
        }

        void setOrnament(boolean v) {
            ornament = v;
            requestLayout();
            invalidate();
        }

        void setMaxLines(int v) {
            maxLines = Math.max(1, v);
            requestLayout();
        }

        private String label() {
            int th = theme(getContext());
            return (shout && (th == BRUTAL || th == CYBER || th == COMIC))
                    ? text.toUpperCase() : text;
        }

        private float lineH() {
            Paint.FontMetrics fm = paint.getFontMetrics();
            return (fm.descent - fm.ascent) * 1.08f;
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int avail = MeasureSpec.getSize(wSpec)
                    - getPaddingLeft() - getPaddingRight();
            if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED || avail <= 0) {
                avail = Math.round(paint.measureText(label())) + dp(getContext(), 16);
            }
            lines = wrap(label(), avail);
            float widest = 0;
            for (String l : lines) widest = Math.max(widest, paint.measureText(l));
            int w = Math.round(widest) + getPaddingLeft() + getPaddingRight()
                    + dp(getContext(), ornament ? 34 : 10);
            if (MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY) {
                w = MeasureSpec.getSize(wSpec);
            } else if (MeasureSpec.getMode(wSpec) == MeasureSpec.AT_MOST) {
                w = Math.min(w, MeasureSpec.getSize(wSpec));
            }
            int h = Math.round(lineH() * lines.size())
                    + getPaddingTop() + getPaddingBottom() + dp(getContext(), 6);
            setMeasuredDimension(w, h);
        }

        private java.util.List<String> wrap(String t, int avail) {
            avail = Math.max(avail, dp(getContext(), 24));
            java.util.List<String> out = new java.util.ArrayList<>();
            if (t.isEmpty()) {
                out.add("");
                return out;
            }
            String[] words = t.split(" ");
            String cur = "";
            for (String word : words) {
                String trial = cur.isEmpty() ? word : cur + " " + word;
                if (paint.measureText(trial) <= avail || cur.isEmpty()) {
                    cur = trial;
                } else {
                    out.add(cur);
                    cur = word;
                    if (out.size() >= maxLines) break;
                }
            }
            if (out.size() < maxLines && !cur.isEmpty()) out.add(cur);
            if (out.size() > maxLines) out = out.subList(0, maxLines);
            // elipsis baris terakhir bila teks kepotong
            String joined = String.join(" ", out);
            if (joined.length() < t.length() && !out.isEmpty()) {
                String last = out.get(out.size() - 1);
                while (!last.isEmpty() && paint.measureText(last + "…") > avail) {
                    last = last.substring(0, last.length() - 1);
                }
                out.set(out.size() - 1, last + "…");
            }
            return out;
        }

        @Override
        protected void onDraw(Canvas cv) {
            Context c = getContext();
            int th = theme(c);
            int acc = accent(c);
            if (lines.isEmpty()) lines = wrap(label(), getWidth());
            float lh = lineH();
            float y = getPaddingTop() - paint.getFontMetrics().ascent
                    + dp(c, 3);
            for (String line : lines) {
                float tw = paint.measureText(line);
                float x = center ? (getWidth() - tw) / 2f : getPaddingLeft();
                if (graffiti) {
                    cv.save();
                    cv.rotate(-3.5f, x, y);
                    drawStyled(cv, line, x, y, th, acc);
                    // coretan garis bawah grafiti
                    paint.setStyle(Paint.Style.FILL);
                    paint.setShader(null);
                    paint.setColor(Color.rgb(255, 15, 143));
                    float uy = y + dp(c, 5);
                    Path slash = new Path();
                    slash.moveTo(x, uy);
                    slash.lineTo(x + tw * 0.92f, uy - dp(c, 4));
                    slash.lineTo(x + tw, uy + dp(c, 3));
                    slash.lineTo(x + dp(c, 8), uy + dp(c, 7));
                    slash.close();
                    cv.drawPath(slash, paint);
                    cv.restore();
                } else {
                    drawStyled(cv, line, x, y, th, acc);
                }
                y += lh;
            }
            if (ornament && th == MANGA) {
                // bintang empat emas ala Genshin mengapit judul
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor(Color.rgb(216, 184, 110));
                float cy = getHeight() / 2f;
                cv.drawPath(star(dp(c, 12), cy, dp(c, 8), 4), paint);
                cv.drawPath(star(getWidth() - dp(c, 12), cy, dp(c, 8), 4), paint);
            }
        }

        private void drawStyled(Canvas cv, String line, float x, float y,
                int th, int acc) {
            Context c = getContext();
            float u = dp(c, 1);
            // lapisan bayangan/offset khas tema
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            switch (th) {
                case ARENA:
                    paint.setColor(withAlpha(acc, 190));
                    cv.drawText(line, x + 2.2f * u, y + 1.4f * u, paint);
                    break;
                case CYBER:
                    paint.setColor(Color.argb(190, 255, 0, 200));
                    cv.drawText(line, x + 2.4f * u, y, paint);
                    paint.setColor(withAlpha(acc, 170));
                    cv.drawText(line, x - 2.4f * u, y, paint);
                    break;
                case COMIC:
                    paint.setColor(Color.rgb(0, 229, 255));
                    cv.drawText(line, x + 3.2f * u, y + 1.2f * u, paint);
                    paint.setColor(acc);
                    cv.drawText(line, x - 2.2f * u, y + 3 * u, paint);
                    break;
                case BRUTAL:
                    paint.setColor(Color.BLACK);
                    cv.drawText(line, x + 3 * u, y + 3 * u, paint);
                    break;
                case FUN:
                    paint.setColor(withAlpha(acc, 170));
                    cv.drawText(line, x, y + 3 * u, paint);
                    break;
                case MANGA:
                    paint.setColor(Color.argb(150, 10, 26, 72));
                    cv.drawText(line, x, y + 2.4f * u, paint);
                    break;
                case GLASS:
                    paint.setColor(Color.argb(120, 0, 0, 0));
                    cv.drawText(line, x, y + 2 * u, paint);
                    break;
                default:
                    break;
            }
            // outline
            if (th == COMIC || th == BRUTAL || th == FUN
                    || (th == MANGA && lum(color) > 150)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeWidth(Math.max(1, sp * (graffiti ? 0.16f : 0.09f) * u));
                paint.setColor(th == FUN ? Color.WHITE
                        : th == MANGA ? Color.argb(170, 16, 36, 84) : Color.BLACK);
                cv.drawText(line, x, y, paint);
            }
            // isi: gradasi vertikal
            paint.setStyle(Paint.Style.FILL);
            int top = lighten(color, 1.16f);
            int bot = th == MANGA && color == Color.WHITE
                    ? Color.rgb(232, 222, 196) : darken(color, 0.88f);
            paint.setShader(new LinearGradient(0, y - sp * u, 0, y + sp * 0.3f * u,
                    top, bot, Shader.TileMode.CLAMP));
            cv.drawText(line, x, y, paint);
            paint.setShader(null);
        }
    }

    // ------------------------------------------------------------ badge profil

    /**
     * Badge profil ala nameplate: emblem lingkaran berisi foto di kiri +
     * pita nameplate meruncing ke kanan berisi nickname, ornamen kecil di
     * atas emblem. Bentuk/ornamen menyesuaikan tema, bukan pedang.
     */
    static View profileBadge(Context c, Bitmap photo, String nickname, float scale) {
        return new BadgeView(c, photo, nickname, scale);
    }

    static final class BadgeView extends View {
        private final Bitmap photo;
        private final String name;
        private final float scale;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BadgeView(Context c, Bitmap photo, String nickname, float scale) {
            super(c);
            this.photo = photo;
            this.name = (nickname == null || nickname.trim().isEmpty())
                    ? "PLAYER" : nickname.trim();
            this.scale = scale;
            textPaint.setTypeface(typeface(c, true));
            textPaint.setTextSize(UiTheme.dp(c, 14 * scale));
            if (theme(c) == CYBER || theme(c) == BRUTAL) textPaint.setLetterSpacing(0.05f);
            if (theme(c) == COMIC) textPaint.setTextSkewX(-0.18f);
        }

        private float dp(float v) {
            return UiTheme.dp(getContext(), v);
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            float tw = textPaint.measureText(name.toUpperCase());
            int h = Math.round(dp(46 * scale));
            int w = Math.round(h + tw + dp(46 * scale));
            setMeasuredDimension(w, h + Math.round(dp(8 * scale)));
        }

        @Override
        protected void onDraw(Canvas cv) {
            Context c = getContext();
            int th = theme(c);
            int acc = accent(c);
            Def d = def(c);
            float h = dp(46 * scale);
            float top = dp(8 * scale);
            float cy = top + h / 2f;
            float emblemR = h / 2f;
            float cx = emblemR + dp(2 * scale);
            float plateL = cx + emblemR * 0.35f;
            float plateR = getWidth() - dp(2 * scale);
            float plateT = top + h * 0.14f;
            float plateB = top + h * 0.86f;

            // warna pita per tema
            int plateTop, plateBot, plateText, plateEdge;
            switch (th) {
                case GLASS:
                    plateTop = Color.argb(120, 40, 48, 80);
                    plateBot = Color.argb(90, 24, 28, 52);
                    plateText = Color.WHITE;
                    plateEdge = Color.argb(200, 255, 255, 255);
                    break;
                case WIN10:
                    plateTop = Color.rgb(44, 44, 47);
                    plateBot = Color.rgb(38, 38, 41);
                    plateText = Color.WHITE;
                    plateEdge = acc;
                    break;
                case BRUTAL: // pita putih outline hitam, emblem lime
                    plateTop = plateBot = Color.WHITE;
                    plateText = Color.BLACK;
                    plateEdge = Color.BLACK;
                    break;
                case CYBER:
                    plateTop = Color.rgb(14, 16, 44);
                    plateBot = Color.rgb(8, 8, 28);
                    plateText = Color.rgb(232, 252, 255);
                    plateEdge = acc;
                    break;
                case COMIC: // label kuning miring bingkai hitam
                    plateTop = Color.rgb(255, 230, 0);
                    plateBot = Color.rgb(255, 205, 0);
                    plateText = Color.rgb(9, 9, 13);
                    plateEdge = Color.rgb(9, 9, 13);
                    break;
                case FUN:
                    plateTop = Color.WHITE;
                    plateBot = mix(Color.WHITE, acc, 0.22f);
                    plateText = d.text;
                    plateEdge = mix(acc, Color.WHITE, 0.3f);
                    break;
                case MANGA:
                    plateTop = Color.WHITE;
                    plateBot = Color.rgb(246, 249, 253);
                    plateText = Color.rgb(38, 48, 66);
                    plateEdge = acc;
                    break;
                case WIN95:
                    plateTop = plateBot = Color.rgb(192, 192, 192);
                    plateText = Color.BLACK;
                    plateEdge = Color.WHITE;
                    break;
                default: // Arena perak-cyan
                    plateTop = Color.rgb(253, 254, 255);
                    plateBot = Color.rgb(226, 234, 246);
                    plateText = Color.rgb(20, 26, 38);
                    plateEdge = acc;
                    break;
            }

            // pita nameplate meruncing ke kanan
            Path plate = new Path();
            float tip = (plateB - plateT) * 0.55f;
            if (th == WIN10 || th == WIN95) {
                plate.addRect(plateL, plateT, plateR, plateB, Path.Direction.CW);
            } else if (th == GLASS || th == FUN) {
                plate.moveTo(plateL, plateT);
                plate.lineTo(plateR - tip, plateT);
                plate.quadTo(plateR, cy, plateR - tip, plateB);
                plate.lineTo(plateL, plateB);
                plate.close();
            } else {
                plate.moveTo(plateL, plateT);
                plate.lineTo(plateR - tip, plateT);
                plate.lineTo(plateR, cy);
                plate.lineTo(plateR - tip, plateB);
                plate.lineTo(plateL, plateB);
                plate.close();
            }
            if (th == BRUTAL || th == COMIC) {
                cv.save();
                cv.translate(dp(3 * scale), dp(3 * scale));
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor(Color.BLACK);
                cv.drawPath(plate, paint);
                cv.restore();
            } else if (th == ARENA || th == GLASS || th == FUN || th == MANGA) {
                cv.save();
                cv.translate(0, dp(2.5f * scale));
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor(Color.argb(52, 30, 40, 70));
                cv.drawPath(plate, paint);
                cv.restore();
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, plateT, 0, plateB,
                    plateTop, plateBot, Shader.TileMode.CLAMP));
            cv.drawPath(plate, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(th == BRUTAL ? 2.6f : 1.6f) * scale));
            paint.setColor(plateEdge);
            cv.drawPath(plate, paint);
            if (th == ARENA) {
                // garis aksen cyan di bawah pita
                paint.setStrokeWidth(Math.max(2, dp(2.6f * scale)));
                paint.setColor(acc);
                cv.drawLine(plateL + dp(10 * scale), plateB - dp(2 * scale),
                        plateR - tip - dp(6 * scale), plateB - dp(2 * scale), paint);
            }
            if (th == WIN95) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.rgb(128, 128, 128));
                cv.drawRect(plateL, plateB - dp(2 * scale), plateR, plateB, paint);
                cv.drawRect(plateR - dp(2 * scale), plateT, plateR, plateB, paint);
            }

            // emblem: lingkaran (hexagon cyber, kotak bevel win95, burst manga)
            Path emblem = new Path();
            if (th == CYBER) {
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 3 * i - Math.PI / 2;
                    float x = cx + (float) Math.cos(a) * emblemR;
                    float y = cy + (float) Math.sin(a) * emblemR;
                    if (i == 0) emblem.moveTo(x, y);
                    else emblem.lineTo(x, y);
                }
                emblem.close();
            } else if (th == WIN95 || th == WIN10) {
                emblem.addRect(cx - emblemR, cy - emblemR, cx + emblemR, cy + emblemR,
                        Path.Direction.CW);
            } else {
                emblem.addCircle(cx, cy, emblemR, Path.Direction.CW);
            }
            // ring emblem
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, cy - emblemR, 0, cy + emblemR,
                    lighten(acc, 1.15f), darken(acc, 0.8f), Shader.TileMode.CLAMP));
            if (th == WIN95) {
                paint.setShader(null);
                paint.setColor(Color.rgb(192, 192, 192));
            } else if (th == COMIC) {
                paint.setShader(null);
                paint.setColor(Color.rgb(9, 9, 13));
            } else if (th == ARENA) {
                paint.setShader(new LinearGradient(0, cy - emblemR, 0, cy + emblemR,
                        Color.WHITE, Color.rgb(205, 218, 236), Shader.TileMode.CLAMP));
            }
            cv.drawPath(emblem, paint);
            paint.setShader(null);

            // foto di dalam emblem
            float innerR = emblemR - dp(3.4f * scale);
            cv.save();
            Path clip = new Path();
            if (th == WIN95 || th == WIN10) {
                clip.addRect(cx - innerR, cy - innerR, cx + innerR, cy + innerR,
                        Path.Direction.CW);
            } else {
                clip.addCircle(cx, cy, innerR, Path.Direction.CW);
            }
            cv.clipPath(clip);
            if (photo != null) {
                Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                float s = Math.max(innerR * 2 / photo.getWidth(),
                        innerR * 2 / photo.getHeight());
                Matrix m = new Matrix();
                m.setScale(s, s);
                m.postTranslate(cx - photo.getWidth() * s / 2f,
                        cy - photo.getHeight() * s / 2f);
                cv.drawBitmap(photo, m, pp);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(mix(acc, Color.WHITE, 0.25f));
                cv.drawRect(cx - innerR, cy - innerR, cx + innerR, cy + innerR, paint);
                paint.setColor(onAccent(acc));
                cv.drawPath(star(cx, cy, innerR * 0.55f, 4), paint);
            }
            cv.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(2f * scale)));
            paint.setColor(th == ARENA ? acc : plateEdge);
            cv.drawPath(emblem, paint);
            if (th == WIN95) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                cv.drawRect(cx - emblemR, cy - emblemR, cx + emblemR,
                        cy - emblemR + dp(2 * scale), paint);
                cv.drawRect(cx - emblemR, cy - emblemR, cx - emblemR + dp(2 * scale),
                        cy + emblemR, paint);
            }

            // ornamen kecil di atas emblem, ikut vibes tema
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            float oy = top - dp(1 * scale);
            switch (th) {
                case COMIC:
                    paint.setColor(Color.rgb(0, 229, 255));
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(8 * scale), 4), paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1, dp(1.3f * scale)));
                    paint.setColor(Color.rgb(9, 9, 13));
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(8 * scale), 4), paint);
                    break;
                case MANGA:
                    break; // bersih tanpa ornamen
                case FUN:
                    paint.setColor(acc);
                    cv.drawPath(star(cx - dp(8 * scale), oy + dp(4 * scale), dp(6 * scale), 5), paint);
                    paint.setColor(Color.rgb(255, 216, 102));
                    cv.drawPath(star(cx + dp(8 * scale), oy + dp(4 * scale), dp(5 * scale), 5), paint);
                    break;
                case BRUTAL:
                    paint.setColor(Color.rgb(255, 216, 102));
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(8 * scale), 5), paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1, dp(1.4f * scale)));
                    paint.setColor(Color.BLACK);
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(8 * scale), 5), paint);
                    break;
                case CYBER:
                    paint.setColor(Color.rgb(255, 0, 200));
                    cv.drawRect(cx - dp(9 * scale), oy, cx + dp(9 * scale),
                            oy + dp(2.4f * scale), paint);
                    break;
                case GLASS:
                    paint.setColor(Color.argb(220, 255, 255, 255));
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(6 * scale), 4), paint);
                    break;
                case WIN10:
                    paint.setColor(acc);
                    cv.drawRect(cx - dp(10 * scale), oy, cx + dp(10 * scale),
                            oy + dp(3 * scale), paint);
                    break;
                case WIN95:
                    break;
                default: // Arena: berlian kecil cyan + tick
                    paint.setColor(acc);
                    Path dia = new Path();
                    dia.moveTo(cx, oy - dp(2 * scale));
                    dia.lineTo(cx + dp(6 * scale), oy + dp(4 * scale));
                    dia.lineTo(cx, oy + dp(10 * scale));
                    dia.lineTo(cx - dp(6 * scale), oy + dp(4 * scale));
                    dia.close();
                    cv.drawPath(dia, paint);
                    break;
            }

            // nickname di pita
            textPaint.setColor(plateText);
            String label = (th == BRUTAL || th == CYBER || th == COMIC)
                    ? name.toUpperCase() : name;
            float tx = cx + emblemR + dp(10 * scale);
            float ty = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
            if (th == CYBER) {
                textPaint.setColor(Color.argb(160, 255, 0, 200));
                cv.drawText(label, tx + dp(1.6f * scale), ty, textPaint);
                textPaint.setColor(plateText);
            }
            if (th == COMIC || th == BRUTAL) {
                textPaint.setStyle(Paint.Style.STROKE);
                textPaint.setStrokeJoin(Paint.Join.ROUND);
                textPaint.setStrokeWidth(Math.max(1, dp(2.4f * scale)));
                textPaint.setColor(th == COMIC ? Color.rgb(0, 190, 220) : Color.BLACK);
                cv.drawText(label, tx + dp(1.4f * scale), ty + dp(1.4f * scale), textPaint);
                textPaint.setStyle(Paint.Style.FILL);
                textPaint.setColor(plateText);
            } else if (th == MANGA) {
                textPaint.setColor(Color.argb(90, 77, 163, 232));
                cv.drawText(label, tx, ty + dp(1.6f * scale), textPaint);
                textPaint.setColor(plateText);
            }
            cv.drawText(label, tx, ty, textPaint);
        }
    }

    // ------------------------------------------------------------ dialog tema

    /** Beri dialog bahasa visual tema aktif: panel, teks, tombol. */
    static AlertDialog showThemed(AlertDialog.Builder builder) {
        AlertDialog dlg = builder.show();
        styleDialog(dlg);
        return dlg;
    }

    static void styleDialog(AlertDialog dlg) {
        if (dlg == null || dlg.getWindow() == null) return;
        Context c = dlg.getContext();
        // Panel solid + latar diredupkan; blur dimatikan agar teks di
        // belakang tidak bertumpuk baca dengan isi dialog.
        dlg.getWindow().setBackgroundDrawable(new ThemedDrawable(c, KIND_DIALOG));
        dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
        lp.dimAmount = 0.62f;
        dlg.getWindow().setAttributes(lp);
        View decor = dlg.getWindow().getDecorView();
        // judul dialog jadi font gambar khas tema
        View title = decor.findViewById(android.R.id.title);
        if (title instanceof TextView && title.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) title.getParent();
            int idx = parent.indexOfChild(title);
            DisplayText dt = new DisplayText(c,
                    ((TextView) title).getText().toString(), 19, dialogText(c),
                    true, true);
            dt.setCenter(false);
            dt.setOrnament(theme(c) == MANGA);
            dt.setPadding(dp(c, 22), dp(c, 14), dp(c, 22), dp(c, 6));
            parent.removeViewAt(idx);
            parent.addView(dt, idx, title.getLayoutParams());
        }
        styleTree(c, decor);
        // Item daftar pilihan (radio) dibuat adapter sesudah show():
        // styling ulang setelah layout + tiap scroll agar tidak ada
        // teks putih bawaan tema dialog yang lolos di atas panel terang.
        decor.post(() -> styleTree(c, decor));
        decor.postDelayed(() -> styleTree(c, decor), 120);
    }

    private static void styleTree(Context c, View v) {
        int text = dialogText(c);
        int sub = dialogSub(c);
        if (v instanceof Button) {
            Button btn = (Button) v;
            btn.setBackground(panel(c, true));
            int tc = textColorPref(c);
            int primaryBg = theme(c) == ARENA ? Color.WHITE
                    : theme(c) == COMIC ? Color.rgb(255, 230, 0) : accent(c);
            btn.setTextColor(tc != 0 && contrast(tc, primaryBg) >= 4.5
                    ? tc : onPrimary(c));
            styleText(c, btn, true, true);
            btn.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        } else if (v instanceof EditText) {
            EditText et = (EditText) v;
            et.setTextColor(text);
            et.setHintTextColor(sub);
            et.setTypeface(typeface(c, false));
        } else if (v instanceof CheckedTextView) {
            CheckedTextView t = (CheckedTextView) v;
            t.setTextColor(text);
            t.setTypeface(typeface(c, false));
            t.setCheckMarkTintList(android.content.res.ColorStateList.valueOf(
                    readable(accent(c), dialogBg(c))));
        } else if (v instanceof TextView) {
            TextView t = (TextView) v;
            t.setTextColor(text);
            t.setTypeface(typeface(c, t.getTypeface() != null && t.getTypeface().isBold()));
        }
        if (v instanceof ListView) {
            ListView lv = (ListView) v;
            lv.setDivider(new android.graphics.drawable.ColorDrawable(
                    withAlpha(text, 48)));
            lv.setDividerHeight(Math.max(1, dp(c, 1)));
            lv.setOnScrollListener(new AbsListView.OnScrollListener() {
                @Override
                public void onScrollStateChanged(AbsListView view, int state) {
                }

                @Override
                public void onScroll(AbsListView view, int first, int count, int total) {
                    for (int i = 0; i < view.getChildCount(); i++) {
                        styleTree(c, view.getChildAt(i));
                    }
                }
            });
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) styleTree(c, g.getChildAt(i));
        }
    }

    // ------------------------------------------------------------ running teks

    /** Running teks miring di background (tidak untuk Windows 10/95). */
    static final class RunningText extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String text;

        RunningText(Context c, String text) {
            super(c);
            this.text = text;
            paint.setTypeface(typeface(c, true));
            paint.setTextSize(dp(c, theme(c) == WIN95 ? 20 : 34));
            if (theme(c) == CYBER || theme(c) == BRUTAL) paint.setLetterSpacing(0.08f);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Context c = getContext();
            Def d = def(c);
            if (!d.running || !runningOn(c)) return;
            int th = theme(c);
            int base = d.dark ? Color.WHITE : Color.BLACK;
            if (th == ARENA) base = Color.rgb(90, 110, 150);
            paint.setColor(withAlpha(base, th == ARENA ? 30 : 34));
            String label = (th == BRUTAL || th == CYBER)
                    ? text.toUpperCase() : text;
            float tw = paint.measureText(label);
            if (tw <= 0) return;
            float off = motion(c) ? (SystemClock.uptimeMillis() / 28f) % tw : 0f;
            canvas.save();
            canvas.rotate(-16f, getWidth() / 2f, getHeight() / 2f);
            if (th == COMIC) canvas.skew(-0.18f, 0);
            float stepY = dp(c, 92);
            for (float y = -getHeight() * 0.4f; y < getHeight() * 1.5f; y += stepY) {
                float dir = ((int) (y / stepY) % 2 == 0) ? -off : off - tw;
                for (float x = dir - tw; x < getWidth() * 1.4f; x += tw) {
                    if (th == CYBER) {
                        paint.setColor(withAlpha(Color.rgb(255, 0, 200), 40));
                        canvas.drawText(label, x + dp(c, 2), y, paint);
                        paint.setColor(withAlpha(base, 34));
                    }
                    canvas.drawText(label, x, y, paint);
                }
            }
            canvas.restore();
            // berhenti invalidate saat tidak terlihat / motion off /
            // running off: tidak membakar frame di belakang dialog dll.
            if (motion(c) && runningOn(c) && isAttachedToWindow()
                    && isShown() && getWindowVisibility() == VISIBLE
                    && getVisibility() == VISIBLE) {
                postInvalidateDelayed(50);
            }
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility == VISIBLE) invalidate();
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility == VISIBLE) invalidate();
        }
    }
}
