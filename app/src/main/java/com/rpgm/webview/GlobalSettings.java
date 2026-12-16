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
            return BitmapFactory.decodeFile(f.getAbsolutePath());
        } catch (RuntimeException e) {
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
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setPadding(dp(a, 18), dp(a, 13), dp(a, 18), dp(a, 13));
        t.setBackground(UiTheme.panel(a, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 8);
        t.setLayoutParams(lp);
        return t;
    }

    static void show(Activity a, Runnable onChanged, Runnable pickPhoto) {
        UiTheme.Def d = UiTheme.def(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 14), dp(a, 18), dp(a, 8));

        // profil
        LinearLayout prof = new LinearLayout(a);
        prof.setOrientation(LinearLayout.HORIZONTAL);
        prof.setGravity(Gravity.CENTER_VERTICAL);
        prof.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));
        prof.setBackground(UiTheme.panel(a, false));
        ImageView iv = new ImageView(a);
        Bitmap ph = photo(a);
        if (ph != null) iv.setImageBitmap(GameCovers.square(ph, 160));
        else {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(UiTheme.accent(a));
            iv.setBackground(g);
        }
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        prof.addView(iv, new LinearLayout.LayoutParams(dp(a, 52), dp(a, 52)));
        String nick = UiTheme.nickname(a);
        TextView name = new TextView(a);
        name.setText(nick.isEmpty() ? "Profil player" : nick);
        name.setTextColor(d.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setPadding(dp(a, 14), 0, 0, 0);
        prof.addView(name);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.bottomMargin = dp(a, 12);
        prof.setLayoutParams(plp);
        box.addView(prof);

        TextView rNick = row(a, "Nickname", nick.isEmpty() ? "(belum diisi)" : nick);
        rNick.setOnClickListener(v -> editNickname(a, onChanged));
        box.addView(rNick);
        TextView rPhoto = row(a, "Foto profil", ph != null ? "Ganti foto" : "Pilih foto");
        rPhoto.setOnClickListener(v -> pickPhoto.run());
        box.addView(rPhoto);
        TextView rTheme = row(a, "Tema", UiTheme.THEME_NAMES[UiTheme.theme(a)]);
        rTheme.setOnClickListener(v -> choose(a, "Tema", UiTheme.THEME_NAMES,
                UiTheme.theme(a), i -> {
                    UiTheme.prefs(a).edit().putInt("theme", i).apply();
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
            accentPicker(a, onChanged);
        });
        box.addView(rAccent);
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
        new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle("Pengaturan")
                .setView(sv)
                .setPositiveButton("Tutup", null)
                .show();
    }

    private interface Pick {
        void on(int i);
    }

    private static void choose(Activity a, String title, String[] items, int cur, Pick pick) {
        new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle(title)
                .setSingleChoiceItems(items, cur, (d, w) -> {
                    d.dismiss();
                    pick.on(w);
                })
                .setNegativeButton("Batal", null)
                .show();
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
        new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle("Nickname")
                .setView(wrap)
                .setPositiveButton("Simpan", (d, w) -> {
                    UiTheme.prefs(a).edit()
                            .putString("nickname", et.getText().toString().trim()).apply();
                    onChanged.run();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private static void accentPicker(Activity a, Runnable onChanged) {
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
                UiTheme.prefs(a).edit().putInt("accent", color).apply();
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
        EditText hex = new EditText(a);
        hex.setHint("Warna custom, contoh #00C8E6");
        hex.setSingleLine(true);
        box.addView(hex, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(a, R.style.GlassDialogTheme)
                .setTitle("Warna aksen")
                .setView(box)
                .setPositiveButton("Pakai warna custom", (d, w) -> {
                    try {
                        int color = Color.parseColor(hex.getText().toString().trim());
                        UiTheme.prefs(a).edit().putInt("accent", color).apply();
                        onChanged.run();
                    } catch (RuntimeException e) {
                        Toast.makeText(a, "Format warna salah, contoh #00C8E6", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
