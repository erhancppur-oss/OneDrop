package com.maximasoft.onedrop.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import com.maximasoft.onedrop.render.DropArt;
import com.maximasoft.onedrop.render.Scenes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/**
 * Rain falls on a dark window and the drops come to rest exactly where the letters are:
 * "Developed by" ... "Maximasoft". After a while the words melt and run down, and it rains again.
 */
public final class AboutView extends View {
    private final String small, big;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap blue, gold;

    private static final class D {
        float tx, ty, x, y, vy, delay, size;
        boolean gold, stuck;
        float melt;
    }

    private final ArrayList<D> drops = new ArrayList<>();
    private final ArrayList<float[]> bokeh = new ArrayList<>();
    private float t, cycle;
    private long last;
    private static final float FORM = 6.5f, HOLD = 6f, MELT = 3.5f;

    public AboutView(Context c, String small, String big) {
        super(c);
        this.small = small;
        this.big = big;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        build(w, h);
    }

    private void build(int w, int h) {
        drops.clear();
        // render the words into a mask and sample it
        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        Canvas mc = new Canvas(mask);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        tp.setTextSize(w * 0.11f);
        fit(tp, small, w * 0.86f);
        mc.drawText(small, w / 2f, h * 0.38f, tp);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setTextAlign(Paint.Align.CENTER);
        bp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        bp.setTextSize(w * 0.2f);
        fit(bp, big, w * 0.92f);
        float bigY = h * 0.62f;
        mc.drawText(big, w / 2f, bigY, bp);
        float step = Math.max(4, w / 95f);
        int stride = mask.getRowBytes();
        byte[] a = new byte[stride * h];
        mask.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(a));
        mask.recycle();
        for (float y = 0; y < h; y += step) {
            for (float x = (y / step) % 2 == 0 ? 0 : step / 2; x < w; x += step) {
                int i = (int) y * stride + (int) x;
                if (i < a.length && (a[i] & 0xFF) > 140) {
                    D d = new D();
                    d.tx = x + (rnd.nextFloat() - 0.5f) * step * 0.3f;
                    d.ty = y + (rnd.nextFloat() - 0.5f) * step * 0.3f;
                    d.gold = y > h * 0.45f;
                    d.size = step * (0.42f + rnd.nextFloat() * 0.22f) * (d.gold ? 1.05f : 0.9f);
                    drops.add(d);
                }
            }
        }
        Collections.shuffle(drops, rnd);
        for (int i = 0; i < drops.size(); i++) drops.get(i).delay = FORM * 0.85f * i / drops.size();
        reset(h);
        // sprites
        int s = (int) Math.max(8, step * 1.6f);
        blue = sprite(s, 0xFFE1F5FE, 0xFF4FC3F7, 0xFF0B4F7A);
        gold = sprite(s, 0xFFFFF8E1, 0xFFFFC46B, 0xFF8A4B0A);
        bokeh.clear();
        for (int i = 0; i < 16; i++) bokeh.add(new float[]{rnd.nextFloat() * w, rnd.nextFloat() * h, w * (0.04f + rnd.nextFloat() * 0.1f), rnd.nextFloat() * 6, rnd.nextInt(3)});
    }

    private static void fit(Paint p, String s, float maxW) {
        float m = p.measureText(s);
        if (m > maxW) p.setTextSize(p.getTextSize() * maxW / m);
    }

    private void reset(int h) {
        for (D d : drops) {
            d.x = d.tx + (rnd.nextFloat() - 0.5f) * 6;
            d.y = -rnd.nextFloat() * h * 0.3f - 20;
            d.vy = 0;
            d.stuck = false;
            d.melt = 0;
        }
        cycle = 0;
    }

    private static Bitmap sprite(int s, int hi, int mid, int edge) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = s / 2f;
        p.setShader(new RadialGradient(r * 0.85f, r * 1.2f, r * 1.1f, new int[]{hi, mid, edge}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(r, r, r * 0.92f, p);
        p.setShader(null);
        p.setColor(0xF0FFFFFF);
        c.drawCircle(r * 0.68f, r * 0.62f, r * 0.2f, p);
        return b;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        t += dt;
        cycle += dt;
        int w = getWidth(), h = getHeight();

        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0D1A2B, 0xFF1C1626, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int[] cols = {0x55FFB74D, 0x4481D4FA, 0x44F48FB1};
        for (float[] b : bokeh) {
            float pulse = 0.7f + 0.3f * (float) Math.sin(t * 0.7 + b[3]);
            Scenes.glow(c, b[0], b[1], b[2] * pulse, cols[(int) b[4]]);
        }

        float g = h * 1.8f;
        boolean melting = cycle > FORM + HOLD;
        for (D d : drops) {
            if (cycle < d.delay) continue;
            if (melting) {
                d.melt += dt;
                if (d.melt > rnd.nextFloat() * 0.02f + (d.tx / w) * 0.6f) {
                    d.vy += g * 0.25f * dt;
                    d.y += d.vy * dt;
                    d.x += (float) Math.sin(d.y * 0.05f) * 0.3f;
                }
            } else if (!d.stuck) {
                d.vy += g * dt;
                d.y += d.vy * dt;
                if (d.y >= d.ty) {
                    d.y = d.ty;
                    d.x = d.tx;
                    d.stuck = true;
                }
            }
            if (d.y < -20 || d.y > h + 20) continue;
            Bitmap s = d.gold ? gold : blue;
            float r = d.size * (d.stuck ? 1 : 0.8f);
            float stretch = d.stuck ? 1 : 1 + Math.min(1.5f, d.vy / h);
            c.save();
            c.translate(d.x, d.y);
            c.scale(1, stretch);
            c.drawBitmap(s, null, new android.graphics.RectF(-r, -r, r, r), sp);
            c.restore();
        }
        if (cycle > FORM + HOLD + MELT) reset(h);

        // a big drop with a face waves from the corner
        float by = h * 0.86f + (float) Math.sin(t * 1.6) * h * 0.005f;
        DropArt.draw(c, w * 0.5f, by, w * 0.07f, (float) Math.sin(t * 0.8) * 3, 0, (float) Math.sin(t * 2.2) * 0.05f, null, 1,
                true, (t % 3.2f) < 0.13f ? -1 : 1, DropArt.TINT_YOU, 1);
        postInvalidateOnAnimation();
    }
}
