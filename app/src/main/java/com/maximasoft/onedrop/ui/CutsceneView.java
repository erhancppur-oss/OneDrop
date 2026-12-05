package com.maximasoft.onedrop.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import com.maximasoft.onedrop.Prefs;
import com.maximasoft.onedrop.R;
import com.maximasoft.onedrop.Story;
import com.maximasoft.onedrop.audio.Audio;
import com.maximasoft.onedrop.audio.Narrator;
import com.maximasoft.onedrop.audio.Synth;
import com.maximasoft.onedrop.render.DropArt;
import com.maximasoft.onedrop.render.Scenes;

import java.util.ArrayList;
import java.util.Random;

/** Wordless (almost) story scenes: a caption, music, and pictures. */
public final class CutsceneView extends View {
    public interface Listener { void onCutsceneDone(); }

    private final int id;
    private final Listener listener;
    private float t;
    private long last;
    private boolean done;
    private float duration;
    private final boolean holdAtEnd;

    private static final class Caption {
        float a, b; final String text; StaticLayout layout;
        int speaker = Narrator.NARRATOR;
        boolean said;
        String utterance;
        Caption(float a, float b, String text) { this.a = a; this.b = b; this.text = text; }
        Caption by(int who) { speaker = who; return this; }
    }
    private final ArrayList<Caption> captions = new ArrayList<>();
    private final ArrayList<float[]> soundCues = new ArrayList<>(); // time, sound, fired
    private final ArrayList<float[]> musicCues = new ArrayList<>(); // time, mood, fired

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private final Random rnd = new Random(5);
    private Bitmap scene, soft;
    private Canvas sceneC, softC;
    private final float[][] rain = new float[60][];
    private final ArrayList<float[]> specks = new ArrayList<>();
    private final float[][] stars = new float[70][];
    private final String pip;

    public CutsceneView(Context c, int id, Listener l) {
        super(c);
        this.id = id;
        listener = l;
        pip = c.getString(R.string.pip_name);
        for (int i = 0; i < rain.length; i++) rain[i] = new float[]{rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat()};
        for (int i = 0; i < stars.length; i++) stars[i] = new float[]{rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()};
        Audio a = Audio.get();
        switch (id) {
            case Story.CUT_PROLOGUE:
                duration = 25;
                holdAtEnd = false;
                cap(1, 7.5f, R.string.cap_pro_1);
                cap(8, 12.8f, R.string.cap_pro_2);
                cap(13.6f, 19.5f, R.string.cap_pro_3);
                music(0, Synth.M_SAD);
                music(12.8f, Synth.M_STORM);
                sound(13.2f, Synth.S_THUNDER);
                sound(16.2f, Synth.S_THUNDER);
                sound(23.6f, Synth.S_WIPED);
                a.setRain(0.2f);
                a.setInterior(Synth.I_NONE, 0);
                a.prepare(Synth.M_ATTIC);
                break;
            case Story.CUT_DAD_LEAVES:
                duration = 9;
                holdAtEnd = false;
                cap(1, 8, R.string.cap_1_end);
                music(0, Synth.M_SAD);
                a.setRain(0.8f);
                a.setInterior(Synth.I_CLOCK, 0.6f);
                a.prepare(Synth.M_BUS);
                break;
            case Story.CUT_REUNION:
                duration = 20;
                holdAtEnd = false;
                cap(1, 6.5f, R.string.cap_7_end);
                captions.add(new Caption(7.2f, 12.6f, c.getString(R.string.cap_7_end2, pip)));
                captions.add(new Caption(13.2f, 19f, c.getString(R.string.say_reunion)).by(Narrator.PIP));
                music(0, Synth.M_TRAIN);
                sound(7.0f, Synth.S_REUNION);
                a.setRain(0.3f);
                a.setInterior(Synth.I_TRAIN, 0.4f);
                a.prepare(Synth.M_FINALE);
                break;
            case Story.CUT_FINALE:
                duration = 60;
                holdAtEnd = true;
                cap(1, 7.5f, R.string.cap_fin_1);
                cap(10, 16.5f, R.string.cap_fin_2);
                cap(19, 26.5f, R.string.cap_fin_3);
                cap(29, 36.5f, R.string.cap_fin_4);
                cap(39.5f, 48.5f, R.string.cap_fin_5);
                music(0, Synth.M_FINALE);
                sound(28.5f, Synth.S_WIN);
                sound(43.5f, Synth.S_REUNION);
                a.setRain(0.5f);
                a.setInterior(Synth.I_SEA, 0.0f);
                break;
            default: { // window intros 1..7
                duration = 16f;
                holdAtEnd = false;
                int ch = Math.max(1, Math.min(7, id));
                int[] caps = {0, R.string.cap_1, R.string.cap_2, R.string.cap_3, R.string.cap_4, R.string.cap_5, R.string.cap_6, R.string.cap_7};
                int[] says = {0, R.string.say_1, R.string.say_2, R.string.say_3, R.string.say_4, R.string.say_5, R.string.say_6, R.string.say_7};
                int[] who = {0, Narrator.FATHER, Narrator.FATHER, Narrator.DENIZ, Narrator.FATHER, Narrator.GRANDMA, Narrator.PIP, Narrator.DENIZ};
                String s = id == 6 ? c.getString(R.string.cap_6, pip) : c.getString(caps[ch]);
                captions.add(new Caption(1.2f, 7.6f, s));
                captions.add(new Caption(8.2f, 15f, c.getString(says[ch])).by(who[ch]));
                music(0, Story.mood(id));
                a.setRain(0.6f);
                a.setInterior(Story.interior(id), 0.6f);
                a.prepare(Story.mood(id));
            }
        }
        a.duck(1);
    }

