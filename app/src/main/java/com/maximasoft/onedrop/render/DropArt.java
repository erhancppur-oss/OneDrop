package com.maximasoft.onedrop.render;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Draws a water drop: soft shadow, the world behind it refracted upside down inside, darker rim,
 * a caustic at the bottom, a specular highlight and (optionally) a pair of eyes.
 */
public final class DropArt {
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path shape = new Path();
    private static final Matrix m = new Matrix();
    private static final RectF rf = new RectF();

    public static final int TINT_YOU = 0x3340B0E0, TINT_PIP = 0x40FF80AB;

    /**
     * @param vx,vy  velocity in cells/s (drives the stretch and where the eyes look)
     * @param src    background to refract (may be null), drawn on screen at {@code srcScale} px per bitmap px
     * @param mood   0 = calm, 1 = happy (smile), -1 = worried
     */
    public static void draw(Canvas c, float x, float y, float r, float vx, float vy, float wob,
                            Bitmap src, float srcScale, boolean eyes, float blink, int tint, float mood) {
        float sp = (float) Math.sqrt(vx * vx + vy * vy);
        float stretch = Math.min(0.3f, sp * 0.03f);
        float ang = sp > 1e-3f ? (float) Math.toDegrees(Math.atan2(vy, vx)) : 90;
        float sx = 1 + stretch + wob * 0.12f, sy = 1 - stretch * 0.5f - wob * 0.12f;

        // a soft shadow cast on the frame/background
        shadow.setShader(new RadialGradient(x + r * 0.18f, y + r * 0.3f, r * 1.15f,
                new int[]{0x66000000, 0x44000000, 0x00000000}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x + r * 0.18f, y + r * 0.3f, r * 1.15f, shadow);
        shadow.setShader(null);

        // body shape: a circle, stretched along the motion, slightly heavier at the bottom
        shape.reset();
        shape.addCircle(0, 0, r, Path.Direction.CW);
        m.reset();
        m.postScale(sx, sy);
        m.postRotate(ang);
        m.postTranslate(x, y);
        shape.transform(m);

        c.save();
        c.clipPath(shape);
        if (src != null) {
            // the world behind, flipped and squeezed: what a real lens-drop shows
            float k = 3.2f;
            m.reset();
            m.postScale(-srcScale / k, -srcScale / k);
            m.postTranslate(x * (1 + 1 / k), y * (1 + 1 / k));
            c.drawBitmap(src, m, bmp);
        } else {
            p.setAlpha(255);
            p.setShader(new RadialGradient(x - r * 0.2f, y + r * 0.3f, r * 1.3f, 0xFFB3E5FC, 0xFF1E5F8C, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 1.5f, p);
            p.setShader(null);
        }
        p.setColor(tint);
        c.drawCircle(x, y, r * 1.6f, p);
        // water is brighter than what it shows: a cool inner glow
        p.setAlpha(255);
        p.setShader(new RadialGradient(x, y + r * 0.25f, r * 1.1f, 0x55E1F5FE, 0x10E1F5FE, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 1.6f, p);
        p.setShader(null);
        // rim darkening (total internal reflection at the edge)
        p.setAlpha(255);
        p.setShader(new RadialGradient(x - r * 0.15f, y - r * 0.1f, r * 1.25f,
                new int[]{0x00000000, 0x00000000, 0x40002030, 0x99001020}, new float[]{0, 0.55f, 0.85f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 1.6f, p);
        // caustic: light focused at the bottom
        p.setAlpha(255);
        p.setShader(new RadialGradient(x + r * 0.05f, y + r * 0.62f, r * 0.55f, 0xAAFFFBE8, 0x00FFFBE8, Shader.TileMode.CLAMP));
        c.drawCircle(x, y + r * 0.6f, r * 0.6f, p);
        p.setShader(null);
        c.restore();

        // thin dark outline
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, r * 0.05f));
        p.setColor(0x40001018);
        c.drawPath(shape, p);
        p.setStyle(Paint.Style.FILL);

        // specular highlight (window light), stays up-left whatever the motion
        c.save();
        c.rotate(-35, x - r * 0.38f, y - r * 0.42f);
        p.setColor(0xE6FFFFFF);
        rf.set(x - r * 0.62f, y - r * 0.55f, x - r * 0.14f, y - r * 0.29f);
        c.drawOval(rf, p);
        c.restore();
        p.setColor(0xCCFFFFFF);
        c.drawCircle(x - r * 0.18f, y - r * 0.58f, r * 0.07f, p);
        p.setColor(0x55FFFFFF);
        c.drawCircle(x + r * 0.5f, y + r * 0.35f, r * 0.06f, p);

        if (eyes && r > 6) drawFace(c, x, y, r, vx, vy, blink, mood);
    }

    public static void drawFace(Canvas c, float x, float y, float r, float vx, float vy, float blink, float mood) {
        float sp = (float) Math.sqrt(vx * vx + vy * vy);
        float lx = sp > 0.5f ? vx / sp * r * 0.08f : 0, ly = sp > 0.5f ? vy / sp * r * 0.06f : 0;
        float ey = y + r * 0.02f + ly;
        float ew = r * 0.12f, eh = r * 0.17f;
        if (blink < 0) eh *= 0.15f;
        p.setColor(0xFF0B2540);
        for (int s = -1; s <= 1; s += 2) {
            float ex = x + s * r * 0.27f + lx;
            rf.set(ex - ew, ey - eh, ex + ew, ey + eh);
            c.drawOval(rf, p);
        }
        if (blink >= 0) {
            p.setColor(0xFFFFFFFF);
            for (int s = -1; s <= 1; s += 2) c.drawCircle(x + s * r * 0.27f + lx + ew * 0.35f, ey - eh * 0.45f, ew * 0.38f, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1.2f, r * 0.045f));
        p.setColor(0xFF0B2540);
        float my = y + r * 0.34f + ly;
        if (mood < -0.3f) {
            // worried brows + small wavy mouth
            for (int s = -1; s <= 1; s += 2) {
                float ex = x + s * r * 0.27f + lx;
                c.drawLine(ex - s * r * 0.12f, ey - eh - r * 0.04f, ex + s * r * 0.08f, ey - eh - r * 0.12f, p);
            }
            rf.set(x - r * 0.1f + lx, my - r * 0.02f, x + r * 0.1f + lx, my + r * 0.1f);
            c.drawArc(rf, 200, 140, false, p);
        } else if (mood > 0.3f) {
            rf.set(x - r * 0.16f + lx, my - r * 0.12f, x + r * 0.16f + lx, my + r * 0.08f);
            c.drawArc(rf, 20, 140, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55FF6E8A);
            c.drawCircle(x - r * 0.45f + lx, my - r * 0.06f, r * 0.09f, p);
            c.drawCircle(x + r * 0.45f + lx, my - r * 0.06f, r * 0.09f, p);
        } else {
            rf.set(x - r * 0.09f + lx, my - r * 0.06f, x + r * 0.09f + lx, my + r * 0.04f);
            c.drawArc(rf, 30, 120, false, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** a tiny static droplet on glass (cheap) */
    public static void speck(Canvas c, float x, float y, float r, Paint q, int alpha) {
        q.setColor((alpha * 0x30 / 255) << 24 | 0x001018);
        c.drawCircle(x + r * 0.15f, y + r * 0.2f, r, q);
        q.setColor((alpha * 0x40 / 255) << 24 | 0xDDF4FF);
        c.drawCircle(x, y, r, q);
        q.setColor((alpha * 0xCC / 255) << 24 | 0xFFFFFF);
        c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.3f, q);
    }

    private DropArt() {}
}
