package com.maximasoft.onedrop.audio;

import java.util.Random;

/**
 * Everything you hear is synthesised at runtime: a lo-fi felt piano with reverb, soft pads,
 * the rain on the glass, muffled life behind each window and the little sound effects.
 */
public final class Synth {
    public static final int SR = 22050;

    // ---- moods (music)
    public static final int M_MENU = 0, M_ATTIC = 1, M_BUS = 2, M_CAFE = 3, M_NIGHT = 4, M_HOSPITAL = 5,
            M_TOWER = 6, M_TRAIN = 7, M_FINALE = 8, M_RELAX = 9, M_SAD = 10, M_STORM = 11;
    public static final int MOODS = 12;

    // ---- interiors (muffled ambience behind the glass)
    public static final int I_NONE = -1, I_ROOM = 0, I_CLOCK = 1, I_BUS = 2, I_CAFE = 3, I_RADIO = 4, I_MONITOR = 5,
            I_WIND = 6, I_TRAIN = 7, I_SEA = 8;
    public static final int INTERIORS = 9;

    // ---- effects
    public static final int S_MERGE = 0, S_PICKUP = 1, S_SPLIT = 2, S_DUST = 3, S_EVAP = 4, S_WIPED = 5, S_WIN = 6,
            S_PAD = 7, S_GATE = 8, S_FOG = 9, S_BUMP = 10, S_JOLT = 11, S_THUNDER = 12, S_REUNION = 13, S_TAP = 14,
            S_WIPER = 15, S_SHUTTER = 16;
    public static final int SOUNDS = 17;

    private static final int TABLE = 4096;
    private static final float[] SIN = new float[TABLE];

    static {
        for (int i = 0; i < TABLE; i++) SIN[i] = (float) Math.sin(i * 2 * Math.PI / TABLE);
    }

    private static float sin(double phase) {
        return SIN[(int) (phase * TABLE) & (TABLE - 1)];
    }

    static double midi(double n) {
        return 440 * Math.pow(2, (n - 69) / 12.0);
    }

    // ================================================================== instruments

    /** felt piano note added into a looping buffer (decays are multiplicative: no exp() per sample) */
    static void piano(float[] buf, int start, double f, float dur, float vel, float bright) {
        int len = buf.length;
        float decay = 0.9f + (float) f / 700f;
        int n = (int) ((dur + 1.6f) * SR);
        int durN = (int) (dur * SR);
        double[] ph = new double[6];
        float[] amp = {1f, 0.45f * bright, 0.26f * bright, 0.13f * bright, 0.07f * bright, 0.04f * bright};
        float[] hd = new float[6];
        double[] inc = new double[6];
        for (int k = 0; k < 6; k++) {
            inc[k] = f * (k + 1) * (1 + 0.0004 * (k + 1) * (k + 1)) / SR;
            hd[k] = (float) Math.exp(-k * 0.9 / SR);
        }
        float env = 1, envMul = (float) Math.exp(-decay / SR), damp = (float) Math.exp(-6.0 / SR);
        int attack = SR / 200, hammerN = (int) (SR * 0.03f);
        for (int i = 0; i < n; i++) {
            env *= envMul;
            if (i > durN) env *= damp;
            if (env < 0.0004f && i > SR / 10) break;
            float s = 0;
            for (int k = 0; k < 6; k++) {
                ph[k] += inc[k];
                amp[k] *= hd[k];
                s += amp[k] * sin(ph[k]);
            }
            // the soft thump of the felt hammer
            if (i < hammerN) s += (1 - i / (float) hammerN) * 0.15f * sin(ph[0] * 0.5);
            float e = i < attack ? env * i / attack : env;
            buf[(start + i) % len] += s * e * vel;
        }
    }

