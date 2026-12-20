package com.rpgm.webview;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Membaca game langsung dari folder yang dipilih pengguna (Storage Access Framework).
 *
 * Daftar isi folder di-cache di memori dan di disk (files/saf-index). Tanpa cache
 * persisten, membuka satu file di img/pictures yang berisi belasan ribu file
 * memaksa SAF mendaftar seluruh folder itu pada setiap start dan pindah map.
 * Cache disk divalidasi dengan last-modified folder: bila folder berubah
 * (file ditambah/dihapus/diubah nama), daftarnya dibangun ulang sekali.
 */
final class SafGameSource implements GameSource {

    static final class Ent {
        String name;
        String docId;
        boolean dir;
        long size;
        long mtime;
    }

    /** Daftar anak satu folder + last-modified folder saat daftar itu dibuat. */
    static final class DirCache {
        long mtime;
        final Map<String, Ent> children = new HashMap<>();
    }

    private static final int CACHE_MAGIC = 0x5250474D; // "RPGM"
    private static final int CACHE_VERSION = 1;
    private static final String[] PREWARM_DIRS = {
            "/", "/js", "/js/plugins", "/data", "/img", "/img/pictures",
            "/img/characters", "/img/titles1", "/img/titles2", "/img/parallaxes",
            "/audio", "/audio/bgm", "/audio/bgs", "/audio/me", "/audio/se"
    };

    private final ContentResolver cr;
    private final Uri tree;
    private final String rootDoc;
    private final File cacheFile;
    private final Map<String, DirCache> cache = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();
    private final Map<String, DirCache> diskDirs = new HashMap<>();
    private volatile boolean diskLoaded;
    private final AtomicBoolean savePending = new AtomicBoolean();

    SafGameSource(Context ctx, Uri tree, String rootDocId) {
        Context app = ctx.getApplicationContext();
        this.cr = app.getContentResolver();
        this.tree = tree;
        this.rootDoc = rootDocId;
        this.cacheFile = cacheFileFor(app, tree, rootDocId);
    }

    String rootDocId() {
        return rootDoc;
    }

