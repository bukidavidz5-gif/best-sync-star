package com.bestsyncstar.dj;

/** Tiszta Java jelfeldolgozás (Android nélkül is tesztelhető). */
final class Dsp {
    static final int RATE = 44100;
    static final int HOP = 512;

    private Dsp() {}

    /** RBJ biquad, sztereó állapottal. */
    static final class Biquad {
        private float b0 = 1, b1, b2, a1, a2;
        private final float[] z1 = new float[2], z2 = new float[2];

        void lowShelf(double f, double db) { shelf(f, db, true); }
        void highShelf(double f, double db) { shelf(f, db, false); }

        private void shelf(double f, double db, boolean low) {
            double A = Math.pow(10, db / 40), w = 2 * Math.PI * f / RATE, c = Math.cos(w);
            double s = 2 * Math.sqrt(A) * Math.sin(w) / 2 * Math.sqrt(2), k = low ? 1 : -1;
            set(A * ((A + 1) - k * (A - 1) * c + s),
                k * 2 * A * ((A - 1) - k * (A + 1) * c),
                A * ((A + 1) - k * (A - 1) * c - s),
                (A + 1) + k * (A - 1) * c + s,
                k * -2 * ((A - 1) + k * (A + 1) * c),
                (A + 1) + k * (A - 1) * c - s);
        }

        void peak(double f, double q, double db) {
            double A = Math.pow(10, db / 40), w = 2 * Math.PI * f / RATE, c = Math.cos(w);
            double al = Math.sin(w) / (2 * q);
            set(1 + al * A, -2 * c, 1 - al * A, 1 + al / A, -2 * c, 1 - al / A);
        }

        void pass(double f, boolean low) {
            double w = 2 * Math.PI * f / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * 0.9);
            double k = low ? 1 - c : 1 + c;
            set(k / 2, low ? k : -k, k / 2, 1 + al, -2 * c, 1 - al);
        }

        private void set(double nb0, double nb1, double nb2, double a0, double na1, double na2) {
            b0 = (float) (nb0 / a0);
            b1 = (float) (nb1 / a0);
            b2 = (float) (nb2 / a0);
            a1 = (float) (na1 / a0);
            a2 = (float) (na2 / a0);
        }

        float run(float x, int ch) {
            float y = b0 * x + z1[ch];
            z1[ch] = b1 * x - a1 * y + z2[ch];
            z2[ch] = b2 * x - a2 * y;
            return y;
        }
    }

    static final class Beat {
        final double bpm;
        /** Az első ütés helye mintakeretben. */
        final double offset;
        Beat(double bpm, double offset) { this.bpm = bpm; this.offset = offset; }
    }

    /** Tempó és ütemfázis keresése a hangerő-felfutásokból (HOP méretű ablakok). */
    static Beat analyzeBeat(float[] energy) {
        int n = energy.length;
        if (n < 200) return new Beat(120, 0);
        float[] onset = new float[n];
        for (int i = 1; i < n; i++) onset[i] = Math.max(0, energy[i] - energy[i - 1]);
        double hopsPerSec = (double) RATE / HOP;
        final int bins = 48;
        double bestScore = -1, bestBpm = 120, bestPhase = 0;
        double[] h = new double[bins];
        // 88..176 BPM: egy oktáv, így nincs fél/dupla tempó közti bizonytalanság
        for (int step = 0; step < 1760; step++) {
            double bpm = 88 + step * 0.05;
            double period = hopsPerSec * 60 / bpm;
            java.util.Arrays.fill(h, 0);
            for (int i = 0; i < n; i++) {
                if (onset[i] == 0) continue;
                double x = (i / period) % 1.0 * bins;
                int b = (int) x;
                double fr = x - b;
                h[b] += onset[i] * (1 - fr);
                h[(b + 1) % bins] += onset[i] * fr;
            }
            for (int b = 0; b < bins; b++) {
                double v = h[(b + bins - 1) % bins] * 0.5 + h[b] + h[(b + 1) % bins] * 0.5;
                if (v > bestScore) {
                    bestScore = v;
                    bestBpm = bpm;
                    bestPhase = (double) b / bins * period;
                }
            }
        }
        return new Beat(Math.round(bestBpm * 20) / 20.0, bestPhase * HOP);
    }

    /** A követő deck sebessége, hogy a tempója a vezetőével egyezzen (fél/dupla tempót kezelve). */
    static double syncRate(double masterBpm, double masterRate, double followerBpm) {
        double r = masterBpm * masterRate / followerBpm;
        while (r > 1.5) r /= 2;
        while (r < 0.75) r *= 2;
        return r;
    }

    /** A követő legközelebbi olyan pozíciója, ahol az ütemfázisa a vezetőével egyezik. */
    static double alignPhase(double masterPos, double masterOffset, double masterPeriod,
                             double pos, double offset, double period) {
        double d = frac((masterPos - masterOffset) / masterPeriod) - frac((pos - offset) / period);
        if (d > 0.5) d -= 1;
        if (d < -0.5) d += 1;
        return pos + d * period;
    }

    static double frac(double v) { return v - Math.floor(v); }

    static float softClip(float x) {
        if (x > 1.5f) return 1;
        if (x < -1.5f) return -1;
        return x - (4f / 27f) * x * x * x;
    }
}
