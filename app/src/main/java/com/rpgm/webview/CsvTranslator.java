package com.rpgm.webview;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Terjemahan file CSV game (dialog yang disimpan plugin di .csv, bukan di
 * event 401). Diterjemahkan di sumbernya saat file dimuat game, jadi dialog
 * CSV ikut tertranslate apa pun jendela yang menampilkannya — hook dialog
 * trans.js tidak selalu kena karena plugin CSV sering menggambar sendiri.
 *
 * Yang dijaga: baris header, id/kode/nama file/path, kode kontrol RPG Maker
 * (\C[2], \N[1], \n harfiah, dst.), struktur kolom dan quoting CSV.
 * Sel dikirim berkelompok (dipisah baris @@@) supaya CSV dialog ribuan baris
 * tidak jadi ribuan request; hasil yang jumlahnya tidak cocok jatuh ke
 * kirim satu-satu. Hasil disimpan di cache pemanggil.
 */
final class CsvTranslator {

    interface Fetcher {
        Res fetch(String text, String tl);
    }

    /** Progres untuk indikator muatan: sel selesai dari total sel baru. */
    interface Progress {
        void onProgress(int doneCells, int totalCells);
    }

    static final class Res {
        boolean ok;
        String text = "";
        String src = "";
        int code;
    }

    static final class Out {
        String csv;
        int cells;       // sel yang layak diterjemahkan
        int translated;  // sel yang berubah
        int failed;      // sel yang gagal / kehabisan waktu (teks asli dipertahankan)
        boolean cacheDirty;
    }

    private static final String SEP = "\u0001";
    private static final String BATCH_SEP = "\n@@@\n";
    private static final Pattern PROT = Pattern.compile(
            "\\\\[A-Za-z]+\\[[^\\]]*\\]|\\\\[\\{\\}\\.\\|\\!\\>\\<\\^\\$]"
                    + "|\\\\[nN][cClLrR]?<[^>]*>|\\\\\\\\|\\\\[nr]"
                    + "|</?[A-Za-z][^>\\n]{0,30}>");
    private static final Pattern KANA = Pattern.compile("[\\u3040-\\u30ff\\uff66-\\uff9f]");
    private static final Pattern HAN = Pattern.compile("[\\u3400-\\u9fff\\uf900-\\ufaff]");
    private static final Pattern HANGUL = Pattern.compile("[\\uac00-\\ud7af]");
    private static final Pattern LATIN = Pattern.compile("[A-Za-z]");
    private static final Pattern IDENT = Pattern.compile("^[A-Za-z0-9_./\\\\:\\-]+$");
    private static final Pattern FILELIKE = Pattern.compile(
            "(?i).*\\.(png|jpg|jpeg|gif|ogg|m4a|mp3|wav|json|js|csv|txt|webp|mp4|webm)$");
    private static final Pattern ID_WORDS = Pattern.compile(
            "(?i)\\b(yang|dan|dengan|tidak|aku|kamu|kau|ini|itu|untuk|dari|ada|akan|saya|mereka|kita|bisa|apa|jangan|sudah|belum|punya|atau|kalau|karena|dalam)\\b");
    private static final String[] HEADERS = {
            "id", "key", "name", "text", "dialog", "dialogue", "message", "speaker",
            "actor", "face", "note", "desc", "description", "label", "value", "type",
            "command", "event", "scene", "chapter", "line", "content", "en", "ja", "jp", "id_text"};

    private CsvTranslator() {
    }

    static String key(String tl, String raw) {
        return tl + SEP + raw;
    }

