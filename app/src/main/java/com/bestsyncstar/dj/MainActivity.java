
package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.MediaExtractor;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.media.audiofx.Equalizer;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import android.content.res.ColorStateList;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;

    TextView statusA, statusB, masterStatus;
    TextView bpmTextA, bpmTextB;

    SeekBar crossfader, volumeA, volumeB;
    SeekBar bpmSeekA, bpmSeekB;

    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];

    WaveformView waveformA, waveformB;

    int bpmA = 120;
    int bpmB = 120;

    float syncSpeed = 1f;
    boolean syncActive = false;
    boolean masterIsA = true;

    int[] cueA = {-1, -1, -1};
    int[] cueB = {-1, -1, -1};

    boolean loopA = false;
    boolean loopB = false;

    int loopStartA = 0;
    int loopStartB = 0;

    int loopLengthA = 0;
    int loopLengthB = 0;

    final Handler handler = new Handler();

    final int RED = Color.rgb(255, 55, 75);
    final int BLUE = Color.rgb(45, 175, 255);
    final int WHITE = Color.WHITE;
    final int BLACK = Color.rgb(7, 9, 13);
    final int PANEL = Color.rgb(19, 23, 30);
    final int GREY = Color.rgb(135, 145, 160);

    Runnable updateRunnable;

    interface OnJogSeekListener {
        int getCurrentPosition();
        int getDuration();
        void onSeek(int position);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setRequestedOrientation(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        );

        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );

        buildInterface();
        startDisplayUpdates();
    }

    GradientDrawable background(int color, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(12);
        d.setStroke(1, edge);
        return d;
    }

    TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    Button button(String value, int edge) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextColor(WHITE);
        b.setTextSize(10);
        b.setAllCaps(false);
        b.setPadding(2, 0, 2, 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackground(background(PANEL, edge));
        return b;
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    void buildInterface() {

        LinearLayout root = vertical();
        root.setPadding(5, 4, 5, 4);
        root.setBackgroundColor(BLACK);

        // FELSŐ FEJLÉC

        LinearLayout header = horizontal();
        header.setBackground(background(
            Color.rgb(15, 19, 26), RED
        ));

        TextView logo = text(
            "BEST SYNC STAR", 17, WHITE
        );

        header.addView(
            logo,
            new LinearLayout.LayoutParams(0, 30, 1)
        );

        header.addView(
            text("DUAL DJ SYSTEM", 10, GREY),
            new LinearLayout.LayoutParams(0, 30, 1)
        );

        header.addView(
            text("PRO MIXER", 11, RED),
            new LinearLayout.LayoutParams(0, 30, 1)
        );

        root.addView(header);

        // KÉT WAVEFORM

        LinearLayout waves = vertical();
        waves.setPadding(3, 3, 3, 3);
        waves.setBackground(background(
            Color.rgb(10, 13, 19), GREY
        ));

        waveformA = new WaveformView(this, RED);
        waveformB = new WaveformView(this, BLUE);

        waves.addView(
            waveformA,
            new LinearLayout.LayoutParams(-1, 39)
        );

        waves.addView(
            waveformB,
            new LinearLayout.LayoutParams(-1, 39)
        );

        root.addView(
            waves,
            new LinearLayout.LayoutParams(-1, 84)
        );

        // ALSÓ DJ FELÜLET

        LinearLayout decks = horizontal();

        decks.addView(
            createDeck("DECK A", RED, true),
            new LinearLayout.LayoutParams(0, -1, 1.2f)
        );

        decks.addView(
            createMixer(),
            new LinearLayout.LayoutParams(0, -1, 0.8f)
        );

        decks.addView(
            createDeck("DECK B", BLUE, false),
            new LinearLayout.LayoutParams(0, -1, 1.2f)
        );

        root.addView(
            decks,
            new LinearLayout.LayoutParams(0, 0, 1)
        );

        setContentView(root);
    }

    LinearLayout createDeck(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();
        panel.setPadding(4, 3, 4, 3);
        panel.setBackground(background(PANEL, color));

        TextView title = text(name, 16, color);

        panel.addView(
            title,
            new LinearLayout.LayoutParams(-1, 23)
        );

        LinearLayout top = horizontal();

        // JOG WHEEL

        JogWheelView wheel = new JogWheelView(this, color);

        wheel.setOnJogSeekListener(
            new OnJogSeekListener() {

                public int getCurrentPosition() {
                    try {
                        MediaPlayer mp =
                            first ? playerA : playerB;

                        if (mp != null)
                            return mp.getCurrentPosition();

                    } catch (Exception ignored) {}

                    return 0;
                }

                public int getDuration() {
                    try {
                        MediaPlayer mp =
                            first ? playerA : playerB;

                        if (mp != null)
                            return mp.getDuration();

                    } catch (Exception ignored) {}

                    return 0;
                }

                public void onSeek(int position) {
                    try {
                        MediaPlayer mp =
                            first ? playerA : playerB;

                        if (mp != null)
                            mp.seekTo(position);

                    } catch (Exception ignored) {}
                }
            }
        );

        top.addView(
            wheel,
            new LinearLayout.LayoutParams(95, 92)
        );

        // DECK VEZÉRLŐK

        LinearLayout controls = vertical();
        controls.setPadding(3, 0, 3, 0);

        Button load = button("LOAD MUSIC", color);
        Button play = button("PLAY / PAUSE", color);

        controls.addView(
            load,
            new LinearLayout.LayoutParams(-1, 32)
        );

        controls.addView(
            play,
            new LinearLayout.LayoutParams(-1, 32)
        );

        TextView bpmText = text("120 BPM", 17, color);

        if (first) bpmTextA = bpmText;
        else bpmTextB = bpmText;

        controls.addView(
            bpmText,
            new LinearLayout.LayoutParams(-1, 23)
        );

        SeekBar bpmSeek = new SeekBar(this);
        bpmSeek.setMax(120);
        bpmSeek.setProgress(60);
        bpmSeek.setProgressTintList(
            ColorStateList.valueOf(color)
        );

        controls.addView(
            bpmSeek,
            new LinearLayout.LayoutParams(-1, 25)
        );

        if (first) bpmSeekA = bpmSeek;
        else bpmSeekB = bpmSeek;

        bpmSeek.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar s, int p, boolean user) {

                    int value = 60 + p;

                    if (first) {
                        bpmA = value;
                        bpmTextA.setText(value + " BPM");
                    } else {
                        bpmB = value;
                        bpmTextB.setText(value + " BPM");
                    }
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            }
        );

        top.addView(
            controls,
            new LinearLayout.LayoutParams(0, -1, 1)
        );

        panel.addView(
            top,
            new LinearLayout.LayoutParams(-1, 94)
        );

        // ÁLLAPOT

        TextView status = text(
            "NO TRACK LOADED", 9, WHITE
        );

        if (first) statusA = status;
        else statusB = status;

        panel.addView(
            status,
            new LinearLayout.LayoutParams(-1, 18)
        );

        load.setOnClickListener(v -> chooseMusic(first));
        play.setOnClickListener(v -> togglePlayer(first));

        // HOT CUE

        LinearLayout cueRow = horizontal();

        for (int i = 0; i < 3; i++) {

            final int index = i;

            Button cue = button(
                "CUE " + (i + 1), color
            );

            cueRow.addView(
                cue,
                new LinearLayout.LayoutParams(0, 29, 1)
            );

            cue.setOnClickListener(v -> {
                handleCue(first, index);
            });
        }

        panel.addView(cueRow);

        // LOOP

        Button loopButton = button(
            "4 BEAT LOOP", color
        );

        panel.addView(
            loopButton,
            new LinearLayout.LayoutParams(-1, 29)
        );

        loopButton.setOnClickListener(v -> {
            toggleLoop(first);
            loopButton.setText(
                isLooping(first) ? "LOOP ACTIVE" : "4 BEAT LOOP"
            );
        });

        // EQ

        panel.addView(
            text("3 BAND EQUALIZER", 10, color)
        );

        panel.addView(createEQ(color, first));

        return panel;
    }

    LinearLayout createMixer() {

        LinearLayout mixer = vertical();
        mixer.setPadding(4, 3, 4, 3);
        mixer.setGravity(Gravity.CENTER);
        mixer.setBackground(background(
            Color.rgb(12, 16, 23), RED
        ));

        mixer.addView(text("MASTER", 17, WHITE));
        mixer.addView(text("MIXER", 15, RED));

        mixer.addView(text("CROSSFADER", 10, GREY));

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        crossfader.setProgressTintList(
            ColorStateList.valueOf(RED)
        );

        mixer.addView(
            crossfader,
            new LinearLayout.LayoutParams(-1, 28)
        );

        crossfader.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar s, int p, boolean user) {
                    updateMixer(p);
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            }
        );

        mixer.addView(text("A VOLUME", 9, RED));

        volumeA = new SeekBar(this);
        volumeA.setMax(100);
        volumeA.setProgress(100);
        volumeA.setProgressTintList(
            ColorStateList.valueOf(RED)
        );

        mixer.addView(volumeA);

        mixer.addView(text("B VOLUME", 9, BLUE));

        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
        volumeB.setProgressTintList(
            ColorStateList.valueOf(BLUE)
        );

        mixer.addView(volumeB);

        volumeA.setOnSeekBarChangeListener(volumeListener());
        volumeB.setOnSeekBarChangeListener(volumeListener());

        mixer.addView(text("BPM SYNC", 11, WHITE));

        Button syncA = button("SYNC A → B", RED);
        mixer.addView(
            syncA,
            new LinearLayout.LayoutParams(-1, 34)
        );
        syncA.setOnClickListener(v -> syncAToB());

        Button syncB = button("SYNC B → A", BLUE);
        mixer.addView(
            syncB,
            new LinearLayout.LayoutParams(-1, 34)
        );
        syncB.setOnClickListener(v -> syncBToA());

        Button reset = button("RESET SYNC", GREY);
        mixer.addView(
            reset,
            new LinearLayout.LayoutParams(-1, 30)
        );
        reset.setOnClickListener(v -> resetSync());

        masterStatus = text("READY", 10, WHITE);
        mixer.addView(masterStatus);

        mixer.addView(text(
            "BEST SYNC STAR", 9, RED
        ));

        return mixer;
    }

    LinearLayout createEQ(int color, boolean first) {

        LinearLayout panel = vertical();

        String[] labels = {"BASS", "MID", "TREBLE"};

        for (int i = 0; i < 3; i++) {

            LinearLayout row = horizontal();

            row.addView(
                text(labels[i], 8, color),
                new LinearLayout.LayoutParams(43, 22)
            );

            SeekBar seek = new SeekBar(this);
            seek.setMax(100);
            seek.setProgress(50);
            seek.setProgressTintList(
                ColorStateList.valueOf(color)
            );

            row.addView(
                seek,
                new LinearLayout.LayoutParams(0, 22, 1)
            );

            panel.addView(row);

            if (first) eqA[i] = seek;
            else eqB[i] = seek;

            seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    public void onProgressChanged(
                        SeekBar s, int p, boolean user) {
                        applyEQ(first);
                    }

                    public void onStartTrackingTouch(SeekBar s) {}
                    public void onStopTrackingTouch(SeekBar s) {}
                }
            );
        }

        return panel;
    }

    // ZENE BETÖLTÉSE

    void chooseMusic(boolean first) {

        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT
        );

        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivityForResult(intent, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null)
            return;

        Uri uri = data.getData();

        if (uri == null) return;

        boolean first = requestCode == 101;

        if (!first && requestCode != 102) return;

        try {

            releaseDeck(first);

            MediaPlayer mp = new MediaPlayer();

            mp.setDataSource(this, uri);

            TextView status = first ? statusA : statusB;

            status.setText("LOADING TRACK...");

            mp.setOnPreparedListener(p -> {

                if (first) playerA = p;
                else playerB = p;

                try {

                    Equalizer eq = new Equalizer(
                        0, p.getAudioSessionId()
                    );

                    eq.setEnabled(true);

                    if (first) equalizerA = eq;
                    else equalizerB = eq;

                    applyEQ(first);

                } catch (Exception e) {
                    Toast.makeText(this,
                        "EQ nem támogatott",
                        Toast.LENGTH_SHORT).show();
                }

                p.start();

                status.setText(first
                    ? "DECK A - PLAYING"
                    : "DECK B - PLAYING");

                updateMixer(crossfader.getProgress());

                masterStatus.setText("MUSIC PLAYING");

            });

            mp.setOnCompletionListener(p -> {
                status.setText("TRACK FINISHED");
            });

            mp.setOnErrorListener((p, what, extra) -> {
                status.setText("PLAYBACK ERROR");
                return true;
            });

            if (first) playerA = mp;
            else playerB = mp;

            mp.prepareAsync();

            // VALÓDI HANGMINTA ALAPÚ WAVEFORM ELŐÁLLÍTÁSA

            decodeWaveform(uri, first);

        } catch (Exception e) {

            Toast.makeText(this,
                "Nem sikerült betölteni a zenét",
                Toast.LENGTH_LONG).show();
        }
    }

    // HANGFÁJL DEKÓDOLÁSA WAVEFORMHOZ

    void decodeWaveform(Uri uri, boolean first) {

        new Thread(() -> {

            MediaExtractor extractor = null;
            MediaCodec codec = null;

            ArrayList<Float> peaks = new ArrayList<>();

            try {

                extractor = new MediaExtractor();
                extractor.setDataSource(this, uri, null);

                int audioTrack = -1;
                MediaFormat format = null;

                for (int i = 0; i < extractor.getTrackCount(); i++) {

                    MediaFormat f = extractor.getTrackFormat(i);

                    String mime = f.getString(
                        MediaFormat.KEY_MIME
                    );

                    if (mime != null && mime.startsWith("audio/")) {
                        audioTrack = i;
                        format = f;
                        break;
                    }
                }

                if (audioTrack < 0 || format == null)
                    throw new Exception("Nincs audio track");

                extractor.selectTrack(audioTrack);

                String mime = format.getString(
                    MediaFormat.KEY_MIME
                );

                codec = MediaCodec.createDecoderByType(mime);
                codec.configure(format, null, null, 0);
                codec.start();

                MediaCodec.BufferInfo info =
                    new MediaCodec.BufferInfo();

                boolean inputDone = false;
                boolean outputDone = false;

                float peak = 0;
                int sampleCount = 0;

                while (!outputDone) {

                    if (!inputDone) {

                        int inputIndex =
                            codec.dequeueInputBuffer(10000);

                        if (inputIndex >= 0) {

                            ByteBuffer input =
                                codec.getInputBuffer(inputIndex);

                            if (input != null) {

                                input.clear();

                                int size = extractor.readSampleData(
                                    input, 0
                                );

                                if (size < 0) {

                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        0,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    );

                                    inputDone = true;

                                } else {

                                    long time =
                                        extractor.getSampleTime();

                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        size,
                                        time,
                                        0
                                    );

                                    extractor.advance();
                                }
                            }
                        }
                    }

                    int outputIndex =
                        codec.dequeueOutputBuffer(info, 10000);

                    if (outputIndex >= 0) {

                        ByteBuffer output =
                            codec.getOutputBuffer(outputIndex);

                        if (output != null && info.size > 0) {

                            ByteBuffer data = output.duplicate();

                            data.position(info.offset);
                            data.limit(info.offset + info.size);
                            data.order(ByteOrder.nativeOrder());

                            while (data.remaining() >= 2) {

                                short sample = data.getShort();

                                float amplitude =
                                    Math.abs(sample / 32768f);

                                if (amplitude > peak)
                                    peak = amplitude;

                                sampleCount++;

                                if (sampleCount >= 1024) {

                                    peaks.add(peak);

                                    peak = 0;
                                    sampleCount = 0;
                                }
                            }
                        }

                        boolean eos =
                            (info.flags &
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;

                        codec.releaseOutputBuffer(outputIndex, false);

                        if (eos)
                            outputDone = true;
                    }
                }

                if (sampleCount > 0)
                    peaks.add(peak);

                // Legfeljebb 1000 hullámforma-pont

                int count = Math.min(1000, peaks.size());

                float[] result = new float[count];

                for (int i = 0; i < count; i++) {

                    int source = (int)(
                        i * peaks.size() / (float)count
                    );

                    result[i] = peaks.get(source);
                }

                runOnUiThread(() -> {

                    if (first) {
                        waveformA.setPeaks(result);
                    } else {
                        waveformB.setPeaks(result);
                    }
                });

            } catch (Exception e) {

                runOnUiThread(() ->
                    Toast.makeText(this,
                        "Waveform dekódolási hiba",
                        Toast.LENGTH_SHORT).show()
                );

            } finally {

                try {
                    if (codec != null) {
                        codec.stop();
                        codec.release();
                    }
                } catch (Exception ignored) {}

                try {
                    if (extractor != null)
                        extractor.release();
                } catch (Exception ignored) {}
            }

        }).start();
    }

    // FOLYAMATOS WAVEFORM POZÍCIÓ

    void startDisplayUpdates() {

        updateRunnable = new Runnable() {

            @Override
            public void run() {

                updateWavePosition(true);
                updateWavePosition(false);

                checkLoops();

                handler.postDelayed(this, 80);
            }
        };

        handler.post(updateRunnable);
    }

    void updateWavePosition(boolean first) {

        try {

            MediaPlayer mp = first ? playerA : playerB;
            WaveformView wave = first ? waveformA : waveformB;

            if (mp != null && wave != null) {

                int duration = mp.getDuration();

                if (duration > 0) {

                    float progress =
                        mp.getCurrentPosition() / (float)duration;

                    wave.setProgress(progress);
                }
            }

        } catch (Exception ignored) {}
    }

    // HOT CUE

    void handleCue(boolean first, int index) {

        try {

            MediaPlayer mp = first ? playerA : playerB;

            if (mp == null) {
                Toast.makeText(this,
                    "Előbb tölts be zenét!",
                    Toast.LENGTH_SHORT).show();
                return;
            }

            int[] cues = first ? cueA : cueB;

            if (cues[index] < 0) {

                cues[index] = mp.getCurrentPosition();

                Toast.makeText(this,
                    "HOT CUE " + (index + 1) + " MENTVE",
                    Toast.LENGTH_SHORT).show();

            } else {

                mp.seekTo(cues[index]);
            }

        } catch (Exception ignored) {}
    }

    // LOOP

    boolean isLooping(boolean first) {
        return first ? loopA : loopB;
    }

    void toggleLoop(boolean first) {

        try {

            MediaPlayer mp = first ? playerA : playerB;

            if (mp == null) return;

            if (first) {

                if (!loopA) {
                    loopStartA = mp.getCurrentPosition();
                    loopLengthA = (int)(240000f / bpmA);
                    loopA = true;
                } else {
                    loopA = false;
                }

            } else {

                if (!loopB) {
                    loopStartB = mp.getCurrentPosition();
                    loopLengthB = (int)(240000f / bpmB);
                    loopB = true;
                } else {
                    loopB = false;
                }
            }

        } catch (Exception ignored) {}
    }

    void checkLoops() {

        try {

            if (loopA && playerA != null) {

                if (playerA.getCurrentPosition() >=
                    loopStartA + loopLengthA) {

                    playerA.seekTo(loopStartA);
                }
            }

            if (loopB && playerB != null) {

                if (playerB.getCurrentPosition() >=
                    loopStartB + loopLengthB) {

                    playerB.seekTo(loopStartB);
                }
            }

        } catch (Exception ignored) {}
    }

    // BPM SYNC

    void syncAToB() {
        synchronizeDecks(true);
    }

    void syncBToA() {
        synchronizeDecks(false);
    }

    void synchronizeDecks(boolean masterA) {

        if (playerA == null || playerB == null) {
            Toast.makeText(this,
                "Mindkét Deckbe tölts be zenét!",
                Toast.LENGTH_LONG).show();
            return;
        }

        if (Build.VERSION.SDK_INT < 23) {
            Toast.makeText(this,
                "SYNC Android 6.0 vagy újabb rendszeren működik.",
                Toast.LENGTH_LONG).show();
            return;
        }

        try {

            MediaPlayer master = masterA ? playerA : playerB;
            MediaPlayer slave = masterA ? playerB : playerA;

            int masterBpm = masterA ? bpmA : bpmB;
            int slaveBpm = masterA ? bpmB : bpmA;

            float speed = masterBpm / (float)slaveBpm;

            speed = Math.max(0.5f, Math.min(2f, speed));

            int masterPosition = master.getCurrentPosition();
            int slavePosition = slave.getCurrentPosition();

            float masterBeatMs = 60000f / masterBpm;
            float slaveBeatMs = 60000f / slaveBpm;

            float masterPhase =
                (masterPosition % masterBeatMs) / masterBeatMs;

            float slavePhase =
                (slavePosition % slaveBeatMs) / slaveBeatMs;

            float phaseDifference =
                masterPhase - slavePhase;

            if (phaseDifference > 0.5f)
                phaseDifference -= 1f;

            if (phaseDifference < -0.5f)
                phaseDifference += 1f;

            int correction = Math.round(
                phaseDifference * slaveBeatMs
            );

            int newPosition = slavePosition + correction;

            newPosition = Math.max(
                0,
                Math.min(newPosition, slave.getDuration())
            );

            slave.seekTo(newPosition);

            PlaybackParams params = new PlaybackParams();
            params.setSpeed(speed);
            params.setPitch(1f);

            slave.setPlaybackParams(params);

            syncSpeed = speed;
            syncActive = true;
            masterIsA = masterA;

            masterStatus.setText(
                (masterA ? "MASTER A → B" : "MASTER B → A")
                + "\n"
                + String.format(Locale.US, "%.2f", speed)
                + "x"
            );

        } catch (Exception e) {

            masterStatus.setText("SYNC ERROR");

            Toast.makeText(this,
                "SYNC hiba: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    void resetSync() {

        try {

            if (Build.VERSION.SDK_INT >= 23) {

                if (playerA != null) {
                    PlaybackParams p = new PlaybackParams();
                    p.setSpeed(1f);
                    p.setPitch(1f);
                    playerA.setPlaybackParams(p);
                }

                if (playerB != null) {
                    PlaybackParams p = new PlaybackParams();
                    p.setSpeed(1f);
                    p.setPitch(1f);
                    playerB.setPlaybackParams(p);
                }
            }

            syncSpeed = 1f;
            syncActive = false;

            masterStatus.setText("SYNC OFF");

        } catch (Exception e) {
            masterStatus.setText("RESET ERROR");
        }
    }

    // HANGERŐ

    SeekBar.OnSeekBarChangeListener volumeListener() {

        return new SeekBar.OnSeekBarChangeListener() {

            public void onProgressChanged(
                SeekBar s, int p, boolean user) {

                if (crossfader != null)
                    updateMixer(crossfader.getProgress());
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    void updateMixer(int progress) {

        if (volumeA == null || volumeB == null) return;

        float a = (100 - progress) / 100f;
        float b = progress / 100f;

        float va = volumeA.getProgress() / 100f;
        float vb = volumeB.getProgress() / 100f;

        try {

            if (playerA != null)
                playerA.setVolume(a * va, a * va);

            if (playerB != null)
                playerB.setVolume(b * vb, b * vb);

        } catch (Exception ignored) {}
    }

    // EQUALIZER

    void applyEQ(boolean first) {

        Equalizer eq = first ? equalizerA : equalizerB;
        SeekBar[] controls = first ? eqA : eqB;

        if (eq == null) return;

        try {

            short bands = eq.getNumberOfBands();
            short[] range = eq.getBandLevelRange();

            int min = range[0];
            int max = range[1];

            for (short i = 0; i < bands; i++) {

                int frequency = eq.getCenterFreq(i);
                int type;

                if (frequency <= 250000)
                    type = 0;
                else if (frequency <= 4000000)
                    type = 1;
                else
                    type = 2;

                int progress = controls[type].getProgress();

                int level = (int)(
                    min + (max - min) * progress / 100f
                );

                eq.setBandLevel(i, (short)level);
            }

        } catch (Exception ignored) {}
    }

    // LEJÁTSZÁS

    void togglePlayer(boolean first) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) {
            Toast.makeText(this,
                "Először tölts be zenét!",
                Toast.LENGTH_SHORT).show();
            return;
        }

        try {

            if (mp.isPlaying())
                mp.pause();
            else
                mp.start();

            TextView status = first ? statusA : statusB;

            status.setText(mp.isPlaying()
                ? "PLAYING"
                : "PAUSED");

            updateMixer(crossfader.getProgress());

        } catch (Exception e) {

            Toast.makeText(this,
                "Lejátszási hiba",
                Toast.LENGTH_SHORT).show();
        }
    }

    // DECK FELSZABADÍTÁS

    void releaseDeck(boolean first) {

        try {

            if (first) {

                if (equalizerA != null) {
                    equalizerA.release();
                    equalizerA = null;
                }

                if (playerA != null) {
                    playerA.release();
                    playerA = null;
                }

                cueA[0] = cueA[1] = cueA[2] = -1;
                loopA = false;

                if (waveformA != null)
                    waveformA.setPeaks(new float[0]);

            } else {

                if (equalizerB != null) {
                    equalizerB.release();
                    equalizerB = null;
                }

                if (playerB != null) {
                    playerB.release();
                    playerB = null;
                }

                cueB[0] = cueB[1] = cueB[2] = -1;
                loopB = false;

                if (waveformB != null)
                    waveformB.setPeaks(new float[0]);
            }

            syncActive = false;

            if (Build.VERSION.SDK_INT >= 23) {

                if (playerA != null) {
                    PlaybackParams p = new PlaybackParams();
                    p.setSpeed(1f);
                    playerA.setPlaybackParams(p);
                }

                if (playerB != null) {
                    PlaybackParams p = new PlaybackParams();
                    p.setSpeed(1f);
                    playerB.setPlaybackParams(p);
                }
            }

            syncSpeed = 1f;

        } catch (Exception ignored) {}
    }

    // WAVEFORM RAJZOLÓ

    class WaveformView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int color;
        float[] peaks = new float[0];
        float progress = 0;

        WaveformView(Activity context, int color) {
            super(context);
            this.color = color;
            setBackgroundColor(Color.rgb(8, 11, 17));
        }

        void setPeaks(float[] data) {
            peaks = data;
            invalidate();
        }

        void setProgress(float value) {
            progress = Math.max(0, Math.min(1, value));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float w = getWidth();
            float h = getHeight();
            float center = h / 2f;

            paint.setColor(Color.rgb(38, 44, 54));
            paint.setStrokeWidth(1);

            for (int i = 0; i < 8; i++) {
                float x = i * w / 8f;
                canvas.drawLine(x, 0, x, h, paint);
            }

            paint.setColor(Color.rgb(65, 72, 83));
            canvas.drawLine(0, center, w, center, paint);

            if (peaks.length > 0) {

                int count = peaks.length;

                float window = Math.max(1, w / 2f);

                float start = progress * count;

                for (int x = 0; x < (int)w; x += 2) {

                    float relative =
                        (x - w / 2f) / window;

                    int index = (int)(
                        start + relative * count / 2f
                    );

                    if (index < 0 || index >= count)
                        continue;

                    float amplitude = peaks[index];

                    float barHeight = Math.max(
                        2,
                        amplitude * (h * 0.85f)
                    );

                    paint.setColor(color);
                    paint.setStrokeWidth(1.7f);

                    canvas.drawLine(
                        x,
                        center - barHeight / 2f,
                        x,
                        center + barHeight / 2f,
                        paint
                    );
                }
            }

            // KÖZÉPSŐ LEJÁTSZÁSI JELÖLŐ

            paint.setColor(WHITE);
            paint.setStrokeWidth(2);

            canvas.drawLine(
                w / 2f, 0,
                w / 2f, h,
                paint
            );
        }
    }

    // JOG WHEEL

    class JogWheelView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int color;

        float rotation = 0;
        float lastAngle = 0;
        float totalDelta = 0;

        int startPosition = 0;

        boolean dragging = false;

        OnJogSeekListener listener;

        JogWheelView(Activity context, int color) {
            super(context);
            this.color = color;
            setFocusable(true);
        }

        void setOnJogSeekListener(OnJogSeekListener l) {
            listener = l;
        }

        float getAngle(float x, float y) {

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            return (float)Math.toDegrees(
                Math.atan2(y - cy, x - cx)
            );
        }

        float normalizeAngle(float angle) {

            while (angle > 180) angle -= 360;
            while (angle < -180) angle += 360;

            return angle;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {

            float angle = getAngle(
                event.getX(), event.getY()
            );

            switch (event.getAction()) {

                case MotionEvent.ACTION_DOWN:

                    dragging = true;
                    lastAngle = angle;
                    totalDelta = 0;

                    if (listener != null)
                        startPosition = listener.getCurrentPosition();

                    invalidate();
                    return true;

                case MotionEvent.ACTION_MOVE:

                    if (dragging) {

                        float delta = normalizeAngle(
                            angle - lastAngle
                        );

                        lastAngle = angle;
                        totalDelta += delta;
                        rotation += delta;

                        int offset = (int)(
                            totalDelta * 10000f / 360f
                        );

                        if (listener != null) {

                            int duration = listener.getDuration();

                            int position = startPosition + offset;

                            if (duration > 0) {

                                position = Math.max(
                                    0,
                                    Math.min(position, duration)
                                );

                                listener.onSeek(position);
                            }
                        }

                        invalidate();
                    }

                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:

                    dragging = false;
                    invalidate();
                    performClick();
                    return true;
            }

            return true;
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            float radius = Math.min(
                getWidth(), getHeight()
            ) / 2f - 4;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(5, 8, 13));

            canvas.drawCircle(cx, cy, radius, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(color);

            canvas.drawCircle(
                cx, cy, radius - 2, paint
            );

            paint.setColor(Color.rgb(85, 95, 110));
            paint.setStrokeWidth(2);

            canvas.drawCircle(
                cx, cy, radius * 0.82f, paint
            );

            canvas.save();
            canvas.rotate(rotation, cx, cy);

            for (int i = 0; i < 24; i++) {

                float angle = (float)(
                    Math.PI * 2 * i / 24
                );

                float inner = radius * 0.65f;
                float outer = radius * 0.80f;

                float x1 = cx +
                    (float)Math.cos(angle) * inner;

                float y1 = cy +
                    (float)Math.sin(angle) * inner;

                float x2 = cx +
                    (float)Math.cos(angle) * outer;

                float y2 = cy +
                    (float)Math.sin(angle) * outer;

                paint.setColor(
                    i % 3 == 0 ? color : GREY
                );

                paint.setStrokeWidth(
                    i % 3 == 0 ? 3 : 1
                );

                canvas.drawLine(x1, y1, x2, y2, paint);
            }

            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(25, 31, 41));

            canvas.drawCircle(
                cx, cy, radius * 0.55f, paint
            );

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(color);

            canvas.drawCircle(
                cx, cy, radius * 0.55f, paint
            );

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(11);

            canvas.drawText(
                "BEST", cx, cy - 3, paint
            );

            paint.setTextSize(8);

            canvas.drawText(
                dragging ? "SEARCH" : "JOG",
                cx, cy + 10, paint
            );
        }
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacksAndMessages(null);

        releaseDeck(true);
        releaseDeck(false);

        super.onDestroy();
    }
}
