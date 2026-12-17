package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** Setting global launcher: profil, tema, warna, daftar game, gaya tombol. */
final class GlobalSettings {

    private GlobalSettings() {
    }

    static File photoFile(Activity a) {
        return new File(a.getFilesDir(), "profile.png");
    }

    static Bitmap photo(Activity a) {
        File f = photoFile(a);
        if (!f.isFile()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int ss = 1;
            while (Math.max(o.outWidth, o.outHeight) / (ss * 2) >= 512) ss *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = ss;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private static int dp(Activity a, float v) {
        return UiTheme.dp(a, v);
    }

    private static TextView row(Activity a, String label, String value) {
        UiTheme.Def d = UiTheme.def(a);
        TextView t = new TextView(a);
        t.setText(label + "   ·   " + value);
        t.setTextColor(d.text);
        UiTheme.styleText(a, t, true, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setPadding(dp(a, 18), dp(a, 13), dp(a, 18), dp(a, 13));
        t.setBackground(UiTheme.panel(a, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 8);
        t.setLayoutParams(lp);
        return t;
    }

    static void show(Activity a, Runnable onChanged, Runnable pickPhoto,
            Runnable pickBg, Runnable applyBg) {
        UiTheme.Def d = UiTheme.def(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 14), dp(a, 18), dp(a, 8));

        // profil: badge nameplate besar
        String nick = UiTheme.nickname(a);
        Bitmap ph = photo(a);
        android.view.View badge = UiTheme.profileBadge(a, ph, nick, 1.35f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
        plp.bottomMargin = dp(a, 12);
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        badge.setLayoutParams(plp);
        box.addView(badge);

        TextView rNick = row(a, "Nickname", nick.isEmpty() ? "(belum diisi)" : nick);
        rNick.setOnClickListener(v -> editNickname(a, onChanged));
        box.addView(rNick);
        TextView rPhoto = row(a, "Foto profil", ph != null ? "Ganti foto" : "Pilih foto");
        rPhoto.setOnClickListener(v -> pickPhoto.run());
        box.addView(rPhoto);
        TextView rTheme = row(a, "Tema", UiTheme.THEME_NAMES[UiTheme.themeIndex(a)]);
        rTheme.setOnClickListener(v -> choose(a, "Tema", UiTheme.THEME_NAMES,
                UiTheme.themeIndex(a), i -> {
                    UiTheme.prefs(a).edit().putInt("theme", UiTheme.THEME_IDS[i]).apply();
                    onChanged.run();
                }));
        box.addView(rTheme);
        TextView rAccent = row(a, "Warna aksen",
                d.accentEditable ? String.format("#%06X", UiTheme.accent(a) & 0xFFFFFF)
                        : "Klasik (Windows 95)");
        rAccent.setOnClickListener(v -> {
            if (!UiTheme.def(a).accentEditable) {
                Toast.makeText(a, "Tema Windows 95 warnanya tetap klasik", Toast.LENGTH_SHORT).show();
                return;
            }
            colorPicker(a, onChanged, "accent", "Warna aksen", false);
        });
        box.addView(rAccent);
        int tc = UiTheme.textColorPref(a);
        TextView rText = row(a, "Warna teks launcher",
                tc == 0 ? "Ikut tema" : String.format("#%06X", tc & 0xFFFFFF));
        rText.setOnClickListener(v -> colorPicker(a, onChanged, "textColor",
                "Warna teks launcher", true));
        box.addView(rText);
        TextView rMotion = row(a, "UI motion", UiTheme.motion(a) ? "Nyala" : "Mati");
        rMotion.setOnClickListener(v -> choose(a, "UI motion",
                new String[]{"Nyala", "Mati"}, UiTheme.motion(a) ? 0 : 1, i -> {
                    UiTheme.prefs(a).edit().putBoolean("motion", i == 0).apply();
                    onChanged.run();
                }));
        box.addView(rMotion);
        TextView rRunning = row(a, "Teks running background",
                UiTheme.runningOn(a) ? "Nyala" : "Mati");
        rRunning.setOnClickListener(v -> choose(a, "Teks running background",
                new String[]{"Nyala", "Mati"}, UiTheme.runningOn(a) ? 0 : 1, i -> {
                    UiTheme.prefs(a).edit().putBoolean("running", i == 0).apply();
                    onChanged.run();
                }));
        box.addView(rRunning);
        TextView rOrient = row(a, "Orientasi launcher",
                UiTheme.ORIENT_NAMES[UiTheme.orientation(a)]);
        rOrient.setOnClickListener(v -> choose(a, "Orientasi launcher", UiTheme.ORIENT_NAMES,
                UiTheme.orientation(a), i -> {
                    UiTheme.prefs(a).edit().putInt("orientation", i).apply();
                    onChanged.run();
                }));
        box.addView(rOrient);

        // ---- Background: ikut tema / custom + ikon transparan
        TextView bgHead = new TextView(a);
        bgHead.setText("Background");
        bgHead.setTextColor(d.text);
        UiTheme.styleText(a, bgHead, true, true);
        bgHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        bgHead.setPadding(dp(a, 4), dp(a, 14), dp(a, 4), dp(a, 8));
        box.addView(bgHead);
        TextView rBgMode = row(a, "Mode background", UiTheme.BG_NAMES[UiTheme.bgMode(a)]);
        rBgMode.setOnClickListener(v -> choose(a, "Mode background", UiTheme.BG_NAMES,
                UiTheme.bgMode(a), i -> {
                    UiTheme.prefs(a).edit().putInt("bgMode", i).apply();
                    if (i == 1 && !UiTheme.hasCustomBg(a)) pickBg.run();
                    else applyBg.run();
                }));
        box.addView(rBgMode);
        TextView rBgPick = row(a, "Gambar background custom",
                UiTheme.hasCustomBg(a) ? "Ganti gambar" : "Pilih gambar");
        rBgPick.setOnClickListener(v -> pickBg.run());
        box.addView(rBgPick);
        if (UiTheme.hasCustomBg(a)) {
            TextView rBgReset = row(a, "Hapus background custom", "Reset ke ikut tema");
            rBgReset.setOnClickListener(v -> {
                //noinspection ResultOfMethodCallIgnored
                UiTheme.customBgFile(a).delete();
                UiTheme.prefs(a).edit().putInt("bgMode", 0).apply();
                applyBg.run();
            });
            box.addView(rBgReset);
        }
        // toggle background ikon transparan; slider muncul di bawahnya bila on
        LinearLayout iconRow = new LinearLayout(a);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        iconRow.setPadding(dp(a, 18), dp(a, 8), dp(a, 18), dp(a, 8));
        iconRow.setBackground(UiTheme.panel(a, false));
        LinearLayout.LayoutParams irlp = new LinearLayout.LayoutParams(-1, -2);
        irlp.bottomMargin = dp(a, 8);
        iconRow.setLayoutParams(irlp);
        TextView iconLabel = new TextView(a);
        iconLabel.setText("Background ikon transparan");
        iconLabel.setTextColor(d.text);
        UiTheme.styleText(a, iconLabel, true, false);
        iconLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        iconRow.addView(iconLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch iconSwitch = new Switch(a);
        iconSwitch.setChecked(UiTheme.bgIconOn(a));
        iconRow.addView(iconSwitch);
        box.addView(iconRow);
        LinearLayout sliders = new LinearLayout(a);
        sliders.setOrientation(LinearLayout.VERTICAL);
        sliders.setVisibility(UiTheme.bgIconOn(a) ? android.view.View.VISIBLE
                : android.view.View.GONE);
        sliders.addView(sliderRow(a, "Tingkat transparansi", UiTheme.bgIconAlpha(a),
                80, "%", v -> {
                    UiTheme.prefs(a).edit().putInt("bgIconAlpha", v).apply();
                    applyBg.run();
                }));
        sliders.addView(sliderRow(a, "Blur background ikon", UiTheme.bgIconBlur(a),
                25, "", v -> {
                    UiTheme.prefs(a).edit().putInt("bgIconBlur", v).apply();
                    applyBg.run();
                }));
        box.addView(sliders);
        iconSwitch.setOnCheckedChangeListener((btn, checked) -> {
            UiTheme.prefs(a).edit().putBoolean("bgIcon", checked).apply();
            sliders.setVisibility(checked ? android.view.View.VISIBLE
                    : android.view.View.GONE);
            applyBg.run();
        });

        TextView rList = row(a, "Tampilan daftar game", UiTheme.LIST_NAMES[UiTheme.listMode(a)]);
        rList.setOnClickListener(v -> choose(a, "Tampilan daftar game", UiTheme.LIST_NAMES,
                UiTheme.listMode(a), i -> {
                    UiTheme.prefs(a).edit().putInt("listMode", i).apply();
                    onChanged.run();
                }));
        box.addView(rList);
        TextView rPlus = row(a, "Posisi tombol +", UiTheme.PLUS_NAMES[UiTheme.plusPos(a)]);
        rPlus.setOnClickListener(v -> choose(a, "Posisi tombol +", UiTheme.PLUS_NAMES,
                UiTheme.plusPos(a), i -> {
                    UiTheme.prefs(a).edit().putInt("plusPos", i).apply();
                    onChanged.run();
                }));
        box.addView(rPlus);
        TextView rPad = row(a, "Gaya tombol virtual", UiTheme.PAD_NAMES[UiTheme.padStyle(a)]);
        rPad.setOnClickListener(v -> choose(a, "Gaya tombol virtual", UiTheme.PAD_NAMES,
                UiTheme.padStyle(a), i -> {
                    UiTheme.prefs(a).edit().putInt("padStyle", i).apply();
                    Toast.makeText(a, "Gaya tombol: " + UiTheme.PAD_NAMES[i], Toast.LENGTH_SHORT).show();
                    onChanged.run();
                }));
        box.addView(rPad);

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle("Pengaturan")
                .setView(sv)
                .setPositiveButton("Tutup", null)
                );
    }

    private interface Slide {
        void on(int v);
    }

    private static android.view.View sliderRow(Activity a, String label, int value,
            int max, String suffix, Slide slide) {
        UiTheme.Def d = UiTheme.def(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 10), dp(a, 18), dp(a, 10));
        box.setBackground(UiTheme.panel(a, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 8);
        box.setLayoutParams(lp);
        TextView t = new TextView(a);
        t.setText(label + "   ·   " + value + suffix);
        t.setTextColor(d.text);
        UiTheme.styleText(a, t, true, false);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.addView(t);
        SeekBar bar = new SeekBar(a);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                t.setText(label + "   ·   " + progress + suffix);
                if (fromUser) slide.on(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                slide.on(sb.getProgress());
            }
        });
        box.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private interface Pick {
        void on(int i);
    }

    private static void choose(Activity a, String title, String[] items, int cur, Pick pick) {
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle(title)
                .setSingleChoiceItems(items, cur, (d, w) -> {
                    d.dismiss();
                    pick.on(w);
                })
                .setNegativeButton("Batal", null)
                );
    }

    private static void editNickname(Activity a, Runnable onChanged) {
        EditText et = new EditText(a);
        et.setText(UiTheme.nickname(a));
        et.setHint("Nickname");
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setSelection(et.getText().length());
        int pad = dp(a, 20);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setPadding(pad, dp(a, 8), pad, 0);
        wrap.addView(et, new LinearLayout.LayoutParams(-1, -2));
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle("Nickname")
                .setView(wrap)
                .setPositiveButton("Simpan", (d, w) -> {
                    UiTheme.prefs(a).edit()
                            .putString("nickname", et.getText().toString().trim()).apply();
                    onChanged.run();
                })
                .setNegativeButton("Batal", null)
                );
    }

    private static void colorPicker(Activity a, Runnable onChanged, String key,
            String title, boolean allowDefault) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 12), dp(a, 18), dp(a, 4));
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        grid.setGravity(Gravity.CENTER);
        for (int i = 0; i < UiTheme.SWATCHES.length; i++) {
            final int color = UiTheme.SWATCHES[i];
            TextView sw = new TextView(a);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(color);
            g.setStroke(Math.max(1, dp(a, 1)), Color.argb(120, 0, 0, 0));
            sw.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38));
            lp.setMargins(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 4));
            sw.setLayoutParams(lp);
            sw.setOnClickListener(v -> {
                UiTheme.prefs(a).edit().putInt(key, color).apply();
                onChanged.run();
            });
            grid.addView(sw);
            if (i == 3) {
                box.addView(grid);
                grid = new LinearLayout(a);
                grid.setOrientation(LinearLayout.HORIZONTAL);
                grid.setGravity(Gravity.CENTER);
            }
        }
        box.addView(grid);
        if (allowDefault) {
            // pilihan cepat warna teks: hitam / putih / reset ikut tema
            TextView blackRow = row(a, "Hitam", "");
            blackRow.setOnClickListener(v -> {
                UiTheme.prefs(a).edit().putInt(key, Color.BLACK).apply();
                onChanged.run();
            });
            box.addView(blackRow);
            TextView whiteRow = row(a, "Putih", "");
            whiteRow.setOnClickListener(v -> {
                UiTheme.prefs(a).edit().putInt(key, Color.WHITE).apply();
                onChanged.run();
            });
            box.addView(whiteRow);
            TextView defRow = row(a, "Reset (ikut tema)", "");
            defRow.setOnClickListener(v -> {
                UiTheme.prefs(a).edit().remove(key).apply();
                onChanged.run();
            });
            box.addView(defRow);
        }
        EditText hex = new EditText(a);
        hex.setHint("Warna custom, contoh #00C8E6");
        hex.setSingleLine(true);
        box.addView(hex, new LinearLayout.LayoutParams(-1, -2));
        UiTheme.showThemed(new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Pakai warna custom", (d, w) -> {
                    try {
                        int color = Color.parseColor(hex.getText().toString().trim());
                        UiTheme.prefs(a).edit().putInt(key, color).apply();
                        onChanged.run();
                    } catch (RuntimeException e) {
                        Toast.makeText(a, "Format warna salah, contoh #00C8E6", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Batal", null));
    }
}