    /** Sel ini layak diterjemahkan? (penyaring lokal, sama semangatnya dengan trans.js) */
    static boolean worth(String raw, String tl, Set<String> srcLangs) {
        if (raw == null) return false;
        String t = raw.trim();
        if (t.length() < 2 || t.length() > 1500) return false;
        String body = protect(t).body.replaceAll("\\{\\d+\\}", "").trim();
        if (body.length() < 2) return false;
        if (body.contains("://") || FILELIKE.matcher(body).matches()) return false;
        boolean kana = KANA.matcher(body).find();
        boolean han = HAN.matcher(body).find();
        if (HANGUL.matcher(body).find() && !kana && !han) return false;
        if (kana) return srcLangs.contains("ja");
        if (han) return srcLangs.contains("ja") || srcLangs.contains("zh");
        if (!LATIN.matcher(body).find()) return false;
        if (!srcLangs.contains("en")) return false;
        // Satu token ASCII = id/enum/nama file/variabel, bukan dialog.
        if (IDENT.matcher(body).matches()) return false;
        String[] words = body.split("\\s+");
        if (words.length < 2) return false;
        if ("id".equals(tl)) {
            Matcher m = ID_WORDS.matcher(body);
            int hit = 0;
            while (m.find()) hit++;
            if (hit * 5 >= words.length) return false; // sudah Indonesia
        }
        return true;
    }

    private static final class Protected {
        String body;
        List<String> arr = new ArrayList<>();
    }

