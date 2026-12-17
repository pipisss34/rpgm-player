package com.rpgm.webview;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renderer subset SVG untuk latar tema Anime (assets/anime-bg-*.svg).
 * Mendukung elemen yang dipakai file itu: rect, circle, ellipse, polygon,
 * polyline, line, path (M/L/H/V/C/Q/Z absolut+relatif), text, dan
 * transform translate/rotate/scale pada g/elemen. Di-parse sekali lalu
 * di-cache; digambar diskala "slice" memenuhi bounds.
 */
final class SvgBg {
    private SvgBg() {
    }

    private static final Map<String, SvgBg> CACHE = new HashMap<>();
    private static final Pattern NUM = Pattern.compile(
            "[-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?");
    private static final Pattern CMD = Pattern.compile(
            "([MLHVCQZmlhvcqz])|([-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?)");

    private float vbW = 100, vbH = 100;
    private String asset = "";
    private final List<El> els = new ArrayList<>();
    // Hasil render per ukuran di-cache jadi bitmap: elemen SVG hanya
    // digambar sekali, frame berikutnya tinggal drawBitmap.
    private static final Map<String, Bitmap> BMP = new HashMap<>();

    private static final class El {
        String tag;
        final Map<String, String> at = new HashMap<>();
        String text = "";
        // transform warisan dari <g> pembungkus
        float tx, ty, rot, sx = 1, sy = 1;
    }

    static synchronized SvgBg load(Context c, String asset) {
        SvgBg hit = CACHE.get(asset);
        if (hit != null) return hit;
        try (InputStream in = c.getAssets().open(asset)) {
            SvgBg svg = parse(in);
            svg.asset = asset;
            CACHE.put(asset, svg);
            return svg;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    private static SvgBg parse(InputStream in) throws Exception {
        SvgBg svg = new SvgBg();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(in, "UTF-8");
        // stack transform <g>: [tx,ty,rot,sx,sy]
        List<float[]> stack = new ArrayList<>();
        stack.add(new float[]{0, 0, 0, 1, 1});
        int ev;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String tag = p.getName();
                Map<String, String> at = new HashMap<>();
                for (int i = 0; i < p.getAttributeCount(); i++) {
                    at.put(p.getAttributeName(i), p.getAttributeValue(i));
                }
                if ("svg".equals(tag)) {
                    float[] vb = nums(at.get("viewBox"));
                    if (vb.length == 4) {
                        svg.vbW = vb[2];
                        svg.vbH = vb[3];
                    }
                } else if ("g".equals(tag)) {
                    float[] parent = stack.get(stack.size() - 1);
                    float[] t = transform(at.get("transform"));
                    stack.add(new float[]{parent[0] + t[0], parent[1] + t[1],
                            parent[2] + t[2], parent[3] * t[3], parent[4] * t[4]});
                } else {
                    El el = new El();
                    el.tag = tag;
                    el.at.putAll(at);
                    float[] cur = stack.get(stack.size() - 1);
                    float[] own = transform(at.get("transform"));
                    el.tx = cur[0] + own[0];
                    el.ty = cur[1] + own[1];
                    el.rot = cur[2] + own[2];
                    el.sx = cur[3] * own[3];
                    el.sy = cur[4] * own[4];
                    if (svg.els.size() < 4000) svg.els.add(el);
                    if ("text".equals(tag)) {
                        StringBuilder sb = new StringBuilder();
                        int e2;
                        while ((e2 = p.next()) != XmlPullParser.END_TAG) {
                            if (e2 == XmlPullParser.TEXT) sb.append(p.getText());
                            if (e2 == XmlPullParser.END_DOCUMENT) break;
                        }
                        el.text = sb.toString();
                    }
                }
            } else if (ev == XmlPullParser.END_TAG && "g".equals(p.getName())) {
                if (stack.size() > 1) stack.remove(stack.size() - 1);
            }
        }
        return svg;
    }

    /** transform="translate(x y) rotate(a) scale(sx sy)" -> [tx,ty,rot,sx,sy] */
    private static float[] transform(String s) {
        float[] t = {0, 0, 0, 1, 1};
        if (s == null) return t;
        Matcher m = Pattern.compile("(translate|rotate|scale)\\(([^)]*)\\)").matcher(s);
        while (m.find()) {
            float[] n = nums(m.group(2));
            switch (m.group(1)) {
                case "translate":
                    if (n.length > 0) t[0] += n[0];
                    if (n.length > 1) t[1] += n[1];
                    break;
                case "rotate":
                    if (n.length > 0) t[2] += n[0];
                    break;
                case "scale":
                    if (n.length > 0) t[3] *= n[0];
                    t[4] *= n.length > 1 ? n[1] : (n.length > 0 ? n[0] : 1);
                    break;
            }
        }
        return t;
    }