    private void cap(float a, float b, int res) { captions.add(new Caption(a, b, getContext().getString(res))); }
    private void sound(float at, int s) { soundCues.add(new float[]{at, s, 0}); }
    private void music(float at, int m) { musicCues.add(new float[]{at, m, 0}); Audio.get().prepare(m); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (scene != null) scene.recycle();
        scene = Bitmap.createBitmap(Math.max(1, w / 7), Math.max(1, h / 7), Bitmap.Config.ARGB_8888);
        sceneC = new Canvas(scene);
        if (soft != null) soft.recycle();
        soft = Bitmap.createBitmap(Math.max(1, w / 3), Math.max(1, h / 3), Bitmap.Config.ARGB_8888);
        softC = new Canvas(soft);
    }

    // ------------------------------------------------------------------ frame

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        voices(dt);
        t += dt;
        for (float[] cue : soundCues) if (cue[2] == 0 && t >= cue[0]) { cue[2] = 1; Audio.get().play((int) cue[1], cue[1] == Synth.S_THUNDER ? 0.8f : 0.7f, 1f); }
        for (float[] cue : musicCues) if (cue[2] == 0 && t >= cue[0]) { cue[2] = 1; Audio.get().playMusic((int) cue[1]); }

        int w = getWidth(), h = getHeight();
        switch (id) {
            case Story.CUT_PROLOGUE: prologue(c, w, h); break;
            case Story.CUT_FINALE: finale(c, w, h); break;
            case Story.CUT_REUNION: reunion(c, w, h); break;
            case Story.CUT_DAD_LEAVES: windowScene(c, w, h, 1, 3, true); break;
            default: windowScene(c, w, h, id, id == 6 ? 3 : (id == 7 ? 1 : 1), false); break;
        }
        // cinematic bars
        p.setColor(0xFF000000);
        float bar = h * 0.06f;
        c.drawRect(0, 0, w, bar, p);
        c.drawRect(0, h - bar, w, h, p);
        drawCaptions(c, w, h);
        // fade in / out
        float fade = Math.min(1, t / 0.8f);
        if (!holdAtEnd) fade = Math.min(fade, Math.max(0, (duration - t) / 0.8f));
        if (fade < 1) c.drawColor(((int) ((1 - fade) * 255) << 24));
        // skip hint
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        tp.setTextSize(Math.min(w, h) * 0.034f);
        tp.setColor(0x66FFFFFF);
        boolean ended = holdAtEnd && t > duration - 6;
        c.drawText(getContext().getString(ended ? R.string.tap_to_continue : R.string.skip) + (ended ? "" : "  ›"), w - w * 0.05f, h - bar * 0.35f, tp);

