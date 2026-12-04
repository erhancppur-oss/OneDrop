package com.maximasoft.onedrop;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Asks Open-Meteo (free, no key, no account) whether it is raining right now at a rounded position.
 * Only the rounded coordinates are sent; nothing is stored.
 */
public final class Weather {
    public interface Callback { void done(boolean ok, boolean raining, float mm); }

    public static void check(double lat, double lon, Callback cb) {
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false, raining = false;
            float mm = 0;
            HttpURLConnection con = null;
            try {
                String url = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&current=precipitation,rain,showers,weather_code",
                        lat, lon);
                con = (HttpURLConnection) new URL(url).openConnection();
                con.setConnectTimeout(6000);
                con.setReadTimeout(6000);
                con.setRequestProperty("User-Agent", "OneDrop-Android");
                try (InputStream in = con.getInputStream()) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    JSONObject cur = new JSONObject(bo.toString("UTF-8")).getJSONObject("current");
                    mm = (float) (cur.optDouble("precipitation", 0) + 0);
                    int code = cur.optInt("weather_code", 0);
                    raining = mm > 0.05f || cur.optDouble("rain", 0) > 0 || cur.optDouble("showers", 0) > 0
                            || (code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95;
                    ok = true;
                }
            } catch (Exception ignored) {
            } finally {
                if (con != null) con.disconnect();
            }
            final boolean fOk = ok, fRain = raining;
            final float fMm = mm;
            main.post(() -> cb.done(fOk, fRain, fMm));
        }).start();
    }

    private Weather() {}
}
