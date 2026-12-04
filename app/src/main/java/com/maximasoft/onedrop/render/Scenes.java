package com.maximasoft.onedrop.render;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Paints what is behind each window: rooms and people. These are painted small and then blown up,
 * so they always appear out of focus - faces are never sharp, the player completes the story.
 */
public final class Scenes {
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF rf = new RectF();
    private static final Path path = new Path();

    public static final int SKIN = 0xFFC8997A, SKIN_DARK = 0xFF8A6350;

    /**
     * @param chapter 0 = relax room, 1..7 the windows
     * @param handX   where a finger touches the glass from inside (fraction of w) or -1
     */
    public static void paint(Canvas c, int w, int h, int chapter, int pane, float t, float handX, float handY) {
        switch (chapter) {
            case 1: attic(c, w, h, pane, t); break;
            case 2: bus(c, w, h, pane, t); break;
            case 3: cafe(c, w, h, pane, t); break;
            case 4: taxi(c, w, h, pane, t); break;
            case 5: hospital(c, w, h, pane, t); break;
            case 6: office(c, w, h, pane, t); break;
            case 7: train(c, w, h, pane, t); break;
            default: room(c, w, h, t); break;
        }
        if (handX >= 0) hand(c, handX * w, handY * h, w * 0.07f, chapter == 3 ? 1 : 0);
    }

    // ------------------------------------------------------------------ helpers

    static void vgrad(Canvas c, float l, float t, float r, float b, int top, int bottom) {
        g.setShader(new LinearGradient(0, t, 0, b, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(l, t, r, b, g);
        g.setShader(null);
    }

    public static void glow(Canvas c, float x, float y, float r, int color) {
        if (r <= 0) return;
        g.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, g);
        g.setShader(null);
    }

    static void rect(Canvas c, float l, float t, float r, float b, int color) {
        p.setColor(color);
        c.drawRect(l, t, r, b, p);
    }

    static void rrect(Canvas c, float l, float t, float r, float b, float rad, int color) {
        p.setColor(color);
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, rad, rad, p);
    }

