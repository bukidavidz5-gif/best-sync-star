package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.audiofx.Equalizer;
import android.media.PlaybackParams;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.util.Locale;

public class MainActivity extends Activity {

    private MediaPlayer playerA, playerB;
    private Equalizer equalizerA, equalizerB;

    private TextView statusA, statusB, masterStatus;
    private TextView bpmTextA, bpmTextB;
    private TextView timeA, timeB;

    private SeekBar bpmSeekA, bpmSeekB;
    private SeekBar volumeA, volumeB;
    private SeekBar crossfader;
    private SeekBar[] eqA = new SeekBar[3];
    private SeekBar[] eqB = new SeekBar[3];

    private WaveView waveA, waveB;
    private JogView jogA, jogB;

    private float bpmA = 120f;
    private float bpmB = 120f;

    private float syncSpeed = 1f;
    private boolean syncActive = false;

    private int durationA = 0;
    private int durationB = 0;

    private final int PICK_A = 101;
    private final int PICK_B = 102;

    private final Handler handler = new Handler();

    private final Runnable updateRunnable = new Runnable() {
        @Override
        public void run() {
            updateTimes();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setRequestedOrientation(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        );

        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );

        buildInterface();

        handler.post(updateRunnable);
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(radius);
        bg.setStroke(2, Color.rgb(65, 65, 65));
        return bg;
    }

    private TextView makeText(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setBackground(background(Color.rgb(45, 45, 45), 12));
        return b;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(5, 5, 5, 5);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    private void buildInterface() {

        LinearLayout root = vertical();
        root.setBackgroundColor(Color.rgb(10, 10, 12));

        TextView title = makeText(
            "BEST SYNC STAR  •  PROFESSIONAL DJ",
            19,
            Color.WHITE
        );

        root.addView(
            title,
            new LinearLayout.LayoutParams(-1, 42)
        );

        LinearLayout decks = horizontal();

        LinearLayout deckA = createDeck(true);
        LinearLayout mixer = createMixer();
        LinearLayout deckB = createDeck(false);

        // A deck
        decks.addView(
            deckA,
            new LinearLayout.LayoutParams(0, -1, 1)
        );

        // Középső mixer
        decks.addView(
            mixer,
            new LinearLayout.LayoutParams(0, -1, 0.75f)
        );

        // B deck
        decks.addView(
            deckB,
            new LinearLayout.LayoutParams(0, -1, 1)
        );

        // JAVÍTVA: a decks szélessége MATCH_PARENT (-1)
        root.addView(
            decks,
            new LinearLayout.LayoutParams(-1, 0, 1)
        );

        setContentView(root);
    }

    private LinearLayout createDeck(final boolean first) {

        final int deckColor = first
            ? Color.rgb(100, 15, 20)
            : Color.rgb(20, 45, 100);

        final int accent = first
            ? Color.RED
            : Color.CYAN;

        LinearLayout deck = vertical();
        deck.setBackground(background(
            Color.rgb(20, 20, 23), 14
        ));

        TextView name = makeText(
            first ? "DECK A" : "DECK B",
            19,
            accent
        );

        deck.addView(name, new LinearLayout.LayoutParams(-1, 34));

        final TextView status = makeText(
            "NO TRACK",
            12,
            Color.WHITE
        );

        if (first) statusA = status;
        else statusB = status;

        deck.addView(status, new LinearLayout.LayoutParams(-1, 25));

        Button load = makeButton("LOAD MUSIC");
        load.setBackground(background(deckColor, 12));

        load.setOnClickListener(v -> chooseMusic(first));

        deck.addView(load, new LinearLayout.LayoutParams(-1, 42));

        WaveView wave = new WaveView(accent);

        if (first) waveA = wave;
        else waveB = wave;

        deck.addView(
            wave,
            new LinearLayout.LayoutParams(-1, 55)
        );

        JogView jog = new JogView(accent);

        if (first) jogA = jog;
        else jogB = jog;

        jog.setOnSeekListener(value -> {
            MediaPlayer p = first ? playerA : playerB;

            if (p != null) {
                try {
                    int duration = p.getDuration();
                    p.seekTo((int)(duration * value));
                } catch (Exception ignored) {
                }
            }
        });

        deck.addView(
            jog,
            new LinearLayout.LayoutParams(125, 125)
        );

        LinearLayout playButtons = horizontal();

        Button play = makeButton("▶ PLAY");
        Button pause = makeButton("Ⅱ PAUSE");
        Button stop = makeButton("■ STOP");

        play.setOnClickListener(v -> playDeck(first));
        pause.setOnClickListener(v -> pauseDeck(first));
        stop.setOnClickListener(v -> stopDeck(first));

        playButtons.addView(play, new LinearLayout.LayoutParams(0, 43, 1));
        playButtons.addView(pause, new LinearLayout.LayoutParams(0, 43, 1));
        playButtons.addView(stop, new LinearLayout.LayoutParams(0, 43, 1));

        deck.addView(playButtons);

        LinearLayout bpmRow = horizontal();

        TextView bpmLabel = makeText("BPM", 13, accent);

        TextView bpmText = makeText(
            "120.0",
            19,
            Color.WHITE
        );

        if (first) bpmTextA = bpmText;
        else bpmTextB = bpmText;

        bpmRow.addView(bpmLabel, new LinearLayout.LayoutParams(0, 35, 1));
        bpmRow.addView(bpmText, new LinearLayout.LayoutParams(0, 35, 2));

        deck.addView(bpmRow);

        SeekBar bpm = new SeekBar(this);
        bpm.setMax(120);
        bpm.setProgress(60);

        if (first) bpmSeekA = bpm;
        else bpmSeekB = bpm;

        bpm.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                @Override
                public void onProgressChanged(
                    SeekBar seekBar,
                    int progress,
                    boolean fromUser
                ) {
                    float value = 60 + progress;

                    if (first) {
                        bpmA = value;
                        bpmTextA.setText(
                            String.format(Locale.US, "%.1f", bpmA)
                        );
                    } else {
                        bpmB = value;
                        bpmTextB.setText(
                            String.format(Locale.US, "%.1f", bpmB)
                        );
                    }

                    if (syncActive) synchronizeDecks();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {}
            }
        );

        deck.addView(bpm);

        LinearLayout cueRow = horizontal();

        for (int i = 1; i <= 3; i++) {
            final int cue = i;

            Button hotCue = makeButton("HOT CUE " + i);

            hotCue.setOnClickListener(v -> {
                MediaPlayer p = first ? playerA : playerB;

                if (p != null) {
                    int duration = p.getDuration();
                    p.seekTo((duration / 4) * (cue - 1));
                }
            });

            cueRow.addView(
                hotCue,
                new LinearLayout.LayoutParams(0, 38, 1)
            );
        }

        deck.addView(cueRow);

        LinearLayout volumeRow = horizontal();

        volumeRow.addView(
            makeText("VOL", 12, Color.WHITE),
            new LinearLayout.LayoutParams(40, 35)
        );

        SeekBar volume = new SeekBar(this);
        volume.setMax(100);
        volume.setProgress(80);

        if (first) volumeA = volume;
        else volumeB = volume;

        volume.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                @Override
                public void onProgressChanged(
                    SeekBar s,
                    int progress,
                    boolean user
                ) {
                    updateMixer();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {}
            }
        );

