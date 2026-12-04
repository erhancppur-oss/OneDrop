package com.maximasoft.onedrop;

import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.maximasoft.onedrop.ui.CutsceneView;

/** Plays a story scene, then moves the story on. */
public class CutsceneActivity extends AppCompatActivity implements CutsceneView.Listener {
    private int id;
    private boolean done;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        id = getIntent().getIntExtra("cut", 0);
        if (id >= 1 && id <= 7) Prefs.setLast(id, 1);
        setContentView(new CutsceneView(this, id, this));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { finish(); }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    public void onCutsceneDone() {
        if (done) return;
        done = true;
        if (getIntent().getBooleanExtra("replay", false)) { finish(); return; }
        Story.afterCutscene(this, id);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
