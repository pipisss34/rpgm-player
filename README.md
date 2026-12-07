# RPGM Player

Pemutar game **RPG Maker MV/MZ** untuk Android, dengan konsep seperti PPSSPP: aplikasinya satu, **game dipilih sendiri** dari penyimpanan HP. Tidak ada game yang ikut di dalam APK.

## Cara pakai

Tampilan launcher: landscape ala Game Space. Latar belakang berganti mengikuti gambar judul (`titles1`) game yang dipilih; geser deretan kartu di bawah, tap kartu terpilih untuk main.

1. Unduh APK terbaru di halaman **Releases** lalu pasang.
2. Buka aplikasi, tap **+ TAMBAH GAME**, pilih folder game (folder yang berisi `index.html`, atau yang punya subfolder `www` berisi `index.html`).
3. Geser kartu ke game yang diinginkan, tap **MAINKAN**. Tombol lain: **PENGATURAN** (per game), **PINTASAN** (ikon game di layar utama HP), **HAPUS**.

Game tidak disalin: dibaca langsung dari foldernya (jadi hemat penyimpanan). Jangan pindahkan/hapus foldernya selama masih dipakai.

> Android 11+ tidak mengizinkan memilih folder root penyimpanan, `Download` (akar), atau `Android/data`. Taruh game di folder biasa, misalnya `Documents/Game/NamaGame`.

## Fitur

- **Pengaturan per game**: nama tampilan, terjemahan (bahasa tujuan, sumber, pecah baris), sembunyikan tombol saat mulai, reset tata letak tombol.
- **Pintasan**: tombol PINTASAN membuat ikon game di layar utama; tahan ikon aplikasi untuk pintasan 4 game.
- Tombol virtual (D-pad, OK/BATAL/DASH/MENU, PGUP/PGDN, CTRL, TAB, KURSOR mouse virtual, baris ekstra).
- **Pengaturan tombol**: tahan ikon mata → *Pengaturan tombol*: ukuran, transparansi, getar, **Edit tata letak** (seret untuk memindah, `-`/`+` ubah ukuran, sembunyikan tombol tertentu), **Reset**. Tata letak disimpan **per game**.
- **Terjemahan otomatis** gaya MTool (Google Translate, perlu internet): tombol `...` → TERJEMAH. Bahasa tujuan, deteksi otomatis ja/en/zh, bisa dimatikan.
- Save game, localStorage, dan IndexedDB **terpisah per game**.
- Mode browser dengan shim `require`/`fs` untuk plugin yang butuh NW.js; suara `.ogg`/`.m4a` otomatis dicarikan pasangannya.
- Menu **Log error JS** untuk melacak masalah (termasuk file yang tidak ketemu, `[404]`).

## Batasan (beta)

- Hanya RPG Maker MV/MZ (HTML5). Game yang memaksa `child_process`, `nw.gui`, dll. tidak akan jalan penuh.
- Game yang dienkripsi dengan format khusus pihak ketiga belum didukung.
- Ini versi beta: lapor bug lewat **Issues** (sertakan nama game, engine, dan isi Log error JS).

Aplikasi ini tidak menyertakan atau mendistribusikan game apa pun. Mainkan hanya game yang kamu miliki/berhak pakai.

## Build sendiri (GitHub Actions)

```bash
bash push.sh rpgm-player          # buat repo publik + push
bash setup-signing.sh USER/rpgm-player   # sekali: isi Secrets keystore
```

Workflow membuat **pre-release** `beta-<nomor>` berisi APK di setiap push.

Secrets (diisi `setup-signing.sh`): `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Tanpa Secrets, APK ditandatangani debug key (jalan, tapi update antar-build bisa gagal menimpa).
Keystore **tidak boleh** di-commit (sudah di `.gitignore`); cadangkan file `~/rpgm-player-release.jks`.

Nama app / package ID: `config.properties`. Ikon: timpa `icon.png`.