        volumeRow.addView(
            volume,
            new LinearLayout.LayoutParams(0, 35, 1)
        );

        deck.addView(volumeRow);

        TextView eqTitle = makeText("3 BAND EQUALIZER", 11, accent);
        deck.addView(eqTitle);

        for (int i = 0; i < 3; i++) {

            LinearLayout eqRow = horizontal();

            String label = i == 0 ? "LOW" : i == 1 ? "MID" : "HIGH";

            eqRow.addView(
                makeText(label, 10, Color.WHITE),
                new LinearLayout.LayoutParams(45, 30)
            );

            SeekBar eqBar = new SeekBar(this);
            eqBar.setMax(2000);
            eqBar.setProgress(1000);

            if (first) eqA[i] = eqBar;
            else eqB[i] = eqBar;

            final int band = i;

            eqBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                        SeekBar s,
                        int progress,
                        boolean user
                    ) {
                        applyEQ(first, band, progress);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar s) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar s) {}
                }
            );

            eqRow.addView(
                eqBar,
                new LinearLayout.LayoutParams(0, 30, 1)
            );

            deck.addView(eqRow);
        }

        return deck;
    }

    private LinearLayout createMixer() {

        LinearLayout mixer = vertical();
        mixer.setBackground(background(
            Color.rgb(30, 30, 33), 14
        ));

        mixer.addView(
            makeText("PRO SYNC", 18, Color.YELLOW),
            new LinearLayout.LayoutParams(-1, 40)
        );

        masterStatus = makeText("SYNC OFF", 13, Color.WHITE);

        mixer.addView(
            masterStatus,
            new LinearLayout.LayoutParams(-1, 35)
        );

        Button syncAB = makeButton("SYNC A → B");
        syncAB.setBackground(background(
            Color.rgb(120, 20, 20), 12
        ));

        syncAB.setOnClickListener(v -> {
            syncActive = true;
            syncSpeed = bpmA / bpmB;
            applySyncToB();
        });

        mixer.addView(
            syncAB,
            new LinearLayout.LayoutParams(-1, 48)
        );

        Button syncBA = makeButton("SYNC B → A");
        syncBA.setBackground(background(
            Color.rgb(20, 50, 120), 12
        ));

        syncBA.setOnClickListener(v -> {
            syncActive = true;
            syncSpeed = bpmB / bpmA;
            applySyncToA();
        });

        mixer.addView(
            syncBA,
            new LinearLayout.LayoutParams(-1, 48)
        );

        Button reset = makeButton("RESET SYNC");

        reset.setOnClickListener(v -> resetSync());

        mixer.addView(
            reset,
            new LinearLayout.LayoutParams(-1, 45)
        );

        mixer.addView(
            makeText("CROSSFADER", 12, Color.WHITE),
            new LinearLayout.LayoutParams(-1, 35)
        );

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);

        crossfader.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                @Override
                public void onProgressChanged(
                    SeekBar s,
                    int progress,
                    boolean user
                ) {
                    updateMixer();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {}
            }
        );

        mixer.addView(crossfader);

        mixer.addView(
            makeText("A  ◀       ▶  B", 11, Color.LTGRAY),
            new LinearLayout.LayoutParams(-1, 30)
        );

        TextView info = makeText(
            "BEST SYNC STAR",
            12,
            Color.YELLOW
        );

        mixer.addView(
            info,
            new LinearLayout.LayoutParams(-1, 45)
        );

        return mixer;
    }

    private void chooseMusic(boolean first) {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        startActivityForResult(
            intent,
            first ? PICK_A : PICK_B
        );
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();

        if (uri == null) return;

        boolean first = requestCode == PICK_A;

        if (!first && requestCode != PICK_B) return;

        loadTrack(uri, first);
    }

    private void loadTrack(Uri uri, boolean first) {

        releaseDeck(first);

        MediaPlayer p = new MediaPlayer();

        try {

            p.setDataSource(this, uri);

            p.setOnPreparedListener(mp -> {

                if (first) {
                    playerA = mp;
                    durationA = mp.getDuration();

                    statusA.setText("DECK A - READY");

                    try {
                        equalizerA = new Equalizer(
                            0,
                            mp.getAudioSessionId()
                        );
                        equalizerA.setEnabled(true);
                    } catch (Exception ignored) {
                        equalizerA = null;
                    }

                } else {
                    playerB = mp;
                    durationB = mp.getDuration();

                    statusB.setText("DECK B - READY");

                    try {
                        equalizerB = new Equalizer(
                            0,
                            mp.getAudioSessionId()
                        );
                        equalizerB.setEnabled(true);
                    } catch (Exception ignored) {
                        equalizerB = null;
                    }
                }

                updateMixer();
                applyAllEQ(first);
            });

            p.setOnCompletionListener(mp -> {
                if (first) {
                    statusA.setText("DECK A - FINISHED");
                } else {
                    statusB.setText("DECK B - FINISHED");
                }
            });

            p.setOnErrorListener((mp, what, extra) -> {
                if (first) {
                    statusA.setText("AUDIO ERROR");
                } else {
                    statusB.setText("AUDIO ERROR");
                }
                return true;
            });

            p.prepareAsync();

            if (first) {
                statusA.setText("LOADING...");
            } else {
                statusB.setText("LOADING...");
            }

        } catch (IOException e) {

            try {
                p.release();
            } catch (Exception ignored) {
            }

            if (first) {
                statusA.setText("LOAD ERROR");
            } else {
                statusB.setText("LOAD ERROR");
            }
        }
    }

    private void playDeck(boolean first) {

        MediaPlayer p = first ? playerA : playerB;

        if (p == null) {
            Toast.makeText(
                this,
                "Először tölts be egy zenét!",
                Toast.LENGTH_SHORT
            ).show();
            return;
        }

        try {
            p.start();

            if (first) {
                statusA.setText("DECK A - PLAYING");
            } else {
                statusB.setText("DECK B - PLAYING");
            }

        } catch (Exception e) {
            Toast.makeText(
                this,
                "A lejátszás nem indítható.",
                Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void pauseDeck(boolean first) {

        MediaPlayer p = first ? playerA : playerB;

        if (p != null) {
            try {
                if (p.isPlaying()) p.pause();

                if (first) {
                    statusA.setText("DECK A - PAUSED");
                } else {
                    statusB.setText("DECK B - PAUSED");
                }

            } catch (Exception ignored) {
            }
        }
    }

    private void stopDeck(boolean first) {

        MediaPlayer p = first ? playerA : playerB;

        if (p != null) {
            try {
                p.pause();
                p.seekTo(0);

                if (first) {
                    statusA.setText("DECK A - STOPPED");
                } else {
                    statusB.setText("DECK B - STOPPED");
                }

            } catch (Exception ignored) {
            }
        }
    }

    private void applySyncToB() {

        if (playerB == null) {
            masterStatus.setText("DECK B NINCS BETÖLTVE");
            return;
        }

        float speed = bpmA / bpmB;
        speed = Math.max(0.5f, Math.min(2f, speed));

        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                PlaybackParams params = playerB.getPlaybackParams();
                params.setSpeed(speed);
                params.setPitch(1f);
                playerB.setPlaybackParams(params);

                masterStatus.setText(
                    String.format(Locale.US, "A → B  %.2fx", speed)
                );
            }
        } catch (Exception e) {
            masterStatus.setText("SYNC ERROR");
        }
    }

    private void applySyncToA() {

        if (playerA == null) {
            masterStatus.setText("DECK A NINCS BETÖLTVE");
            return;
        }

        float speed = bpmB / bpmA;
        speed = Math.max(0.5f, Math.min(2f, speed));

        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                PlaybackParams params = playerA.getPlaybackParams();
                params.setSpeed(speed);
                params.setPitch(1f);
                playerA.setPlaybackParams(params);

                masterStatus.setText(
                    String.format(Locale.US, "B → A  %.2fx", speed)
                );
            }
        } catch (Exception e) {
            masterStatus.setText("SYNC ERROR");
        }
    }

    private void synchronizeDecks() {

        if (masterStatus == null) return;

        if (playerA == null || playerB == null) return;

        if (bpmA <= 0 || bpmB <= 0) return;

        if (syncSpeed <= 0) return;

        if (masterStatus.getText().toString().contains("A → B")) {
            applySyncToB();
        } else if (masterStatus.getText().toString().contains("B → A")) {
            applySyncToA();
        }
    }

    private void resetSync() {

        try {

            if (playerA != null
                && android.os.Build.VERSION.SDK_INT >= 23) {

                PlaybackParams params = playerA.getPlaybackParams();
                params.setSpeed(1f);
                params.setPitch(1f);
                playerA.setPlaybackParams(params);
            }

            if (playerB != null
                && android.os.Build.VERSION.SDK_INT >= 23) {

                PlaybackParams params = playerB.getPlaybackParams();
                params.setSpeed(1f);
                params.setPitch(1f);
                playerB.setPlaybackParams(params);
            }

            syncSpeed = 1f;
            syncActive = false;

            masterStatus.setText("SYNC OFF");

            Toast.makeText(
                this,
                "SYNC kikapcsolva.",
                Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {
            masterStatus.setText("RESET ERROR");
        }
    }

    private void updateMixer() {

        if (volumeA == null || volumeB == null || crossfader == null) {
            return;
        }

        float cross = crossfader.getProgress() / 100f;

        float gainA = volumeA.getProgress() / 100f;
        float gainB = volumeB.getProgress() / 100f;

        gainA *= (1f - cross);
        gainB *= cross;

        if (playerA != null) {
            playerA.setVolume(gainA, gainA);
        }

        if (playerB != null) {
            playerB.setVolume(gainB, gainB);
        }
    }

    private void applyEQ(
        boolean first,
        int band,
        int progress
    ) {

        Equalizer eq = first ? equalizerA : equalizerB;

        if (eq == null) return;

        try {

            short min = eq.getBandLevelRange()[0];
            short max = eq.getBandLevelRange()[1];

            short level = (short)(
                min + ((max - min) * progress / 2000)
            );

            short[] range = eq.getBandFreqRange((short)0);

            short bandCount = eq.getNumberOfBands();

            if (bandCount <= 0) return;

            int target = band == 0
                ? 0
                : band == 1
                    ? bandCount / 2
                    : bandCount - 1;

            eq.setBandLevel((short)target, level);

        } catch (Exception ignored) {
        }
    }

    private void applyAllEQ(boolean first) {

        SeekBar[] bars = first ? eqA : eqB;

        for (int i = 0; i < bars.length; i++) {
            if (bars[i] != null) {
                applyEQ(first, i, bars[i].getProgress());
            }
        }
    }

    private void updateTimes() {

        updateTime(playerA, timeA, true);
        updateTime(playerB, timeB, false);
    }

    private void updateTime(
        MediaPlayer player,
        TextView view,
        boolean first
    ) {

        if (player == null) return;

        try {

            int position = player.getCurrentPosition();
            int duration = player.getDuration();

            String text = formatTime(position)
                + " / "
                + formatTime(duration);

            if (view != null) view.setText(text);

            if (first && waveA != null) {
                waveA.setProgress(
                    duration > 0 ? position / (float)duration : 0
                );
            }

            if (!first && waveB != null) {
                waveB.setProgress(
                    duration > 0 ? position / (float)duration : 0
                );
            }

        } catch (Exception ignored) {
        }
    }

    private String formatTime(int millis) {

        int seconds = millis / 1000;

        return String.format(
            Locale.US,
            "%02d:%02d",
            seconds / 60,
            seconds % 60
        );
    }

    private void releaseDeck(boolean first) {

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

        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacks(updateRunnable);

        releaseDeck(true);
        releaseDeck(false);

        super.onDestroy();
    }

    // WAVEFORM MEGJELENÍTÉS
    class WaveView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color;
        float progress = 0;

        WaveView(int color) {
            super(MainActivity.this);
            this.color = color;
        }

        void setProgress(float value) {
            progress = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float w = getWidth();
            float h = getHeight();

            paint.setColor(Color.rgb(35, 35, 40));
            canvas.drawColor(Color.rgb(12, 12, 15));

            paint.setColor(color);
            paint.setStrokeWidth(3);

            int bars = 70;

            for (int i = 0; i < bars; i++) {

                float x = i * (w / bars);

                float value = (float)(
                    Math.abs(Math.sin(i * 0.45))
                    * Math.abs(Math.cos(i * 0.17))
                );

                float barHeight = 5 + value * (h * 0.75f);

                canvas.drawLine(
                    x,
                    h / 2 - barHeight / 2,
                    x,
                    h / 2 + barHeight / 2,
                    paint
                );
            }

            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(2);

            canvas.drawLine(
                progress * w,
                0,
                progress * w,
                h,
                paint
            );
        }
    }

    // JOG WHEEL
    class JogView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color;

        float lastX;
        float lastY;
        float rotation = 0;

        interface SeekListener {
            void onSeek(float value);
        }

        SeekListener listener;

        JogView(int color) {
            super(MainActivity.this);
            this.color = color;
        }

        void setOnSeekListener(SeekListener listener) {
            this.listener = listener;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            float radius = Math.min(cx, cy) - 5;

            paint.setColor(Color.rgb(5, 5, 5));
            canvas.drawCircle(cx, cy, radius, paint);

            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);

            canvas.drawCircle(cx, cy, radius - 5, paint);

            paint.setColor(Color.rgb(65, 65, 65));
            paint.setStrokeWidth(2);

            for (int i = 0; i < 24; i++) {

                double angle = Math.toRadians(i * 15 + rotation);

                float x1 = cx + (float)Math.cos(angle) * radius * 0.7f;
                float y1 = cy + (float)Math.sin(angle) * radius * 0.7f;

                float x2 = cx + (float)Math.cos(angle) * radius * 0.9f;
                float y2 = cy + (float)Math.sin(angle) * radius * 0.9f;

                canvas.drawLine(x1, y1, x2, y2, paint);
            }

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(35, 35, 35));

            canvas.drawCircle(cx, cy, radius * 0.48f, paint);

            paint.setColor(color);
            canvas.drawCircle(cx, cy, radius * 0.12f, paint);

            paint.setColor(Color.WHITE);
            paint.setTextSize(12);
            paint.setTextAlign(Paint.Align.CENTER);

            canvas.drawText(
                "JOG",
                cx,
                cy + radius * 0.32f,
                paint
            );

            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {

            float x = event.getX();
            float y = event.getY();

            switch (event.getAction()) {

                case MotionEvent.ACTION_DOWN:
                    lastX = x;
                    lastY = y;
                    return true;

                case MotionEvent.ACTION_MOVE:

                    float dx = x - lastX;
                    float dy = y - lastY;

                    rotation += dx + dy;

                    invalidate();

                    lastX = x;
                    lastY = y;

                    if (listener != null) {

                        float value = Math.max(
                            0f,
                            Math.min(
                                1f,
                                getProgressFromPosition(x)
                            )
                        );

                        listener.onSeek(value);
                    }

                    return true;

                case MotionEvent.ACTION_UP:
                    return true;
            }

            return true;
        }

        private float getProgressFromPosition(float x) {

            float width = getWidth();

            if (width <= 0) return 0;

            return x / width;
        }
    }
}