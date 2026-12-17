package com.rpgm.webview;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Gambar sampul tiap game (dari gambar judul game), disimpan lokal supaya launcher cepat. */
final class GameCovers {
    private static final int MAX_W = 1280;

    private GameCovers() {
    }

    static File file(Context ctx, String id) {
        File d = new File(ctx.getFilesDir(), "covers");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return new File(d, id + ".jpg");
    }

    /** Ikon game (icon/icon.png) terpisah dari sampul title screen. */
    static File iconFile(Context ctx, String id) {
        return new File(file(ctx, id).getParentFile(), id + ".icon.png");
    }

    private static File noIconMarker(Context ctx, String id) {
        return new File(file(ctx, id).getParentFile(), id + ".noicon");
    }

    static boolean needsIcon(Context ctx, String id) {
        return !iconFile(ctx, id).isFile() && !noIconMarker(ctx, id).isFile();
    }

    /** Simpan ikon asli game; bila tidak ada, tandai supaya tidak dicoba terus. */
    private static void ensureIcon(Context ctx, String id, GameSource s, byte[] key) {
        if (!needsIcon(ctx, id)) return;
        byte[] d = readAny(s, "/icon/icon", key);
        Bitmap bm = d == null ? null : decode(d, 512);
        if (bm == null) {
            try (FileOutputStream m = new FileOutputStream(noIconMarker(ctx, id))) {
                m.write(1);
            } catch (IOException ignored) {
            }
            return;
        }
        try (FileOutputStream out = new FileOutputStream(iconFile(ctx, id))) {
            bm.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            iconFile(ctx, id).delete();
        } finally {
            bm.recycle();
        }
    }

