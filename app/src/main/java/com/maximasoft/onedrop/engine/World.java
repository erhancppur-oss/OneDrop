package com.maximasoft.onedrop.engine;

import java.util.ArrayList;
import java.util.Random;

/** Physics and rules of one pane of glass. Units: grid cells, seconds. Y grows downwards. */
public final class World {
    public static final int PLAYING = 0, WON = 1, LOST = 2;
    public static final int LOST_EVAPORATED = 1, LOST_WIPED = 2, LOST_TIME = 3;

    public static final int EV_MERGE = 1, EV_PICKUP = 2, EV_SPLIT = 3, EV_DUST = 4, EV_EVAP = 5, EV_WIPED = 6,
            EV_WIN = 7, EV_PAD = 8, EV_GATE = 9, EV_FOG = 10, EV_BUMP = 11, EV_REUNION = 12, EV_JOLT = 13, EV_WRAP = 14, EV_GOLD = 15;

    /** acceleration at full tilt (cells / s^2) */
    public static final float ACC = 26f;
    public static final float STICK = 0.07f;
    public static final float RESTITUTION = 0.25f;
    public static final float BREAK_MASS = 2f;
    public static final float SPLIT_MASS = 1.5f;
    public static final float HEAT_RATE = 0.55f;

    public static final class Pickup {
        public float x, y, mass, phase;
        public boolean alive = true;
        public boolean gold;
        /** seconds since it appeared (for the pop-in animation) */
        public float age = 10;
        Pickup(float x, float y, float m, float ph) { this.x = x; this.y = y; mass = m; phase = ph; }
    }

    public static final class Wiper {
        public final float px, py, len, rest, sweep, period, phase;
        public float ang, warn;
        public boolean moving;
        Wiper(float[] a) { px = a[0]; py = a[1]; len = a[2]; rest = a[3]; sweep = a[4]; period = a[5]; phase = a[6]; ang = rest; }
        public float tipX() { return px + (float) Math.cos(ang) * len; }
        public float tipY() { return py - (float) Math.sin(ang) * len; }
    }

    public static final class Cleaner {
        public final float y, x0, x1, width, period, phase;
        public float x;
        Cleaner(float[] a) { y = a[0]; x0 = a[1]; x1 = a[2]; width = a[3]; period = a[4]; phase = a[5]; x = x0; }
    }

    public static final class Event {
        public final int type;
        public final float x, y, v;
        Event(int t, float x, float y, float v) { type = t; this.x = x; this.y = y; this.v = v; }
    }

    public final LevelDef def;
    public final int W, H;
    public final char[][] grid;
    /** time when each fog cell is wiped clear (MAX_VALUE = still fogged) */
    public final float[][] fogClear;
    public final ArrayList<Drop> drops = new ArrayList<>();
    public final ArrayList<Pickup> pickups = new ArrayList<>();
    public final ArrayList<float[]> heats = new ArrayList<>();
    public final ArrayList<float[]> screws = new ArrayList<>();
    public final ArrayList<Wiper> wipers = new ArrayList<>();
    public final ArrayList<Cleaner> cleaners = new ArrayList<>();
    public final ArrayList<Event> events = new ArrayList<>();

    public float t;
    public int state = PLAYING, lostReason;
    public float endX, endY;
    public boolean reunion;
    public boolean triggered;
    public float triggerTime = -1, trigX, trigY;
    /** ordered points of the finger drawing (x, y, time) */
    public final ArrayList<float[]> drawing = new ArrayList<>();
    public boolean hasPip;
    public float pipX, pipY;
    public float gateOpen;
    public boolean padPressed;
    private float padGrace;
    public float startX, startY;
    // bus
    public boolean busStopped;
    public float curve;
    private float nextJolt = 1f;
    public float joltX, joltY;
    // wind
    public float windNow;
    // bonus goal
    public int score;
    private float spawnT;
    private final Random rnd;

