package com.maximasoft.onedrop.render;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.maximasoft.onedrop.engine.Drop;
import com.maximasoft.onedrop.engine.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

/** Draws a {@link World}: the blurred life behind the glass, the frames, and the drops on the glass. */
public final class GameRenderer {
    public final int w, h;
    public final float cs;
    public World world;
    public final Theme th;
    public final int chapter, pane;
    public boolean eyes = true;
    public float camY;
    private float camVel;
    private final float viewRows;

    // background: painted small, then blown up twice = depth of field blur
    private final Bitmap small, mid;
    private final Canvas smallC, midC;
    private final float smallScale, midScale;
    private float bgTimer = 1;

    private Bitmap staticBmp;
    private float sScale;
    private Bitmap fogBmp;
    private Canvas fogC;
    private float fogScale, refog;
    private final Bitmap facade;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint add = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint erase = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignette = new Paint();
    private final RectF rf = new RectF();
    private final Rect src = new Rect(), dst = new Rect();
    private final Random rnd = new Random();
    private final Path path = new Path();

    private static final class Bokeh { float x, y, r, vx, ph; int color; }
    private final Bokeh[] bokeh;

    public static final int P_SPLASH = 0, P_STEAM = 1, P_DUST = 2, P_SPARK = 3, P_HEART = 4, P_RING = 5;
    private static final class Part { int type; float x, y, vx, vy, life, max, size; int color; }
    private final ArrayList<Part> parts = new ArrayList<>();

    /** wet trails left by each drop: x, y, time, radius */
    private final HashMap<Integer, ArrayList<float[]>> trails = new HashMap<>();
    /** little droplets on the glass from the rain: x, y, r, life, max */
    private final ArrayList<float[]> specks = new ArrayList<>();
    /** raindrops running down the glass by themselves: x, y, vy, r, life */
    private final ArrayList<float[]> runners = new ArrayList<>();
    private final float[][] streaks;
    private final float[] prevWiper = new float[8];

    public float shake;
    public float flash;
    public boolean thunder;
    private float nextLightning = 9;
    private float time;

