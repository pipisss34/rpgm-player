package com.rpgm.webview;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Liquid glass: panel kaca tembus cahaya dengan gradasi terang di atas,
 * garis tepi putih tipis, dan kilau specular. Di Android 12+ dialog juga
 * memblur latar di belakangnya (blur behind); di bawah itu gradasi tembus
 * cahayanya saja yang bekerja, jadi tetap jalan di minSdk 24.
 */
final class Glass {

    private Glass() {
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    /** Drawable kaca: isi gradasi + kilau atas + tepi terang. */
    static Drawable drawable(Context c, float radiusDp, boolean accent) {
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                accent
                        ? new int[]{Color.argb(210, 255, 226, 140), Color.argb(190, 255, 196, 64),
                        Color.argb(200, 240, 170, 40)}
                        : new int[]{Color.argb(72, 255, 255, 255), Color.argb(34, 255, 255, 255),
                        Color.argb(46, 160, 190, 255)});
        body.setCornerRadius(dp(c, radiusDp));
        body.setStroke(Math.max(1, dp(c, 1)),
                accent ? Color.argb(220, 255, 255, 255) : Color.argb(120, 255, 255, 255));

        // kilau specular di separuh atas, memudar ke tengah
        GradientDrawable shine = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(accent ? 90 : 70, 255, 255, 255), Color.argb(0, 255, 255, 255)});
        shine.setCornerRadius(dp(c, radiusDp));

        LayerDrawable layers = new LayerDrawable(new Drawable[]{body, shine});
        int inset = Math.max(1, dp(c, 1));
        layers.setLayerInset(1, inset, inset, inset, dp(c, 18));
        return layers;
    }

    /** Efek tekan kaca: menyusut sedikit dan meredup, lalu kembali membal. */
    static void pressFx(View v) {
        v.setOnTouchListener((view, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.85f).setDuration(90).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start();
            }
            return false; // klik tetap diteruskan
        });
    }

    /** Terapkan kaca + blur latar (Android 12+) ke dialog yang sudah dibuat. */
    static void apply(Dialog d) {
        if (d == null) return;
        Window w = d.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(drawable(d.getContext(), 24, false));
        if (Build.VERSION.SDK_INT >= 31) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.setBlurBehindRadius(dp(d.getContext(), 28));
            lp.dimAmount = 0.25f;
            w.setAttributes(lp);
            w.setBackgroundBlurRadius(dp(d.getContext(), 24));
        }
    }
}
