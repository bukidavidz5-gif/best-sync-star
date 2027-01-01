package com.bestsyncstar.dj;

import android.content.ContentValues;
import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;

/** A kevert jelet AAC (.m4a) fájlba írja külön szálon. */
final class Recorder implements Runnable {
    private static final short[] END = new short[0];
    private final ArrayBlockingQueue<short[]> queue = new ArrayBlockingQueue<>(512);
    private final Context ctx;
    private final File file;
    private final Thread thread;
    private final MediaCodec codec;
    private final MediaMuxer muxer;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private volatile boolean failed;
    private int trackIndex = -1;
    private long frames;

    Recorder(Context ctx) throws IOException {
        this.ctx = ctx.getApplicationContext();
        String name = "BestSyncStar_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        file = new File(ctx.getExternalFilesDir("Mixek"), name + ".m4a");
        MediaFormat f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Dsp.RATE, 2);
        f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        f.setInteger(MediaFormat.KEY_BIT_RATE, 192000);
        f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        codec.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        codec.start();
        muxer = new MediaMuxer(file.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        thread = new Thread(this, "recorder");
        thread.start();
    }

    void offer(short[] pcm) {
        if (!failed) queue.offer(pcm.clone());
    }

    /** Lezárja a felvételt és elmenti a Zene mappába. Háttérszálon hívandó. */
    Uri finish() throws IOException, InterruptedException {
        if (failed) queue.clear();
        queue.put(END);
        thread.join();
        if (failed) throw new IOException("A kódolás nem sikerült");
        // Android 10 alatt a fájl az app saját mappájában marad
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null;
        ContentValues v = new ContentValues();
        v.put(MediaStore.Audio.Media.DISPLAY_NAME, file.getName());
        v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4");
        v.put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/BestSyncStar");
        Uri uri = ctx.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("Nem menthető");
        try (InputStream in = new FileInputStream(file);
             OutputStream out = ctx.getContentResolver().openOutputStream(uri)) {
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
        file.delete();
        return uri;
    }

    @Override
    public void run() {
        try {
            while (true) {
                short[] pcm = queue.take();
                int in;
                while ((in = codec.dequeueInputBuffer(10000)) < 0) drain(false);
                long time = frames * 1_000_000L / Dsp.RATE;
                if (pcm == END) {
                    codec.queueInputBuffer(in, 0, 0, time, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    drain(true);
                    break;
                }
                ByteBuffer b = codec.getInputBuffer(in);
                b.clear();
                b.order(ByteOrder.nativeOrder()).asShortBuffer().put(pcm);
                codec.queueInputBuffer(in, 0, pcm.length * 2, time, 0);
                frames += pcm.length / 2;
                drain(false);
            }
            muxer.stop();
        } catch (InterruptedException | RuntimeException e) {
            failed = true;
        } finally {
            codec.release();
            try {
                muxer.release();
            } catch (RuntimeException e) {
                failed = true;
            }
        }
    }

    private void drain(boolean toEnd) {
        while (true) {
            int i = codec.dequeueOutputBuffer(info, toEnd ? 10000 : 0);
            if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                trackIndex = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
            } else if (i >= 0) {
                if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    muxer.writeSampleData(trackIndex, codec.getOutputBuffer(i), info);
                }
                codec.releaseOutputBuffer(i, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
            } else if (!toEnd) {
                return;
            }
        }
    }
}