    static void circle(Canvas c, float x, float y, float r, int color) {
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    static void line(Canvas c, float x0, float y0, float x1, float y1, float wdt, int color) {
        p.setColor(color);
        p.setStrokeWidth(wdt);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(x0, y0, x1, y1, p);
        p.setStyle(Paint.Style.FILL);
    }

    /**
     * A person seen out of focus. (x, y) is the hip, s the head radius.
     * tilt bends the upper body (degrees), arms are angles in degrees (0 = hanging down, 90 = forward/right).
     */
    public static void figure(Canvas c, float x, float y, float s, int body, int hair, float tilt,
                              float armL, float armR, boolean sitting, boolean child) {
        c.save();
        c.translate(x, y);
        float legLen = child ? s * 2.4f : s * 3.6f;
        int legs = darker(body, 0.7f);
        if (sitting) {
            line(c, -s * 0.4f, 0, s * 1.6f, s * 0.2f, s * 0.9f, legs);
            line(c, s * 1.6f, s * 0.2f, s * 1.7f, legLen * 0.8f, s * 0.8f, legs);
        } else {
            line(c, -s * 0.38f, 0, -s * 0.45f, legLen, s * 0.85f, legs);
            line(c, s * 0.38f, 0, s * 0.45f, legLen, s * 0.85f, legs);
        }
        c.rotate(tilt);
        float th = child ? s * 2.2f : s * 3f;
        path.reset();
        path.moveTo(-s * 0.75f, s * 0.2f);
        path.lineTo(s * 0.75f, s * 0.2f);
        path.lineTo(s * 1.0f, -th);
        path.quadTo(0, -th - s * 0.5f, -s * 1.0f, -th);
        path.close();
        p.setColor(body);
        c.drawPath(path, p);
        // arms
        float armLen = child ? s * 2f : s * 2.8f;
        float sy = -th + s * 0.3f;
        int arm = darker(body, 0.85f);
        float aL = (float) Math.toRadians(armL), aR = (float) Math.toRadians(armR);
        float lx = -s * 0.95f - (float) Math.sin(aL) * armLen, ly = sy + (float) Math.cos(aL) * armLen;
        float rx = s * 0.95f + (float) Math.sin(aR) * armLen, ry = sy + (float) Math.cos(aR) * armLen;
        line(c, -s * 0.95f, sy, lx, ly, s * 0.6f, arm);
        line(c, s * 0.95f, sy, rx, ry, s * 0.6f, arm);
        circle(c, lx, ly, s * 0.32f, SKIN_DARK);
        circle(c, rx, ry, s * 0.32f, SKIN_DARK);
        // head
        float hy = -th - s * 1.05f;
        circle(c, 0, hy + s * 0.65f, s * 0.35f, SKIN_DARK);
        circle(c, 0, hy, s, SKIN);
        p.setColor(hair);
        rf.set(-s * 1.05f, hy - s * 1.1f, s * 1.05f, hy + s * 0.5f);
        c.drawArc(rf, 180, 180, true, p);
        c.restore();
    }

    static int darker(int c, float f) {
        int a = c >>> 24, r = (int) (((c >> 16) & 255) * f), gg = (int) (((c >> 8) & 255) * f), b = (int) ((c & 255) * f);
        return (a << 24) | (r << 16) | (gg << 8) | b;
    }

    /** A fingertip pressed on the glass from inside. */
    static void hand(Canvas c, float x, float y, float r, int warm) {
        glow(c, x, y, r * 2.2f, warm == 1 ? 0x66FFCC99 : 0x55FFD0B0);
        line(c, x, y, x + r * 0.6f, y + r * 3.5f, r * 0.9f, SKIN);
        rrect(c, x - r * 0.4f, y + r * 2.6f, x + r * 2.4f, y + r * 6f, r * 0.9f, SKIN);
        circle(c, x, y, r * 0.55f, 0xFFE2B79C);
    }

    // ------------------------------------------------------------------ 1. attic: dad is packing

    static void attic(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF2A1D16, 0xFF15100D);
        // sloped ceiling with beams
        path.reset();
        path.moveTo(0, 0); path.lineTo(w * 0.75f, 0); path.lineTo(0, h * 0.35f); path.close();
        p.setColor(0xFF120C09);
        c.drawPath(path, p);
        for (int i = 0; i < 4; i++) line(c, w * (0.1f + i * 0.2f), 0, 0, h * (0.08f + i * 0.1f), w * 0.02f, 0xFF0A0706);
        // wallpaper stripes
        for (int i = 0; i < 9; i++) rect(c, w * i / 9f, h * 0.3f, w * i / 9f + w * 0.012f, h * 0.8f, 0x14FFE0B2);
        // lamp
        float flick = 1 + 0.03f * (float) Math.sin(t * 13) * (float) Math.sin(t * 3.1);
        glow(c, w * 0.78f, h * 0.36f, w * 0.75f * flick, 0x77FFB060);
        rrect(c, w * 0.7f, h * 0.30f, w * 0.86f, h * 0.37f, w * 0.02f, 0xFFFFD08A);
        rect(c, w * 0.775f, h * 0.37f, w * 0.785f, h * 0.55f, 0xFF3A2A1F);
        // floor
        vgrad(c, 0, h * 0.78f, w, h, 0xFF3B2618, 0xFF1A110B);
        // bed with a blanket
        rrect(c, -w * 0.05f, h * 0.62f, w * 0.38f, h * 0.8f, w * 0.03f, 0xFF4A5C7A);
        rrect(c, w * 0.02f, h * 0.6f, w * 0.15f, h * 0.65f, w * 0.02f, 0xFFD8D0C0);
        // the open suitcase on the floor
        float close = pane == 1 ? 0 : (pane == 2 ? 0.6f + 0.4f * (float) Math.sin(t * 0.4f) * 0.5f : 1);
        rrect(c, w * 0.45f, h * 0.70f, w * 0.75f, h * 0.79f, w * 0.015f, 0xFF7A3B26);
        if (close < 0.95f) {
            rrect(c, w * 0.45f, h * (0.70f - 0.09f * (1 - close)), w * 0.75f, h * 0.705f, w * 0.015f, 0xFF8E4A30);
            rect(c, w * 0.48f, h * 0.71f, w * 0.72f, h * 0.73f, 0xFFB0A090); // folded shirts
        }
        // dad
        float breathe = (float) Math.sin(t * 1.3) * 2;
        if (pane == 1) figure(c, w * 0.62f, h * 0.6f, w * 0.045f, 0xFF3D4E63, 0xFF1E1612, 38 + breathe, 30, 50, false, false);
        else if (pane == 2) figure(c, w * 0.6f, h * 0.6f, w * 0.045f, 0xFF3D4E63, 0xFF1E1612, 22 + breathe, 20, 40, false, false);
        else {
            // standing at the open door, suitcase in hand, looking back
            rect(c, w * 0.82f, h * 0.28f, w * 1.0f, h * 0.8f, 0xFFFFE2B0);
            glow(c, w * 0.92f, h * 0.55f, w * 0.4f, 0x66FFD8A0);
            figure(c, w * 0.86f, h * 0.6f, w * 0.045f, 0xFF2C3A4D, 0xFF1E1612, -4 + breathe * 0.5f, 5, 8, false, false);
            rrect(c, w * 0.9f, h * 0.66f, w * 1.02f, h * 0.76f, w * 0.01f, 0xFF7A3B26);
        }
        // Deniz pressed against the glass, very close: a big soft silhouette
        float bob = (float) Math.sin(t * 0.8) * h * 0.004f;
        glow(c, w * 0.32f, h * 0.9f + bob, w * 0.35f, 0x55FFB070);
        circle(c, w * 0.32f, h * 0.86f + bob, w * 0.13f, 0xFF6A4A3A);
        p.setColor(0xFF2A1A12);
        rf.set(w * 0.18f, h * 0.76f + bob, w * 0.46f, h * 0.88f + bob);
        c.drawArc(rf, 180, 180, true, p);
        rrect(c, w * 0.1f, h * 0.94f + bob, w * 0.55f, h * 1.1f, w * 0.1f, 0xFFC0392B);
    }

