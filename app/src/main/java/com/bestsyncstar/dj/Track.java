package com.bestsyncstar.dj;

import android.content.Context;
import android.database.Cursor;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.channels.FileChannel;

/** Egy dekódolt zeneszám: 44,1 kHz sztereó PCM, memóriába leképezett ideiglenes fájlban. */
final class Track {
    final String title;
    final ShortBuffer pcm;
    final int frames;
    final double bpm, offset;
    final float[] wave;

    private Track(String title, ShortBuffer pcm, float[] wave, Dsp.Beat beat) {
        this.title = title;
        this.pcm = pcm;
        this.frames = pcm.limit() / 2;
        this.wave = wave;
        this.bpm = beat.bpm;
        this.offset = beat.offset;
    }

    double beatFrames() { return Dsp.RATE * 60.0 / bpm; }

    static Track load(Context ctx, Uri uri) throws IOException {
        File file = File.createTempFile("deck", ".pcm", ctx.getCacheDir());
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(ctx, uri, null);
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount() && fmt == null; i++) {
                MediaFormat f = ex.getTrackFormat(i);
                if (f.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                    ex.selectTrack(i);
                    fmt = f;
                }
            }
            if (fmt == null) throw new IOException("Nincs hangsáv");
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();

            int rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean floats = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            double srcPos = 0;
            float prevL = 0, prevR = 0;
            long written = 0;

            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file), 1 << 16)) {
                while (!outDone) {
                    if (!inDone) {
                        int in = codec.dequeueInputBuffer(5000);
                        if (in >= 0) {
                            int size = ex.readSampleData(codec.getInputBuffer(in), 0);
                            if (size < 0) {
                                codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                inDone = true;
                            } else {
                                codec.queueInputBuffer(in, 0, size, ex.getSampleTime(), 0);
                                ex.advance();
                            }
                        }
                    }
                    int idx = codec.dequeueOutputBuffer(info, 5000);
                    if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        MediaFormat o = codec.getOutputFormat();
                        rate = o.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        channels = o.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        floats = o.containsKey(MediaFormat.KEY_PCM_ENCODING)
                                && o.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                    } else if (idx >= 0) {
                        ByteBuffer b = codec.getOutputBuffer(idx);
                        b.order(ByteOrder.nativeOrder());
                        int base = info.offset;
                        int n = info.size / ((floats ? 4 : 2) * channels);
                        int right = channels > 1 ? 1 : 0;
                        double step = (double) rate / Dsp.RATE;
                        ByteBuffer res = ByteBuffer.allocate((int) (n / step + 4) * 4).order(ByteOrder.LITTLE_ENDIAN);
                        // lineáris átmintavételezés; a -1. index az előző blokk utolsó mintája
                        while (srcPos < n - 1) {
                            int i = (int) Math.floor(srcPos);
                            float fr = (float) (srcPos - i);
                            float l0 = i < 0 ? prevL : sample(b, base, i, 0, channels, floats);
                            float r0 = i < 0 ? prevR : sample(b, base, i, right, channels, floats);
                            float l1 = sample(b, base, i + 1, 0, channels, floats);
                            float r1 = sample(b, base, i + 1, right, channels, floats);
                            res.putShort(toShort(l0 + (l1 - l0) * fr));
                            res.putShort(toShort(r0 + (r1 - r0) * fr));
                            srcPos += step;
                        }
                        if (n > 0) {
                            prevL = sample(b, base, n - 1, 0, channels, floats);
                            prevR = sample(b, base, n - 1, right, channels, floats);
                            srcPos -= n;
                        }
                        out.write(res.array(), 0, res.position());
                        written += res.position();
                        codec.releaseOutputBuffer(idx, false);
                        if (written > 20L * 60 * Dsp.RATE * 4) throw new IOException("Túl hosszú (max. 20 perc)");
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                    }
                }
            }
            if (written < Dsp.RATE * 4) throw new IOException("Üres vagy túl rövid fájl");

            ShortBuffer pcm;
            try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                pcm = raf.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, written)
                        .order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            }
            int hops = (int) (written / 4 / Dsp.HOP);
            float[] energy = new float[hops], wave = new float[hops];
            float low = 0;
            for (int h = 0; h < hops; h++) {
                float e = 0, peak = 0;
                for (int i = 0; i < Dsp.HOP; i++) {
                    int p = (h * Dsp.HOP + i) * 2;
                    float s = (pcm.get(p) + pcm.get(p + 1)) / 65536f;
                    low += 0.03f * (s - low);
                    e += low * low;
                    peak = Math.max(peak, Math.abs(s));
                }
                energy[h] = (float) Math.sqrt(e / Dsp.HOP);
                wave[h] = peak;
            }
            return new Track(name(ctx, uri), pcm, wave, Dsp.analyzeBeat(energy));
        } catch (RuntimeException e) {
            throw new IOException("Nem sikerült dekódolni", e);
        } finally {
            if (codec != null) codec.release();
            ex.release();
            // a leképezés törlés után is érvényes marad
            file.delete();
        }
    }

    private static float sample(ByteBuffer b, int base, int frame, int ch, int channels, boolean floats) {
        int i = frame * channels + ch;
        return floats ? b.getFloat(base + i * 4) : b.getShort(base + i * 2) / 32768f;
    }

    private static short toShort(float v) {
        return (short) Math.max(-32768, Math.min(32767, Math.round(v * 32767)));
    }

    private static String name(Context ctx, Uri uri) {
        try (Cursor c = ctx.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                int dot = n.lastIndexOf('.');
                return dot > 0 ? n.substring(0, dot) : n;
            }
        } catch (RuntimeException ignored) {
            // a név nem kötelező
        }
        return "Zeneszám";
    }
}