    public World(LevelDef def) {
        this.def = def;
        W = def.width();
        H = def.height();
        rnd = new Random(def.seed * 31 + def.chapter * 7 + def.pane);
        grid = new char[H][W];
        fogClear = new float[H][W];
        for (int j = 0; j < H; j++) {
            String row = def.map[j];
            for (int i = 0; i < W; i++) {
                char ch = i < row.length() ? row.charAt(i) : '#';
                fogClear[j][i] = Float.MAX_VALUE;
                float cx = i + 0.5f, cy = j + 0.5f;
                switch (ch) {
                    case 'S': startX = cx; startY = cy; ch = '.'; break;
                    case 'o': pickups.add(new Pickup(cx, cy, 0.5f, rnd.nextFloat() * 6f)); ch = '.'; break;
                    case 'O': pickups.add(new Pickup(cx, cy, 1.2f, rnd.nextFloat() * 6f)); ch = '.'; break;
                    case '*': { Pickup g = new Pickup(cx, cy, 0.45f, rnd.nextFloat() * 6f); g.gold = true; pickups.add(g); ch = '.'; break; }
                    case 'h': heats.add(new float[]{cx, cy, 1.7f}); ch = '.'; break;
                    case 'x': screws.add(new float[]{cx, cy}); ch = '.'; break;
                    case 'P': hasPip = true; pipX = cx; pipY = cy; ch = '.'; break;
                    case ' ': ch = '.'; break;
                    default: break;
                }
                grid[j][i] = ch;
            }
        }
        drops.add(new Drop(startX, startY, def.startMass));
        for (float[] w : def.wipers) wipers.add(new Wiper(w));
        for (float[] c : def.cleaners) cleaners.add(new Cleaner(c));
        updateHazards();
    }

    // ------------------------------------------------------------------ queries

    public boolean solid(int i, int j) {
        if (i < 0 || i >= W || j < 0 || j >= H) return true;
        char c = grid[j][i];
        switch (c) {
            case '#': case 'k': case 'd': return true;
            case 'f': return t < fogClear[j][i];
            case 'g': return gateOpen < 0.5f;
            default: return false;
        }
    }

