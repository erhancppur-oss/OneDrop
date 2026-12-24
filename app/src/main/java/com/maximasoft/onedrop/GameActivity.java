package com.maximasoft.onedrop;

import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Synth;
import com.maximasoft.onedrop.engine.LevelDef;
import com.maximasoft.onedrop.engine.Levels;
import com.maximasoft.onedrop.engine.World;
import com.maximasoft.onedrop.ui.GameView;

/** Plays one pane of the story, the relax glass or today's rain. */
public class GameActivity extends AppCompatActivity implements SensorEventListener, GameView.Listener {
    public static final int KIND_STORY = 0, KIND_RELAX = 1, KIND_DAILY = 2;

    private GameView view;
    private FrameLayout root;
    private View overlay;
    private SensorManager sensors;
    private Sensor sensor;
    private int chapter, pane, kind;
    private float gx, gy;
    private boolean haveSensor;
    private float calX = Float.NaN, calY;
    private int calSamples;
    private float sumX, sumY;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long relaxStart;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        kind = getIntent().getIntExtra("kind", KIND_STORY);
        chapter = getIntent().getIntExtra("chapter", 1);
        pane = getIntent().getIntExtra("pane", 1);
        LevelDef def;
        String title, sub;
        if (kind == KIND_RELAX) {
            def = Levels.relax(System.currentTimeMillis() / 1000);
            title = getString(R.string.relax_title);
            sub = "";
            relaxStart = System.currentTimeMillis();
        } else if (kind == KIND_DAILY) {
            def = Levels.daily(getIntent().getLongExtra("seed", 1), getIntent().getFloatExtra("rain", 0.7f));
            title = getString(R.string.today_title);
            sub = new java.text.SimpleDateFormat("d MMMM", java.util.Locale.getDefault()).format(new java.util.Date());
        } else {
            def = Levels.get(chapter, pane);
            if (def == null) { finish(); return; }
            if (Levels.isBonus(pane)) {
                title = "★ " + getString(R.string.bonus_title) + " ★";
                sub = getString(Story.titleRes(chapter));
            } else {
                title = getString(Story.titleRes(chapter));
                sub = getString(R.string.pane_n, Integer.parseInt(Levels.label(pane)));
                if (def.challenge) sub += "  ·  " + getString(R.string.challenge);
            }
            Prefs.setLast(chapter, pane);
        }

