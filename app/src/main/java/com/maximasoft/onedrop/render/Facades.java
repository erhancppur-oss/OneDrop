package com.maximasoft.onedrop.render;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/** What surrounds the window: a roof, a bus, a cafe front, a taxi, a hospital wall, a tower, a train. */
public final class Facades {

    public static Bitmap build(int w, int h, int chapter) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(chapter);
        float u = w / 12f;
        switch (chapter) {
            case 1: { // roof tiles around an attic window
                grad(c, p, 0, 0, w, h, 0xFF5A2A1C, 0xFF2E150D);
                for (int row = 0; row * u * 0.7f < h; row++) {
                    float y = row * u * 0.7f;
                    for (int i = -1; i < 13; i++) {
                        float x = i * u + (row % 2) * u * 0.5f;
                        p.setShader(new LinearGradient(0, y, 0, y + u * 0.7f, 0xFFB0553A, 0xFF6E2C1C, Shader.TileMode.CLAMP));
                        c.drawRoundRect(new RectF(x + 2, y, x + u - 2, y + u * 0.75f), u * 0.4f, u * 0.4f, p);
                    }
                }
                p.setShader(null);
                break;
            }
            case 2: { // the side of a night bus, with the route sign
                grad(c, p, 0, 0, w, h, 0xFF0E5A78, 0xFF083447);
                p.setColor(0xFFF2F2F2);
                c.drawRect(0, h * 0.5f - u * 0.3f, w, h * 0.5f + u * 0.3f, p);
                p.setColor(0x55000000);
                for (int i = 0; i < 24; i++) {
                    c.drawCircle(u * 0.5f + i * u, u * 0.5f, u * 0.06f, p);
                    c.drawCircle(u * 0.5f + i * u, h - u * 0.5f, u * 0.06f, p);
                }
                p.setColor(0xFF111111);
                c.drawRoundRect(new RectF(u * 2, h - u * 2.2f, u * 10, h - u * 0.9f), u * 0.2f, u * 0.2f, p);
                p.setColor(0xFFFFB300);
                p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
                p.setTextSize(u * 0.9f);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("24  →  • • •", w / 2f, h - u * 1.2f, p);
                break;
            }
            case 3: { // cafe front: green wood, a striped awning
                grad(c, p, 0, 0, w, h, 0xFF1E4D3A, 0xFF0F2A1F);
                for (int i = 0; i < 12; i++) {
                    p.setColor(i % 2 == 0 ? 0xFFC62828 : 0xFFF5ECD7);
                    c.drawRect(i * u, 0, i * u + u, u * 2.2f, p);
                    c.drawCircle(i * u + u / 2, u * 2.2f, u / 2, p);
                }
                p.setColor(0xFFE0B94C);
                p.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC));
                p.setTextSize(u * 1.1f);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("Café", w / 2f, h - u * 1.2f, p);
                break;
            }
            case 4: { // a yellow taxi
                grad(c, p, 0, 0, w, h, 0xFFF9C80E, 0xFFB38B00);
                p.setColor(0x33FFFFFF);
                c.drawRect(0, h * 0.82f, w, h * 0.84f, p);
                p.setColor(0xFF111111);
                c.drawRoundRect(new RectF(u * 3.5f, h - u * 2.6f, u * 8.5f, h - u * 1.2f), u * 0.3f, u * 0.3f, p);
                p.setColor(0xFFFFF8E1);
                p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                p.setTextSize(u * 0.95f);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("TAXI", w / 2f, h - u * 1.55f, p);
                p.setColor(0xFF111111);
                for (int i = 0; i < 12; i += 2) c.drawRect(i * u, u * 1.4f, i * u + u, u * 1.8f, p);
                break;
            }
            case 5: { // hospital: clean white panels
                grad(c, p, 0, 0, w, h, 0xFFE3E8EA, 0xFFB8C2C6);
                p.setColor(0x22000000);
                for (float y = 0; y < h; y += u * 2) c.drawRect(0, y, w, y + 3, p);
                p.setColor(0xFFE53935);
                c.drawRect(w / 2f - u * 0.6f, h - u * 1.6f, w / 2f + u * 0.6f, h - u * 0.8f, p);
                c.drawRect(w / 2f - u * 0.2f, h - u * 2.0f, w / 2f + u * 0.2f, h - u * 0.4f, p);
                break;
            }
            case 6: { // the curtain wall continues
                grad(c, p, 0, 0, w, h, 0xFF1A2633, 0xFF0B1118);
                for (float y = 0; y < h; y += u * 3) {
                    p.setColor(0xFF2D3B4A);
                    c.drawRect(0, y, w, y + u * 0.4f, p);
                    for (int i = 0; i < 12; i += 3) {
                        p.setColor(r.nextFloat() < 0.4f ? 0x66FFE0A0 : 0x33A0C8F0);
                        c.drawRect(i * u + 4, y + u * 0.5f, i * u + u * 3 - 4, y + u * 3 - 4, p);
                    }
                }
                break;
            }
            case 7: { // silver train with a blue stripe
                grad(c, p, 0, 0, w, h, 0xFFB7BEC7, 0xFF7D858F);
                p.setColor(0xFF1565C0);
                c.drawRect(0, h - u * 1.6f, w, h - u * 1.0f, p);
                c.drawRect(0, u * 0.8f, w, u * 1.1f, p);
                p.setColor(0x33000000);
                for (int i = 0; i < 12; i += 4) c.drawRect(i * u, 0, i * u + 3, h, p);
                break;
            }
            default: { // brick
                grad(c, p, 0, 0, w, h, 0xFF6D3B2E, 0xFF3E2019);
                p.setColor(0x44000000);
                for (int row = 0; row * u * 0.45f < h; row++) {
                    float y = row * u * 0.45f;
                    c.drawRect(0, y, w, y + 2, p);
                    for (int i = 0; i < 13; i++) {
                        float x = i * u + (row % 2) * u * 0.5f;
                        c.drawRect(x, y, x + 2, y + u * 0.45f, p);
                    }
                }
            }
        }
        // soft shading at the screen edges
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x55000000, 0x00000000, 0x00000000, 0x66000000},
                new float[]{0, 0.15f, 0.85f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        return b;
    }

    private static void grad(Canvas c, Paint p, float l, float t, float r, float b, int top, int bottom) {
        p.setShader(new LinearGradient(0, t, 0, b, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(l, t, r, b, p);
        p.setShader(null);
    }

    private Facades() {}
}
