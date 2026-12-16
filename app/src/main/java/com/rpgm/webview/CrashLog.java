package com.rpgm.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Pencatat crash bawaan: stack trace ditulis ke files/crash.txt, lalu saat
 * launcher dibuka berikutnya ditampilkan sebagai dialog yang bisa disalin /
 * dibagikan. Handler bawaan tetap diteruskan supaya perilaku sistem normal.
 */
final class CrashLog {

    private static boolean installed;

    private CrashLog() {
    }

    static synchronized void install(Context ctx) {
        if (installed) return;
        installed = true;
        final Context app = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                pw.println("RPGM Player crash");
                pw.println("Waktu: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                        Locale.ROOT).format(new Date()));
                try {
                    PackageInfo pi = app.getPackageManager()
                            .getPackageInfo(app.getPackageName(), 0);
                    pw.println("Versi: " + pi.versionName + " (" + pi.versionCode + ")");
                } catch (Exception ignored) {
                }
                pw.println("Thread: " + thread.getName());
                error.printStackTrace(pw);
                pw.flush();
                File f = new File(app.getFilesDir(), "crash.txt");
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(sw.toString().getBytes(StandardCharsets.UTF_8));
                }
            } catch (Throwable ignored) {
                // pencatat crash tidak boleh ikut crash
            }
            if (prev != null) prev.uncaughtException(thread, error);
        });
    }

    /** Tampilkan dialog crash sebelumnya (bila ada), lalu hapus file-nya. */
    static void showIfAny(Activity activity, Runnable resetUi) {
        try {
            File f = new File(activity.getFilesDir(), "crash.txt");
            if (!f.isFile() || f.length() == 0) return;
            String text;
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[(int) Math.min(f.length(), 64 * 1024)];
                int n = in.read(buf);
                text = new String(buf, 0, Math.max(n, 0), StandardCharsets.UTF_8);
            }
            // Hapus sebelum dialog tampil: crash saat dialog tidak mengulanginya.
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            String summary = text.length() > 1200 ? text.substring(0, 1200) + "\n..." : text;
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (16 * activity.getResources().getDisplayMetrics().density);
            box.setPadding(pad, pad, pad, pad);
            TextView msg = new TextView(activity);
            msg.setText(summary);
            msg.setTextSize(12);
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(msg);
            box.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle("Aplikasi sempat crash")
                    .setView(box)
                    .create();
            String[][] actions = {{"Salin"}, {"Bagikan"}, {"Reset tampilan"}, {"Tutup"}};
            for (String[] a : actions) {
                Button btn = new Button(activity);
                btn.setText(a[0]);
                btn.setAllCaps(false);
                btn.setOnClickListener(v -> {
                    if ("Salin".equals(a[0])) {
                        try {
                            ClipboardManager cm = (ClipboardManager) activity
                                    .getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(ClipData.newPlainText("crash", text));
                                Toast.makeText(activity, "Log crash disalin",
                                        Toast.LENGTH_SHORT).show();
                            }
                        } catch (RuntimeException ignored) {
                        }
                    } else if ("Bagikan".equals(a[0])) {
                        try {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_TEXT, text);
                            activity.startActivity(Intent.createChooser(send, "Bagikan log crash"));
                        } catch (RuntimeException ignored) {
                        }
                    } else if ("Reset tampilan".equals(a[0])) {
                        dialog.dismiss();
                        if (resetUi != null) resetUi.run();
                    } else {
                        dialog.dismiss();
                    }
                });
                box.addView(btn);
            }
            dialog.show();
        } catch (Throwable ignored) {
            // dialog crash tidak boleh mematikan launcher
        }
    }
}
