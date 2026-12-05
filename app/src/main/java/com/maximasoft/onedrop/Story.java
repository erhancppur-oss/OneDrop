package com.maximasoft.onedrop;

import android.app.Activity;
import android.content.Intent;

import com.maximasoft.onedrop.audio.Synth;

/** The order of things: prologue, then for each window an intro and three panes, the reunion, the finale. */
public final class Story {
    // cutscene ids
    public static final int CUT_PROLOGUE = 0;     // 1..7 = window intros
    public static final int CUT_DAD_LEAVES = 11;
    public static final int CUT_REUNION = 17;
    public static final int CUT_FINALE = 8;

    public static final int PANES = com.maximasoft.onedrop.engine.Levels.PANES;
    /** progress index of the finale, and of a finished story */
    public static final int FINALE = 7 * PANES, FINISHED = FINALE + 1;

    public static int index(int chapter, int pane) { return (chapter - 1) * PANES + (pane - 1); }

    public static void startOrContinue(Activity a) {
        if (!Prefs.storyStarted()) {
            Prefs.setStoryStarted();
            cutscene(a, CUT_PROLOGUE);
            return;
        }
        int p = Prefs.progress();
        if (p >= FINALE) { cutscene(a, CUT_FINALE); return; }
        int c = p / PANES + 1, pane = p % PANES + 1;
        if (pane == 1 && Prefs.lastChapter() != c) cutscene(a, c); else pane(a, c, pane);
    }

    public static void cutscene(Activity a, int id) {
        Intent i = new Intent(a, CutsceneActivity.class);
        i.putExtra("cut", id);
        a.startActivity(i);
        a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    public static void pane(Activity a, int chapter, int pane) {
        Intent i = new Intent(a, GameActivity.class);
        i.putExtra("chapter", chapter);
        i.putExtra("pane", pane);
        a.startActivity(i);
        a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /** What comes after a cutscene finished. */
    public static void afterCutscene(Activity a, int id) {
        if (id == CUT_PROLOGUE) cutscene(a, 1);
        else if (id >= 1 && id <= 7) pane(a, id, 1);
        else if (id == CUT_DAD_LEAVES) cutscene(a, 2);
        else if (id == CUT_REUNION) {
            Prefs.reach(FINALE);
            cutscene(a, CUT_FINALE);
        } else if (id == CUT_FINALE) {
            Prefs.reach(FINISHED);
            Intent i = new Intent(a, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            a.startActivity(i);
        }
        a.finish();
    }

    /** What comes after a pane was cleared. */
    public static void afterPane(Activity a, int chapter, int pane) {
        Prefs.reach(Math.min(FINALE, index(chapter, pane) + 1));
        if (pane < PANES) pane(a, chapter, pane + 1);
        else if (chapter == 1) cutscene(a, CUT_DAD_LEAVES);
        else if (chapter == 7) cutscene(a, CUT_REUNION);
        else cutscene(a, chapter + 1);
        a.finish();
    }

    public static int titleRes(int chapter) {
        switch (chapter) {
            case 1: return R.string.ch_1;
            case 2: return R.string.ch_2;
            case 3: return R.string.ch_3;
            case 4: return R.string.ch_4;
            case 5: return R.string.ch_5;
            case 6: return R.string.ch_6;
            case 7: return R.string.ch_7;
            default: return R.string.ch_8;
        }
    }

    public static int mood(int chapter) {
        switch (chapter) {
            case 1: return Synth.M_ATTIC;
            case 2: return Synth.M_BUS;
            case 3: return Synth.M_CAFE;
            case 4: return Synth.M_NIGHT;
            case 5: return Synth.M_HOSPITAL;
            case 6: return Synth.M_TOWER;
            case 7: return Synth.M_TRAIN;
            case 8: return Synth.M_FINALE;
            default: return Synth.M_RELAX;
        }
    }

    public static int interior(int chapter) {
        switch (chapter) {
            case 1: return Synth.I_CLOCK;
            case 2: return Synth.I_BUS;
            case 3: return Synth.I_CAFE;
            case 4: return Synth.I_RADIO;
            case 5: return Synth.I_MONITOR;
            case 6: return Synth.I_WIND;
            case 7: return Synth.I_TRAIN;
            default: return Synth.I_ROOM;
        }
    }

    private Story() {}
}