        if (!done && !holdAtEnd && t >= duration) finish();
        else postInvalidateOnAnimation();
    }

    /** Reads captions aloud; when a line is still being spoken as its caption would fade, everything after it waits. */
    private void voices(float dt) {
        for (Caption cp : captions) {
            if (!cp.said && t >= cp.a) {
                cp.said = true;
                cp.utterance = Narrator.speak(getContext(), cp.text, cp.speaker);
            }
            if (cp.said && t < cp.b && t + dt > cp.b - 0.9f && Narrator.isSpeaking(cp.utterance) && waited < 8f) {
                waited += dt;
                delay(cp, dt);
            }
        }
    }

    private float waited;

    private void delay(Caption current, float dt) {
        current.b += dt;
        for (Caption cp : captions) if (cp != current && cp.a > t) { cp.a += dt; cp.b += dt; }
        for (float[] cue : soundCues) if (cue[2] == 0) cue[0] += dt;
        for (float[] cue : musicCues) if (cue[2] == 0) cue[0] += dt;
        duration += dt;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Narrator.stop();
    }

    private void finish() {
        if (done) return;
        done = true;
        Narrator.stop();
        if (listener != null) listener.onCutsceneDone();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (holdAtEnd && t < duration - 6 && t > 2) t = duration - 6; // jump to the credits
            else if (t > 0.8f) finish();
        }
        return true;
    }

    private void drawCaptions(Canvas c, int w, int h) {
        for (Caption cp : captions) {
            if (t < cp.a || t > cp.b) continue;
            float a = Math.min(1, (t - cp.a) / 0.9f) * Math.min(1, (cp.b - t) / 0.9f);
            if (cp.layout == null) {
                TextPaint q = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                q.setTypeface(Typeface.create("serif", Typeface.ITALIC));
                q.setTextSize(Math.min(w, h) * 0.058f);
                q.setColor(cp.speaker == Narrator.NARRATOR ? 0xFFFFFFFF : 0xFFFFE0B2);
                q.setShadowLayer(w * 0.012f, 0, w * 0.003f, 0xDD000000);
                cp.layout = StaticLayout.Builder.obtain(cp.text, 0, cp.text.length(), q, (int) (w * 0.84f))
                        .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.15f).build();
            }
            c.save();
            c.translate(w * 0.08f, h * 0.76f - cp.layout.getHeight() / 2f + (1 - a) * w * 0.02f);
            cp.layout.getPaint().setAlpha((int) (255 * a));
            cp.layout.draw(c);
            c.restore();
        }
    }

    // ------------------------------------------------------------------ helpers

    private void sky(Canvas c, int w, int h, int top, int bottom) {
        p.setAlpha(255);
        p.setAlpha(255);
        p.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private void glow(Canvas c, float x, float y, float r, int color) { Scenes.glow(c, x, y, r, color); }

    /** two-step upscale = soft focus */
    private void drawSoft(Canvas c, int w, int h) {
        softC.drawBitmap(scene, new Rect(0, 0, scene.getWidth(), scene.getHeight()), new Rect(0, 0, soft.getWidth(), soft.getHeight()), fp);
        c.drawBitmap(soft, new Rect(0, 0, soft.getWidth(), soft.getHeight()), new Rect(0, 0, w, h), fp);
    }

    /** a fluffy cloud out of overlapping, softly shaded puffs */
    private void cloud(Canvas c, float x, float y, float s, int light, int shade) {
        p.setAlpha(255);
        float[][] puffs = {{-1.1f, 0.15f, 0.55f}, {-0.5f, -0.25f, 0.75f}, {0.25f, -0.4f, 0.85f}, {0.95f, -0.05f, 0.65f}, {1.45f, 0.25f, 0.45f}, {0.2f, 0.25f, 0.7f}, {-0.6f, 0.3f, 0.6f}};
        for (float[] pf : puffs) {
            float px = x + pf[0] * s, py = y + pf[1] * s, r = pf[2] * s;
            p.setAlpha(255);
            p.setShader(new RadialGradient(px - r * 0.3f, py - r * 0.4f, r * 1.3f, light, shade, Shader.TileMode.CLAMP));
            c.drawCircle(px, py, r, p);
        }
        p.setShader(null);
    }

    private void rainStreaks(Canvas c, int w, int h, float slant, int color, float speed) {
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        for (float[] r : rain) {
            r[1] += r[2] * speed / 60f;
            r[0] += slant * r[2] * speed / 60f;
            if (r[1] > 1.1f) { r[1] = -0.1f; r[0] = rnd.nextFloat() * 1.4f - 0.2f; }
            if (r[0] > 1.2f) r[0] -= 1.4f;
            if (r[0] < -0.2f) r[0] += 1.4f;
            p.setStrokeWidth(1.5f + r[2] * 1.5f);
            p.setColor(color);
            float len = h * 0.04f * r[2];
            c.drawLine(r[0] * w, r[1] * h, r[0] * w - slant * len, r[1] * h - len, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void vignette(Canvas c, int w, int h, int color) {
        p.setAlpha(255);
        p.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * 0.75f, new int[]{0, 0, color}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private void drop(Canvas c, float x, float y, float r, float vx, float vy, int tint, float mood, float blink) {
        DropArt.draw(c, x, y, r, vx, vy, 0, null, 1, Prefs.faces(), blink, tint, mood);
    }

    private void heart(Canvas c, float x, float y, float s, int color) {
        path.reset();
        path.moveTo(x, y + s * 0.5f);
        path.cubicTo(x - s, y - s * 0.1f, x - s * 0.4f, y - s * 0.8f, x, y - s * 0.25f);
        path.cubicTo(x + s * 0.4f, y - s * 0.8f, x + s, y - s * 0.1f, x, y + s * 0.5f);
        p.setColor(color);
        c.drawPath(path, p);
    }

    private static float ease(float v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }

    // ------------------------------------------------------------------ the window intros (looking through rainy glass)

    private void windowScene(Canvas c, int w, int h, int chapter, int pane, boolean dadLeaves) {
        Scenes.paint(sceneC, scene.getWidth(), scene.getHeight(), chapter, pane, t, -1, -1);
        if (dadLeaves) {
            // the door closes and the light goes out
            float close = ease((t - 3.5f) / 3f);
            Paint q = new Paint();
            q.setColor(0xFF1A120E);
            float sw = scene.getWidth(), sh = scene.getHeight();
            sceneC.drawRect(sw * (1f - 0.18f * close), sh * 0.28f, sw, sh * 0.8f, q);
            if (close > 0.99f) sceneC.drawColor(0x44000000);
        }
        float zoom = 1 + 0.08f * t / duration;
        c.save();
        c.scale(zoom, zoom, w / 2f, h * 0.45f);
        drawSoft(c, w, h);
        c.restore();
        // glass: drops landing and running down
        if (rnd.nextFloat() < 0.5f) specks.add(new float[]{rnd.nextFloat() * w, rnd.nextFloat() * h, w * (0.004f + rnd.nextFloat() * rnd.nextFloat() * 0.012f), 0});
        if (specks.size() > 140) specks.remove(0);
        for (float[] s : specks) {
            s[3] += 1 / 60f;
            if (s[2] > w * 0.011f) s[1] += w * 0.003f; // heavy ones run
            DropArt.speck(c, s[0], s[1], s[2], p, (int) (255 * Math.min(1, s[3] * 3)));
        }
        if (chapter == 6 && !dadLeaves) {
            // Pip on another window across the street
            float x = w * 0.74f, y = h * 0.3f;
            p.setColor(0xCC0E1C2C);
            c.drawRect(x - w * 0.12f, y - w * 0.16f, x + w * 0.12f, y + w * 0.16f, p);
            float pulse = (t % 1.6f) / 1.6f;
            glow(c, x, y, w * (0.06f + pulse * 0.1f), ((int) (140 * (1 - pulse)) << 24) | 0xFF80AB);
            drop(c, x, y + (float) Math.sin(t * 2) * 3, w * 0.03f, 0, 0, DropArt.TINT_PIP, 0, 1);
        }
        rainStreaks(c, w, h, chapter == 2 || chapter == 7 ? -0.8f : 0.1f, 0x30DDEEFF, 1.4f);
        vignette(c, w, h, 0xCC000000);
        // window title
        if (!dadLeaves) {
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            tp.setTextSize(Math.min(w, h) * 0.04f);
            float a = Math.min(1, t / 1.2f) * Math.min(1, Math.max(0, (duration - t) / 1f));
            tp.setColor(((int) (200 * a) << 24) | 0xFFE0B2);
            c.drawText(getContext().getString(R.string.window_n, chapter).toUpperCase(), w / 2f, h * 0.13f, tp);
            tp.setTypeface(Typeface.create("serif", Typeface.ITALIC));
            tp.setTextSize(Math.min(w, h) * 0.075f);
            tp.setColor(((int) (255 * a) << 24) | 0xFFFFFF);
            tp.setShadowLayer(w * 0.01f, 0, 0, 0xAA000000);
            c.drawText(getContext().getString(Story.titleRes(chapter)), w / 2f, h * 0.13f + Math.min(w, h) * 0.09f, tp);
            tp.clearShadowLayer();
        }
    }

    // ------------------------------------------------------------------ prologue

    private void prologue(Canvas c, int w, int h) {
        float u = w / 100f;
        if (t < 13) {
            // night sky over the city; a glowing cloud; two drops are born
            float rise = ease((t - 8) / 5f);
            sky(c, w, h, 0xFF0B1026, 0xFF26203F);
            for (float[] s : stars) {
                float tw = 0.5f + 0.5f * (float) Math.sin(t * 2 + s[2] * 20);
                p.setColor(((int) (180 * tw * s[2]) << 24) | 0xFFFFFF);
                c.drawCircle(s[0] * w, s[1] * h * 0.6f, 1 + s[2] * 2, p);
            }
            // city lights far below
            float cityY = h * (0.95f - rise * 0.25f);
            for (int i = 0; i < 90; i++) {
                float x = (i * 37 % 100) / 100f * w, y = cityY + (i * 53 % 30) / 100f * h * 0.3f;
                glow(c, x, y, u * 1.4f, (i % 5 == 0) ? 0xAAFFCC80 : 0x8890CAF9);
            }
            float cx = w / 2f, cy = h * 0.38f;
            glow(c, cx, cy, u * 70, 0x334FC3F7);
            cloud(c, cx, cy, u * 30, 0xFF5C6B9A, 0xFF2A3157);
            // the two drops
            float b1 = ease((t - 1.5f) / 1.2f), b2 = ease((t - 2.6f) / 1.2f);
            float near = ease((t - 9) / 2f) * u * 3;
            if (b1 > 0) {
                glow(c, cx - u * 9 + near, cy + u * 4, u * 14 * b1, 0x6681D4FA);
                drop(c, cx - u * 9 + near, cy + u * 4, u * 7 * b1, 0, 0, DropArt.TINT_YOU, t > 5 ? 1 : 0, (t % 4) < 0.15f ? -1 : 1);
            }
            if (b2 > 0) {
                glow(c, cx + u * 9 - near, cy + u * 4, u * 14 * b2, 0x66FF80AB);
                drop(c, cx + u * 9 - near, cy + u * 4, u * 7 * b2, 0, 0, DropArt.TINT_PIP, t > 5 ? 1 : 0, (t % 4.6f) < 0.15f ? -1 : 1);
            }
            if (t > 4 && t < 12) {
                float hp = ((t - 4) % 2.5f) / 2.5f;
                heart(c, cx, cy - u * 4 - hp * u * 14, u * 3, ((int) (220 * (1 - hp)) << 24) | 0xFF80AB);
            }
            vignette(c, w, h, 0xBB000000);
        } else if (t < 19.5f) {
            // the storm: lightning, wind; the twins are torn apart
            float s = t - 13;
            sky(c, w, h, 0xFF141826, 0xFF2B2E3D);
            float flash = Math.max(0, 1 - (t - 13.2f) * 3) + Math.max(0, 1 - Math.abs(t - 16.2f) * 4);
            cloud(c, w * 0.3f, h * 0.18f, u * 34, 0xFF3D4458, 0xFF1C2030);
            cloud(c, w * 0.85f, h * 0.12f, u * 26, 0xFF3D4458, 0xFF1C2030);
            rainStreaks(c, w, h, -1.4f, 0x55CFD8DC, 2.2f);
            float split = ease((s - 2.6f) / 2.5f);
            float yy = h * (0.35f + s * 0.02f);
            // you: tumbling down
            drop(c, w * 0.5f - split * u * 8, yy + split * h * 0.2f, u * 6, 0, 30, DropArt.TINT_YOU, split > 0.2f ? -1 : 0, 1);
            // Pip: swept away by the wind, smaller and smaller
            float pr = u * 6 * (1 - split * 0.75f);
            drop(c, w * 0.5f + u * 8 + split * w * 0.55f, yy - split * h * 0.18f, pr, 40, -5, DropArt.TINT_PIP, split > 0.2f ? -1 : 0, 1);
            // wind gusts
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * 0.5f);
            for (int i = 0; i < 6; i++) {
                float gx = ((s * 0.9f + i * 0.21f) % 1.2f) * w * 1.3f - w * 0.2f;
                p.setColor(0x33FFFFFF);
                c.drawLine(gx, h * (0.2f + i * 0.1f), gx + w * 0.3f, h * (0.18f + i * 0.1f), p);
            }
            p.setStyle(Paint.Style.FILL);
            if (flash > 0) c.drawColor(((int) (Math.min(1, flash) * 200) << 24) | 0xE8F0FF);
            vignette(c, w, h, 0xCC000000);
        } else {
            // falling toward a warm attic window... splat
            float s = (t - 19.5f) / 4.2f;
            sky(c, w, h, 0xFF141826, 0xFF2E1E1A);
            float zoom = 1 + ease(s) * 3.2f;
            c.save();
            c.scale(zoom, zoom, w / 2f, h * 0.55f);
            // roof and the lit window
            p.setColor(0xFF2E150D);
            c.drawRect(0, h * 0.4f, w, h, p);
            p.setColor(0xFFFFC27A);
            c.drawRect(w * 0.38f, h * 0.48f, w * 0.62f, h * 0.64f, p);
            glow(c, w / 2f, h * 0.56f, w * 0.3f, 0x88FFB74D);
            p.setColor(0xFF2E150D);
            c.drawRect(w * 0.495f, h * 0.48f, w * 0.505f, h * 0.64f, p);
            c.drawRect(w * 0.38f, h * 0.555f, w * 0.62f, h * 0.565f, p);
            // a small silhouette in the window
            p.setColor(0xFF3A2418);
            c.drawCircle(w * 0.44f, h * 0.6f, w * 0.018f, p);
            c.restore();
            rainStreaks(c, w, h, 0.1f, 0x44CFD8DC, 2f);
            if (t < 23.6f) drop(c, w / 2f, h * (0.2f + s * 0.45f), u * (5 + s * 10), 0, 25, DropArt.TINT_YOU, -1, 1);
            else {
                // splat on the glass
                float k = (t - 23.6f) * 4;
                p.setColor(0x99B3E5FC);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    c.drawCircle(w / 2f + (float) Math.cos(a) * k * u * 8, h * 0.55f + (float) Math.sin(a) * k * u * 8, u * 2, p);
                }
                drop(c, w / 2f, h * 0.55f, u * 14, 0, 0, DropArt.TINT_YOU, -1, (t > 24.2f) ? 1 : -1);
            }
            vignette(c, w, h, 0xCC000000);
        }
    }

    // ------------------------------------------------------------------ reunion on the train window

    private void reunion(Canvas c, int w, int h) {
        Scenes.paint(sceneC, scene.getWidth(), scene.getHeight(), 7, 3, t, -1, -1);
        drawSoft(c, w, h);
        float u = w / 100f;
        // two drops on the glass slide toward each other
        float m = ease((t - 2) / 4.8f);
        float y = h * 0.42f + (float) Math.sin(t) * u;
        if (t < 7) {
            drop(c, w * (0.2f + 0.28f * m), y, u * 7, 6 * (1 - m), 0, DropArt.TINT_YOU, 1, (t % 3) < 0.12f ? -1 : 1);
            drop(c, w * (0.8f - 0.28f * m), y, u * 7, -6 * (1 - m), 0, DropArt.TINT_PIP, 1, (t % 3.4f) < 0.12f ? -1 : 1);
        } else {
            float g = Math.min(1, (t - 7) * 2);
            glow(c, w / 2f, y, u * 30 * g, 0x66FFE0B2);
            drop(c, w / 2f, y, u * (7 + 3 * g), 0, 0, 0x33A0B8F0, 1, (t % 3) < 0.12f ? -1 : 1);
            for (int i = 0; i < 6; i++) {
                float hp = ((t - 7 + i * 0.4f) % 2.4f) / 2.4f;
                heart(c, w / 2f + (float) Math.sin(i * 2.1 + t) * u * 12, y - u * 8 - hp * u * 25, u * 2.6f, ((int) (230 * (1 - hp)) << 24) | 0xFF80AB);
            }
        }
        rainStreaks(c, w, h, -0.3f, 0x22FFFFFF, 1);
        vignette(c, w, h, 0x99000000);
    }

    // ------------------------------------------------------------------ the finale

    private void finale(Canvas c, int w, int h) {
        float u = w / 100f;
        if (t < 9) {
            // A: falling down the side of the building, together
            sky(c, w, h, 0xFF1B2238, 0xFF2D2F4A);
            float scroll = t * h * 0.35f;
            for (int row = -1; row < 8; row++) {
                float y = ((row * h * 0.22f - scroll) % (h * 1.76f) + h * 1.76f) % (h * 1.76f) - h * 0.3f;
                for (int col = 0; col < 3; col++) {
                    float x = w * (0.08f + col * 0.32f);
                    boolean lit = ((row * 7 + col * 3) % 5) < 3;
                    p.setColor(lit ? 0xFFFFC27A : 0xFF263043);
                    c.drawRect(x, y, x + w * 0.22f, y + h * 0.14f, p);
                    if (lit) glow(c, x + w * 0.11f, y + h * 0.07f, w * 0.18f, 0x44FFB74D);
                }
            }
            rainStreaks(c, w, h, 0, 0x44CFD8DC, 2.2f);
            drop(c, w / 2f + (float) Math.sin(t * 1.5) * u * 3, h * 0.45f, u * 10, 0, 30, 0x33A0B8F0, 1, (t % 3) < 0.12f ? -1 : 1);
            vignette(c, w, h, 0xAA000000);
        } else if (t < 18) {
            // B: the gutter and the street: flowing with the rainwater
            float s = t - 9;
            sky(c, w, h, 0xFF1F2440, 0xFF3A3550);
            // street lights reflected in the wet road
            for (int i = 0; i < 8; i++) {
                float x = ((i * 0.18f - s * 0.12f) % 1.4f + 1.4f) % 1.4f * w - w * 0.2f;
                glow(c, x, h * 0.35f, u * 12, 0x88FFCC80);
                glow(c, x, h * 0.75f, u * 10, 0x44FFCC80);
            }
            p.setColor(0xFF15161F);
            c.drawRect(0, h * 0.55f, w, h, p);
            // the curb and the stream of water along it
            p.setColor(0xFF6B6F7A);
            c.drawRect(0, h * 0.55f, w, h * 0.58f, p);
            float wave = (float) Math.sin(s * 3) * u;
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, h * 0.58f, 0, h * 0.68f, 0xCC4FC3F7, 0x5501579B, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.58f + wave * 0.3f, w, h * 0.68f, p);
            p.setShader(null);
            p.setColor(0x66FFFFFF);
            for (int i = 0; i < 14; i++) {
                float x = ((i * 0.09f + s * 0.35f) % 1.2f) * w;
                c.drawRect(x, h * 0.6f + (i % 3) * u * 2, x + u * 6, h * 0.6f + (i % 3) * u * 2 + u * 0.5f, p);
            }
            drop(c, w * 0.45f, h * 0.6f + wave, u * 9, 20, 0, 0x33A0B8F0, 1, (t % 3) < 0.12f ? -1 : 1);
            rainStreaks(c, w, h, 0.1f, 0x33CFD8DC, 1.4f);
            vignette(c, w, h, 0xAA000000);
        } else if (t < 28) {
            // C: a brook through the park at dawn, widening into the sea
            float s = (t - 18) / 10f;
            int top = blend(0xFF2B2550, 0xFFF6A97A, s), bottom = blend(0xFF5C4A6E, 0xFFFFD8A8, s);
            sky(c, w, h, top, bottom);
            glow(c, w * 0.5f, h * 0.48f, w * (0.4f + s * 0.5f), ((int) (150 * s) << 24) | 0xFFCC80);
            // hills
            p.setColor(blend(0xFF1E2E25, 0xFF3F6B45, s));
            c.drawCircle(w * 0.1f, h * 0.75f, w * 0.5f, p);
            c.drawCircle(w * 0.95f, h * 0.8f, w * 0.55f, p);
            // the brook: a widening ribbon toward the horizon
            path.reset();
            float spread = 0.05f + s * 0.45f;
            path.moveTo(w * (0.5f - spread), h * 0.5f);
            path.lineTo(w * (0.5f + spread), h * 0.5f);
            path.lineTo(w * 0.85f, h);
            path.lineTo(w * 0.15f, h);
            path.close();
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, h * 0.5f, 0, h, blend(0xFF8FB8D8, 0xFFFFE0B2, s), 0xFF2F6E9E, Shader.TileMode.CLAMP));
            c.drawPath(path, p);
            p.setShader(null);
            p.setColor(0x55FFFFFF);
            for (int i = 0; i < 10; i++) {
                float k = ((i * 0.1f + (t - 18) * 0.25f) % 1f);
                float y = h * (0.5f + k * 0.5f);
                c.drawRect(w * 0.5f - u * (2 + k * 12), y, w * 0.5f + u * (2 + k * 12), y + u * 0.4f, p);
            }
            drop(c, w * 0.5f, h * (0.85f - s * 0.25f), u * (9 - s * 4), 0, -10, 0x33A0B8F0, 1, (t % 3) < 0.12f ? -1 : 1);
            vignette(c, w, h, 0x88000000);
        } else if (t < 38.5f) {
            // D: the sea at sunrise; you dissolve into light and rise
            float s = (t - 28) / 10.5f;
            float lift = ease(s) * h * 0.25f;
            sky(c, w, h, 0xFFFFB07A, 0xFFFFE6C0);
            float sunY = h * (0.52f - s * 0.22f) + lift;
            glow(c, w / 2f, sunY, w * 0.8f, 0xAAFFF3C4);
            p.setColor(0xFFFFF6D8);
            c.drawCircle(w / 2f, sunY, w * 0.11f, p);
            float sea = h * 0.55f + lift;
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, sea, 0, h, 0xFFFFA06A, 0xFF2F5E8E, Shader.TileMode.CLAMP));
            c.drawRect(0, sea, w, h + lift, p);
            p.setShader(null);
            // glitter path of the sun
            for (int i = 0; i < 40; i++) {
                float yy = sea + (i * 0.025f) * h * 0.5f;
                float wd = u * (2 + i * 0.6f);
                float tw = 0.5f + 0.5f * (float) Math.sin(t * 6 + i * 1.7);
                p.setColor(((int) (200 * tw) << 24) | 0xFFF8E1);
                c.drawRect(w / 2f - wd * tw, yy, w / 2f + wd * tw, yy + u * 0.35f, p);
            }
            // the drop shimmers and becomes vapour
            float dissolve = ease((s - 0.3f) / 0.5f);
            float dy = sea - u * 4 - dissolve * h * 0.35f;
            if (dissolve < 0.95f) {
                p.setAlpha(255);
                drop(c, w / 2f, dy, u * 8 * (1 - dissolve * 0.6f), 0, 0, 0x33FFE0B2, 1, (t % 3) < 0.12f ? -1 : 1);
            }
            for (int i = 0; i < 40 * dissolve; i++) {
                float k = ((i * 0.137f + t * 0.3f) % 1f);
                float x = w / 2f + (float) Math.sin(i * 2.3 + t) * u * (6 + k * 20);
                float y = dy - k * h * 0.4f;
                glow(c, x, y, u * (1.5f + k * 3), ((int) (180 * (1 - k)) << 24) | 0xFFFFFF);
            }
            vignette(c, w, h, 0x66000000);
        } else {
            // E: a new cloud in the morning sky; two drops wake up side by side
            float s = t - 38.5f;
            sky(c, w, h, 0xFF7EC8F2, 0xFFFFE2EC);
            glow(c, w * 0.8f, h * 0.15f, w * 0.6f, 0x88FFFDE7);
            cloud(c, w * 0.15f, h * 0.2f, u * 16, 0xFFFFFFFF, 0xFFE3E8F5);
            cloud(c, w * 0.9f, h * 0.75f, u * 20, 0xFFFFFFFF, 0xFFE3E8F5);
            float cx = w / 2f, cy = h * 0.47f;
            cloud(c, cx, cy, u * 32, 0xFFFFFFFF, 0xFFDCE3F2);
            boolean awake = s > 4.5f;
            float look = ease((s - 6) / 1.2f) * 3;
            float by = cy + u * 3 + (float) Math.sin(s * 1.2) * u * 0.6f;
            if (!awake) {
                // sleeping: eyes closed, breathing slowly
                drop(c, cx - u * 9, by, u * 7, 0, 0, DropArt.TINT_YOU, 0, -1);
                drop(c, cx + u * 9, by, u * 7, 0, 0, DropArt.TINT_PIP, 0, -1);
                p.setColor(0x995C6BC0);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTypeface(Typeface.create("serif", Typeface.ITALIC));
                tp.setTextSize(u * 4);
                tp.setColor(0x885C6BC0);
                float zz = (s % 2f) / 2f;
                c.drawText("z", cx + u * 15, by - u * 8 - zz * u * 8, tp);
            } else {
                float blink = (s % 3.5f) < 0.12f ? -1 : 1;
                drop(c, cx - u * 9, by, u * 7, look * 4, 0, DropArt.TINT_YOU, s > 7 ? 1 : 0, blink);
                drop(c, cx + u * 9, by, u * 7, -look * 4, 0, DropArt.TINT_PIP, s > 7 ? 1 : 0, (s % 3.9f) < 0.12f ? -1 : 1);
                if (s > 7.5f) for (int i = 0; i < 5; i++) {
                    float hp = ((s - 7.5f + i * 0.5f) % 2.5f) / 2.5f;
                    heart(c, cx + (float) Math.sin(i * 1.7) * u * 6, by - u * 9 - hp * u * 18, u * 2.4f, ((int) (230 * (1 - hp)) << 24) | 0xFF80AB);
                }
            }
            // the end + credits
            if (t > duration - 9) {
                float a = Math.min(1, (t - (duration - 9)) / 1.5f);
                p.setColor(((int) (120 * a) << 24) | 0x0B1420);
                c.drawRect(0, 0, w, h, p);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTypeface(Typeface.create("serif", Typeface.ITALIC));
                tp.setTextSize(u * 11);
                tp.setColor(((int) (255 * a) << 24) | 0xFFFFFF);
                tp.setShadowLayer(u, 0, 0, 0x88000000);
                c.drawText(getContext().getString(R.string.the_end), cx, h * 0.28f, tp);
                float b = Math.min(1, Math.max(0, (t - (duration - 7)) / 1.5f));
                tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                tp.setTextSize(u * 4.2f);
                tp.setColor(((int) (230 * b) << 24) | 0xFFF3E0);
                c.drawText(getContext().getString(R.string.app_name), cx, h * 0.66f, tp);
                c.drawText(getContext().getString(R.string.developed_by), cx, h * 0.72f, tp);
                tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                tp.setTextSize(u * 7);
                tp.setColor(((int) (255 * b) << 24) | 0xFFD180);
                c.drawText("Maximasoft", cx, h * 0.79f, tp);
                tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                tp.setTextSize(u * 3.8f);
                tp.setColor(((int) (200 * b) << 24) | 0xFFFFFF);
                c.drawText(getContext().getString(R.string.thanks), cx, h * 0.85f, tp);
                tp.clearShadowLayer();
            }
        }
    }

    private static int blend(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }
}