    /** Muat ikon lokal (lebar maksimal maxW); null bila tidak ada. */
    static Bitmap loadIcon(Context ctx, String id, int maxW) {
        File f = iconFile(ctx, id);
        if (!f.isFile()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= maxW) ss *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = ss;
            return BitmapFactory.decodeFile(f.getPath(), o);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    static void delete(Context ctx, String id) {
        //noinspection ResultOfMethodCallIgnored
        file(ctx, id).delete();
        //noinspection ResultOfMethodCallIgnored
        titleMarker(ctx, id).delete();
        //noinspection ResultOfMethodCallIgnored
        iconFile(ctx, id).delete();
        //noinspection ResultOfMethodCallIgnored
        noIconMarker(ctx, id).delete();
    }

    static JSONObject readSystem(GameSource s) {
        try (InputStream in = s.open("/data/System.json")) {
            if (in == null) return null;
            String txt = new String(readAll(in), StandardCharsets.UTF_8);
            if (txt.startsWith("﻿")) txt = txt.substring(1);
            return new JSONObject(txt);
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            if (bos.size() > 12_000_000) break;
        }
        return bos.toByteArray();
    }

    private static byte[] readImg(GameSource s, String rel) {
        try (InputStream in = s.open(rel)) {
            return in == null ? null : readAll(in);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isImg(String n) {
        String l = n.toLowerCase(Locale.ROOT);
        return l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg")
                || l.endsWith(".webp") || isEnc(n);
    }

    /** File gambar terenkripsi bawaan RPG Maker MV (.rpgmvp) / MZ (.png_). */
    private static boolean isEnc(String n) {
        String l = n.toLowerCase(Locale.ROOT);
        return l.endsWith(".rpgmvp") || l.endsWith(".png_");
    }

    private static byte[] keyOf(JSONObject sys) {
        if (sys == null) return null;
        String k = sys.optString("encryptionKey", "");
        if (k.length() < 32) return null;
        try {
            byte[] out = new byte[16];
            for (int i = 0; i < 16; i++) {
                out[i] = (byte) Integer.parseInt(k.substring(i * 2, i * 2 + 2), 16);
            }
            return out;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 16 byte header palsu dibuang, 16 byte pertama di-XOR dengan kunci. */
    private static byte[] decrypt(byte[] d, byte[] key) {
        if (d == null || key == null || d.length <= 32) return null;
        byte[] out = new byte[d.length - 16];
        System.arraycopy(d, 16, out, 0, out.length);
        for (int i = 0; i < 16; i++) out[i] ^= key[i];
        return out;
    }

    /** Baca gambar tanpa ekstensi: coba .png, lalu .rpgmvp dan .png_ (didekripsi). */
    private static byte[] readAny(GameSource s, String base, byte[] key) {
        byte[] d = readImg(s, base + ".png");
        if (d != null) return d;
        d = decrypt(readImg(s, base + ".rpgmvp"), key);
        if (d != null) return d;
        return decrypt(readImg(s, base + ".png_"), key);
    }

    /** Gambar terbesar (piksel) di folder, utamakan nama mengandung "title". */
    private static byte[] bestIn(GameSource s, String dir, byte[] key) {
        String[] names = s.list(dir);
        if (names == null) return null;
        byte[] best = null;
        long bestScore = -1;
        for (String n : names) {
            if (!isImg(n)) continue;
            byte[] d = readImg(s, dir + "/" + n);
            if (isEnc(n)) d = decrypt(d, key);
            if (d == null) continue;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) continue;
            long score = (long) o.outWidth * o.outHeight;
            if (n.toLowerCase(Locale.ROOT).contains("title")) score *= 4;
            if (score > bestScore) { bestScore = score; best = d; }
        }
        return best;
    }

    private static File titleMarker(Context ctx, String id) {
        return new File(file(ctx, id).getParentFile(), id + ".title");
    }

    /** True bila sampul cache belum berasal dari title screen (masih ikon). */
    static boolean needsTitle(Context ctx, String id) {
        return !titleMarker(ctx, id).isFile();
    }

    /**
     * Sampul = gambar title screen game, bukan ikon/logo kecil.
     * Urutan: title1Name/title2Name dari System.json (digabung seperti
     * title screen MV/MZ), gambar terbesar img/titles1 + titles2,
     * title/cover di root dan img/. Cache ikon lama ditimpa begitu title
     * ketemu; ikon hanya fallback terakhir.
     */
    static boolean ensure(Context ctx, GameStore.Game g, GameSource s) {
        File f = file(ctx, g.id);
        JSONObject sys = readSystem(s);
        byte[] key = keyOf(sys);
        ensureIcon(ctx, g.id, s, key);
        if (f.isFile() && f.length() > 0 && !needsTitle(ctx, g.id)) return true;
        byte[] t1 = null, t2 = null;
        if (sys != null) {
            String a = sys.optString("title1Name", "");
            String b = sys.optString("title2Name", "");
            if (!a.isEmpty()) t1 = readAny(s, "/img/titles1/" + a, key);
            if (!b.isEmpty()) t2 = readAny(s, "/img/titles2/" + b, key);
        }
        if (t1 == null) t1 = bestIn(s, "/img/titles1", key);
        if (t2 == null) t2 = bestIn(s, "/img/titles2", key);
        if (t1 == null) {
            for (String rel : new String[]{"/title.png", "/title.jpg", "/cover.png",
                    "/cover.jpg", "/img/title.png", "/img/cover.png",
                    "/img/pictures/Title.png"}) {
                t1 = readImg(s, rel);
                if (t1 != null) break;
            }
        }
        boolean fromTitle = t1 != null;
        byte[] data = fromTitle ? t1 : readImg(s, "/icon/icon.png");
        if (data == null) return f.isFile();
        Bitmap bm = decode(data, MAX_W);
        if (bm == null) return f.isFile();
        if (fromTitle && t2 != null) {
            Bitmap over = decode(t2, MAX_W);
            if (over != null) {
                Bitmap out = Bitmap.createBitmap(bm.getWidth(), bm.getHeight(),
                        Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(out);
                cv.drawBitmap(bm, 0, 0, null);
                cv.drawBitmap(over, null,
                        new RectF(0, 0, bm.getWidth(), bm.getHeight()), null);
                bm.recycle();
                over.recycle();
                bm = out;
            }
        }
        try (FileOutputStream out = new FileOutputStream(f)) {
            bm.compress(Bitmap.CompressFormat.JPEG, 88, out);
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            return false;
        } finally {
            bm.recycle();
        }
        if (fromTitle) {
            try (FileOutputStream m = new FileOutputStream(titleMarker(ctx, g.id))) {
                m.write(1);
            } catch (IOException ignored) {
            }
        }
        return true;
    }

    static Bitmap decode(byte[] d, int maxW) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= maxW) ss *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = ss;
            return BitmapFactory.decodeByteArray(d, 0, d.length, o);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** Muat sampul lokal dengan lebar maksimal maxW; null bila tidak ada. */
    static Bitmap load(Context ctx, String id, int maxW) {
        File f = file(ctx, id);
        if (!f.isFile()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= maxW) ss *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = ss;
            return BitmapFactory.decodeFile(f.getPath(), o);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** Potongan persegi tengah, untuk ikon pintasan. */
    static Bitmap square(Bitmap src, int size) {
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight();
        int side = Math.min(w, h);
        Rect from = new Rect((w - side) / 2, (h - side) / 2, (w - side) / 2 + side, (h - side) / 2 + side);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(src, from, new Rect(0, 0, size, size), null);
        return out;
    }
}