    private static float[] nums(String s) {
        if (s == null) return new float[0];
        List<Float> out = new ArrayList<>();
        Matcher m = NUM.matcher(s);
        while (m.find()) {
            try {
                out.add(Float.parseFloat(m.group()));
            } catch (NumberFormatException ignored) {
            }
        }
        float[] r = new float[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return r;
    }

    private static float f(Map<String, String> at, String k, float def) {
        String v = at.get(k);
        if (v == null) return def;
        try {
            return Float.parseFloat(v.replace("px", "").trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int color(String s, int def) {
        if (s == null || "none".equals(s)) return def;
        try {
            return Color.parseColor(s.trim());
        } catch (IllegalArgumentException e) {
            return def;
        }
    }

    void draw(Canvas cv, Rect b) {
        if (b.width() <= 0 || b.height() <= 0 || vbW <= 0 || vbH <= 0) return;
        try {
            Bitmap bm = cachedBitmap(b.width(), b.height());
            if (bm != null) {
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                cv.drawBitmap(bm, null, b, p);
            } else {
                drawInner(cv, b);
            }
        } catch (RuntimeException | OutOfMemoryError ignored) {
            // SVG rusak tidak boleh mematikan launcher
        }
    }

    /** Render sekali per (asset, ukuran), dibatasi 1920px sisi terpanjang. */
    private Bitmap cachedBitmap(int w, int h) {
        float s = Math.min(1f, 1920f / Math.max(w, h));
        int rw = Math.max(1, Math.round(w * s));
        int rh = Math.max(1, Math.round(h * s));
        String key = asset + "|" + rw + "x" + rh;
        synchronized (BMP) {
            Bitmap hit = BMP.get(key);
            if (hit != null && !hit.isRecycled()) return hit;
            try {
                Bitmap bm = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888);
                drawInner(new Canvas(bm), new Rect(0, 0, rw, rh));
                if (BMP.size() > 8) BMP.clear();
                BMP.put(key, bm);
                return bm;
            } catch (RuntimeException | OutOfMemoryError e) {
                return null;
            }
        }
    }

    private void drawInner(Canvas cv, Rect b) {
        float scale = Math.max(b.width() / vbW, b.height() / vbH); // slice
        cv.save();
        cv.clipRect(b);
        cv.translate(b.left + (b.width() - vbW * scale) / 2f,
                b.top + (b.height() - vbH * scale) / 2f);
        cv.scale(scale, scale);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (El el : els) drawEl(cv, paint, el);
        cv.restore();
    }

    private void drawEl(Canvas cv, Paint paint, El el) {
        cv.save();
        cv.translate(el.tx, el.ty);
        if (el.rot != 0) cv.rotate(el.rot);
        if (el.sx != 1 || el.sy != 1) cv.scale(el.sx, el.sy);
        String fill = el.at.get("fill");
        String stroke = el.at.get("stroke");
        float fillOp = f(el.at, "fill-opacity", 1f);
        float strokeOp = f(el.at, "stroke-opacity", 1f);
        float op = f(el.at, "opacity", 1f);
        Path path = shape(el);
        if (path != null) {
            if (!"none".equals(fill)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color(fill, Color.BLACK));
                paint.setAlpha(alpha255(fillOp * op));
                cv.drawPath(path, paint);
            }
            if (stroke != null && !"none".equals(stroke)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(f(el.at, "stroke-width", 1f));
                paint.setColor(color(stroke, Color.BLACK));
                paint.setAlpha(alpha255(strokeOp * op));
                // stroke-dasharray: garis putus-putus (grid kertas tema
                // Comic/Brutal, vertikal putus-putus horizontal utuh)
                String dash = el.at.get("stroke-dasharray");
                if (dash != null && !"none".equals(dash)) {
                    java.util.List<Float> nums = new java.util.ArrayList<>();
                    Matcher m = NUM.matcher(dash);
                    while (m.find()) nums.add(Float.parseFloat(m.group()));
                    if (nums.size() >= 2) {
                        float[] iv = new float[nums.size() % 2 == 0
                                ? nums.size() : nums.size() * 2];
                        for (int i = 0; i < iv.length; i++) {
                            iv[i] = Math.max(0.1f, nums.get(i % nums.size()));
                        }
                        paint.setPathEffect(
                                new android.graphics.DashPathEffect(iv, 0));
                    }
                }
                cv.drawPath(path, paint);
                paint.setPathEffect(null);
            }
        } else if ("text".equals(el.tag)) {
            paint.setTextSize(f(el.at, "font-size", 16f));
            boolean bold = "bold".equals(el.at.get("font-weight"));
            boolean italic = "italic".equals(el.at.get("font-style"));
            String fam = el.at.get("font-family");
            Typeface base = fam != null && fam.contains("monospace")
                    ? Typeface.MONOSPACE
                    : fam != null && fam.contains("condensed")
                    ? Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                    : fam != null && fam.contains("serif") && !fam.contains("sans")
                    ? Typeface.SERIF : Typeface.SANS_SERIF;
            paint.setTypeface(Typeface.create(base,
                    bold && italic ? Typeface.BOLD_ITALIC
                            : bold ? Typeface.BOLD
                            : italic ? Typeface.ITALIC : Typeface.NORMAL));
            String anchor = el.at.get("text-anchor");
            paint.setTextAlign("middle".equals(anchor) ? Paint.Align.CENTER
                    : "end".equals(anchor) ? Paint.Align.RIGHT : Paint.Align.LEFT);
            float x = f(el.at, "x", 0), y = f(el.at, "y", 0);
            if (!"none".equals(fill)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color(fill, Color.BLACK));
                paint.setAlpha(alpha255(fillOp * op));
                cv.drawText(el.text, x, y, paint);
            }
            if (stroke != null && !"none".equals(stroke)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(f(el.at, "stroke-width", 1f));
                paint.setColor(color(stroke, Color.BLACK));
                paint.setAlpha(alpha255(strokeOp * op));
                cv.drawText(el.text, x, y, paint);
            }
        }
        cv.restore();
    }

    private static int alpha255(float v) {
        if (Float.isNaN(v)) return 255;
        return Math.max(0, Math.min(255, Math.round(255 * v)));
    }

    private Path shape(El el) {
        Path p = new Path();
        switch (el.tag) {
            case "rect": {
                float x = f(el.at, "x", 0), y = f(el.at, "y", 0);
                float w = f(el.at, "width", 0), h = f(el.at, "height", 0);
                float rx = f(el.at, "rx", 0);
                if (rx > 0) p.addRoundRect(x, y, x + w, y + h, rx, rx, Path.Direction.CW);
                else p.addRect(x, y, x + w, y + h, Path.Direction.CW);
                return p;
            }
            case "circle": {
                p.addCircle(f(el.at, "cx", 0), f(el.at, "cy", 0),
                        f(el.at, "r", 0), Path.Direction.CW);
                return p;
            }
            case "ellipse": {
                float cx = f(el.at, "cx", 0), cy = f(el.at, "cy", 0);
                float rx = f(el.at, "rx", 0), ry = f(el.at, "ry", 0);
                p.addOval(cx - rx, cy - ry, cx + rx, cy + ry, Path.Direction.CW);
                return p;
            }
            case "line":
                p.moveTo(f(el.at, "x1", 0), f(el.at, "y1", 0));
                p.lineTo(f(el.at, "x2", 0), f(el.at, "y2", 0));
                return p;
            case "polygon":
            case "polyline": {
                float[] n = nums(el.at.get("points"));
                for (int i = 0; i + 1 < n.length; i += 2) {
                    if (i == 0) p.moveTo(n[i], n[i + 1]);
                    else p.lineTo(n[i], n[i + 1]);
                }
                if ("polygon".equals(el.tag)) p.close();
                return p;
            }
            case "path":
                return parsePath(el.at.get("d"));
            default:
                return null;
        }
    }

    private Path parsePath(String d) {
        Path p = new Path();
        if (d == null) return p;
        List<String> tok = new ArrayList<>();
        Matcher m = CMD.matcher(d);
        while (m.find()) tok.add(m.group());
        float cx = 0, cy = 0, sx = 0, sy = 0;
        char cmd = 0;
        int i = 0;
        while (i < tok.size()) {
            String t = tok.get(i);
            if (t.length() == 1 && Character.isLetter(t.charAt(0))) {
                cmd = t.charAt(0);
                i++;
                if (cmd == 'Z' || cmd == 'z') {
                    p.close();
                    cx = sx;
                    cy = sy;
                    continue;
                }
            }
            boolean rel = Character.isLowerCase(cmd);
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    float x = num(tok, i++), y = num(tok, i++);
                    if (rel) { x += cx; y += cy; }
                    p.moveTo(x, y);
                    cx = sx = x;
                    cy = sy = y;
                    cmd = rel ? 'l' : 'L';
                    break;
                }
                case 'L': {
                    float x = num(tok, i++), y = num(tok, i++);
                    if (rel) { x += cx; y += cy; }
                    p.lineTo(x, y);
                    cx = x;
                    cy = y;
                    break;
                }
                case 'H': {
                    float x = num(tok, i++);
                    if (rel) x += cx;
                    p.lineTo(x, cy);
                    cx = x;
                    break;
                }
                case 'V': {
                    float y = num(tok, i++);
                    if (rel) y += cy;
                    p.lineTo(cx, y);
                    cy = y;
                    break;
                }
                case 'C': {
                    float x1 = num(tok, i++), y1 = num(tok, i++);
                    float x2 = num(tok, i++), y2 = num(tok, i++);
                    float x = num(tok, i++), y = num(tok, i++);
                    if (rel) {
                        x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy;
                    }
                    p.cubicTo(x1, y1, x2, y2, x, y);
                    cx = x;
                    cy = y;
                    break;
                }
                case 'Q': {
                    float x1 = num(tok, i++), y1 = num(tok, i++);
                    float x = num(tok, i++), y = num(tok, i++);
                    if (rel) {
                        x1 += cx; y1 += cy; x += cx; y += cy;
                    }
                    p.quadTo(x1, y1, x, y);
                    cx = x;
                    cy = y;
                    break;
                }
                default:
                    i++;
                    break;
            }
        }
        return p;
    }

    private float num(List<String> tok, int i) {
        if (i >= tok.size()) return 0;
        try {
            return Float.parseFloat(tok.get(i));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
