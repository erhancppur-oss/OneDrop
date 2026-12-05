package com.maximasoft.onedrop.engine;

import java.util.ArrayList;

/**
 * A pane (level) of the glass, described with an ASCII map 12 cells wide.
 * <pre>
 *  #  window frame / mullion       k  sticker (solid)
 *  S  start                         E  exit (the gutter)
 *  o  small droplet (+0.5)          O  big droplet (+1.2)
 *  d  dust (only a big drop breaks it)
 *  h  heat source (evaporates you)  x  frame screw (splits a big, fast drop)
 *  t  story trigger: someone inside draws on the glass and every 'f' fog wall is wiped away
 *  f  fog wall                      p  pressure pad: holds every 'g' gate open
 *  g  gate (window latch)           P  Pip, the lost twin drop (reaching it wins)
 *  *  golden droplet (bonus panes: counts towards the score)
 * </pre>
 */
public final class LevelDef {
    public static final int HINT_NONE = 0, HINT_TILT = 1, HINT_MERGE = 2, HINT_FOG = 3, HINT_DUST = 4, HINT_BUS = 5,
            HINT_SMALL = 6, HINT_HEAT = 7, HINT_EVAP = 8, HINT_WIPER = 9, HINT_SLIPPERY = 10, HINT_SPLIT = 11,
            HINT_SPEED = 12, HINT_CLEANER = 13, HINT_WIND = 14, HINT_PIP = 15, HINT_RELAX = 16, HINT_GOAL = 17;

    /** bonus panes: no exit, a goal to reach before the timer runs out */
    public static final int GOAL_NONE = 0, GOAL_COLLECT = 1, GOAL_GROW = 2;

    public final int chapter, pane;
    public final String[] map;
    public float friction = 1.7f;
    public float evaporation = 0f;
    public float wind = 0f;
    public float startMass = 1f;
    public boolean bus;
    /** glass is covered with condensation that the drop wipes clean */
    public boolean fogged;
    /** relax mode: no failing, the glass loops forever */
    public boolean endless;
    public int hint = HINT_NONE;
    /** px, py, length, restAngle, sweepAngle, period, phase */
    public final ArrayList<float[]> wipers = new ArrayList<>();
    /** y, x0, x1, width, period, phase */
    public final ArrayList<float[]> cleaners = new ArrayList<>();
    /** rain intensity for visuals 0..1 */
    public float rain = 0.5f;
    public long seed = 1;
    public int goal = GOAL_NONE;
    /** golden drops to catch, or the mass to grow to */
    public float goalTarget;
    public float timeLimit;
    /** bonus panes keep raining new droplets onto the glass */
    public float spawnEvery = 0.8f;
    public int spawnMax = 6;
    /** a harder pane, marked as a challenge in the menus */
    public boolean challenge;

    public LevelDef(int chapter, int pane, String... map) {
        this.chapter = chapter;
        this.pane = pane;
        this.map = map;
    }

    public int width() { return map[0].length(); }
    public int height() { return map.length; }

    public LevelDef friction(float f) { friction = f; return this; }
    public LevelDef evap(float e) { evaporation = e; return this; }
    public LevelDef wind(float w) { wind = w; return this; }
    public LevelDef mass(float m) { startMass = m; return this; }
    public LevelDef bus() { bus = true; return this; }
    public LevelDef fogged() { fogged = true; return this; }
    public LevelDef hint(int h) { hint = h; return this; }
    public LevelDef rain(float r) { rain = r; return this; }
    public LevelDef challenge() { challenge = true; return this; }

    public LevelDef collect(int golden, float seconds) {
        goal = GOAL_COLLECT; goalTarget = golden; timeLimit = seconds; hint = HINT_GOAL; return this;
    }

    public LevelDef grow(float mass, float seconds) {
        goal = GOAL_GROW; goalTarget = mass; timeLimit = seconds; hint = HINT_GOAL; return this;
    }

    public LevelDef spawn(float every, int max) { spawnEvery = every; spawnMax = max; return this; }

    public LevelDef wiper(float px, float py, float len, float restDeg, float sweepDeg, float period, float phase) {
        wipers.add(new float[]{px, py, len, (float) Math.toRadians(restDeg), (float) Math.toRadians(sweepDeg), period, phase});
        return this;
    }

    public LevelDef cleaner(float y, float x0, float x1, float width, float period, float phase) {
        cleaners.add(new float[]{y, x0, x1, width, period, phase});
        return this;
    }
}
