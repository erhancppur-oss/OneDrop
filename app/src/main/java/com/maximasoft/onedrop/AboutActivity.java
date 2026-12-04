package com.maximasoft.onedrop;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.maximasoft.onedrop.ui.AboutView;

/** About: falling drops gather into "Developed by Maximasoft". */
public class AboutActivity extends AppCompatActivity {
    public static final String PRIVACY_URL = "https://erhancppur-oss.github.io/OneDrop/privacy.html";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.immersive(this);
        FrameLayout root = new FrameLayout(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(new AboutView(this, getString(R.string.developed_by), "Maximasoft"),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setGravity(Gravity.CENTER_HORIZONTAL);
        info.setBackgroundColor(0xFF1C1626);
        int pad = Ui.dp(this, 26);
        info.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 70));
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        TextView name = Ui.text(this, getString(R.string.app_name) + "  ·  " + getString(R.string.version, version), 15, Ui.ACCENT, true);
        name.setGravity(Gravity.CENTER);
        info.addView(name);
        TextView story = Ui.text(this, getString(R.string.about_story), 14, Ui.SUB, false);
        story.setGravity(Gravity.CENTER);
        story.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        info.addView(story, Ui.wide(this, 6));
        TextView music = Ui.text(this, getString(R.string.about_music) + "\n© 2026 Maximasoft", 12, Ui.SUB, false);
        music.setGravity(Gravity.CENTER);
        info.addView(music, Ui.wide(this, 6));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(Ui.button(this, getString(R.string.privacy_policy), false,
                v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))); } catch (Exception ignored) {} }),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = Ui.dp(this, 10);
        row.addView(Ui.button(this, getString(R.string.back), true, v -> finish()), lp);
        info.addView(row, Ui.wide(this, 14));
        col.addView(info);
        root.addView(col);
        FrameLayout banner = new FrameLayout(this);
        root.addView(banner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);
        AdManager.loadBanner(this, banner);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
