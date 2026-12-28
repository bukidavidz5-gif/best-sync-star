
package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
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

import java.util.Locale;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;

    TextView statusA, statusB, masterStatus;
    TextView bpmTextA, bpmTextB;

    SeekBar crossfader;
    SeekBar volumeA, volumeB;
    SeekBar bpmSeekA, bpmSeekB;

    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];

    int bpmA = 120;
    int bpmB = 120;

    float syncSpeed = 1.0f;

    boolean syncActive = false;
    boolean masterIsA = true;

    final int RED = Color.rgb(255, 25, 45);
    final int WHITE = Color.WHITE;
    final int BLACK = Color.rgb(8, 8, 10);
    final int PANEL = Color.rgb(22, 22, 25);
    final int GREY = Color.rgb(145, 145, 150);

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
    }

    GradientDrawable background(int color, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(15);
        d.setStroke(2, edge);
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
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setPadding(3, 0, 3, 0);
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
        l.setGravity(Gravity.CENTER);
        return l;
    }

    void buildInterface() {

        LinearLayout root = horizontal();
        root.setPadding(7, 7, 7, 7);
        root.setBackgroundColor(BLACK);

        root.addView(
            createDeck("DECK A", RED, true),
            new LinearLayout.LayoutParams(0, -1, 1.15f)
        );

        root.addView(
            createMixer(),
            new LinearLayout.LayoutParams(0, -1, 0.85f)
        );

        root.addView(
            createDeck("DECK B", WHITE, false),
            new LinearLayout.LayoutParams(0, -1, 1.15f)
        );

        setContentView(root);
    }

    LinearLayout createDeck(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();

        panel.setPadding(7, 5, 7, 5);
        panel.setGravity(Gravity.CENTER);
        panel.setBackground(background(PANEL, color));

        panel.addView(text(name, 22, color));

        panel.addView(text(
            "PROFESSIONAL DJ DECK", 9, GREY));

        panel.addView(text(
            "JOG WHEEL | TOUCH TO SEARCH", 10, WHITE));

        JogWheelView wheel = new JogWheelView(this, color);

        wheel.setOnJogSeekListener(
            new OnJogSeekListener() {

                public int getCurrentPosition() {
                    try {
                        MediaPlayer mp = first ? playerA : playerB;
                        if (mp != null) return mp.getCurrentPosition();
                    } catch (Exception ignored) {}
                    return 0;
                }

                public int getDuration() {
                    try {
                        MediaPlayer mp = first ? playerA : playerB;
                        if (mp != null) return mp.getDuration();
                    } catch (Exception ignored) {}
                    return 0;
                }

                public void onSeek(int position) {
                    try {
                        MediaPlayer mp = first ? playerA : playerB;
                        if (mp != null) mp.seekTo(position);
                    } catch (Exception ignored) {}
                }
            }
        );

        panel.addView(
            wheel,
            new LinearLayout.LayoutParams(-1, 105)
        );

        TextView status = text(
            "NINCS BETÖLTÖTT ZENE", 11, WHITE);

        if (first) statusA = status;
        else statusB = status;

        panel.addView(status);

        LinearLayout controls = horizontal();

        Button load = button("LOAD MUSIC", color);
        Button play = button("PLAY / PAUSE", color);

        controls.addView(
            load,
            new LinearLayout.LayoutParams(0, 43, 1)
        );

        controls.addView(
            play,
            new LinearLayout.LayoutParams(0, 43, 1)
        );

        panel.addView(controls);

        load.setOnClickListener(v -> chooseMusic(first));
        play.setOnClickListener(v -> togglePlayer(first));

        panel.addView(text("MANUAL BPM", 12, color));

        TextView bpmText = text("120 BPM", 18, color);

        if (first) bpmTextA = bpmText;
        else bpmTextB = bpmText;

        panel.addView(bpmText);

        SeekBar bpmSeek = new SeekBar(this);
        bpmSeek.setMax(120);
        bpmSeek.setProgress(60);
        bpmSeek.setProgressTintList(
            ColorStateList.valueOf(color));

        panel.addView(bpmSeek);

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
            });

        panel.addView(text(
            "CHANNEL EQUALIZER", 13, color));

        panel.addView(createEQ(name, color, first));

        return panel;
    }

    LinearLayout createMixer() {

        LinearLayout mixer = vertical();

        mixer.setPadding(6, 5, 6, 5);
        mixer.setGravity(Gravity.CENTER);
        mixer.setBackground(background(
            Color.rgb(15, 15, 19), RED));

        mixer.addView(text("MASTER", 19, RED));
        mixer.addView(text("MIXER", 19, WHITE));

        View line = new View(this);
        line.setBackgroundColor(RED);

        mixer.addView(
            line,
            new LinearLayout.LayoutParams(-1, 2)
        );

        mixer.addView(text("CROSSFADER", 12, WHITE));
        mixer.addView(text("A  ◀     ▶  B", 12, GREY));

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        crossfader.setProgressTintList(
            ColorStateList.valueOf(RED));

        mixer.addView(crossfader);

        crossfader.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar s, int p, boolean user) {
                    updateMixer(p);
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });

        View line2 = new View(this);
        line2.setBackgroundColor(GREY);

        mixer.addView(
            line2,
            new LinearLayout.LayoutParams(-1, 1)
        );

        mixer.addView(text(
            "CHANNEL VOLUME", 12, WHITE));

        mixer.addView(text("DECK A", 11, RED));

        volumeA = new SeekBar(this);
        volumeA.setMax(100);
        volumeA.setProgress(100);
        volumeA.setProgressTintList(
            ColorStateList.valueOf(RED));

        mixer.addView(volumeA);

        mixer.addView(text("DECK B", 11, WHITE));

        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
        volumeB.setProgressTintList(
            ColorStateList.valueOf(WHITE));

        mixer.addView(volumeB);

        volumeA.setOnSeekBarChangeListener(volumeListener());
        volumeB.setOnSeekBarChangeListener(volumeListener());

        View line3 = new View(this);
        line3.setBackgroundColor(RED);

        mixer.addView(
            line3,
            new LinearLayout.LayoutParams(-1, 2)
        );

        mixer.addView(text("TWO WAY BPM SYNC", 13, RED));

        Button syncA = button("SYNC A → B", RED);

        mixer.addView(
            syncA,
            new LinearLayout.LayoutParams(-1, 43)
        );

        syncA.setOnClickListener(v -> syncAToB());

        Button syncB = button("SYNC B → A", WHITE);

        mixer.addView(
            syncB,
            new LinearLayout.LayoutParams(-1, 43)
        );

        syncB.setOnClickListener(v -> syncBToA());

        Button resetButton = button("RESET SYNC", WHITE);

        mixer.addView(
            resetButton,
            new LinearLayout.LayoutParams(-1, 40)
        );

        resetButton.setOnClickListener(v -> resetSync());

        masterStatus = text("MASTER READY", 12, WHITE);
        mixer.addView(masterStatus);

        mixer.addView(text(
            "BEST SYNC STAR", 11, RED));

        return mixer;
    }

    // BPM ÉS ÜTEMFÁZIS SZINKRON
    // A MASTER tempójához igazítja a SLAVE decket.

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

            // 1. BPM ARÁNY KISZÁMÍTÁSA

            float speed = masterBpm / (float) slaveBpm;

            speed = Math.max(
                0.5f,
                Math.min(2.0f, speed)
            );

            // 2. ÜTEMFÁZIS KISZÁMÍTÁSA

            int masterPosition = master.getCurrentPosition();
            int slavePosition = slave.getCurrentPosition();

            float masterBeatMs = 60000f / masterBpm;
            float slaveBeatMs = 60000f / slaveBpm;

            float masterPhase =
                (masterPosition % masterBeatMs) / masterBeatMs;

            float slavePhase =
                (slavePosition % slaveBeatMs) / slaveBeatMs;

            // A két ütemfázis közötti különbség

            float phaseDifference =
                masterPhase - slavePhase;

            // A legrövidebb irányú igazítás

            if (phaseDifference > 0.5f) {
                phaseDifference -= 1.0f;
            }

            if (phaseDifference < -0.5f) {
                phaseDifference += 1.0f;
            }

            int phaseCorrection = Math.round(
                phaseDifference * slaveBeatMs
            );

            int newPosition =
                slavePosition + phaseCorrection;

            int duration = slave.getDuration();

            newPosition = Math.max(
                0,
                Math.min(newPosition, duration)
            );

            // 3. SLAVE DECK ÜTEMFÁZIS BEÁLLÍTÁSA

            slave.seekTo(newPosition);

            // 4. LEJÁTSZÁSI SEBESSÉG BEÁLLÍTÁSA

            PlaybackParams params = new PlaybackParams();

            params.setSpeed(speed);
            params.setPitch(1.0f);

            slave.setPlaybackParams(params);

            syncSpeed = speed;
            syncActive = true;
            masterIsA = masterA;

            masterStatus.setText(
                (masterA ? "MASTER A → SLAVE B" :
                           "MASTER B → SLAVE A")
                + "\n"
                + String.format(Locale.US, "%.3f", speed)
                + "x | BEAT PHASE LOCK"
            );

            Toast.makeText(this,
                "BPM + ÜTEMFÁZIS SZINKRON KÉSZ!",
                Toast.LENGTH_SHORT).show();

        } catch (Exception e) {

            masterStatus.setText("SYNC ERROR");

            Toast.makeText(this,
                "SYNC hiba: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    // SYNC VISSZAÁLLÍTÁS

    void resetSync() {

        try {

            if (Build.VERSION.SDK_INT >= 23) {

                if (playerA != null) {
                    PlaybackParams a = new PlaybackParams();
                    a.setSpeed(1.0f);
                    a.setPitch(1.0f);
                    playerA.setPlaybackParams(a);
                }

                if (playerB != null) {
                    PlaybackParams b = new PlaybackParams();
                    b.setSpeed(1.0f);
                    b.setPitch(1.0f);
                    playerB.setPlaybackParams(b);
                }
            }

            syncSpeed = 1.0f;
            syncActive = false;

            masterStatus.setText("SYNC OFF");

            Toast.makeText(this,
                "SYNC kikapcsolva.",
                Toast.LENGTH_SHORT).show();

        } catch (Exception e) {

            masterStatus.setText("RESET ERROR");
        }
    }

    SeekBar.OnSeekBarChangeListener volumeListener() {

        return new SeekBar.OnSeekBarChangeListener() {

            public void onProgressChanged(
                SeekBar s, int p, boolean user) {

                if (crossfader != null) {
                    updateMixer(crossfader.getProgress());
                }
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    LinearLayout createEQ(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();

        panel.setPadding(5, 3, 5, 3);
        panel.setBackground(background(
            Color.rgb(12, 12, 15), color));

        String[] labels = {
            "BASS", "MID", "TREBLE"
        };

        for (int i = 0; i < 3; i++) {

            LinearLayout row = horizontal();

            TextView label = text(labels[i], 10, color);

            row.addView(
                label,
                new LinearLayout.LayoutParams(65, -2)
            );

            SeekBar seek = new SeekBar(this);
            seek.setMax(100);
            seek.setProgress(50);
            seek.setProgressTintList(
                ColorStateList.valueOf(color));

            row.addView(
                seek,
                new LinearLayout.LayoutParams(0, -2, 1)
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
                });
        }

        return panel;
    }

    void chooseMusic(boolean first) {

        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT);

        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        startActivityForResult(
            intent, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(
            requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        if (uri == null) return;

        boolean first = requestCode == 101;
        if (!first && requestCode != 102) return;

        try {

            releaseDeck(first);

            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);

            TextView status = first ? statusA : statusB;
            status.setText("LOADING...");

            mp.setOnPreparedListener(p -> {

                if (first) playerA = p;
                else playerB = p;

                try {

                    Equalizer eq = new Equalizer(
                        0, p.getAudioSessionId());

                    eq.setEnabled(true);

                    if (first) equalizerA = eq;
                    else equalizerB = eq;

                    applyEQ(first);

                } catch (Exception e) {

                    Toast.makeText(this,
                        "Az EQ nem támogatott ezen a készüléken",
                        Toast.LENGTH_LONG).show();
                }

                p.start();

                status.setText(first
                    ? "DECK A - PLAYING"
                    : "DECK B - PLAYING");

                updateMixer(crossfader.getProgress());

                masterStatus.setText("MUSIC PLAYING");
            });

            mp.setOnCompletionListener(p -> {
                status.setText("PLAYBACK FINISHED");
            });

            mp.setOnErrorListener((p, what, extra) -> {
                status.setText("PLAYBACK ERROR");
                return true;
            });

            if (first) playerA = mp;
            else playerB = mp;

            mp.prepareAsync();

        } catch (Exception e) {

            Toast.makeText(this,
                "Nem sikerült betölteni a zenét",
                Toast.LENGTH_LONG).show();
        }
    }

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

                if (frequency <= 250000) {
                    type = 0;
                } else if (frequency <= 4000000) {
                    type = 1;
                } else {
                    type = 2;
                }

                int progress = controls[type].getProgress();

                int level = (int)(
                    min + (max - min) * progress / 100f);

                eq.setBandLevel(i, (short) level);
            }

        } catch (Exception e) {

            Toast.makeText(this,
                "EQ beállítási hiba",
                Toast.LENGTH_SHORT).show();
        }
    }

    void togglePlayer(boolean first) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) {

            Toast.makeText(this,
                "Először tölts be egy zenét!",
                Toast.LENGTH_SHORT).show();

            return;
        }

        try {

            if (mp.isPlaying()) {
                mp.pause();
            } else {
                mp.start();
            }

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

            syncActive = false;
            syncSpeed = 1.0f;

        } catch (Exception ignored) {}
    }

    // FORGATHATO JOG WHEEL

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
                event.getX(), event.getY());

            switch (event.getAction()) {

                case MotionEvent.ACTION_DOWN:

                    dragging = true;
                    lastAngle = angle;
                    totalDelta = 0;

                    if (listener != null) {
                        startPosition =
                            listener.getCurrentPosition();
                    }

                    invalidate();
                    return true;

                case MotionEvent.ACTION_MOVE:

                    if (dragging) {

                        float delta = normalizeAngle(
                            angle - lastAngle);

                        lastAngle = angle;

                        totalDelta += delta;
                        rotation += delta;

                        // 360 fok = 10 masodperc

                        int offset = (int)(
                            totalDelta * 10000f / 360f
                        );

                        if (listener != null) {

                            int duration =
                                listener.getDuration();

                            int position =
                                startPosition + offset;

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

            float w = getWidth();
            float h = getHeight();

            float cx = w / 2f;
            float cy = h / 2f;

            float radius = Math.min(w, h) / 2f - 5;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(4, 4, 7));

            canvas.drawCircle(cx, cy, radius, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);
            paint.setColor(color);

            canvas.drawCircle(cx, cy, radius - 2, paint);

            paint.setStrokeWidth(2);
            paint.setColor(Color.rgb(90, 90, 100));

            canvas.drawCircle(
                cx, cy, radius * 0.82f, paint);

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
                    i % 3 == 0 ? color : GREY);

                paint.setStrokeWidth(
                    i % 3 == 0 ? 3 : 1);

                canvas.drawLine(x1, y1, x2, y2, paint);
            }

            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(28, 28, 33));

            canvas.drawCircle(
                cx, cy, radius * 0.55f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(color);

            canvas.drawCircle(
                cx, cy, radius * 0.55f, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(12);

            canvas.drawText(
                "JOG", cx, cy - 3, paint);

            paint.setTextSize(8);

            canvas.drawText(
                dragging ? "SEARCHING" : "TOUCH",
                cx, cy + 12, paint);
        }
    }

    @Override
    protected void onDestroy() {

        releaseDeck(true);
        releaseDeck(false);

        super.onDestroy();
    }
}
