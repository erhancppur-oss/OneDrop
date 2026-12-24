package com.maximasoft.onedrop;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;

import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Synth;
import com.maximasoft.onedrop.engine.Levels;
import com.maximasoft.onedrop.ui.GameView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private FrameLayout root, banner;
    private GameView background;
    private TextView playButton;
    private View overlay;
    private ActivityResultLauncher<String> askLocation;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        askLocation = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) locate(); else weatherResult(false, false);
        });

        root = new FrameLayout(this);
        background = new GameView(this, Levels.relax(42), GameView.MODE_ATTRACT);
        root.addView(background);

        // darken towards the bottom so the menu reads well
        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x55000000, 0x00000000, 0x99000000, 0xDD000000}));
        root.addView(shade);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(this, 36);
        col.setPadding(pad, Ui.dp(this, 70), pad, Ui.dp(this, 70));

        TextView title = Ui.text(this, getString(R.string.app_name), 52, Ui.TEXT, false);
        title.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        title.setShadowLayer(Ui.dp(this, 14), 0, 0, 0xCC4FC3F7);
        title.setGravity(Gravity.CENTER);
        col.addView(title);
        TextView tag = Ui.text(this, getString(R.string.tagline), 16, Ui.ACCENT, false);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(tag);

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));

        playButton = Ui.button(this, "", true, v -> Story.startOrContinue(this));
        col.addView(playButton, Ui.wide(this, 0));
        col.addView(Ui.button(this, getString(R.string.menu_chapters), false, v -> open(ChaptersActivity.class)), Ui.wide(this, 12));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        row.addView(Ui.button(this, getString(R.string.menu_relax), false, v -> {
            Intent i = new Intent(this, GameActivity.class);
            i.putExtra("kind", GameActivity.KIND_RELAX);
            startActivity(i);
        }), half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        half2.leftMargin = Ui.dp(this, 10);
        row.addView(Ui.button(this, getString(R.string.menu_today), false, v -> todaysRain()), half2);
        col.addView(row, Ui.wide(this, 12));
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(Ui.button(this, getString(R.string.menu_settings), false, v -> open(SettingsActivity.class)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams h3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        h3.leftMargin = Ui.dp(this, 10);
        row2.addView(Ui.button(this, getString(R.string.menu_about), false, v -> open(AboutActivity.class)), h3);
        col.addView(row2, Ui.wide(this, 12));
        TextView noAds = Ui.button(this, RemoveAds.label(this), false, v -> RemoveAds.open(this));
        if (!RemoveAds.owned()) col.addView(noAds, Ui.wide(this, 12));
        adsChanged = owned -> noAds.setVisibility(owned ? View.GONE : View.VISIBLE);
        RemoveAds.addListener(adsChanged);

        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        banner = new FrameLayout(this);
        root.addView(banner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);

        AdManager.gatherConsent(this);
        AdManager.loadBanner(this, banner);
        Audio.get().prepare(Synth.M_SAD);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        playButton.setText(Prefs.storyStarted() ? R.string.menu_continue : R.string.menu_play);
        Audio a = Audio.get();
        a.playMusic(Synth.M_MENU);
        a.duck(1);
        a.setRain(0.7f);
        a.setInterior(Synth.I_NONE, 0);
    }

    @Override
    protected void onDestroy() {
        RemoveAds.removeListener(adsChanged);
        RemoveAds.close();
        super.onDestroy();
        background.release();
    }

    private void open(Class<?> c) {
        startActivity(new Intent(this, c));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    // ------------------------------------------------------------------ today's rain

    private void todaysRain() {
        showPanel(getString(R.string.today_title), getString(R.string.today_checking), new String[0], new Runnable[0]);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locate();
        } else {
            showPanel(getString(R.string.today_title), getString(R.string.today_no_location),
                    new String[]{getString(R.string.ok), getString(R.string.today_play)},
                    new Runnable[]{() -> askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION), () -> playDaily(0.6f)});
        }
    }

    @SuppressWarnings("MissingPermission")
    private void locate() {
        showPanel(getString(R.string.today_title), getString(R.string.today_checking), new String[0], new Runnable[0]);
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) { weatherResult(false, false); return; }
        Location best = null;
        try {
            for (String prov : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(prov);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) {}
        if (best != null && System.currentTimeMillis() - best.getTime() < 6 * 3600_000L) {
            fetch(best);
            return;
        }
        String provider = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER
                : (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : null);
        final Location fallback = best;
        if (provider == null) {
            if (fallback != null) fetch(fallback); else weatherResult(false, false);
            return;
        }
        try {
            LocationManagerCompat.getCurrentLocation(lm, provider, (CancellationSignal) null, ContextCompat.getMainExecutor(this), loc -> {
                if (loc != null) fetch(loc);
                else if (fallback != null) fetch(fallback);
                else weatherResult(false, false);
            });
        } catch (SecurityException e) {
            weatherResult(false, false);
        }
    }

    private void fetch(Location l) {
        Weather.check(l.getLatitude(), l.getLongitude(), (ok, raining, mm) -> {
            if (!ok) weatherResult(false, false);
            else {
                rainNow = Math.min(1f, 0.5f + mm / 4f);
                weatherResult(true, raining);
            }
        });
    }

    private float rainNow = 0.6f;
    private RemoveAds.Changed adsChanged;

    private void weatherResult(boolean ok, boolean raining) {
        if (isFinishing()) return;
        String msg = !ok ? getString(R.string.today_error) + "\n\n" + getString(R.string.today_dry)
                : getString(raining ? R.string.today_raining : R.string.today_dry);
        float rain = raining ? rainNow : 0.55f;
        showPanel(getString(R.string.today_title), msg, new String[]{getString(R.string.today_play), getString(R.string.back)},
                new Runnable[]{() -> playDaily(rain), this::closePanel});
    }

    private void playDaily(float rain) {
        closePanel();
        String day = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra("kind", GameActivity.KIND_DAILY);
        i.putExtra("seed", Long.parseLong(day));
        i.putExtra("rain", rain);
        startActivity(i);
    }

    private void showPanel(String head, String sub, String[] buttons, Runnable[] actions) {
        closePanel();
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x88000000);
        dim.setClickable(true);
        LinearLayout panel = Ui.panel(this);
        TextView h = Ui.text(this, head, 24, Ui.TEXT, false);
        h.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        h.setGravity(Gravity.CENTER);
        panel.addView(h);
        TextView s = Ui.text(this, sub, 15, Ui.SUB, false);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, Ui.dp(this, 10), 0, 0);
        panel.addView(s);
        for (int i = 0; i < buttons.length; i++) {
            Runnable r = actions[i];
            panel.addView(Ui.button(this, buttons[i], i == 0, v -> r.run()), Ui.wide(this, i == 0 ? 20 : 10));
        }
        if (buttons.length == 0) dim.setOnClickListener(v -> closePanel());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 30);
        dim.addView(panel, lp);
        root.addView(dim);
        overlay = dim;
    }

    private void closePanel() {
        if (overlay != null) {
            root.removeView(overlay);
            overlay = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (overlay != null) { closePanel(); return; }
        super.onBackPressed();
    }
}
