package com.maximasoft.onedrop;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings and story progress. */
public final class Prefs {
    private static SharedPreferences sp;

    public static void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("onedrop", Context.MODE_PRIVATE);
        migrate();
    }

    /** 1.0 had three panes per window; 1.1 has five (the bonus is slot 3, old pane 3 is slot 4). */
    private static void migrate() {
        if (sp.getInt("layout", 1) >= 2) return;
        SharedPreferences.Editor e = sp.edit().putInt("layout", 2);
        if (sp.contains("progress")) {
            int old = sp.getInt("progress", 0), now;
            if (old >= 22) now = Story.FINISHED;
            else if (old >= 21) now = Story.FINALE;
            else now = (old / 3) * Story.PANES + new int[]{0, 1, 3}[old % 3];
            e.putInt("progress", now);
        }
        if (sp.getInt("last_pane", 1) == 3) e.putInt("last_pane", 4);
        e.apply();
    }

    private static boolean b(String k, boolean d) { return sp == null ? d : sp.getBoolean(k, d); }
    private static void pb(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    private static int i(String k, int d) { return sp == null ? d : sp.getInt(k, d); }
    private static void pi(String k, int v) { sp.edit().putInt(k, v).apply(); }
    private static float f(String k, float d) { return sp == null ? d : sp.getFloat(k, d); }
    private static void pf(String k, float v) { sp.edit().putFloat(k, v).apply(); }

    // ---- sound
    public static float music() { return f("music", 0.8f); }
    public static void setMusic(float v) { pf("music", v); }
    public static float sfxVolume() { return f("sfx", 0.9f); }
    public static void setSfxVolume(float v) { pf("sfx", v); }
    public static boolean sounds() { return sfxVolume() > 0.01f; }
    public static boolean vibration() { return b("vibe", true); }
    public static void setVibration(boolean v) { pb("vibe", v); }

    // ---- controls
    public static final int CONTROL_TILT = 0, CONTROL_TOUCH = 1;
    public static int controls() { return i("controls", CONTROL_TILT); }
    public static void setControls(int v) { pi("controls", v); }
    /** 0.5 .. 2 */
    public static float sensitivity() { return f("sens", 1f); }
    public static void setSensitivity(float v) { pf("sens", v); }
    /** recalibrate the neutral angle every time a pane starts */
    public static boolean autoCalibrate() { return b("autocal", true); }
    public static void setAutoCalibrate(boolean v) { pb("autocal", v); }
    public static float neutralX() { return f("nx", 0f); }
    public static float neutralY() { return f("ny", 4.5f); }
    public static void setNeutral(float x, float y) { sp.edit().putFloat("nx", x).putFloat("ny", y).apply(); }
    public static boolean faces() { return b("faces", true); }
    public static boolean narration() { return b("narration", true); }
    public static void setNarration(boolean v) { pb("narration", v); }
    public static void setFaces(boolean v) { pb("faces", v); }

    // ---- progress: index of the furthest pane reached, Story.index(chapter, slot); Story.FINALE / Story.FINISHED
    public static int progress() { return i("progress", 0); }
    public static void reach(int index) { if (index > progress()) pi("progress", index); }
    public static boolean storyStarted() { return b("started", false); }
    public static void setStoryStarted() { pb("started", true); }
    public static int lastChapter() { return i("last_ch", 1); }
    public static int lastPane() { return i("last_pane", 1); }
    public static void setLast(int c, int p) { sp.edit().putInt("last_ch", c).putInt("last_pane", p).apply(); }
    public static boolean finished() { return progress() >= Story.FINISHED; }
    public static int fails(int c, int p) { return i("fails_" + c + p, 0); }
    public static void setFails(int c, int p, int v) { pi("fails_" + c + p, v); }
    public static int relaxMinutes() { return i("relax_min", 0); }
    public static void addRelaxMinute() { pi("relax_min", relaxMinutes() + 1); }
    public static String dailyDone() { return sp.getString("daily_done", ""); }
    public static void setDailyDone(String day) { sp.edit().putString("daily_done", day).apply(); }

    public static void resetProgress() {
        sp.edit().remove("progress").remove("started").remove("last_ch").remove("last_pane").apply();
    }

    private Prefs() {}
}