    public GameRenderer(int w, int h, World world) {
        this.w = w;
        this.h = h;
        this.world = world;
        chapter = world.def.chapter;
        pane = world.def.pane;
        th = Theme.of(chapter);
        cs = w / (float) world.W;
        viewRows = h / cs;
        int sw = Math.max(24, w / 10), sh = Math.max(24, h / 10);
        small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        smallC = new Canvas(small);
        smallScale = w / (float) sw;
        mid = Bitmap.createBitmap(w / 3, h / 3, Bitmap.Config.ARGB_8888);
        midC = new Canvas(mid);
        midScale = w / (float) mid.getWidth();
        bokeh = new Bokeh[chapter == 6 || chapter == 4 ? 26 : 18];
        for (int i = 0; i < bokeh.length; i++) {
            Bokeh b = new Bokeh();
            b.x = rnd.nextFloat();
            b.y = rnd.nextFloat();
            b.r = w * (0.035f + rnd.nextFloat() * 0.09f);
            b.vx = th.bokehSpeed * (0.6f + rnd.nextFloat() * 0.8f);
            b.ph = rnd.nextFloat() * 6;
            b.color = th.bokeh[rnd.nextInt(th.bokeh.length)];
            bokeh[i] = b;
        }
        streaks = new float[chapter == 5 ? 10 : 34][];
        for (int i = 0; i < streaks.length; i++) streaks[i] = new float[]{rnd.nextFloat() * w, rnd.nextFloat() * h, 0.6f + rnd.nextFloat()};
        add.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        erase.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        vignette.setShader(new RadialGradient(w / 2f, h * 0.48f, Math.max(w, h) * 0.72f,
                new int[]{0x00000000, 0x00000000, 0x99000000}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        facade = Facades.build(w, h, chapter);
        buildStatic();
        if (world.def.fogged) buildFog();
        camY = targetCam();
        for (int i = 0; i < 70; i++) addSpeck(true);
    }

    // ------------------------------------------------------------------ camera

    private float targetCam() {
        if (world.H <= viewRows) return -(viewRows - world.H) / 2f;
        float t = world.focusY() - viewRows * 0.42f;
        return Math.max(0, Math.min(world.H - viewRows, t));
    }

    public float sy(float y) { return (y - camY) * cs; }
    public float sx(float x) { return x * cs; }

    // ------------------------------------------------------------------ static layer (frames, stickers, screws, gutter)

    private void buildStatic() {
        int W = world.W, H = world.H;
        float pxH = H * cs;
        sScale = Math.min(1f, Math.min(4000f / pxH, (float) Math.sqrt(4.5e6 / (w * pxH))));
        staticBmp = Bitmap.createBitmap(Math.max(1, (int) (w * sScale)), Math.max(1, (int) (pxH * sScale)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(staticBmp);
        float u = cs * sScale; // px per cell in the bitmap
        c.scale(u, u);
        Random r = new Random(world.def.seed * 13 + chapter * 101 + pane);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

        // fine mist of tiny droplets on the glass
        int n = W * H * 5;
        for (int i = 0; i < n; i++) {
            float x = r.nextFloat() * W, y = r.nextFloat() * H;
            if (world.solid((int) x, (int) y)) continue;
            float rad = 0.015f + r.nextFloat() * r.nextFloat() * 0.09f;
            DropArt.speck(c, x, y, rad, q, 120 + r.nextInt(135));
        }
        // old dried streaks
        q.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < W * 2; i++) {
            float x = r.nextFloat() * W, y = r.nextFloat() * H, l = 1 + r.nextFloat() * 4;
            q.setStrokeWidth(0.04f + r.nextFloat() * 0.06f);
            q.setColor(0x0EFFFFFF);
            c.drawLine(x, y, x + (r.nextFloat() - 0.5f) * 0.3f, y + l, q);
        }
        q.setStyle(Paint.Style.FILL);

        // frames: union of all '#' cells
        Path frames = new Path();
        for (int j = 0; j < H; j++) {
            int i = 0;
            while (i < W) {
                if (world.grid[j][i] != '#') { i++; continue; }
                int s = i;
                while (i < W && world.grid[j][i] == '#') i++;
                Path run = new Path();
                run.addRect(s, j, i, j + 1, Path.Direction.CW);
                frames.op(run, Path.Op.UNION);
            }
        }
        drawSolid(c, frames, th.base, th.light, th.dark, th.grain, r);

        // stickers: split every group of 'k' cells into rectangles (greedy), one sticker each
        boolean[][] seen = new boolean[H][W];
        int[] palette = {0xFFFFD54F, 0xFF81D4FA, 0xFFF48FB1, 0xFFA5D6A7, 0xFFFFAB91, 0xFFCE93D8};
        int pick = 0;
        for (int j = 0; j < H; j++)
            for (int i = 0; i < W; i++) {
                if (world.grid[j][i] != 'k' || seen[j][i]) continue;
                int i1 = i;
                while (i1 + 1 < W && world.grid[j][i1 + 1] == 'k' && !seen[j][i1 + 1]) i1++;
                int j1 = j;
                outer:
                while (j1 + 1 < H) {
                    for (int x = i; x <= i1; x++) if (world.grid[j1 + 1][x] != 'k' || seen[j1 + 1][x]) break outer;
                    j1++;
                }
                for (int y = j; y <= j1; y++) for (int x = i; x <= i1; x++) seen[y][x] = true;
                int cnt = (i1 - i + 1) * (j1 - j + 1);
                sticker(c, i, j, i1 + 1, j1 + 1, cnt, palette[pick++ % palette.length], pick, q);
            }

        // screws, pads, the gutter
        for (float[] s : world.screws) {
            q.setAlpha(255);
            q.setShader(new RadialGradient(s[0] - 0.06f, s[1] - 0.06f, 0.22f, 0xFFF5F5F5, 0xFF6D7377, Shader.TileMode.CLAMP));
            c.drawCircle(s[0], s[1], 0.2f, q);
            q.setShader(null);
            q.setColor(0xFF3B4044);
            q.setStrokeWidth(0.05f);
            c.drawLine(s[0] - 0.12f, s[1], s[0] + 0.12f, s[1], q);
            c.drawLine(s[0], s[1] - 0.12f, s[0], s[1] + 0.12f, q);
            // a sharp glint
            q.setColor(0xCCFFFFFF);
            c.drawCircle(s[0] - 0.08f, s[1] - 0.09f, 0.035f, q);
        }
        for (int j = 0; j < H; j++)
            for (int i = 0; i < W; i++) {
                char ch = world.grid[j][i];
                if (ch == 'E') {
                    q.setAlpha(255);
                    q.setShader(new LinearGradient(0, j, 0, j + 1, 0x00102030, 0xDD05090D, Shader.TileMode.CLAMP));
                    c.drawRect(i, j, i + 1, j + 1, q);
                    q.setShader(null);
                    q.setColor(0x66B0BEC5);
                    for (int k = 0; k < 3; k++) c.drawRect(i + 0.2f + k * 0.27f, j + 0.55f, i + 0.3f + k * 0.27f, j + 0.98f, q);
                } else if (ch == 'p') {
                    q.setAlpha(255);
                    q.setShader(new RadialGradient(i + 0.42f, j + 0.42f, 0.4f, 0xFFFFE082, 0xFF8D6E1F, Shader.TileMode.CLAMP));
                    c.drawCircle(i + 0.5f, j + 0.55f, 0.36f, q);
                    q.setShader(null);
                    q.setStyle(Paint.Style.STROKE);
                    q.setStrokeWidth(0.05f);
                    q.setColor(0xFF5D4510);
                    c.drawCircle(i + 0.5f, j + 0.55f, 0.36f, q);
                    q.setStyle(Paint.Style.FILL);
                }
            }
    }

    /** frame material with soft shadow, bevel, grain and rubber seal */
    static void drawSolid(Canvas c, Path shape, int base, int light, int dark, int grain, Random r) {
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        shape.setFillType(Path.FillType.EVEN_ODD);
        // shadow on the glass
        c.save();
        c.translate(0.08f, 0.16f);
        q.setColor(0x88000000);
        q.setMaskFilter(new BlurMaskFilter(0.16f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(shape, q);
        q.setMaskFilter(null);
        c.restore();
        q.setColor(base);
        c.drawPath(shape, q);
        c.save();
        c.clipPath(shape);
        // grain
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setStyle(Paint.Style.STROKE);
        android.graphics.RectF b = new android.graphics.RectF();
        shape.computeBounds(b, true);
        if (grain == Theme.GRAIN_WOOD || grain == Theme.GRAIN_PAINT) {
            for (float y = b.top; y < b.bottom; y += 0.07f) {
                gp.setStrokeWidth(0.015f + r.nextFloat() * 0.03f);
                gp.setColor(grain == Theme.GRAIN_WOOD ? (0x18000000 + (r.nextInt(30) << 24)) : 0x0C000000);
                Path wv = new Path();
                wv.moveTo(b.left, y);
                for (float x = b.left; x < b.right; x += 0.5f) wv.lineTo(x, y + (float) Math.sin(x * 1.3f + y * 7) * 0.03f);
                c.drawPath(wv, gp);
            }
            if (grain == Theme.GRAIN_PAINT) {
                // chipped old paint
                gp.setStyle(Paint.Style.FILL);
                for (int i = 0; i < (int) (b.width() * b.height() * 0.6f); i++) {
                    gp.setColor(0x30705040);
                    c.drawCircle(b.left + r.nextFloat() * b.width(), b.top + r.nextFloat() * b.height(), 0.02f + r.nextFloat() * 0.05f, gp);
                }
            }
        } else if (grain == Theme.GRAIN_METAL) {
            for (float y = b.top; y < b.bottom; y += 0.03f) {
                gp.setStrokeWidth(0.012f);
                gp.setColor(r.nextBoolean() ? 0x10FFFFFF : 0x10000000);
                c.drawLine(b.left, y, b.right, y, gp);
            }
        }
        // bevel: light on the upper-left inner edges, dark on the lower-right
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(0.14f);
        q.setColor((light & 0x00FFFFFF) | 0xAA000000);
        c.save();
        c.translate(0.07f, 0.07f);
        c.drawPath(shape, q);
        c.restore();
        q.setColor((dark & 0x00FFFFFF) | 0xCC000000);
        c.save();
        c.translate(-0.07f, -0.07f);
        c.drawPath(shape, q);
        c.restore();
        c.restore();
        // rubber seal where glass meets frame
        q.setStrokeWidth(0.05f);
        q.setColor(0x99000000);
        c.drawPath(shape, q);
    }

    private void sticker(Canvas c, float l, float t, float r, float b, int count, int color, int idx, Paint q) {
        q.setTextAlign(Paint.Align.CENTER);
        if (count >= 12) {
            // a big neon "OPEN" sign
            rf.set(l + 0.1f, t + 0.1f, r - 0.1f, b - 0.1f);
            q.setColor(0xF0141418);
            c.drawRoundRect(rf, 0.3f, 0.3f, q);
            q.setStyle(Paint.Style.STROKE);
            q.setStrokeWidth(0.08f);
            q.setColor(0xFF4DD0E1);
            q.setMaskFilter(new BlurMaskFilter(0.15f, BlurMaskFilter.Blur.NORMAL));
            rf.inset(0.2f, 0.2f);
            c.drawRoundRect(rf, 0.25f, 0.25f, q);
            q.setMaskFilter(null);
            q.setStrokeWidth(0.04f);
            q.setColor(0xFFE0F7FA);
            c.drawRoundRect(rf, 0.25f, 0.25f, q);
            q.setStyle(Paint.Style.FILL);
            q.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            q.setTextSize((b - t) * 0.5f);
            float ty = (t + b) / 2 + (b - t) * 0.18f;
            q.setColor(0xFFFF1744);
            q.setMaskFilter(new BlurMaskFilter(0.25f, BlurMaskFilter.Blur.NORMAL));
            c.drawText("OPEN", (l + r) / 2, ty, q);
            q.setMaskFilter(null);
            q.setColor(0xFFFFCDD2);
            c.drawText("OPEN", (l + r) / 2, ty, q);
            return;
        }
        rf.set(l + 0.08f, t + 0.08f, r - 0.08f, b - 0.08f);
        q.setColor(0x66000000);
        rf.offset(0.05f, 0.08f);
        c.drawRoundRect(rf, 0.35f, 0.35f, q);
        rf.offset(-0.05f, -0.08f);
        q.setColor(color);
        c.drawRoundRect(rf, 0.35f, 0.35f, q);
        q.setColor(0x40FFFFFF);
        c.drawRoundRect(new RectF(rf.left + 0.1f, rf.top + 0.08f, rf.right - 0.1f, rf.top + 0.3f), 0.15f, 0.15f, q);
        float cx = (l + r) / 2, cy = (t + b) / 2;
        float s = Math.min(r - l, b - t);
        q.setColor(0xFF3E2723);
        switch (idx % 4) {
            case 0: { // coffee cup
                c.drawRoundRect(new RectF(cx - s * 0.22f, cy - s * 0.1f, cx + s * 0.18f, cy + s * 0.25f), s * 0.06f, s * 0.06f, q);
                q.setStyle(Paint.Style.STROKE);
                q.setStrokeWidth(s * 0.06f);
                c.drawCircle(cx + s * 0.22f, cy + s * 0.05f, s * 0.09f, q);
                c.drawArc(new RectF(cx - s * 0.1f, cy - s * 0.4f, cx + s * 0.02f, cy - s * 0.15f), 90, 180, false, q);
                q.setStyle(Paint.Style.FILL);
                break;
            }
            case 1: { // heart
                Path hp = new Path();
                hp.moveTo(cx, cy + s * 0.28f);
                hp.cubicTo(cx - s * 0.5f, cy - s * 0.05f, cx - s * 0.2f, cy - s * 0.4f, cx, cy - s * 0.12f);
                hp.cubicTo(cx + s * 0.2f, cy - s * 0.4f, cx + s * 0.5f, cy - s * 0.05f, cx, cy + s * 0.28f);
                q.setColor(0xFFD81B60);
                c.drawPath(hp, q);
                break;
            }
            case 2:
                q.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                q.setTextSize(s * 0.36f);
                c.drawText("Wi-Fi", cx, cy + s * 0.12f, q);
                break;
            default: { // star
                Path sp = new Path();
                for (int k = 0; k < 10; k++) {
                    double a = -Math.PI / 2 + k * Math.PI / 5;
                    float rr = k % 2 == 0 ? s * 0.32f : s * 0.14f;
                    float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
                    if (k == 0) sp.moveTo(x, y); else sp.lineTo(x, y);
                }
                sp.close();
                q.setColor(0xFFFFFFFF);
                c.drawPath(sp, q);
            }
        }
    }

    // ------------------------------------------------------------------ fog (condensation)

    private void buildFog() {
        fogScale = 0.25f;
        fogBmp = Bitmap.createBitmap(Math.max(1, (int) (w * fogScale)), Math.max(1, (int) (world.H * cs * fogScale)), Bitmap.Config.ARGB_8888);
        fogC = new Canvas(fogBmp);
        fogC.drawColor(0x6ED2DCE4);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(7);
        for (int i = 0; i < fogBmp.getWidth() * fogBmp.getHeight() / 30; i++) {
            q.setColor(r.nextBoolean() ? 0x18FFFFFF : 0x10000000);
            fogC.drawCircle(r.nextFloat() * fogBmp.getWidth(), r.nextFloat() * fogBmp.getHeight(), 0.6f + r.nextFloat() * 1.8f, q);
        }
    }

    private void wipeFog(float x, float y, float rad) {
        if (fogC == null) return;
        float k = cs * fogScale;
        float fx = x * k, fy = y * k, fr = rad * k;
        erase.setShader(new RadialGradient(fx, fy, fr, new int[]{0xFF000000, 0xEE000000, 0x00000000}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        fogC.drawCircle(fx, fy, fr, erase);
        erase.setShader(null);
    }

    // ------------------------------------------------------------------ events -> effects

    public void onEvent(World.Event e) {
        switch (e.type) {
            case World.EV_MERGE:
                burst(P_RING, e.x, e.y, 1, 0x99E1F5FE, 0.9f);
                burst(P_SPARK, e.x, e.y, 6, 0xFFFFFFFF, 0.25f);
                break;
            case World.EV_PICKUP:
                burst(P_RING, e.x, e.y, 1, 0x77E1F5FE, 0.6f);
                break;
            case World.EV_GOLD:
                burst(P_RING, e.x, e.y, 1, 0xCCFFD54F, 0.8f);
                burst(P_SPARK, e.x, e.y, 10, 0xFFFFE082, 0.3f);
                break;
            case World.EV_SPLIT:
                burst(P_SPLASH, e.x, e.y, 10, 0xCCB3E5FC, 0.14f);
                shake = Math.max(shake, 6);
                break;
            case World.EV_DUST:
                burst(P_DUST, e.x, e.y, 18, 0xFF8D6E63, 0.12f);
                shake = Math.max(shake, 8);
                break;
            case World.EV_EVAP:
                burst(P_STEAM, e.x, e.y, 14, 0x88FFFFFF, 0.5f);
                break;
            case World.EV_WIPED:
                burst(P_SPLASH, e.x, e.y, 26, 0xDDB3E5FC, 0.18f);
                shake = Math.max(shake, 16);
                break;
            case World.EV_WIN:
                burst(P_SPARK, e.x, e.y, 22, 0xFFFFF59D, 0.25f);
                break;
            case World.EV_REUNION:
                burst(P_HEART, e.x, e.y, 14, 0xFFFF80AB, 0.35f);
                burst(P_SPARK, e.x, e.y, 24, 0xFFFFFFFF, 0.25f);
                break;
            case World.EV_BUMP:
                burst(P_SPLASH, e.x, e.y, 3 + (int) (e.v * 5), 0xAAB3E5FC, 0.08f);
                break;
            case World.EV_JOLT:
                shake = Math.max(shake, 5);
                break;
            case World.EV_WRAP:
                camY -= e.y;
                for (Part q : parts) q.y -= e.y;
                for (ArrayList<float[]> tr : trails.values()) for (float[] f : tr) f[1] -= e.y;
                for (float[] s : specks) s[1] -= e.y;
                for (float[] s : runners) s[1] -= e.y;
                break;
            default:
                break;
        }
    }

    private void burst(int type, float x, float y, int n, int color, float size) {
        for (int i = 0; i < n; i++) {
            Part q = new Part();
            q.type = type;
            q.x = x;
            q.y = y;
            double a = rnd.nextDouble() * Math.PI * 2;
            float sp = type == P_RING ? 0 : (type == P_HEART ? 0.6f + rnd.nextFloat() : 1.5f + rnd.nextFloat() * 4f);
            q.vx = (float) Math.cos(a) * sp;
            q.vy = (float) Math.sin(a) * sp - (type == P_STEAM || type == P_HEART ? 1.2f : 0);
            q.max = q.life = type == P_RING ? 0.5f : (type == P_HEART ? 2.2f : 0.5f + rnd.nextFloat() * 0.8f);
            q.size = size * (0.6f + rnd.nextFloat() * 0.8f);
            q.color = color;
            parts.add(q);
        }
    }

    // ------------------------------------------------------------------ update

    public void update(float dt) {
        time += dt;
        float tc = targetCam();
        // critically damped follow
        float acc = (tc - camY) * 30f - camVel * 11f;
        camVel += acc * dt;
        camY += camVel * dt;
        shake *= Math.max(0, 1 - dt * 6);
        flash *= Math.max(0, 1 - dt * 3);
        thunder = false;
        if (th.lightning) {
            nextLightning -= dt;
            if (nextLightning < 0) {
                nextLightning = 12 + rnd.nextFloat() * 14;
                flash = 0.55f;
                thunder = true;
            }
        }
        // particles (in cell units)
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part q = parts.get(i);
            q.life -= dt;
            if (q.life <= 0) { parts.remove(i); continue; }
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            if (q.type == P_SPLASH || q.type == P_DUST) q.vy += 9 * dt;
            q.vx *= 1 - dt * 3;
            q.vy *= 1 - dt * (q.type == P_STEAM ? 1 : 3);
        }
        // steam from heat spots and hot drops
        for (float[] hs : world.heats) if (rnd.nextFloat() < dt * 3) {
            Part q = new Part();
            q.type = P_STEAM; q.x = hs[0] + (rnd.nextFloat() - 0.5f); q.y = hs[1] + 0.3f;
            q.vx = (rnd.nextFloat() - 0.5f) * 0.3f; q.vy = -0.9f; q.max = q.life = 2f; q.size = 0.6f; q.color = 0x40FFFFFF;
            parts.add(q);
        }
        for (Drop d : world.drops) if (d.heat > 0.2f && rnd.nextFloat() < dt * 12 * d.heat) burst(P_STEAM, d.x, d.y - d.r(), 1, 0x66FFFFFF, 0.3f);
        // trails
        for (Drop d : world.drops) {
            ArrayList<float[]> tr = trails.get(d.id);
            if (tr == null) { tr = new ArrayList<>(); trails.put(d.id, tr); }
            float[] last = tr.isEmpty() ? null : tr.get(tr.size() - 1);
            if (last == null || Math.hypot(d.x - last[0], d.y - last[1]) > 0.12f) {
                tr.add(new float[]{d.x, d.y, time, d.r()});
                if (last != null && rnd.nextFloat() < 0.22f)
                    specks.add(new float[]{d.x + (rnd.nextFloat() - 0.5f) * d.r(), d.y + (rnd.nextFloat() - 0.5f) * d.r(), 0.03f + rnd.nextFloat() * 0.06f, 14, 14});
            }
            wipeFog(d.x, d.y, d.r() * 1.5f);
        }
        for (ArrayList<float[]> tr : trails.values()) while (!tr.isEmpty() && time - tr.get(0)[2] > 2.6f) tr.remove(0);
        // finger drawing through the fog
        if (world.triggered) for (float[] dp : world.drawing) if (world.t >= dp[2] && world.t < dp[2] + 0.1f) wipeFog(dp[0], dp[1], 0.75f);
        if (fogC != null) {
            refog += dt;
            if (refog > 0.5f) {
                refog = 0;
                fogC.drawColor(0x04D2DCE4);
            }
        }
        // rain on the glass
        if (rnd.nextFloat() < dt * 10 * world.def.rain) addSpeck(false);
        for (int i = specks.size() - 1; i >= 0; i--) {
            float[] s = specks.get(i);
            s[3] -= dt;
            if (s[3] <= 0) specks.remove(i);
        }
        if (specks.size() > 160) specks.subList(0, specks.size() - 160).clear();
        if (rnd.nextFloat() < dt * 0.9f * world.def.rain && runners.size() < 6) {
            float x = 1.2f + rnd.nextFloat() * (world.W - 2.4f), y = camY + rnd.nextFloat() * viewRows * 0.6f;
            if (!world.solid((int) x, (int) y)) runners.add(new float[]{x, y, 1.5f + rnd.nextFloat() * 3, 0.06f + rnd.nextFloat() * 0.06f, 0.6f + rnd.nextFloat() * 1.6f});
        }
        for (int i = runners.size() - 1; i >= 0; i--) {
            float[] s = runners.get(i);
            s[4] -= dt;
            float ny = s[1] + s[2] * dt;
            float nx = s[0] + (float) Math.sin(time * 9 + i) * dt * 0.3f;
            if (s[4] <= 0 || world.solid((int) nx, (int) (ny + s[3]))) {
                specks.add(new float[]{s[0], s[1], s[3], 10, 10});
                runners.remove(i);
                continue;
            }
            if (rnd.nextFloat() < dt * 6) specks.add(new float[]{s[0], s[1] - s[3], s[3] * 0.4f, 4, 4});
            s[0] = nx;
            s[1] = ny;
        }
    }

    private void addSpeck(boolean initial) {
        float x = 1 + rnd.nextFloat() * (world.W - 2);
        float y = initial ? rnd.nextFloat() * world.H : camY + rnd.nextFloat() * viewRows;
        if (world.solid((int) x, (int) y)) return;
        float life = 6 + rnd.nextFloat() * 10;
        specks.add(new float[]{x, y, 0.03f + rnd.nextFloat() * rnd.nextFloat() * 0.11f, life, life});
    }

    // ------------------------------------------------------------------ draw

    public void draw(Canvas c) {
        float sh = shake > 0.3f ? shake : 0;
        c.save();
        if (sh > 0) c.translate((rnd.nextFloat() - 0.5f) * sh, (rnd.nextFloat() - 0.5f) * sh);

        c.drawBitmap(facade, 0, 0, null);
        float top = sy(0), bottom = sy(world.H);

        // ---- behind the glass
        bgTimer += 1 / 60f;
        if (bgTimer > 1 / 18f) {
            bgTimer = 0;
            paintBackground();
        }
        c.save();
        c.clipRect(0, Math.max(0, top), w, Math.min(h, bottom));
        src.set(0, 0, mid.getWidth(), mid.getHeight());
        dst.set(0, 0, w, h);
        c.drawBitmap(mid, src, dst, fp);
        drawBokeh(c);
        drawBehindGlassLights(c);
        if (chapter == 6 && pane == 3) drawPipFarAway(c);
        c.drawColor(th.glassTint);
        c.restore();

        // ---- the glass and what is on it
        c.save();
        c.translate(0, -camY * cs);
        c.scale(1 / sScale, 1 / sScale);
        c.drawBitmap(staticBmp, 0, 0, fp);
        c.restore();
        if (fogBmp != null) {
            c.save();
            c.translate(0, -camY * cs);
            c.scale(1 / fogScale, 1 / fogScale);
            c.drawBitmap(fogBmp, 0, 0, fp);
            c.restore();
        }

        c.save();
        c.translate(0, -camY * cs);
        c.scale(cs, cs);
        drawCells(c);
        drawSpecks(c);
        drawTrails(c);
        drawPickups(c);
        c.restore();

        for (Drop d : world.drops) {
            boolean worried = d.heat > 0.15f || d.mass < 0.6f;
            DropArt.draw(c, sx(d.x), sy(d.y), d.r() * cs * 1.12f, d.sx, d.sy, d.wob, mid,
                    midScale, eyes, d.blink, DropArt.TINT_YOU, worried ? -1 : (world.state == World.WON ? 1 : 0));
        }
        if (world.hasPip && !(world.state == World.WON && world.reunion)) {
            float bob = (float) Math.sin(time * 2.2) * 0.04f;
            float look = world.drops.isEmpty() ? 0 : Math.signum(world.drops.get(0).x - world.pipX) * 2f;
            DropArt.draw(c, sx(world.pipX), sy(world.pipY + bob), 0.36f * cs, look, 0, (float) Math.sin(time * 3) * 0.08f, mid, midScale,
                    eyes, (time % 3.3f) < 0.13f ? -1 : 1, DropArt.TINT_PIP, 0.5f);
            if ((time % 2.4f) < 0.05f) burst(P_HEART, world.pipX, world.pipY - 0.4f, 1, 0xFFFF80AB, 0.25f);
        }

        drawWipers(c);
        drawCleaners(c);
        drawParticles(c);
        c.restore();

        drawRainStreaks(c);
        c.drawRect(0, 0, w, h, vignette);
        if (flash > 0.01f) c.drawColor(((int) (flash * 255) << 24) | 0xE8F0FF);
    }

    private void paintBackground() {
        float hx = -1, hy = -1;
        if (world.triggered && !world.drawing.isEmpty()) {
            float[] cur = null;
            for (float[] dp : world.drawing) if (world.t >= dp[2] - 0.4f) cur = dp;
            float[] last = world.drawing.get(world.drawing.size() - 1);
            if (cur != null && world.t < last[2] + 0.8f) {
                hx = sx(cur[0]) / w;
                hy = sy(cur[1]) / h;
            }
        }
        Scenes.paint(smallC, small.getWidth(), small.getHeight(), chapter, pane, world.t, hx, hy);
        src.set(0, 0, small.getWidth(), small.getHeight());
        dst.set(0, 0, mid.getWidth(), mid.getHeight());
        midC.drawBitmap(small, src, dst, fp);
    }

    private void drawBokeh(Canvas c) {
        for (Bokeh b : bokeh) {
            b.x += b.vx / 60f;
            if (b.x > 1.2f) b.x = -0.2f;
            if (b.x < -0.2f) b.x = 1.2f;
            float pulse = 0.75f + 0.25f * (float) Math.sin(time * 0.8f + b.ph);
            int a = (int) (60 * pulse);
            float x = b.x * w, y = b.y * h;
            add.setAlpha(255);
            add.setShader(new RadialGradient(x, y, b.r, new int[]{(a << 24) | (b.color & 0xFFFFFF), ((a * 3 / 4) << 24) | (b.color & 0xFFFFFF),
                    ((a + 30) << 24) | (b.color & 0xFFFFFF), 0}, new float[]{0, 0.8f, 0.93f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, b.r, add);
        }
        add.setShader(null);
    }

    /** lights that shine through the glass: heat spots, traffic lights telling which way is safe */
    private void drawBehindGlassLights(Canvas c) {
        for (float[] hs : world.heats) {
            float pulse = 0.85f + 0.15f * (float) Math.sin(time * 4 + hs[0]);
            Scenes.glow(c, sx(hs[0]), sy(hs[1]), hs[2] * cs * 1.3f * pulse, 0x99FF7A1A);
            Scenes.glow(c, sx(hs[0]), sy(hs[1]), cs * 0.45f, 0xCCFFD180);
        }
        for (World.Wiper wp : world.wipers) {
            int col = wp.warn > 0.05f ? Color.argb((int) (90 * wp.warn), 255, 23, 68) : 0x3300E676;
            Scenes.glow(c, sx(wp.px), sy(wp.py), wp.len * cs * 1.15f, col);
        }
        if (world.triggered) {
            // nothing extra: the hand is painted inside the scene
        } else {
            for (int j = 0; j < world.H; j++) for (int i = 0; i < world.W; i++) if (world.grid[j][i] == 't') {
                float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3);
                Scenes.glow(c, sx(i + 0.5f), sy(j + 0.5f), cs * (1.2f + pulse * 0.3f), 0x55FFE0B2);
            }
        }
    }

    /** Chapter 6, last pane: on a window of the next tower, far away, Pip. */
    private void drawPipFarAway(Canvas c) {
        float x = w * 0.78f, y = h * 0.24f;
        p.setColor(0xFF0E1C2C);
        rf.set(x - w * 0.1f, y - w * 0.14f, x + w * 0.1f, y + w * 0.14f);
        c.drawRect(rf, p);
        p.setColor(0x3390CAF9);
        c.drawRect(rf, p);
        float bob = (float) Math.sin(time * 2) * w * 0.004f;
        DropArt.draw(c, x, y + bob, w * 0.022f, 0, 0, 0, null, 1, false, 1, DropArt.TINT_PIP, 0);
        float pulse = (time % 1.6f) / 1.6f;
        Scenes.glow(c, x, y, w * (0.05f + pulse * 0.08f), ((int) (120 * (1 - pulse)) << 24) | 0xFF80AB);
    }

    private void drawCells(Canvas c) {
        for (int j = Math.max(0, (int) camY - 1); j < Math.min(world.H, (int) (camY + viewRows) + 2); j++) {
            for (int i = 0; i < world.W; i++) {
                char ch = world.grid[j][i];
                if (ch == 'd') {
                    long seed = i * 73856093L ^ j * 19349663L;
                    Random r = new Random(seed);
                    p.setColor(0xCC5D4037);
                    rf.set(i + 0.04f, j + 0.08f, i + 0.96f, j + 0.95f);
                    c.drawRoundRect(rf, 0.25f, 0.25f, p);
                    for (int k = 0; k < 14; k++) {
                        p.setColor(r.nextBoolean() ? 0xFF8D6E63 : 0xFF3E2723);
                        c.drawCircle(i + 0.1f + r.nextFloat() * 0.8f, j + 0.15f + r.nextFloat() * 0.75f, 0.03f + r.nextFloat() * 0.07f, p);
                    }
                    p.setColor(0x33FFFFFF);
                    c.drawRect(i + 0.15f, j + 0.12f, i + 0.85f, j + 0.2f, p);
                } else if (ch == 'g') {
                    float open = world.gateOpen;
                    float len = 1 - open * 0.92f;
                    p.setAlpha(255);
                    p.setShader(new LinearGradient(0, j + 0.3f, 0, j + 0.7f, 0xFFCFD8DC, 0xFF546E7A, Shader.TileMode.CLAMP));
                    rf.set(i + 1 - len, j + 0.3f, i + 1, j + 0.7f);
                    c.drawRoundRect(rf, 0.08f, 0.08f, p);
                    p.setShader(null);
                    p.setColor(0x66000000);
                    c.drawRect(i + 1 - len, j + 0.68f, i + 1, j + 0.74f, p);
                } else if (ch == 'f') {
                    float clr = world.fogClear[j][i];
                    float a = world.t < clr ? 1 : Math.max(0, 1 - (world.t - clr) / 0.35f);
                    if (a > 0) {
                        p.setColor(((int) (215 * a) << 24) | 0xE3EAF0);
                        rf.set(i - 0.04f, j + 0.05f, i + 1.04f, j + 0.95f);
                        c.drawRoundRect(rf, 0.3f, 0.3f, p);
                        p.setColor(((int) (60 * a) << 24) | 0xFFFFFF);
                        c.drawCircle(i + 0.3f, j + 0.35f, 0.12f, p);
                        c.drawCircle(i + 0.7f, j + 0.62f, 0.09f, p);
                    }
                } else if (ch == 'E') {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3 + i * 0.6f);
                    p.setColor(((int) (40 + 50 * pulse) << 24) | 0x80DEEA);
                    rf.set(i + 0.1f, j + 0.1f, i + 0.9f, j + 0.9f);
                    c.drawRoundRect(rf, 0.2f, 0.2f, p);
                    // little chevrons showing the way down
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.06f);
                    p.setColor(((int) (120 * pulse) << 24) | 0xFFFFFF);
                    float yy = j + 0.25f + (time * 0.6f % 0.4f);
                    c.drawLine(i + 0.32f, yy, i + 0.5f, yy + 0.16f, p);
                    c.drawLine(i + 0.68f, yy, i + 0.5f, yy + 0.16f, p);
                    p.setStyle(Paint.Style.FILL);
                } else if (ch == 'p' && world.padPressed) {
                    p.setColor(0x6676FF03);
                    c.drawCircle(i + 0.5f, j + 0.55f, 0.48f, p);
                }
            }
        }
    }

    private void drawSpecks(Canvas c) {
        for (float[] s : specks) {
            float a = Math.min(1, s[3] / 2f) * Math.min(1, (s[4] - s[3]) * 4 + 0.2f);
            DropArt.speck(c, s[0], s[1], s[2], p, (int) (255 * a));
        }
        for (float[] s : runners) {
            p.setColor(0x26FFFFFF);
            p.setStrokeWidth(s[3] * 0.9f);
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(s[0], s[1] - s[3] * 6, s[0], s[1], p);
            p.setStyle(Paint.Style.FILL);
            DropArt.speck(c, s[0], s[1], s[3] * 1.2f, p, 255);
        }
    }

    private void drawTrails(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        for (ArrayList<float[]> tr : trails.values()) {
            int n = tr.size();
            if (n < 2) continue;
            // older parts are fainter and thinner: draw in a few chunks, each one a single path (no beads)
            final int chunks = 4;
            for (int k = 0; k < chunks; k++) {
                int i0 = k * (n - 1) / chunks, i1 = (k + 1) * (n - 1) / chunks;
                if (i1 <= i0) continue;
                path.reset();
                path.moveTo(tr.get(i0)[0], tr.get(i0)[1]);
                for (int i = i0 + 1; i <= i1; i++) path.lineTo(tr.get(i)[0], tr.get(i)[1]);
                float[] mid = tr.get((i0 + i1) / 2);
                float age = Math.min(1, (time - mid[2]) / 2.6f);
                p.setStrokeWidth(mid[3] * 1.1f * (1 - age * 0.45f));
                p.setColor(((int) (46 * (1 - age)) << 24) | 0xD6F2FF);
                c.drawPath(path, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawPickups(Canvas c) {
        for (World.Pickup q : world.pickups) {
            if (!q.alive) continue;
            // new droplets splash onto the glass
            float pop = q.age >= 0.35f ? 1 : (float) Math.sin(q.age / 0.35f * Math.PI * 0.75) / 0.7071f;
            if (pop <= 0.01f) continue;
            float r = 0.3f * (float) Math.sqrt(q.mass) * pop;
            float bob = (float) Math.sin(time * 2 + q.phase) * 0.015f;
            if (q.gold) {
                float tw = 0.5f + 0.5f * (float) Math.sin(time * 5 + q.phase * 3);
                p.setShader(new RadialGradient(q.x, q.y + bob, r * 2.6f, 0x66FFD54F, 0x00FFD54F, Shader.TileMode.CLAMP));
                c.drawCircle(q.x, q.y + bob, r * 2.6f, p);
                p.setShader(new RadialGradient(q.x - r * 0.2f, q.y + r * 0.2f + bob, r * 1.2f,
                        new int[]{0xFFFFF8E1, 0xEEFFC107, 0xFFB26A00}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(q.x, q.y + bob, r, p);
                p.setShader(null);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(q.x - r * 0.35f, q.y - r * 0.38f + bob, r * 0.24f, p);
                // a little twinkle
                p.setColor(((int) (255 * tw) << 24) | 0xFFFFFF);
                float sz = r * (0.9f + tw * 0.6f), th = r * 0.09f, kx = q.x + r * 0.6f, ky = q.y - r * 0.7f + bob;
                c.drawRect(kx - sz / 2, ky - th, kx + sz / 2, ky + th, p);
                c.drawRect(kx - th, ky - sz / 2, kx + th, ky + sz / 2, p);
                continue;
            }
            p.setAlpha(255);
            p.setShader(new RadialGradient(q.x + r * 0.15f, q.y + r * 0.3f + bob, r * 1.1f, 0x55000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawCircle(q.x + r * 0.15f, q.y + r * 0.3f + bob, r * 1.1f, p);
            p.setAlpha(255);
            p.setShader(new RadialGradient(q.x - r * 0.2f, q.y + r * 0.25f + bob, r * 1.2f,
                    new int[]{0xCCE1F5FE, 0x8860B6D9, 0xCC0D3B57}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(q.x, q.y + bob, r, p);
            p.setShader(null);
            p.setColor(0xEEFFFFFF);
            c.drawCircle(q.x - r * 0.35f, q.y - r * 0.38f + bob, r * 0.22f, p);
            p.setColor(0x88FFFDE7);
            c.drawCircle(q.x + r * 0.1f, q.y + r * 0.55f + bob, r * 0.25f, p);
        }
    }

    private void drawWipers(Canvas c) {
        int k = 0;
        for (World.Wiper wp : world.wipers) {
            float px = sx(wp.px), py = sy(wp.py);
            // motion ghosts
            if (wp.moving) {
                float prev = prevWiper[k];
                for (int g = 1; g <= 3; g++) {
                    float a = wp.ang + (prev - wp.ang) * g / 3f;
                    drawWiperArm(c, px, py, a, wp.len * cs, 50 / g);
                }
            }
            drawWiperArm(c, px, py, wp.ang, wp.len * cs, 255);
            prevWiper[k++] = wp.ang;
        }
    }

    private void drawWiperArm(Canvas c, float px, float py, float ang, float len, int alpha) {
        float dx = (float) Math.cos(ang), dy = -(float) Math.sin(ang);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        // arm
        p.setStrokeWidth(cs * 0.13f);
        p.setColor((alpha << 24) | 0x202226);
        c.drawLine(px, py, px + dx * len * 0.55f, py + dy * len * 0.55f, p);
        // rubber blade
        p.setStrokeWidth(cs * 0.22f);
        p.setColor((alpha << 24) | 0x0A0A0C);
        c.drawLine(px + dx * len * 0.12f, py + dy * len * 0.12f, px + dx * len, py + dy * len, p);
        p.setStrokeWidth(cs * 0.05f);
        p.setColor(((alpha * 90 / 255) << 24) | 0xFFFFFF);
        c.drawLine(px + dx * len * 0.14f - dy * cs * 0.06f, py + dy * len * 0.14f + dx * cs * 0.06f,
                px + dx * len * 0.98f - dy * cs * 0.06f, py + dy * len * 0.98f + dx * cs * 0.06f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor((alpha << 24) | 0x37474F);
        c.drawCircle(px, py, cs * 0.28f, p);
    }

    private void drawCleaners(Canvas c) {
        for (World.Cleaner cl : world.cleaners) {
            float x0 = sx(cl.x - cl.width / 2), x1 = sx(cl.x + cl.width / 2), y = sy(cl.y);
            // ropes up to the gondola
            p.setStrokeWidth(cs * 0.04f);
            p.setColor(0xAAE0E0E0);
            c.drawLine(x0 + cs * 0.2f, y, x0 + cs * 0.2f, y - h, p);
            c.drawLine(x1 - cs * 0.2f, y, x1 - cs * 0.2f, y - h, p);
            // squeegee handle and rubber
            rf.set(x0, y - cs * 0.32f, x1, y - cs * 0.08f);
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, rf.top, 0, rf.bottom, 0xFFFFC107, 0xFFB28704, Shader.TileMode.CLAMP));
            c.drawRoundRect(rf, cs * 0.08f, cs * 0.08f, p);
            p.setShader(null);
            p.setColor(0xFF111111);
            rf.set(x0 - cs * 0.05f, y - cs * 0.1f, x1 + cs * 0.05f, y + cs * 0.12f);
            c.drawRoundRect(rf, cs * 0.05f, cs * 0.05f, p);
            // water it pushes along
            p.setColor(0x6690CAF9);
            c.drawRect(x0, y + cs * 0.12f, x1, y + cs * 0.22f, p);
        }
    }

    private void drawParticles(Canvas c) {
        for (Part q : parts) {
            float a = q.life / q.max;
            float x = sx(q.x), y = sy(q.y), s = q.size * cs;
            int al = (int) (((q.color >>> 24) & 255) * Math.min(1, a * 1.5f));
            int col = (al << 24) | (q.color & 0xFFFFFF);
            switch (q.type) {
                case P_RING:
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(cs * 0.06f);
                    p.setColor(col);
                    c.drawCircle(x, y, s * (1.6f - a), p);
                    p.setStyle(Paint.Style.FILL);
                    break;
                case P_STEAM:
                    Scenes.glow(c, x, y, s * (1.8f - a), col);
                    break;
                case P_HEART: {
                    float hs = s * 0.8f;
                    path.reset();
                    path.moveTo(x, y + hs * 0.5f);
                    path.cubicTo(x - hs, y - hs * 0.1f, x - hs * 0.4f, y - hs * 0.8f, x, y - hs * 0.25f);
                    path.cubicTo(x + hs * 0.4f, y - hs * 0.8f, x + hs, y - hs * 0.1f, x, y + hs * 0.5f);
                    p.setColor(col);
                    c.drawPath(path, p);
                    break;
                }
                case P_SPARK:
                    p.setColor(col);
                    c.drawCircle(x, y, s * 0.25f * a + 1, p);
                    Scenes.glow(c, x, y, s * a, (al / 3 << 24) | (q.color & 0xFFFFFF));
                    break;
                default:
                    p.setColor(col);
                    c.drawCircle(x, y, s * (0.5f + 0.5f * a), p);
                    if (q.type == P_SPLASH) {
                        p.setColor((al << 24) | 0xFFFFFF);
                        c.drawCircle(x - s * 0.2f, y - s * 0.2f, s * 0.15f, p);
                    }
            }
        }
    }

    private void drawRainStreaks(Canvas c) {
        float wind = world.windNow != 0 ? world.windNow * 3 : (chapter == 2 ? -0.6f : 0.12f);
        if (chapter == 7) wind = -1.4f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        for (float[] s : streaks) {
            float speed = h * 1.6f * s[2];
            s[1] += speed / 60f;
            s[0] += wind * speed / 60f;
            if (s[1] > h + 50) { s[1] = -50; s[0] = rnd.nextFloat() * w * 1.4f - w * 0.2f; }
            if (s[0] < -60) s[0] += w + 120;
            if (s[0] > w + 60) s[0] -= w + 120;
            float len = h * 0.035f * s[2];
            p.setStrokeWidth(1.5f + s[2] * 1.5f);
            p.setColor(th.rainColor);
            c.drawLine(s[0], s[1], s[0] - wind * len, s[1] - len, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    public void release() {
        small.recycle();
        mid.recycle();
        if (staticBmp != null) staticBmp.recycle();
        if (fogBmp != null) fogBmp.recycle();
    }
}