    /** warm string pad for one chord */
    static void pad(float[] buf, int start, double[] freqs, float dur, float vol) {
        int len = buf.length;
        int n = (int) ((dur + 1.2f) * SR);
        float lp = 0;
        for (double f : freqs) {
            for (int voice = 0; voice < 2; voice++) {
                double ff = f * (voice == 0 ? 0.997 : 1.003);
                double ph = voice * 0.3;
                lp = 0;
                for (int i = 0; i < n; i++) {
                    float t = i / (float) SR;
                    float env = Math.min(1, t / 0.9f) * (t > dur ? (float) Math.exp(-(t - dur) * 3) : 1);
                    ph += ff / SR;
                    float s = sin(ph) + 0.5f * sin(ph * 2) + 0.25f * sin(ph * 3) + 0.12f * sin(ph * 4);
                    lp += (s - lp) * 0.08f;
                    buf[(start + i) % len] += lp * env * vol;
                }
            }
        }
    }

    static void bass(float[] buf, int start, double f, float dur, float vol) {
        int len = buf.length;
        int n = (int) ((dur + 0.4f) * SR);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SR;
            float env = Math.min(1, t / 0.01f) * (float) Math.exp(-t * 1.6f) * (t > dur ? (float) Math.exp(-(t - dur) * 12) : 1);
            ph += f / SR;
            buf[(start + i) % len] += (sin(ph) + 0.3f * sin(ph * 2)) * env * vol;
        }
    }

    // ================================================================== music

    private static final int[] MINOR = {0, 2, 3, 5, 7, 8, 10}, MAJOR = {0, 2, 4, 5, 7, 9, 11};

    /** Generates a seamless loop for a mood. */
    public static short[] music(int mood) {
        int root; boolean minor; int[] prog; float bpm; int style; boolean sevenths = false; float padVol = 0.05f, bassVol = 0.18f;
        switch (mood) {
            case M_ATTIC: root = 62; minor = true; prog = new int[]{0, 3, 5, 4}; bpm = 64; style = 0; break;
            case M_BUS: root = 64; minor = true; prog = new int[]{0, 5, 3, 4}; bpm = 76; style = 2; break;
            case M_CAFE: root = 65; minor = false; prog = new int[]{0, 5, 1, 4}; bpm = 72; style = 0; sevenths = true; break;
            case M_NIGHT: root = 60; minor = true; prog = new int[]{0, 0, 5, 4}; bpm = 96; style = 3; padVol = 0.06f; break;
            case M_HOSPITAL: root = 57; minor = true; prog = new int[]{0, 5, 3, 4}; bpm = 52; style = 4; padVol = 0.04f; bassVol = 0.08f; break;
            case M_TOWER: root = 67; minor = true; prog = new int[]{0, 5, 2, 6}; bpm = 84; style = 1; break;
            case M_TRAIN: root = 62; minor = false; prog = new int[]{0, 4, 5, 3}; bpm = 88; style = 2; break;
            case M_FINALE: root = 60; minor = false; prog = new int[]{0, 4, 5, 3}; bpm = 80; style = 1; padVol = 0.07f; break;
            case M_RELAX: root = 65; minor = false; prog = new int[]{0, 2, 3, 4}; bpm = 66; style = 0; sevenths = true; break;
            case M_SAD: root = 57; minor = true; prog = new int[]{0, 3, 5, 4}; bpm = 58; style = 4; padVol = 0.06f; break;
            case M_STORM: root = 55; minor = true; prog = new int[]{0, 5, 0, 4}; bpm = 70; style = 3; padVol = 0.08f; break;
            default: root = 57; minor = true; prog = new int[]{0, 5, 2, 6}; bpm = 68; style = 0; break;
        }
        int[] scale = minor ? MINOR : MAJOR;
        Random rnd = new Random(1000 + mood);
        float beat = 60f / bpm;
        int barsPerChord = 2;
        int beats = prog.length * barsPerChord * 4;
        int len = (int) (beats * beat * SR);
        float[] buf = new float[len];

        for (int ci = 0; ci < prog.length; ci++) {
            int deg = prog[ci];
            int[] chord = new int[sevenths ? 4 : 3];
            for (int k = 0; k < chord.length; k++) {
                int d = deg + k * 2;
                chord[k] = root + scale[d % 7] + 12 * (d / 7) - 12;
            }
            int chordStartBeat = ci * barsPerChord * 4;
            float chordDur = barsPerChord * 4 * beat;
            int s0 = (int) (chordStartBeat * beat * SR);
            double[] pf = new double[chord.length];
            for (int k = 0; k < chord.length; k++) pf[k] = midi(chord[k]);
            pad(buf, s0, pf, chordDur, padVol);
            // bass
            double bf = midi(chord[0] - 12);
            if (style == 2 || style == 3) {
                for (int b = 0; b < barsPerChord * 8; b++) bass(buf, s0 + (int) (b * beat / 2 * SR), bf, beat * 0.4f, bassVol * (b % 2 == 0 ? 1 : 0.6f));
            } else {
                for (int b = 0; b < barsPerChord; b++) bass(buf, s0 + (int) (b * 4 * beat * SR), bf, beat * 3.5f, bassVol);
            }
            // accompaniment
            for (int bar = 0; bar < barsPerChord; bar++) {
                int barStart = chordStartBeat + bar * 4;
                switch (style) {
                    case 1: // rising 16th arpeggios (hope)
                        for (int k = 0; k < 16; k++) {
                            int note = chord[k % chord.length] + 12 * ((k / chord.length) % 2);
                            piano(buf, (int) ((barStart + k * 0.25f) * beat * SR), midi(note), beat * 0.3f, 0.10f + 0.03f * (k % 4 == 0 ? 1 : 0), 0.6f);
                        }
                        break;
                    case 2: // pulsing chords
                        for (int k = 0; k < 8; k++)
                            for (int n : chord) piano(buf, (int) ((barStart + k * 0.5f) * beat * SR), midi(n), beat * 0.35f, k % 2 == 0 ? 0.07f : 0.045f, 0.5f);
                        break;
                    case 3: // tense low ostinato
                        for (int k = 0; k < 16; k++) {
                            int note = chord[0] - (k % 4 == 2 ? 5 : 0) + (k % 8 == 7 ? 1 : 0);
                            piano(buf, (int) ((barStart + k * 0.25f) * beat * SR), midi(note), beat * 0.2f, k % 4 == 0 ? 0.12f : 0.07f, 0.4f);
                        }
                        break;
                    case 4: // sparse: a single chord, breathing
                        for (int n : chord) piano(buf, (int) ((barStart + rnd.nextFloat() * 0.06f) * beat * SR), midi(n), beat * 3.6f, 0.08f, 0.35f);
                        break;
                    default: // broken chords in eighths
                        int[] pat = {0, 1, 2, 1, 3 % chord.length, 1, 2, 1};
                        for (int k = 0; k < 8; k++) {
                            int note = chord[pat[k] % chord.length] + (pat[k] >= chord.length ? 12 : 0);
                            piano(buf, (int) ((barStart + k * 0.5f + (k % 2 == 1 ? 0.06f : 0)) * beat * SR), midi(note), beat * 0.9f, 0.075f, 0.5f);
                        }
                }
            }
            // melody, one octave above
            int prev = chord[chord.length - 1] + 12;
            for (int bar = 0; bar < barsPerChord; bar++) {
                if (style == 4 && rnd.nextFloat() < 0.5f) continue;
                float[][] rhythms = {{0, 1.5f, 2, 3}, {0, 2, 2.5f}, {0.5f, 1, 2, 3.5f}, {0, 3}, {1, 1.5f, 2}};
                float[] rh = rhythms[rnd.nextInt(rhythms.length)];
                for (int k = 0; k < rh.length; k++) {
                    int target;
                    if (k == 0) target = chord[rnd.nextInt(chord.length)] + 12;
                    else {
                        int step = rnd.nextInt(5) - 2;
                        target = nearestInScale(prev + step * 2, root, scale);
                    }
                    target = Math.max(root, Math.min(root + 19, target));
                    float d = (k + 1 < rh.length ? rh[k + 1] - rh[k] : 4 - rh[k]) * beat;
                    piano(buf, (int) ((chordStartBeat + bar * 4 + rh[k]) * beat * SR), midi(target), d, style == 4 ? 0.13f : 0.11f, 0.7f);
                    prev = target;
                }
            }
        }
        lowpass(buf, 0.55f);
        float[] wet = reverb(buf, mood == M_HOSPITAL || mood == M_SAD ? 0.86f : 0.8f);
        Random cr = new Random(mood);
        for (int i = 0; i < len; i++) {
            buf[i] = buf[i] * 0.75f + wet[i] * 0.45f;
            // vinyl dust
            if (cr.nextFloat() < 0.0004f) buf[i] += (cr.nextFloat() - 0.5f) * 0.12f;
            buf[i] += (cr.nextFloat() - 0.5f) * 0.004f;
        }
        return toPcm(buf, 0.85f);
    }

    private static int nearestInScale(int note, int root, int[] scale) {
        for (int d = 0; d < 3; d++) {
            for (int s = -1; s <= 1; s += 2) {
                int n = note + d * s;
                int rel = ((n - root) % 12 + 12) % 12;
                for (int x : scale) if (x == rel) return n;
            }
        }
        return note;
    }

    // ================================================================== ambience

    /** rain on the window: soft hiss, distant rumble, and drops ticking on the glass */
    public static short[] rain() {
        int len = SR * 7, fade = SR / 2;
        float[] b = new float[len + fade];
        Random r = new Random(3);
        float lp1 = 0, lp2 = 0, lp3 = 0;
        for (int i = 0; i < b.length; i++) {
            float n = r.nextFloat() * 2 - 1;
            lp1 += (n - lp1) * 0.25f;
            lp2 += (lp1 - lp2) * 0.05f;
            lp3 += (n - lp3) * 0.6f;
            float swell = 0.8f + 0.2f * (float) Math.sin(i * 2 * Math.PI / (SR * 3.5));
            b[i] = (lp1 * 0.18f + lp2 * 0.5f + (n - lp3) * 0.02f) * swell;
        }
        // drops tapping the glass
        for (int k = 0; k < 7 * 35; k++) {
            int at = r.nextInt(len);
            double f = 900 + r.nextFloat() * 3800;
            float vol = 0.02f + r.nextFloat() * r.nextFloat() * 0.12f;
            float dec = 120 + r.nextFloat() * 200;
            for (int i = 0; i < SR / 20 && at + i < b.length; i++) {
                float t = i / (float) SR;
                b[at + i] += sin(f * t) * (float) Math.exp(-t * dec) * vol;
            }
        }
        return loopCrossfade(b, len, fade, 0.9f);
    }

    /** muffled sounds from inside (through closed glass) */
    public static short[] interior(int id) {
        int len = SR * 8, fade = SR / 3;
        float[] b = new float[len + fade];
        Random r = new Random(50 + id);
        switch (id) {
            case I_CLOCK: // an old clock in the attic, a creaking floor
                for (int s = 0; s < 8; s++) click(b, s * SR, 2400, 0.25f, 300);
                thump(b, (int) (SR * 2.3), 70, 0.5f);
                thump(b, (int) (SR * 2.9), 65, 0.45f);
                thump(b, (int) (SR * 6.1), 70, 0.4f);
                break;
            case I_BUS: {
                double ph = 0;
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    double f = 46 + 3 * Math.sin(t * 0.7);
                    ph += f / SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.02f;
                    b[i] = (sin(ph) * 0.4f + sin(ph * 2) * 0.25f + sin(ph * 3) * 0.12f) * 0.5f + lp * 1.6f;
                }
                break;
            }
            case I_CAFE: {
                float lp = 0, bp = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.12f;
                    bp += (lp - bp) * 0.05f;
                    float syll = 0.5f + 0.5f * (float) Math.sin(t * 2 * Math.PI * (3.1 + Math.sin(t * 0.37)))
                            * (float) Math.sin(t * 2 * Math.PI * 0.53 + 1);
                    b[i] = (lp - bp) * syll * 0.9f;
                }
                for (int k = 0; k < 6; k++) click(b, r.nextInt(len), 2800 + r.nextInt(1500), 0.18f, 40);
                break;
            }
            case I_RADIO: { // an old song on the taxi radio
                int[] tune = {67, 72, 74, 76, 74, 72, 69, 67, 64, 67, 69, 72, 71, 67, 69, 72};
                float note = 0.5f;
                for (int k = 0; k < tune.length; k++) {
                    double f = midi(tune[k]);
                    int s = (int) (k * note * SR);
                    double ph = 0;
                    for (int i = 0; i < note * SR * 0.95f && s + i < b.length; i++) {
                        float t = i / (float) SR;
                        ph += f * (1 + 0.004 * Math.sin(t * 30)) / SR;
                        float sq = sin(ph) + 0.33f * sin(ph * 3) + 0.2f * sin(ph * 5);
                        b[s + i] += sq * 0.25f * (float) Math.exp(-t * 1.5f);
                    }
                    double bf = midi(tune[k] - 24);
                    for (int i = 0; i < note * SR * 0.5f && s + i < b.length; i++) b[s + i] += sin(bf * i / SR) * 0.15f;
                }
                for (int i = 0; i < b.length; i++) b[i] += (r.nextFloat() - 0.5f) * 0.05f;
                bandpass(b, 0.25f, 0.04f);
                break;
            }
            case I_MONITOR: { // a heart monitor
                float period = 0.952f;
                for (float t = 0.2f; t < 8; t += period) {
                    int s = (int) (t * SR);
                    for (int i = 0; i < SR * 0.12f && s + i < b.length; i++)
                        b[s + i] += sin(1000.0 * i / SR) * 0.35f * Math.min(1, (SR * 0.12f - i) / 200f);
                }
                break;
            }
            case I_WIND: {
                float a = 0, bb = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    float fc = 0.01f + 0.008f * (float) Math.sin(t * 0.9) + 0.004f * (float) Math.sin(t * 2.3);
                    // resonant two-pole filter
                    a += fc * (n - a - bb * 0.9f);
                    bb += fc * a;
                    b[i] = bb * 3f * (0.6f + 0.4f * (float) Math.sin(t * 0.5));
                }
                break;
            }
            case I_TRAIN: {
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.03f;
                    b[i] = lp * 1.4f;
                }
                for (float t = 0.1f; t < 8; t += 1.0f) {
                    thump(b, (int) (t * SR), 90, 0.6f);
                    thump(b, (int) ((t + 0.18f) * SR), 85, 0.5f);
                }
                break;
            }
            case I_SEA: {
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.08f;
                    float wave = (float) Math.pow(0.5 + 0.5 * Math.sin(t * 2 * Math.PI / 4), 2);
                    b[i] = lp * (0.2f + wave * 0.8f);
                }
                break;
            }
            default: { // a calm room: fire crackle
                for (int k = 0; k < 80; k++) click(b, r.nextInt(len), 1500 + r.nextInt(3000), 0.05f + r.nextFloat() * 0.12f, 400);
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    lp += ((r.nextFloat() * 2 - 1) - lp) * 0.01f;
                    b[i] += lp * 0.6f;
                }
            }
        }
        if (id != I_RADIO && id != I_MONITOR && id != I_SEA && id != I_WIND) lowpass(b, 0.12f);
        return loopCrossfade(b, len, fade, 0.7f);
    }

    private static void click(float[] b, int at, double f, float vol, float decay) {
        for (int i = 0; i < SR / 15 && at + i < b.length; i++) {
            float t = i / (float) SR;
            b[at + i] += sin(f * t) * (float) Math.exp(-t * decay) * vol;
        }
    }

    private static void thump(float[] b, int at, double f, float vol) {
        for (int i = 0; i < SR / 4 && at + i < b.length; i++) {
            float t = i / (float) SR;
            b[at + i] += sin(f * t * (1 - t)) * (float) Math.exp(-t * 18) * vol;
        }
    }

    // ================================================================== effects

    public static short[] sound(int id) {
        Random r = new Random(id * 7 + 1);
        float[] b;
        switch (id) {
            case S_MERGE: {
                b = new float[(int) (SR * 0.3f)];
                double ph = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    double f = 300 + 700 * Math.pow(t / 0.3, 0.6) + 40 * Math.sin(t * 90);
                    ph += f / SR;
                    b[i] = sin(ph) * (float) Math.exp(-t * 9) * 0.6f;
                }
                break;
            }
            case S_PICKUP: case S_TAP: {
                b = new float[(int) (SR * 0.25f)];
                double ph = 0;
                double base = id == S_TAP ? 700 : 1100;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    ph += (base + 900 * Math.exp(-t * 40)) / SR;
                    b[i] = sin(ph) * (float) Math.exp(-t * 22) * 0.55f;
                }
                break;
            }
            case S_SPLIT: case S_WIPED: case S_BUMP: {
                float dur = id == S_WIPED ? 0.6f : (id == S_SPLIT ? 0.35f : 0.08f);
                b = new float[(int) (SR * dur)];
                float lp = 0;
                double ph = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * (id == S_BUMP ? 0.2f : 0.35f);
                    ph += (id == S_WIPED ? 120 : 500) * (1 - t / dur * 0.6f) / SR;
                    b[i] = (lp * 0.7f + sin(ph) * 0.4f) * (float) Math.exp(-t * (id == S_BUMP ? 50 : 7));
                }
                break;
            }
            case S_DUST: {
                b = new float[(int) (SR * 0.4f)];
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    b[i] = (r.nextFloat() < 0.3f ? (r.nextFloat() * 2 - 1) : 0) * (float) Math.exp(-t * 8) * 0.7f;
                }
                lowpass(b, 0.4f);
                break;
            }
            case S_EVAP: {
                b = new float[SR];
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.5f;
                    b[i] = (n - lp) * Math.min(1, t * 20) * (1 - t) * 0.5f;
                }
                break;
            }
            case S_WIN: case S_REUNION: {
                int[] notes = id == S_WIN ? new int[]{72, 76, 79, 84} : new int[]{72, 79, 76, 84, 88};
                b = new float[(int) (SR * 2.2f)];
                for (int k = 0; k < notes.length; k++) bell(b, (int) (k * 0.12f * SR), midi(notes[k]), 0.25f);
                break;
            }
            case S_PAD: {
                b = new float[(int) (SR * 0.2f)];
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    b[i] = (sin(180.0 * t) * 0.6f + sin(2400.0 * t) * 0.2f * (float) Math.exp(-t * 80)) * (float) Math.exp(-t * 18);
                }
                break;
            }
            case S_GATE: case S_WIPER: {
                float dur = id == S_GATE ? 0.5f : 0.7f;
                b = new float[(int) (SR * dur)];
                float lp = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * (id == S_GATE ? 0.3f : 0.08f);
                    float env = (float) Math.sin(Math.PI * t / dur);
                    b[i] = lp * env * (id == S_GATE ? 0.6f : 1.2f) + (id == S_GATE ? sin(900.0 * t) * 0.1f * env : 0);
                }
                if (id == S_GATE) click(b, b.length - SR / 10, 1800, 0.4f, 90);
                break;
            }
            case S_FOG: { // a fingertip squeaking on glass
                b = new float[(int) (SR * 0.9f)];
                double ph = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    double f = 1700 + 500 * Math.sin(t * 7) + 60 * Math.sin(t * 160);
                    ph += f / SR;
                    float env = (float) Math.sin(Math.PI * t / 0.9) * (0.6f + 0.4f * (float) Math.sin(t * 23));
                    b[i] = (sin(ph) + 0.3f * sin(ph * 2)) * env * 0.12f;
                }
                break;
            }
            case S_JOLT: {
                b = new float[SR / 4];
                thump(b, 0, 60, 0.9f);
                break;
            }
            case S_THUNDER: {
                b = new float[SR * 4];
                float lp = 0, lp2 = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) SR;
                    float n = r.nextFloat() * 2 - 1;
                    lp += (n - lp) * 0.04f;
                    lp2 += (n - lp2) * 0.4f;
                    float env = (t < 0.05f ? t / 0.05f : (float) Math.exp(-(t - 0.05f) * 1.1f)) * (0.7f + 0.3f * (float) Math.sin(t * 9));
                    b[i] = (lp * 3f + (t < 0.3f ? lp2 * 0.5f : 0)) * env;
                }
                break;
            }
            case S_SHUTTER: {
                b = new float[SR / 5];
                click(b, 0, 3000, 0.6f, 120);
                click(b, SR / 12, 2200, 0.5f, 140);
                break;
            }
            default:
                b = new float[100];
        }
        return toPcm(b, 0.9f);
    }

    private static void bell(float[] b, int at, double f, float vol) {
        float[] ratios = {1f, 2.0f, 2.76f, 5.4f};
        float[] amps = {1f, 0.5f, 0.3f, 0.15f};
        for (int k = 0; k < ratios.length; k++) {
            double ff = f * ratios[k];
            for (int i = 0; at + i < b.length; i++) {
                float t = i / (float) SR;
                float env = (float) Math.exp(-t * (2.2f + k * 1.5f));
                if (env < 0.001f) break;
                b[at + i] += sin(ff * t) * env * amps[k] * vol;
            }
        }
    }

    // ================================================================== dsp

    static void lowpass(float[] b, float a) {
        float y = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int i = 0; i < b.length; i++) {
                y += (b[i] - y) * a;
                if (pass == 1) b[i] = y;
            }
    }

    static void bandpass(float[] b, float hi, float lo) {
        float y1 = 0, y2 = 0;
        for (int i = 0; i < b.length; i++) {
            y1 += (b[i] - y1) * hi;
            y2 += (y1 - y2) * lo;
            b[i] = y1 - y2;
        }
    }

    /** Schroeder reverb run twice over the loop so the tail wraps around seamlessly */
    static float[] reverb(float[] in, float fb) {
        int[] comb = {557, 593, 641, 677};
        int[] ap = {277, 211};
        float[][] cb = new float[comb.length][];
        for (int k = 0; k < comb.length; k++) cb[k] = new float[comb[k]];
        int[] ci = new int[comb.length];
        float[] cl = new float[comb.length];
        float[][] ab = {new float[ap[0]], new float[ap[1]]};
        int[] ai = new int[2];
        float[] out = new float[in.length];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < in.length; i++) {
                float x = in[i] * 0.25f, s = 0;
                for (int k = 0; k < comb.length; k++) {
                    float y = cb[k][ci[k]];
                    cl[k] = y * 0.7f + cl[k] * 0.3f;
                    cb[k][ci[k]] = x + cl[k] * fb;
                    ci[k] = (ci[k] + 1) % comb[k];
                    s += y;
                }
                for (int k = 0; k < 2; k++) {
                    float bv = ab[k][ai[k]];
                    float y = -s + bv;
                    ab[k][ai[k]] = s + bv * 0.5f;
                    ai[k] = (ai[k] + 1) % ap[k];
                    s = y;
                }
                if (pass == 1) out[i] = s;
            }
        }
        return out;
    }

    private static short[] loopCrossfade(float[] b, int len, int fade, float peak) {
        float[] out = new float[len];
        System.arraycopy(b, 0, out, 0, len);
        for (int i = 0; i < fade; i++) {
            float k = i / (float) fade;
            out[i] = b[len + i] * (1 - k) + b[i] * k;
        }
        return toPcm(out, peak);
    }

    static short[] toPcm(float[] b, float peak) {
        float max = 1e-6f;
        for (float v : b) max = Math.max(max, Math.abs(v));
        float g = peak / max * 32767f;
        short[] s = new short[b.length];
        for (int i = 0; i < b.length; i++) s[i] = (short) Math.max(-32768, Math.min(32767, b[i] * g));
        return s;
    }

    private Synth() {}
}
