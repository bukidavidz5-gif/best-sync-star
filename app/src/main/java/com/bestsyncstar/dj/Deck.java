package com.bestsyncstar.dj;

/** Egy lejátszó. Minden módosítás és a render() is a deck zárja alatt fut. */
final class Deck {
    volatile Track track;
    double pos;
    double rate = 1;
    boolean playing;
    /** Húzás közben a korong vezérli a pozíciót. */
    boolean scratching;
    float volume = 1;
    final double[] cues = {-1, -1, -1};
    int loopBeats;
    private double loopStart, loopEnd;

    private final Dsp.Biquad low = new Dsp.Biquad(), mid = new Dsp.Biquad(), high = new Dsp.Biquad();
    private final Dsp.Biquad filter = new Dsp.Biquad();
    private float filterAmount;
    float echo;
    private final float[] echoBuf = new float[Dsp.RATE * 4];
    private int echoPos;

    synchronized void load(Track t) {
        track = t;
        pos = 0;
        rate = 1;
        playing = false;
        loopBeats = 0;
        java.util.Arrays.fill(cues, -1);
        java.util.Arrays.fill(echoBuf, 0);
    }

    synchronized void togglePlay() {
        if (track == null) return;
        playing = !playing;
        if (playing && pos >= track.frames - 2) pos = 0;
    }

    synchronized void seek(double frame) {
        if (track == null) return;
        pos = Math.max(0, Math.min(track.frames - 2, frame));
        if (loopBeats > 0 && (pos < loopStart || pos >= loopEnd)) loopBeats = 0;
    }

    /** Legközelebbi ütés. */
    private double snap(double frame) {
        double b = track.beatFrames();
        return Math.max(0, track.offset + Math.round((frame - track.offset) / b) * b);
    }

    synchronized void cue(int i) {
        if (track == null) return;
        if (cues[i] < 0) cues[i] = snap(pos);
        else seek(cues[i]);
    }

    synchronized void clearCue(int i) { cues[i] = -1; }

    synchronized void loop(int beats) {
        if (track == null) return;
        if (loopBeats == beats) {
            loopBeats = 0;
            return;
        }
        if (loopBeats == 0) loopStart = snap(pos);
        loopBeats = beats;
        loopEnd = loopStart + beats * track.beatFrames();
        if (pos >= loopEnd) pos = loopStart;
    }

    /** v: -1..1, 0 = semleges. */
    synchronized void eq(int band, float v) {
        double db = v < 0 ? v * 26 : v * 6;
        if (band == 0) low.lowShelf(220, db);
        else if (band == 1) mid.peak(1000, 0.7, db);
        else high.highShelf(4000, db);
    }

    /** Negatív: aluláteresztő, pozitív: felüláteresztő. */
    synchronized void filter(float v) {
        filterAmount = Math.abs(v) < 0.05f ? 0 : v;
        if (filterAmount < 0) filter.pass(18000 * Math.pow(200.0 / 18000, -v), true);
        else if (filterAmount > 0) filter.pass(30 * Math.pow(6000.0 / 30, v), false);
    }

    /** Hozzáadja a deck hangját a sztereó kimenethez. */
    synchronized void render(float[] out, int frames, float gain) {
        Track t = track;
        int delay = t == null ? Dsp.RATE / 2
                : (int) Math.min(echoBuf.length / 2 - 1, t.beatFrames() / rate * 0.75);
        for (int i = 0; i < frames; i++) {
            float l = 0, r = 0;
            if (t != null && playing && !scratching) {
                int p = (int) pos;
                float fr = (float) (pos - p);
                l = (t.pcm.get(p * 2) * (1 - fr) + t.pcm.get(p * 2 + 2) * fr) / 32768f;
                r = (t.pcm.get(p * 2 + 1) * (1 - fr) + t.pcm.get(p * 2 + 3) * fr) / 32768f;
                pos += rate;
                if (loopBeats > 0 && pos >= loopEnd && loopEnd < t.frames - 2) pos -= loopEnd - loopStart;
                if (pos >= t.frames - 2) {
                    pos = t.frames - 2;
                    playing = false;
                }
            }
            l = high.run(mid.run(low.run(l, 0), 0), 0);
            r = high.run(mid.run(low.run(r, 1), 1), 1);
            if (filterAmount != 0) {
                l = filter.run(l, 0);
                r = filter.run(r, 1);
            }
            int read = (echoPos - delay * 2 + echoBuf.length) % echoBuf.length;
            float el = echoBuf[read], er = echoBuf[read + 1];
            echoBuf[echoPos] = l * echo + el * 0.5f;
            echoBuf[echoPos + 1] = r * echo + er * 0.5f;
            echoPos = (echoPos + 2) % echoBuf.length;
            out[i * 2] += (l + el) * gain * volume;
            out[i * 2 + 1] += (r + er) * gain * volume;
        }
    }
}
