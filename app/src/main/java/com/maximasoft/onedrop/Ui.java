package com.maximasoft.onedrop;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Synth;

/** Small UI kit: frosted-glass buttons and panels. */
public final class Ui {
    public static final int TEXT = 0xFFF3F7FA, SUB = 0xB3E3EDF2, ACCENT = 0xFFFFD180;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static void immersive(Activity a) {
        Window w = a.getWindow();
        WindowCompat.setDecorFitsSystemWindows(w, false);
        if (Build.VERSION.SDK_INT >= 28) {
            w.getAttributes().layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
        c.hide(WindowInsetsCompat.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    public static GradientDrawable glass(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1.2f), stroke);
        return g;
    }

    /** A frosted-glass pill button. */
    public static TextView button(Context c, String text, boolean primary, View.OnClickListener l) {
        TextView b = new TextView(c);
        b.setText(text);
        b.setTextColor(primary ? 0xFF10202C : TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, primary ? 19 : 17);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 22), dp(c, 13), dp(c, 22), dp(c, 13));
        b.setBackground(primary ? glass(c, 0xF0FFE0B2, 0xFFFFF3E0, 30) : glass(c, 0x40FFFFFF, 0x66FFFFFF, 30));
        b.setOnClickListener(v -> {
            Audio.get().play(Synth.S_TAP, 0.6f, 1f);
            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).withEndAction(() -> v.animate().scaleX(1).scaleY(1).setDuration(90).start()).start();
            l.onClick(v);
        });
        return b;
    }

    public static LinearLayout.LayoutParams wide(Context c, float topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setShadowLayer(dp(c, 3), 0, dp(c, 1), 0x99000000);
        return t;
    }

    /** a dark frosted panel used for pause / win / lose */
    public static LinearLayout panel(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(c, 26), dp(c, 24), dp(c, 26), dp(c, 24));
        l.setBackground(glass(c, 0xCC0D1824, 0x55FFFFFF, 26));
        return l;
    }

    public static void vibrate(Context c, int ms, int amp) {
        if (!Prefs.vibration()) return;
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(ms, Math.max(1, Math.min(255, amp))));
        } catch (Exception ignored) {}
    }

    public static int alpha(int color, float a) {
        return Color.argb((int) (Color.alpha(color) * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    private Ui() {}
}