    static Protected protect(String t) {
        Protected p = new Protected();
        Matcher m = PROT.matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            p.arr.add(m.group());
            m.appendReplacement(sb, Matcher.quoteReplacement("{" + p.arr.size() + "}"));
        }
        m.appendTail(sb);
        p.body = sb.toString();
        return p;
    }

    /** Null bila ada placeholder yang hilang di hasil terjemahan. */
    static String restore(String s, List<String> arr) {
        Matcher m = Pattern.compile("\\{\\s*(\\d+)\\s*\\}").matcher(s);
        StringBuffer sb = new StringBuffer();
        int used = 0;
        while (m.find()) {
            int i = Integer.parseInt(m.group(1)) - 1;
            if (i < 0 || i >= arr.size()) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
            } else {
                used++;
                m.appendReplacement(sb, Matcher.quoteReplacement(arr.get(i)));
            }
        }
        m.appendTail(sb);
        return used < arr.size() ? null : sb.toString();
    }

    // ------------------------------------------------------------ CSV parse/emit

    static char detectDelim(String csv) {
        int nl = csv.indexOf('\n');
        String first = nl < 0 ? csv : csv.substring(0, nl);
        char best = ',';
        int bestN = -1;
        for (char d : new char[]{',', ';', '\t'}) {
            int n = 0;
            boolean q = false;
            for (int i = 0; i < first.length(); i++) {
                char c = first.charAt(i);
                if (c == '"') q = !q;
                else if (c == d && !q) n++;
            }
            if (n > bestN) {
                bestN = n;
                best = d;
            }
        }
        return best;
    }

    static List<List<String>> parse(String csv, char delim) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQ = false;
        boolean dirty = false; // baris ini punya isi/koma
        int i = 0, n = csv.length();
        while (i < n) {
            char c = csv.charAt(i);
            if (inQ) {
                if (c == '"') {
                    if (i + 1 < n && csv.charAt(i + 1) == '"') {
                        cur.append('"');
                        i += 2;
                    } else {
                        inQ = false;
                        i++;
                    }
                } else {
                    cur.append(c);
                    i++;
                }
            } else if (c == '"' && cur.length() == 0) {
                inQ = true;
                dirty = true;
                i++;
            } else if (c == delim) {
                row.add(cur.toString());
                cur.setLength(0);
                dirty = true;
                i++;
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < n && csv.charAt(i + 1) == '\n') i++;
                row.add(cur.toString());
                cur.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
                dirty = false;
                i++;
            } else {
                cur.append(c);
                dirty = true;
                i++;
            }
        }
        if (dirty || cur.length() > 0 || !row.isEmpty()) {
            row.add(cur.toString());
            rows.add(row);
        }
        return rows;
    }

    static String emit(List<List<String>> rows, char delim) {
        StringBuilder sb = new StringBuilder();
        for (List<String> row : rows) {
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) sb.append(delim);
                String v = row.get(j);
                boolean quote = v.indexOf(delim) >= 0 || v.indexOf('"') >= 0
                        || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0
                        || (!v.isEmpty() && (Character.isWhitespace(v.charAt(0))
                        || Character.isWhitespace(v.charAt(v.length() - 1))));
                if (quote) sb.append('"').append(v.replace("\"", "\"\"")).append('"');
                else sb.append(v);
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Baris pertama header kolom? Header tidak boleh diterjemahkan (plugin mencarinya). */
    static boolean isHeader(List<String> row) {
        int nonEmpty = 0;
        boolean known = false;
        for (String c : row) {
            String t = c.trim();
            if (t.isEmpty()) continue;
            nonEmpty++;
            if (!t.matches("[A-Za-z0-9_ .\\-]{1,30}")) return false;
            String low = t.toLowerCase(Locale.ROOT);
            for (String h : HEADERS) if (h.equals(low)) known = true;
        }
        if (nonEmpty == 0) return false;
        // Semua sel token pendek ASCII: header, atau baris data id saja.
        // Dikenali sebagai header hanya bila ada nama kolom yang dikenal,
        // atau tidak ada sel yang berupa kalimat.
        if (known) return true;
        for (String c : row) if (c.trim().contains(" ")) return false;
        return nonEmpty >= 2;
    }

    // ------------------------------------------------------------ terjemahan

    /**
     * Terjemahkan sel CSV yang layak. Cache dipakai dan diperbarui di tempat
     * (kunci key(tl, teks asli)). Lewat deadlineMs, sel sisanya dibiarkan asli.
     */
    static Out translate(String csv, String tl, Set<String> srcLangs,
                         Map<String, String> cache, Fetcher fetcher, long deadlineMs) {
        return translate(csv, tl, srcLangs, cache, fetcher, deadlineMs, null);
    }

    static Out translate(String csv, String tl, Set<String> srcLangs,
                         Map<String, String> cache, Fetcher fetcher, long deadlineMs,
                         Progress progress) {
        Out out = new Out();
        char delim = detectDelim(csv);
        List<List<String>> rows = parse(csv, delim);
        if (rows.isEmpty()) {
            out.csv = csv;
            return out;
        }
        int startRow = isHeader(rows.get(0)) ? 1 : 0;

        // kumpulkan sel unik yang layak dan belum ada di cache
        Map<String, String> done = new HashMap<>(); // teks asli -> hasil
        LinkedHashMap<String, Boolean> todo = new LinkedHashMap<>();
        for (int r = startRow; r < rows.size(); r++) {
            for (String cell : rows.get(r)) {
                if (!worth(cell, tl, srcLangs)) continue;
                out.cells++;
                String cached = cache.get(key(tl, cell));
                if (cached != null) done.put(cell, cached);
                else todo.put(cell, Boolean.TRUE);
            }
        }

        if (!todo.isEmpty()) {
            if (progress != null) progress.onProgress(0, todo.size());
            List<List<String>> chunks = chunk(new ArrayList<>(todo.keySet()));
            ExecutorService pool = Executors.newFixedThreadPool(3);
            try {
                List<Future<Map<String, String>>> futs = new ArrayList<>();
                for (List<String> ch : chunks) {
                    futs.add(pool.submit((Callable<Map<String, String>>) () ->
                            translateChunk(ch, tl, srcLangs, fetcher)));
                }
                int doneCells = 0;
                for (int fi = 0; fi < futs.size(); fi++) {
                    Future<Map<String, String>> f = futs.get(fi);
                    long left = deadlineMs - System.currentTimeMillis();
                    Map<String, String> got = null;
                    try {
                        got = left > 0 ? f.get(left, TimeUnit.MILLISECONDS) : null;
                    } catch (Exception e) {
                        got = null;
                    }
                    doneCells += chunks.get(fi).size();
                    if (progress != null) progress.onProgress(doneCells, todo.size());
                    if (got == null) {
                        f.cancel(true);
                        continue;
                    }
                    for (Map.Entry<String, String> e : got.entrySet()) {
                        done.put(e.getKey(), e.getValue());
                        cache.put(key(tl, e.getKey()), e.getValue());
                        out.cacheDirty = true;
                    }
                }
            } finally {
                pool.shutdownNow();
            }
        }

        for (int r = startRow; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            for (int j = 0; j < row.size(); j++) {
                String cell = row.get(j);
                if (!worth(cell, tl, srcLangs)) continue;
                String v = done.get(cell);
                if (v == null) out.failed++;
                else if (!v.equals(cell)) {
                    row.set(j, v);
                    out.translated++;
                }
            }
        }
        out.csv = emit(rows, delim);
        return out;
    }

    private static List<List<String>> chunk(List<String> cells) {
        List<List<String>> chunks = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        int len = 0;
        for (String c : cells) {
            int add = c.length() + BATCH_SEP.length();
            if (!cur.isEmpty() && (len + add > 1200 || cur.size() >= 24)) {
                chunks.add(cur);
                cur = new ArrayList<>();
                len = 0;
            }
            cur.add(c);
            len += add;
        }
        if (!cur.isEmpty()) chunks.add(cur);
        return chunks;
    }

    private static Map<String, String> translateChunk(List<String> cells, String tl,
                                                      Set<String> srcLangs, Fetcher fetcher) {
        Map<String, String> out = new HashMap<>();
        if (cells.size() == 1) {
            String v = translateOne(cells.get(0), tl, srcLangs, fetcher);
            if (v != null) out.put(cells.get(0), v);
            return out;
        }
        List<Protected> prots = new ArrayList<>();
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            Protected p = protect(cells.get(i));
            prots.add(p);
            if (i > 0) joined.append(BATCH_SEP);
            joined.append(p.body.replace('\n', ' '));
        }
        Res r = fetcher.fetch(joined.toString(), tl);
        if (r != null && r.ok && srcAllowed(r.src, tl, srcLangs)) {
            String[] parts = r.text.split("\\s*@@@\\s*", -1);
            if (parts.length == cells.size()) {
                for (int i = 0; i < cells.size(); i++) {
                    String v = restore(parts[i].trim(), prots.get(i).arr);
                    out.put(cells.get(i), (v == null || v.trim().isEmpty()) ? cells.get(i) : v);
                }
                return out;
            }
        } else if (r != null && r.ok) {
            // bahasa sumber tidak dipilih / sudah bahasa tujuan: jangan kirim ulang
            for (String c : cells) out.put(c, c);
            return out;
        }
        // batch gagal / jumlah tidak cocok: satu-satu
        for (String c : cells) {
            String v = translateOne(c, tl, srcLangs, fetcher);
            if (v != null) out.put(c, v);
        }
        return out;
    }

    private static boolean srcAllowed(String src, String tl, Set<String> srcLangs) {
        String s = src == null ? "" : src.toLowerCase(Locale.ROOT);
        String code = s.startsWith("zh") ? "zh" : s.split("-")[0];
        String tbase = tl.toLowerCase(Locale.ROOT).split("-")[0];
        return !code.equals(tbase) && srcLangs.contains(code);
    }

    /** Hasil terjemahan (boleh sama dengan asli), null bila gagal jaringan. */
    private static String translateOne(String cell, String tl, Set<String> srcLangs, Fetcher fetcher) {
        Protected p = protect(cell);
        String body = p.body.replace('\n', ' ').trim();
        if (body.replaceAll("\\{\\d+\\}", "").trim().isEmpty()) return cell;
        Res r = fetcher.fetch(body, tl);
        if (r == null || !r.ok) return null;
        if (!srcAllowed(r.src, tl, srcLangs)) return cell;
        String v = restore(r.text.trim(), p.arr);
        return (v == null || v.trim().isEmpty()) ? cell : v;
    }
}
