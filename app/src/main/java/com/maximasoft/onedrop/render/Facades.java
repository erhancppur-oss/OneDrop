package com.maximasoft.onedrop.render;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.maximasoft.onedrop.Pix;

/** What surrounds the window: a roof, a bus, a cafe front, a taxi, a hospital wall, a tower, a train. */
public final class Facades {

    public static Bitmap build(int w, int h, int chapter) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float u = w / 12f;
        int fc = chapter < 0 || chapter > 7 ? 0 : chapter;
        c.drawColor(0xFF10141A);
        Pix.cover(c, "fc" + fc, 0, 0, w, h, 1);
        // night and rain take most of the daylight away; a street lamp warms one side
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0x8A081020, 0x66101420, 0x9A050A14}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.9f, h * 0.04f, w * 0.9f, 0x40FFC070, 0x00FFC070, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        if (fc == 2 || fc == 3 || fc == 4) {
            p.setTextAlign(Paint.Align.CENTER);
            if (fc != 3) { p.setColor(0xF0101014); c.drawRoundRect(new RectF(u * 3, h - u * 2.5f, u * 9, h - u * 1.05f), u * 0.3f, u * 0.3f, p); }
            p.setTypeface(fc == 3 ? Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC) : Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setTextSize(u * 1.0f);
            String s = fc == 2 ? "24 \u2192 \u2022\u2022\u2022" : fc == 3 ? "Caf\u00e9" : "TAXI";
            int col = fc == 2 ? 0xFFFFB300 : fc == 3 ? 0xFFFFD98A : 0xFFFFF1C0;
            p.setColor(col);
            p.setShadowLayer(u * 0.5f, 0, 0, col);
            c.drawText(s, w / 2f, h - u * 1.42f, p);
            p.clearShadowLayer();
        }
        // soft shading at the screen edges
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x55000000, 0x00000000, 0x00000000, 0x66000000},
                new float[]{0, 0.15f, 0.85f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        return b;
    }

    private Facades() {}
}