        root = new FrameLayout(this);
        view = new GameView(this, def, GameView.MODE_PLAY);
        view.setListener(this);
        view.title = title;
        view.subtitle = sub;
        view.hint = def.goal == LevelDef.GOAL_COLLECT ? getString(R.string.goal_collect, (int) def.goalTarget, (int) def.timeLimit)
                : def.goal == LevelDef.GOAL_GROW ? getString(R.string.goal_grow, (int) def.timeLimit) : hintText(def.hint);
        root.addView(view);
        setContentView(root);

        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) {
            sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (sensor == null) sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        if (sensor == null && Prefs.controls() == Prefs.CONTROL_TILT) Prefs.setControls(Prefs.CONTROL_TOUCH);

        int mood = kind == KIND_STORY ? Story.mood(chapter) : Synth.M_RELAX;
        Audio a = Audio.get();
        a.playMusic(mood);
        a.duck(1);
        a.setRain(0.35f + 0.5f * def.rain);
        a.setInterior(kind == KIND_STORY ? Story.interior(chapter) : Synth.I_ROOM, chapter == 5 ? 0.9f : 0.55f);
        if (kind == KIND_STORY && pane == Levels.PANES) a.prepare(Story.mood(Math.min(8, chapter + 1)));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (overlay != null && view.paused && "pause".equals(overlay.getTag())) resume();
                else if (overlay == null) onPauseTapped();
            }
        });
    }

    private String hintText(int h) {
        String pip = getString(R.string.pip_name);
        switch (h) {
            case LevelDef.HINT_TILT: return getString(Prefs.controls() == Prefs.CONTROL_TOUCH ? R.string.hint_touch : R.string.hint_tilt);
            case LevelDef.HINT_FOG: return getString(R.string.hint_fog);
            case LevelDef.HINT_DUST: return getString(R.string.hint_dust);
            case LevelDef.HINT_BUS: return getString(R.string.hint_bus);
            case LevelDef.HINT_SMALL: return getString(R.string.hint_small);
            case LevelDef.HINT_HEAT: return getString(R.string.hint_heat);
            case LevelDef.HINT_EVAP: return getString(R.string.hint_evap);
            case LevelDef.HINT_WIPER: return getString(R.string.hint_wiper);
            case LevelDef.HINT_SLIPPERY: return getString(R.string.hint_slippery);
            case LevelDef.HINT_SPLIT: return getString(R.string.hint_split);
            case LevelDef.HINT_SPEED: return getString(R.string.hint_speed);
            case LevelDef.HINT_CLEANER: return getString(R.string.hint_cleaner);
            case LevelDef.HINT_WIND: return getString(R.string.hint_wind);
            case LevelDef.HINT_PIP: return getString(R.string.hint_pip, pip);
            case LevelDef.HINT_RELAX: return getString(R.string.hint_relax);
            default: return "";
        }
    }

    // ------------------------------------------------------------------ lifecycle / sensors

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        if (sensor != null) sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        calX = Float.NaN;
        calSamples = 0;
        sumX = sumY = 0;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensors != null) sensors.unregisterListener(this);
        if (overlay == null && kind != KIND_RELAX) onPauseTapped();
        if (kind == KIND_RELAX && relaxStart > 0) {
            long min = (System.currentTimeMillis() - relaxStart) / 60000;
            for (int i = 0; i < min; i++) Prefs.addRelaxMinute();
            relaxStart = System.currentTimeMillis();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (view != null) view.release();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        // device axes -> screen axes (the activity is portrait, but be safe on odd devices)
        float x = e.values[0], y = e.values[1];
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        if (rot == Surface.ROTATION_90) { float t = x; x = -y; y = t; }
        else if (rot == Surface.ROTATION_270) { float t = x; x = y; y = -t; }
        else if (rot == Surface.ROTATION_180) { x = -x; y = -y; }
        // low pass
        if (!haveSensor) { gx = x; gy = y; haveSensor = true; }
        gx += (x - gx) * 0.35f;
        gy += (y - gy) * 0.35f;
        if (Float.isNaN(calX)) {
            if (Prefs.autoCalibrate()) {
                sumX += gx;
                sumY += gy;
                if (++calSamples >= 10) {
                    calX = sumX / calSamples;
                    calY = sumY / calSamples;
                    Prefs.setNeutral(calX, calY);
                }
                view.setTilt(0, 0);
                return;
            }
            calX = Prefs.neutralX();
            calY = Prefs.neutralY();
        }
        float k = 2.3f * Prefs.sensitivity() / SensorManager.GRAVITY_EARTH;
        view.setTilt(-(gx - calX) * k, (gy - calY) * k);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    // ------------------------------------------------------------------ game events

    @Override
    public void onWon(World w) {
        if (kind == KIND_RELAX) return;
        if (kind == KIND_DAILY) {
            Prefs.setDailyDone(new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date()));
            showPanel(getString(R.string.daily_complete), null, new String[]{getString(R.string.to_menu)}, new Runnable[]{this::finish}, "won");
            return;
        }
        Prefs.setFails(chapter, pane, 0);
        String head = pane == Levels.PANES ? getString(R.string.window_complete)
                : Levels.isBonus(pane) ? getString(R.string.bonus_complete) : getString(R.string.pane_complete);
        if (w.reunion) {
            // straight into the reunion: no panel, no ad in this moment
            Story.afterPane(this, chapter, pane);
            return;
        }
        showPanel(head, getString(Story.titleRes(chapter)), new String[]{getString(R.string.next)},
                new Runnable[]{() -> AdManager.onLevelEnd(this, Story.index(chapter, pane) + 1, () -> Story.afterPane(this, chapter, pane))}, "won");
    }

    @Override
    public void onLost(World w) {
        boolean wiped = w.lostReason == World.LOST_WIPED, time = w.lostReason == World.LOST_TIME;
        int fails = Prefs.fails(chapter, pane) + 1;
        if (kind == KIND_STORY) Prefs.setFails(chapter, pane, fails);
        String head = getString(time ? R.string.time_up : wiped ? R.string.wiped : R.string.evaporated);
        String sub = getString(time ? R.string.time_up_hint : wiped ? R.string.lost_hint_wiped : R.string.lost_hint_evap);
        boolean offerSkip = kind == KIND_STORY && fails >= 3 && AdManager.rewardedReady();
        if (offerSkip) {
            showPanel(head, sub, new String[]{getString(R.string.retry), getString(R.string.skip_ad)},
                    new Runnable[]{this::retry, () -> AdManager.showRewarded(this, () -> {
                        Prefs.setFails(chapter, pane, 0);
                        Story.afterPane(this, chapter, pane);
                    }, this::retry)}, "lost");
        } else {
            showPanel(head, sub, new String[]{getString(R.string.retry)}, new Runnable[]{this::retry}, "lost");
        }
    }

    private void retry() {
        closeOverlay();
        view.restart();
        view.paused = false;
        calX = Float.NaN;
        calSamples = 0;
        sumX = sumY = 0;
    }

    @Override
    public void onPauseTapped() {
        main.post(() -> {
            if (overlay != null) return;
            view.paused = true;
            showPanel(getString(R.string.paused), null,
                    new String[]{getString(R.string.resume), getString(R.string.restart), getString(R.string.to_menu)},
                    new Runnable[]{this::resume, this::retry, this::finish}, "pause");
        });
    }

    private void resume() {
        closeOverlay();
        view.paused = false;
        calX = Float.NaN;
        calSamples = 0;
        sumX = sumY = 0;
    }

    @Override
    public void onPhotoTapped() {
        main.post(() -> {
            Bitmap b = view.capture();
            if (b == null) return;
            Audio.get().play(Synth.S_SHUTTER, 1f, 1f);
            Photo.saveAndShare(this, b, getString(R.string.app_name));
            Toast.makeText(this, R.string.photo_saved, Toast.LENGTH_SHORT).show();
        });
    }

    // ------------------------------------------------------------------ overlay panels

    private void showPanel(String head, String sub, String[] buttons, Runnable[] actions, String tag) {
        closeOverlay();
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x66000000);
        dim.setTag(tag);
        dim.setClickable(true);
        LinearLayout panel = Ui.panel(this);
        TextView h = Ui.text(this, head, 26, Ui.TEXT, false);
        h.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC));
        h.setGravity(Gravity.CENTER);
        panel.addView(h);
        if (sub != null) {
            TextView s = Ui.text(this, sub, 15, Ui.SUB, false);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, Ui.dp(this, 8), 0, 0);
            panel.addView(s);
        }
        for (int i = 0; i < buttons.length; i++) {
            Runnable r = actions[i];
            panel.addView(Ui.button(this, buttons[i], i == 0, v -> r.run()), Ui.wide(this, i == 0 ? 22 : 10));
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 34);
        dim.addView(panel, lp);
        dim.setAlpha(0);
        root.addView(dim);
        dim.animate().alpha(1).setDuration(260).start();
        panel.setTranslationY(Ui.dp(this, 30));
        panel.animate().translationY(0).setDuration(320).start();
        overlay = dim;
    }

    private void closeOverlay() {
        if (overlay != null) {
            root.removeView(overlay);
            overlay = null;
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