    public char at(float x, float y) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y);
        if (i < 0 || i >= W || j < 0 || j >= H) return '#';
        return grid[j][i];
    }

    public float totalMass() {
        float m = 0;
        for (Drop d : drops) m += d.mass;
        return m;
    }

    /** centre of the drops, for the camera */
    public float focusY() {
        if (drops.isEmpty()) return endY;
        float y = 0, m = 0;
        for (Drop d : drops) { y += d.y * d.mass; m += d.mass; }
        return y / m;
    }

    private void emit(int type, float x, float y, float v) {
        if (events.size() < 64) events.add(new Event(type, x, y, v));
    }

    // ------------------------------------------------------------------ simulation

    /** @param tx tilt to the right, @param ty tilt downwards, both roughly in g (-1..1). */
    public void step(float dt, float tx, float ty) {
        if (dt > 0.05f) dt = 0.05f;
        if (state != PLAYING) {
            t += dt;
            return;
        }
        t += dt;
        float mag = (float) Math.sqrt(tx * tx + ty * ty);
        if (mag > 1f) { tx /= mag; ty /= mag; mag = 1f; }
        if (mag < STICK) { tx = 0; ty = 0; }

        float ax = tx * ACC, ay = ty * ACC;
        // the bus: curves push you sideways, potholes jolt you, at the stops all is calm
        joltX *= Math.max(0, 1 - dt * 9);
        joltY *= Math.max(0, 1 - dt * 9);
        if (def.bus) {
            float cyc = t % 26f;
            busStopped = cyc > 21f;
            if (!busStopped) {
                float s = (float) Math.sin(t * 2 * Math.PI / 10.0);
                curve = Math.signum(s) * (float) Math.pow(Math.abs(s), 1.6) * 0.55f;
                nextJolt -= dt;
                if (nextJolt <= 0) {
                    nextJolt = 0.6f + rnd.nextFloat() * 1.4f;
                    joltX = (rnd.nextFloat() - 0.5f) * 30f;
                    joltY = (rnd.nextFloat() - 0.3f) * 26f;
                    emit(EV_JOLT, 0, 0, 1);
                }
            } else {
                curve *= Math.max(0, 1 - dt * 2);
            }
            ax += curve * ACC + joltX;
            ay += joltY;
        }
        if (def.wind != 0) {
            float gust = (float) (0.55 + 0.3 * Math.sin(t * 0.9) + 0.25 * Math.sin(t * 2.3 + 1) + (Math.sin(t * 0.31) > 0.7 ? 0.5 : 0));
            windNow = def.wind * gust;
            ax += windNow * ACC;
        }

        for (int k = 0; k < drops.size(); k++) {
            Drop d = drops.get(k);
            d.mergeCd -= dt;
            d.splitCd -= dt;
            float big = 0.6f + 0.4f * d.mass;
            d.vx += ax * dt * (0.85f + 0.15f * big);
            d.vy += ay * dt * (0.85f + 0.15f * big);
            float damp = def.friction / big;
            float f = Math.max(0, 1 - damp * dt);
            d.vx *= f;
            d.vy *= f;
            float vmax = 6f + 2.6f * d.mass;
            float sp = d.speed();
            if (sp > vmax) { d.vx *= vmax / sp; d.vy *= vmax / sp; sp = vmax; }
            // sub-steps so we never tunnel through a frame
            float r = d.r();
            int n = Math.max(1, (int) Math.ceil(sp * dt / (r * 0.45f)));
            float h = dt / n;
            for (int s = 0; s < n; s++) {
                d.x += d.vx * h;
                d.y += d.vy * h;
                collide(d);
                collide(d);
            }
            // jelly + visuals
            d.wobV += (-d.wob * 90f - d.wobV * 7f) * dt;
            d.wob += d.wobV * dt;
            d.sx += (d.vx - d.sx) * Math.min(1, dt * 8);
            d.sy += (d.vy - d.sy) * Math.min(1, dt * 8);
            d.blink -= dt;
            if (d.blink < -0.14f) d.blink = 2f + rnd.nextFloat() * 3.5f;
        }

        screwsAndMerges();
        pickupsAndHeat(dt);
        updateHazards();
        padsAndGates(dt);
        triggers();
        if (def.endless) wrap();
        if (def.goal != LevelDef.GOAL_NONE) spawnBonus(dt);
        checkEnd();
    }

    private void collide(Drop d) {
        float r = d.r();
        int i0 = (int) Math.floor(d.x - r), i1 = (int) Math.floor(d.x + r);
        int j0 = (int) Math.floor(d.y - r), j1 = (int) Math.floor(d.y + r);
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                if (!solid(i, j)) continue;
                float cx = clamp(d.x, i, i + 1), cy = clamp(d.y, j, j + 1);
                float dx = d.x - cx, dy = d.y - cy;
                float dd = dx * dx + dy * dy;
                if (dd >= r * r) continue;
                float dist = (float) Math.sqrt(dd);
                float nx, ny, pen;
                if (dist < 1e-4f) {
                    // centre inside the cell: leave by the nearest face
                    float l = d.x - i, rr = i + 1 - d.x, u = d.y - j, b = j + 1 - d.y;
                    float m = Math.min(Math.min(l, rr), Math.min(u, b));
                    if (m == l) { nx = -1; ny = 0; } else if (m == rr) { nx = 1; ny = 0; } else if (m == u) { nx = 0; ny = -1; } else { nx = 0; ny = 1; }
                    pen = m + r;
                } else {
                    nx = dx / dist;
                    ny = dy / dist;
                    pen = r - dist;
                }
                float vn = d.vx * nx + d.vy * ny;
                if (i >= 0 && i < W && j >= 0 && j < H && grid[j][i] == 'd' && d.mass >= BREAK_MASS && -vn > 2.0f) {
                    grid[j][i] = '.';
                    d.vx *= 0.75f;
                    d.vy *= 0.75f;
                    d.wobV += 4;
                    emit(EV_DUST, i + 0.5f, j + 0.5f, 1);
                    continue;
                }
                d.x += nx * pen;
                d.y += ny * pen;
                if (vn < 0) {
                    d.vx -= (1 + RESTITUTION) * vn * nx;
                    d.vy -= (1 + RESTITUTION) * vn * ny;
                    if (-vn > 3.5f) {
                        d.wobV += Math.min(8, -vn);
                        emit(EV_BUMP, d.x - nx * r, d.y - ny * r, Math.min(1, -vn / 12f));
                    }
                }
            }
        }
    }

    private void screwsAndMerges() {
        // sharp screws split big, fast drops in two
        for (int k = 0; k < drops.size(); k++) {
            Drop d = drops.get(k);
            float r = d.r();
            for (float[] s : screws) {
                float dx = d.x - s[0], dy = d.y - s[1];
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float rr = r + 0.2f;
                if (dist >= rr) continue;
                float nx = dist < 1e-4f ? 0 : dx / dist, ny = dist < 1e-4f ? -1 : dy / dist;
                float sp = d.speed();
                if (d.mass >= SPLIT_MASS && sp > 3f && d.splitCd <= 0 && drops.size() < 4) {
                    float half = d.mass / 2f;
                    // split perpendicular to the motion
                    float px = sp > 0.01f ? -d.vy / sp : 1, py = sp > 0.01f ? d.vx / sp : 0;
                    Drop e = new Drop(d.x, d.y, half);
                    d.mass = half;
                    float nr = d.r();
                    d.x = s[0] + px * (nr + 0.32f);
                    d.y = s[1] + py * (nr + 0.32f);
                    e.x = s[0] - px * (nr + 0.32f);
                    e.y = s[1] - py * (nr + 0.32f);
                    float keep = 0.7f;
                    e.vx = d.vx * keep - px * 2.5f;
                    e.vy = d.vy * keep - py * 2.5f;
                    d.vx = d.vx * keep + px * 2.5f;
                    d.vy = d.vy * keep + py * 2.5f;
                    d.mergeCd = e.mergeCd = 1.2f;
                    d.splitCd = e.splitCd = 1.2f;
                    d.wobV += 8;
                    e.wobV += 8;
                    drops.add(e);
                    emit(EV_SPLIT, s[0], s[1], 1);
                    break;
                }
                d.x = s[0] + nx * rr;
                d.y = s[1] + ny * rr;
                float vn = d.vx * nx + d.vy * ny;
                if (vn < 0) { d.vx -= (1 + RESTITUTION) * vn * nx; d.vy -= (1 + RESTITUTION) * vn * ny; }
            }
        }
        // drops that touch become one
        for (int a = 0; a < drops.size(); a++) {
            for (int b = a + 1; b < drops.size(); b++) {
                Drop p = drops.get(a), q = drops.get(b);
                if (p.mergeCd > 0 || q.mergeCd > 0) continue;
                float dx = p.x - q.x, dy = p.y - q.y;
                float lim = (p.r() + q.r()) * 0.85f;
                if (dx * dx + dy * dy < lim * lim) {
                    float m = p.mass + q.mass;
                    p.x = (p.x * p.mass + q.x * q.mass) / m;
                    p.y = (p.y * p.mass + q.y * q.mass) / m;
                    p.vx = (p.vx * p.mass + q.vx * q.mass) / m;
                    p.vy = (p.vy * p.mass + q.vy * q.mass) / m;
                    p.mass = Math.min(Drop.MAX_MASS, m);
                    p.wobV += 6;
                    drops.remove(b);
                    b--;
                    collide(p);
                    emit(EV_MERGE, p.x, p.y, m);
                }
            }
        }
    }

    private void pickupsAndHeat(float dt) {
        for (int k = drops.size() - 1; k >= 0; k--) {
            Drop d = drops.get(k);
            float r = d.r();
            for (Pickup p : pickups) {
                if (!p.alive) continue;
                float pr = 0.30f * (float) Math.sqrt(p.mass) * 0.9f;
                float dx = d.x - p.x, dy = d.y - p.y;
                if (dx * dx + dy * dy < (r + pr) * (r + pr)) {
                    p.alive = false;
                    d.wobV += 5;
                    if (p.gold) {
                        score++;
                        if (d.mass < 2.6f) d.mass = Math.min(2.6f, d.mass + 0.04f);
                        emit(EV_GOLD, p.x, p.y, score);
                    } else {
                        if (d.mass + p.mass <= Drop.MAX_MASS) d.mass += p.mass;
                        emit(EV_PICKUP, p.x, p.y, d.mass);
                    }
                }
            }
            float heat = 0;
            for (float[] h : heats) {
                float dx = d.x - h[0], dy = d.y - h[1];
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist < h[2]) heat = Math.max(heat, 1 - dist / h[2]);
            }
            d.heat = heat;
            float loss = def.evaporation + heat * HEAT_RATE;
            if (def.endless) loss = 0;
            d.mass -= loss * dt;
            if (d.mass < Drop.MIN_MASS) {
                drops.remove(k);
                emit(EV_EVAP, d.x, d.y, 1);
                endX = d.x;
                endY = d.y;
            }
        }
        if (def.endless) {
            // keep the relaxing glass alive: drops that grow too big shed a little droplet behind
            for (Drop d : drops) {
                if (d.mass > 3.5f && d.speed() > 2f) {
                    d.mass -= 0.5f;
                    float sp = d.speed();
                    pickups.add(new Pickup(d.x - d.vx / sp * (d.r() + 0.4f), d.y - d.vy / sp * (d.r() + 0.4f), 0.5f, rnd.nextFloat() * 6));
                }
            }
        }
    }

    private void updateHazards() {
        for (Wiper w : wipers) {
            float c = ((t + w.phase) % w.period) / w.period;
            final float sweepFrac = 0.3f;
            if (c < sweepFrac) {
                float s = c / sweepFrac;
                float e = (float) (1 - Math.cos(2 * Math.PI * s)) / 2f;
                w.ang = w.rest + (w.sweep - w.rest) * e;
                w.moving = true;
                w.warn = 1;
            } else {
                w.ang = w.rest;
                w.moving = false;
                float until = (1 - c) * w.period;
                w.warn = Math.max(0, Math.min(1, 1 - (until - 0.2f) / 1.4f));
            }
        }
        for (Cleaner c : cleaners) {
            float ph = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * (t + c.phase) / c.period));
            c.x = c.x0 + (c.x1 - c.x0) * ph;
        }
        if (state != PLAYING || def.endless) return;
        for (Drop d : drops) {
            float r = d.r();
            for (Wiper w : wipers) {
                if (!w.moving) continue;
                if (segDist(d.x, d.y, w.px, w.py, w.tipX(), w.tipY()) < r + 0.14f) {
                    wiped(d);
                    return;
                }
            }
            for (Cleaner c : cleaners) {
                if (segDist(d.x, d.y, c.x - c.width / 2, c.y, c.x + c.width / 2, c.y) < r + 0.14f) {
                    wiped(d);
                    return;
                }
            }
        }
    }

    private void wiped(Drop d) {
        state = LOST;
        lostReason = LOST_WIPED;
        endX = d.x;
        endY = d.y;
        emit(EV_WIPED, d.x, d.y, d.mass);
    }

    private void padsAndGates(float dt) {
        boolean pressed = false;
        for (Drop d : drops) if (at(d.x, d.y) == 'p') pressed = true;
        if (pressed && !padPressed) emit(EV_PAD, 0, 0, 1);
        padPressed = pressed;
        if (pressed) padGrace = 1.3f; else padGrace -= dt;
        boolean wantOpen = padGrace > 0;
        if (!wantOpen && gateOpen > 0.5f) {
            // never close a gate on top of a drop
            for (Drop d : drops) {
                float r = d.r();
                for (int j = (int) (d.y - r); j <= (int) (d.y + r); j++)
                    for (int i = (int) (d.x - r); i <= (int) (d.x + r); i++)
                        if (i >= 0 && j >= 0 && i < W && j < H && grid[j][i] == 'g') wantOpen = true;
            }
        }
        float before = gateOpen;
        gateOpen += (wantOpen ? 1 : -1) * dt * 3f;
        gateOpen = clamp(gateOpen, 0, 1);
        if ((before < 0.5f) != (gateOpen < 0.5f)) emit(EV_GATE, 0, 0, gateOpen);
    }

    private void triggers() {
        if (triggered) return;
        for (Drop d : drops) {
            if (at(d.x, d.y) == 't') {
                triggered = true;
                triggerTime = t;
                trigX = d.x;
                trigY = d.y;
                scheduleDrawing();
                emit(EV_FOG, d.x, d.y, 1);
                return;
            }
        }
    }

    /** The person inside draws a line through the fog walls, nearest cell first. */
    private void scheduleDrawing() {
        ArrayList<int[]> cells = new ArrayList<>();
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) if (grid[j][i] == 'f') cells.add(new int[]{i, j});
        // order: greedy walk starting from the cell nearest to the trigger
        float cx = trigX, cy = trigY;
        float when = t + 0.5f;
        while (!cells.isEmpty()) {
            int best = 0;
            float bd = Float.MAX_VALUE;
            for (int k = 0; k < cells.size(); k++) {
                float dx = cells.get(k)[0] + 0.5f - cx, dy = cells.get(k)[1] + 0.5f - cy;
                float dd = dx * dx + dy * dy;
                if (dd < bd) { bd = dd; best = k; }
            }
            int[] c = cells.remove(best);
            fogClear[c[1]][c[0]] = when;
            drawing.add(new float[]{c[0] + 0.5f, c[1] + 0.5f, when});
            cx = c[0] + 0.5f;
            cy = c[1] + 0.5f;
            when += 0.16f;
        }
    }

    private void wrap() {
        for (Drop d : drops) {
            if (d.y > H - 2.5f) {
                float shift = H - 6;
                for (Drop e : drops) e.y -= shift;
                for (Pickup p : pickups) p.y -= shift;
                pickups.removeIf(p -> !p.alive || p.y < 1);
                // fresh droplets in the lower part
                for (int k = 0; k < 6; k++) {
                    float px = 1.5f + rnd.nextFloat() * (W - 3), py = 6 + rnd.nextFloat() * (H - 12);
                    if (!solid((int) px, (int) py)) pickups.add(new Pickup(px, py, 0.5f, rnd.nextFloat() * 6));
                }
                emit(EV_WRAP, 0, shift, 0);
                return;
            }
        }
    }

    /** Bonus panes: new droplets keep falling onto the glass, away from the player. */
    private void spawnBonus(float dt) {
        for (Pickup p : pickups) p.age += dt;
        spawnT += dt;
        if (spawnT < def.spawnEvery) return;
        spawnT = 0;
        boolean gold = def.goal == LevelDef.GOAL_COLLECT;
        int alive = 0;
        for (Pickup p : pickups) if (p.alive && p.gold == gold) alive++;
        if (alive >= def.spawnMax) return;
        pickups.removeIf(p -> !p.alive);
        for (int tries = 0; tries < 30; tries++) {
            int i = 1 + rnd.nextInt(W - 2), j = 1 + rnd.nextInt(H - 2);
            if (grid[j][i] != '.' || solid(i, j)) continue;
            float px = i + 0.5f, py = j + 0.5f;
            boolean near = false;
            for (Drop d : drops) if (Math.abs(d.x - px) + Math.abs(d.y - py) < 2.5f) near = true;
            for (float[] h : heats) if (Math.abs(h[0] - px) + Math.abs(h[1] - py) < 1.6f) near = true;
            if (near) continue;
            Pickup p;
            if (gold) {
                p = new Pickup(px, py, 0.45f, rnd.nextFloat() * 6);
                p.gold = true;
            } else {
                p = new Pickup(px, py, rnd.nextFloat() < 0.2f ? 1.2f : 0.5f, rnd.nextFloat() * 6);
            }
            p.age = 0;
            pickups.add(p);
            return;
        }
    }

    /** 0..1 how far the bonus goal is */
    public float goalProgress() {
        if (def.goal == LevelDef.GOAL_COLLECT) return Math.min(1, score / def.goalTarget);
        if (def.goal == LevelDef.GOAL_GROW) return Math.min(1, totalMass() / def.goalTarget);
        return 0;
    }

    public float timeLeft() { return Math.max(0, def.timeLimit - t); }

    private void checkEnd() {
        if (state != PLAYING) return;
        if (def.goal != LevelDef.GOAL_NONE && !drops.isEmpty()) {
            if (goalProgress() >= 1) {
                Drop d = drops.get(0);
                state = WON;
                endX = d.x;
                endY = d.y;
                emit(EV_WIN, d.x, d.y, 1);
                return;
            }
            if (t >= def.timeLimit) {
                Drop d = drops.get(0);
                state = LOST;
                lostReason = LOST_TIME;
                endX = d.x;
                endY = d.y;
                return;
            }
        }
        if (drops.isEmpty()) {
            if (def.endless) {
                drops.add(new Drop(startX, startY, 1f));
                return;
            }
            state = LOST;
            lostReason = LOST_EVAPORATED;
            return;
        }
        for (Drop d : drops) {
            if (hasPip) {
                float dx = d.x - pipX, dy = d.y - pipY;
                float lim = d.r() + 0.4f;
                if (dx * dx + dy * dy < lim * lim) {
                    state = WON;
                    reunion = true;
                    endX = pipX;
                    endY = pipY;
                    emit(EV_REUNION, pipX, pipY, 1);
                    return;
                }
            } else if (at(d.x, d.y) == 'E') {
                state = WON;
                endX = d.x;
                endY = d.y;
                emit(EV_WIN, d.x, d.y, 1);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    public static float segDist(float px, float py, float ax, float ay, float bx, float by) {
        float vx = bx - ax, vy = by - ay;
        float l2 = vx * vx + vy * vy;
        float u = l2 == 0 ? 0 : clamp(((px - ax) * vx + (py - ay) * vy) / l2, 0, 1);
        float dx = ax + vx * u - px, dy = ay + vy * u - py;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
