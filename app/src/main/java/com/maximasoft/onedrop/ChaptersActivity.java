package com.maximasoft.onedrop;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.maximasoft.onedrop.render.Scenes;

/** The seven windows (and the sea): replay any pane you have reached. */
public class ChaptersActivity extends AppCompatActivity {
    private FrameLayout banner;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B1420);
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        col.setPadding(pad, Ui.dp(this, 40), pad, Ui.dp(this, 90));
        TextView head = Ui.text(this, getString(R.string.menu_chapters), 34, Ui.TEXT, false);
        head.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        head.setGravity(Gravity.CENTER);
        col.addView(head);

        int progress = Prefs.progress();
        for (int c = 1; c <= 8; c++) col.addView(card(c, progress), Ui.wide(this, 16));
        col.addView(Ui.button(this, getString(R.string.back), false, v -> finish()), Ui.wide(this, 22));
        sv.addView(col);
        root.addView(sv);
        banner = new FrameLayout(this);
        root.addView(banner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);
        AdManager.loadBanner(this, banner);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    private View card(int chapter, int progress) {
        boolean finale = chapter == 8;
        boolean open = finale ? progress >= Story.FINALE : progress >= Story.index(chapter, 1);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        card.setBackground(Ui.glass(this, 0x26FFFFFF, 0x40FFFFFF, 20));
        card.setAlpha(open ? 1f : 0.45f);

        Thumb thumb = new Thumb(this, chapter);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 126));
        card.addView(thumb, tl);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), 0, 0);
        TextView n = Ui.text(this, finale ? "∞" : getString(R.string.window_n, chapter).toUpperCase(), 12, Ui.ACCENT, true);
        info.addView(n);
        TextView t = Ui.text(this, getString(Story.titleRes(chapter)), 20, Ui.TEXT, false);
        t.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        info.addView(t);
        if (!open) {
            info.addView(Ui.text(this, "🔒 " + getString(R.string.locked), 14, Ui.SUB, false), Ui.wide(this, 10));
        } else if (finale) {
            info.addView(Ui.button(this, getString(Prefs.finished() ? R.string.watch_again : R.string.menu_continue), true,
                    v -> Story.cutscene(this, Story.CUT_FINALE)), Ui.wide(this, 12));
        } else {
            LinearLayout panes = new LinearLayout(this);
            panes.setOrientation(LinearLayout.HORIZONTAL);
            for (int p = 1; p <= Story.PANES; p++) {
                final int pane = p;
                boolean po = progress >= Story.index(chapter, p);
                TextView pb = Ui.button(this, com.maximasoft.onedrop.engine.Levels.label(p), po && progress == Story.index(chapter, p), v -> {
                    if (pane == 1) Story.cutscene(this, chapter); else Story.pane(this, chapter, pane);
                });
                pb.setEnabled(po);
                pb.setAlpha(po ? 1 : 0.35f);
                pb.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
                boolean current = po && progress == Story.index(chapter, p);
                if (current) { /* keep the primary colours */ }
                else if (com.maximasoft.onedrop.engine.Levels.isBonus(p)) pb.setTextColor(0xFFFFD54F);
                else if (com.maximasoft.onedrop.engine.Levels.isChallenge(chapter, p)) pb.setTextColor(0xFFFF8A65);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                if (p > 1) lp.leftMargin = Ui.dp(this, 5);
                panes.addView(pb, lp);
            }
            info.addView(panes, Ui.wide(this, 14));
        }
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (open && !finale) card.setOnClickListener(v -> Story.cutscene(this, chapter));
        return card;
    }

    /** a little blurred painting of what happens behind that window */
    static final class Thumb extends View {
        private final int chapter;
        private Bitmap bmp;
        private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path clip = new Path();
        private float t;

        Thumb(Context c, int chapter) {
            super(c);
            this.chapter = chapter;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (bmp == null) bmp = Bitmap.createBitmap(Math.max(1, w / 4), Math.max(1, h / 4), Bitmap.Config.ARGB_8888);
            t += 1 / 60f;
            Canvas bc = new Canvas(bmp);
            if (chapter == 8) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setShader(new android.graphics.LinearGradient(0, 0, 0, bmp.getHeight(), 0xFFFFB07A, 0xFF2F5E8E, android.graphics.Shader.TileMode.CLAMP));
                bc.drawRect(0, 0, bmp.getWidth(), bmp.getHeight(), p);
                Scenes.glow(bc, bmp.getWidth() / 2f, bmp.getHeight() * 0.5f, bmp.getWidth() * 0.6f, 0xCCFFF3C4);
            } else {
                Scenes.paint(bc, bmp.getWidth(), bmp.getHeight(), chapter, chapter == 6 ? 3 : 1, t, -1, -1);
            }
            clip.reset();
            clip.addRoundRect(new RectF(0, 0, w, h), w * 0.12f, w * 0.12f, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            c.drawBitmap(bmp, new Rect(0, 0, bmp.getWidth(), bmp.getHeight()), new Rect(0, 0, w, h), fp);
            // window cross
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x99000000);
            c.drawRect(w / 2f - w * 0.025f, 0, w / 2f + w * 0.025f, h, p);
            c.drawRect(0, h * 0.45f, w, h * 0.45f + w * 0.05f, p);
            p.setColor(0x66E1F5FE);
            for (int i = 0; i < 9; i++) c.drawCircle((i * 37 % 100) / 100f * w, (i * 53 % 100) / 100f * h, w * 0.02f, p);
            c.restore();
            postInvalidateDelayed(66);
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
