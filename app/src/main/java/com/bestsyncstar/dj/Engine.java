package com.bestsyncstar.dj;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** A két deck keverése egyetlen kimenetre; a felvétel ugyanezt a jelet kapja. */
final class Engine implements Runnable {
    final Deck[] decks = {new Deck(), new Deck()};
    volatile float crossfader = 0.5f;
    private volatile boolean running;
    private volatile Recorder recorder;
    private Thread thread;

    void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "mixer");
        thread.start();
    }

    void stop() {
        running = false;
        try {
            if (thread != null) thread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void setRecorder(Recorder r) { recorder = r; }

    /** A follower deck tempóját és ütemét a másikhoz igazítja. */
    boolean sync(int follower) {
        Deck f = decks[follower], m = decks[1 - follower];
        Track mt, ft;
        double mPos, mRate;
        synchronized (m) {
            mt = m.track;
            mPos = m.pos;
            mRate = m.rate;
        }
        synchronized (f) {
            ft = f.track;
            if (mt == null || ft == null) return false;
            f.rate = Dsp.syncRate(mt.bpm, mRate, ft.bpm);
            f.seek(Dsp.alignPhase(mPos, mt.offset, mt.beatFrames(), f.pos, ft.offset, ft.beatFrames()));
        }
        return true;
    }

    @Override
    public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
        int frames = 512;
        int min = AudioTrack.getMinBufferSize(Dsp.RATE, AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack out = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(Dsp.RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(Math.max(min, frames * 8))
                .build();
        float[] mix = new float[frames * 2];
        short[] pcm = new short[frames * 2];
        out.play();
        while (running) {
            java.util.Arrays.fill(mix, 0);
            float x = crossfader;
            // középen mindkét deck teljes hangerővel szól
            decks[0].render(mix, frames, Math.min(1, 2 * (1 - x)));
            decks[1].render(mix, frames, Math.min(1, 2 * x));
            for (int i = 0; i < mix.length; i++) pcm[i] = (short) (Dsp.softClip(mix[i] * 0.85f) * 32767);
            out.write(pcm, 0, pcm.length);
            Recorder r = recorder;
            if (r != null) r.offer(pcm);
        }
        out.release();
    }
}
