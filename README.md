# RPGM Player

<p align="center"><img src="banner.svg" alt="RPGM Player — emulator RPG Maker MV/MZ untuk Android" width="100%"></p>

[![Build APK](https://img.shields.io/github/actions/workflow/status/pipisss34/rpgm-player/build.yml?branch=main&label=build&logo=github)](https://github.com/pipisss34/rpgm-player/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/pipisss34/rpgm-player?label=release&logo=github)](https://github.com/pipisss34/rpgm-player/releases)
[![Downloads](https://img.shields.io/github/downloads/pipisss34/rpgm-player/total?label=downloads&logo=github)](https://github.com/pipisss34/rpgm-player/releases)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](https://github.com/pipisss34/rpgm-player/releases)
[![RPG Maker MV/MZ](https://img.shields.io/badge/RPG%20Maker-MV%20%2F%20MZ-blue)](https://github.com/pipisss34/rpgm-player)

Pemutar game **RPG Maker MV/MZ** untuk Android, dengan konsep seperti PPSSPP: aplikasinya satu, **game dipilih sendiri** dari penyimpanan HP. Tidak ada game yang ikut di dalam APK.

## Cara pakai

Tampilan launcher: landscape ala Game Space. Latar belakang berganti mengikuti gambar judul (`titles1`) game yang dipilih; geser deretan kartu di bawah, tap kartu terpilih untuk main.

1. Unduh APK terbaru di halaman **Releases** lalu pasang.
2. Buka aplikasi, tap **+ TAMBAH GAME**, pilih folder game (folder yang berisi `index.html`, atau yang punya subfolder `www` berisi `index.html`).
3. Geser kartu ke game yang diinginkan, tap **MAINKAN**. Tombol lain: **PENGATURAN** (per game), **PINTASAN** (ikon game di layar utama HP), **HAPUS**.

Game tidak disalin: dibaca langsung dari foldernya (jadi hemat penyimpanan). Jangan pindahkan/hapus foldernya selama masih dipakai. Kalau foldernya hilang/dipindah, kartunya otomatis abu-abu dengan badge **FOLDER TIDAK DITEMUKAN** (tidak dihapus dari daftar); klik kartunya untuk popup **Cari & pilih folder** (data simpanan dan pengaturan tetap dipakai) atau **Hapus game**.

> Android 11+ tidak mengizinkan memilih folder root penyimpanan, `Download` (akar), atau `Android/data`. Taruh game di folder biasa, misalnya `Documents/Game/NamaGame`.

## Fitur

- **Pengaturan per game**: nama tampilan, terjemahan (bahasa tujuan, sumber, pecah baris), sembunyikan tombol saat mulai, reset tata letak tombol.
- **Pintasan**: tombol PINTASAN membuat ikon game di layar utama; tahan ikon aplikasi untuk pintasan 4 game.
- Tombol virtual (D-pad, OK/BATAL/DASH/MENU, PGUP/PGDN, CTRL, TAB, KURSOR mouse virtual, baris ekstra).
- **Pengaturan tombol**: tahan ikon mata → *Pengaturan tombol*: ukuran, transparansi, getar, **Edit tata letak** (seret untuk memindah, `-`/`+` ubah ukuran, sembunyikan tombol tertentu), **Reset**. Tata letak disimpan **per game**.
- **Terjemahan otomatis** gaya MTool (Google Translate, perlu internet): tombol `...` → TERJEMAH. Bahasa tujuan, deteksi otomatis ja/en/zh, bisa dimatikan.
- **Semua teks di layar**: selain hook dialog/UI biasa, teks yang digambar plugin sendiri (mis. dialog dari file CSV) ditangkap lewat `fillText`/`strokeText`, `PIXI.Text`, dan teks DOM, lalu diterjemahkan per dialog yang sedang dimainkan (hasil di cache). File game tidak diubah dan tidak ada muatan/progres di awal. Teks yang berupa gambar (sprite) tidak bisa diterjemahkan.
- **UI liquid glass** hanya di launcher player (latar gambar judul ter-blur + zoom pelan, panel/pill/kartu kaca, kilau specular, sapuan cahaya di kartu fokus, efek tekan membal, dialog launcher kaca dengan blur latar Android 12+). UI di dalam game, termasuk tombol virtual dan menu dalam game, tidak diubah.
- **Plugin Manager (beta)**: dari kartu game di launcher sebelum main (atau menu di dalam game), setara Plugin Manager RPG Maker PC — daftar plugin `js/plugins.js` dengan ON/OFF, urutan naik/turun, deskripsi/author/version dari header plugin, bantuan `@help`, edit parameter sesuai `@type` (boolean, select/combo, number, note, teks), cari plugin, tambah plugin, edit file plugin. Hasil disimpan ke overlay aplikasi, **file asli game tidak diubah**; ada Reset ke asli. Berlaku saat game dibuka (ulang).
- Save game, localStorage, dan IndexedDB **terpisah per game**.
- Mode browser dengan shim `require`/`fs` untuk plugin yang butuh NW.js; suara `.ogg`/`.m4a` otomatis dicarikan pasangannya.
- Menu **Log error JS** untuk melacak masalah (termasuk file yang tidak ketemu, `[404]`).

## Plugin Manager (beta)

Di kartu game pada launcher ada tombol **Plugin Manager** dengan label
**BETA** kecil di atasnya, jadi plugin bisa diatur sebelum game dimainkan
(juga tetap bisa dari menu di dalam game). Isinya meniru Plugin Manager
RPG Maker PC:

- Daftar plugin dari `js/plugins.js`: nama, deskripsi (`@plugindesc`),
  author, dan version dari header file plugin.
- Switch **ON/OFF** tiap plugin dan tombol **↑/↓** untuk mengubah urutan
  muat (urutan berpengaruh di RPG Maker).
- Ketuk plugin untuk detail: bantuan `@help` dan **parameter** yang bisa
  diedit sesuai `@type`-nya — boolean jadi switch ON/OFF, select/combo
  jadi pilihan, number jadi isian angka, note jadi teks banyak baris,
  tipe lain (file, struct, array) diedit sebagai teks mentah.
- Kotak **cari** untuk menyaring daftar plugin yang panjang.
- **Tambah plugin** baru dan **Edit file** plugin.
- Tombol **Simpan/Batal** yang jelas: perubahan belum tersimpan tidak
  diterapkan. Hasil simpan masuk ke **overlay aplikasi**
  (`files/plugin-overlay/<game>/`), disajikan menggantikan `plugins.js`
  asli saat game jalan — **file asli di folder game tidak diubah**.
  **Reset ke asli** menghapus overlay dan mengembalikan plugin bawaan.
- Perubahan berlaku saat game dibuka (ulang), karena `plugins.js`
  dibaca game saat boot.

## Auto word wrap & splash

Dialog yang panjang sekarang dibungkus otomatis oleh plugin khusus per
engine, bukan lagi hanya mengandalkan `trans.js`:

- Game **MV** -> `app/src/main/assets/autowrap-mv.js`
  (Cakmantl_AutoWordWrap, ringan, tanpa parameter).
- Game **MZ** -> `app/src/main/assets/autowrap-mz.js`
  (Phileas_TextWrap v1.1.7, MIT, dengan perbaikan bug `\n` dan
  `_nextTexts` untuk `$gameMessage` yang sudah ada).
- `autowrap.js` mendeteksi engine dari `Utils.RPGMAKER_NAME`
  (bukan menebak dari `processNormalCharacter`), dan tidak memasang
  dobel kalau game sudah punya plugin wrap sendiri di `plugins.js`.
  `trans.js` tetap jadi pengaman per-karakter di `Window_Message`:
  kalau plugin di atas sudah membungkus dengan benar, pengaman itu
  diam saja; kalau plugin itu gagal mengukur (font / lebar jendela),
  pengaman itulah yang membungkus saat render.
- Pengaturan per game **"Pecah baris dialog otomatis"** tetap
  dihormati. Mematikan/menyalakan saat game jalan diteruskan ke
  autowrap lewat `__trSettings`; kalau baru dimatikan, mulai ulang
  game supaya hook-nya ikut berubah.

Splash screen (`app/src/main/assets/splash.js`, universal MV/MZ)
hanya tampil kalau game punya gambar splash, misal
`www/splash/cakman.png` (MZ) atau `splash/cakman.png` (MV). Kalau
gambar tidak ada, atau game sudah punya plugin splash sendiri,
player langsung ke Title tanpa splash. Daftar gambar, timing, dan
`contain`/`cover` diatur di atas file `splash.js`.

Kenapa dulu kadang bisa kadang tidak: `trans.js` hanya membungkus
teks yang sudah diterjemahkan, menebak MV/MZ dari bentuk
`processCharacter`, dan bisa bentrok dengan plugin wrap bawaan game.
Tiga penyebab itu sekarang ditangani di `autowrap.js`.

## Batasan

- Hanya RPG Maker MV/MZ (HTML5). Game yang memaksa `child_process`, `nw.gui`, dll. tidak akan jalan penuh.
- Game yang dienkripsi dengan format khusus pihak ketiga belum didukung.
- Lapor bug lewat **Issues** (sertakan nama game, engine, dan isi Log error JS).

Aplikasi ini tidak menyertakan atau mendistribusikan game apa pun. Mainkan hanya game yang kamu miliki/berhak pakai.

## Build sendiri (GitHub Actions)

```bash
bash push.sh rpgm-player          # buat repo publik + push
bash setup-signing.sh USER/rpgm-player   # sekali: isi Secrets keystore
```

Workflow membuat **release** versi stabil `v1.0.<nomor>` berisi APK di setiap push.

Secrets (diisi `setup-signing.sh`): `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Tanpa Secrets, APK ditandatangani debug key (jalan, tapi update antar-build bisa gagal menimpa).
Keystore **tidak boleh** di-commit (sudah di `.gitignore`); cadangkan file `~/rpgm-player-release.jks`.

Nama app / package ID: `config.properties`. Ikon: timpa `icon.png`.
