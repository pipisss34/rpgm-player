package com.rpgm.webview;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;

/**
 * Tema + pengaturan global launcher. Satu sumber kebenaran untuk
 * LauncherActivity, dialog setting, dan gaya tombol VirtualPad.
 * Prefs lama (pad/trans/launcher) tidak disentuh; semua di prefs "ui".
 */
final class UiTheme {

    private UiTheme() {
    }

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

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Definisi visual satu tema. */
    static final class Def {
        final int bg, panel, panelEdge, text, sub, accent;
        final boolean dark, running, accentEditable, boldBorder;
        final float cornerDp;
        final int pattern; // 0 diagonal,1 gradasi,2 polos,3 grid,4 titik,5 speedline,6 teal95

        Def(int bg, int panel, int panelEdge, int text, int sub, int accent,
            boolean dark, boolean running, boolean accentEditable, boolean boldBorder,
            float cornerDp, int pattern) {
            this.bg = bg;
            this.panel = panel;
            this.panelEdge = panelEdge;
            this.text = text;
            this.sub = sub;
            this.accent = accent;
            this.dark = dark;
            this.running = running;
            this.accentEditable = accentEditable;
            this.boldBorder = boldBorder;
            this.cornerDp = cornerDp;
            this.pattern = pattern;
        }
    }

    static Def def(Context c) {
        switch (theme(c)) {
            case 1: // Liquid Glass
                return new Def(Color.rgb(12, 12, 20), Color.argb(70, 255, 255, 255),
                        Color.argb(130, 255, 255, 255), Color.WHITE, Color.argb(200, 220, 228, 255),
                        Color.rgb(255, 216, 102), true, true, true, false, 26, 1);
            case 2: // Flat Windows 10
                return new Def(Color.rgb(32, 32, 32), Color.rgb(45, 45, 48),
                        Color.rgb(70, 70, 74), Color.WHITE, Color.rgb(180, 180, 185),
                        Color.rgb(0, 120, 215), true, false, true, false, 2, 2);
            case 3: // Neo Brutalism
                return new Def(Color.rgb(255, 244, 214), Color.WHITE, Color.BLACK,
                        Color.BLACK, Color.rgb(70, 70, 70), Color.rgb(255, 90, 120),
                        false, true, true, true, 4, 4);
            case 4: // Cyberpunk Glitch
                return new Def(Color.rgb(8, 8, 24), Color.argb(210, 16, 16, 44),
                        Color.rgb(0, 240, 255), Color.rgb(230, 250, 255), Color.rgb(255, 0, 200),
                        Color.rgb(0, 240, 255), true, true, true, false, 6, 3);
            case 5: // Persona 5
                return new Def(Color.rgb(18, 18, 18), Color.rgb(245, 245, 245),
                        Color.rgb(220, 0, 40), Color.rgb(20, 20, 20), Color.rgb(90, 90, 90),
                        Color.rgb(220, 0, 40), true, true, true, true, 2, 0);
            case 6: // Fun
                return new Def(Color.rgb(255, 236, 248), Color.WHITE,
                        Color.rgb(255, 170, 215), Color.rgb(70, 40, 90), Color.rgb(150, 110, 170),
                        Color.rgb(255, 110, 180), false, true, true, false, 24, 4);
            case 7: // Manga Action
                return new Def(Color.rgb(250, 250, 248), Color.WHITE, Color.BLACK,
                        Color.BLACK, Color.rgb(80, 80, 80), Color.rgb(230, 40, 40),
                        false, true, true, true, 2, 5);
            case 8: // Windows 95 (warna tetap klasik)
                return new Def(Color.rgb(0, 128, 128), Color.rgb(192, 192, 192),
                        Color.rgb(255, 255, 255), Color.BLACK, Color.rgb(60, 60, 60),
                        Color.rgb(0, 0, 128), false, false, false, false, 0, 6);
            default: // Arena
                return new Def(Color.rgb(222, 228, 240), Color.argb(225, 244, 247, 252),
                        Color.argb(160, 255, 255, 255), Color.rgb(24, 28, 38),
                        Color.rgb(120, 130, 150), Color.rgb(0, 200, 230),
                        false, true, true, false, 14, 0);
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

    static int onAccent(int accent) {
        double lum = 0.299 * Color.red(accent) + 0.587 * Color.green(accent)
                + 0.114 * Color.blue(accent);
        return lum > 150 ? Color.rgb(20, 22, 30) : Color.WHITE;
    }

    /** Panel tema: isi + tepi. accentFill=true untuk tombol utama. */
    static Drawable panel(Context c, boolean accentFill) {
        Def d = def(c);
        int acc = accent(c);
        GradientDrawable g;
        if (theme(c) == 1 && !accentFill) return Glass.drawable(c, d.cornerDp, false);
        if (accentFill) {
            g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{lighten(acc, 1.15f), acc, darken(acc, 0.85f)});
        } else {
            g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{lighten(d.panel, 1.04f), d.panel});
        }
        g.setCornerRadius(dp(c, d.cornerDp));
        g.setStroke(Math.max(1, dp(c, d.boldBorder ? 2.5f : 1f)),
                accentFill ? withAlpha(Color.WHITE, 200) : d.panelEdge);
        return g;
    }

