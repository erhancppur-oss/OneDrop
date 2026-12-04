package com.maximasoft.onedrop;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Photo mode: stamps a tiny signature, saves to the gallery and opens the share sheet. */
public final class Photo {

    public static void saveAndShare(Activity a, Bitmap b, String appName) {
        stamp(b, appName);
        String name = "OneDrop_" + System.currentTimeMillis() + ".jpg";
        Uri shareUri = null;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/One Drop");
                Uri uri = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri != null) {
                    try (OutputStream os = a.getContentResolver().openOutputStream(uri)) {
                        b.compress(Bitmap.CompressFormat.JPEG, 93, os);
                    }
                    shareUri = uri;
                }
            }
            if (shareUri == null) {
                File dir = new File(a.getCacheDir(), "photos");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File f = new File(dir, name);
                try (FileOutputStream os = new FileOutputStream(f)) {
                    b.compress(Bitmap.CompressFormat.JPEG, 93, os);
                }
                shareUri = FileProvider.getUriForFile(a, a.getPackageName() + ".files", f);
            }
            Intent s = new Intent(Intent.ACTION_SEND);
            s.setType("image/jpeg");
            s.putExtra(Intent.EXTRA_STREAM, shareUri);
            s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(s, a.getString(R.string.share)));
        } catch (Exception ignored) {
        }
    }

    private static void stamp(Bitmap b, String appName) {
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float u = b.getWidth() / 100f;
        p.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        p.setTextSize(u * 4);
        p.setColor(0xCCFFFFFF);
        p.setShadowLayer(u, 0, u * 0.2f, 0x99000000);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(appName, b.getWidth() - u * 4, b.getHeight() - u * 4, p);
    }

    private Photo() {}
}
