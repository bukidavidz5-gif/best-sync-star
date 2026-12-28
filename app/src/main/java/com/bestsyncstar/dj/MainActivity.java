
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

        try {

            releaseDeck(first);

            MediaPlayer mp = new MediaPlayer();

            mp.setDataSource(this, uri);

            TextView status = first ? statusA : statusB;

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

                            output.position(info.offset);
                            output.limit(info.offset + info.size);

                            output.order(ByteOrder.LITTLE_ENDIAN);

                            while (output.remaining() >= 2) {

                                short sample = output.getShort();

                                float value =
                                    Math.abs(sample / 32768f);

                                if (value > peak)
                                    peak = value;

                                sampleCount++;

                                if (sampleCount >= 1024) {

                                    peaks.add(peak);

                                    peak = 0;
                                    sampleCount = 0;
                                }
                            }
                        }

                        if ((info.flags &
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true;
                        }

                        codec.releaseOutputBuffer(
                            outputIndex, false
                        );

                    } else if (outputIndex ==
                        MediaCodec.INFO_TRY_AGAIN_LATER) {

                        if (inputDone && outputDone)
                            break;
                    }
                }

                if (sampleCount > 0)
                    peaks.add(peak);

            } catch (Exception e) {

                peaks.clear();

            } finally {

                if (codec != null) {

                    try {
                        codec.stop();
                    } catch (Exception ignored) {}

                    try {
                        codec.release();
                    } catch (Exception ignored) {}
                }

                if (extractor != null) {

                    try {
                        extractor.release();
                    } catch (Exception ignored) {}
                }
            }

            ArrayList<Float> result =
                new ArrayList<>(peaks);

            handler.post(() -> {

                if (first) {
                    waveformA.setPeaks(result);
                } else {
                    waveformB.setPeaks(result);
                }
            });

        }).start();
    }

    // PLAYER CONTROL

    void togglePlayer(boolean first) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) {

            Toast.makeText(this,
                "Először tölts be egy zenét",
                Toast.LENGTH_SHORT).show();

            return;
        }

        try {

            if (mp.isPlaying()) {

                mp.pause();

                if (first)
                    statusA.setText("DECK A - PAUSED");
                else
                    statusB.setText("DECK B - PAUSED");

            } else {

                mp.start();

                if (first)
                    statusA.setText("DECK A - PLAYING");
                else
                    statusB.setText("DECK B - PLAYING");
            }

        } catch (Exception e) {

            Toast.makeText(this,
                "Lejátszási hiba",
                Toast.LENGTH_SHORT).show();
        }
    }

    void releaseDeck(boolean first) {

        try {

            MediaPlayer mp = first ? playerA : playerB;

            if (mp != null) {
                mp.release();
            }

        } catch (Exception ignored) {}

        try {

            Equalizer eq = first ? equalizerA : equalizerB;

            if (eq != null)
                eq.release();

        } catch (Exception ignored) {}

        if (first) {

            playerA = null;
            equalizerA = null;

            loopA = false;

            for (int i = 0; i < 3; i++)
                cueA[i] = -1;

        } else {

            playerB = null;
            equalizerB = null;

            loopB = false;

            for (int i = 0; i < 3; i++)
                cueB[i] = -1;
        }
    }

    // MIXER

    void updateMixer(int position) {

        float a = (100 - position) / 100f;
        float b = position / 100f;

        float va = volumeA.getProgress() / 100f;
        float vb = volumeB.getProgress() / 100f;

        try {

            if (playerA != null)
                playerA.setVolume(a * va, a * va);

        } catch (Exception ignored) {}

        try {

            if (playerB != null)
                playerB.setVolume(b * vb, b * vb);

        } catch (Exception ignored) {}
    }

    SeekBar.OnSeekBarChangeListener volumeListener() {

        return new SeekBar.OnSeekBarChangeListener() {

            public void onProgressChanged(
                SeekBar s, int p, boolean user) {

                updateMixer(crossfader.getProgress());
            }

            public void onStartTrackingTouch(SeekBar s) {}

            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    // EQUALIZER

    void applyEQ(boolean first) {

        Equalizer eq =
            first ? equalizerA : equalizerB;

        SeekBar[] bars =
            first ? eqA : eqB;

        if (eq == null) return;

        try {

            short bands = eq.getNumberOfBands();

            for (short i = 0;
                 i < bands && i < 3;
                 i++) {

                short min = eq.getBandLevelRange()[0];
                short max = eq.getBandLevelRange()[1];

                int progress = bars[i].getProgress();

                int level = min +
                    (int)((max - min) * progress / 100f);

                eq.setBandLevel(i, (short)level);
            }

        } catch (Exception ignored) {}
    }

    // CUE POINTS

    void handleCue(boolean first, int index) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) return;

        try {

            int[] cues = first ? cueA : cueB;

            if (cues[index] < 0) {

                cues[index] = mp.getCurrentPosition();

                Toast.makeText(this,
                    "CUE " + (index + 1) + " mentve",
                    Toast.LENGTH_SHORT).show();

            } else {

                mp.seekTo(cues[index]);

                if (!mp.isPlaying())
                    mp.start();

                Toast.makeText(this,
                    "CUE " + (index + 1),
                    Toast.LENGTH_SHORT).show();
            }

        } catch (Exception ignored) {}
    }

    // LOOP

    void toggleLoop(boolean first) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) return;

        try {

            if (first) {

                if (!loopA) {

                    loopStartA = mp.getCurrentPosition();
                    loopLengthA = 4 * 60000 / bpmA;
                    loopA = true;

                } else {

                    loopA = false;
                }

            } else {

                if (!loopB) {

                    loopStartB = mp.getCurrentPosition();
                    loopLengthB = 4 * 60000 / bpmB;
                    loopB = true;

                } else {

                    loopB = false;
                }
            }

        } catch (Exception ignored) {}
    }

    boolean isLooping(boolean first) {
        return first ? loopA : loopB;
    }

    void checkLoops() {

        try {

            if (loopA && playerA != null &&
                playerA.isPlaying()) {

                if (playerA.getCurrentPosition() >=
                    loopStartA + loopLengthA) {

                    playerA.seekTo(loopStartA);
                }
            }

            if (loopB && playerB != null &&
                playerB.isPlaying()) {

                if (playerB.getCurrentPosition() >=
                    loopStartB + loopLengthB) {

                    playerB.seekTo(loopStartB);
                }
            }

        } catch (Exception ignored) {}
    }

    // BPM SYNC

    void syncAToB() {

        masterIsA = true;
        syncActive = true;

        synchronizeDecks(true);

        masterStatus.setText("MASTER: DECK A");
    }

    void syncBToA() {

        masterIsA = false;
        syncActive = true;

        synchronizeDecks(false);

        masterStatus.setText("MASTER: DECK B");
    }

    void synchronizeDecks(boolean masterA) {

        try {

            MediaPlayer master =
                masterA ? playerA : playerB;

            MediaPlayer slave =
                masterA ? playerB : playerA;

            int masterBpm = masterA ? bpmA : bpmB;
            int slaveBpm = masterA ? bpmB : bpmA;

            if (master == null || slave == null)
                return;

            if (masterBpm <= 0 || slaveBpm <= 0)
                return;

            float speed =
                masterBpm / (float)slaveBpm;

            speed = Math.max(0.5f,
                Math.min(speed, 2.0f));

            if (Build.VERSION.SDK_INT >= 23) {

                PlaybackParams params =
                    new PlaybackParams();

                params.setSpeed(speed);
                params.setPitch(1f);

                slave.setPlaybackParams(params);
            }

            int masterDuration = master.getDuration();
            int slaveDuration = slave.getDuration();

            if (masterDuration > 0 && slaveDuration > 0) {

                float progress =
                    master.getCurrentPosition() /
                    (float)masterDuration;

                int newPosition =
                    (int)(progress * slaveDuration);

                newPosition = Math.max(
                    0,
                    Math.min(newPosition, slaveDuration)
                );

                slave.seekTo(newPosition);
            }

            masterStatus.setText(
                "SYNC ACTIVE"
            );

        } catch (Exception e) {

            masterStatus.setText("SYNC ERROR");
        }
    }

    void resetSync() {

        syncActive = false;

        try {

            if (Build.VERSION.SDK_INT >= 23) {

                if (playerA != null) {

                    playerA.setPlaybackParams(
                        new PlaybackParams()
                            .setSpeed(1f)
                            .setPitch(1f)
                    );
                }

                if (playerB != null) {

                    playerB.setPlaybackParams(
                        new PlaybackParams()
                            .setSpeed(1f)
                            .setPitch(1f)
                    );
                }
            }

            masterStatus.setText("SYNC OFF");

            Toast.makeText(this,
                "SYNC kikapcsolva",
                Toast.LENGTH_SHORT).show();

        } catch (Exception e) {

            masterStatus.setText("RESET ERROR");
        }
    }

    // DISPLAY UPDATE

    void startDisplayUpdates() {

        updateRunnable = new Runnable() {

            @Override
            public void run() {

                checkLoops();

                try {

                    if (playerA != null) {

                        int position =
                            playerA.getCurrentPosition();

                        int duration =
                            playerA.getDuration();

                        if (duration > 0) {

                            waveformA.setPlayProgress(
                                position / (float)duration
                            );
                        }
                    }

                    if (playerB != null) {

                        int position =
                            playerB.getCurrentPosition();

                        int duration =
                            playerB.getDuration();

                        if (duration > 0) {

                            waveformB.setPlayProgress(
                                position / (float)duration
                            );
                        }
                    }

                } catch (Exception ignored) {}

                handler.postDelayed(this, 100);
            }
        };

        handler.post(updateRunnable);
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacksAndMessages(null);

        releaseDeck(true);
        releaseDeck(false);

        super.onDestroy();
    }

    // WAVEFORM VIEW

    class WaveformView extends View {

        Paint paint = new Paint(
            Paint.ANTI_ALIAS_FLAG
        );

        int color;

        ArrayList<Float> peaks =
            new ArrayList<>();

        float progress = 0;

        public WaveformView(
            android.content.Context context,
            int color) {

            super(context);

            this.color = color;

            setBackgroundColor(
                Color.rgb(9, 12, 18)
            );
        }

        void setPeaks(ArrayList<Float> values) {

            peaks = new ArrayList<>(values);

            invalidate();
        }

        void setPlayProgress(float value) {

            progress = Math.max(
                0,
                Math.min(value, 1)
            );

            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float width = getWidth();
            float height = getHeight();

            float center = height / 2f;

            paint.setColor(color);
            paint.setStrokeWidth(2);

            paint.setStyle(Paint.Style.STROKE);

            if (peaks.isEmpty()) {

                for (int i = 0; i < width; i += 8) {

                    canvas.drawLine(
                        i,
                        center - 2,
                        i,
                        center + 2,
                        paint
                    );
                }

            } else {

                int count = peaks.size();

                for (int i = 0; i < count; i++) {

                    float x =
                        i * width / count;

                    float amplitude =
                        peaks.get(i) * center * 0.85f;

                    canvas.drawLine(
                        x,
                        center - amplitude,
                        x,
                        center + amplitude,
                        paint
                    );
                }
            }

            paint.setColor(WHITE);
            paint.setStrokeWidth(1);

            float playX = width * progress;

            canvas.drawLine(
                playX,
                0,
                playX,
                height,
                paint
            );
        }
    }

    // JOG WHEEL

    class JogWheelView extends View {

        Paint paint = new Paint(
            Paint.ANTI_ALIAS_FLAG
        );

        int color;

        float lastX;
        boolean dragging = false;

        OnJogSeekListener listener;

        public JogWheelView(
            android.content.Context context,
            int color) {

            super(context);

            this.color = color;
        }

        void setOnJogSeekListener(
            OnJogSeekListener listener) {

            this.listener = listener;
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            float radius = Math.min(
                cx, cy
            ) - 5;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(
                Color.rgb(5, 8, 13)
            );

            canvas.drawCircle(
                cx, cy, radius, paint
            );

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(color);

            canvas.drawCircle(
                cx, cy, radius, paint
            );

            paint.setStrokeWidth(1);
            paint.setColor(GREY);

            canvas.drawCircle(
                cx, cy, radius * 0.72f, paint
            );

            canvas.drawCircle(
                cx, cy, radius * 0.45f, paint
            );

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);

            canvas.drawCircle(
                cx, cy, radius * 0.22f, paint
            );

            paint.setColor(WHITE);
            paint.setTextSize(10);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);

            canvas.drawText(
                "JOG",
                cx,
                cy + 4,
                paint
            );
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {

            if (listener == null)
                return true;

            switch (event.getAction()) {

                case MotionEvent.ACTION_DOWN:

                    lastX = event.getX();
                    dragging = true;

                    return true;

                case MotionEvent.ACTION_MOVE:

                    if (dragging) {

                        float delta =
                            event.getX() - lastX;

                        lastX = event.getX();

                        int duration =
                            listener.getDuration();

                        int position =
                            listener.getCurrentPosition();

                        int newPosition =
                            position + (int)(delta * 35);

                        newPosition = Math.max(
                            0,
                            Math.min(newPosition, duration)
                        );

                        listener.onSeek(newPosition);
                    }

                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:

                    dragging = false;

                    return true;
            }

            return true;
        }
    }
}
