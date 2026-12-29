package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.audiofx.Equalizer;
import android.media.MediaExtractor;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;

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

        LinearLayout header = horizontal();

        header.setBackground(background(
            Color.rgb(15, 19, 26), RED
        ));

        header.addView(
            text("BEST SYNC STAR", 17, WHITE),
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
            new LinearLayout.LayoutParams(-1, 0, 1)
        );

        setContentView(root);
    }

    LinearLayout createDeck(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();

        panel.setPadding(4, 3, 4, 3);
        panel.setBackground(background(PANEL, color));

        panel.addView(
            text(name, 16, color),
            new LinearLayout.LayoutParams(-1, 23)
        );

        LinearLayout top = horizontal();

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

                    if (syncActive)
                        synchronizeDecks(masterIsA);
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

            cue.setOnClickListener(v ->
                handleCue(first, index)
            );
        }

        panel.addView(cueRow);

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
                isLooping(first)
                    ? "LOOP ACTIVE"
                    : "4 BEAT LOOP"
            );
        });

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
        mixer.addView(volumeA);

        mixer.addView(text("B VOLUME", 9, BLUE));

        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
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

    // MUSIC LOADING

    void chooseMusic(boolean first) {

        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT
        );

        intent.setType("audio/*");

        intent.addCategory(Intent.CATEGORY_OPENABLE);

        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        );

        startActivityForResult(
            intent, first ? 101 : 102
        );
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data) {

        super.onActivityResult(
            requestCode, resultCode, data
        );

        if (resultCode != RESULT_OK || data == null)
            return;

        Uri uri = data.getData();

        if (uri == null) return;

        boolean first = requestCode == 101;

        if (!first && requestCode != 102)
            return;

        final TextView status = first ? statusA : statusB;

        try {

            releaseDeck(first);

            MediaPlayer mp = new MediaPlayer();

            mp.setDataSource(this, uri);

            status.setText("LOADING TRACK...");

            mp.setOnPreparedListener(p -> {

                if (first) {
                    playerA = p;
                    statusA.setText("DECK A - READY");
                } else {
                    playerB = p;
                    statusB.setText("DECK B - READY");
                }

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

                updateMixer(crossfader.getProgress());

                masterStatus.setText("MUSIC READY");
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

            decodeWaveform(uri, first);

        } catch (Exception e) {

            status.setText("LOAD ERROR");

            Toast.makeText(this,
                "Nem sikerült betölteni a zenét",
                Toast.LENGTH_LONG).show();
        }
    }

    // WAVEFORM DECODING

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
                                    long pts = extractor.getSampleTime();

                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        size,
                                        pts,
                                        0
                                    );

                                    extractor.advance();
                                }
                            }
                        }
                    }

                    int outIndex = codec.dequeueOutputBuffer(info, 10000);

                    if (outIndex >= 0) {

                        ByteBuffer output = codec.getOutputBuffer(outIndex);

                        if (output != null && info.size > 0) {

                            output.position(info.offset);
                            output.limit(info.offset + info.size);
                            output.order(ByteOrder.LITTLE_ENDIAN);

                            while (output.remaining() >= 2) {

                                short sample = output.getShort();
                                float amp = Math.abs(sample) / 32768f;

                                if (amp > peak) peak = amp;
                                sampleCount++;

                                if (sampleCount >= 2048) {
                                    peaks.add(peak);
                                    peak = 0;
                                    sampleCount = 0;
                                }
                            }
                        }

                        codec.releaseOutputBuffer(outIndex, false);

                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true;
                        }
                    }
                }

                if (sampleCount > 0) {
                    peaks.add(peak);
                }

                runOnUiThread(() -> {
                    WaveformView target = first ? waveformA : waveformB;
                    if (target != null) {
                        target.setPeaks(peaks);
                    }
                });

            } catch (Exception ignored) {

            } finally {

                try {
                    if (codec != null) {
                        codec.stop();
                        codec.release();
                    }
                } catch (Exception ignored) {}

                try {
                    if (extractor != null) {
                        extractor.release();
                    }
                } catch (Exception ignored) {}
            }
        }).start();
    }

    // PLAYBACK, CUE, LOOP, EQ, MIXER, SYNC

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
            } else {
                if (equalizerB != null) {
                    equalizerB.release();
                    equalizerB = null;
                }
                if (playerB != null) {
                    playerB.release();
                    playerB = null;
                }
            }
        } catch (Exception ignored) {}
    }

    void togglePlayer(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            TextView st = first ? statusA : statusB;
            if (mp == null) return;

            if (mp.isPlaying()) {
                mp.pause();
                st.setText(first ? "DECK A - PAUSED" : "DECK B - PAUSED");
            } else {
                mp.start();
                st.setText(first ? "DECK A - PLAYING" : "DECK B - PLAYING");
            }
        } catch (Exception ignored) {}
    }

    void handleCue(boolean first, int index) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp == null) return;

            int[] cues = first ? cueA : cueB;
            int pos = mp.getCurrentPosition();

            if (cues[index] < 0) {
                cues[index] = pos;
                Toast.makeText(
                    this,
                    "CUE " + (index + 1) + " SET",
                    Toast.LENGTH_SHORT
                ).show();
            } else {
                mp.seekTo(cues[index]);
            }
        } catch (Exception ignored) {}
    }

    void toggleLoop(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            int bpm = first ? bpmA : bpmB;
            int beatMs = Math.max(200, (60000 / Math.max(60, bpm)) * 4);

            if (first) {
                loopA = !loopA;
                if (loopA && mp != null) {
                    loopStartA = mp.getCurrentPosition();
                    loopLengthA = beatMs;
                }
            } else {
                loopB = !loopB;
                if (loopB && mp != null) {
                    loopStartB = mp.getCurrentPosition();
                    loopLengthB = beatMs;
                }
            }
        } catch (Exception ignored) {}
    }

    boolean isLooping(boolean first) {
        return first ? loopA : loopB;
    }

    void applyEQ(boolean first) {
        try {
            Equalizer eq = first ? equalizerA : equalizerB;
            SeekBar[] bars = first ? eqA : eqB;
            if (eq == null) return;

            short bands = eq.getNumberOfBands();
            short minLevel = eq.getBandLevelRange()[0];
            short maxLevel = eq.getBandLevelRange()[1];

            for (int i = 0; i < Math.min(3, bands); i++) {
                float norm = (bars[i] != null ? bars[i].getProgress() : 50) / 100f;
                short level = (short) (minLevel + norm * (maxLevel - minLevel));
                eq.setBandLevel((short) i, level);
            }
        } catch (Exception ignored) {}
    }

    void updateMixer(int faderPos) {
        try {
            float t = faderPos / 100f;
            float gainA = (float) Math.cos(t * Math.PI / 2.0);
            float gainB = (float) Math.sin(t * Math.PI / 2.0);

            float volA = (volumeA != null ? volumeA.getProgress() : 100) / 100f;
            float volB = (volumeB != null ? volumeB.getProgress() : 100) / 100f;

            if (playerA != null) {
                float finalA = Math.min(1f, gainA * volA);
                playerA.setVolume(finalA, finalA);
            }
            if (playerB != null) {
                float finalB = Math.min(1f, gainB * volB);
                playerB.setVolume(finalB, finalB);
            }
        } catch (Exception ignored) {}
    }

    SeekBar.OnSeekBarChangeListener volumeListener() {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (crossfader != null) {
                    updateMixer(crossfader.getProgress());
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    void syncAToB() {
        syncActive = true;
        masterIsA = true;
        synchronizeDecks(true);
        if (masterStatus != null) {
            masterStatus.setText("SYNC A → B (" + bpmA + " BPM)");
        }
    }

    void syncBToA() {
        syncActive = true;
        masterIsA = false;
        synchronizeDecks(false);
        if (masterStatus != null) {
            masterStatus.setText("SYNC B → A (" + bpmB + " BPM)");
        }
    }

    void resetSync() {
        syncActive = false;
        setPlaybackTempo(playerA, 1.0f);
        setPlaybackTempo(playerB, 1.0f);
        if (masterStatus != null) {
            masterStatus.setText("SYNC OFF");
        }
    }

    void synchronizeDecks(boolean aIsMaster) {
        if (aIsMaster) {
            bpmB = bpmA;
            if (bpmTextB != null) bpmTextB.setText(bpmB + " BPM");
            if (bpmSeekB != null) bpmSeekB.setProgress(Math.max(0, Math.min(120, bpmB - 60)));
            setPlaybackTempo(playerB, bpmB / 120f);
        } else {
            bpmA = bpmB;
            if (bpmTextA != null) bpmTextA.setText(bpmA + " BPM");
            if (bpmSeekA != null) bpmSeekA.setProgress(Math.max(0, Math.min(120, bpmA - 60)));
            setPlaybackTempo(playerA, bpmA / 120f);
        }
    }

    void setPlaybackTempo(MediaPlayer mp, float speed) {
        try {
            if (mp != null) {
                PlaybackParams params = mp.getPlaybackParams();
                params.setSpeed(Math.max(0.5f, Math.min(2.0f, speed)));
                mp.setPlaybackParams(params);
            }
        } catch (Exception ignored) {}
    }

    void startDisplayUpdates() {
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (playerA != null) {
                        if (loopA && loopLengthA > 0 && playerA.getCurrentPosition() >= loopStartA + loopLengthA) {
                            playerA.seekTo(loopStartA);
                        }
                        if (waveformA != null && playerA.getDuration() > 0) {
                            waveformA.setProgress((float) playerA.getCurrentPosition() / playerA.getDuration());
                        }
                    }
                    if (playerB != null) {
                        if (loopB && loopLengthB > 0 && playerB.getCurrentPosition() >= loopStartB + loopLengthB) {
                            playerB.seekTo(loopStartB);
                        }
                        if (waveformB != null && playerB.getDuration() > 0) {
                            waveformB.setProgress((float) playerB.getCurrentPosition() / playerB.getDuration());
                        }
                    }
                } catch (Exception ignored) {}
                handler.postDelayed(this, 50);
            }
        };
        handler.post(updateRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (updateRunnable != null) {
            handler.removeCallbacks(updateRunnable);
        }
        releaseDeck(true);
        releaseDeck(false);
    }

    // CUSTOM VIEWS

    static class WaveformView extends View {

        private final int color;
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ArrayList<Float> peaks = new ArrayList<>();
        private float progress = 0f;

        WaveformView(android.content.Context context, int color) {
            super(context);
            this.color = color;
            barPaint.setColor(color);
            barPaint.setStrokeWidth(2f);
            cursorPaint.setColor(Color.WHITE);
            cursorPaint.setStrokeWidth(3f);
        }

        void setPeaks(ArrayList<Float> newPeaks) {
            this.peaks = newPeaks != null ? newPeaks : new ArrayList<>();
            invalidate();
        }

        void setProgress(float progress) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float midY = h / 2f;
            if (!peaks.isEmpty()) {
                int count = peaks.size();
                for (int x = 0; x < w; x += 3) {
                    int idx = (int) ((x / (float) w) * count);
                    if (idx >= count) idx = count - 1;
                    float amp = peaks.get(idx);
                    float barH = Math.max(2f, amp * (h - 6));
                    canvas.drawLine(x, midY - barH / 2f, x, midY + barH / 2f, barPaint);
                }
            }

            float cx = progress * w;
            canvas.drawLine(cx, 0, cx, h, cursorPaint);
        }
    }

    static class JogWheelView extends View {

        private final int color;
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint innerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private OnJogSeekListener listener;
        private float lastX = 0f;
        private float lastY = 0f;
        private float angle = 0f;

        JogWheelView(android.content.Context context, int color) {
            super(context);
            this.color = color;

            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(5f);
            ringPaint.setColor(color);

            innerPaint.setStyle(Paint.Style.FILL);
            innerPaint.setColor(Color.rgb(25, 30, 40));

            tickPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStrokeWidth(3f);
            tickPaint.setColor(Color.WHITE);
        }

        void setOnJogSeekListener(OnJogSeekListener listener) {
            this.listener = listener;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w / 2f;
            float cy = h / 2f;
            float r = Math.min(cx, cy) - 6f;

            canvas.drawCircle(cx, cy, r, innerPaint);
            canvas.drawCircle(cx, cy, r, ringPaint);

            double rad = Math.toRadians(angle);
            float tx = cx + (float) (Math.cos(rad) * (r - 6f));
            float ty = cy + (float) (Math.sin(rad) * (r - 6f));
            canvas.drawLine(cx, cy, tx, ty, tickPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();

            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = x;
                lastY = y;
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = x - lastX;
                float dy = y - lastY;
                float delta = dx - dy;
                angle += delta * 2f;
                lastX = x;
                lastY = y;
                invalidate();

                if (listener != null) {
                    int dur = listener.getDuration();
                    int cur = listener.getCurrentPosition();
                    if (dur > 0) {
                        int nextPos = Math.max(0, Math.min(dur, cur + (int) (delta * 25)));
                        listener.onSeek(nextPos);
                    }
                }
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}

