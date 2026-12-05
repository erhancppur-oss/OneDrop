package com.maximasoft.onedrop.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.maximasoft.onedrop.Prefs;
import com.maximasoft.onedrop.Ui;
import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Synth;
import com.maximasoft.onedrop.engine.Drop;
import com.maximasoft.onedrop.engine.LevelDef;
import com.maximasoft.onedrop.engine.World;
import com.maximasoft.onedrop.render.DropArt;
import com.maximasoft.onedrop.render.GameRenderer;

/** The playing surface: runs the world on its own thread and draws it with a small HUD on top. */
public final class GameView extends SurfaceView implements SurfaceHolder.Callback {
    public interface Listener {
        void onWon(World w);
        void onLost(World w);
        void onPauseTapped();
        void onPhotoTapped();
    }

    public static final int MODE_PLAY = 0, MODE_ATTRACT = 1;

    private final int mode;
    private final LevelDef def;
    private volatile World world;
    private GameRenderer renderer;
    private Listener listener;
    private Thread thread;
    private volatile boolean running;
    public volatile boolean paused;
    private volatile boolean hideHud;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean reported;

    // input
    private volatile float tiltX, tiltY;
    private float touchX0, touchY0, touchX, touchY;
    private boolean touching;

    // hud
    public String title = "", subtitle = "", hint = "";
    private float hudTime;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private StaticLayout hintLayout;
    private float flashWhite;
    private float attractT;
    private final float density;

    public GameView(Context c, LevelDef def, int mode) {
        super(c);
        this.def = def;
        this.mode = mode;
        density = c.getResources().getDisplayMetrics().density;
        world = new World(def);
        getHolder().addCallback(this);
        setFocusable(true);
    }

    public void setListener(Listener l) { listener = l; }
    public World world() { return world; }

    public void setTilt(float x, float y) {
        if (Prefs.controls() == Prefs.CONTROL_TILT || mode == MODE_ATTRACT) {
            tiltX = x;
            tiltY = y;
        }
    }

    public void restart() {
        synchronized (this) {
            world = new World(def);
            reported = false;
            hudTime = 2.2f; // skip the long title the second time
            if (renderer != null) renderer.world = world;
        }
    }

    // ------------------------------------------------------------------ surface