    // ------------------------------------------------------------------ 2. night bus: dad looks at the family photo

    static void bus(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF14262B, 0xFF0B1416);
        // ceiling light strip
        rect(c, 0, h * 0.04f, w, h * 0.07f, 0xFFBFE9E6);
        glow(c, w * 0.5f, h * 0.06f, w * 0.8f, 0x3380FFF0);
        // the far windows: streetlights passing by
        rect(c, 0, h * 0.15f, w, h * 0.42f, 0xFF050A0C);
        for (int i = 0; i < 5; i++) {
            float x = ((t * w * 0.9f + i * w * 0.37f) % (w * 1.6f)) - w * 0.3f;
            glow(c, w - x, h * (0.22f + 0.04f * (i % 3)), w * 0.12f, 0xAAFFB74D);
        }
        for (int i = 0; i < 4; i++) rect(c, w * (0.24f * i + 0.12f), h * 0.15f, w * (0.24f * i + 0.14f), h * 0.42f, 0xFF1D2F33);
        // seats in rows
        for (int i = 0; i < 4; i++) {
            float x = w * (0.08f + i * 0.28f);
            rrect(c, x, h * 0.48f, x + w * 0.18f, h * 0.74f, w * 0.04f, 0xFF1F4A55);
            rrect(c, x, h * 0.70f, x + w * 0.22f, h * 0.78f, w * 0.03f, 0xFF173A43);
        }
        // dad, seated, looking at the phone
        float breathe = (float) Math.sin(t * 1.1) * 1.5f;
        float hx = w * 0.55f, hy = h * 0.72f;
        if (pane == 3) {
            // asleep, head against the window, phone on his chest
            figure(c, hx, hy, w * 0.05f, 0xFF34485E, 0xFF1A1411, -18 + breathe, 25, 40, true, false);
            glow(c, hx + w * 0.02f, hy - h * 0.09f, w * 0.12f, 0x6690CAF9);
        } else {
            figure(c, hx, hy, w * 0.05f, 0xFF34485E, 0xFF1A1411, 10 + breathe, 60, pane == 2 ? 150 : 75, true, false);
            float px = hx + w * 0.17f, py = hy - h * (pane == 2 ? 0.16f : 0.12f);
            glow(c, px, py, w * 0.25f, 0x8890CAF9);
            rrect(c, px - w * 0.03f, py - h * 0.025f, px + w * 0.03f, py + h * 0.025f, w * 0.008f, 0xFFE3F2FD);
            // the tiny family photo on the screen: three warm dots
            circle(c, px - w * 0.012f, py, w * 0.008f, 0xFFFFB74D);
            circle(c, px + w * 0.004f, py - h * 0.004f, w * 0.010f, 0xFFFF8A65);
            circle(c, px + w * 0.018f, py + h * 0.004f, w * 0.006f, 0xFFFFCC80);
        }
        // handrail
        line(c, 0, h * 0.46f, w, h * 0.46f, w * 0.012f, 0xFFB0BEC5);
        vgrad(c, 0, h * 0.8f, w, h, 0xFF0D1A1D, 0xFF050A0B);
    }

    // ------------------------------------------------------------------ 3. cafe: mum and Deniz, a drawing for dad

    static void cafe(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF4A2A18, 0xFF22140C);
        // shelves with cups
        for (int k = 0; k < 2; k++) {
            float y = h * (0.18f + k * 0.12f);
            rect(c, w * 0.05f, y, w * 0.55f, y + h * 0.01f, 0xFF2A170C);
            for (int i = 0; i < 6; i++) rrect(c, w * (0.07f + i * 0.08f), y - h * 0.035f, w * (0.12f + i * 0.08f), y, w * 0.01f, (i + k) % 2 == 0 ? 0xFFE8DCC8 : 0xFF8FB3A6);
        }
        // espresso machine with steam
        rrect(c, w * 0.62f, h * 0.3f, w * 0.92f, h * 0.48f, w * 0.02f, 0xFF9EA7AD);
        rect(c, w * 0.62f, h * 0.44f, w * 0.92f, h * 0.48f, 0xFF5D6468);
        for (int i = 0; i < 4; i++) {
            float st = (t * 0.6f + i * 0.25f) % 1f;
            glow(c, w * (0.72f + 0.04f * (float) Math.sin(t + i)), h * (0.28f - st * 0.2f), w * (0.05f + st * 0.08f), ((int) (90 * (1 - st)) << 24) | 0xFFFFFF);
        }
        // pendant lamps
        for (int i = 0; i < 3; i++) {
            float x = w * (0.2f + i * 0.3f);
            line(c, x, 0, x, h * 0.09f, w * 0.005f, 0xFF000000);
            glow(c, x, h * 0.11f, w * 0.35f, 0x66FFB74D);
            circle(c, x, h * 0.11f, w * 0.035f, 0xFFFFE0A0);
        }
        // counter
        vgrad(c, 0, h * 0.5f, w, h * 0.56f, 0xFF6D4228, 0xFF3E2414);
        // table, cups
        rrect(c, w * 0.08f, h * 0.7f, w * 0.62f, h * 0.73f, w * 0.01f, 0xFF5A3620);
        rrect(c, w * 0.2f, h * 0.665f, w * 0.26f, h * 0.7f, w * 0.01f, 0xFFF5F0E8);
        // mum sitting, hand on her cheek
        float breathe = (float) Math.sin(t * 1.0) * 1.5f;
        figure(c, w * 0.16f, h * 0.76f, w * 0.05f, 0xFF7A3E5B, 0xFF3A2216, 8 + breathe, 150, pane == 3 ? 100 : 20, true, false);
        // Deniz at the glass, reaching up to draw
        float reach = pane == 2 ? 170 + 8 * (float) Math.sin(t * 2) : 150;
        figure(c, w * 0.6f, h * 0.84f, w * 0.045f, 0xFFC0392B, 0xFF2A1A12, -6, 10, reach, false, true);
        vgrad(c, 0, h * 0.92f, w, h, 0xFF2A1A10, 0xFF120A06);
    }

    // ------------------------------------------------------------------ 4. a taxi at night (we are on the windshield)

    static void taxi(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF06080E, 0xFF0B0D14);
        // rear window: city lights
        rrect(c, w * 0.1f, h * 0.12f, w * 0.9f, h * 0.36f, w * 0.06f, 0xFF101826);
        for (int i = 0; i < 7; i++) {
            float x = w * (0.15f + 0.11f * i) + (float) Math.sin(t * 0.5 + i) * w * 0.01f;
            glow(c, x, h * (0.22f + 0.05f * (i % 2)), w * 0.06f, i % 3 == 0 ? 0x88FF5252 : 0x88FFD54F);
        }
        // seats
        rrect(c, w * 0.04f, h * 0.36f, w * 0.44f, h * 0.8f, w * 0.08f, 0xFF15161C);
        rrect(c, w * 0.56f, h * 0.36f, w * 0.96f, h * 0.8f, w * 0.08f, 0xFF15161C);
        // driver, hands on the wheel, swaying with the song
        float sway = (float) Math.sin(t * 2.2) * 3;
        figure(c, w * 0.26f, h * 0.7f, w * 0.055f, 0xFF3A3A44, 0xFF55524E, sway, 140, 150, true, false);
        // steering wheel
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.025f);
        p.setColor(0xFF050505);
        rf.set(w * 0.12f, h * 0.6f, w * 0.42f, h * 0.7f);
        c.drawOval(rf, p);
        p.setStyle(Paint.Style.FILL);
        // dashboard with the radio glow
        vgrad(c, 0, h * 0.74f, w, h, 0xFF101114, 0xFF020203);
        float beat = 0.7f + 0.3f * (float) Math.abs(Math.sin(t * 3.4));
        glow(c, w * 0.55f, h * 0.8f, w * 0.22f * beat, 0x8869F0AE);
        rrect(c, w * 0.48f, h * 0.785f, w * 0.62f, h * 0.81f, w * 0.01f, 0xFF69F0AE);
        // a passenger photo clipped to the sun visor, and the meter
        rrect(c, w * 0.05f, h * 0.03f, w * 0.2f, h * 0.08f, w * 0.01f, 0xFFD7CCC8);
        glow(c, w * 0.8f, h * 0.79f, w * 0.1f, 0x88FF1744);
    }

    // ------------------------------------------------------------------ 5. hospital: grandma watches Deniz watching the rain

    static void hospital(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF8FA7AA, 0xFF5C7073);
        rect(c, 0, h * 0.62f, w, h, 0xFF6F8386);
        // a window behind with grey daylight
        rect(c, w * 0.6f, h * 0.12f, w * 0.95f, h * 0.4f, 0xFFC9D6D8);
        // monitor with the heartbeat
        rrect(c, w * 0.08f, h * 0.2f, w * 0.3f, h * 0.34f, w * 0.015f, 0xFF15201F);
        float beat = (t * 1.05f) % 1f;
        glow(c, w * 0.19f, h * 0.27f, w * 0.12f, beat < 0.15f ? 0x8869F0AE : 0x3369F0AE);
        p.setColor(0xFF69F0AE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.006f);
        path.reset();
        for (int i = 0; i <= 20; i++) {
            float x = w * (0.1f + 0.18f * i / 20f);
            float ph = (i / 20f - beat + 1) % 1f;
            float y = h * 0.28f - (ph < 0.06f ? h * 0.035f * (float) Math.sin(ph / 0.06f * Math.PI * 2) : 0);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        // IV stand
        line(c, w * 0.36f, h * 0.15f, w * 0.36f, h * 0.62f, w * 0.008f, 0xFFB0BEC5);
        rrect(c, w * 0.335f, h * 0.17f, w * 0.385f, h * 0.24f, w * 0.01f, 0xCCE1F5FE);
        // the bed with grandma
        rrect(c, w * 0.12f, h * 0.48f, w * 0.88f, h * 0.6f, w * 0.03f, 0xFFF1F3F2);
        rrect(c, w * 0.1f, h * 0.42f, w * 0.13f, h * 0.62f, w * 0.01f, 0xFF90A4AE);
        rrect(c, w * 0.14f, h * 0.43f, w * 0.34f, h * 0.5f, w * 0.03f, 0xFFFFFFFF); // pillow
        float breathe = (float) Math.sin(t * 0.7) * h * 0.003f;
        circle(c, w * 0.24f, h * 0.45f - breathe, w * 0.05f, SKIN);
        p.setColor(0xFFD7D7D7);
        rf.set(w * 0.185f, h * 0.395f, w * 0.295f, h * 0.465f);
        c.drawArc(rf, 160, 200, true, p);
        rrect(c, w * 0.3f, h * 0.46f - breathe, w * 0.86f, h * 0.53f, w * 0.03f, 0xFFB3C7E6); // blanket
        if (pane == 3) {
            // her hand rises: she waves at the rain
            float wave = (float) Math.sin(t * 2) * 6;
            c.save();
            c.rotate(-60 + wave, w * 0.34f, h * 0.47f);
            line(c, w * 0.34f, h * 0.47f, w * 0.34f, h * 0.39f, w * 0.022f, SKIN);
            c.restore();
        }
        // Deniz in front, at the window, close and soft
        float bob = (float) Math.sin(t * 0.6) * h * 0.003f;
        circle(c, w * 0.7f, h * 0.86f + bob, w * 0.11f, 0xFF4A3528);
        rrect(c, w * 0.52f, h * 0.93f + bob, w * 0.88f, h * 1.1f, w * 0.1f, 0xFFC0392B);
        if (pane >= 2) glow(c, w * 0.5f, h * 0.2f, w * 0.6f, 0x33FFFFFF);
    }

    // ------------------------------------------------------------------ 6. a skyscraper office at night

    static void office(Canvas c, int w, int h, int pane, float t) {
        vgrad(c, 0, 0, w, h, 0xFF0B1A2E, 0xFF0A1220);
        // the city far away (bottom), seen through the far side of the building
        for (int i = 0; i < 40; i++) {
            float x = (i * 97 % 100) / 100f * w, y = h * (0.55f + (i * 37 % 40) / 100f);
            glow(c, x, y, w * 0.03f, (i % 4 == 0) ? 0x99FFCC80 : 0x7790CAF9);
        }
        // ceiling panels and lights
        for (int i = 0; i < 3; i++) {
            float x = w * (0.15f + i * 0.33f);
            rect(c, x, h * 0.04f, x + w * 0.2f, h * 0.06f, 0xFFDDE9F5);
            glow(c, x + w * 0.1f, h * 0.06f, w * 0.3f, 0x334FC3F7);
        }
        // desks with monitors
        for (int i = 0; i < 3; i++) {
            float x = w * (0.08f + i * 0.31f);
            rrect(c, x, h * 0.42f, x + w * 0.26f, h * 0.45f, w * 0.01f, 0xFF2B3A4F);
            rrect(c, x + w * 0.06f, h * 0.33f, x + w * 0.2f, h * 0.41f, w * 0.01f, i == 1 ? 0xFF64B5F6 : 0xFF1A2433);
            if (i == 1) glow(c, x + w * 0.13f, h * 0.37f, w * 0.18f, 0x6664B5F6);
        }
        // one last worker, still at work, late
        if (pane < 3) figure(c, w * 0.48f, h * 0.48f, w * 0.04f, 0xFF455A64, 0xFF263238, 8, 120, 130, true, false);
        // floor-to-ceiling reflections
        for (int i = 0; i < 4; i++) rect(c, w * (0.25f * i), 0, w * (0.25f * i) + w * 0.01f, h, 0x22FFFFFF);
    }

    // ------------------------------------------------------------------ 7. the train home

    static void train(Canvas c, int w, int h, int pane, float t) {
        if (pane < 3) {
            // inside the carriage, the world rushes past the far windows
            vgrad(c, 0, 0, w, h, 0xFF3A3E52, 0xFF1C1E28);
            rect(c, 0, h * 0.14f, w, h * 0.44f, 0xFF6B7A8F);
            float speed = pane == 1 ? 1.4f : 0.6f;
            for (int i = 0; i < 6; i++) {
                float x = ((t * w * speed + i * w * 0.3f) % (w * 1.8f)) - w * 0.4f;
                circle(c, w - x, h * 0.4f, w * 0.12f, 0xFF4E6B4A); // trees
                glow(c, w - x * 1.3f, h * 0.22f, w * 0.05f, pane == 2 ? 0xAAFFCC80 : 0x55FFFFFF);
            }
            vgrad(c, 0, h * 0.14f, w, h * 0.44f, 0x55FFB74D, 0x00FFB74D);
            for (int i = 0; i < 3; i++) rect(c, w * (0.33f * i + 0.31f), h * 0.14f, w * (0.33f * i + 0.35f), h * 0.44f, 0xFF2A2D3A);
            // seats
            for (int i = 0; i < 3; i++) rrect(c, w * (0.05f + i * 0.34f), h * 0.5f, w * (0.3f + i * 0.34f), h * 0.8f, w * 0.05f, 0xFF7B2D3B);
            // dad stands up, suitcase ready
            float breathe = (float) Math.sin(t * 1.2) * 1.5f;
            figure(c, w * 0.62f, h * 0.62f, w * 0.05f, 0xFF34485E, 0xFF1A1411, breathe, 10, pane == 2 ? 30 : 160, false, false);
            rrect(c, w * 0.72f, h * 0.64f, w * 0.86f, h * 0.76f, w * 0.01f, 0xFF7A3B26);
            vgrad(c, 0, h * 0.82f, w, h, 0xFF1A1B22, 0xFF0A0A0E);
        } else {
            // the platform at dawn: Deniz, mum - and grandma, in a wheelchair - waiting
            vgrad(c, 0, 0, w, h, 0xFFF3B98A, 0xFF8C6A73);
            glow(c, w * 0.7f, h * 0.25f, w * 0.7f, 0x99FFE0B2);
            rect(c, 0, h * 0.1f, w, h * 0.13f, 0xFF4A3B46); // canopy
            for (int i = 0; i < 4; i++) {
                float x = w * (0.1f + i * 0.27f);
                rect(c, x, h * 0.13f, x + w * 0.02f, h * 0.75f, 0xFF4A3B46);
                glow(c, x + w * 0.01f, h * 0.15f, w * 0.12f, 0x99FFF3C4);
            }
            vgrad(c, 0, h * 0.72f, w, h, 0xFF6D5A5E, 0xFF3E3236);
            rect(c, 0, h * 0.72f, w, h * 0.735f, 0xFFFFD54F); // yellow safety line
            float jump = Math.max(0, (float) Math.sin(t * 5)) * h * 0.012f;
            figure(c, w * 0.32f, h * 0.68f, w * 0.05f, 0xFF7A3E5B, 0xFF3A2216, 0, 20, 160, false, false);
            figure(c, w * 0.48f, h * 0.73f - jump, w * 0.045f, 0xFFC0392B, 0xFF2A1A12, 0, 165, 170, false, true);
            // grandma in a wheelchair
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w * 0.01f);
            p.setColor(0xFF263238);
            c.drawCircle(w * 0.75f, h * 0.71f, w * 0.06f, p);
            p.setStyle(Paint.Style.FILL);
            figure(c, w * 0.74f, h * 0.67f, w * 0.045f, 0xFFB3C7E6, 0xFFD7D7D7, 0, 40, 150, true, false);
        }
    }

    // ------------------------------------------------------------------ 0. relax: a cosy room at night

    static void room(Canvas c, int w, int h, float t) {
        vgrad(c, 0, 0, w, h, 0xFF1E2438, 0xFF2D2230);
        glow(c, w * 0.25f, h * 0.45f, w * 0.7f, 0x66FFB74D);
        // bookshelf
        rect(c, w * 0.55f, h * 0.18f, w * 0.95f, h * 0.7f, 0xFF2A1C16);
        int[] books = {0xFF8E3B46, 0xFF3B6E8E, 0xFFC9A66B, 0xFF4E7A4A, 0xFF6A4C8E};
        for (int s = 0; s < 4; s++)
            for (int i = 0; i < 7; i++)
                rect(c, w * (0.57f + i * 0.053f), h * (0.2f + s * 0.125f), w * (0.6f + i * 0.053f), h * (0.3f + s * 0.125f), books[(i + s * 3) % books.length]);
        // lamp + armchair + a sleeping cat
        rrect(c, w * 0.15f, h * 0.36f, w * 0.35f, h * 0.43f, w * 0.03f, 0xFFFFD08A);
        rrect(c, w * 0.05f, h * 0.6f, w * 0.48f, h * 0.82f, w * 0.06f, 0xFF7A4E3A);
        float breathe = (float) Math.sin(t * 1.4) * h * 0.003f;
        rrect(c, w * 0.16f, h * 0.56f - breathe, w * 0.34f, h * 0.62f, w * 0.04f, 0xFF3A3A3A);
        circle(c, w * 0.17f, h * 0.575f, w * 0.03f, 0xFF3A3A3A);
        // a plant
        for (int i = 0; i < 5; i++) circle(c, w * (0.85f + 0.03f * (float) Math.sin(i * 2)), h * (0.75f - i * 0.03f), w * 0.05f, 0xFF2E5A3A);
        rrect(c, w * 0.8f, h * 0.78f, w * 0.92f, h * 0.86f, w * 0.01f, 0xFF9C5A3C);
        vgrad(c, 0, h * 0.85f, w, h, 0xFF2A1E1E, 0xFF140E0E);
    }

    private Scenes() {}
}