    /** Panel miring ala Arena (parallelogram) dengan garis aksen di tepi kiri. */
    static Drawable slanted(Context c, boolean accentFill) {
        return new SlantedDrawable(c, accentFill);
    }

    static int lighten(int color, float f) {
        return Color.argb(Color.alpha(color),
                Math.min(255, Math.round(Color.red(color) * f + (f > 1 ? 14 : 0))),
                Math.min(255, Math.round(Color.green(color) * f + (f > 1 ? 14 : 0))),
                Math.min(255, Math.round(Color.blue(color) * f + (f > 1 ? 14 : 0))));
    }

    static int darken(int color, float f) {
        return Color.argb(Color.alpha(color),
                Math.round(Color.red(color) * f),
                Math.round(Color.green(color) * f),
                Math.round(Color.blue(color) * f));
    }

    /** Latar tema: pola diagonal/grid/titik/speedline digambar Canvas. */
    static Drawable background(Context c) {
        return new BgDrawable(c);
    }

    private static final class SlantedDrawable extends Drawable {
        private final Context ctx;
        private final boolean accentFill;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SlantedDrawable(Context ctx, boolean accentFill) {
            this.ctx = ctx;
            this.accentFill = accentFill;
        }

        @Override
        public void draw(Canvas canvas) {
            Def d = def(ctx);
            int acc = accent(ctx);
            Rect b = getBounds();
            float slant = Math.min(dp(ctx, 26), b.height() * 0.35f);
            Path p = new Path();
            p.moveTo(b.left + slant, b.top);
            p.lineTo(b.right, b.top);
            p.lineTo(b.right - slant, b.bottom);
            p.lineTo(b.left, b.bottom);
            p.close();
            int top = accentFill ? lighten(acc, 1.12f) : lighten(d.panel, 1.05f);
            int bot = accentFill ? darken(acc, 0.88f) : d.panel;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, b.top, 0, b.bottom, top, bot, Shader.TileMode.CLAMP));
            canvas.drawPath(p, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(ctx, d.boldBorder ? 2.5f : 1f)));
            paint.setColor(accentFill ? withAlpha(Color.WHITE, 200) : d.panelEdge);
            canvas.drawPath(p, paint);
            // garis aksen cyan di tepi kiri miring
            paint.setStrokeWidth(Math.max(2, dp(ctx, 3)));
            paint.setColor(acc);
            canvas.drawLine(b.left + slant * 0.55f, b.bottom - dp(ctx, 4),
                    b.left + slant * 0.95f, b.top + b.height() * 0.45f, paint);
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

    private static final class BgDrawable extends Drawable {
        private final Context ctx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BgDrawable(Context ctx) {
            this.ctx = ctx;
        }

        @Override
        public void draw(Canvas canvas) {
            Def d = def(ctx);
            int acc = accent(ctx);
            Rect b = getBounds();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, 0, b.width(), b.height(),
                    lighten(d.bg, 1.08f), darken(d.bg, 0.9f), Shader.TileMode.CLAMP));
            canvas.drawRect(b, paint);
            paint.setShader(null);
            float u = dp(ctx, 46);
            switch (d.pattern) {
                case 0: // pita diagonal terang
                    paint.setColor(withAlpha(Color.WHITE, d.dark ? 26 : 90));
                    for (float x = -b.height(); x < b.width(); x += u * 2.4f) {
                        Path p = new Path();
                        p.moveTo(x, b.bottom);
                        p.lineTo(x + u, b.bottom);
                        p.lineTo(x + u + b.height() * 0.7f, b.top);
                        p.lineTo(x + b.height() * 0.7f, b.top);
                        p.close();
                        canvas.drawPath(p, paint);
                    }
                    break;
                case 3: // grid cyberpunk + glitch
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(1f);
                    paint.setColor(withAlpha(acc, 42));
                    for (float x = 0; x < b.width(); x += u) canvas.drawLine(x, 0, x, b.height(), paint);
                    for (float y = 0; y < b.height(); y += u) canvas.drawLine(0, y, b.width(), y, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(withAlpha(Color.rgb(255, 0, 200), 60));
                    canvas.drawRect(0, b.height() * 0.22f, b.width() * 0.5f, b.height() * 0.22f + dp(ctx, 3), paint);
                    paint.setColor(withAlpha(acc, 70));
                    canvas.drawRect(b.width() * 0.45f, b.height() * 0.74f, b.width(), b.height() * 0.74f + dp(ctx, 3), paint);
                    break;
                case 4: // titik-titik
                    paint.setColor(withAlpha(acc, 55));
                    for (float y = u / 2; y < b.height(); y += u)
                        for (float x = u / 2; x < b.width(); x += u)
                            canvas.drawCircle(x, y, dp(ctx, 3), paint);
                    break;
                case 5: // speedline manga dari tengah
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1, dp(ctx, 1.2f)));
                    paint.setColor(withAlpha(Color.BLACK, 46));
                    float cx = b.width() / 2f, cy = b.height() / 2f;
                    for (int i = 0; i < 48; i++) {
                        double a = i * Math.PI / 24.0;
                        float r1 = Math.min(b.width(), b.height()) * 0.34f;
                        float r2 = Math.max(b.width(), b.height());
                        canvas.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                                cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, paint);
                    }
                    break;
                default:
                    break;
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

    /** Running teks miring di background (tidak untuk Windows 10/95). */
    static final class RunningText extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String text;

        RunningText(Context c, String text) {
            super(c);
            this.text = text;
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(dp(c, 34));
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Def d = def(getContext());
            if (!d.running) return;
            paint.setColor(withAlpha(d.dark ? Color.WHITE : Color.BLACK, 26));
            float tw = paint.measureText(text);
            if (tw <= 0) return;
            float off = (SystemClock.uptimeMillis() / 28f) % tw;
            canvas.save();
            canvas.rotate(-16f, getWidth() / 2f, getHeight() / 2f);
            float stepY = dp(getContext(), 92);
            for (float y = -getHeight() * 0.4f; y < getHeight() * 1.5f; y += stepY) {
                float dir = ((int) (y / stepY) % 2 == 0) ? -off : off - tw;
                for (float x = dir - tw; x < getWidth() * 1.4f; x += tw) {
                    canvas.drawText(text, x, y, paint);
                }
            }
            canvas.restore();
            postInvalidateDelayed(50);
        }
    }
}
