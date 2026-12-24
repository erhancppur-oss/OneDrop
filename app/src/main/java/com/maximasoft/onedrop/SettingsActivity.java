package com.maximasoft.onedrop;

import android.content.Context;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Synth;

import java.util.function.Consumer;

public class SettingsActivity extends AppCompatActivity {
    private static final String[][] LANGS = {
            {"", null}, {"en", "English"}, {"tr", "Türkçe"}, {"es", "Español"}, {"pt", "Português"}, {"fr", "Français"},
            {"de", "Deutsch"}, {"it", "Italiano"}, {"ru", "Русский"}, {"ar", "العربية"}, {"hi", "हिन्दी"},
            {"ja", "日本語"}, {"ko", "한국어"}, {"zh", "中文"}, {"in", "Bahasa Indonesia"}};

    private LinearLayout col;
    private FrameLayout root;
    private View overlay;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B1420);
        ScrollView sv = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 22);
        col.setPadding(pad, Ui.dp(this, 40), pad, Ui.dp(this, 40));
        sv.addView(col);
        root.addView(sv);
        setContentView(root);
        build();
    }

    private void build() {
        col.removeAllViews();
        TextView head = Ui.text(this, getString(R.string.settings), 34, Ui.TEXT, false);
        head.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        head.setGravity(Gravity.CENTER);
        col.addView(head);

        // language
        String cur = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        String curName = getString(R.string.language_system);
        for (String[] l : LANGS) if (!l[0].isEmpty() && cur.startsWith(l[0])) curName = l[1];
        label(R.string.language);
        col.addView(Ui.button(this, curName, false, v -> pickLanguage()), Ui.wide(this, 6));

        label(R.string.music);
        slider(Prefs.music(), v -> { Prefs.setMusic(v); });
        label(R.string.sounds);
        slider(Prefs.sfxVolume(), v -> { Prefs.setSfxVolume(v); Audio.get().play(Synth.S_PICKUP, 0.7f, 1f); });

        toggle(R.string.vibration, Prefs.vibration(), v -> { Prefs.setVibration(v); if (v) Ui.vibrate(this, 40, 120); });

        label(R.string.controls);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        boolean tilt = Prefs.controls() == Prefs.CONTROL_TILT;
        seg.addView(Ui.button(this, getString(R.string.controls_tilt), tilt, v -> { Prefs.setControls(Prefs.CONTROL_TILT); build(); }),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = Ui.dp(this, 10);
        seg.addView(Ui.button(this, getString(R.string.controls_touch), !tilt, v -> { Prefs.setControls(Prefs.CONTROL_TOUCH); build(); }), lp);
        col.addView(seg, Ui.wide(this, 6));

        if (tilt) {
            label(R.string.sensitivity);
            slider((Prefs.sensitivity() - 0.5f) / 1.5f, v -> Prefs.setSensitivity(0.5f + v * 1.5f));
            toggle(R.string.auto_calibrate, Prefs.autoCalibrate(), Prefs::setAutoCalibrate);
            col.addView(Ui.button(this, getString(R.string.calibrate), false, v -> calibrate()), Ui.wide(this, 10));
        }
        toggle(R.string.faces, Prefs.faces(), Prefs::setFaces);
        toggle(R.string.narration, Prefs.narration(), v -> { Prefs.setNarration(v); if (!v) com.maximasoft.onedrop.audio.Narrator.stop(); });

        col.addView(Ui.button(this, RemoveAds.label(this), false, v -> RemoveAds.open(this)), Ui.wide(this, 22));
        if (!RemoveAds.owned() && AdManager.privacyOptionsRequired())
            col.addView(Ui.button(this, getString(R.string.privacy), false, v -> AdManager.showPrivacyOptions(this)), Ui.wide(this, 22));
        col.addView(Ui.button(this, getString(R.string.reset_progress), false, v -> confirmReset()), Ui.wide(this, 22));
        col.addView(Ui.button(this, getString(R.string.back), true, v -> finish()), Ui.wide(this, 26));
    }

    private void label(int res) {
        TextView t = Ui.text(this, getString(res), 14, Ui.ACCENT, true);
        t.setPadding(Ui.dp(this, 6), 0, 0, 0);
        col.addView(t, Ui.wide(this, 20));
    }

    private void slider(float value, Consumer<Float> onChange) {
        SeekBar s = new SeekBar(this);
        s.setMax(100);
        s.setProgress(Math.round(value * 100));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) { if (user) onChange.accept(p / 100f); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        col.addView(s, Ui.wide(this, 8));
    }

    private void toggle(int res, boolean value, Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setBackground(Ui.glass(this, 0x1FFFFFFF, 0x33FFFFFF, 18));
        TextView t = Ui.text(this, getString(res), 16, Ui.TEXT, false);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView mark = Ui.text(this, value ? "●" : "○", 22, value ? 0xFF81D4FA : Ui.SUB, true);
        row.addView(mark);
        final boolean[] v = {value};
        row.setOnClickListener(x -> {
            v[0] = !v[0];
            mark.setText(v[0] ? "●" : "○");
            mark.setTextColor(v[0] ? 0xFF81D4FA : Ui.SUB);
            Audio.get().play(Synth.S_TAP, 0.6f, v[0] ? 1.2f : 0.9f);
            onChange.accept(v[0]);
        });
        col.addView(row, Ui.wide(this, 12));
    }

    private void pickLanguage() {
        LinearLayout list = Ui.panel(this);
        ScrollView sv = new ScrollView(this);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        for (String[] l : LANGS) {
            String name = l[1] == null ? getString(R.string.language_system) : l[1];
            inner.addView(Ui.button(this, name, false, v -> {
                closeOverlay();
                AppCompatDelegate.setApplicationLocales(l[0].isEmpty() ? LocaleListCompat.getEmptyLocaleList()
                        : LocaleListCompat.forLanguageTags(l[0]));
            }), Ui.wide(this, 8));
        }
        sv.addView(inner);
        list.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 420)));
        showOverlay(list);
    }

    private void confirmReset() {
        LinearLayout panel = Ui.panel(this);
        TextView t = Ui.text(this, getString(R.string.reset_confirm), 20, Ui.TEXT, false);
        t.setGravity(Gravity.CENTER);
        panel.addView(t);
        panel.addView(Ui.button(this, getString(R.string.yes), true, v -> {
            Prefs.resetProgress();
            closeOverlay();
            Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
        }), Ui.wide(this, 18));
        panel.addView(Ui.button(this, getString(R.string.no), false, v -> closeOverlay()), Ui.wide(this, 10));
        showOverlay(panel);
    }

    private void showOverlay(View panel) {
        closeOverlay();
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x99000000);
        dim.setOnClickListener(v -> closeOverlay());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 30);
        panel.setClickable(true);
        dim.addView(panel, lp);
        root.addView(dim);
        overlay = dim;
    }

    private void closeOverlay() {
        if (overlay != null) { root.removeView(overlay); overlay = null; }
    }

    /** Takes the current way the phone is held as "level". */
    private void calibrate() {
        SensorManager sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (s == null) return;
        sm.registerListener(new SensorEventListener() {
            int n; float x, y;
            @Override public void onSensorChanged(SensorEvent e) {
                x += e.values[0];
                y += e.values[1];
                if (++n >= 15) {
                    sm.unregisterListener(this);
                    Prefs.setNeutral(x / n, y / n);
                    Prefs.setAutoCalibrate(false);
                    Toast.makeText(SettingsActivity.this, R.string.calibrated, Toast.LENGTH_SHORT).show();
                    build();
                }
            }
            @Override public void onAccuracyChanged(Sensor sensor, int a) {}
        }, s, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