    @Override public void surfaceCreated(SurfaceHolder h) {}

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) {
        stopThread();
        synchronized (this) {
            if (renderer != null) renderer.release();
            renderer = new GameRenderer(w, hh, world);
            renderer.eyes = Prefs.faces();
        }
        running = true;
        thread = new Thread(this::loop, "game");
        thread.start();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        stopThread();
    }

    private void stopThread() {
        running = false;
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) {}
            thread = null;
        }
    }

    // ------------------------------------------------------------------ loop

    private void loop() {
        long last = System.nanoTime();
        float acc = 0;
        final float STEP = 1 / 120f;
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            Canvas c = null;
            try {
                c = getHolder().lockHardwareCanvas();
            } catch (Exception e) {
                try { c = getHolder().lockCanvas(); } catch (Exception ignored) {}
            }
            if (c == null) {
                try { Thread.sleep(16); } catch (InterruptedException ignored) {}
                continue;
            }
            try {
                synchronized (this) {
                    if (!paused) {
                        float tx = tiltX, ty = tiltY;
                        if (mode == MODE_ATTRACT) {
                            attractT += dt;
                            tx = (float) Math.sin(attractT * 0.37) * 0.5f;
                            ty = 0.25f + 0.2f * (float) Math.sin(attractT * 0.23);
                        } else if (Prefs.controls() == Prefs.CONTROL_TOUCH) {
                            tx = touching ? clamp((touchX - touchX0) / (getWidth() * 0.16f)) : 0;
                            ty = touching ? clamp((touchY - touchY0) / (getWidth() * 0.16f)) : 0;
                        }
                        acc += dt;
                        while (acc >= STEP) {
                            world.step(STEP, tx, ty);
                            acc -= STEP;
                        }
                        for (World.Event e : world.events) {
                            renderer.onEvent(e);
                            if (mode == MODE_PLAY) sound(e);
                        }
                        world.events.clear();
                        renderer.update(dt);
                        if (renderer.thunder && mode == MODE_PLAY) Audio.get().play(Synth.S_THUNDER, 0.7f, 1f);
                        wiperSounds();
                        hudTime += dt;
                    }
                    renderer.draw(c);
                    if (mode == MODE_PLAY && !hideHud) drawHud(c, dt);
                    if (flashWhite > 0) {
                        c.drawColor(((int) (flashWhite * 255) << 24) | 0xFFFFFF);
                        flashWhite = Math.max(0, flashWhite - dt * 3);
                    }
                }
            } finally {
                try { getHolder().unlockCanvasAndPost(c); } catch (Exception ignored) {}
            }
            if (mode == MODE_PLAY && !reported && world.state != World.PLAYING && world.t > 0) {
                World w = world;
                float delay = w.state == World.WON ? (w.reunion ? 1600 : 900) : 1100;
                if (w.t - endTime(w) > delay / 1000f) {
                    reported = true;
                    main.post(() -> {
                        if (listener == null) return;
                        if (w.state == World.WON) listener.onWon(w); else listener.onLost(w);
                    });
                }
            }
        }
    }

    private float endAt = -1;
    private World endWorld;

    private float endTime(World w) {
        if (endWorld != w) { endWorld = w; endAt = w.t; }
        return endAt;
    }

    private boolean wiperWasMoving;

    private void wiperSounds() {
        boolean moving = false;
        for (World.Wiper wp : world.wipers) moving |= wp.moving;
        if (moving && !wiperWasMoving && mode == MODE_PLAY) Audio.get().play(Synth.S_WIPER, 0.5f, 1f);
        wiperWasMoving = moving;
    }

    private void sound(World.Event e) {
        Audio a = Audio.get();
        Context c = getContext();
        switch (e.type) {
            case World.EV_MERGE: a.play(Synth.S_MERGE, 0.8f, 1.1f - Math.min(0.4f, e.v * 0.06f)); Ui.vibrate(c, 25, 90); break;
            case World.EV_PICKUP: a.play(Synth.S_PICKUP, 0.7f, 1.25f - Math.min(0.5f, e.v * 0.08f)); Ui.vibrate(c, 12, 60); break;
            case World.EV_GOLD: a.play(Synth.S_PICKUP, 0.85f, 1.3f + Math.min(0.7f, e.v * 0.035f)); a.play(Synth.S_TAP, 0.35f, 1.6f); Ui.vibrate(c, 15, 80); break;
            case World.EV_SPLIT: a.play(Synth.S_SPLIT, 0.9f, 1f); Ui.vibrate(c, 60, 180); break;
            case World.EV_DUST: a.play(Synth.S_DUST, 1f, 1f); Ui.vibrate(c, 80, 200); break;
            case World.EV_EVAP: a.play(Synth.S_EVAP, 0.9f, 1f); break;
            case World.EV_WIPED: a.play(Synth.S_WIPED, 1f, 1f); Ui.vibrate(c, 180, 255); break;
            case World.EV_WIN: a.play(Synth.S_WIN, 0.8f, 1f); Ui.vibrate(c, 40, 120); break;
            case World.EV_REUNION: a.play(Synth.S_REUNION, 0.9f, 1f); Ui.vibrate(c, 120, 140); break;
            case World.EV_PAD: a.play(Synth.S_PAD, 0.8f, 1f); break;
            case World.EV_GATE: a.play(Synth.S_GATE, 0.7f, 1f); break;
            case World.EV_FOG: a.play(Synth.S_FOG, 0.8f, 1f); break;
            case World.EV_BUMP: a.play(Synth.S_BUMP, 0.3f + e.v * 0.5f, 0.9f + e.v * 0.3f); break;
            case World.EV_JOLT: a.play(Synth.S_JOLT, 0.5f, 1f); Ui.vibrate(c, 30, 70); break;
            default: break;
        }
    }

    private static final String STAR = "★", DROPLET = new String(Character.toChars(0x1F4A7));

    private static float clamp(float v) { return Math.max(-1, Math.min(1, v)); }

    // ------------------------------------------------------------------ hud

    private void drawHud(Canvas c, float dt) {
        int w = getWidth(), h = getHeight();
        float u = Math.min(w, h) / 100f;
        float top = u * 9;
        // pause + photo buttons
        drawRoundButton(c, u * 9, top, u * 5.5f);
        p.setColor(0xEEFFFFFF);
        c.drawRect(u * 7.4f, top - u * 2, u * 8.4f, top + u * 2, p);
        c.drawRect(u * 9.6f, top - u * 2, u * 10.6f, top + u * 2, p);
        drawRoundButton(c, w - u * 9, top, u * 5.5f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(u * 0.55f);
        rf.set(w - u * 11.6f, top - u * 1.8f, w - u * 6.4f, top + u * 2f);
        c.drawRoundRect(rf, u * 0.8f, u * 0.8f, p);
        c.drawCircle(w - u * 9, top + u * 0.15f, u * 1.1f, p);
        p.setStyle(Paint.Style.FILL);

        // size meter (not in relax)
        if (!world.def.endless) {
            float m = world.totalMass();
            float bx = w / 2f - u * 16, bw = u * 32, by = top - u * 1.2f, bh = u * 2.4f;
            rf.set(bx, by, bx + bw, by + bh);
            p.setColor(0x55000000);
            c.drawRoundRect(rf, bh / 2, bh / 2, p);
            boolean grow = world.def.goal == com.maximasoft.onedrop.engine.LevelDef.GOAL_GROW;
            float frac = Math.min(1, m / (grow ? world.def.goalTarget : 4f));
            rf.set(bx, by, bx + bw * frac, by + bh);
            boolean shrinking = false;
            for (Drop d : world.drops) shrinking |= d.heat > 0.1f;
            p.setColor(shrinking ? 0xDDFF8A65 : grow ? 0xEEFFD54F : 0xDD81D4FA);
            c.drawRoundRect(rf, bh / 2, bh / 2, p);
            if (world.def.goal == com.maximasoft.onedrop.engine.LevelDef.GOAL_NONE) {
                // tick: big enough to break dust
                float tick = bx + bw * (World.BREAK_MASS / 4f);
                p.setColor(0xAAFFFFFF);
                c.drawRect(tick - 1.5f, by - u * 0.5f, tick + 1.5f, by + bh + u * 0.5f, p);
            }
            DropArt.draw(c, bx - u * 3.4f, top, u * (1.2f + Math.min(1.6f, m * 0.45f)), 0, 0, 0, null, 1, false, 1, DropArt.TINT_YOU, 0);
        }

        // bonus goal: score or growth, and the clock
        if (world.def.goal != com.maximasoft.onedrop.engine.LevelDef.GOAL_NONE) {
            float cy = top + u * 7.5f;
            String goal = world.def.goal == com.maximasoft.onedrop.engine.LevelDef.GOAL_COLLECT
                    ? STAR + " " + world.score + " / " + (int) world.def.goalTarget
                    : DROPLET + " " + Math.round(world.goalProgress() * 100) + "%";
            int secs = (int) Math.ceil(world.timeLeft());
            String clock = (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
            tp.setTextSize(u * 4.6f);
            tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            float gw = tp.measureText(goal), cw = tp.measureText(clock);
            float pad = u * 2.4f, gap = u * 3f, total = gw + cw + gap + pad * 2;
            rf.set(w / 2f - total / 2, cy - u * 3.6f, w / 2f + total / 2, cy + u * 3.6f);
            p.setColor(0x66000000);
            c.drawRoundRect(rf, u * 3.6f, u * 3.6f, p);
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setColor(world.goalProgress() >= 1 ? 0xFFFFF59D : 0xFFFFD54F);
            c.drawText(goal, rf.left + pad, cy + u * 1.6f, tp);
            boolean hurry = secs <= 10 && world.state == World.PLAYING;
            tp.setColor(hurry && ((int) (world.t * 4) % 2 == 0) ? 0xFFFF7043 : 0xFFF3F7FA);
            c.drawText(clock, rf.right - pad - cw, cy + u * 1.6f, tp);
        }

        // bus: curve and stop indicator
        if (world.def.bus) {
            float cx = w / 2f, cy = top + u * 7;
            if (world.busStopped) {
                tp.setTextSize(u * 4);
                tp.setColor(0xFFFFD54F);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                c.drawText(getContext().getString(com.maximasoft.onedrop.R.string.bus_stop), cx, cy + u * 1.4f, tp);
            } else if (Math.abs(world.curve) > 0.08f) {
                float s = Math.signum(world.curve);
                p.setColor(Ui.alpha(0xFFFFD54F, Math.min(1, Math.abs(world.curve) * 2)));
                android.graphics.Path ar = new android.graphics.Path();
                ar.moveTo(cx + s * u * 5, cy);
                ar.lineTo(cx - s * u * 1, cy - u * 3);
                ar.lineTo(cx - s * u * 1, cy + u * 3);
                ar.close();
                c.drawPath(ar, p);
            }
        }

        // title card
        if (hudTime < 4.2f) {
            float a = hudTime < 0.6f ? hudTime / 0.6f : (hudTime > 3.2f ? (4.2f - hudTime) : 1);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTypeface(Typeface.create("serif", Typeface.ITALIC));
            tp.setTextSize(u * 7);
            tp.setColor(Ui.alpha(0xFFFFFFFF, a));
            tp.setShadowLayer(u * 1.5f, 0, u * 0.3f, Ui.alpha(0xCC000000, a));
            c.drawText(title, w / 2f, h * 0.34f, tp);
            tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            tp.setTextSize(u * 4);
            tp.setColor(Ui.alpha(0xFFFFE0B2, a));
            c.drawText(subtitle, w / 2f, h * 0.34f + u * 7, tp);
            tp.clearShadowLayer();
        }

        // hint
        if (hint != null && !hint.isEmpty() && hudTime > 1.2f && hudTime < 11f) {
            float a = Math.min(1, (hudTime - 1.2f) * 2) * Math.min(1, (11f - hudTime));
            if (hintLayout == null) {
                tp.setTextSize(u * 3.9f);
                tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                tp.setTextAlign(Paint.Align.LEFT);
                hintLayout = StaticLayout.Builder.obtain(hint, 0, hint.length(), new TextPaint(tp), (int) (w - u * 22))
                        .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.1f).build();
            }
            float bh = hintLayout.getHeight() + u * 6;
            float by = h - bh - u * 8;
            rf.set(u * 6, by, w - u * 6, by + bh);
            p.setColor(Ui.alpha(0xCC0D1824, a));
            c.drawRoundRect(rf, u * 4, u * 4, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, u * 0.25f));
            p.setColor(Ui.alpha(0x66FFFFFF, a));
            c.drawRoundRect(rf, u * 4, u * 4, p);
            p.setStyle(Paint.Style.FILL);
            c.save();
            c.translate(u * 11, by + u * 3);
            hintLayout.getPaint().setColor(Ui.alpha(0xFFF3F7FA, a));
            hintLayout.draw(c);
            c.restore();
        }

        // touch joystick
        if (Prefs.controls() == Prefs.CONTROL_TOUCH && touching) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * 0.5f);
            p.setColor(0x66FFFFFF);
            c.drawCircle(touchX0, touchY0, w * 0.16f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55FFFFFF);
            float dx = touchX - touchX0, dy = touchY - touchY0, len = (float) Math.hypot(dx, dy), max = w * 0.16f;
            if (len > max) { dx *= max / len; dy *= max / len; }
            c.drawCircle(touchX0 + dx, touchY0 + dy, u * 5, p);
        }
    }

    private void drawRoundButton(Canvas c, float x, float y, float r) {
        p.setColor(0x55101820);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, r * 0.06f));
        p.setColor(0x88FFFFFF);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xEEFFFFFF);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (mode != MODE_PLAY) return false;
        float u = Math.min(getWidth(), getHeight()) / 100f;
        float top = u * 9;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            float x = e.getX(), y = e.getY();
            if (Math.hypot(x - u * 9, y - top) < u * 9) {
                if (listener != null) listener.onPauseTapped();
                return true;
            }
            if (Math.hypot(x - (getWidth() - u * 9), y - top) < u * 9) {
                if (listener != null) listener.onPhotoTapped();
                return true;
            }
            touching = true;
            touchX0 = touchX = x;
            touchY0 = touchY = y;
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            touchX = e.getX();
            touchY = e.getY();
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            touching = false;
            return true;
        }
        return true;
    }

    // ------------------------------------------------------------------ photo

    /** Renders the current moment without HUD into a bitmap (photo mode). */
    public Bitmap capture() {
        synchronized (this) {
            if (renderer == null) return null;
            Bitmap b = Bitmap.createBitmap(renderer.w, renderer.h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            renderer.draw(c);
            flashWhite = 0.8f;
            return b;
        }
    }

    public void release() {
        stopThread();
        synchronized (this) {
            if (renderer != null) renderer.release();
            renderer = null;
        }
    }
}