    private static File cacheFileFor(Context ctx, Uri tree, String rootDocId) {
        String key = tree + "|" + rootDocId;
        String name;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format(Locale.ROOT, "%02x", hash[i]));
            name = sb.toString();
        } catch (Exception e) {
            name = Integer.toHexString(key.hashCode());
        }
        return new File(new File(ctx.getFilesDir(), "saf-index"), name + ".bin");
    }

    /** Hapus cache indeks game ini (dipakai saat game dihapus / folder diganti). */
    static void clearCache(Context ctx, Uri tree, String rootDocId) {
        try {
            //noinspection ResultOfMethodCallIgnored
            cacheFileFor(ctx.getApplicationContext(), tree, rootDocId).delete();
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Cari akar game dari folder pilihan: folder itu sendiri atau subfolder "www" yang berisi index.html.
     * Null bila tidak ketemu.
     */
    static SafGameSource probe(Context ctx, Uri tree) {
        try {
            String top = DocumentsContract.getTreeDocumentId(tree);
            SafGameSource s = new SafGameSource(ctx, tree, top);
            if (s.length("/index.html") >= 0) return s;
            Ent w = s.resolve("/www");
            if (w != null && w.dir) {
                SafGameSource s2 = new SafGameSource(ctx, tree, w.docId);
                if (s2.length("/index.html") >= 0) return s2;
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    // ---------------------------------------------------------------- cache disk

    static void encodeCache(Map<String, DirCache> dirs, OutputStream raw) throws IOException {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(raw));
        out.writeInt(CACHE_MAGIC);
        out.writeInt(CACHE_VERSION);
        out.writeInt(dirs.size());
        for (Map.Entry<String, DirCache> d : dirs.entrySet()) {
            DirCache dc = d.getValue();
            out.writeUTF(d.getKey());
            synchronized (dc) {
                out.writeLong(dc.mtime);
                out.writeInt(dc.children.size());
                for (Ent e : dc.children.values()) {
                    out.writeUTF(e.name == null ? "" : e.name);
                    out.writeUTF(e.docId == null ? "" : e.docId);
                    out.writeBoolean(e.dir);
                    out.writeLong(e.size);
                    out.writeLong(e.mtime);
                }
            }
        }
        out.flush();
    }

    static Map<String, DirCache> decodeCache(InputStream raw) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
        if (in.readInt() != CACHE_MAGIC || in.readInt() != CACHE_VERSION) {
            throw new IOException("format cache tidak dikenal");
        }
        int dirCount = in.readInt();
        if (dirCount < 0 || dirCount > 10000) throw new IOException("cache rusak");
        Map<String, DirCache> dirs = new HashMap<>();
        for (int i = 0; i < dirCount; i++) {
            String docId = in.readUTF();
            DirCache dc = new DirCache();
            dc.mtime = in.readLong();
            int n = in.readInt();
            if (n < 0 || n > 200000) throw new IOException("cache rusak");
            for (int j = 0; j < n; j++) {
                Ent e = new Ent();
                e.name = in.readUTF();
                e.docId = in.readUTF();
                e.dir = in.readBoolean();
                e.size = in.readLong();
                e.mtime = in.readLong();
                if (!e.name.isEmpty()) dc.children.put(e.name.toLowerCase(Locale.ROOT), e);
            }
            dirs.put(docId, dc);
        }
        return dirs;
    }

    private void loadDisk() {
        if (diskLoaded) return;
        synchronized (diskDirs) {
            if (diskLoaded) return;
            diskLoaded = true;
            if (!cacheFile.isFile()) return;
            try (InputStream in = new FileInputStream(cacheFile)) {
                diskDirs.putAll(decodeCache(in));
            } catch (IOException | RuntimeException ignored) {
                diskDirs.clear();
            }
        }
    }

    private void scheduleSave() {
        if (!savePending.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                Map<String, DirCache> snapshot;
                synchronized (diskDirs) {
                    snapshot = new HashMap<>(diskDirs);
                }
                File parent = cacheFile.getParentFile();
                if (parent != null && !parent.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                File tmp = new File(parent, cacheFile.getName() + ".tmp" + Thread.currentThread().getId());
                try (OutputStream out = new FileOutputStream(tmp)) {
                    encodeCache(snapshot, out);
                }
                if (!tmp.renameTo(cacheFile)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                }
            } catch (IOException | RuntimeException ignored) {
            } finally {
                savePending.set(false);
            }
        }, "saf-index-save").start();
    }

    // ---------------------------------------------------------------- SAF query

    /** Metadata satu dokumen, atau null bila tidak terbaca. */
    private Ent metadata(String docId) {
        Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
        String[] cols = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
        try (Cursor c = cr.query(uri, cols, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            Ent e = new Ent();
            e.docId = c.getString(0);
            e.name = c.getString(1);
            e.dir = DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2));
            e.size = c.isNull(3) ? 0 : c.getLong(3);
            e.mtime = c.isNull(4) ? 0 : c.getLong(4);
            return e;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Map<String, Ent> children(String docId) {
        DirCache hit = cache.get(docId);
        if (hit != null) return hit.children;
        Object lock = locks.computeIfAbsent(docId, k -> new Object());
        synchronized (lock) {
            hit = cache.get(docId);
            if (hit != null) return hit.children;

            loadDisk();
            DirCache disk;
            synchronized (diskDirs) {
                disk = diskDirs.get(docId);
            }
            if (disk != null && disk.mtime > 0) {
                Ent meta = metadata(docId);
                if (meta != null && meta.dir && meta.mtime == disk.mtime) {
                    cache.put(docId, disk);
                    return disk.children;
                }
            }

            DirCache fresh = new DirCache();
            Ent meta = metadata(docId);
            fresh.mtime = meta == null ? 0 : meta.mtime;
            Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
            String[] cols = {
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
            };
            try (Cursor c = cr.query(kids, cols, null, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        Ent e = new Ent();
                        e.docId = c.getString(0);
                        e.name = c.getString(1);
                        e.dir = DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2));
                        e.size = c.isNull(3) ? 0 : c.getLong(3);
                        e.mtime = c.isNull(4) ? 0 : c.getLong(4);
                        if (e.name == null) continue;
                        String k = e.name.toLowerCase(Locale.ROOT);
                        if (!fresh.children.containsKey(k)) fresh.children.put(k, e);
                    }
                }
            } catch (RuntimeException ignored) {
                // izin dicabut / folder hilang: anggap kosong
            }
            cache.put(docId, fresh);
            synchronized (diskDirs) {
                diskDirs.put(docId, fresh);
            }
            scheduleSave();
            return fresh.children;
        }
    }

    private Ent resolve(String rel) {
        Ent cur = new Ent();
        cur.docId = rootDoc;
        cur.dir = true;
        if (rel == null) return null;
        for (String seg : rel.split("/")) {
            if (seg.isEmpty() || seg.equals(".")) continue;
            if (!cur.dir) return null;
            Ent next = children(cur.docId).get(seg.toLowerCase(Locale.ROOT));
            if (next == null) return null;
            cur = next;
        }
        return cur;
    }

    /**
     * Bangun/validasi cache folder yang paling sering dipakai, di background.
     * Folder pictures yang raksasa hanya mendaftar sekali; start berikutnya
     * cukup membaca cache disk dan memeriksa last-modified folder.
     */
    @Override
    public void prewarm() {
        loadDisk();
        for (String dir : PREWARM_DIRS) {
            try {
                Ent e = resolve(dir);
                if (e != null && e.dir) children(e.docId);
            } catch (RuntimeException ignored) {
            }
        }
    }

    @Override
    public InputStream open(String rel) throws IOException {
        Ent e = resolve(rel);
        if (e == null || e.dir) return null;
        InputStream in = cr.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, e.docId));
        if (in == null) throw new FileNotFoundException(rel);
        return in;
    }

    @Override
    public long length(String rel) {
        Ent e = resolve(rel);
        return (e == null || e.dir) ? -1 : e.size;
    }

    @Override
    public boolean isDirectory(String rel) {
        Ent e = resolve(rel);
        return e != null && e.dir;
    }

    @Override
    public String version(String rel, boolean fresh) {
        Ent e = resolve(rel);
        if (e == null || e.dir) return null;
        if (fresh) {
            Ent meta = metadata(e.docId);
            if (meta != null && !meta.dir) {
                e.size = meta.size;
                e.mtime = meta.mtime;
                scheduleSave();
            }
        }
        return e.size + "-" + e.mtime;
    }

    @Override
    public String[] list(String rel) {
        Ent e = resolve(rel);
        if (e == null || !e.dir) return null;
        Map<String, Ent> m = children(e.docId);
        String[] out = new String[m.size()];
        int i = 0;
        for (Ent x : m.values()) out[i++] = x.name;
        return out;
    }

    @Override
    public void write(String rel, byte[] bytes) throws IOException {
        Ent e = resolve(rel);
        if (e == null || e.dir) throw new FileNotFoundException(rel);
        Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, e.docId);
        try (OutputStream out = cr.openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Tidak bisa menulis " + rel);
            out.write(bytes);
        }
        // Perbarui entri ini saja; cache folder raksasa tidak ikut dibuang.
        e.size = bytes.length;
        e.mtime = System.currentTimeMillis();
        scheduleSave();
    }

    @Override
    public boolean create(String dirRel, String fileName, String mime, byte[] bytes) throws IOException {
        Ent dir = resolve(dirRel);
        if (dir == null || !dir.dir) return false;
        Uri parentUri = DocumentsContract.buildDocumentUriUsingTree(tree, dir.docId);
        Uri created = DocumentsContract.createDocument(cr, parentUri, mime, fileName);
        if (created == null) return false;
        try (OutputStream out = cr.openOutputStream(created, "wt")) {
            if (out == null) return false;
            out.write(bytes);
        }
        DirCache dc = cache.get(dir.docId);
        if (dc != null) {
            Ent e = new Ent();
            e.name = fileName;
            try {
                e.docId = DocumentsContract.getDocumentId(created);
            } catch (RuntimeException ignored) {
                e.docId = "";
            }
            e.dir = false;
            e.size = bytes.length;
            e.mtime = System.currentTimeMillis();
            synchronized (dc) {
                dc.children.put(fileName.toLowerCase(Locale.ROOT), e);
                dc.mtime = e.mtime;
            }
            scheduleSave();
        }
        return true;
    }

    /** Gambar kecil ikon game (icon/icon.png) bila ada. */
    byte[] readSmall(String rel, int maxBytes) {
        try (InputStream in = open(rel)) {
            if (in == null) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > maxBytes) return null;
            }
            return bos.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }
}
