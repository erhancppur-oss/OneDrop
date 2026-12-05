package com.maximasoft.onedrop.audio;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import com.maximasoft.onedrop.Prefs;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the story aloud with the phone's text-to-speech engine, in the app's language.
 * The narrator and every character get their own voice when the phone has several, and their own pitch and pace.
 */
public final class Narrator {
    public static final int NARRATOR = 0, DENIZ = 1, FATHER = 2, GRANDMA = 3, PIP = 4;

    //                                       narrator  Deniz  father  grandma  Pip
    private static final float[] PITCH = {0.98f, 1.38f, 0.78f, 1.08f, 1.62f};
    private static final float[] RATE = {0.92f, 1.06f, 0.94f, 0.86f, 1.12f};

    private static TextToSpeech tts;
    private static volatile boolean ready;
    private static volatile String speakingId;
    private static Locale current;
    private static Voice[] voices = new Voice[5];
    private static int counter;

    public static void init(Context c) {
        if (tts != null) return;
        try {
            tts = new TextToSpeech(c.getApplicationContext(), status -> {
                if (status != TextToSpeech.SUCCESS || tts == null) return;
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { Audio.get().duck(0.4f); }
                    @Override public void onDone(String id) { finished(id); }
                    @Override public void onError(String id) { finished(id); }
                    @Override public void onStop(String id, boolean interrupted) { finished(id); }
                });
                ready = true;
            });
        } catch (Exception e) {
            tts = null;
        }
    }

    private static void finished(String id) {
        if (id != null && id.equals(speakingId)) {
            speakingId = null;
            Audio.get().duck(1);
        }
    }

    /** Speaks a line; returns an id to ask {@link #isSpeaking(String)} about, or null when nothing is said. */
    public static String speak(Context c, String text, int speaker) {
        if (!ready || tts == null || !Prefs.narration() || text == null) return null;
        String clean = text.replace('…', ',').replaceAll("[\\u2605\\u2665\\u2764]", "").trim();
        if (clean.isEmpty()) return null;
        try {
            Locale want = c.getResources().getConfiguration().getLocales().get(0);
            if (current == null || !current.getLanguage().equals(want.getLanguage())) {
                int r = tts.setLanguage(want);
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    r = tts.setLanguage(new Locale(want.getLanguage()));
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return null;
                }
                current = want;
                pickVoices(want);
            }
            int s = Math.max(0, Math.min(4, speaker));
            if (voices[s] != null) tts.setVoice(voices[s]);
            tts.setPitch(PITCH[s]);
            tts.setSpeechRate(RATE[s]);
            String id = "line" + (++counter);
            speakingId = id;
            Bundle b = new Bundle();
            b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f);
            tts.speak(clean, TextToSpeech.QUEUE_FLUSH, b, id);
            return id;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isSpeaking(String id) {
        return id != null && id.equals(speakingId);
    }

    public static void stop() {
        speakingId = null;
        Audio.get().duck(1);
        if (tts != null) try { tts.stop(); } catch (Exception ignored) {}
    }

    /** Best installed voices for the language: one for the narrator, a male one for father, a female one for grandma. */
    private static void pickVoices(Locale want) {
        voices = new Voice[5];
        ArrayList<Voice> list = new ArrayList<>();
        try {
            Set<Voice> all = tts.getVoices();
            if (all != null) for (Voice v : all) {
                Locale l = v.getLocale();
                if (l == null || !l.getLanguage().equals(want.getLanguage())) continue;
                Set<String> f = v.getFeatures();
                if (f != null && f.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                list.add(v);
            }
        } catch (Exception ignored) {}
        if (list.isEmpty()) return;
        String country = want.getCountry();
        list.sort((a, b) -> Integer.compare(score(b, country), score(a, country)));
        Voice best = list.get(0);
        Voice male = null, female = null;
        for (Voice v : list) {
            int g = gender(v);
            if (g == 1 && male == null) male = v;
            if (g == 2 && female == null) female = v;
        }
        // no hint in the names: at least give father a different voice than the narrator
        if (male == null) for (Voice v : list) if (v != best && v != female && !v.getName().endsWith("-language")) { male = v; break; }
        voices[NARRATOR] = best;
        voices[DENIZ] = best;
        voices[PIP] = best;
        voices[FATHER] = male != null ? male : best;
        voices[GRANDMA] = female != null ? female : best;
        if (com.maximasoft.onedrop.BuildConfig.DEBUG) {
            StringBuilder sb = new StringBuilder();
            for (Voice v : list) sb.append(v.getName()).append(' ').append(v.getQuality()).append(v.isNetworkConnectionRequired() ? " net" : "").append(" | ");
            android.util.Log.d("Narrator", "voices: " + sb + " -> " + best.getName() + " m=" + (male == null ? "-" : male.getName()) + " f=" + (female == null ? "-" : female.getName()));
        }
    }

    private static int score(Voice v, String country) {
        int s = v.getQuality();
        if (v.getName().endsWith("-language")) s -= 5; // the generic alias of another voice
        if (!v.isNetworkConnectionRequired()) s += 150; // starts at once, works offline
        if (!country.isEmpty() && country.equalsIgnoreCase(v.getLocale().getCountry())) s += 60;
        if (v.getLatency() <= Voice.LATENCY_NORMAL) s += 20;
        return s;
    }

    /** Google voice codes ("en-us-x-tpd-local") that are known to be male / female. */
    private static final String[] MALE = {"-tpd-", "-iol-", "-iom-", "-gbb-", "-gbd-", "-rjs-", "-dfc-", "-deg-", "-ytm-", "-fpc-"};
    private static final String[] FEMALE = {"-sfg-", "-tpc-", "-tpf-", "-iob-", "-iog-", "-gba-", "-gbc-", "-fis-", "-deb-", "-dea-"};

    /** 1 = sounds male, 2 = sounds female, 0 = cannot tell from the engine's name for it */
    private static int gender(Voice v) {
        String n = v.getName().toLowerCase(Locale.ROOT);
        if (n.contains("female") || n.contains("smtf")) return 2;
        if (n.contains("male") || n.contains("smtm")) return 1;
        for (String m : MALE) if (n.contains(m)) return 1;
        for (String f : FEMALE) if (n.contains(f)) return 2;
        return 0;
    }

    private Narrator() {}
}
