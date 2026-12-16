package com.rpgm.webview;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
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
import android.widget.EditText;
import android.widget.TextView;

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
            PERSONA = 5, FUN = 6, MANGA = 7, WIN95 = 8;

    static final String[] THEME_NAMES = {
            "Arena", "Liquid Glass", "Flat Windows 10", "Neo Brutalism",
            "Cyberpunk Glitch", "Persona 5", "Fun", "Manga Action", "Windows 95"};
    static final String[] LIST_NAMES = {"Slide", "Daftar ke bawah", "Tabel (PPSSPP)"};
    static final String[] PLUS_NAMES = {"Slide paling awal", "Di samping setting"};
    static final String[] PAD_NAMES = {"Sederhana", "Modern flat", "Flat transparan", "Ala MOBA"};
    static final int[] SWATCHES = {
            Color.rgb(0, 200, 230), Color.rgb(255, 216, 102), Color.rgb(255, 90, 120),
            Color.rgb(120, 230, 140), Color.rgb(170, 130, 255), Color.rgb(255, 140, 60),
            Color.rgb(80, 140, 255), Color.rgb(240, 240, 245)};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    static int theme(Context c) {
        return clamp(prefs(c).getInt("theme", 0), 0, THEME_NAMES.length - 1);
    }

    static int listMode(Context c) {
        return clamp(prefs(c).getInt("listMode", 0), 0, 2);
    }

    static int plusPos(Context c) {
        return clamp(prefs(c).getInt("plusPos", 0), 0, 1);
    }

    static int padStyle(Context c) {
        return clamp(prefs(c).getInt("padStyle", 0), 0, 3);
    }

    static String nickname(Context c) {
        return prefs(c).getString("nickname", "");
    }

    /** UI motion on/off (default on). Off = semua diam, tanpa animasi latar. */
    static boolean motion(Context c) {
        return prefs(c).getBoolean("motion", true);
    }

    /** Running teks on/off (default on); Win10/95 tetap tidak tampil. */
    static boolean runningOn(Context c) {
        return prefs(c).getBoolean("running", true);
    }

    /** Warna teks launcher pilihan user; 0 = ikut tema. */
    static int textColorPref(Context c) {
        return prefs(c).getInt("textColor", 0);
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
            d.text = tc;
            // subteks turunan warna pilihan, tetap cukup kontras di panel tema
            d.sub = mix(tc, d.panel, 0.32f);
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
            case BRUTAL:
                return new Def(Color.rgb(255, 241, 205), Color.WHITE, Color.BLACK,
                        Color.BLACK, Color.rgb(66, 66, 66), Color.rgb(255, 90, 120),
                        false, true, true);
            case CYBER:
                return new Def(Color.rgb(6, 6, 20), Color.argb(225, 12, 14, 38),
                        Color.rgb(0, 240, 255), Color.rgb(232, 252, 255),
                        Color.rgb(255, 90, 220), Color.rgb(0, 240, 255),
                        true, true, true);
            case PERSONA:
                return new Def(Color.rgb(16, 16, 18), Color.rgb(246, 244, 240),
                        Color.rgb(20, 20, 20), Color.rgb(18, 18, 20),
                        Color.rgb(74, 74, 80), Color.rgb(224, 0, 42),
                        true, true, true);
            case FUN:
                return new Def(Color.rgb(255, 233, 246), Color.WHITE,
                        Color.rgb(255, 170, 215), Color.rgb(72, 40, 92),
                        Color.rgb(122, 78, 142), Color.rgb(255, 110, 180),
                        false, true, true);
            case MANGA:
                return new Def(Color.rgb(250, 249, 246), Color.WHITE, Color.BLACK,
                        Color.BLACK, Color.rgb(82, 82, 82), Color.rgb(228, 36, 36),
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

    /** Warna aksen aktif: pilihan user, kecuali Windows 95 selalu klasik. */
    static int accent(Context c) {
        Def d = def(c);
        if (!d.accentEditable) return d.accent;
        return prefs(c).getInt("accent", d.accent);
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
            case MANGA:
                return Color.WHITE; // burst aksen
            default:
                return onAccent(accent(c));
        }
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
            case PERSONA: // condensed miring berani
                return Typeface.create("sans-serif-condensed",
                        bold ? Typeface.BOLD_ITALIC : Typeface.ITALIC);
            case FUN: // santai membulat
                return Typeface.create("casual", style);
            case MANGA: // poster komik: condensed miring
                return Typeface.create("sans-serif-condensed",
                        bold ? Typeface.BOLD_ITALIC : Typeface.ITALIC);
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
        if (shout && (th == BRUTAL || th == CYBER || th == PERSONA || th == MANGA)) {
            t.setAllCaps(true);
        }
        if (th == PERSONA || th == MANGA) {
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
                v.setAlpha(0f); v.setTranslationX(56 * d); v.setTranslationY(-14 * d);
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
                v.setAlpha(0f); v.setTranslationX(-72 * d);
                a.alpha(1f).translationX(0f).setDuration(170)
                        .setInterpolator(new LinearInterpolator());
                break;
            case CYBER: // muncul dengan jitter glitch singkat
                v.setAlpha(0f); v.setTranslationX(-18 * d);
                a.alpha(1f).translationX(0f).setDuration(260)
                        .setInterpolator(new LinearInterpolator())
                        .withEndAction(() -> {
                            if (!motion(c)) return;
                            v.animate().translationX(3 * d).setDuration(45)
                                    .withEndAction(() -> v.animate().translationX(0f)
                                            .setDuration(45).start()).start();
                        });
                break;
            case PERSONA: // sapuan diagonal tajam
                v.setAlpha(0f); v.setTranslationX(90 * d); v.setTranslationY(26 * d);
                v.setRotation(2.5f);
                a.alpha(1f).translationX(0f).translationY(0f).rotation(0f).setDuration(300)
                        .setInterpolator(new DecelerateInterpolator(2f));
                break;
            case FUN: // memantul
                v.setAlpha(0f); v.setTranslationY(42 * d);
                v.setScaleX(0.92f); v.setScaleY(0.92f);
                a.alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(520)
                        .setInterpolator(new BounceInterpolator());
                break;
            case MANGA: // panel komik pop bergantian
                v.setAlpha(0f); v.setScaleX(0.82f); v.setScaleY(0.82f);
                v.setRotation(index % 2 == 0 ? -2f : 2f);
                a.alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setDuration(320)
                        .setInterpolator(new OvershootInterpolator(1.7f));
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

    static final int KIND_PANEL = 0, KIND_PRIMARY = 1, KIND_FOOTER = 2, KIND_BRAND = 3;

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
        return new BgDrawable(c);
    }

    /** Bingkai di belakang ikon cover game. */
    static Drawable coverFrame(Context c) {
        return new ThemedDrawable(c, KIND_PANEL);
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
            int th = theme(ctx);
            Def d = def(ctx);
            int acc = accent(ctx);
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            boolean primary = kind == KIND_PRIMARY;
            paint.setShader(null);
            switch (th) {
                case GLASS: drawGlass(canvas, b, d, acc, primary); break;
                case WIN10: drawWin10(canvas, b, d, acc, primary); break;
                case BRUTAL: drawBrutal(canvas, b, d, acc, primary); break;
                case CYBER: drawCyber(canvas, b, d, acc, primary); break;
                case PERSONA: drawPersona(canvas, b, d, acc, primary); break;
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

        private void drawBrutal(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float off = dp(6);
            Rect inner = new Rect(b.left, b.top, b.right - (int) off, b.bottom - (int) off);
            Path p = new Path();
            p.addRect(new RectF(inner), Path.Direction.CW);
            // bayangan keras offset, tanpa blur
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            cv.drawRect(inner.left + off, inner.top + off, inner.right + off,
                    inner.bottom + off, paint);
            if (primary) fill(cv, p, acc, acc);
            else if (kind == KIND_BRAND) fill(cv, p, Color.rgb(255, 216, 102), Color.rgb(255, 216, 102));
            else fill(cv, p, Color.WHITE, Color.WHITE);
            stroke(cv, p, Color.BLACK, 3.2f);
            if (!primary) {
                // stiker miring di pojok kanan atas
                cv.save();
                cv.translate(inner.right - dp(16), inner.top + dp(2));
                cv.rotate(18);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(acc);
                cv.drawRect(-dp(16), -dp(5), dp(16), dp(5), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1, dp(1.6f)));
                paint.setColor(Color.BLACK);
                cv.drawRect(-dp(16), -dp(5), dp(16), dp(5), paint);
                cv.restore();
            }
        }

        private void drawCyber(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float cut = Math.min(dp(18), b.height() * 0.3f);
            Path p = clipped(b, cut);
            // offset RGB glitch
            cv.save();
            cv.translate(dp(2.5f), 0);
            stroke(cv, p, Color.argb(170, 255, 0, 200), 1.4f);
            cv.restore();
            cv.save();
            cv.translate(-dp(2.5f), 0);
            stroke(cv, p, withAlpha(acc, 190), 1.4f);
            cv.restore();
            if (primary) {
                fill(cv, p, withAlpha(acc, 235), withAlpha(darken(acc, 0.75f), 235));
            } else {
                fill(cv, p, Color.argb(232, 14, 16, 44), Color.argb(232, 8, 8, 28));
            }
            cv.save();
            cv.clipPath(p);
            // scanline
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(26, 0, 0, 0));
            for (float y = b.top; y < b.bottom; y += dp(5)) {
                cv.drawRect(b.left, y, b.right, y + dp(2), paint);
            }
            cv.restore();
            stroke(cv, p, acc, 1.6f);
            // tick sudut
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2, dp(2.4f)));
            paint.setColor(Color.rgb(255, 0, 200));
            cv.drawLine(b.left + cut, b.top + dp(2), b.left + cut + dp(22), b.top + dp(2), paint);
            cv.drawLine(b.right - cut - dp(22), b.bottom - dp(2), b.right - cut, b.bottom - dp(2), paint);
        }

        private void drawPersona(Canvas cv, Rect b, Def d, int acc, boolean primary) {
            float slant = Math.min(dp(34), b.height() * 0.5f);
            Path p = diagonalCut(b, slant);
            // lapisan bayangan merah + hitam offset diagonal
            cv.save();
            cv.translate(dp(7), dp(7));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            cv.drawPath(p, paint);
            cv.restore();
            cv.save();
            cv.translate(dp(3.5f), dp(3.5f));
            paint.setColor(acc);
            cv.drawPath(p, paint);
            cv.restore();
            if (primary) fill(cv, p, acc, darken(acc, 0.82f));
            else if (kind == KIND_BRAND) fill(cv, p, Color.rgb(18, 18, 20), Color.rgb(18, 18, 20));
            else fill(cv, p, Color.rgb(250, 248, 244), Color.rgb(238, 236, 232));
            stroke(cv, p, Color.BLACK, 2.2f);
            // halftone di pojok kanan bawah
            cv.save();
            cv.clipPath(p);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(primary ? Color.WHITE : acc, 90));
            float step = dp(9);
            for (float y = b.bottom - dp(34); y < b.bottom; y += step) {
                for (float x = b.right - dp(90); x < b.right; x += step) {
                    cv.drawCircle(x, y, dp(1.8f), paint);
                }
            }
            // bintang percikan kiri atas
            paint.setColor(primary ? Color.WHITE : acc);
            cv.drawPath(star(b.left + slant + dp(14), b.top + dp(14), dp(8), 4), paint);
            cv.restore();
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
            // Pop-art komik rapi: bingkai hitam tegas lurus, blok warna
            // berani, halftone, stiker bintang/hati/petir. Bukan coretan.
            if (primary) {
                Path p = burst(b, 16, 0.86f);
                cv.save();
                cv.translate(dp(3), dp(4));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.BLACK);
                cv.drawPath(p, paint);
                cv.restore();
                fill(cv, p, lighten(acc, 1.08f), acc);
                stroke(cv, p, Color.BLACK, 2.8f);
                // bintang stiker putih kecil di kiri burst
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                cv.drawPath(star(b.left + b.width() * 0.14f, b.exactCenterY(), dp(9), 5), paint);
                stroke(cv, star(b.left + b.width() * 0.14f, b.exactCenterY(), dp(9), 5),
                        Color.BLACK, 1.4f);
                return;
            }
            float r = dp(6);
            RectF rf = new RectF(b.left, b.top, b.right - dp(5), b.bottom - dp(5));
            Path p = new Path();
            p.addRoundRect(rf, r, r, Path.Direction.CW);
            // bayangan blok aksen offset, rapi
            cv.save();
            cv.translate(dp(5), dp(5));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(acc);
            cv.drawPath(p, paint);
            cv.restore();
            fill(cv, p, Color.WHITE, Color.rgb(255, 250, 244));
            cv.save();
            cv.clipPath(p);
            // halftone dots dua warna di pojok kanan bawah + kiri atas
            float step = dp(10);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(Color.rgb(255, 45, 150), 92));
            for (float y = rf.bottom - dp(52); y < rf.bottom; y += step) {
                for (float x = rf.right - dp(120); x < rf.right; x += step) {
                    cv.drawCircle(x, y, dp(2.1f), paint);
                }
            }
            paint.setColor(withAlpha(Color.rgb(0, 190, 220), 84));
            for (float y = rf.top; y < rf.top + dp(42); y += step) {
                for (float x = rf.left; x < rf.left + dp(92); x += step) {
                    cv.drawCircle(x, y, dp(2.1f), paint);
                }
            }
            // pita warna blok di tepi bawah panel
            paint.setColor(acc);
            cv.drawRect(rf.left, rf.bottom - dp(7), rf.right, rf.bottom, paint);
            cv.restore();
            stroke(cv, p, Color.BLACK, 3f);
            // stiker bintang kuning beroutline hitam, pojok kanan atas
            float sx = rf.right - dp(18), sy = rf.top + dp(16);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(255, 214, 64));
            cv.drawPath(star(sx, sy, dp(13), 5), paint);
            stroke(cv, star(sx, sy, dp(13), 5), Color.BLACK, 1.8f);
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

        @Override
        public void draw(Canvas cv) {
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
                case PERSONA: bgPersona(cv, b, d, acc); break;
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
                float x = b.width() * (i / 6f) - b.height() * 0.35f;
                float w = dp(46 + (i % 3) * 38);
                Path p = new Path();
                p.moveTo(x, b.bottom);
                p.lineTo(x + w, b.bottom);
                p.lineTo(x + w + b.height() * 0.62f, b.top);
                p.lineTo(x + b.height() * 0.62f, b.top);
                p.close();
                paint.setShader(new LinearGradient(x, 0, x + w + b.height() * 0.62f, 0,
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
            float horizon = b.height() * 0.66f;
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
            blob(cv, b.width() * 0.18f, b.height() * 0.22f, b.width() * 0.34f, acc, 120);
            blob(cv, b.width() * 0.85f, b.height() * 0.78f, b.width() * 0.38f,
                    Color.rgb(140, 90, 255), 110);
            blob(cv, b.width() * 0.68f, b.height() * 0.12f, b.width() * 0.24f,
                    Color.rgb(60, 200, 255), 90);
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
            gradient(cv, b, Color.rgb(255, 244, 214), Color.rgb(255, 236, 196));
            // halftone dots
            paint.setColor(withAlpha(Color.BLACK, 36));
            float step = dp(22);
            for (float y = step / 2; y < b.height(); y += step) {
                for (float x = step / 2; x < b.width(); x += step) {
                    cv.drawCircle(x, y, dp(2.4f), paint);
                }
            }
            // blok warna berani berbingkai hitam
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(acc);
            cv.save();
            cv.translate(b.width() * 0.88f, b.height() * 0.16f);
            cv.rotate(14);
            cv.drawRect(-dp(70), -dp(26), dp(70), dp(26), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3.4f));
            paint.setColor(Color.BLACK);
            cv.drawRect(-dp(70), -dp(26), dp(70), dp(26), paint);
            cv.restore();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(255, 216, 102));
            cv.drawCircle(b.width() * 0.07f, b.height() * 0.86f, dp(52), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3.4f));
            paint.setColor(Color.BLACK);
            cv.drawCircle(b.width() * 0.07f, b.height() * 0.86f, dp(52), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(120, 220, 255));
            Path tri = new Path();
            tri.moveTo(b.width() * 0.06f, b.height() * 0.1f);
            tri.lineTo(b.width() * 0.06f + dp(74), b.height() * 0.1f + dp(30));
            tri.lineTo(b.width() * 0.06f, b.height() * 0.1f + dp(64));
            tri.close();
            cv.drawPath(tri, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Color.BLACK);
            cv.drawPath(tri, paint);
        }

        private void bgCyber(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(10, 8, 30), Color.rgb(4, 4, 14));
            // grid perspektif lantai
            float horizon = b.height() * 0.62f;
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

        private void bgPersona(Canvas cv, Rect b, Def d, int acc) {
            gradient(cv, b, Color.rgb(24, 20, 24), Color.rgb(10, 10, 12));
            // sabetan diagonal merah besar
            Path slash = new Path();
            slash.moveTo(b.width() * 0.52f, b.top);
            slash.lineTo(b.width() * 0.94f, b.top);
            slash.lineTo(b.width() * 0.5f, b.bottom);
            slash.lineTo(b.width() * 0.12f, b.bottom);
            slash.close();
            paint.setColor(withAlpha(acc, 235));
            cv.drawPath(slash, paint);
            Path slash2 = new Path();
            slash2.moveTo(b.width() * 0.97f, b.top);
            slash2.lineTo(b.width(), b.top);
            slash2.lineTo(b.width() * 0.62f, b.bottom);
            slash2.lineTo(b.width() * 0.55f, b.bottom);
            slash2.close();
            paint.setColor(Color.rgb(246, 244, 240));
            cv.drawPath(slash2, paint);
            // halftone di area gelap kiri
            paint.setColor(withAlpha(Color.WHITE, 56));
            float step = dp(16);
            for (float y = step / 2; y < b.height(); y += step) {
                for (float x = step / 2; x < b.width() * 0.4f; x += step) {
                    cv.drawCircle(x, y, dp(2), paint);
                }
            }
            // bintang putih
            paint.setColor(Color.WHITE);
            cv.drawPath(star(b.width() * 0.14f, b.height() * 0.24f, dp(20), 4), paint);
            cv.drawPath(star(b.width() * 0.9f, b.height() * 0.82f, dp(14), 4), paint);
            paint.setColor(acc);
            cv.drawPath(star(b.width() * 0.82f, b.height() * 0.18f, dp(11), 4), paint);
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
            for (int i = 0; i < 26; i++) {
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
            // Kolase panel komik pop-art: bingkai tegas, halftone,
            // blok warna, stiker. Rapi seperti poster, bukan coretan.
            gradient(cv, b, Color.rgb(255, 246, 238), Color.rgb(255, 232, 240));
            // panel komik latar berbingkai hitam
            float[][] panels = {
                    {0.03f, 0.06f, 0.34f, 0.52f}, {0.38f, 0.04f, 0.66f, 0.40f},
                    {0.70f, 0.08f, 0.97f, 0.56f}, {0.06f, 0.58f, 0.30f, 0.94f},
                    {0.72f, 0.62f, 0.97f, 0.95f}};
            int[] fills = {Color.rgb(255, 214, 235), Color.rgb(205, 240, 255),
                    Color.rgb(255, 240, 190), Color.rgb(220, 255, 225),
                    Color.rgb(255, 220, 205)};
            for (int i = 0; i < panels.length; i++) {
                RectF r = new RectF(b.width() * panels[i][0], b.height() * panels[i][1],
                        b.width() * panels[i][2], b.height() * panels[i][3]);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(withAlpha(fills[i], 150));
                cv.drawRect(r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(3));
                paint.setColor(withAlpha(Color.BLACK, 150));
                cv.drawRect(r, paint);
            }
            // halftone dots pink/cyan
            float step = dp(16);
            paint.setStyle(Paint.Style.FILL);
            for (float y = step / 2; y < b.height(); y += step) {
                for (float x = step / 2; x < b.width(); x += step) {
                    boolean pink = ((int) (x / step) + (int) (y / step)) % 2 == 0;
                    paint.setColor(withAlpha(pink ? Color.rgb(255, 45, 150)
                            : Color.rgb(0, 190, 220), 44));
                    cv.drawCircle(x, y, dp(2.4f), paint);
                }
            }
            // sinar matahari pop di kanan atas
            paint.setColor(withAlpha(Color.rgb(255, 120, 180), 70));
            float cx = b.width() * 0.84f, cy = b.height() * 0.26f;
            for (int i = 0; i < 12; i++) {
                double a1 = i * Math.PI / 6, a2 = a1 + Math.PI / 14;
                Path ray = new Path();
                ray.moveTo(cx, cy);
                ray.lineTo(cx + (float) Math.cos(a1) * dp(150), cy + (float) Math.sin(a1) * dp(150));
                ray.lineTo(cx + (float) Math.cos(a2) * dp(150), cy + (float) Math.sin(a2) * dp(150));
                ray.close();
                cv.drawPath(ray, paint);
            }
            // stiker: bintang, hati, petir beroutline hitam
            stickerStar(cv, b.width() * 0.12f, b.height() * 0.18f, dp(22),
                    Color.rgb(255, 214, 64));
            stickerStar(cv, b.width() * 0.92f, b.height() * 0.82f, dp(17),
                    Color.rgb(90, 220, 255));
            heart(cv, b.width() * 0.08f, b.height() * 0.78f, dp(20), Color.rgb(255, 45, 120));
            bolt(cv, b.width() * 0.62f, b.height() * 0.12f, dp(30), Color.rgb(255, 214, 64));
            bolt(cv, b.width() * 0.3f, b.height() * 0.88f, dp(22), acc);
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
                case BRUTAL:
                    plateTop = plateBot = acc;
                    plateText = onAccent(acc);
                    plateEdge = Color.BLACK;
                    break;
                case CYBER:
                    plateTop = Color.rgb(14, 16, 44);
                    plateBot = Color.rgb(8, 8, 28);
                    plateText = Color.rgb(232, 252, 255);
                    plateEdge = acc;
                    break;
                case PERSONA:
                    plateTop = Color.rgb(22, 22, 24);
                    plateBot = Color.rgb(12, 12, 14);
                    plateText = Color.WHITE;
                    plateEdge = acc;
                    break;
                case FUN:
                    plateTop = Color.WHITE;
                    plateBot = mix(Color.WHITE, acc, 0.22f);
                    plateText = d.text;
                    plateEdge = mix(acc, Color.WHITE, 0.3f);
                    break;
                case MANGA:
                    plateTop = Color.WHITE;
                    plateBot = Color.rgb(242, 241, 238);
                    plateText = Color.BLACK;
                    plateEdge = Color.BLACK;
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
            if (th == BRUTAL || th == MANGA || th == PERSONA) {
                cv.save();
                cv.translate(dp(3 * scale), dp(3 * scale));
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor(th == PERSONA ? acc : Color.BLACK);
                cv.drawPath(plate, paint);
                cv.restore();
            } else if (th == ARENA || th == GLASS || th == FUN) {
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
            paint.setStrokeWidth(Math.max(1, dp((th == BRUTAL || th == MANGA) ? 2.6f : 1.6f) * scale));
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
            } else if (th == MANGA) {
                emblem.addPath(burst(new Rect((int) (cx - emblemR), (int) (cy - emblemR),
                        (int) (cx + emblemR), (int) (cy + emblemR)), 16, 0.86f));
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
            } else if (th == PERSONA) {
                paint.setShader(null);
                paint.setColor(Color.rgb(22, 22, 24));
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
                case PERSONA:
                case MANGA:
                    paint.setColor(acc);
                    cv.drawPath(star(cx, oy + dp(3 * scale), dp(7 * scale), 4), paint);
                    break;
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
            String label = (th == BRUTAL || th == CYBER || th == PERSONA || th == MANGA)
                    ? name.toUpperCase() : name;
            float tx = cx + emblemR + dp(10 * scale);
            float ty = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
            if (th == CYBER) {
                textPaint.setColor(Color.argb(160, 255, 0, 200));
                cv.drawText(label, tx + dp(1.6f * scale), ty, textPaint);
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
        Def d = def(c);
        dlg.getWindow().setBackgroundDrawable(panel(c, false));
        View decor = dlg.getWindow().getDecorView();
        styleTree(c, decor, d);
    }

    private static void styleTree(Context c, View v, Def d) {
        if (v instanceof Button) {
            Button btn = (Button) v;
            btn.setBackground(panel(c, true));
            btn.setTextColor(onPrimary(c));
            styleText(c, btn, true, true);
            btn.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        } else if (v instanceof EditText) {
            EditText et = (EditText) v;
            et.setTextColor(d.text);
            et.setHintTextColor(d.sub);
            et.setTypeface(typeface(c, false));
        } else if (v instanceof TextView) {
            TextView t = (TextView) v;
            // judul dialog + item list + pesan ikut warna tema
            if (t.getCurrentTextColor() != Color.TRANSPARENT) {
                t.setTextColor(d.text);
            }
            t.setTypeface(typeface(c, t.getTypeface() != null && t.getTypeface().isBold()));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) styleTree(c, g.getChildAt(i), d);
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
            int base = th == PERSONA ? Color.WHITE : (d.dark ? Color.WHITE : Color.BLACK);
            if (th == ARENA) base = Color.rgb(90, 110, 150);
            paint.setColor(withAlpha(base, th == ARENA ? 30 : 34));
            String label = (th == BRUTAL || th == CYBER || th == MANGA)
                    ? text.toUpperCase() : text;
            float tw = paint.measureText(label);
            if (tw <= 0) return;
            float off = motion(c) ? (SystemClock.uptimeMillis() / 28f) % tw : 0f;
            canvas.save();
            canvas.rotate(-16f, getWidth() / 2f, getHeight() / 2f);
            if (th == PERSONA || th == MANGA) canvas.skew(-0.18f, 0);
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
            if (motion(c)) postInvalidateDelayed(50);
        }
    }
}
