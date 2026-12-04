package com.maximasoft.onedrop.engine;

/** A water drop sliding on the glass. Units are grid cells. */
public final class Drop {
    public static final float MIN_MASS = 0.3f;
    public static final float MAX_MASS = 6f;

    public float x, y, vx, vy, mass;
    /** cool-downs so a freshly split drop does not instantly merge back / split again */
    public float mergeCd, splitCd;
    /** 0..1 how hot the drop currently is (for steam particles) */
    public float heat;
    /** jelly wobble (visual) */
    public float wob, wobV;
    /** blink timer for the eyes (visual) */
    public float blink = 2f;
    /** smoothed velocity direction for the stretched shape */
    public float sx, sy;
    public final int id;
    private static int ids;

    public Drop(float x, float y, float mass) {
        this.x = x;
        this.y = y;
        this.mass = mass;
        id = ++ids;
    }

    public float r() {
        return Math.min(0.75f, 0.30f * (float) Math.sqrt(mass));
    }

    public float speed() {
        return (float) Math.sqrt(vx * vx + vy * vy);
    }
}
